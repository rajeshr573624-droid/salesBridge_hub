import Foundation

// The API sends money as numbers and times as "YYYY-MM-DD HH:mm:ss" in IST.

private let months = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"]

private func rupeeFormatter(_ digits: Int) -> NumberFormatter {
    let f = NumberFormatter()
    f.locale = Locale(identifier: "en_IN") // Indian digit grouping: 1,25,000
    f.numberStyle = .decimal
    f.minimumFractionDigits = digits
    f.maximumFractionDigits = digits
    return f
}

private let wholeRupees = rupeeFormatter(0)
private let paise = rupeeFormatter(2)

/// "₹1,250" for whole rupees, "₹1,250.50" otherwise.
func inr(_ value: Double?) -> String {
    let v = ((value ?? 0) * 100).rounded() / 100
    let f = v == v.rounded(.down) ? wholeRupees : paise
    return (v < 0 ? "−₹" : "₹") + (f.string(from: NSNumber(value: abs(v))) ?? "\(abs(v))")
}

private func ymd(_ s: String?) -> (Int, Int, Int)? {
    guard let s, s.count >= 10 else { return nil }
    let p = s.prefix(10).split(separator: "-").map { Int($0) ?? 0 }
    return p.count == 3 ? (p[0], p[1], p[2]) : nil
}

/// "12 Dec 2026"
func date(_ s: String?) -> String {
    guard let (y, m, d) = ymd(s) else { return "—" }
    return "\(d) \(months[safe: m - 1] ?? "") \(y)"
}

/// "12 Dec, 3:45 pm"
func dateTime(_ s: String?) -> String {
    guard let (_, m, d) = ymd(s) else { return "—" }
    return "\(d) \(months[safe: m - 1] ?? ""), \(time(s))"
}

/// "3:45 pm"
func time(_ s: String?) -> String {
    guard let s, s.count >= 16 else { return "" }
    let c = Array(s)
    let h = Int(String(c[11...12])) ?? 0
    return "\(h % 12 == 0 ? 12 : h % 12):\(String(c[14...15])) \(h < 12 ? "am" : "pm")"
}

/// Whole days from an API date to today.
func daysSince(_ s: String?) -> Int? {
    guard let (y, m, d) = ymd(s) else { return nil }
    let cal = Calendar.current
    guard let then = cal.date(from: DateComponents(year: y, month: m, day: d)) else { return nil }
    return cal.dateComponents([.day], from: then, to: cal.startOfDay(for: Date())).day
}

/// "YYYY-MM-DD"
func dayKey(_ d: Date = Date()) -> String {
    let c = Calendar.current.dateComponents([.year, .month, .day], from: d)
    return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
}

func plural(_ n: Int, _ one: String, _ many: String? = nil) -> String { "\(n) \(n == 1 ? one : (many ?? one + "s"))" }

func round2(_ v: Double) -> Double { (v * 100).rounded() / 100 }

/// "820" for whole numbers, "820.5" otherwise: for prefilling amount fields.
func plainAmount(_ v: Double) -> String { v == v.rounded(.down) ? String(Int(v)) : String(round2(v)) }

extension Array {
    subscript(safe i: Int) -> Element? { indices.contains(i) ? self[i] : nil }
}

extension String {
    var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }
    /// The first word, e.g. a first name.
    var firstWord: String { String(split(separator: " ").first ?? Substring(self)) }
}
