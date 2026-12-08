import SwiftUI
import UIKit

enum BraunPalette {
    static let chassis = Color(hex: 0xEDEAE2)
    static let panel = Color(hex: 0xF5F2EB)
    static let border = Color(hex: 0xD4D0C7)
    static let charcoal = Color(hex: 0x2A2A2A)
    static let mutedLabel = Color(hex: 0x5A5751)
    static let orange = Color(hex: 0xE8541E)
    static let lcdInset = Color(hex: 0xCFD3C9)
    static let amberLED = Color(hex: 0xF5A623)

    static let thumbTop = Color(hex: 0x3C3C3C)
    static let thumbBottom = Color(hex: 0x232323)
    static let wellShadow = Color(hex: 0xBEB9AE)
}

extension Color {
    init(hex: UInt32, opacity: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: opacity)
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
                    .shadow(color: Color.white.opacity(0.75), radius: 0.5, x: 0, y: 1)
            )
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .strokeBorder(BraunPalette.border, lineWidth: 1)
            )
    }
}

struct BraunFaderView: View {
    @Binding var gain: Float
    let label: String
    var range: ClosedRange<Float> = -12...12

    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var wasInZeroDetent = false

    var body: some View {
        VStack(spacing: 5) {
            GeometryReader { geo in
                let height = geo.size.height
                let width = geo.size.width
                let thumbHeight = min(26, max(18, height * 0.14))
                let thumbWidth = min(24, max(16, width * 0.74))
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
                        let halfSpan = min(11, size.width * 0.42)

                        for idx in 0..<tickCount {
                            let fraction = CGFloat(idx) / CGFloat(tickCount - 1)
                            let y = topY + fraction * usable
                            let isCenter = idx == tickCount / 2
                            let outer = isCenter ? halfSpan : halfSpan * 0.78
                            let inner: CGFloat = 4.5

                            var leftTick = Path()
                            leftTick.move(to: CGPoint(x: centerX - outer, y: y))
                            leftTick.addLine(to: CGPoint(x: centerX - inner, y: y))

                            var rightTick = Path()
                            rightTick.move(to: CGPoint(x: centerX + inner, y: y))
                            rightTick.addLine(to: CGPoint(x: centerX + outer, y: y))

                            let style = StrokeStyle(
                                lineWidth: isCenter ? 1.3 : 0.9,
                                lineCap: .butt,
                                dash: isCenter ? [] : [1.8, 1.4]
                            )
                            let color = isCenter
                                ? BraunPalette.charcoal.opacity(0.75)
                                : BraunPalette.mutedLabel.opacity(0.5)
                            context.stroke(leftTick, with: .color(color), style: style)
                            context.stroke(rightTick, with: .color(color), style: style)
                        }
                    }

                    Capsule()
                        .fill(BraunPalette.charcoal)
                        .frame(width: 5, height: max(12, height - thumbHeight * 0.5))
                        .overlay(
                            Capsule()
                                .strokeBorder(BraunPalette.border.opacity(0.65), lineWidth: 0.75)
                        )

                    ZStack {
                        RoundedRectangle(cornerRadius: 4, style: .continuous)
                            .fill(
                                LinearGradient(
                                    colors: [BraunPalette.thumbTop, BraunPalette.charcoal, BraunPalette.thumbBottom],
                                    startPoint: .top,
                                    endPoint: .bottom
                                )
                            )
                            .overlay(
                                RoundedRectangle(cornerRadius: 4, style: .continuous)
                                    .strokeBorder(Color.black.opacity(0.55), lineWidth: 0.8)
                            )
                            .overlay(alignment: .top) {
                                RoundedRectangle(cornerRadius: 3, style: .continuous)
                                    .fill(Color.white.opacity(0.18))
                                    .frame(height: 1)
                                    .padding(.horizontal, 2)
                                    .padding(.top, 1)
                            }
                            .shadow(color: Color.black.opacity(0.26), radius: 2, x: 0, y: 1.5)

                        Rectangle()
                            .fill(BraunPalette.orange)
                            .frame(width: thumbWidth - 4, height: 2)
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
                .font(.system(size: 9.5, weight: .semibold, design: .rounded))
                .foregroundStyle(BraunPalette.mutedLabel)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.75)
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
                            ? BraunPalette.charcoal
                            : BraunPalette.mutedLabel.opacity(0.42)
                        context.stroke(
                            path,
                            with: .color(color),
                            style: StrokeStyle(lineWidth: isMajor ? 1.6 : 1.0, lineCap: .round)
                        )
                    }
                }

                Circle()
                    .fill(BraunPalette.wellShadow.opacity(0.55))
                    .frame(width: dialDiameter + 5, height: dialDiameter + 5)

                Circle()
                    .fill(
                        LinearGradient(
                            colors: [BraunPalette.thumbTop, BraunPalette.charcoal, BraunPalette.thumbBottom],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: dialDiameter, height: dialDiameter)
                    .overlay(
                        Circle()
                            .strokeBorder(Color.white.opacity(0.14), lineWidth: 1)
                    )
                    .shadow(color: Color.black.opacity(0.28), radius: 3, x: 0, y: 2)

                Capsule()
                    .fill(BraunPalette.orange)
                    .frame(width: 2.6, height: dialDiameter * 0.28)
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
                            let delta = Float((-value.translation.height + value.translation.width * 0.35) / 115.0)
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

            for row in 0..<rows {
                for col in 0..<cols {
                    let x = originX + CGFloat(col) * spacingX
                    let y = originY + CGFloat(row) * spacingY
                    let highlightRect = CGRect(x: x, y: y + 0.6, width: dotDiameter, height: dotDiameter)
                    let holeRect = CGRect(x: x, y: y, width: dotDiameter, height: dotDiameter)
                    context.fill(Path(ellipseIn: highlightRect), with: .color(Color.white.opacity(0.65)))
                    context.fill(Path(ellipseIn: holeRect), with: .color(BraunPalette.charcoal.opacity(0.88)))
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

struct BraunPowerButton: View {
    let isPlaying: Bool
    let action: () -> Void

    @State private var feedback = UIImpactFeedbackGenerator(style: .medium)

    var body: some View {
        VStack(spacing: 6) {
            Circle()
                .fill(isPlaying ? BraunPalette.amberLED : BraunPalette.charcoal.opacity(0.35))
                .frame(width: 7, height: 7)
                .overlay(
                    Circle()
                        .strokeBorder(Color.black.opacity(0.28), lineWidth: 0.7)
                )
                .shadow(
                    color: isPlaying ? BraunPalette.amberLED.opacity(0.9) : .clear,
                    radius: isPlaying ? 5 : 0
                )

            Button {
                feedback.impactOccurred(intensity: 0.8)
                action()
            } label: {
                ZStack {
                    Circle()
                        .fill(BraunPalette.wellShadow)
                        .frame(width: 40, height: 40)
                        .overlay(
                            Circle()
                                .strokeBorder(BraunPalette.border, lineWidth: 1)
                        )

                    Circle()
                        .fill(
                            LinearGradient(
                                colors: [
                                    BraunPalette.orange.opacity(isPlaying ? 0.92 : 1.0),
                                    BraunPalette.orange
                                ],
                                startPoint: .top,
                                endPoint: .bottom
                            )
                        )
                        .frame(width: 32, height: 32)
                        .overlay(
                            Circle()
                                .strokeBorder(Color.white.opacity(isPlaying ? 0.12 : 0.28), lineWidth: 1)
                        )
                        .shadow(
                            color: Color.black.opacity(isPlaying ? 0.15 : 0.28),
                            radius: isPlaying ? 1 : 2,
                            x: 0,
                            y: isPlaying ? 0.5 : 1.5
                        )
                        .scaleEffect(isPlaying ? 0.97 : 1.0)
                }
            }
            .buttonStyle(.plain)
            .accessibilityLabel(isPlaying ? "Power Off" : "Power On")
        }
    }
}

private extension Comparable {
    func clamped(to range: ClosedRange<Self>) -> Self {
        min(max(self, range.lowerBound), range.upperBound)
    }
}
