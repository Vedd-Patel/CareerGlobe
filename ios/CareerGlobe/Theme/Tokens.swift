import SwiftUI
import UIKit

// Values copied from docs/designs/tokens.json (v2). Change them there first.

extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        self.init(.sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255, opacity: alpha)
    }

    /// A colour that follows the current appearance.
    static func adaptive(light: UInt32, dark: UInt32) -> Color {
        Color(UIColor { $0.userInterfaceStyle == .dark ? UIColor(Color(hex: dark)) : UIColor(Color(hex: light)) })
    }
}

/// The palette. Light is the default; dark follows the saved theme.
enum Cg {
    static let bg = Color.adaptive(light: 0xF4F5F2, dark: 0x1E1E1E)
    static let surface = Color.adaptive(light: 0xFFFFFF, dark: 0x252526)
    static let raised = Color.adaptive(light: 0xEFF1EC, dark: 0x2D2D30)
    static let line = Color.adaptive(light: 0xE1E4DD, dark: 0x3C3C3C)
    static let text = Color.adaptive(light: 0x1B1F1C, dark: 0xE4E4E4)
    static let text2 = Color.adaptive(light: 0x4D554F, dark: 0xB4B4B4)
    static let text3 = Color.adaptive(light: 0x5E665F, dark: 0x9A9A9A)
    static let accent = Color.adaptive(light: 0x1B7A4B, dark: 0x3794FF)
    static let accentStrong = Color.adaptive(light: 0x13603A, dark: 0x75BEFF)
    static let accentSoft = Color.adaptive(light: 0xE2F2E7, dark: 0x1B3350)
    static let onAccent = Color.adaptive(light: 0xFFFFFF, dark: 0x0A1A2B)
    static let skeleton = Color.adaptive(light: 0xE6E9E3, dark: 0x303030)

    static let saved = Color.adaptive(light: 0x5A6CF0, dark: 0x8C9BFF)
    static let applied = Color.adaptive(light: 0x2F6FE0, dark: 0x6EA0FF)
    static let interview = Color.adaptive(light: 0xB86A0B, dark: 0xF2B45C)
    static let offer = Color.adaptive(light: 0x1B7A4B, dark: 0x5CC98A)
    static let rejected = Color.adaptive(light: 0xC2374F, dark: 0xF07A8F)
    static let withdrawn = Color.adaptive(light: 0x6A7287, dark: 0x9AA3BA)
    static let savedSoft = Color.adaptive(light: 0xE6E9FF, dark: 0x232B55)
    static let appliedSoft = Color.adaptive(light: 0xE2ECFD, dark: 0x1B2C52)
    static let interviewSoft = Color.adaptive(light: 0xFDEFD9, dark: 0x3A2C14)
    static let offerSoft = Color.adaptive(light: 0xE2F2E7, dark: 0x1F3A2A)
    static let rejectedSoft = Color.adaptive(light: 0xFBE3E8, dark: 0x3D1C25)
    static let withdrawnSoft = Color.adaptive(light: 0xEDEFEB, dark: 0x2E2E2E)

    static func status(_ s: String) -> Color {
        switch s { case "saved": return saved; case "applied": return applied; case "interview": return interview
        case "offer": return offer; case "rejected": return rejected; default: return withdrawn }
    }
    static func statusSoft(_ s: String) -> Color {
        switch s { case "saved": return savedSoft; case "applied": return appliedSoft; case "interview": return interviewSoft
        case "offer": return offerSoft; case "rejected": return rejectedSoft; default: return withdrawnSoft }
    }
    /// Match score bands: 80+ accent, 60+ blue, otherwise grey.
    static func score(_ n: Int) -> Color { n >= 80 ? accent : n >= 60 ? applied : withdrawn }

    // Map colours (tokens "globe").
    static let pinMatch = Color(hex: 0x1F9D5C)
    static let pinHiring = Color(hex: 0xEE8A1F)
    static let pinIdle = Color(hex: 0x98A199)
    static let cluster = Color(hex: 0x1B7A4B)
}

enum Radius { static let xs: CGFloat = 6, sm: CGFloat = 8, md: CGFloat = 12, lg: CGFloat = 16, xl: CGFloat = 24, sheet: CGFloat = 20 }
enum Space { static let s1: CGFloat = 4, s2: CGFloat = 8, s3: CGFloat = 12, s4: CGFloat = 16, s5: CGFloat = 20, s6: CGFloat = 24, s8: CGFloat = 32 }
