import SwiftUI
import UIKit

struct ContentView: View {
    @Bindable var engine: BrownNoiseEngine
    var router: AudioOutputRouter

    @State private var isShowingOutputSheet = false
    @State private var timerFeedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        ZStack {
            BraunPalette.chassis
                .ignoresSafeArea()

            GeometryReader { geo in
                let spacing: CGFloat = 10
                let availableWidth = max(0, geo.size.width - spacing)
                let leftWidth = availableWidth * 0.66
                let rightWidth = availableWidth * 0.34

                HStack(spacing: spacing) {
                    leftAnalyzerColumn
                        .frame(width: leftWidth, height: geo.size.height)

                    rightControlDeck(height: geo.size.height)
                        .frame(width: rightWidth, height: geo.size.height)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
        }
        .sheet(isPresented: $isShowingOutputSheet) {
            OutputDevicePickerSheet(router: router)
        }
    }

    private var leftAnalyzerColumn: some View {
        VStack(spacing: 8) {
            HStack(spacing: 12) {
                Text("BrownBlaster")
                    .font(.system(size: 18, weight: .semibold, design: .default))
                    .tracking(-0.3)
                    .foregroundStyle(BraunPalette.charcoal)
                    .lineLimit(1)

                BraunSpeakerGrille()
                    .frame(height: 28)
            }
            .frame(height: 32)

            BraunPanel {
                HStack(alignment: .bottom, spacing: 2) {
                    VStack {
                        Text("+12")
                        Spacer()
                        Text("0")
                        Spacer()
                        Text("-12")
                    }
                    .font(.system(size: 8.5, weight: .medium, design: .monospaced))
                    .foregroundStyle(BraunPalette.mutedLabel.opacity(0.8))
                    .padding(.top, 10)
                    .padding(.bottom, 23)
                    .frame(width: 20)

                    HStack(spacing: 2) {
                        ForEach(0..<BrownNoiseEngine.frequencies.count, id: \.self) { index in
                            BraunFaderView(
                                gain: Binding(
                                    get: { engine.bandGains[index] },
                                    set: { engine.setBandGain($0, at: index) }
                                ),
                                label: BrownNoiseEngine.bandLabels[index],
                                range: BrownNoiseEngine.gainRange
                            )
                            .frame(maxWidth: .infinity)
                        }
                    }

                    Text("Hz")
                        .font(.system(size: 9.5, weight: .semibold, design: .rounded))
                        .foregroundStyle(BraunPalette.mutedLabel)
                        .frame(width: 16, alignment: .trailing)
                }
                .padding(.horizontal, 8)
                .padding(.vertical, 10)
            }
        }
    }

    private func rightControlDeck(height: CGFloat) -> some View {
        let gap: CGFloat = 8
        let usable = max(0, height - gap * 2)
        let volumeHeight = usable * 0.39
        let timerHeight = usable * 0.29
        let bottomHeight = usable * 0.32

        return VStack(spacing: gap) {
            volumeModule
                .frame(height: volumeHeight)

            sleepTimerModule
                .frame(height: timerHeight)

            bottomSplitModule
                .frame(height: bottomHeight)
        }
    }

    private var volumeModule: some View {
        BraunPanel {
            VStack(spacing: 2) {
                HStack {
                    moduleLabel("VOLUME")
                    Spacer()
                    Text("\(Int((engine.volume * 100).rounded()))%")
                        .font(.system(size: 9.5, weight: .semibold, design: .monospaced))
                        .foregroundStyle(BraunPalette.mutedLabel)
                        .monospacedDigit()
                }

                BraunRotaryKnob(volume: $engine.volume)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 7)
        }
    }

    private var sleepTimerModule: some View {
        BraunPanel {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    moduleLabel("SLEEP TIMER")
                    Spacer()
                    if engine.remainingSeconds > 0 {
                        Button {
                            timerFeedback.impactOccurred(intensity: 0.5)
                            engine.clearSleepTimer()
                        } label: {
                            Text("RESET")
                                .font(.system(size: 8.5, weight: .semibold, design: .default))
                                .tracking(0.5)
                                .foregroundStyle(BraunPalette.orange)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .frame(height: 12)

                HStack(spacing: 8) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 6, style: .continuous)
                            .fill(BraunPalette.lcdInset)
                            .overlay(
                                RoundedRectangle(cornerRadius: 6, style: .continuous)
                                    .strokeBorder(BraunPalette.wellShadow, lineWidth: 1)
                            )

                        Text(formattedSleepReadout)
                            .font(.system(size: 17, weight: .semibold, design: .monospaced))
                            .foregroundStyle(
                                engine.remainingSeconds > 0
                                    ? BraunPalette.charcoal
                                    : BraunPalette.mutedLabel.opacity(0.75)
                            )
                            .monospacedDigit()
                            .lineLimit(1)
                            .minimumScaleFactor(0.65)
                            .padding(.horizontal, 6)
                    }
                    .overlay(alignment: .bottomTrailing) {
                        if engine.remainingSeconds > 0 {
                            Text(isSleepDisplayInHours ? "HR:MIN" : "MIN:SEC")
                                .font(.system(size: 7, weight: .semibold, design: .monospaced))
                                .foregroundStyle(BraunPalette.mutedLabel.opacity(0.85))
                                .padding(.trailing, 6)
                                .padding(.bottom, 3)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)

                    Grid(horizontalSpacing: 5, verticalSpacing: 5) {
                        GridRow {
                            sleepPresetButton(15)
                            sleepPresetButton(30)
                        }
                        GridRow {
                            sleepPresetButton(45)
                            sleepPresetButton(60)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 7)
        }
    }

    private func sleepPresetButton(_ minutes: Int) -> some View {
        Button {
            timerFeedback.impactOccurred(intensity: 0.6)
            engine.addSleepMinutes(minutes)
        } label: {
            Text("\(minutes)")
                .font(.system(size: 11, weight: .semibold, design: .rounded))
                .monospacedDigit()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .buttonStyle(SleepMomentaryButtonStyle())
    }

    private var bottomSplitModule: some View {
        GeometryReader { geo in
            let gap: CGFloat = 8
            let usable = max(0, geo.size.width - gap)
            let powerWidth = usable * 0.33
            let outputWidth = usable * 0.67

            HStack(spacing: gap) {
                BraunPanel {
                    VStack(spacing: 4) {
                        BraunPowerButton(isPlaying: engine.isPlaying) {
                            engine.togglePlayback()
                        }
                        moduleLabel("POWER")
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .padding(.vertical, 5)
                }
                .frame(width: powerWidth)

                Button {
                    router.refreshRoute()
                    isShowingOutputSheet = true
                } label: {
                    BraunPanel {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack(spacing: 4) {
                                moduleLabel("OUTPUT")
                                Spacer()
                                Image(systemName: "chevron.up.right")
                                    .font(.system(size: 8.5, weight: .bold))
                                    .foregroundStyle(BraunPalette.mutedLabel)
                            }

                            HStack(spacing: 3) {
                                ForEach(router.availableRoutes) { kind in
                                    outputStatusColumn(kind)
                                }
                            }
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        }
                        .padding(.horizontal, 8)
                        .padding(.vertical, 7)
                    }
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Output device, currently \(router.activeDeviceName)")
                .frame(width: outputWidth)
            }
        }
    }

    private func outputStatusColumn(_ kind: OutputRouteKind) -> some View {
        let isActive = router.activeRoute == kind
        return VStack(spacing: 4) {
            Capsule()
                .fill(isActive ? BraunPalette.amberLED : BraunPalette.wellShadow)
                .frame(width: 13, height: 3.5)
                .shadow(
                    color: isActive ? BraunPalette.amberLED.opacity(0.85) : .clear,
                    radius: isActive ? 3.5 : 0
                )

            Image(systemName: kind.symbolName)
                .font(.system(size: 13, weight: .medium))
                .foregroundStyle(isActive ? BraunPalette.charcoal : BraunPalette.mutedLabel.opacity(0.75))
                .frame(height: 16)

            Text(kind.title)
                .font(.system(size: 8, weight: isActive ? .semibold : .medium, design: .default))
                .foregroundStyle(isActive ? BraunPalette.charcoal : BraunPalette.mutedLabel)
                .lineLimit(1)
                .minimumScaleFactor(0.55)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func moduleLabel(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 9.5, weight: .semibold, design: .default))
            .tracking(0.7)
            .foregroundStyle(BraunPalette.mutedLabel)
            .lineLimit(1)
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
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(configuration.isPressed ? BraunPalette.panel : BraunPalette.charcoal)
            .background(
                RoundedRectangle(cornerRadius: 5, style: .continuous)
                    .fill(configuration.isPressed ? BraunPalette.charcoal : BraunPalette.chassis)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 5, style: .continuous)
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
        .presentationDetents([.large])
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

                        Text("Choose iPhone speaker, headphones, or AirPlay speakers")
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

                        Text("v1.1")
                            .font(.system(size: 11, weight: .semibold, design: .monospaced))
                            .foregroundStyle(BraunPalette.mutedLabel)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(
                                Capsule()
                                    .fill(BraunPalette.chassis)
                            )
                            .overlay(
                                Capsule()
                                    .strokeBorder(BraunPalette.border, lineWidth: 1)
                            )
                    }
                    .padding(12)
                }
            }
        }
    }
}
