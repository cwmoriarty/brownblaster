import SwiftUI
import UIKit

enum BraunPalette {
    // Outer chassis tray & raised faceplate modules
    static let chassis = Color.dynamic(light: 0xE2DED5, dark: 0x101214)
    static let panelTop = Color.dynamic(light: 0xF7F5EE, dark: 0x22252A)
    static let panel = Color.dynamic(light: 0xF4F1EA, dark: 0x1D1F24)
    static let panelBottom = Color.dynamic(light: 0xEFECE3, dark: 0x181A1F)
    static let panelBevelTop = Color.dynamic(light: 0xFFFFFF, lightAlpha: 0.90, dark: 0xFFFFFF, darkAlpha: 0.10)
    static let border = Color.dynamic(light: 0xCECAC0, dark: 0x2E3239)

    // Ink & labels
    static let charcoal = Color.dynamic(light: 0x252524, dark: 0xEDEAE3)
    static let mutedLabel = Color.dynamic(light: 0x56534D, dark: 0x9C9890)
    static let orange = Color.dynamic(light: 0xE8541E, dark: 0xF05D26)
    static let orangeBright = Color.dynamic(light: 0xF97440, dark: 0xFF7B47)
    static let orangeDeep = Color.dynamic(light: 0xC63C0B, dark: 0xC9400F)

    // Recessed reflective LCD well
    static let lcdTop = Color.dynamic(light: 0xBCC2B6, dark: 0x111914)
    static let lcdMid = Color.dynamic(light: 0xCBD0C5, dark: 0x16201A)
    static let lcdBottom = Color.dynamic(light: 0xC5CBC0, dark: 0x19241D)
    static let lcdBorder = Color.dynamic(light: 0xAAA69B, dark: 0x2B3730)

    // Indicators (Output route bars)
    static let amberLED = Color.dynamic(light: 0xE8541E, dark: 0xF47438)
    static let inactiveLED = Color.dynamic(light: 0xC6C2B8, dark: 0x2C3037)

    // Hardware tactile keycaps (15/30/45/60, Output, Theme)
    static let keyTop = Color.dynamic(light: 0xFAF8F3, dark: 0x343840)
    static let keyMid = Color.dynamic(light: 0xEFECE4, dark: 0x2A2D34)
    static let keyBottom = Color.dynamic(light: 0xE3DFD5, dark: 0x22252B)
    static let keyPressedTop = Color.dynamic(light: 0xDCD8CE, dark: 0x1B1D22)
    static let keyPressedBottom = Color.dynamic(light: 0xE8E4DB, dark: 0x24272D)
    static let keyBorder = Color.dynamic(light: 0xC4BFB4, dark: 0x121418)
    static let keyHighlight = Color.dynamic(light: 0xFFFFFF, lightAlpha: 0.92, dark: 0xFFFFFF, darkAlpha: 0.14)

    // Slots, wells & grilles
    static let trackSlot = Color.dynamic(light: 0x222324, dark: 0x090A0C)
    static let wellRecess = Color.dynamic(light: 0xCFCBC1, dark: 0x111316)
    static let wellRimLight = Color.dynamic(light: 0xFFFFFF, lightAlpha: 0.85, dark: 0xFFFFFF, darkAlpha: 0.08)
    static let grilleBg = Color.dynamic(light: 0xDDDAD1, dark: 0x14161A)
    static let faderBayBg = Color.dynamic(light: 0xEAE6DD, dark: 0x16181C)

    // Charcoal fader caps, knob & OFF power plunger
    static let thumbCrown = Color.dynamic(light: 0x4E5054, dark: 0x555A63)
    static let thumbTop = Color.dynamic(light: 0x3D3F42, dark: 0x434850)
    static let thumbMid = Color.dynamic(light: 0x2B2C2E, dark: 0x2E3138)
    static let thumbBottom = Color.dynamic(light: 0x1E1F21, dark: 0x1A1C20)

    // Directional shadow tokens (overhead-left studio lighting)
    static let panelShadow = Color.dynamic(light: 0x1A1815, lightAlpha: 0.12, dark: 0x000000, darkAlpha: 0.58)
    static let panelContact = Color.dynamic(light: 0x1A1815, lightAlpha: 0.08, dark: 0x000000, darkAlpha: 0.44)
    static let controlShadow = Color.dynamic(light: 0x141310, lightAlpha: 0.39, dark: 0x000000, darkAlpha: 0.80)
    static let controlContact = Color.dynamic(light: 0x141310, lightAlpha: 0.46, dark: 0x000000, darkAlpha: 0.90)
    static let keyShadow = Color.dynamic(light: 0x1A1815, lightAlpha: 0.25, dark: 0x000000, darkAlpha: 0.70)
    static let keyContact = Color.dynamic(light: 0x1A1815, lightAlpha: 0.24, dark: 0x000000, darkAlpha: 0.74)
    static let innerShadow = Color.dynamic(light: 0x1A1815, lightAlpha: 0.30, dark: 0x000000, darkAlpha: 0.78)

    // Canvas scheme-explicit helpers (ensures Canvas redraws cleanly on appearance change)
    static func activeInk(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0xEDEAE3) : Color(hex: 0x252524)
    }

    static func mutedInk(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0x9C9890) : Color(hex: 0x56534D)
    }

    static func lcdSegmentOn(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0xD9E6D6) : Color(hex: 0x1C201B)
    }

    static func lcdSegmentDim(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0xD9E6D6, opacity: 0.46) : Color(hex: 0x1C201B, opacity: 0.52)
    }

    static func lcdSegmentGhost(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0xD9E6D6, opacity: 0.065) : Color(hex: 0x1C201B, opacity: 0.085)
    }

    static func lcdSegmentDropShadow(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0x95E09D, opacity: 0.20) : Color(hex: 0x1C201B, opacity: 0.14)
    }

    static func grilleHole(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0x07080A, opacity: 0.96) : Color(hex: 0x272624, opacity: 0.86)
    }

    static func grilleHighlight(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0xFFFFFF, opacity: 0.08) : Color(hex: 0xFFFFFF, opacity: 0.72)
    }
}

enum BraunTypography {
    static func wordmark(size: CGFloat) -> Font {
        .system(size: size, weight: .semibold, design: .default)
    }

    static func moduleTitle(size: CGFloat) -> Font {
        .system(size: size, weight: .semibold, design: .default)
    }

    static func keycap(size: CGFloat, weight: Font.Weight = .semibold) -> Font {
        .system(size: size, weight: weight, design: .default)
    }

    static func scaleLabel(size: CGFloat, weight: Font.Weight = .medium) -> Font {
        .system(size: size, weight: weight, design: .default)
    }
}

extension Color {
    init(hex: UInt32, opacity: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: opacity)
    }

    static func dynamic(
        light: UInt32,
        lightAlpha: CGFloat = 1.0,
        dark: UInt32,
        darkAlpha: CGFloat = 1.0
    ) -> Color {
        Color(
            uiColor: UIColor { traits in
                let hex = traits.userInterfaceStyle == .dark ? dark : light
                let alpha = traits.userInterfaceStyle == .dark ? darkAlpha : lightAlpha
                return UIColor(
                    red: CGFloat((hex >> 16) & 0xFF) / 255.0,
                    green: CGFloat((hex >> 8) & 0xFF) / 255.0,
                    blue: CGFloat(hex & 0xFF) / 255.0,
                    alpha: alpha
                )
            }
        )
    }
}

// MARK: - Raised Hardware Module Panel

struct BraunPanel<Content: View>: View {
    var cornerRadius: CGFloat = 11
    var accentTint: Color = .clear
    var accentBorder: Color? = nil
    @ViewBuilder var content: () -> Content

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        content()
            .background(
                shape
                    .fill(
                        LinearGradient(
                            colors: [BraunPalette.panelTop, BraunPalette.panel, BraunPalette.panelBottom],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                    )
                    .overlay(shape.fill(accentTint))
                    .shadow(color: BraunPalette.panelShadow, radius: 4.5, x: 0.5, y: 2.2)
                    .shadow(color: BraunPalette.panelContact, radius: 1.0, x: 0, y: 0.7)
            )
            .overlay(
                shape
                    .inset(by: 0.9)
                    .strokeBorder(
                        LinearGradient(
                            colors: [BraunPalette.panelBevelTop, .clear, .clear],
                            startPoint: .top,
                            endPoint: .bottom
                        ),
                        lineWidth: 1.0
                    )
                    .allowsHitTesting(false)
            )
            .overlay(
                shape
                    .strokeBorder(accentBorder ?? BraunPalette.border, lineWidth: accentBorder == nil ? 0.9 : 1.25)
                    .allowsHitTesting(false)
            )
    }
}

// MARK: - Shared Tactile Beveled Keycap Surface & Style

struct BraunKeycapSurface: View {
    var cornerRadius: CGFloat = 6
    var isPressed: Bool = false
    var isActive: Bool = false

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        let depressed = isPressed

        shape
            .fill(
                LinearGradient(
                    colors: depressed
                        ? [BraunPalette.keyPressedTop, BraunPalette.keyPressedBottom]
                        : [BraunPalette.keyTop, BraunPalette.keyMid, BraunPalette.keyBottom],
                    startPoint: .top,
                    endPoint: .bottom
                )
            )
            .overlay(
                shape
                    .fill(BraunPalette.orange.opacity(isActive ? 0.08 : 0))
            )
            .overlay(
                shape
                    .inset(by: 0.8)
                    .strokeBorder(
                        LinearGradient(
                            colors: depressed
                                ? [Color.black.opacity(0.14), .clear]
                                : [BraunPalette.keyHighlight, .clear],
                            startPoint: .top,
                            endPoint: .bottom
                        ),
                        lineWidth: 0.9
                    )
            )
            .overlay(
                shape
                    .strokeBorder(
                        (isPressed || isActive) ? BraunPalette.orange.opacity(isPressed ? 0.85 : 0.45) : BraunPalette.keyBorder,
                        lineWidth: (isPressed || isActive) ? 1.0 : 0.85
                    )
            )
            .shadow(
                color: BraunPalette.keyShadow,
                radius: depressed ? 1.0 : 3.4,
                x: depressed ? 0 : 0.7,
                y: depressed ? 0.5 : 2.6
            )
            .shadow(
                color: BraunPalette.keyContact,
                radius: depressed ? 0.4 : 1.0,
                x: 0,
                y: depressed ? 0.2 : 0.9
            )
    }
}

struct BraunKeycapButtonStyle: ButtonStyle {
    var cornerRadius: CGFloat = 6
    var isActive: Bool = false

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(isActive ? BraunPalette.charcoal : BraunPalette.charcoal)
            .background(
                BraunKeycapSurface(
                    cornerRadius: cornerRadius,
                    isPressed: configuration.isPressed,
                    isActive: isActive
                )
            )
            .offset(y: configuration.isPressed ? 1.1 : 0)
            .animation(.easeOut(duration: 0.08), value: configuration.isPressed)
    }
}

// MARK: - Appearance Toggle Button

struct BraunThemeToggleButton: View {
    @Binding var mode: AppThemeMode
    var scale: CGFloat = 1.0

    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        Button {
            feedback.impactOccurred(intensity: 0.55)
            mode = mode.next
        } label: {
            HStack(spacing: 4.5 * scale) {
                Image(systemName: mode.symbolName)
                    .font(.system(size: 9.5 * scale, weight: .semibold))
                    .foregroundStyle(mode == .system ? BraunPalette.mutedLabel : BraunPalette.orange)

                Text(mode.label)
                    .font(BraunTypography.keycap(size: 8.8 * scale, weight: .semibold))
                    .tracking(0.55)
                    .foregroundStyle(BraunPalette.charcoal)
            }
            .padding(.horizontal, 8.5 * scale)
            .frame(height: 24 * scale)
        }
        .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5 * scale))
        .accessibilityLabel("Appearance")
        .accessibilityValue(accessibilityModeDescription)
        .accessibilityHint("Cycles between System, Dark, and Light appearance")
    }

    private var accessibilityModeDescription: String {
        switch mode {
        case .system: return "System default"
        case .light: return "Light"
        case .dark: return "Dark"
        }
    }
}

// MARK: - Authentic 7-Segment Vector LCD Display

struct SevenSegmentClockView: View {
    let text: String
    let isActive: Bool
    var unitLabel: String? = nil
    var scale: CGFloat = 1.0

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let radius = 6.5 * scale
        let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)

        ZStack {
            // Outer recessed LCD glass & inner shadow depth
            shape
                .fill(
                    LinearGradient(
                        colors: [BraunPalette.lcdTop, BraunPalette.lcdMid, BraunPalette.lcdBottom],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                    .shadow(.inner(color: BraunPalette.innerShadow, radius: 4.2 * scale, x: 1.2 * scale, y: 2.6 * scale))
                    .shadow(.inner(color: Color.black.opacity(colorScheme == .dark ? 0.55 : 0.14), radius: 1.2 * scale, x: 0, y: 0.8 * scale))
                )

            // Subtle bottom/right edge rim highlight from overhead light
            shape
                .strokeBorder(
                    LinearGradient(
                        colors: [BraunPalette.lcdBorder, BraunPalette.lcdBorder.opacity(0.75), BraunPalette.wellRimLight],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 1.15
                )

            Canvas { context, size in
                let chars = Array(text.prefix(5))
                guard !chars.isEmpty else { return }

                let padX = max(6, size.width * 0.075)
                let padY = max(5, size.height * 0.14)
                let availW = max(1, size.width - padX * 2)
                let availH = max(1, size.height - padY * 2)

                // Layout proportions in normalized units relative to digitHeight (1.0)
                let digitAspect: CGFloat = 0.54
                let digitGap: CGFloat = 0.15
                let colonWidth: CGFloat = 0.20
                let slant: CGFloat = 0.095 // gentle forward italic lean like physical Braun LCDs

                var totalUnits: CGFloat = 0
                for (idx, ch) in chars.enumerated() {
                    totalUnits += (ch == ":") ? colonWidth : digitAspect
                    if idx < chars.count - 1 {
                        totalUnits += digitGap
                    }
                }
                totalUnits += slant // horizontal headroom for italic skew

                let digitH = min(availH, availW / max(0.01, totalUnits))
                let contentW = totalUnits * digitH
                let originX = (size.width - contentW) * 0.5 + (slant * digitH * 0.5)
                let originY = (size.height - digitH) * 0.5
                let thickness = max(1.6, digitH * 0.128)
                let gap = max(0.55, thickness * 0.24)

                let ghostColor = BraunPalette.lcdSegmentGhost(for: colorScheme)
                let litColor = isActive
                    ? BraunPalette.lcdSegmentOn(for: colorScheme)
                    : BraunPalette.lcdSegmentDim(for: colorScheme)
                let segShadowColor = BraunPalette.lcdSegmentDropShadow(for: colorScheme)
                let shadowOffset = colorScheme == .dark
                    ? CGSize(width: 0, height: 0)
                    : CGSize(width: max(0.5, digitH * 0.022), height: max(0.6, digitH * 0.030))

                var cursorX = originX
                for (idx, ch) in chars.enumerated() {
                    if ch == ":" {
                        let cw = colonWidth * digitH
                        let cx = cursorX + cw * 0.5
                        let dotSize = thickness * 1.06
                        let upperY = originY + digitH * 0.30
                        let lowerY = originY + digitH * 0.70

                        let upperDot = Self.skewedColonDot(center: CGPoint(x: cx, y: upperY), size: dotSize, refY: originY + digitH * 0.5, slant: slant)
                        let lowerDot = Self.skewedColonDot(center: CGPoint(x: cx, y: lowerY), size: dotSize, refY: originY + digitH * 0.5, slant: slant)

                        context.fill(upperDot, with: .color(ghostColor))
                        context.fill(lowerDot, with: .color(ghostColor))

                        let colonLit = isActive ? litColor : ghostColor.opacity(2.6)
                        if isActive && colorScheme == .light {
                            context.fill(upperDot.offsetBy(dx: shadowOffset.width, dy: shadowOffset.height), with: .color(segShadowColor))
                            context.fill(lowerDot.offsetBy(dx: shadowOffset.width, dy: shadowOffset.height), with: .color(segShadowColor))
                        }
                        context.fill(upperDot, with: .color(colonLit))
                        context.fill(lowerDot, with: .color(colonLit))

                        cursorX += cw
                    } else {
                        let dw = digitAspect * digitH
                        let rect = CGRect(x: cursorX, y: originY, width: dw, height: digitH)
                        let mask = Self.segmentMask(for: ch)

                        for segIndex in 0..<7 {
                            let path = Self.segmentPath(segIndex, in: rect, thickness: thickness, gap: gap, slant: slant)
                            context.fill(path, with: .color(ghostColor))
                            if (mask & (1 << segIndex)) != 0 {
                                if colorScheme == .light {
                                    context.fill(
                                        path.offsetBy(dx: shadowOffset.width, dy: shadowOffset.height),
                                        with: .color(segShadowColor)
                                    )
                                }
                                context.fill(path, with: .color(litColor))
                            }
                        }

                        cursorX += dw
                    }

                    if idx < chars.count - 1 {
                        cursorX += digitGap * digitH
                    }
                }
            }

            if isActive, let unitLabel {
                Text(unitLabel)
                    .font(BraunTypography.scaleLabel(size: 6.5 * scale, weight: .bold))
                    .tracking(0.45)
                    .foregroundStyle(BraunPalette.lcdSegmentOn(for: colorScheme).opacity(0.55))
                    .padding(.trailing, 5 * scale)
                    .padding(.top, 3 * scale)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Sleep timer readout")
        .accessibilityValue(isActive ? text : "Off")
    }

    // Bit positions: 0=a(top), 1=b(topR), 2=c(botR), 3=d(bot), 4=e(botL), 5=f(topL), 6=g(mid)
    private static func segmentMask(for ch: Character) -> Int {
        switch ch {
        case "0": return 0b0111111
        case "1": return 0b0000110
        case "2": return 0b1011011
        case "3": return 0b1001111
        case "4": return 0b1100110
        case "5": return 0b1101101
        case "6": return 0b1111101
        case "7": return 0b0000111
        case "8": return 0b1111111
        case "9": return 0b1101111
        case "-": return 0b1000000
        default:  return 0b0000000
        }
    }

    private static func skew(_ p: CGPoint, refY: CGFloat, slant: CGFloat) -> CGPoint {
        CGPoint(x: p.x + (refY - p.y) * slant, y: p.y)
    }

    private static func skewedColonDot(center: CGPoint, size: CGFloat, refY: CGFloat, slant: CGFloat) -> Path {
        let r = size * 0.5
        let pts = [
            CGPoint(x: center.x - r, y: center.y - r),
            CGPoint(x: center.x + r, y: center.y - r),
            CGPoint(x: center.x + r, y: center.y + r),
            CGPoint(x: center.x - r, y: center.y + r),
        ].map { skew($0, refY: refY, slant: slant) }

        var path = Path()
        path.addLines(pts)
        path.closeSubpath()
        return path
    }

    private static func segmentPath(_ index: Int, in rect: CGRect, thickness t: CGFloat, gap g: CGFloat, slant: CGFloat) -> Path {
        let x0 = rect.minX
        let x1 = rect.maxX
        let y0 = rect.minY
        let y1 = rect.maxY
        let ym = rect.midY
        let ht = t * 0.5
        let refY = ym

        let raw: [CGPoint]
        switch index {
        case 0: // a - top horizontal (beveled inward)
            raw = [
                CGPoint(x: x0 + g, y: y0),
                CGPoint(x: x1 - g, y: y0),
                CGPoint(x: x1 - t - g * 0.35, y: y0 + t),
                CGPoint(x: x0 + t + g * 0.35, y: y0 + t),
            ]
        case 1: // b - top-right vertical
            raw = [
                CGPoint(x: x1, y: y0 + g),
                CGPoint(x: x1, y: ym - g * 0.9),
                CGPoint(x: x1 - ht, y: ym - g * 0.25),
                CGPoint(x: x1 - t, y: ym - ht - g * 0.5),
                CGPoint(x: x1 - t, y: y0 + t + g * 0.4),
            ]
        case 2: // c - bottom-right vertical
            raw = [
                CGPoint(x: x1 - ht, y: ym + g * 0.25),
                CGPoint(x: x1, y: ym + g * 0.9),
                CGPoint(x: x1, y: y1 - g),
                CGPoint(x: x1 - t, y: y1 - t - g * 0.4),
                CGPoint(x: x1 - t, y: ym + ht + g * 0.5),
            ]
        case 3: // d - bottom horizontal (beveled inward)
            raw = [
                CGPoint(x: x0 + t + g * 0.35, y: y1 - t),
                CGPoint(x: x1 - t - g * 0.35, y: y1 - t),
                CGPoint(x: x1 - g, y: y1),
                CGPoint(x: x0 + g, y: y1),
            ]
        case 4: // e - bottom-left vertical
            raw = [
                CGPoint(x: x0 + ht, y: ym + g * 0.25),
                CGPoint(x: x0 + t, y: ym + ht + g * 0.5),
                CGPoint(x: x0 + t, y: y1 - t - g * 0.4),
                CGPoint(x: x0, y: y1 - g),
                CGPoint(x: x0, y: ym + g * 0.9),
            ]
        case 5: // f - top-left vertical
            raw = [
                CGPoint(x: x0, y: y0 + g),
                CGPoint(x: x0 + t, y: y0 + t + g * 0.4),
                CGPoint(x: x0 + t, y: ym - ht - g * 0.5),
                CGPoint(x: x0 + ht, y: ym - g * 0.25),
                CGPoint(x: x0, y: ym - g * 0.9),
            ]
        default: // g - middle hexagonal horizontal
            raw = [
                CGPoint(x: x0 + ht + g * 0.55, y: ym),
                CGPoint(x: x0 + t + g * 0.45, y: ym - ht),
                CGPoint(x: x1 - t - g * 0.45, y: ym - ht),
                CGPoint(x: x1 - ht - g * 0.55, y: ym),
                CGPoint(x: x1 - t - g * 0.45, y: ym + ht),
                CGPoint(x: x0 + t + g * 0.45, y: ym + ht),
            ]
        }

        var path = Path()
        path.addLines(raw.map { skew($0, refY: refY, slant: slant) })
        path.closeSubpath()
        return path
    }
}

// MARK: - 3D Tactile Vertical Fader

struct BraunFaderView: View {
    @Binding var gain: Float
    let label: String
    var range: ClosedRange<Float> = -12...12
    var scale: CGFloat = 1.0

    @Environment(\.colorScheme) private var colorScheme
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var wasInZeroDetent = false
    @State private var wasMuted = false

    static func thumbHeight(for trackRegionHeight: CGFloat) -> CGFloat {
        min(42, max(22, trackRegionHeight * 0.135))
    }

    var body: some View {
        VStack(spacing: 7 * scale) {
            GeometryReader { geo in
                let height = geo.size.height
                let width = geo.size.width
                let thumbH = Self.thumbHeight(for: height)
                let thumbW = min(30, max(14, width * 0.78))
                let trackW = min(6.5, max(4.0, width * 0.19))
                let travel = max(1, height - thumbH)
                let normalized = CGFloat((gain - range.lowerBound) / (range.upperBound - range.lowerBound))
                    .clamped(to: 0...1)
                let thumbCenterY = (1 - normalized) * travel + thumbH * 0.5
                let isBandOff = gain <= BrownBandCurve.muteThresholdDB

                ZStack {
                    // Crisp horizontal dashed silkscreen ticks flanking the groove
                    Canvas { context, size in
                        let tickCount = 9 // aligns exactly with +12, +9, +6, +3, 0, -3, -6, -9, OFF
                        let topY = thumbH * 0.5
                        let usable = max(1, size.height - thumbH)
                        let centerX = size.width * 0.5
                        let halfSpan = min(18, size.width * 0.48)
                        let inner = trackW * 0.5 + 2.2

                        guard halfSpan > inner + 1.2 else { return }

                        for idx in 0..<tickCount {
                            let fraction = CGFloat(idx) / CGFloat(tickCount - 1)
                            let y = topY + fraction * usable
                            let isMajor = idx.isMultiple(of: 2)
                            let isZero = idx == tickCount / 2
                            let outer = isMajor ? halfSpan : max(inner + 1.2, halfSpan * 0.76)

                            var leftTick = Path()
                            leftTick.move(to: CGPoint(x: centerX - outer, y: y))
                            leftTick.addLine(to: CGPoint(x: centerX - inner, y: y))

                            var rightTick = Path()
                            rightTick.move(to: CGPoint(x: centerX + inner, y: y))
                            rightTick.addLine(to: CGPoint(x: centerX + outer, y: y))

                            let lineWidth: CGFloat = isZero ? 1.35 * scale : (isMajor ? 1.05 * scale : 0.75 * scale)
                            let color = isZero
                                ? BraunPalette.activeInk(for: colorScheme).opacity(0.68)
                                : BraunPalette.mutedInk(for: colorScheme).opacity(isMajor ? 0.52 : 0.28)
                            let style = StrokeStyle(lineWidth: lineWidth, lineCap: .butt)
                            context.stroke(leftTick, with: .color(color), style: style)
                            context.stroke(rightTick, with: .color(color), style: style)
                        }
                    }

                    // Milled recessed vertical slot groove
                    Capsule()
                        .fill(
                            BraunPalette.trackSlot
                                .shadow(.inner(color: Color.black.opacity(0.85), radius: 1.5, x: 0.8, y: 1.2))
                        )
                        .frame(width: trackW, height: max(12, height - thumbH * 0.28))
                        .overlay(
                            Capsule()
                                .strokeBorder(
                                    LinearGradient(
                                        colors: [Color.black.opacity(0.45), BraunPalette.wellRimLight.opacity(0.7)],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    ),
                                    lineWidth: 0.75
                                )
                        )

                    // Sculpted 3D beveled charcoal fader cap with directional drop shadows
                    faderCap(width: thumbW, height: thumbH, isBandOff: isBandOff)
                        .position(x: width * 0.5, y: thumbCenterY)
                }
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { value in
                            let rawNorm = 1 - ((value.location.y - thumbH * 0.5) / travel)
                            let clampedNorm = Float(rawNorm.clamped(to: 0...1))
                            var mapped = range.lowerBound + clampedNorm * (range.upperBound - range.lowerBound)

                            // Gentle bottom mute snap so dragging down reliably reaches exact silence
                            if mapped <= -11.65 {
                                mapped = range.lowerBound
                                if !wasMuted {
                                    wasMuted = true
                                    feedback.impactOccurred(intensity: 0.5)
                                }
                            } else {
                                wasMuted = false
                            }

                            let inDetent = abs(mapped) < 0.42
                            if inDetent {
                                mapped = 0
                                if !wasInZeroDetent {
                                    wasInZeroDetent = true
                                    feedback.impactOccurred(intensity: 0.65)
                                }
                            } else {
                                wasInZeroDetent = false
                            }

                            gain = mapped
                        }
                )
            }

            Text(label)
                .font(BraunTypography.scaleLabel(size: 8.8 * scale, weight: .semibold))
                .foregroundStyle(BraunPalette.mutedLabel)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.65)
                .frame(height: 11 * scale)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(label) Hz band")
        .accessibilityValue(gain <= BrownBandCurve.muteThresholdDB ? "Off, silent" : String(format: "%+.1f dB", gain))
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment:
                gain = (gain + 1.0).clamped(to: range)
            case .decrement:
                gain = (gain - 1.0).clamped(to: range)
            @unknown default:
                break
            }
        }
    }

    private func faderCap(width: CGFloat, height: CGFloat, isBandOff: Bool) -> some View {
        let corner = min(4.2, width * 0.2)
        let capShape = RoundedRectangle(cornerRadius: corner, style: .continuous)
        let bevelStop: CGFloat = 0.22

        return ZStack {
            // Two-layer overhead-left directional cast shadow
            capShape
                .fill(BraunPalette.thumbBottom)
                .shadow(
                    color: BraunPalette.controlShadow,
                    radius: 5.5 * scale,
                    x: 2.0 * scale,
                    y: 5.6 * scale
                )
                .shadow(
                    color: BraunPalette.controlContact,
                    radius: 1.5 * scale,
                    x: 0.5 * scale,
                    y: 2.0 * scale
                )

            // Angled 3D top/mid/bottom sculpted matte body
            capShape
                .fill(
                    LinearGradient(
                        stops: [
                            .init(color: BraunPalette.thumbCrown, location: 0.0),
                            .init(color: BraunPalette.thumbTop, location: bevelStop),
                            .init(color: BraunPalette.thumbMid, location: 0.50),
                            .init(color: BraunPalette.thumbTop.opacity(0.95), location: 1.0 - bevelStop),
                            .init(color: BraunPalette.thumbBottom, location: 1.0),
                        ],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                )

            // Subtle upper & lower facet ridges
            VStack(spacing: 0) {
                Rectangle()
                    .fill(Color.white.opacity(0.18))
                    .frame(height: 0.8)
                    .padding(.top, max(1.0, height * bevelStop))
                Spacer(minLength: 0)
                Rectangle()
                    .fill(Color.black.opacity(0.45))
                    .frame(height: 0.9)
                    .padding(.bottom, max(1.0, height * bevelStop))
            }
            .clipShape(capShape)

            // Thin crisp outer chamfer border
            capShape
                .strokeBorder(
                    LinearGradient(
                        colors: [Color.white.opacity(0.24), Color.black.opacity(0.55)],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 0.85
                )

            // Bright Braun-orange center notch stripe (dimmed slightly when pulled to exact OFF)
            Capsule()
                .fill(isBandOff ? BraunPalette.orange.opacity(0.38) : BraunPalette.orange)
                .frame(width: max(6, width - 2.5), height: max(2.0, 2.2 * scale))
                .overlay(
                    Capsule()
                        .fill(Color.white.opacity(isBandOff ? 0.0 : 0.25))
                        .frame(height: 0.6)
                        .offset(y: -0.45)
                )
        }
        .frame(width: width, height: height)
    }
}

// MARK: - Tactile Rotary Volume Knob

struct BraunRotaryKnob: View {
    @Binding var volume: Float
    var showScaleNumbers: Bool = true

    @Environment(\.colorScheme) private var colorScheme
    @State private var dragStartVolume: Float?
    @State private var useCircularMode: Bool?
    @State private var lastTickStep: Int = -1
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            let renderNumbers = showScaleNumbers && side >= 104
            let dialDiameter = side * (renderNumbers ? 0.61 : 0.70)
            let center = CGPoint(x: geo.size.width * 0.5, y: geo.size.height * 0.5)
            let angleDegrees = -135.0 + Double(volume.clamped(to: 0...1)) * 270.0

            ZStack {
                // Radial precision scale ticks + optional 0–10 numbers
                Canvas { context, size in
                    let c = CGPoint(x: size.width * 0.5, y: size.height * 0.5)
                    let outerR = side * (renderNumbers ? 0.395 : 0.475)
                    let innerMinorR = side * (renderNumbers ? 0.352 : 0.420)
                    let innerMajorR = side * (renderNumbers ? 0.332 : 0.396)
                    let totalTicks = 40
                    let activeThreshold = Int((volume.clamped(to: 0...1) * Float(totalTicks)).rounded())
                    let tickScale = max(0.85, side / 128.0)

                    for step in 0...totalTicks {
                        let deg = -135.0 + (Double(step) / Double(totalTicks)) * 270.0
                        let rad = (deg - 90.0) * .pi / 180.0
                        let isMajor = step.isMultiple(of: 4)
                        let r0 = isMajor ? innerMajorR : innerMinorR
                        let p0 = CGPoint(x: c.x + cos(rad) * r0, y: c.y + sin(rad) * r0)
                        let p1 = CGPoint(x: c.x + cos(rad) * outerR, y: c.y + sin(rad) * outerR)

                        var path = Path()
                        path.move(to: p0)
                        path.addLine(to: p1)

                        let isActive = step <= activeThreshold
                        let color = isActive
                            ? BraunPalette.activeInk(for: colorScheme).opacity(isMajor ? 0.90 : 0.62)
                            : BraunPalette.mutedInk(for: colorScheme).opacity(isMajor ? 0.48 : 0.28)
                        context.stroke(
                            path,
                            with: .color(color),
                            style: StrokeStyle(
                                lineWidth: (isMajor ? 1.35 : 0.8) * tickScale,
                                lineCap: .round
                            )
                        )

                        if renderNumbers && isMajor {
                            let digit = step / 4
                            let labelR = side * 0.456
                            let labelPt = CGPoint(x: c.x + cos(rad) * labelR, y: c.y + sin(rad) * labelR)
                            let text = Text("\(digit)")
                                .font(BraunTypography.scaleLabel(size: max(7.5, side * 0.068), weight: .semibold))
                                .foregroundStyle(
                                    isActive
                                        ? BraunPalette.activeInk(for: colorScheme).opacity(0.85)
                                        : BraunPalette.mutedInk(for: colorScheme).opacity(0.68)
                                )
                            context.draw(context.resolve(text), at: labelPt, anchor: .center)
                        }
                    }
                }

                // Multi-layer overhead-left directional cast shadow across faceplate & ticks
                Circle()
                    .fill(BraunPalette.thumbBottom)
                    .frame(width: dialDiameter, height: dialDiameter)
                    .shadow(
                        color: BraunPalette.controlShadow,
                        radius: max(6.5, side * 0.095),
                        x: max(2.4, side * 0.048),
                        y: max(5.2, side * 0.088)
                    )
                    .shadow(
                        color: BraunPalette.controlContact.opacity(0.84),
                        radius: max(2.2, side * 0.032),
                        x: max(1.0, side * 0.018),
                        y: max(2.2, side * 0.036)
                    )

                // Subtle recessed collar seam beneath knob base
                Circle()
                    .strokeBorder(BraunPalette.wellRecess.opacity(0.9), lineWidth: max(1.5, dialDiameter * 0.03))
                    .frame(width: dialDiameter + 2.5, height: dialDiameter + 2.5)

                // Outer chamfered metallic skirt
                Circle()
                    .fill(
                        LinearGradient(
                            colors: [BraunPalette.thumbCrown, BraunPalette.thumbMid, BraunPalette.thumbBottom],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: dialDiameter, height: dialDiameter)
                    .overlay(
                        Circle()
                            .strokeBorder(
                                LinearGradient(
                                    colors: [Color.white.opacity(0.28), Color.black.opacity(0.65)],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                lineWidth: 1.0
                            )
                    )

                // Flat satin top face slightly inset from chamfered edge
                Circle()
                    .fill(
                        LinearGradient(
                            colors: [BraunPalette.thumbTop, BraunPalette.thumbMid, BraunPalette.thumbBottom.opacity(0.95)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: dialDiameter * 0.90, height: dialDiameter * 0.90)
                    .overlay(
                        Circle()
                            .strokeBorder(
                                LinearGradient(
                                    colors: [Color.white.opacity(0.14), Color.clear, Color.black.opacity(0.32)],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                lineWidth: 0.75
                            )
                    )

                // Crisp Braun-orange radial position notch
                Capsule()
                    .fill(BraunPalette.orange)
                    .frame(width: max(2.6, dialDiameter * 0.044), height: dialDiameter * 0.25)
                    .shadow(color: Color.black.opacity(0.45), radius: 0.8, x: 0, y: 0.4)
                    .offset(y: -dialDiameter * 0.285)
                    .rotationEffect(.degrees(angleDegrees))
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        if dragStartVolume == nil {
                            dragStartVolume = volume
                            lastTickStep = Int((volume * 20).rounded())
                            let dx0 = value.startLocation.x - center.x
                            let dy0 = value.startLocation.y - center.y
                            useCircularMode = hypot(dx0, dy0) >= dialDiameter * 0.24
                        }

                        let updated: Float
                        if useCircularMode == true {
                            let dx = value.location.x - center.x
                            let dy = value.location.y - center.y
                            if hypot(dx, dy) > 8 {
                                let deg = atan2(dx, -dy) * 180.0 / .pi
                                if abs(deg) > 150 {
                                    updated = volume < 0.5 ? 0.0 : 1.0
                                } else {
                                    let clampedDeg = min(max(deg, -135.0), 135.0)
                                    updated = Float((clampedDeg + 135.0) / 270.0)
                                }
                            } else {
                                updated = volume
                            }
                        } else {
                            let start = dragStartVolume ?? volume
                            let sensitivity = max(115.0, side * 0.9)
                            let delta = Float((-value.translation.height + value.translation.width * 0.35) / sensitivity)
                            updated = (start + delta).clamped(to: 0...1)
                        }

                        volume = updated
                        let tickStep = Int((updated * 20).rounded())
                        if tickStep != lastTickStep {
                            lastTickStep = tickStep
                            feedback.impactOccurred(intensity: 0.45)
                        }
                    }
                    .onEnded { _ in
                        dragStartVolume = nil
                        useCircularMode = nil
                    }
            )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Volume")
        .accessibilityValue("\(Int((volume * 100).rounded())) percent")
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment:
                volume = (volume + 0.05).clamped(to: 0...1)
            case .decrement:
                volume = (volume - 0.05).clamped(to: 0...1)
            @unknown default:
                break
            }
        }
    }
}

// MARK: - Micro-Perforated Speaker Grille (Tappable Spectrum Toggle)

struct BraunSpeakerGrille: View {
    var isActive: Bool = false
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 5.5, style: .continuous)

        Canvas { context, size in
            let dotDiameter: CGFloat = 1.9
            let spacingX: CGFloat = 4.1
            let spacingY: CGFloat = 3.9
            let cols = max(1, Int((size.width - 6) / spacingX))
            let rows = max(3, min(5, Int((size.height - 2) / spacingY)))

            let gridWidth = CGFloat(cols - 1) * spacingX + dotDiameter
            let gridHeight = CGFloat(rows - 1) * spacingY + dotDiameter
            let originX = (size.width - gridWidth) * 0.5
            let originY = (size.height - gridHeight) * 0.5
            let hiColor = BraunPalette.grilleHighlight(for: colorScheme)
            let holeColor = BraunPalette.grilleHole(for: colorScheme)

            for row in 0..<rows {
                for col in 0..<cols {
                    let x = originX + CGFloat(col) * spacingX
                    let y = originY + CGFloat(row) * spacingY
                    let highlightRect = CGRect(x: x, y: y + 0.55, width: dotDiameter, height: dotDiameter)
                    let holeRect = CGRect(x: x, y: y, width: dotDiameter, height: dotDiameter)
                    context.fill(Path(ellipseIn: highlightRect), with: .color(hiColor))
                    context.fill(Path(ellipseIn: holeRect), with: .color(holeColor))
                }
            }
        }
        .padding(.vertical, 2.5)
        .padding(.horizontal, 5)
        .background(
            shape
                .fill(
                    BraunPalette.grilleBg
                        .shadow(.inner(color: BraunPalette.innerShadow.opacity(0.85), radius: 2.6, x: 0.6, y: 1.5))
                )
                .overlay(
                    shape.fill(BraunPalette.orange.opacity(isActive ? (colorScheme == .dark ? 0.16 : 0.11) : 0))
                )
        )
        .overlay(
            shape
                .strokeBorder(
                    isActive
                        ? LinearGradient(
                            colors: [BraunPalette.orange.opacity(0.85), BraunPalette.orange.opacity(0.55)],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                        : LinearGradient(
                            colors: [BraunPalette.border, BraunPalette.wellRimLight],
                            startPoint: .top,
                            endPoint: .bottom
                        ),
                    lineWidth: isActive ? 1.15 : 0.85
                )
        )
        .animation(.easeOut(duration: 0.16), value: isActive)
    }
}

// MARK: - Live Frequency-Aligned Spectrum Analyzer (With Draggable EQ Handles)

struct BraunSpectrumAnalyzerView: View {
    let bandGains: [Float]
    let bandLabels: [String]
    let spectrumLevels: [Float]
    let isPlaying: Bool
    var range: ClosedRange<Float> = -12...12
    var columnSpacing: CGFloat = 1.5
    var scale: CGFloat = 1.0
    let onSetGain: (Float, Int) -> Void

    @Environment(\.colorScheme) private var colorScheme
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var activeBandIndex: Int? = nil
    @State private var lockedBandIndex: Int? = nil
    @State private var isPaintMode: Bool = false
    @State private var lastPaintedBand: Int? = nil
    @State private var zeroDetentBand: Int? = nil
    @State private var mutedDetentBand: Int? = nil

    var body: some View {
        let count = max(1, bandLabels.count)

        VStack(spacing: 7 * scale) {
            GeometryReader { geo in
                let width = geo.size.width
                let height = geo.size.height
                let thumbH = BraunFaderView.thumbHeight(for: height)
                let topY = thumbH * 0.5
                let travel = max(1, height - thumbH)
                let bottomY = topY + travel
                let colW = max(1, (width - CGFloat(count - 1) * columnSpacing) / CGFloat(count))
                let handleDiameter = min(21 * scale, max(12.5 * scale, colW * 0.56))
                let screenRadius = 7 * scale
                let screenShape = RoundedRectangle(cornerRadius: screenRadius, style: .continuous)

                let centerX: (Int) -> CGFloat = { idx in
                    CGFloat(idx) * (colW + columnSpacing) + colW * 0.5
                }
                let handleY: (Int) -> CGFloat = { idx in
                    let g = idx < bandGains.count ? bandGains[idx] : 0
                    let norm = CGFloat((g - range.lowerBound) / (range.upperBound - range.lowerBound))
                        .clamped(to: 0...1)
                    return topY + (1 - norm) * travel
                }

                ZStack {
                    // Recessed LCD scope well matching SevenSegmentClockView
                    screenShape
                        .fill(
                            LinearGradient(
                                colors: [BraunPalette.lcdTop, BraunPalette.lcdMid, BraunPalette.lcdBottom],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                            .shadow(.inner(color: BraunPalette.innerShadow, radius: 4.5 * scale, x: 1.2 * scale, y: 2.8 * scale))
                            .shadow(.inner(color: Color.black.opacity(colorScheme == .dark ? 0.55 : 0.14), radius: 1.4 * scale, x: 0, y: 0.9 * scale))
                        )

                    // Gridlines, live FFT spectrum fill/trace, and smooth target EQ curve
                    Canvas { context, size in
                        let ink = BraunPalette.lcdSegmentOn(for: colorScheme)

                        // Horizontal dashed grid aligned with +12, +6, 0, -6, OFF
                        for idx in 0..<5 {
                            let frac = CGFloat(idx) / 4.0
                            let y = topY + frac * travel
                            let isZero = idx == 2
                            var line = Path()
                            line.move(to: CGPoint(x: 4, y: y))
                            line.addLine(to: CGPoint(x: size.width - 4, y: y))
                            context.stroke(
                                line,
                                with: .color(ink.opacity(isZero ? 0.28 : 0.14)),
                                style: StrokeStyle(
                                    lineWidth: isZero ? 1.0 * scale : 0.75 * scale,
                                    dash: isZero ? [] : [3 * scale, 3 * scale]
                                )
                            )
                        }

                        // Vertical frequency guide lines directly above each Hz label
                        for i in 0..<count {
                            let x = centerX(i)
                            let isFocused = activeBandIndex == i
                            var vLine = Path()
                            vLine.move(to: CGPoint(x: x, y: 4))
                            vLine.addLine(to: CGPoint(x: x, y: size.height - 4))
                            context.stroke(
                                vLine,
                                with: .color(isFocused ? BraunPalette.orange.opacity(0.45) : ink.opacity(0.11)),
                                style: StrokeStyle(
                                    lineWidth: isFocused ? 1.1 * scale : 0.65 * scale,
                                    dash: isFocused ? [] : [2 * scale, 3 * scale]
                                )
                            )
                        }

                        // Live real-time FFT spectrum polygon + crisp top trace
                        if spectrumLevels.count >= 2 {
                            var specPts: [CGPoint] = []
                            specPts.reserveCapacity(spectrumLevels.count)
                            let denom = CGFloat(spectrumLevels.count - 1)
                            for i in 0..<spectrumLevels.count {
                                let u = CGFloat(i) / denom
                                let x = u * size.width
                                let lvl = CGFloat(spectrumLevels[i]).clamped(to: 0...1)
                                let y = bottomY - lvl * travel
                                specPts.append(CGPoint(x: x, y: y))
                            }

                            let tracePath = Self.smoothCurve(through: specPts)
                            var fillPath = tracePath
                            fillPath.addLine(to: CGPoint(x: size.width, y: bottomY))
                            fillPath.addLine(to: CGPoint(x: 0, y: bottomY))
                            fillPath.closeSubpath()

                            let fillColors: [Color] = colorScheme == .dark
                                ? [Color(hex: 0xB8E0BE, opacity: 0.36), Color(hex: 0x8EC498, opacity: 0.14), Color(hex: 0x6AA375, opacity: 0.02)]
                                : [Color(hex: 0x1C201B, opacity: 0.34), Color(hex: 0x1C201B, opacity: 0.14), Color(hex: 0x1C201B, opacity: 0.03)]
                            context.fill(
                                fillPath,
                                with: .linearGradient(
                                    Gradient(colors: fillColors),
                                    startPoint: CGPoint(x: 0, y: topY),
                                    endPoint: CGPoint(x: 0, y: bottomY)
                                )
                            )

                            let traceColor = colorScheme == .dark
                                ? Color(hex: 0xDCF0DC, opacity: 0.92)
                                : Color(hex: 0x1C201B, opacity: 0.84)
                            if colorScheme == .dark {
                                context.stroke(
                                    tracePath,
                                    with: .color(Color(hex: 0x95E09D, opacity: 0.28)),
                                    style: StrokeStyle(lineWidth: 4.0 * scale, lineCap: .round, lineJoin: .round)
                                )
                            }
                            context.stroke(
                                tracePath,
                                with: .color(traceColor),
                                style: StrokeStyle(lineWidth: 1.65 * scale, lineCap: .round, lineJoin: .round)
                            )
                        }

                        // Target EQ envelope spline passing smoothly through all 12 handle centers
                        let handlePts = (0..<count).map { CGPoint(x: centerX($0), y: handleY($0)) }
                        let eqPath = Self.monotoneCurve(through: handlePts)
                        context.stroke(
                            eqPath,
                            with: .color(Color.black.opacity(colorScheme == .dark ? 0.50 : 0.16)),
                            style: StrokeStyle(lineWidth: 2.2 * scale, lineCap: .round, lineJoin: .round)
                        )
                        context.stroke(
                            eqPath,
                            with: .color(BraunPalette.orange.opacity(0.86)),
                            style: StrokeStyle(lineWidth: 1.6 * scale, lineCap: .round, lineJoin: .round)
                        )
                    }
                    .clipShape(screenShape)

                    // Outer recessed bevel rim highlight
                    screenShape
                        .strokeBorder(
                            LinearGradient(
                                colors: [BraunPalette.lcdBorder, BraunPalette.lcdBorder.opacity(0.72), BraunPalette.wellRimLight],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            ),
                            lineWidth: 1.15
                        )
                        .allowsHitTesting(false)

                    // Subtle LCD corner indicators (active band readout on left, LIVE/PAUSED on right)
                    HStack {
                        if let idx = activeBandIndex, idx < bandGains.count, idx < bandLabels.count {
                            let g = bandGains[idx]
                            let val = g <= BrownBandCurve.muteThresholdDB ? "OFF" : String(format: "%+.1f dB", g)
                            Text("\(bandLabels[idx]) Hz · \(val)")
                                .font(BraunTypography.scaleLabel(size: 7.0 * scale, weight: .bold))
                                .monospacedDigit()
                                .foregroundStyle(BraunPalette.lcdSegmentOn(for: colorScheme).opacity(0.78))
                        }
                        Spacer()
                        Text(isPlaying ? "FFT · LIVE" : "FFT · OFF")
                            .font(BraunTypography.scaleLabel(size: 6.6 * scale, weight: .bold))
                            .tracking(0.5)
                            .foregroundStyle(BraunPalette.lcdSegmentOn(for: colorScheme).opacity(0.52))
                    }
                    .padding(.horizontal, 7 * scale)
                    .padding(.top, 4 * scale)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                    .allowsHitTesting(false)

                    // 12 tactile draggable handles placed exactly where each fader cap rests
                    ForEach(0..<count, id: \.self) { index in
                        let g = index < bandGains.count ? bandGains[index] : 0
                        let isOff = g <= BrownBandCurve.muteThresholdDB
                        let isActive = activeBandIndex == index

                        analyzerHandle(diameter: handleDiameter, isOff: isOff, isActive: isActive)
                            .position(x: centerX(index), y: handleY(index))
                            .allowsHitTesting(false)
                    }
                }
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { value in
                            let startIdx = Self.bandIndex(forX: value.startLocation.x, count: count, colW: colW, spacing: columnSpacing)
                            if lockedBandIndex == nil {
                                lockedBandIndex = startIdx
                                lastPaintedBand = startIdx
                                isPaintMode = false
                            }
                            if !isPaintMode && abs(value.translation.width) > colW * 0.58 {
                                isPaintMode = true
                            }

                            let targetIdx = isPaintMode
                                ? Self.bandIndex(forX: value.location.x, count: count, colW: colW, spacing: columnSpacing)
                                : (lockedBandIndex ?? startIdx)

                            let mapped = mappedGain(forY: value.location.y, thumbH: thumbH, travel: travel, band: targetIdx)

                            if isPaintMode, let prev = lastPaintedBand, abs(targetIdx - prev) > 1 {
                                let prevGain = prev < bandGains.count ? bandGains[prev] : mapped
                                let step = targetIdx > prev ? 1 : -1
                                let dist = abs(targetIdx - prev)
                                var cur = prev + step
                                var k = 1
                                while cur != targetIdx {
                                    let t = Float(k) / Float(dist)
                                    onSetGain(prevGain + (mapped - prevGain) * t, cur)
                                    cur += step
                                    k += 1
                                }
                            }

                            onSetGain(mapped, targetIdx)
                            activeBandIndex = targetIdx
                            lastPaintedBand = targetIdx
                        }
                        .onEnded { _ in
                            activeBandIndex = nil
                            lockedBandIndex = nil
                            lastPaintedBand = nil
                            isPaintMode = false
                            zeroDetentBand = nil
                            mutedDetentBand = nil
                        }
                )
            }

            // Bottom frequency labels pinned to exact fader column centers
            HStack(spacing: columnSpacing) {
                ForEach(0..<count, id: \.self) { index in
                    Text(bandLabels[index])
                        .font(BraunTypography.scaleLabel(size: 8.8 * scale, weight: .semibold))
                        .foregroundStyle(activeBandIndex == index ? BraunPalette.orange : BraunPalette.mutedLabel)
                        .monospacedDigit()
                        .lineLimit(1)
                        .minimumScaleFactor(0.65)
                        .frame(maxWidth: .infinity)
                        .frame(height: 11 * scale)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Live spectrum analyzer and 12-band equalizer")
        .accessibilityHint("Tap the speaker grille to switch back to vertical faders")
    }

    private func analyzerHandle(diameter: CGFloat, isOff: Bool, isActive: Bool) -> some View {
        let d = isActive ? diameter * 1.18 : diameter
        return ZStack {
            Circle()
                .fill(BraunPalette.thumbBottom)
                .frame(width: d, height: d)
                .shadow(
                    color: BraunPalette.controlShadow,
                    radius: (isActive ? 5.0 : 3.2) * scale,
                    x: 1.0 * scale,
                    y: (isActive ? 3.8 : 2.6) * scale
                )
                .shadow(
                    color: BraunPalette.controlContact,
                    radius: 1.0 * scale,
                    x: 0.2 * scale,
                    y: 1.0 * scale
                )

            Circle()
                .fill(
                    LinearGradient(
                        colors: [BraunPalette.thumbCrown, BraunPalette.thumbMid, BraunPalette.thumbBottom],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )
                .frame(width: d, height: d)
                .overlay(
                    Circle()
                        .strokeBorder(
                            LinearGradient(
                                colors: [
                                    isActive ? BraunPalette.orangeBright : Color.white.opacity(0.32),
                                    Color.black.opacity(0.60)
                                ],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            ),
                            lineWidth: isActive ? 1.4 : 0.85
                        )
                )

            Circle()
                .fill(isOff ? BraunPalette.orange.opacity(0.38) : BraunPalette.orange)
                .frame(width: max(4, d * 0.36), height: max(4, d * 0.36))
        }
        .animation(.easeOut(duration: 0.08), value: isActive)
    }

    private func mappedGain(forY y: CGFloat, thumbH: CGFloat, travel: CGFloat, band: Int) -> Float {
        let rawNorm = 1 - ((y - thumbH * 0.5) / travel)
        let clampedNorm = Float(rawNorm.clamped(to: 0...1))
        var mapped = range.lowerBound + clampedNorm * (range.upperBound - range.lowerBound)

        if mapped <= -11.65 {
            mapped = range.lowerBound
            if mutedDetentBand != band {
                mutedDetentBand = band
                feedback.impactOccurred(intensity: 0.45)
            }
        } else if mutedDetentBand == band {
            mutedDetentBand = nil
        }

        if !isPaintMode && abs(mapped) < 0.42 {
            mapped = 0
            if zeroDetentBand != band {
                zeroDetentBand = band
                feedback.impactOccurred(intensity: 0.60)
            }
        } else if zeroDetentBand == band {
            zeroDetentBand = nil
        }

        return mapped
    }

    private static func bandIndex(forX x: CGFloat, count: Int, colW: CGFloat, spacing: CGFloat) -> Int {
        let stride = max(1, colW + spacing)
        let raw = Int(floor((x + spacing * 0.5) / stride))
        return min(max(raw, 0), count - 1)
    }

    /// Monotone cubic Hermite spline (Fritsch-Carlson): passes directly through every handle
    /// without overshooting past +12 dB or below OFF on sharp solo peaks.
    private static func monotoneCurve(through pts: [CGPoint]) -> Path {
        var path = Path()
        let n = pts.count
        guard n > 0 else { return path }
        path.move(to: pts[0])
        guard n > 1 else { return path }
        if n == 2 {
            path.addLine(to: pts[1])
            return path
        }

        var dx = [CGFloat](repeating: 1, count: n - 1)
        var slope = [CGFloat](repeating: 0, count: n - 1)
        for i in 0..<(n - 1) {
            dx[i] = max(0.001, pts[i + 1].x - pts[i].x)
            slope[i] = (pts[i + 1].y - pts[i].y) / dx[i]
        }

        var m = [CGFloat](repeating: 0, count: n)
        m[0] = slope[0]
        m[n - 1] = slope[n - 2]
        for i in 1..<(n - 1) {
            if slope[i - 1] * slope[i] <= 0 {
                m[i] = 0
            } else {
                m[i] = (slope[i - 1] + slope[i]) * 0.5
            }
        }

        for i in 0..<(n - 1) {
            if abs(slope[i]) < 1e-6 {
                m[i] = 0
                m[i + 1] = 0
            } else {
                let a = m[i] / slope[i]
                let b = m[i + 1] / slope[i]
                let sumSq = a * a + b * b
                if sumSq > 9.0 {
                    let tau = 3.0 / sqrt(sumSq)
                    m[i] = tau * a * slope[i]
                    m[i + 1] = tau * b * slope[i]
                }
            }
        }

        for i in 0..<(n - 1) {
            let h = dx[i] / 3.0
            let c1 = CGPoint(x: pts[i].x + h, y: pts[i].y + m[i] * h)
            let c2 = CGPoint(x: pts[i + 1].x - h, y: pts[i + 1].y - m[i + 1] * h)
            path.addCurve(to: pts[i + 1], control1: c1, control2: c2)
        }
        return path
    }

    private static func smoothCurve(through pts: [CGPoint]) -> Path {
        var path = Path()
        guard let first = pts.first else { return path }
        path.move(to: first)
        guard pts.count > 1 else { return path }
        if pts.count == 2 {
            path.addLine(to: pts[1])
            return path
        }
        for i in 1..<(pts.count - 1) {
            let mid = CGPoint(
                x: (pts[i].x + pts[i + 1].x) * 0.5,
                y: (pts[i].y + pts[i + 1].y) * 0.5
            )
            path.addQuadCurve(to: mid, control: pts[i])
        }
        if let last = pts.last {
            path.addQuadCurve(to: last, control: pts[pts.count - 1])
        }
        return path
    }
}

// MARK: - Simplified Tactile Power Button (No LED dot, No ON/OFF text)

struct BraunPowerSwitch: View {
    let isOn: Bool
    var hasError: Bool = false
    var scale: CGFloat = 1.0
    let action: () -> Void

    @State private var feedback = UIImpactFeedbackGenerator(style: .medium)

    var body: some View {
        let cornerRadius = 11 * scale

        Button {
            feedback.impactOccurred(intensity: isOn ? 0.6 : 0.9)
            action()
        } label: {
            BraunPanel(
                cornerRadius: cornerRadius,
                accentTint: isOn ? BraunPalette.orange.opacity(0.08) : .clear,
                accentBorder: isOn ? BraunPalette.orange.opacity(0.55) : (hasError ? BraunPalette.orange.opacity(0.75) : nil)
            ) {
                GeometryReader { geo in
                    let labelH = 12 * scale
                    let padV = 7 * scale
                    let avail = max(28, min(geo.size.width - 18 * scale, geo.size.height - labelH - padV * 2 - 4 * scale))
                    let wellSize = min(64 * scale, avail)
                    let buttonSize = wellSize * 0.82

                    VStack(spacing: 4 * scale) {
                        Spacer(minLength: 0)

                        ZStack {
                            // Deep recessed chamfered circular bezel well
                            Circle()
                                .fill(
                                    BraunPalette.wellRecess
                                        .shadow(.inner(color: BraunPalette.innerShadow, radius: 3.4 * scale, x: 1.0 * scale, y: 2.2 * scale))
                                )
                                .frame(width: wellSize, height: wellSize)
                                .overlay(
                                    Circle()
                                        .strokeBorder(
                                            LinearGradient(
                                                colors: [Color.black.opacity(0.24), BraunPalette.wellRimLight],
                                                startPoint: .topLeading,
                                                endPoint: .bottomTrailing
                                            ),
                                            lineWidth: 1.1
                                        )
                                )

                            // Tactile circular plunger: raised matte charcoal (OFF) vs depressed glowing orange (ON)
                            Circle()
                                .fill(
                                    isOn
                                        ? AnyShapeStyle(
                                            LinearGradient(
                                                colors: [BraunPalette.orangeBright, BraunPalette.orange, BraunPalette.orangeDeep],
                                                startPoint: .topLeading,
                                                endPoint: .bottomTrailing
                                            )
                                        )
                                        : AnyShapeStyle(
                                            LinearGradient(
                                                colors: [BraunPalette.thumbCrown, BraunPalette.thumbMid, BraunPalette.thumbBottom],
                                                startPoint: .topLeading,
                                                endPoint: .bottomTrailing
                                            )
                                        )
                                )
                                .frame(width: buttonSize, height: buttonSize)
                                .overlay(
                                    Circle()
                                        .inset(by: 0.9)
                                        .strokeBorder(
                                            LinearGradient(
                                                colors: [Color.white.opacity(isOn ? 0.36 : 0.22), Color.black.opacity(isOn ? 0.22 : 0.45)],
                                                startPoint: .topLeading,
                                                endPoint: .bottomTrailing
                                            ),
                                            lineWidth: 1.0
                                        )
                                )
                                .shadow(
                                    color: isOn ? BraunPalette.orange.opacity(0.62) : BraunPalette.controlShadow,
                                    radius: isOn ? 8.5 * scale : 5.0 * scale,
                                    x: isOn ? 0.5 * scale : 1.5 * scale,
                                    y: isOn ? 1.5 * scale : 4.2 * scale
                                )
                                .shadow(
                                    color: BraunPalette.controlContact.opacity(isOn ? 0.45 : 0.85),
                                    radius: isOn ? 1.0 * scale : 1.6 * scale,
                                    x: 0,
                                    y: isOn ? 0.7 * scale : 1.6 * scale
                                )
                                .offset(y: isOn ? 1.0 * scale : -0.4 * scale)
                                .scaleEffect(isOn ? 0.96 : 1.0)

                            Image(systemName: "power")
                                .font(.system(size: buttonSize * 0.40, weight: .bold))
                                .foregroundStyle(isOn ? Color.white : Color.white.opacity(0.45))
                                .offset(y: isOn ? 1.0 * scale : -0.4 * scale)
                        }

                        Spacer(minLength: 0)

                        Text(hasError && !isOn ? "RETRY" : "POWER")
                            .font(BraunTypography.moduleTitle(size: 8.6 * scale))
                            .tracking(0.8)
                            .foregroundStyle(hasError && !isOn ? BraunPalette.orange : BraunPalette.mutedLabel)
                            .lineLimit(1)
                            .frame(height: labelH)
                    }
                    .padding(.vertical, padV)
                    .frame(width: geo.size.width, height: geo.size.height)
                }
            }
            .contentShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
            .animation(.easeOut(duration: 0.16), value: isOn)
        }
        .buttonStyle(PowerPressStyle())
        .accessibilityLabel("Power")
        .accessibilityValue(isOn ? "On" : "Off")
        .accessibilityAddTraits(.isToggle)
    }
}

private struct PowerPressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.975 : 1.0)
            .animation(.easeOut(duration: 0.08), value: configuration.isPressed)
    }
}

private extension Comparable {
    func clamped(to range: ClosedRange<Self>) -> Self {
        min(max(self, range.lowerBound), range.upperBound)
    }
}
