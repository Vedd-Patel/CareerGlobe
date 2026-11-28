import SwiftUI

/// Type scale from the tokens (Manrope): display, title, heading, body, caption, numeric.
extension Font {
    static func manrope(_ size: CGFloat, _ weight: Font.Weight) -> Font { .custom("Manrope", size: size).weight(weight) }
    static let cgDisplay = manrope(34, .bold)
    static let cgTitle = manrope(24, .bold)
    static let cgHeading = manrope(18, .semibold)
    static let cgBody = manrope(15, .medium)
    static let cgBodyStrong = manrope(15, .bold)
    static let cgCaption = manrope(12, .semibold)
    static let cgNumeric = manrope(17, .heavy)
}
