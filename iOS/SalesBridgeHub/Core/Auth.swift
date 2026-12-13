import Foundation
import Observation

struct AuthError: LocalizedError {
    let message: String
    /// The session can't be recovered (expired, revoked, user deleted): sign in again.
    var permanent = false
    var errorDescription: String? { message }
}

/// Firebase Authentication over its REST API (no SDK): email + password sign-in, password reset,
/// and ID tokens refreshed from a refresh token kept in the Keychain.
@MainActor
@Observable
final class Auth {
    static let shared = Auth()

    private(set) var signedIn: Bool
    private(set) var email: String?

    @ObservationIgnored private var idToken: String?
    @ObservationIgnored private var expiresAt = Date.distantPast
    @ObservationIgnored private var refreshing: Task<String, Error>?

    private init() {
        signedIn = Keychain.get("refresh") != nil
        email = UserDefaults.standard.string(forKey: "sb.email")
    }

    func signIn(email: String, password: String) async throws {
        let address = email.trimmingCharacters(in: .whitespacesAndNewlines)
        let res = try await Self.post(
            "\(Self.identityBase)/v1/accounts:signInWithPassword?key=\(Config.firebaseApiKey)",
            json: ["email": address, "password": password, "returnSecureToken": true]
        )
        store(idToken: res.str("idToken"), refresh: res.str("refreshToken"), expiresIn: res.numOrNil("expiresIn") ?? 3600)
        self.email = res.strOrNil("email") ?? address
        UserDefaults.standard.set(self.email, forKey: "sb.email")
        signedIn = true
    }

    func sendPasswordReset(email: String) async throws {
        let address = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !address.isEmpty else { throw AuthError(message: "Enter your email address first") }
        _ = try await Self.post(
            "\(Self.identityBase)/v1/accounts:sendOobCode?key=\(Config.firebaseApiKey)",
            json: ["requestType": "PASSWORD_RESET", "email": address]
        )
    }

    /// A valid ID token for the API, refreshed when it's about to expire. Nil when signed out.
    func token() async throws -> String? {
        guard let refresh = Keychain.get("refresh") else { return nil }
        if let idToken, Date() < expiresAt.addingTimeInterval(-60) { return idToken }
        if let refreshing { return try await refreshing.value }
        let task = Task<String, Error> {
            let form = "grant_type=refresh_token&refresh_token=" + (refresh.addingPercentEncoding(withAllowedCharacters: .alphanumerics) ?? refresh)
            let res = try await Self.post("\(Self.tokenBase)/v1/token?key=\(Config.firebaseApiKey)", form: form)
            self.store(idToken: res.str("id_token"), refresh: res.strOrNil("refresh_token") ?? refresh, expiresIn: res.numOrNil("expires_in") ?? 3600)
            return res.str("id_token")
        }
        refreshing = task
        defer { refreshing = nil }
        do {
            return try await task.value
        } catch let e as AuthError where e.permanent {
            signOut()
            throw e
        }
    }

    func signOut() {
        Keychain.set("refresh", nil)
        idToken = nil
        expiresAt = .distantPast
        email = nil
        UserDefaults.standard.removeObject(forKey: "sb.email")
        signedIn = false
    }

    private func store(idToken: String, refresh: String, expiresIn: Double) {
        self.idToken = idToken
        expiresAt = Date().addingTimeInterval(expiresIn)
        Keychain.set("refresh", refresh)
    }

    // MARK: - REST

    nonisolated private static var identityBase: String {
        Config.authEmulator.isEmpty ? "https://identitytoolkit.googleapis.com" : "\(Config.authEmulator)/identitytoolkit.googleapis.com"
    }

    nonisolated private static var tokenBase: String {
        Config.authEmulator.isEmpty ? "https://securetoken.googleapis.com" : "\(Config.authEmulator)/securetoken.googleapis.com"
    }

    nonisolated private static let permanentCodes: Set<String> = ["TOKEN_EXPIRED", "USER_DISABLED", "USER_NOT_FOUND", "INVALID_REFRESH_TOKEN"]

    nonisolated private static func post(_ url: String, json: [String: Any]? = nil, form: String? = nil) async throws -> JSONObject {
        guard let u = URL(string: url) else { throw AuthError(message: "Something went wrong. Try again.") }
        var req = URLRequest(url: u, timeoutInterval: 20)
        req.httpMethod = "POST"
        if let json {
            req.httpBody = try JSONSerialization.data(withJSONObject: json)
            req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        } else if let form {
            req.httpBody = Data(form.utf8)
            req.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        }
        let data: Data, response: URLResponse
        do { (data, response) = try await URLSession.shared.data(for: req) } catch {
            throw AuthError(message: "Network error. Check your connection.")
        }
        let code = (response as? HTTPURLResponse)?.statusCode ?? 0
        let obj = (try? JSONSerialization.jsonObject(with: data)) as? JSONObject ?? [:]
        if code >= 400 {
            let raw = obj.obj("error")?.str("message") ?? ""
            let head = firstWord(raw)
            throw AuthError(message: friendly(head, raw: raw), permanent: permanentCodes.contains(head))
        }
        return obj
    }

    nonisolated private static func firstWord(_ raw: String) -> String {
        String(raw.split(whereSeparator: { $0 == " " || $0 == ":" }).first ?? "").trimmingCharacters(in: .whitespaces)
    }

    nonisolated private static func friendly(_ code: String, raw: String) -> String {
        switch code {
        case "INVALID_LOGIN_CREDENTIALS", "EMAIL_NOT_FOUND", "INVALID_PASSWORD": return "Wrong email or password"
        case "USER_DISABLED": return "This account has been deactivated. Ask your admin."
        case "TOO_MANY_ATTEMPTS_TRY_LATER": return "Too many attempts. Wait a few minutes and try again."
        case "INVALID_EMAIL": return "Enter a valid email address"
        case "MISSING_EMAIL": return "Enter your email address"
        case "MISSING_PASSWORD": return "Enter your password"
        case "TOKEN_EXPIRED", "INVALID_REFRESH_TOKEN", "USER_NOT_FOUND": return "Your session has ended. Please sign in again."
        case "API_KEY_HTTP_REFERRER_BLOCKED", "API_KEY_INVALID": return "This app isn't allowed to sign in to SalesBridge yet (Firebase API key restrictions)."
        case "": return "Something went wrong. Try again."
        default: return raw
        }
    }
}
