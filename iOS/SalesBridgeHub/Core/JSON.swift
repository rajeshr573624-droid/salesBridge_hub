import Foundation

/// A JSON object from the API. Accessors are forgiving: missing keys and nulls give empty values.
typealias JSONObject = [String: Any]

extension Dictionary where Key == String, Value == Any {
    func value(_ key: String) -> Any? {
        let v = self[key]
        return v is NSNull ? nil : v
    }

    func strOrNil(_ key: String) -> String? {
        switch value(key) {
        case let s as String: return s.isEmpty ? nil : s
        case let n as NSNumber: return n.stringValue
        default: return nil
        }
    }

    func str(_ key: String) -> String { strOrNil(key) ?? "" }

    func numOrNil(_ key: String) -> Double? {
        switch value(key) {
        case let n as NSNumber: return n.doubleValue
        case let s as String: return Double(s)
        default: return nil
        }
    }

    func num(_ key: String) -> Double { numOrNil(key) ?? 0 }
    func intOrNil(_ key: String) -> Int? { numOrNil(key).map { Int($0) } }
    func int(_ key: String) -> Int { intOrNil(key) ?? 0 }

    func bool(_ key: String) -> Bool {
        switch value(key) {
        case let n as NSNumber: return n.boolValue
        case let s as String: return s == "true" || s == "1"
        default: return false
        }
    }

    func obj(_ key: String) -> JSONObject? { value(key) as? JSONObject }
    func arr(_ key: String) -> [JSONObject] { (value(key) as? [Any])?.compactMap { $0 as? JSONObject } ?? [] }
}
