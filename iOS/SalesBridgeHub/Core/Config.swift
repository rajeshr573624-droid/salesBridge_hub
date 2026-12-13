import Foundation

/// Where the app talks to. Set per build with the SALESBRIDGE_API_BASE and SALESBRIDGE_AUTH_EMULATOR
/// build settings (they reach the app through Config/Info.plist).
enum Config {
    /// The SalesBridge web app; the REST API is served under /api/... on the same host.
    static let apiBase = setting("SBApiBase", fallback: "https://salesbridge-8e6fc.web.app")
    /// Firebase Auth emulator (e.g. http://localhost:9099) for local testing; empty in real builds.
    static let authEmulator = setting("SBAuthEmulator", fallback: "")
    /// Firebase Web API key of the salesbridge-8e6fc project (public: it identifies the project, it is not a secret).
    static let firebaseApiKey = "AIzaSyAR4yjpKJh4mwPsvfPzkBY2UDtKeWZPjKM"

    static var appVersion: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "" }

    private static func setting(_ key: String, fallback: String) -> String {
        var value = (Bundle.main.object(forInfoDictionaryKey: key) as? String ?? "").trimmingCharacters(in: .whitespaces)
        while value.hasSuffix("/") { value.removeLast() }
        return value.isEmpty || value.hasPrefix("$(") ? fallback : value
    }
}
