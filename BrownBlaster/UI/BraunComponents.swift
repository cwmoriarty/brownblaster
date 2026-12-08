import SwiftUI
import UIKit

enum BraunPalette {
    static let chassis = Color.dynamic(light: 0xEDEAE2, dark: 0x141517)
    static let panel = Color.dynamic(light: 0xF5F2EB, dark: 0x1D1F23)
    static let panelHighlight = Color.dynamic(light: 0xFFFFFF, lightAlpha: 0.75, dark: 0xFFFFFF, darkAlpha: 0.06)
    static let border = Color.dynamic(light: 0xD4D0C7, dark: 0x2E3137)
    static let charcoal = Color.dynamic(light: 0x2A2A2A, dark: 0xECE9E2)
    static let mutedLabel = Color.dynamic(light: 0x5A5751, dark: 0x9B978F)
    static let orange = Color.dynamic(light: 0xE8541E, dark: 0xF05D26)
    static let lcdInset = Color.dynamic(light: 0xCFD3C9, dark: 0x17201B)
    static let lcdBorder = Color.dynamic(light: 0xBEB9AE, dark: 0x2A352F)
    static let amberLED = Color.dynamic(light: 0xF5A623, dark: 0xF7AD2B)
    static let inactiveLED = Color.dynamic(light: 0xBEB9AE, dark: 0x2F3339)

    static let trackSlot = Color.dynamic(light: 0x2A2A2A, dark: 0x0B0C0E)
    static let grilleHole = Color.dynamic(light: 0x2A2A2A, lightAlpha: 0.88, dark: 0x090A0C, darkAlpha: 0.94)
    static let grilleHighlight = Color.dynamic(light: 0xFFFFFF, lightAlpha: 0.65, dark: 0xFFFFFF, darkAlpha: 0.08)

    static let thumbTop = Color.dynamic(light: 0x3C3C3C, dark: 0x454950)
    static let thumbMid = Color.dynamic(light: 0x2A2A2A, dark: 0x2E3137)
    static let thumbBottom = Color.dynamic(light: 0x232323, dark: 0x1C1E22)
    static let wellShadow = Color.dynamic(light: 0xBEB9AE, dark: 0x101114)

    static func activeInk(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0xECE9E2) : Color(hex: 0x2A2A2A)
    }

    static func mutedInk(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0x9B978F) : Color(hex: 0x5A5751)
    }

    static func grilleHole(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0x090A0C, opacity: 0.94) : Color(hex: 0x2A2A2A, opacity: 0.88)
    }

    static func grilleHighlight(for scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0xFFFFFF, opacity: 0.08) : Color(hex: 0xFFFFFF, opacity: 0.65)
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

struct BraunPanel<Content: View>: View {
    var cornerRadius: CGFloat = 10
    @ViewBuilder var content: () -> Content

    var body: some View {
        content()
            .background(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(BraunPalette.panel)
                    .shadow(color: BraunPalette.panelHighlight, radius: 0.5, x: 0, y: 1)
            )
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(BraunPalette.border, lineWidth: 1)
            )
    }
}

struct BraunThemeToggleButton: View {
    @Binding var mode: AppThemeMode
    var scale: CGFloat = 1.0

    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        Button {
            feedback.impactOccurred(intensity: 0.55)
            mode = mode.next
        } label: {
            HStack(spacing: 5 * scale) {
                Image(systemName: mode.symbolName)
                    .font(.system(size: 10.5 * scale, weight: .semibold))
                    .foregroundStyle(mode == .system ? BraunPalette.mutedLabel : BraunPalette.orange)

                Text(mode.label)
                    .font(.system(size: 9.5 * scale, weight: .semibold, design: .monospaced))
                    .tracking(0.5)
                    .foregroundStyle(BraunPalette.charcoal)
            }
            .padding(.horizontal, 9 * scale)
            .frame(height: 28 * scale)
            .background(
                RoundedRectangle(cornerRadius: 6 * scale, style: .continuous)
                    .fill(BraunPalette.panel)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 6 * scale, style: .continuous)
                    .strokeBorder(BraunPalette.border, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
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

struct BraunFaderView: View {
    @Binding var gain: Float
    let label: String
    var range: ClosedRange<Float> = -12...12
    var scale: CGFloat = 1.0

    @Environment(\.colorScheme) private var colorScheme
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var wasInZeroDetent = false

    var body: some View {
        VStack(spacing: 5 * scale) {
            GeometryReader { geo in
                let height = geo.size.height
                let width = geo.size.width
                let thumbHeight = min(38, max(18, height * 0.125))
                let thumbWidth = min(36, max(15, width * 0.72))
                let trackWidth = min(7.5, max(4.5, width * 0.16))
                let travel = max(1, height - thumbHeight)
                let normalized = CGFloat((gain - range.lowerBound) / (range.upperBound - range.lowerBound))
                    .clamped(to: 0...1)
                let thumbCenterY = (1 - normalized) * travel + thumbHeight * 0.5

                ZStack {
                    Canvas { context, size in
                        let tickCount = 11
                        let topY = thumbHeight * 0.5
                        let usable = max(1, size.height - thumbHeight)
                        let centerX = size.width * 0.5
                        let halfSpan = min(16, size.width * 0.42)
                        let inner = trackWidth * 0.5 + 2.2

                        guard halfSpan > inner + 1.5 else { return }

                        for idx in 0..<tickCount {
                            let fraction = CGFloat(idx) / CGFloat(tickCount - 1)
                            let y = topY + fraction * usable
                            let isCenter = idx == tickCount / 2
                            let outer = isCenter ? halfSpan : max(inner + 1.5, halfSpan * 0.78)

                            var leftTick = Path()
                            leftTick.move(to: CGPoint(x: centerX - outer, y: y))
                            leftTick.addLine(to: CGPoint(x: centerX - inner, y: y))

                            var rightTick = Path()
                            rightTick.move(to: CGPoint(x: centerX + inner, y: y))
                            rightTick.addLine(to: CGPoint(x: centerX + outer, y: y))

                            let style = StrokeStyle(
                                lineWidth: isCenter ? 1.3 * scale : 0.9 * scale,
                                lineCap: .butt,
                                dash: isCenter ? [] : [1.8, 1.4]
                            )
                            let color = isCenter
                                ? BraunPalette.activeInk(for: colorScheme).opacity(0.78)
                                : BraunPalette.mutedInk(for: colorScheme).opacity(0.5)
                            context.stroke(leftTick, with: .color(color), style: style)
                            context.stroke(rightTick, with: .color(color), style: style)
                        }
                    }

                    Capsule()
                        .fill(BraunPalette.trackSlot)
                        .frame(width: trackWidth, height: max(12, height - thumbHeight * 0.5))
                        .overlay(
                            Capsule()
                                .strokeBorder(BraunPalette.border.opacity(0.65), lineWidth: 0.75)
                        )

                    ZStack {
                        RoundedRectangle(cornerRadius: 4 * scale, style: .continuous)
                            .fill(
                                LinearGradient(
                                    colors: [BraunPalette.thumbTop, BraunPalette.thumbMid, BraunPalette.thumbBottom],
                                    startPoint: .top,
                                    endPoint: .bottom
                                )
                            )
                            .overlay(
                                RoundedRectangle(cornerRadius: 4 * scale, style: .continuous)
                                    .strokeBorder(Color.black.opacity(0.55), lineWidth: 0.8)
                            )
                            .overlay(alignment: .top) {
                                RoundedRectangle(cornerRadius: 3 * scale, style: .continuous)
                                    .fill(Color.white.opacity(0.20))
                                    .frame(height: 1)
                                    .padding(.horizontal, 2)
                                    .padding(.top, 1)
                            }
                            .shadow(color: Color.black.opacity(0.32), radius: 2.5, x: 0, y: 1.5)

                        Rectangle()
                            .fill(BraunPalette.orange)
                            .frame(width: max(6, thumbWidth - 4), height: max(2, 2 * scale))
                    }
                    .frame(width: thumbWidth, height: thumbHeight)
                    .position(x: width * 0.5, y: thumbCenterY)
                }
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { value in
                            let rawNorm = 1 - ((value.location.y - thumbHeight * 0.5) / travel)
                            let clampedNorm = Float(rawNorm.clamped(to: 0...1))
                            var mapped = range.lowerBound + clampedNorm * (range.upperBound - range.lowerBound)

                            let inDetent = abs(mapped) < 0.4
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
                .font(.system(size: 9.5 * scale, weight: .semibold, design: .rounded))
                .foregroundStyle(BraunPalette.mutedLabel)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(label) Hz EQ band")
        .accessibilityValue(String(format: "%+.1f dB", gain))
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
}

struct BraunRotaryKnob: View {
    @Binding var volume: Float

    @Environment(\.colorScheme) private var colorScheme
    @State private var dragStartVolume: Float?
    @State private var useCircularMode: Bool?
    @State private var lastTickStep: Int = -1
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            let dialDiameter = side * 0.72
            let center = CGPoint(x: geo.size.width * 0.5, y: geo.size.height * 0.5)
            let angleDegrees = -135.0 + Double(volume.clamped(to: 0...1)) * 270.0

            ZStack {
                Canvas { context, size in
                    let c = CGPoint(x: size.width * 0.5, y: size.height * 0.5)
                    let outerR = side * 0.48
                    let innerMinorR = side * 0.415
                    let innerMajorR = side * 0.395
                    let totalTicks = 20
                    let activeThreshold = Int((volume.clamped(to: 0...1) * Float(totalTicks)).rounded())
                    let tickScale = max(1.0, side / 120.0)

                    for step in 0...totalTicks {
                        let deg = -135.0 + (Double(step) / Double(totalTicks)) * 270.0
                        let rad = (deg - 90.0) * .pi / 180.0
                        let isMajor = step.isMultiple(of: 5)
                        let r0 = isMajor ? innerMajorR : innerMinorR
                        let p0 = CGPoint(x: c.x + cos(rad) * r0, y: c.y + sin(rad) * r0)
                        let p1 = CGPoint(x: c.x + cos(rad) * outerR, y: c.y + sin(rad) * outerR)

                        var path = Path()
                        path.move(to: p0)
                        path.addLine(to: p1)

                        let isActive = step <= activeThreshold
                        let color = isActive
                            ? BraunPalette.activeInk(for: colorScheme)
                            : BraunPalette.mutedInk(for: colorScheme).opacity(0.42)
                        context.stroke(
                            path,
                            with: .color(color),
                            style: StrokeStyle(
                                lineWidth: (isMajor ? 1.6 : 1.0) * tickScale,
                                lineCap: .round
                            )
                        )
                    }
                }

                Circle()
                    .fill(BraunPalette.wellShadow.opacity(0.75))
                    .frame(width: dialDiameter + 6, height: dialDiameter + 6)

                Circle()
                    .fill(
                        LinearGradient(
                            colors: [BraunPalette.thumbTop, BraunPalette.thumbMid, BraunPalette.thumbBottom],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: dialDiameter, height: dialDiameter)
                    .overlay(
                        Circle()
                            .strokeBorder(Color.white.opacity(0.16), lineWidth: 1)
                    )
                    .shadow(color: Color.black.opacity(0.35), radius: 4, x: 0, y: 2)

                Capsule()
                    .fill(BraunPalette.orange)
                    .frame(width: max(2.6, dialDiameter * 0.036), height: dialDiameter * 0.28)
                    .offset(y: -dialDiameter * 0.26)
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

struct BraunSpeakerGrille: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        Canvas { context, size in
            let dotDiameter: CGFloat = 3.0
            let spacingX: CGFloat = 6.5
            let spacingY: CGFloat = 6.0
            let cols = max(1, Int((size.width - 8) / spacingX))
            let rows = max(2, min(4, Int((size.height - 4) / spacingY)))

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
                    let highlightRect = CGRect(x: x, y: y + 0.6, width: dotDiameter, height: dotDiameter)
                    let holeRect = CGRect(x: x, y: y, width: dotDiameter, height: dotDiameter)
                    context.fill(Path(ellipseIn: highlightRect), with: .color(hiColor))
                    context.fill(Path(ellipseIn: holeRect), with: .color(holeColor))
                }
            }
        }
        .padding(.vertical, 3)
        .padding(.horizontal, 6)
        .background(
            RoundedRectangle(cornerRadius: 6, style: .continuous)
                .fill(BraunPalette.panel.opacity(0.7))
        )
        .overlay(
            RoundedRectangle(cornerRadius: 6, style: .continuous)
                .strokeBorder(BraunPalette.border, lineWidth: 1)
        )
    }
}

struct BraunPowerSwitch: View {
    let isOn: Bool
    var hasError: Bool = false
    var scale: CGFloat = 1.0
    let action: () -> Void

    @State private var feedback = UIImpactFeedbackGenerator(style: .medium)

    var body: some View {
        let cornerRadius = 10 * scale
        let buttonSize = 46.0 * scale
        let ledSize = 7.0 * scale

        Button {
            feedback.impactOccurred(intensity: isOn ? 0.6 : 0.9)
            action()
        } label: {
            VStack(spacing: 6 * scale) {
                Circle()
                    .fill(isOn ? BraunPalette.amberLED : (hasError ? BraunPalette.orange : BraunPalette.inactiveLED))
                    .frame(width: ledSize, height: ledSize)
                    .overlay(Circle().strokeBorder(Color.black.opacity(0.28), lineWidth: 0.7))
                    .shadow(color: isOn ? BraunPalette.amberLED.opacity(0.9) : .clear, radius: isOn ? 5 * scale : 0)

                ZStack {
                    Circle()
                        .fill(BraunPalette.wellShadow)
                        .frame(width: buttonSize + 8 * scale, height: buttonSize + 8 * scale)

                    Circle()
                        .fill(
                            isOn
                                ? AnyShapeStyle(LinearGradient(
                                    colors: [BraunPalette.orange.opacity(0.88), BraunPalette.orange],
                                    startPoint: .top,
                                    endPoint: .bottom))
                                : AnyShapeStyle(LinearGradient(
                                    colors: [BraunPalette.thumbTop, BraunPalette.thumbMid, BraunPalette.thumbBottom],
                                    startPoint: .top,
                                    endPoint: .bottom))
                        )
                        .frame(width: buttonSize, height: buttonSize)
                        .overlay(Circle().strokeBorder(Color.white.opacity(isOn ? 0.22 : 0.12), lineWidth: 1))
                        .shadow(
                            color: isOn ? BraunPalette.orange.opacity(0.65) : Color.black.opacity(0.35),
                            radius: isOn ? 10 * scale : 2.5 * scale,
                            x: 0,
                            y: isOn ? 0 : 1.5 * scale
                        )

                    Image(systemName: "power")
                        .font(.system(size: 19 * scale, weight: .bold))
                        .foregroundStyle(isOn ? Color.white : Color.white.opacity(0.55))
                }
                .scaleEffect(isOn ? 0.96 : 1.0)

                Text(isOn ? "ON" : (hasError ? "RETRY" : "OFF"))
                    .font(.system(size: 10.5 * scale, weight: .bold, design: .monospaced))
                    .tracking(1.2)
                    .foregroundStyle(isOn || hasError ? BraunPalette.orange : BraunPalette.mutedLabel)
                    .contentTransition(.numericText())
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding(.vertical, 5 * scale)
            .background(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(BraunPalette.panel)
                    .overlay(
                        RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                            .fill(BraunPalette.orange.opacity(isOn ? 0.12 : 0))
                    )
            )
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(isOn ? BraunPalette.orange.opacity(0.7) : BraunPalette.border, lineWidth: isOn ? 1.5 : 1)
            )
            .contentShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
            .animation(.easeOut(duration: 0.18), value: isOn)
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
            .scaleEffect(configuration.isPressed ? 0.97 : 1.0)
            .animation(.easeOut(duration: 0.08), value: configuration.isPressed)
    }
}

private extension Comparable {
    func clamped(to range: ClosedRange<Self>) -> Self {
        min(max(self, range.lowerBound), range.upperBound)
    }
}
