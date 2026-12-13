import Foundation

struct APIError: LocalizedError {
    let message: String
    /// HTTP status; 0 when the server couldn't be reached.
    let status: Int
    var errorDescription: String? { message }
}

/// The SalesBridge REST API (the `api` Cloud Function behind /api/...), signed in with the Firebase ID token.
enum API {
    static func get(_ path: String, query: [String: Any?] = [:]) async throws -> Any {
        try await request("GET", path, query: query, body: nil)
    }

    @discardableResult
    static func post(_ path: String, _ body: [String: Any] = [:]) async throws -> Any {
        try await request("POST", path, query: [:], body: body)
    }

    @discardableResult
    static func put(_ path: String, _ body: [String: Any]) async throws -> Any {
        try await request("PUT", path, query: [:], body: body)
    }

    static func obj(_ path: String, query: [String: Any?] = [:]) async throws -> JSONObject {
        try await get(path, query: query) as? JSONObject ?? [:]
    }

    static func arr(_ path: String, query: [String: Any?] = [:]) async throws -> [JSONObject] {
        (try await get(path, query: query) as? [Any])?.compactMap { $0 as? JSONObject } ?? []
    }

    private static func request(_ method: String, _ path: String, query: [String: Any?], body: [String: Any]?) async throws -> Any {
        let token: String?
        do { token = try await Auth.shared.token() } catch let e as AuthError {
            throw APIError(message: e.message, status: e.permanent ? 401 : 0)
        }
        guard var comps = URLComponents(string: Config.apiBase + path) else { throw APIError(message: "Bad address", status: 0) }
        let items = query.keys.sorted().compactMap { key -> URLQueryItem? in
            guard let v = query[key] ?? nil else { return nil }
            return URLQueryItem(name: key, value: "\(v)")
        }
        if !items.isEmpty { comps.queryItems = items }
        guard let url = comps.url else { throw APIError(message: "Bad address", status: 0) }

        var req = URLRequest(url: url, timeoutInterval: 30)
        req.httpMethod = method
        req.setValue("application/json", forHTTPHeaderField: "Accept")
        if let token { req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        if let body {
            req.httpBody = try JSONSerialization.data(withJSONObject: body)
            req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }

        let data: Data, response: URLResponse
        do { (data, response) = try await URLSession.shared.data(for: req) } catch is CancellationError {
            throw CancellationError()
        } catch let e as URLError where e.code == .cancelled {
            throw CancellationError()
        } catch {
            throw APIError(message: "Can't reach SalesBridge. Check your connection and try again.", status: 0)
        }
        let code = (response as? HTTPURLResponse)?.statusCode ?? 0
        let json = data.isEmpty ? nil : try? JSONSerialization.jsonObject(with: data, options: [.fragmentsAllowed])
        if code >= 400 || code == 0 {
            let message = (json as? JSONObject)?.strOrNil("error") ?? "Something went wrong (\(code)). Try again."
            throw APIError(message: message, status: code)
        }
        return json ?? NSNull()
    }
}

/// JSON value for an optional: the value, or null.
func orNull(_ v: Any?) -> Any { v ?? NSNull() }
