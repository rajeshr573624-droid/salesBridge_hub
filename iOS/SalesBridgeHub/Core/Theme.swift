import SwiftUI

extension Color {
    init(hex: UInt32, opacity: Double = 1) {
        self.init(.sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255, opacity: opacity)
    }
}

/// SalesBridge colours (same palette as the web app and the Android apps).
enum SB {
    static let canvas = Color(hex: 0xF6F8F7)
    static let slate100 = Color(hex: 0xEEF2F0)
    static let slate200 = Color(hex: 0xE2E8E5)
    static let slate300 = Color(hex: 0xCDD6D2)
    static let slate400 = Color(hex: 0x9AA8A2)
    static let slate500 = Color(hex: 0x6B7A74)
    static let slate600 = Color(hex: 0x4F5D58)
    static let slate700 = Color(hex: 0x3A4743)
    static let slate800 = Color(hex: 0x24302C)
    static let slate900 = Color(hex: 0x13201C)

    static let brand50 = Color(hex: 0xECFDF5)
    static let brand100 = Color(hex: 0xD1FAE5)
    static let brand200 = Color(hex: 0xA7F3D0)
    static let brand500 = Color(hex: 0x10B981)
    static let brand600 = Color(hex: 0x059669)
    static let brand700 = Color(hex: 0x047857)
    static let brand800 = Color(hex: 0x065F46)
    static let brand900 = Color(hex: 0x064E3B)

    static let amber50 = Color(hex: 0xFFFBEB)
    static let amber300 = Color(hex: 0xFCD34D)
    static let amber700 = Color(hex: 0xB45309)
    static let amber800 = Color(hex: 0x92400E)
    static let rose50 = Color(hex: 0xFFF1F2)
    static let rose200 = Color(hex: 0xFECDD3)
    static let rose600 = Color(hex: 0xE11D48)
    static let rose700 = Color(hex: 0xBE123C)
    static let rose800 = Color(hex: 0x9F1239)

    static let hero = LinearGradient(colors: [brand600, brand900], startPoint: .topLeading, endPoint: .bottomTrailing)

    /// Background and text colour for a status tone from settings (amber, blue, emerald, rose…).
    static func tone(_ tone: String) -> (bg: Color, fg: Color) {
        switch tone {
        case "amber", "yellow", "orange": return (Color(hex: 0xFFFBEB), Color(hex: 0x92400E))
        case "emerald", "lime", "teal", "green": return (Color(hex: 0xECFDF5), Color(hex: 0x065F46))
        case "cyan": return (Color(hex: 0xECFEFF), Color(hex: 0x155E75))
        case "blue": return (Color(hex: 0xEFF6FF), Color(hex: 0x1E40AF))
        case "indigo": return (Color(hex: 0xEEF2FF), Color(hex: 0x3730A3))
        case "violet": return (Color(hex: 0xF5F3FF), Color(hex: 0x5B21B6))
        case "pink": return (Color(hex: 0xFDF2F8), Color(hex: 0x9D174D))
        case "rose": return (Color(hex: 0xFFF1F2), Color(hex: 0x9F1239))
        default: return (slate100, slate700)
        }
    }
}
