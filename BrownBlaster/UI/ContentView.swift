import SwiftUI
import UIKit

struct ContentView: View {
    @Bindable var engine: BrownNoiseEngine
    var router: AudioOutputRouter
    @Binding var themeMode: AppThemeMode

    @State private var isShowingOutputSheet = false
    @State private var timerFeedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        ZStack {
            BraunPalette.chassis
                .ignoresSafeArea()

            GeometryReader { geo in
                let rawSize = geo.size
                let isWide = rawSize.width >= 660 && rawSize.width > rawSize.height * 1.02
                let maxConsoleWidth: CGFloat = isWide ? 1240 : 940
                let maxConsoleHeight: CGFloat = isWide ? 860 : 1260
                let horizontalPad = min(24, max(10, rawSize.width * 0.02))
                let verticalPad = min(20, max(8, rawSize.height * 0.018))
                let usableWidth = min(maxConsoleWidth, max(0, rawSize.width - horizontalPad * 2))
                let usableHeight = min(maxConsoleHeight, max(0, rawSize.height - verticalPad * 2))
                let uiScale = Self.computeScale(width: usableWidth, height: usableHeight, isWide: isWide)

                Group {
                    if isWide {
                        wideConsoleLayout(width: usableWidth, height: usableHeight, scale: uiScale)
                    } else if usableWidth >= 500 {
                        mediumStackedLayout(width: usableWidth, height: usableHeight, scale: uiScale)
                    } else {
                        compactStackedLayout(width: usableWidth, height: usableHeight, scale: uiScale)
                    }
                }
                .frame(width: usableWidth, height: usableHeight)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .sheet(isPresented: $isShowingOutputSheet) {
            OutputDevicePickerSheet(router: router)
        }
    }

    private static func computeScale(width: CGFloat, height: CGFloat, isWide: Bool) -> CGFloat {
        let shortEdge = min(width, height)
        if isWide {
            return (shortEdge / 400.0).clamped(to: 0.92...1.32)
        } else {
            return (width / 580.0).clamped(to: 0.88...1.26)
        }
    }

    // MARK: - Adaptive Console Arrangements

    private func wideConsoleLayout(width: CGFloat, height: CGFloat, scale: CGFloat) -> some View {
        let spacing = 10 * scale
        let availableWidth = max(0, width - spacing)
        let leftWidth = availableWidth * 0.65
        let rightWidth = availableWidth * 0.35
        let headerHeight = 32 * scale
        let rowGap = 8 * scale
        let eqHeight = max(120, height - headerHeight - rowGap)

        return HStack(spacing: spacing) {
            VStack(spacing: rowGap) {
                headerBar(showGrille: leftWidth >= 320, scale: scale)
                    .frame(height: headerHeight)

                eqAnalyzerPanel(scale: scale)
                    .frame(height: eqHeight)
            }
            .frame(width: leftWidth, height: height)

            rightControlDeck(width: rightWidth, height: height, scale: scale)
                .frame(width: rightWidth, height: height)
        }
    }

    private func mediumStackedLayout(width: CGFloat, height: CGFloat, scale: CGFloat) -> some View {
        let gap = 10 * scale
        let headerHeight = 32 * scale
        let bodyHeight = max(200, height - headerHeight - gap * 2)
        let eqHeight = bodyHeight * 0.54
        let deckHeight = bodyHeight * 0.46
        let colGap = 10 * scale
        let deckUsableW = max(0, width - colGap)
        let volWidth = deckUsableW * 0.43
        let rightWidth = deckUsableW * 0.57
        let innerGap = 8 * scale
        let rightUsableH = max(0, deckHeight - innerGap)

        return VStack(spacing: gap) {
            headerBar(showGrille: width >= 400, scale: scale)
                .frame(height: headerHeight)

            eqAnalyzerPanel(scale: scale)
                .frame(width: width, height: eqHeight)

            HStack(spacing: colGap) {
                volumeModule(scale: scale)
                    .frame(width: volWidth, height: deckHeight)

                VStack(spacing: innerGap) {
                    sleepTimerModule(scale: scale)
                        .frame(height: rightUsableH * 0.52)

                    bottomSplitModule(width: rightWidth, scale: scale)
                        .frame(height: rightUsableH * 0.48)
                }
                .frame(width: rightWidth, height: deckHeight)
            }
            .frame(width: width, height: deckHeight)
        }
    }

    private func compactStackedLayout(width: CGFloat, height: CGFloat, scale: CGFloat) -> some View {
        let gap = 8 * scale
        let headerHeight = 30 * scale
        let bodyHeight = max(220, height - headerHeight - gap * 2)
        let eqHeight = bodyHeight * 0.47
        let deckHeight = bodyHeight * 0.53
        let innerGap = 8 * scale
        let deckUsableH = max(0, deckHeight - innerGap)
        let topRowH = deckUsableH * 0.52
        let bottomRowH = deckUsableH * 0.48
        let topColGap = 8 * scale
        let topUsableW = max(0, width - topColGap)
        let volWidth = topUsableW * 0.42
        let splitWidth = topUsableW * 0.58

        return VStack(spacing: gap) {
            headerBar(showGrille: width >= 390, scale: scale)
                .frame(height: headerHeight)

            eqAnalyzerPanel(scale: scale)
                .frame(width: width, height: eqHeight)

            VStack(spacing: innerGap) {
                HStack(spacing: topColGap) {
                    volumeModule(scale: scale)
                        .frame(width: volWidth, height: topRowH)

                    bottomSplitModule(width: splitWidth, scale: scale)
                        .frame(width: splitWidth, height: topRowH)
                }
                .frame(width: width, height: topRowH)

                sleepTimerModule(scale: scale)
                    .frame(width: width, height: bottomRowH)
            }
            .frame(width: width, height: deckHeight)
        }
    }

    // MARK: - Console Modules

    private func headerBar(showGrille: Bool, scale: CGFloat) -> some View {
        HStack(spacing: 10 * scale) {
            Text("BrownBlaster")
                .font(.system(size: 18 * scale, weight: .semibold, design: .default))
                .tracking(-0.3)
                .foregroundStyle(BraunPalette.charcoal)
                .lineLimit(1)
                .minimumScaleFactor(0.8)

            if showGrille {
                BraunSpeakerGrille()
                    .frame(height: 28 * scale)
            } else {
                Spacer(minLength: 4)
            }

            BraunThemeToggleButton(mode: $themeMode, scale: scale)
        }
    }

    private func eqAnalyzerPanel(scale: CGFloat) -> some View {
        BraunPanel(cornerRadius: 10 * scale) {
            HStack(alignment: .bottom, spacing: 2 * scale) {
                VStack {
                    Text("+12")
                    Spacer()
                    Text("0")
                    Spacer()
                    Text("-12")
                }
                .font(.system(size: 8.5 * scale, weight: .medium, design: .monospaced))
                .foregroundStyle(BraunPalette.mutedLabel.opacity(0.85))
                .padding(.top, 10 * scale)
                .padding(.bottom, 23 * scale)
                .frame(width: 21 * scale)

                HStack(spacing: 2 * scale) {
                    ForEach(0..<BrownNoiseEngine.frequencies.count, id: \.self) { index in
                        BraunFaderView(
                            gain: Binding(
                                get: { engine.bandGains[index] },
                                set: { engine.setBandGain($0, at: index) }
                            ),
                            label: BrownNoiseEngine.bandLabels[index],
                            range: BrownNoiseEngine.gainRange,
                            scale: scale
                        )
                        .frame(maxWidth: .infinity)
                    }
                }

                Text("Hz")
                    .font(.system(size: 9.5 * scale, weight: .semibold, design: .rounded))
                    .foregroundStyle(BraunPalette.mutedLabel)
                    .frame(width: 16 * scale, alignment: .trailing)
            }
            .padding(.horizontal, 8 * scale)
            .padding(.vertical, 10 * scale)
        }
    }

    private func rightControlDeck(width: CGFloat, height: CGFloat, scale: CGFloat) -> some View {
        let gap = 8 * scale
        let usable = max(0, height - gap * 2)
        let volumeHeight = usable * 0.39
        let timerHeight = usable * 0.29
        let bottomHeight = usable * 0.32

        return VStack(spacing: gap) {
            volumeModule(scale: scale)
                .frame(height: volumeHeight)

            sleepTimerModule(scale: scale)
                .frame(height: timerHeight)

            bottomSplitModule(width: width, scale: scale)
                .frame(height: bottomHeight)
        }
    }

    private func volumeModule(scale: CGFloat) -> some View {
        BraunPanel(cornerRadius: 10 * scale) {
            VStack(spacing: 2 * scale) {
                HStack {
                    moduleLabel("VOLUME", scale: scale)
                    Spacer()
                    Text("\(Int((engine.volume * 100).rounded()))%")
                        .font(.system(size: 9.5 * scale, weight: .semibold, design: .monospaced))
                        .foregroundStyle(BraunPalette.mutedLabel)
                        .monospacedDigit()
                }

                BraunRotaryKnob(volume: $engine.volume)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .padding(.horizontal, 10 * scale)
            .padding(.vertical, 7 * scale)
        }
    }

    private func sleepTimerModule(scale: CGFloat) -> some View {
        BraunPanel(cornerRadius: 10 * scale) {
            VStack(alignment: .leading, spacing: 6 * scale) {
                HStack {
                    moduleLabel("SLEEP TIMER", scale: scale)
                    Spacer()
                    if engine.remainingSeconds > 0 {
                        Button {
                            timerFeedback.impactOccurred(intensity: 0.5)
                            engine.clearSleepTimer()
                        } label: {
                            Text("RESET")
                                .font(.system(size: 8.5 * scale, weight: .semibold, design: .default))
                                .tracking(0.5)
                                .foregroundStyle(BraunPalette.orange)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .frame(height: 12 * scale)

                HStack(spacing: 8 * scale) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 6 * scale, style: .continuous)
                            .fill(BraunPalette.lcdInset)
                            .overlay(
                                RoundedRectangle(cornerRadius: 6 * scale, style: .continuous)
                                    .strokeBorder(BraunPalette.lcdBorder, lineWidth: 1)
                            )

                        Text(formattedSleepReadout)
                            .font(.system(size: 17 * scale, weight: .semibold, design: .monospaced))
                            .foregroundStyle(
                                engine.remainingSeconds > 0
                                    ? BraunPalette.charcoal
                                    : BraunPalette.mutedLabel.opacity(0.75)
                            )
                            .monospacedDigit()
                            .lineLimit(1)
                            .minimumScaleFactor(0.6)
                            .padding(.horizontal, 6 * scale)
                    }
                    .overlay(alignment: .bottomTrailing) {
                        if engine.remainingSeconds > 0 {
                            Text(isSleepDisplayInHours ? "HR:MIN" : "MIN:SEC")
                                .font(.system(size: 7 * scale, weight: .semibold, design: .monospaced))
                                .foregroundStyle(BraunPalette.mutedLabel.opacity(0.85))
                                .padding(.trailing, 6 * scale)
                                .padding(.bottom, 3 * scale)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)

                    Grid(horizontalSpacing: 5 * scale, verticalSpacing: 5 * scale) {
                        GridRow {
                            sleepPresetButton(15, scale: scale)
                            sleepPresetButton(30, scale: scale)
                        }
                        GridRow {
                            sleepPresetButton(45, scale: scale)
                            sleepPresetButton(60, scale: scale)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            .padding(.horizontal, 10 * scale)
            .padding(.vertical, 7 * scale)
        }
    }

    private func sleepPresetButton(_ minutes: Int, scale: CGFloat) -> some View {
        Button {
            timerFeedback.impactOccurred(intensity: 0.6)
            engine.addSleepMinutes(minutes)
        } label: {
            Text("\(minutes)")
                .font(.system(size: 11 * scale, weight: .semibold, design: .rounded))
                .monospacedDigit()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .buttonStyle(SleepMomentaryButtonStyle(scale: scale))
    }

    private func bottomSplitModule(width: CGFloat, scale: CGFloat) -> some View {
        let gap = 8 * scale
        let usable = max(0, width - gap)
        let powerWidth = usable * 0.34
        let outputWidth = usable * 0.66

        return HStack(spacing: gap) {
            BraunPanel(cornerRadius: 10 * scale) {
                VStack(spacing: 4 * scale) {
                    BraunPowerButton(isPlaying: engine.isPlaying, scale: scale) {
                        engine.togglePlayback()
                    }
                    moduleLabel("POWER", scale: scale)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .padding(.vertical, 5 * scale)
            }
            .frame(width: powerWidth)

            Button {
                router.refreshRoute()
                isShowingOutputSheet = true
            } label: {
                BraunPanel(cornerRadius: 10 * scale) {
                    VStack(alignment: .leading, spacing: 6 * scale) {
                        HStack(spacing: 4 * scale) {
                            moduleLabel("OUTPUT", scale: scale)
                            Spacer()
                            Image(systemName: "chevron.up.right")
                                .font(.system(size: 8.5 * scale, weight: .bold))
                                .foregroundStyle(BraunPalette.mutedLabel)
                        }

                        HStack(spacing: 3 * scale) {
                            ForEach(router.availableRoutes) { kind in
                                outputStatusColumn(kind, scale: scale)
                            }
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                    .padding(.horizontal, 8 * scale)
                    .padding(.vertical, 7 * scale)
                }
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Output device, currently \(router.activeDeviceName)")
            .frame(width: outputWidth)
        }
    }

    private func outputStatusColumn(_ kind: OutputRouteKind, scale: CGFloat) -> some View {
        let isActive = router.activeRoute == kind
        return VStack(spacing: 4 * scale) {
            Capsule()
                .fill(isActive ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                .frame(width: 13 * scale, height: 3.5 * scale)
                .shadow(
                    color: isActive ? BraunPalette.amberLED.opacity(0.85) : .clear,
                    radius: isActive ? 3.5 * scale : 0
                )

            Image(systemName: kind.symbolName)
                .font(.system(size: 13 * scale, weight: .medium))
                .foregroundStyle(isActive ? BraunPalette.charcoal : BraunPalette.mutedLabel.opacity(0.75))
                .frame(height: 16 * scale)

            Text(kind.title)
                .font(.system(size: 8 * scale, weight: isActive ? .semibold : .medium, design: .default))
                .foregroundStyle(isActive ? BraunPalette.charcoal : BraunPalette.mutedLabel)
                .lineLimit(1)
                .minimumScaleFactor(0.55)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func moduleLabel(_ text: String, scale: CGFloat) -> some View {
        Text(text)
            .font(.system(size: 9.5 * scale, weight: .semibold, design: .default))
            .tracking(0.7)
            .foregroundStyle(BraunPalette.mutedLabel)
            .lineLimit(1)
            .minimumScaleFactor(0.7)
    }

    private var isSleepDisplayInHours: Bool {
        engine.remainingSeconds > 3600
    }

    private var formattedSleepReadout: String {
        let remaining = engine.remainingSeconds
        guard remaining > 0 else { return "--:--" }
        if remaining > 3600 {
            let totalMinutes = (remaining + 59) / 60
            let hours = totalMinutes / 60
            let minutes = totalMinutes % 60
            return String(format: "%02d:%02d", hours, minutes)
        } else {
            let minutes = remaining / 60
            let seconds = remaining % 60
            return String(format: "%02d:%02d", minutes, seconds)
        }
    }
}

private struct SleepMomentaryButtonStyle: ButtonStyle {
    var scale: CGFloat = 1.0

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(configuration.isPressed ? BraunPalette.panel : BraunPalette.charcoal)
            .background(
                RoundedRectangle(cornerRadius: 5 * scale, style: .continuous)
                    .fill(configuration.isPressed ? BraunPalette.charcoal : BraunPalette.chassis)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 5 * scale, style: .continuous)
                    .strokeBorder(configuration.isPressed ? BraunPalette.orange : BraunPalette.border, lineWidth: 1)
            )
            .scaleEffect(configuration.isPressed ? 0.97 : 1.0)
            .animation(.easeOut(duration: 0.1), value: configuration.isPressed)
    }
}

private struct OutputDevicePickerSheet: View {
    var router: AudioOutputRouter

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    currentRouteCard
                    systemAudioSection
                    if router.castProvider.isAvailable {
                        castSection
                    }
                }
                .padding(16)
            }
            .background(BraunPalette.chassis.ignoresSafeArea())
            .navigationTitle("Connect to a Device")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                    .fontWeight(.semibold)
                    .foregroundStyle(BraunPalette.orange)
                }
            }
            .onAppear {
                router.refreshRoute()
                router.castProvider.startDiscovery()
            }
        }
        .presentationDetents([.medium, .large])
        .presentationBackground(BraunPalette.chassis)
    }

    private var currentRouteCard: some View {
        BraunPanel {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(BraunPalette.orange.opacity(0.14))
                        .frame(width: 40, height: 40)

                    Image(systemName: router.activeRoute.symbolName)
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(BraunPalette.orange)
                }

                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(BraunPalette.amberLED)
                            .frame(width: 7, height: 7)
                            .shadow(color: BraunPalette.amberLED.opacity(0.8), radius: 3)

                        Text("CURRENT OUTPUT")
                            .font(.system(size: 10, weight: .semibold))
                            .tracking(0.6)
                            .foregroundStyle(BraunPalette.mutedLabel)
                    }

                    Text(router.activeDeviceName)
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(BraunPalette.charcoal)

                    Text(router.activeRoute.title)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(BraunPalette.mutedLabel)
                }

                Spacer()
            }
            .padding(14)
        }
    }

    private var systemAudioSection: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("PHONE · BLUETOOTH · AIRPLAY")
                .font(.system(size: 10, weight: .semibold))
                .tracking(0.7)
                .foregroundStyle(BraunPalette.mutedLabel)

            BraunPanel {
                HStack(spacing: 12) {
                    Image(systemName: "airplayaudio")
                        .font(.system(size: 17, weight: .medium))
                        .foregroundStyle(BraunPalette.charcoal)
                        .frame(width: 28)

                    VStack(alignment: .leading, spacing: 2) {
                        Text("AirPlay & Bluetooth Devices")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(BraunPalette.charcoal)

                        Text("Choose device speaker, headphones, or AirPlay speakers")
                            .font(.system(size: 12))
                            .foregroundStyle(BraunPalette.mutedLabel)
                    }

                    Spacer()

                    SystemRoutePickerButton()
                        .frame(width: 32, height: 32)
                }
                .padding(12)
            }
            .overlay {
                SystemRoutePickerOverlay()
            }
        }
    }

    private var castSection: some View {
        let cast = router.castProvider
        return VStack(alignment: .leading, spacing: 6) {
            Text("GOOGLE CAST")
                .font(.system(size: 10, weight: .semibold))
                .tracking(0.7)
                .foregroundStyle(BraunPalette.mutedLabel)

            BraunPanel {
                if cast.isAvailable && !cast.discoveredDevices.isEmpty {
                    VStack(spacing: 0) {
                        ForEach(cast.discoveredDevices) { device in
                            Button {
                                cast.connect(to: device)
                                router.refreshRoute()
                            } label: {
                                HStack(spacing: 12) {
                                    Image(systemName: OutputRouteKind.cast.symbolName)
                                        .font(.system(size: 16, weight: .medium))
                                        .foregroundStyle(BraunPalette.charcoal)
                                        .frame(width: 28)

                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(device.name)
                                            .font(.system(size: 14, weight: .semibold))
                                            .foregroundStyle(BraunPalette.charcoal)
                                        Text(device.modelName)
                                            .font(.system(size: 12))
                                            .foregroundStyle(BraunPalette.mutedLabel)
                                    }

                                    Spacer()

                                    if cast.isConnected && cast.connectedDeviceName == device.name {
                                        Button("Disconnect") {
                                            cast.disconnect()
                                            router.refreshRoute()
                                        }
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundStyle(BraunPalette.orange)
                                        .buttonStyle(.plain)
                                    }
                                }
                                .padding(12)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                } else {
                    HStack(spacing: 12) {
                        Image(systemName: OutputRouteKind.cast.symbolName)
                            .font(.system(size: 17, weight: .medium))
                            .foregroundStyle(BraunPalette.mutedLabel)
                            .frame(width: 28)

                        VStack(alignment: .leading, spacing: 2) {
                            Text("Google Cast")
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundStyle(BraunPalette.charcoal)

                            Text(cast.statusMessage)
                                .font(.system(size: 12))
                                .foregroundStyle(BraunPalette.mutedLabel)
                        }

                        Spacer()
                    }
                    .padding(12)
                }
            }
        }
    }
}

private extension Comparable {
    func clamped(to range: ClosedRange<Self>) -> Self {
        min(max(self, range.lowerBound), range.upperBound)
    }
}
