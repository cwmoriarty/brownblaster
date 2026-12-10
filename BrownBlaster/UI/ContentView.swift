import SwiftUI
import UIKit

struct ContentView: View {
    @Bindable var engine: BrownNoiseEngine
    var router: AudioOutputRouter
    @Binding var themeMode: AppThemeMode

    @Environment(\.verticalSizeClass) private var verticalSizeClass
    @State private var isShowingOutputSheet = false
    @State private var isSpectrumMode = false
    @State private var isChargingKerfUnlock = false
    @State private var isHolding15 = false
    @State private var isHolding60 = false
    @State private var kerfUnlockTask: Task<Void, Never>? = nil
    @State private var suppressTapDuringHold = false
    @State private var timerFeedback = UIImpactFeedbackGenerator(style: .light)
    @State private var unlockFeedback = UIImpactFeedbackGenerator(style: .heavy)

    var body: some View {
        ZStack {
            BraunPalette.chassis
                .ignoresSafeArea()

            GeometryReader { geo in
                let rawSize = geo.size
                let isWide = rawSize.width >= 560 && rawSize.width > rawSize.height * 1.05
                let maxConsoleWidth: CGFloat = isWide ? 1240 : 880
                let maxConsoleHeight: CGFloat = isWide ? 860 : 1260
                let horizontalPad = min(22, max(10, rawSize.width * (isWide ? 0.018 : 0.030)))
                let verticalPad = min(20, max(8, rawSize.height * (isWide ? 0.022 : 0.014)))
                let usableWidth = min(maxConsoleWidth, max(0, rawSize.width - horizontalPad * 2))
                let usableHeight = min(maxConsoleHeight, max(0, rawSize.height - verticalPad * 2))
                let uiScale = Self.computeScale(width: usableWidth, height: usableHeight, isWide: isWide)

                Group {
                    if engine.isKerfMode {
                        KerfSynthView(
                            engine: engine,
                            router: router,
                            themeMode: $themeMode,
                            width: usableWidth,
                            height: usableHeight,
                            isWide: isWide,
                            scale: uiScale
                        ) {
                            isShowingOutputSheet = true
                        }
                        .transition(.opacity)
                    } else if isWide {
                        landscapeConsoleLayout(width: usableWidth, height: usableHeight, scale: uiScale)
                            .transition(.opacity)
                    } else {
                        portraitConsoleLayout(width: usableWidth, height: usableHeight, scale: uiScale)
                            .transition(.opacity)
                    }
                }
                .frame(width: usableWidth, height: usableHeight)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .animation(.easeInOut(duration: 0.28), value: engine.isKerfMode)
            }
        }
        // Keep status bar & Dynamic Island safe area in iPhone portrait; hide in compact landscape.
        .statusBarHidden(verticalSizeClass == .compact)
        .onChange(of: isSpectrumMode) { _, enabled in
            engine.setSpectrumMonitoring(enabled && !engine.isKerfMode)
        }
        .onChange(of: engine.isKerfMode) { _, kerf in
            if kerf {
                engine.setSpectrumMonitoring(false)
            } else if isSpectrumMode {
                engine.setSpectrumMonitoring(true)
            }
        }
        .onDisappear {
            engine.setSpectrumMonitoring(false)
            cancelKerfHoldUnlock()
        }
        #if DEBUG
        .onAppear {
            if ProcessInfo.processInfo.arguments.contains("--kerf-mode") && !engine.isKerfMode {
                engine.enterKerfMode()
            }
        }
        #endif
        .sheet(isPresented: $isShowingOutputSheet) {
            OutputDevicePickerSheet(router: router)
        }
    }

    private static func computeScale(width: CGFloat, height: CGFloat, isWide: Bool) -> CGFloat {
        if isWide {
            return (min(width * 0.52, height) / 365.0).clamped(to: 0.88...1.32)
        } else {
            return (width / 385.0).clamped(to: 0.86...1.30)
        }
    }

    // MARK: - Landscape & Portrait Console Layouts

    private func landscapeConsoleLayout(width: CGFloat, height: CGFloat, scale: CGFloat) -> some View {
        let gap = 9 * scale
        let availableWidth = max(0, width - gap)
        let leftWidth = availableWidth * 0.645
        let rightWidth = availableWidth * 0.355
        let headerHeight = 38 * scale
        let eqHeight = max(120, height - headerHeight - gap)

        let rightUsable = max(0, height - gap * 2)
        let volumeHeight = rightUsable * 0.38
        let timerHeight = rightUsable * 0.295
        let bottomHeight = rightUsable * 0.325

        return HStack(spacing: gap) {
            VStack(spacing: gap) {
                headerPanel(showGrille: leftWidth >= 290, scale: scale)
                    .frame(height: headerHeight)

                eqAnalyzerPanel(showRightScale: false, scale: scale)
                    .frame(height: eqHeight)
            }
            .frame(width: leftWidth, height: height)

            VStack(spacing: gap) {
                volumeModule(showNumbers: volumeHeight >= 118, scale: scale)
                    .frame(height: volumeHeight)

                sleepTimerModule(stacked: false, useTwoByTwo: true, scale: scale)
                    .frame(height: timerHeight)

                outputModule(width: rightWidth, isPortrait: false, scale: scale)
                    .frame(height: bottomHeight)
            }
            .frame(width: rightWidth, height: height)
        }
    }

    private func portraitConsoleLayout(width: CGFloat, height: CGFloat, scale: CGFloat) -> some View {
        let gap = 9 * scale
        let headerHeight = 42 * scale
        let bodyHeight = max(240, height - headerHeight - gap * 3)
        let bottomHeight = (bodyHeight * 0.165).clamped(to: 86 * scale...122 * scale)
        let remaining = max(140, bodyHeight - bottomHeight)
        let midHeight = (remaining * 0.355).clamped(to: 148 * scale...245 * scale)
        let eqHeight = max(120, remaining - midHeight)

        let midUsableW = max(0, width - gap)
        let timerWidth = midUsableW * 0.515
        let volumeWidth = midUsableW * 0.485
        let useTwoByTwo = timerWidth < 168

        return VStack(spacing: gap) {
            headerPanel(showGrille: width >= 300, scale: scale)
                .frame(width: width, height: headerHeight)

            eqAnalyzerPanel(showRightScale: width >= 355, scale: scale)
                .frame(width: width, height: eqHeight)

            HStack(spacing: gap) {
                sleepTimerModule(stacked: true, useTwoByTwo: useTwoByTwo, scale: scale)
                    .frame(width: timerWidth, height: midHeight)

                volumeModule(showNumbers: true, scale: scale)
                    .frame(width: volumeWidth, height: midHeight)
            }
            .frame(width: width, height: midHeight)

            outputModule(width: width, isPortrait: true, scale: scale)
                .frame(width: width, height: bottomHeight)
        }
    }

    // MARK: - Console Modules

    private func headerPanel(showGrille: Bool, scale: CGFloat) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            HStack(spacing: 10 * scale) {
                Text("BrownBlaster")
                    .font(BraunTypography.wordmark(size: 16.5 * scale))
                    .tracking(-0.35)
                    .foregroundStyle(BraunPalette.charcoal)
                    .lineLimit(1)
                    .fixedSize(horizontal: true, vertical: false)

                if showGrille {
                    Button {
                        timerFeedback.impactOccurred(intensity: 0.55)
                        withAnimation(.easeInOut(duration: 0.2)) {
                            isSpectrumMode.toggle()
                        }
                    } label: {
                        BraunSpeakerGrille(isActive: isSpectrumMode)
                            .frame(height: 22 * scale)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(GrillePressStyle())
                    .accessibilityLabel("Speaker grille")
                    .accessibilityValue(isSpectrumMode ? "Spectrum analyzer view" : "Fader view")
                    .accessibilityHint("Switches between vertical faders and live spectrum analyzer")
                } else {
                    Spacer(minLength: 4)
                }

                BraunThemeToggleButton(mode: $themeMode, scale: scale)
            }
            .padding(.horizontal, 12 * scale)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    private func eqAnalyzerPanel(showRightScale: Bool, scale: CGFloat) -> some View {
        let bayRadius = 11 * scale
        let labelRowH = 11 * scale
        let faderSpacing = 7 * scale

        return BraunPanel(cornerRadius: bayRadius) {
            HStack(alignment: .top, spacing: 2 * scale) {
                scaleColumn(alignment: .trailing, footer: "dB", labelRowHeight: labelRowH, spacing: faderSpacing, scale: scale)
                    .frame(width: 22 * scale)

                Group {
                    if isSpectrumMode {
                        BraunSpectrumAnalyzerView(
                            bandGains: engine.bandGains,
                            bandLabels: BrownNoiseEngine.bandLabels,
                            spectrumLevels: engine.spectrumLevels,
                            range: BrownNoiseEngine.gainRange,
                            columnSpacing: 1.5 * scale,
                            scale: scale
                        ) { gain, index in
                            engine.setBandGain(gain, at: index)
                        }
                        .transition(.opacity)
                    } else {
                        HStack(spacing: 1.5 * scale) {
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
                        .transition(.opacity)
                    }
                }

                if showRightScale {
                    scaleColumn(alignment: .leading, footer: "Hz", labelRowHeight: labelRowH, spacing: faderSpacing, scale: scale)
                        .frame(width: 22 * scale)
                } else {
                    VStack(spacing: faderSpacing) {
                        Spacer(minLength: 0)
                        Text("Hz")
                            .font(BraunTypography.scaleLabel(size: 8.6 * scale, weight: .semibold))
                            .foregroundStyle(BraunPalette.mutedLabel)
                            .frame(height: labelRowH)
                    }
                    .frame(width: 15 * scale, alignment: .trailing)
                }
            }
            .padding(.horizontal, 8 * scale)
            .padding(.top, 11 * scale)
            .padding(.bottom, 9 * scale)
        }
    }

    private func scaleColumn(
        alignment: Alignment,
        footer: String,
        labelRowHeight: CGFloat,
        spacing: CGFloat,
        scale: CGFloat
    ) -> some View {
        let marks: [(String, CGFloat)] = [
            ("+12", 0.0),
            ("+6", 0.25),
            ("0", 0.50),
            ("-6", 0.75),
            ("OFF", 1.0),
        ]

        return VStack(spacing: spacing) {
            GeometryReader { geo in
                let thumbH = BraunFaderView.thumbHeight(for: geo.size.height)
                let topY = thumbH * 0.5
                let usable = max(1, geo.size.height - thumbH)
                let showMidMarks = usable >= 125

                ZStack {
                    ForEach(marks, id: \.0) { text, frac in
                        if showMidMarks || frac == 0 || frac == 0.5 || frac == 1.0 {
                            Text(text)
                                .font(BraunTypography.scaleLabel(size: 7.4 * scale, weight: frac == 0.5 ? .semibold : .medium))
                                .monospacedDigit()
                                .foregroundStyle(BraunPalette.mutedLabel.opacity(frac == 0.5 ? 0.95 : 0.78))
                                .lineLimit(1)
                                .minimumScaleFactor(0.75)
                                .frame(maxWidth: .infinity, alignment: alignment)
                                .position(x: geo.size.width * 0.5, y: topY + frac * usable)
                        }
                    }
                }
            }

            Text(footer)
                .font(BraunTypography.scaleLabel(size: 8.2 * scale, weight: .semibold))
                .foregroundStyle(BraunPalette.mutedLabel.opacity(0.85))
                .frame(maxWidth: .infinity, alignment: alignment)
                .frame(height: labelRowHeight)
        }
    }

    private func volumeModule(showNumbers: Bool, scale: CGFloat) -> some View {
        let dialBinding = Binding<Float>(
            get: { engine.powerVolumeDialValue },
            set: { engine.setPowerVolumeFromDial($0) }
        )

        return BraunPanel(cornerRadius: 11 * scale) {
            ZStack(alignment: .topTrailing) {
                VStack(spacing: 3 * scale) {
                    BraunRotaryKnob(
                        volume: dialBinding,
                        showScaleNumbers: showNumbers,
                        isPowerSwitch: true,
                        isPoweredOn: engine.isPlaying,
                        accessibilityLabelText: "Power and Volume",
                        onPowerToggle: { engine.togglePlayback() }
                    ) { newVal in
                        engine.setPowerVolumeFromDial(newVal)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .padding(.top, 3 * scale)

                    moduleLabel("VOLUME", scale: scale)
                        .frame(height: 12 * scale)
                }
                .padding(.horizontal, 10 * scale)
                .padding(.vertical, 7 * scale)

                // Subtle Braun pilot LED indicating rotary power state
                Circle()
                    .fill(engine.isPlaying ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                    .frame(width: 5.5 * scale, height: 5.5 * scale)
                    .overlay(Circle().strokeBorder(Color.black.opacity(0.18), lineWidth: 0.45))
                    .shadow(
                        color: engine.isPlaying ? BraunPalette.amberLED.opacity(0.8) : .clear,
                        radius: engine.isPlaying ? 3.2 * scale : 0
                    )
                    .padding(.top, 9 * scale)
                    .padding(.trailing, 10 * scale)
            }
        }
    }

    private func sleepTimerModule(stacked: Bool, useTwoByTwo: Bool, scale: CGFloat) -> some View {
        let isActive = engine.remainingSeconds > 0 || isChargingKerfUnlock
        let unitLabel = isChargingKerfUnlock ? nil : (isSleepDisplayInHours ? "HR" : nil)
        let readout = isChargingKerfUnlock ? "88:88" : formattedSleepReadout

        return BraunPanel(cornerRadius: 11 * scale) {
            VStack(spacing: 6 * scale) {
                if stacked {
                    Spacer(minLength: 4 * scale)

                    SevenSegmentClockView(
                        text: readout,
                        isActive: isActive,
                        unitLabel: unitLabel,
                        scale: scale
                    )
                    .aspectRatio(2.25, contentMode: .fit)
                    .frame(maxWidth: .infinity)

                    if useTwoByTwo {
                        presetGridTwoByTwo(scale: scale)
                            .frame(height: 62 * scale)
                    } else {
                        HStack(spacing: 6 * scale) {
                            ForEach(BrownNoiseEngine.sleepPresets, id: \.self) { minutes in
                                sleepPresetButton(minutes, scale: scale)
                            }
                        }
                        .frame(height: 36 * scale)
                        .padding(.top, 4 * scale)
                    }

                    Spacer(minLength: 0)
                } else {
                    HStack(spacing: 8 * scale) {
                        SevenSegmentClockView(
                            text: readout,
                            isActive: isActive,
                            unitLabel: unitLabel,
                            scale: scale
                        )
                        .frame(maxWidth: .infinity, maxHeight: .infinity)

                        presetGridTwoByTwo(scale: scale)
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }

                ZStack {
                    moduleLabel("SLEEP TIMER", scale: scale)

                    if engine.remainingSeconds > 0 {
                        HStack {
                            Spacer()
                            Button {
                                timerFeedback.impactOccurred(intensity: 0.5)
                                engine.clearSleepTimer()
                            } label: {
                                Image(systemName: "arrow.counterclockwise")
                                    .font(.system(size: 9.5 * scale, weight: .bold))
                                    .foregroundStyle(BraunPalette.orange)
                                    .frame(width: 22 * scale, height: 18 * scale, alignment: .trailing)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Reset sleep timer")
                            .accessibilityHint("Clears the active sleep timer")
                        }
                    }
                }
                .frame(height: 12 * scale)
            }
            .padding(.horizontal, 10 * scale)
            .padding(.top, 10 * scale)
            .padding(.bottom, 7 * scale)
        }
    }

    private func presetGridTwoByTwo(scale: CGFloat) -> some View {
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
    }

    @ViewBuilder
    private func sleepPresetButton(_ minutes: Int, scale: CGFloat) -> some View {
        if minutes == 15 || minutes == 60 {
            KerfHoldablePresetKeycap(
                minutes: minutes,
                scale: scale,
                onPressDown: {
                    if minutes == 15 {
                        isHolding15 = true
                    } else {
                        isHolding60 = true
                    }
                    if isHolding15 && isHolding60 {
                        suppressTapDuringHold = true
                    }
                    updateKerfHoldUnlock()
                },
                onPressUp: { insideBounds in
                    let shouldTap = insideBounds && !suppressTapDuringHold && !engine.isKerfMode
                    if minutes == 15 {
                        isHolding15 = false
                    } else {
                        isHolding60 = false
                    }
                    if !isHolding15 && !isHolding60 {
                        suppressTapDuringHold = false
                    }
                    updateKerfHoldUnlock()
                    if shouldTap {
                        timerFeedback.impactOccurred(intensity: 0.6)
                        engine.addSleepMinutes(minutes)
                    }
                },
                onPressCancel: {
                    if minutes == 15 {
                        isHolding15 = false
                    } else {
                        isHolding60 = false
                    }
                    if !isHolding15 && !isHolding60 {
                        suppressTapDuringHold = false
                    }
                    updateKerfHoldUnlock()
                },
                onAccessibilityActivate: {
                    timerFeedback.impactOccurred(intensity: 0.6)
                    engine.addSleepMinutes(minutes)
                }
            )
            .accessibilityLabel("Add \(minutes) minutes to sleep timer")
        } else {
            Button {
                timerFeedback.impactOccurred(intensity: 0.6)
                engine.addSleepMinutes(minutes)
            } label: {
                Text("\(minutes)")
                    .font(BraunTypography.keycap(size: 10.5 * scale, weight: .semibold))
                    .monospacedDigit()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5 * scale))
            .accessibilityLabel("Add \(minutes) minutes to sleep timer")
        }
    }

    private func updateKerfHoldUnlock() {
        let shouldHoldUnlock = !engine.isKerfMode && ((isHolding15 && isHolding60) || (isHolding60 && engine.allBandsAtMinimum))
        if shouldHoldUnlock {
            guard kerfUnlockTask == nil else { return }
            kerfUnlockTask = Task { @MainActor in
                try? await Task.sleep(nanoseconds: 350_000_000)
                if Task.isCancelled { return }
                timerFeedback.impactOccurred(intensity: 0.45)
                isChargingKerfUnlock = true
                suppressTapDuringHold = true
                try? await Task.sleep(nanoseconds: 750_000_000)
                if Task.isCancelled { return }
                isChargingKerfUnlock = false
                kerfUnlockTask = nil
                unlockFeedback.impactOccurred(intensity: 1.0)
                withAnimation(.easeInOut(duration: 0.28)) {
                    engine.enterKerfMode()
                }
            }
        } else {
            cancelKerfHoldUnlock()
        }
    }

    private func cancelKerfHoldUnlock() {
        kerfUnlockTask?.cancel()
        kerfUnlockTask = nil
        isChargingKerfUnlock = false
    }

    private func outputModule(width: CGFloat, isPortrait: Bool, scale: CGFloat) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            VStack(spacing: 5 * scale) {
                HStack(spacing: (isPortrait ? 10 : 5) * scale) {
                    ForEach(router.availableRoutes) { kind in
                        outputRouteColumn(kind, isPortrait: isPortrait, scale: scale)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                moduleLabel("OUTPUT", scale: scale)
                    .frame(height: 12 * scale)
            }
            .padding(.horizontal, (isPortrait ? 14 : 8) * scale)
            .padding(.top, 8 * scale)
            .padding(.bottom, 7 * scale)
        }
        .frame(width: width)
        .accessibilityElement(children: .contain)
    }

    private func outputRouteColumn(_ kind: OutputRouteKind, isPortrait: Bool, scale: CGFloat) -> some View {
        let isActive = router.activeRoute == kind
        let keyHeight = (isPortrait ? 36 : 28) * scale

        return Button {
            timerFeedback.impactOccurred(intensity: 0.5)
            router.refreshRoute()
            isShowingOutputSheet = true
        } label: {
            VStack(spacing: 4.5 * scale) {
                // Sleek recessed indicator bar
                Capsule()
                    .fill(isActive ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                    .frame(width: 14 * scale, height: 3.2 * scale)
                    .overlay(
                        Capsule()
                            .strokeBorder(Color.black.opacity(isActive ? 0.16 : 0.18), lineWidth: 0.45)
                    )
                    .shadow(
                        color: isActive ? BraunPalette.amberLED.opacity(0.75) : .clear,
                        radius: isActive ? 3.5 * scale : 0
                    )

                // Tactile beveled hardware keycap (consistent with timer buttons)
                Image(systemName: kind.symbolName)
                    .font(.system(size: (isPortrait ? 14 : 12.5) * scale, weight: isActive ? .semibold : .medium))
                    .foregroundStyle(isActive ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                    .frame(maxWidth: isPortrait ? 86 * scale : .infinity)
                    .frame(height: keyHeight)
                    .background(
                        BraunKeycapSurface(
                            cornerRadius: 5.5 * scale,
                            isPressed: false,
                            isActive: isActive
                        )
                    )

                Text(kind.title)
                    .font(BraunTypography.scaleLabel(size: 7.8 * scale, weight: isActive ? .semibold : .medium))
                    .foregroundStyle(isActive ? BraunPalette.charcoal : BraunPalette.mutedLabel)
                    .lineLimit(1)
                    .minimumScaleFactor(0.55)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(OutputRoutePressStyle())
        .accessibilityLabel("\(kind.title) output")
        .accessibilityValue(isActive ? "Active, \(router.activeDeviceName)" : "Inactive")
        .accessibilityHint("Opens output device picker")
    }

    private func moduleLabel(_ text: String, scale: CGFloat) -> some View {
        Text(text)
            .font(BraunTypography.moduleTitle(size: 8.6 * scale))
            .tracking(0.8)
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

/// Tactile Braun keycap for `15` and `60` that supports normal single-tap sleep timer increments,
/// holding `60` when all 12 EQ sliders are OFF, and simultaneous two-finger hold of `15` + `60`.
private struct KerfHoldablePresetKeycap: View {
    let minutes: Int
    let scale: CGFloat
    let onPressDown: () -> Void
    let onPressUp: (Bool) -> Void
    let onPressCancel: () -> Void
    let onAccessibilityActivate: () -> Void

    @State private var isPressed = false

    var body: some View {
        Text("\(minutes)")
            .font(BraunTypography.keycap(size: 10.5 * scale, weight: .semibold))
            .monospacedDigit()
            .foregroundStyle(BraunPalette.charcoal)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(
                BraunKeycapSurface(
                    cornerRadius: 5.5 * scale,
                    isPressed: isPressed,
                    isActive: false
                )
            )
            .offset(y: isPressed ? 1.1 : 0)
            .animation(.easeOut(duration: 0.08), value: isPressed)
            .overlay(
                MultiTouchKeycapHitView(
                    onPressDown: {
                        guard !isPressed else { return }
                        isPressed = true
                        onPressDown()
                    },
                    onPressUp: { insideBounds in
                        guard isPressed else { return }
                        isPressed = false
                        onPressUp(insideBounds)
                    },
                    onPressCancel: {
                        guard isPressed else { return }
                        isPressed = false
                        onPressCancel()
                    }
                )
            )
            .onDisappear {
                if isPressed {
                    isPressed = false
                    onPressCancel()
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityAddTraits(.isButton)
            .accessibilityAction {
                onAccessibilityActivate()
            }
    }
}

private struct MultiTouchKeycapHitView: UIViewRepresentable {
    let onPressDown: () -> Void
    let onPressUp: (Bool) -> Void
    let onPressCancel: () -> Void

    func makeUIView(context: Context) -> TouchTrackingUIView {
        let view = TouchTrackingUIView()
        view.backgroundColor = .clear
        view.isMultipleTouchEnabled = true
        view.isExclusiveTouch = false
        view.onPressDown = onPressDown
        view.onPressUp = onPressUp
        view.onPressCancel = onPressCancel
        return view
    }

    func updateUIView(_ uiView: TouchTrackingUIView, context: Context) {
        uiView.onPressDown = onPressDown
        uiView.onPressUp = onPressUp
        uiView.onPressCancel = onPressCancel
    }

    final class TouchTrackingUIView: UIView {
        var onPressDown: (() -> Void)?
        var onPressUp: ((Bool) -> Void)?
        var onPressCancel: (() -> Void)?
        private var activeTouch: UITouch?

        override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
            if activeTouch == nil, let first = touches.first {
                activeTouch = first
                onPressDown?()
            }
        }

        override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
            guard let active = activeTouch, touches.contains(active) else { return }
            let location = active.location(in: self)
            let inside = bounds.insetBy(dx: -12, dy: -12).contains(location)
            activeTouch = nil
            onPressUp?(inside)
        }

        override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
            guard let active = activeTouch, touches.contains(active) else { return }
            activeTouch = nil
            onPressCancel?()
        }
    }
}

private struct GrillePressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.985 : 1.0)
            .opacity(configuration.isPressed ? 0.88 : 1.0)
            .animation(.easeOut(duration: 0.08), value: configuration.isPressed)
    }
}

private struct OutputRoutePressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.95 : 1.0)
            .offset(y: configuration.isPressed ? 0.9 : 0)
            .animation(.easeOut(duration: 0.08), value: configuration.isPressed)
    }
}

private struct OutputDevicePickerSheet: View {
    var router: AudioOutputRouter

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                OutputDevicePickerContent(router: router)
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
}

struct OutputDevicePickerContent: View {
    var router: AudioOutputRouter

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            currentRouteCard
            systemAudioSection
            if router.castProvider.isAvailable {
                castSection
            }
        }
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
                            .font(BraunTypography.moduleTitle(size: 10))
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
                .font(BraunTypography.moduleTitle(size: 10))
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
                .font(BraunTypography.moduleTitle(size: 10))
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
