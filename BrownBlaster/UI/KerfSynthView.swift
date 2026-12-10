import SwiftUI
import UIKit

/// Hidden Braun-styled Kerf synthesizer interface unlocked by setting all 12 EQ sliders to OFF
/// and holding the `60` sleep timer keycap.
struct KerfSynthView: View {
    @Bindable var engine: BrownNoiseEngine
    var router: AudioOutputRouter
    @Binding var themeMode: AppThemeMode
    let width: CGFloat
    let height: CGFloat
    let isWide: Bool
    let scale: CGFloat
    let onOpenOutputSheet: () -> Void

    @State private var isMatrixMode = false
    @State private var isShowingFXSheet = false
    @State private var isShowingMIDISheet = false
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var heavyFeedback = UIImpactFeedbackGenerator(style: .medium)
    @State private var bpmDragStart: Float? = nil

    var body: some View {
        Group {
            if isWide {
                landscapeLayout
            } else {
                portraitLayout
            }
        }
        .frame(width: width, height: height)
        .sheet(isPresented: $isShowingFXSheet) {
            KerfFXOutputSheet(engine: engine, router: router)
        }
        .sheet(isPresented: $isShowingMIDISheet) {
            KerfBluetoothMIDISheet(engine: engine)
        }
    }

    // MARK: - Responsive Layouts

    private var landscapeLayout: some View {
        let gap = 9 * scale
        let availW = max(0, width - gap)
        let leftW = availW * 0.645
        let rightW = availW * 0.355
        let headerH = 38 * scale
        let mainH = max(120, height - headerH - gap)

        let rightUsable = max(0, height - gap * 2)
        let dialsH = rightUsable * 0.38
        let seqH = rightUsable * 0.295
        let bottomH = rightUsable * 0.325

        return HStack(spacing: gap) {
            VStack(spacing: gap) {
                headerPanel(showGrille: leftW >= 290)
                    .frame(height: headerH)
                mainViewportPanel(compact: true)
                    .frame(height: mainH)
            }
            .frame(width: leftW, height: height)

            VStack(spacing: gap) {
                landscapeDialsPanel
                    .frame(height: dialsH)
                controlModule(stacked: false)
                    .frame(height: seqH)
                bottomSplitPanel(panelWidth: rightW, isPortrait: false)
                    .frame(height: bottomH)
            }
            .frame(width: rightW, height: height)
        }
    }

    private var portraitLayout: some View {
        let gap = 9 * scale
        let headerH = 42 * scale
        let bodyH = max(280, height - headerH - gap * 4)
        let bottomH = min(124 * scale, max(88 * scale, bodyH * 0.145))
        let midH = min(168 * scale, max(122 * scale, bodyH * 0.22))
        let dialsH = min(132 * scale, max(98 * scale, bodyH * 0.175))
        let mainH = max(150, bodyH - bottomH - midH - dialsH)

        let midUsableW = max(0, width - gap)
        let leftMidW = midUsableW * 0.54
        let rightMidW = midUsableW * 0.46

        return VStack(spacing: gap) {
            headerPanel(showGrille: width >= 300)
                .frame(width: width, height: headerH)

            mainViewportPanel(compact: false)
                .frame(width: width, height: mainH)

            portraitDialsPanel
                .frame(width: width, height: dialsH)

            HStack(spacing: gap) {
                controlModule(stacked: true)
                    .frame(width: leftMidW, height: midH)

                volumePanel(showNumbers: true)
                    .frame(width: rightMidW, height: midH)
            }
            .frame(width: width, height: midH)

            bottomSplitPanel(panelWidth: width, isPortrait: true)
                .frame(width: width, height: bottomH)
        }
    }

    // MARK: - Header Panel

    private func headerPanel(showGrille: Bool) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            HStack(spacing: 9 * scale) {
                HStack(spacing: 6 * scale) {
                    Text("BrownBlaster")
                        .font(BraunTypography.wordmark(size: 16 * scale))
                        .tracking(-0.35)
                        .foregroundStyle(BraunPalette.charcoal)
                        .lineLimit(1)
                        .fixedSize(horizontal: true, vertical: false)

                    Text("KRF")
                        .font(BraunTypography.scaleLabel(size: 7.8 * scale, weight: .bold))
                        .tracking(0.8)
                        .foregroundStyle(BraunPalette.orange)
                        .padding(.horizontal, 5 * scale)
                        .padding(.vertical, 2 * scale)
                        .background(
                            RoundedRectangle(cornerRadius: 4 * scale, style: .continuous)
                                .fill(BraunPalette.orange.opacity(0.14))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 4 * scale, style: .continuous)
                                        .strokeBorder(BraunPalette.orange.opacity(0.45), lineWidth: 0.75)
                                )
                        )
                }

                if showGrille {
                    Button {
                        feedback.impactOccurred(intensity: 0.55)
                        withAnimation(.easeInOut(duration: 0.2)) {
                            isMatrixMode.toggle()
                        }
                    } label: {
                        BraunSpeakerGrille(isActive: isMatrixMode)
                            .frame(height: 22 * scale)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(KerfPressStyle())
                    .accessibilityLabel("Speaker grille")
                    .accessibilityValue(isMatrixMode ? "Binary step sequencer" : "Carving block")
                    .accessibilityHint("Switches between the carving block and binary pin-matrix sequencer")
                } else {
                    Spacer(minLength: 4)
                }

                // Bluetooth MIDI button (opens BLE MIDI pairing + full synth/FX CC mapper)
                Button {
                    feedback.impactOccurred(intensity: 0.5)
                    engine.midiManager.startIfNeeded()
                    isShowingMIDISheet = true
                } label: {
                    ZStack(alignment: .topTrailing) {
                        HStack(spacing: 2.5 * scale) {
                            Image(systemName: "dot.radiowaves.left.and.right")
                                .font(.system(size: 8.5 * scale, weight: .bold))
                            Text("MIDI")
                                .font(BraunTypography.keycap(size: 7.4 * scale, weight: .bold))
                                .tracking(0.3)
                        }
                        .foregroundStyle(engine.midiManager.isConnected ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.82))
                        .padding(.horizontal, 6 * scale)
                        .frame(height: 24 * scale)

                        if engine.midiManager.isConnected {
                            Circle()
                                .fill(BraunPalette.amberLED)
                                .frame(width: 4.5 * scale, height: 4.5 * scale)
                                .shadow(color: BraunPalette.amberLED.opacity(0.85), radius: 2.5 * scale)
                                .offset(x: -2.5 * scale, y: 2.5 * scale)
                        }
                    }
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5 * scale, isActive: engine.midiManager.isConnected))
                .accessibilityLabel("Bluetooth MIDI")
                .accessibilityValue(engine.midiManager.isConnected ? "Connected" : "Not connected")

                BraunThemeToggleButton(mode: $themeMode, scale: scale)
            }
            .padding(.horizontal, 12 * scale)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    // MARK: - Main Block / Binary Matrix Viewport

    private func mainViewportPanel(compact: Bool) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            Group {
                if isMatrixMode {
                    matrixViewport(compact: compact)
                        .transition(.opacity)
                } else {
                    blockViewport(compact: compact)
                        .transition(.opacity)
                }
            }
            .padding(.horizontal, 9 * scale)
            .padding(.top, (compact ? 8 : 9) * scale)
            .padding(.bottom, (compact ? 7 : 8) * scale)
        }
    }

    private func blockViewport(compact: Bool) -> some View {
        let toolH = (compact ? 23 : 26) * scale
        let keyboardH = (compact ? 48 : 58) * scale
        let strumW = (compact ? 34 : 40) * scale

        return VStack(spacing: (compact ? 6 : 7) * scale) {
            // 5 Kerf sculpting tools + gesture loop toggle + block reset icon
            HStack(spacing: 4.5 * scale) {
                ForEach(KerfSculptTool.allCases) { tool in
                    let isSelected = engine.kerfTool == tool
                    Button {
                        feedback.impactOccurred(intensity: 0.5)
                        engine.kerfTool = tool
                        engine.flashKerfLCD(tool.lcdCode)
                    } label: {
                        Text(tool.label)
                            .font(BraunTypography.keycap(size: (compact ? 7.6 : 8.2) * scale, weight: .bold))
                            .tracking(0.35)
                            .foregroundStyle(isSelected ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                            .lineLimit(1)
                            .minimumScaleFactor(0.65)
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                    .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale, isActive: isSelected))
                    .accessibilityLabel("\(tool.label) sculpting tool")
                }

                Button {
                    feedback.impactOccurred(intensity: 0.55)
                    engine.toggleKerfGestureLoop()
                } label: {
                    Image(systemName: "repeat")
                        .font(.system(size: (compact ? 9.5 : 10.5) * scale, weight: .bold))
                        .foregroundStyle(engine.kerfGestureLoopEnabled ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.75))
                        .frame(width: (compact ? 25 : 28) * scale, height: toolH)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale, isActive: engine.kerfGestureLoopEnabled))
                .accessibilityLabel("Loop carving motion")
                .accessibilityValue(engine.kerfGestureLoopEnabled ? "On" : "Off")

                Button {
                    feedback.impactOccurred(intensity: 0.5)
                    engine.resetKerfBlock()
                } label: {
                    Image(systemName: "arrow.counterclockwise")
                        .font(.system(size: (compact ? 9.5 : 10.5) * scale, weight: .bold))
                        .foregroundStyle(BraunPalette.charcoal.opacity(0.78))
                        .frame(width: (compact ? 25 : 28) * scale, height: toolH)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                .accessibilityLabel("Reset carved block")
            }
            .frame(height: toolH)

            // Main sculpted surface + chromatic keyboard beside vertical strum plate
            HStack(spacing: (compact ? 6 : 7) * scale) {
                VStack(spacing: (compact ? 5.5 : 7) * scale) {
                    KerfCarvingBlockCanvas(
                        block: engine.kerfBlock,
                        activeTool: engine.kerfTool,
                        gestureTrail: engine.kerfGestureTrail,
                        cursor: engine.kerfGestureCursor,
                        isLooping: engine.kerfGestureLoopEnabled,
                        scale: scale,
                        onBeginStroke: { engine.beginKerfSculptStroke() },
                        onSculpt: { u, v, dx in engine.sculptKerfBlock(u: u, v: v, deltaX: dx) },
                        onEndStroke: { engine.endKerfSculptStroke() }
                    )
                    .frame(maxWidth: .infinity, maxHeight: .infinity)

                    // 8 main chromatic notes + 5 dark accidental keys above
                    KerfChromaticKeyboard(
                        scale: scale,
                        onNoteOn: { midi in engine.triggerKerfMidiNote(midi, velocity: 0.92, sustain: true) },
                        onNoteOff: { midi in engine.releaseKerfMidiNote(midi) }
                    )
                    .frame(height: keyboardH)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                // Vertical capacitive Braun strum plate running top-to-bottom
                KerfVerticalStrumStrip(
                    activeScale: engine.kerfScale,
                    scale: scale
                ) { midi, velocity in
                    engine.triggerKerfMidiNote(midi, velocity: velocity, sustain: false)
                }
                .frame(width: strumW)
                .frame(maxHeight: .infinity)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    private func matrixViewport(compact: Bool) -> some View {
        let barH = (compact ? 23 : 26) * scale

        return VStack(spacing: (compact ? 6 : 7) * scale) {
            HStack(spacing: 4.5 * scale) {
                // Previous / Preset Picker / Next for Binary Matrix, Bach Fugues, and Classic IDM
                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    engine.stepKerfPattern(delta: -1)
                } label: {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 8.5 * scale, weight: .bold))
                        .foregroundStyle(BraunPalette.charcoal)
                        .frame(width: 22 * scale, height: barH)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                .accessibilityLabel("Previous sequencer pattern")

                Menu {
                    Button("Binary Matrix (Custom)") {
                        engine.selectKerfPattern(.binaryMatrix, applyDefaultTempo: false)
                    }
                    Section("Bach Fugues") {
                        ForEach([
                            KerfPatternPreset.bachCMinorFugue,
                            .bachLittleGMinor,
                            .bachDMinorToccata,
                            .bachInvention13,
                        ]) { preset in
                            Button(preset.name) {
                                engine.selectKerfPattern(preset)
                            }
                        }
                    }
                    Section("Classic IDM") {
                        ForEach([
                            KerfPatternPreset.aphexAvril,
                            .aphexXtal,
                            .aphexAlberto,
                            .aphexFlim,
                            .aphexHeliosphan,
                        ]) { preset in
                            Button(preset.name) {
                                engine.selectKerfPattern(preset)
                            }
                        }
                    }
                } label: {
                    HStack(spacing: 4 * scale) {
                        Text(engine.kerfPattern.name.uppercased())
                            .font(BraunTypography.keycap(size: (compact ? 7.6 : 8.2) * scale, weight: .bold))
                            .tracking(0.35)
                            .foregroundStyle(engine.kerfPattern == .binaryMatrix ? BraunPalette.charcoal : BraunPalette.orange)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                        Image(systemName: "chevron.up.chevron.down")
                            .font(.system(size: 7 * scale, weight: .bold))
                            .foregroundStyle(BraunPalette.mutedLabel)
                    }
                    .padding(.horizontal, 7 * scale)
                    .frame(height: barH)
                    .background(
                        BraunKeycapSurface(
                            cornerRadius: 5 * scale,
                            isPressed: false,
                            isActive: engine.kerfPattern != .binaryMatrix
                        )
                    )
                }
                .accessibilityLabel("Sequencer pattern")
                .accessibilityValue(engine.kerfPattern.name)

                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    engine.stepKerfPattern(delta: 1)
                } label: {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 8.5 * scale, weight: .bold))
                        .foregroundStyle(BraunPalette.charcoal)
                        .frame(width: 22 * scale, height: barH)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                .accessibilityLabel("Next sequencer pattern")

                Spacer(minLength: 2)

                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    engine.kerfBPM -= 4
                } label: {
                    Image(systemName: "minus")
                        .font(.system(size: 9.5 * scale, weight: .bold))
                        .foregroundStyle(BraunPalette.charcoal)
                        .frame(width: 24 * scale, height: barH)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                .accessibilityLabel("Decrease tempo")

                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    engine.kerfBPM += 4
                } label: {
                    Image(systemName: "plus")
                        .font(.system(size: 9.5 * scale, weight: .bold))
                        .foregroundStyle(BraunPalette.charcoal)
                        .frame(width: 24 * scale, height: barH)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                .accessibilityLabel("Increase tempo")

                Button {
                    feedback.impactOccurred(intensity: 0.5)
                    engine.clearKerfSequence()
                } label: {
                    Image(systemName: "trash")
                        .font(.system(size: 9.5 * scale, weight: .semibold))
                        .foregroundStyle(BraunPalette.charcoal.opacity(0.78))
                        .frame(width: 24 * scale, height: barH)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                .accessibilityLabel("Clear binary matrix")
            }
            .frame(height: barH)

            if engine.kerfPattern == .binaryMatrix {
                KerfPinMatrixView(
                    sequence: engine.kerfSequence,
                    activeStep: engine.isPlaying && engine.kerfSequencerRunning ? (engine.kerfCurrentStep % KerfDSP.stepCount) : -1,
                    scale: scale
                ) { step, bit in
                    engine.toggleKerfPin(step: step, bit: bit)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                KerfMelodyRollView(
                    pattern: engine.kerfPattern,
                    activeStep: engine.isPlaying && engine.kerfSequencerRunning ? engine.kerfCurrentStep : -1,
                    scale: scale
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }

            // One-tap preset strip (Binary Matrix + 4 Bach Fugues + 5 Classic IDM melodies)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 4.5 * scale) {
                    ForEach(KerfPatternPreset.allCases) { preset in
                        let selected = preset == engine.kerfPattern
                        Button {
                            feedback.impactOccurred(intensity: 0.5)
                            engine.selectKerfPattern(preset, applyDefaultTempo: preset != .binaryMatrix)
                        } label: {
                            Text(preset.shortLabel)
                                .font(BraunTypography.keycap(size: 7.4 * scale, weight: selected ? .bold : .semibold))
                                .foregroundStyle(selected ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                                .padding(.horizontal, 7 * scale)
                                .frame(height: (compact ? 21 : 24) * scale)
                        }
                        .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale, isActive: selected))
                    }
                }
            }
            .frame(height: (compact ? 23 : 26) * scale)
        }
    }

    // MARK: - Rotary Dial Panels (Exact BraunRotaryKnob Hardware)

    private var portraitDialsPanel: some View {
        BraunPanel(cornerRadius: 11 * scale) {
            HStack(spacing: 6 * scale) {
                knobTile(title: "STRIKE", value: $engine.kerfStrike, showNumbers: false)
                knobTile(title: "BORE", value: $engine.kerfBore, showNumbers: false)
                knobTile(title: "DRIFT", value: $engine.kerfDrift, showNumbers: false)
            }
            .padding(.horizontal, 8 * scale)
            .padding(.vertical, 6 * scale)
        }
    }

    private var landscapeDialsPanel: some View {
        BraunPanel(cornerRadius: 11 * scale) {
            HStack(spacing: 3 * scale) {
                knobTile(title: "STRIKE", value: $engine.kerfStrike, showNumbers: false)
                knobTile(title: "BORE", value: $engine.kerfBore, showNumbers: false)
                knobTile(title: "DRIFT", value: $engine.kerfDrift, showNumbers: false)
                knobTile(title: "VOL", value: $engine.volume, showNumbers: false)
            }
            .padding(.horizontal, 6 * scale)
            .padding(.vertical, 6 * scale)
        }
    }

    private func knobTile(title: String, value: Binding<Float>, showNumbers: Bool) -> some View {
        VStack(spacing: 2 * scale) {
            BraunRotaryKnob(volume: value, showScaleNumbers: showNumbers)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            moduleLabel(title)
                .frame(height: 11 * scale)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .accessibilityLabel(title)
    }

    private func volumePanel(showNumbers: Bool) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            VStack(spacing: 3 * scale) {
                BraunRotaryKnob(volume: $engine.volume, showScaleNumbers: showNumbers)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .padding(.top, 2 * scale)
                moduleLabel("VOLUME")
                    .frame(height: 11 * scale)
            }
            .padding(.horizontal, 10 * scale)
            .padding(.vertical, 6 * scale)
        }
    }

    // MARK: - 7-Segment BPM / Mode Module (SEQ, SCL, RND, EXIT)

    private var lcdReadoutText: String {
        if let flash = engine.kerfStatusFlash {
            return flash
        }
        return String(format: "%3d", Int(engine.kerfBPM.rounded()))
    }

    private var lcdUnitLabel: String? {
        engine.kerfStatusFlash == nil ? "BPM" : nil
    }

    private func controlModule(stacked: Bool) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            VStack(spacing: 5 * scale) {
                if stacked {
                    bpmLCDView
                        .aspectRatio(2.35, contentMode: .fit)
                        .frame(maxWidth: .infinity)

                    HStack(spacing: 5 * scale) {
                        seqKeycap
                        scaleKeycap
                        randomKeycap
                        exitKeycap
                    }
                    .frame(height: 33 * scale)
                } else {
                    HStack(spacing: 7 * scale) {
                        bpmLCDView
                            .frame(maxWidth: .infinity, maxHeight: .infinity)

                        Grid(horizontalSpacing: 5 * scale, verticalSpacing: 5 * scale) {
                            GridRow {
                                seqKeycap
                                scaleKeycap
                            }
                            GridRow {
                                randomKeycap
                                exitKeycap
                            }
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }

                moduleLabel("KERF SYNTH")
                    .frame(height: 11 * scale)
            }
            .padding(.horizontal, 9 * scale)
            .padding(.top, 8 * scale)
            .padding(.bottom, 6 * scale)
        }
    }

    private var bpmLCDView: some View {
        SevenSegmentClockView(
            text: lcdReadoutText,
            isActive: engine.isPlaying || engine.kerfStatusFlash != nil,
            unitLabel: lcdUnitLabel,
            scale: scale
        )
        .gesture(
            DragGesture(minimumDistance: 2)
                .onChanged { value in
                    if bpmDragStart == nil {
                        bpmDragStart = engine.kerfBPM
                    }
                    let start = bpmDragStart ?? engine.kerfBPM
                    let delta = Float((value.translation.width - value.translation.height) * 0.35)
                    engine.kerfBPM = min(max((start + delta).rounded(), 56), 184)
                }
                .onEnded { _ in
                    bpmDragStart = nil
                }
        )
        .accessibilityLabel("Tempo")
        .accessibilityValue("\(Int(engine.kerfBPM.rounded())) beats per minute")
        .accessibilityHint("Drag to adjust synthesizer tempo")
    }

    private var seqKeycap: some View {
        Button {
            feedback.impactOccurred(intensity: 0.55)
            engine.kerfSequencerRunning.toggle()
        } label: {
            Text("SEQ")
                .font(BraunTypography.keycap(size: 9.2 * scale, weight: .bold))
                .foregroundStyle(engine.kerfSequencerRunning ? BraunPalette.orange : BraunPalette.charcoal)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5 * scale, isActive: engine.kerfSequencerRunning))
        .accessibilityLabel("Step sequencer")
        .accessibilityValue(engine.kerfSequencerRunning ? "Running" : "Stopped")
    }

    private var scaleKeycap: some View {
        Button {
            feedback.impactOccurred(intensity: 0.55)
            engine.cycleKerfScale()
        } label: {
            Text("SCL")
                .font(BraunTypography.keycap(size: 9.2 * scale, weight: .semibold))
                .foregroundStyle(BraunPalette.charcoal)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5 * scale))
        .accessibilityLabel("Musical scale")
        .accessibilityValue(engine.kerfScale.name)
    }

    private var randomKeycap: some View {
        Button {
            heavyFeedback.impactOccurred(intensity: 0.65)
            engine.randomizeKerfPatch()
        } label: {
            Text("RND")
                .font(BraunTypography.keycap(size: 9.2 * scale, weight: .semibold))
                .foregroundStyle(BraunPalette.charcoal)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5 * scale))
        .accessibilityLabel("Randomize synth pattern and block")
    }

    private var exitKeycap: some View {
        Button {
            heavyFeedback.impactOccurred(intensity: 0.75)
            withAnimation(.easeInOut(duration: 0.28)) {
                engine.exitKerfMode()
            }
        } label: {
            Image(systemName: "arrow.uturn.backward")
                .font(.system(size: 10.5 * scale, weight: .bold))
                .foregroundStyle(BraunPalette.charcoal.opacity(0.85))
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5 * scale))
        .accessibilityLabel("Exit Kerf synthesizer")
        .accessibilityHint("Returns to BrownBlaster noise generator")
    }

    // MARK: - Bottom Power + Wave / Output Split

    private func bottomSplitPanel(panelWidth: CGFloat, isPortrait: Bool) -> some View {
        let gap = 9 * scale
        let usable = max(0, panelWidth - gap)
        let powerW = usable * 0.305
        let rightW = usable * 0.695

        return HStack(spacing: gap) {
            BraunPowerSwitch(
                isOn: engine.isPlaying,
                hasError: engine.playbackError != nil,
                scale: scale
            ) {
                engine.togglePlayback()
            }
            .frame(width: powerW)

            BraunPanel(cornerRadius: 11 * scale) {
                VStack(spacing: 4.5 * scale) {
                    HStack(spacing: (isPortrait ? 7 : 5) * scale) {
                        ForEach(KerfWaveFamily.allCases) { family in
                            waveColumn(family, isPortrait: isPortrait)
                        }
                        outputShortcutColumn(isPortrait: isPortrait)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)

                    moduleLabel("WAVE · OUTPUT")
                        .frame(height: 11 * scale)
                }
                .padding(.horizontal, (isPortrait ? 10 : 7) * scale)
                .padding(.top, 7 * scale)
                .padding(.bottom, 6 * scale)
            }
            .frame(width: rightW)
        }
    }

    private func waveColumn(_ family: KerfWaveFamily, isPortrait: Bool) -> some View {
        let isActive = engine.kerfWaveFamily == family
        let keyH = (isPortrait ? 32 : 25) * scale
        let symbol: String = {
            switch family {
            case .mask: return "square.split.2x1"
            case .bend: return "waveform.path"
            case .eightBit: return "stairs"
            }
        }()

        return Button {
            feedback.impactOccurred(intensity: 0.55)
            engine.kerfWaveFamily = family
        } label: {
            VStack(spacing: 4 * scale) {
                Capsule()
                    .fill(isActive ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                    .frame(width: 13 * scale, height: 3.0 * scale)
                    .overlay(Capsule().strokeBorder(Color.black.opacity(0.18), lineWidth: 0.45))
                    .shadow(color: isActive ? BraunPalette.amberLED.opacity(0.75) : .clear, radius: isActive ? 3.2 * scale : 0)

                Image(systemName: symbol)
                    .font(.system(size: (isPortrait ? 13 : 11.5) * scale, weight: isActive ? .semibold : .medium))
                    .foregroundStyle(isActive ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                    .frame(maxWidth: .infinity)
                    .frame(height: keyH)
                    .background(BraunKeycapSurface(cornerRadius: 5.5 * scale, isPressed: false, isActive: isActive))

                Text(family.label)
                    .font(BraunTypography.scaleLabel(size: 7.6 * scale, weight: isActive ? .semibold : .medium))
                    .foregroundStyle(isActive ? BraunPalette.charcoal : BraunPalette.mutedLabel)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(KerfPressStyle())
        .accessibilityLabel("\(family.label) wave family")
        .accessibilityValue(isActive ? "Active" : "Inactive")
    }

    private func outputShortcutColumn(isPortrait: Bool) -> some View {
        let keyH = (isPortrait ? 32 : 25) * scale
        let isFXOrExternal = engine.activeKerfFXCount > 0 || router.activeRoute != .phone

        return Button {
            feedback.impactOccurred(intensity: 0.5)
            router.refreshRoute()
            isShowingFXSheet = true
        } label: {
            VStack(spacing: 4 * scale) {
                Capsule()
                    .fill(isFXOrExternal ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                    .frame(width: 13 * scale, height: 3.0 * scale)
                    .overlay(Capsule().strokeBorder(Color.black.opacity(0.18), lineWidth: 0.45))
                    .shadow(color: isFXOrExternal ? BraunPalette.amberLED.opacity(0.75) : .clear, radius: isFXOrExternal ? 3.2 * scale : 0)

                Image(systemName: "slider.horizontal.3")
                    .font(.system(size: (isPortrait ? 13 : 11.5) * scale, weight: isFXOrExternal ? .semibold : .medium))
                    .foregroundStyle(isFXOrExternal ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                    .frame(maxWidth: .infinity)
                    .frame(height: keyH)
                    .background(BraunKeycapSurface(cornerRadius: 5.5 * scale, isPressed: false, isActive: isFXOrExternal))

                Text("Out")
                    .font(BraunTypography.scaleLabel(size: 7.6 * scale, weight: isFXOrExternal ? .semibold : .medium))
                    .foregroundStyle(isFXOrExternal ? BraunPalette.charcoal : BraunPalette.mutedLabel)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(KerfPressStyle())
        .accessibilityLabel("FX rack and audio output")
        .accessibilityValue("\(engine.activeKerfFXCount) effects active, \(router.activeDeviceName)")
    }

    private func moduleLabel(_ text: String) -> some View {
        Text(text)
            .font(BraunTypography.moduleTitle(size: 8.4 * scale))
            .tracking(0.8)
            .foregroundStyle(BraunPalette.mutedLabel)
            .lineLimit(1)
            .minimumScaleFactor(0.7)
    }
}

// MARK: - Recessed Braun LCD Carvable Block Canvas

private struct KerfCarvingBlockCanvas: View {
    let block: [Float]
    let activeTool: KerfSculptTool
    let gestureTrail: [KerfGesturePoint]
    let cursor: (u: Float, v: Float)?
    let isLooping: Bool
    let scale: CGFloat
    let onBeginStroke: () -> Void
    let onSculpt: (Float, Float, Float) -> Void
    let onEndStroke: () -> Void

    @Environment(\.colorScheme) private var colorScheme
    @State private var isDragging = false
    @State private var lastDragX: CGFloat? = nil
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var lastHapticBucket: Int = -1

    var body: some View {
        let radius = 7 * scale
        let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)

        GeometryReader { geo in
            ZStack {
                // Recessed Braun LCD well matching SevenSegmentClockView & BraunSpectrumAnalyzerView
                shape
                    .fill(
                        LinearGradient(
                            colors: [BraunPalette.lcdTop, BraunPalette.lcdMid, BraunPalette.lcdBottom],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                        .shadow(.inner(color: BraunPalette.innerShadow, radius: 4.5 * scale, x: 1.2 * scale, y: 2.8 * scale))
                        .shadow(.inner(color: Color.black.opacity(colorScheme == .dark ? 0.55 : 0.14), radius: 1.4 * scale, x: 0, y: 0.9 * scale))
                    )

                Canvas { context, size in
                    let ink = BraunPalette.lcdSegmentOn(for: colorScheme)
                    let padX = 8 * scale
                    let padY = 10 * scale
                    let plotW = max(1, size.width - padX * 2)
                    let plotH = max(1, size.height - padY * 2)
                    let midY = padY + plotH * 0.5

                    // Subtle drafting grid (0 axis + +/-0.5 + 8 vertical segment lines)
                    for idx in 0..<5 {
                        let y = padY + (CGFloat(idx) / 4.0) * plotH
                        let isZero = idx == 2
                        var hLine = Path()
                        hLine.move(to: CGPoint(x: padX, y: y))
                        hLine.addLine(to: CGPoint(x: size.width - padX, y: y))
                        context.stroke(
                            hLine,
                            with: .color(ink.opacity(isZero ? 0.24 : 0.10)),
                            style: StrokeStyle(lineWidth: isZero ? 0.9 * scale : 0.65 * scale, dash: isZero ? [] : [3 * scale, 3 * scale])
                        )
                    }
                    for col in 1..<8 {
                        let x = padX + (CGFloat(col) / 8.0) * plotW
                        var vLine = Path()
                        vLine.move(to: CGPoint(x: x, y: padY))
                        vLine.addLine(to: CGPoint(x: x, y: size.height - padY))
                        context.stroke(
                            vLine,
                            with: .color(ink.opacity(0.09)),
                            style: StrokeStyle(lineWidth: 0.6 * scale, dash: [2 * scale, 3 * scale])
                        )
                    }

                    guard block.count >= 2 else { return }

                    // Sculpted 3D architectural block (layered strata contours + solid carved body)
                    let denom = CGFloat(block.count - 1)
                    var topPts: [CGPoint] = []
                    topPts.reserveCapacity(block.count)
                    for i in 0..<block.count {
                        let u = CGFloat(i) / denom
                        let x = padX + u * plotW
                        let val = CGFloat(min(max(block[i], -1), 1))
                        let y = midY - val * (plotH * 0.44)
                        topPts.append(CGPoint(x: x, y: y))
                    }

                    // Layered receding topographic depth slices behind the main contour
                    let layerCount = 5
                    for layer in stride(from: layerCount, through: 1, by: -1) {
                        let frac = CGFloat(layer) / CGFloat(layerCount + 1)
                        let yShift = frac * 14 * scale
                        let compress = 1.0 - frac * 0.32
                        var slicePath = Path()
                        for (idx, pt) in topPts.enumerated() {
                            let y = midY + (pt.y - midY) * compress + yShift
                            if idx == 0 {
                                slicePath.move(to: CGPoint(x: pt.x, y: y))
                            } else {
                                slicePath.addLine(to: CGPoint(x: pt.x, y: y))
                            }
                        }
                        context.stroke(
                            slicePath,
                            with: .color(ink.opacity((1.0 - frac) * 0.24)),
                            style: StrokeStyle(lineWidth: 1.0 * scale, lineCap: .round, lineJoin: .round)
                        )
                    }

                    // Main carved block silhouette fill (between waveform and center datum)
                    var topCurve = Path()
                    topCurve.move(to: topPts[0])
                    for i in 1..<topPts.count {
                        topCurve.addLine(to: topPts[i])
                    }

                    var bodyFill = topCurve
                    bodyFill.addLine(to: CGPoint(x: padX + plotW, y: size.height - padY))
                    bodyFill.addLine(to: CGPoint(x: padX, y: size.height - padY))
                    bodyFill.closeSubpath()

                    let fillColors: [Color] = colorScheme == .dark
                        ? [Color(hex: 0xB8E0BE, opacity: 0.34), Color(hex: 0x8EC498, opacity: 0.14), Color(hex: 0x6AA375, opacity: 0.03)]
                        : [Color(hex: 0x1C201B, opacity: 0.30), Color(hex: 0x1C201B, opacity: 0.12), Color(hex: 0x1C201B, opacity: 0.03)]
                    context.fill(
                        bodyFill,
                        with: .linearGradient(
                            Gradient(colors: fillColors),
                            startPoint: CGPoint(x: 0, y: padY),
                            endPoint: CGPoint(x: 0, y: size.height - padY)
                        )
                    )

                    // Crisp carved ridge contour + Braun-orange edge highlight
                    if colorScheme == .dark {
                        context.stroke(
                            topCurve,
                            with: .color(Color(hex: 0x95E09D, opacity: 0.30)),
                            style: StrokeStyle(lineWidth: 4.2 * scale, lineCap: .round, lineJoin: .round)
                        )
                    }
                    context.stroke(
                        topCurve,
                        with: .color(colorScheme == .dark ? Color(hex: 0xDCF0DC, opacity: 0.95) : Color(hex: 0x1C201B, opacity: 0.88)),
                        style: StrokeStyle(lineWidth: 1.9 * scale, lineCap: .round, lineJoin: .round)
                    )

                    // Recorded gesture motion loop ghost trail
                    if isLooping && gestureTrail.count >= 2 {
                        var trailPath = Path()
                        for (idx, pt) in gestureTrail.enumerated() {
                            let gx = padX + CGFloat(pt.u) * plotW
                            let gy = midY - CGFloat(pt.v) * (plotH * 0.44)
                            if idx == 0 {
                                trailPath.move(to: CGPoint(x: gx, y: gy))
                            } else {
                                trailPath.addLine(to: CGPoint(x: gx, y: gy))
                            }
                        }
                        context.stroke(
                            trailPath,
                            with: .color(BraunPalette.orange.opacity(0.55)),
                            style: StrokeStyle(lineWidth: 1.3 * scale, dash: [3 * scale, 2.5 * scale])
                        )
                    }

                    // Active sculpting reticle
                    if let cur = cursor {
                        let cx = padX + CGFloat(cur.u) * plotW
                        let cy = midY - CGFloat(cur.v) * (plotH * 0.44)
                        let r = 6.5 * scale
                        var vCross = Path()
                        vCross.move(to: CGPoint(x: cx, y: padY))
                        vCross.addLine(to: CGPoint(x: cx, y: size.height - padY))
                        context.stroke(vCross, with: .color(BraunPalette.orange.opacity(0.35)), style: StrokeStyle(lineWidth: 0.9 * scale))

                        let ring = Path(ellipseIn: CGRect(x: cx - r, y: cy - r, width: r * 2, height: r * 2))
                        context.fill(ring, with: .color(BraunPalette.orange.opacity(0.24)))
                        context.stroke(ring, with: .color(BraunPalette.orange), style: StrokeStyle(lineWidth: 1.5 * scale))
                    }
                }
                .clipShape(shape)

                shape
                    .strokeBorder(
                        LinearGradient(
                            colors: [BraunPalette.lcdBorder, BraunPalette.lcdBorder.opacity(0.72), BraunPalette.wellRimLight],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ),
                        lineWidth: 1.15
                    )
                    .allowsHitTesting(false)
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        let padX = 8 * scale
                        let padY = 10 * scale
                        let plotW = max(1, geo.size.width - padX * 2)
                        let plotH = max(1, geo.size.height - padY * 2)
                        let u = Float(min(max((value.location.x - padX) / plotW, 0), 1))
                        let normY = (value.location.y - padY) / plotH
                        let v = Float(min(max((0.5 - normY) / 0.44, -1), 1))

                        if !isDragging {
                            isDragging = true
                            lastDragX = value.location.x
                            onBeginStroke()
                            feedback.impactOccurred(intensity: 0.45)
                        }
                        let dx = Float(value.location.x - (lastDragX ?? value.location.x))
                        lastDragX = value.location.x

                        let bucket = Int(u * 12)
                        if bucket != lastHapticBucket {
                            lastHapticBucket = bucket
                            feedback.impactOccurred(intensity: 0.28)
                        }
                        onSculpt(u, v, dx)
                    }
                    .onEnded { _ in
                        isDragging = false
                        lastDragX = nil
                        lastHapticBucket = -1
                        onEndStroke()
                    }
            )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Carvable synthesizer block")
        .accessibilityValue("Active tool \(activeTool.label)")
        .accessibilityHint("Drag across the screen to sculpt the waveform")
    }
}

// MARK: - Chromatic Braun Keyboard (8 Main Natural Keys + 5 Dark Accidentals Above)

private struct KerfChromaticKeyboard: View {
    let scale: CGFloat
    let onNoteOn: (Int) -> Void
    let onNoteOff: (Int) -> Void

    private static let naturalKeys: [(label: String, midi: Int)] = [
        ("C", 60), ("D", 62), ("E", 64), ("F", 65),
        ("G", 67), ("A", 69), ("B", 71), ("C5", 72),
    ]
    // Positioned directly over the seams between C-D, D-E, F-G, G-A, A-B
    private static let accidentalKeys: [(label: String, midi: Int, seamIndex: CGFloat)] = [
        ("C#", 61, 1.0),
        ("D#", 63, 2.0),
        ("F#", 66, 4.0),
        ("G#", 68, 5.0),
        ("A#", 70, 6.0),
    ]

    @State private var activeMidi: Int? = nil
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        let naturalCount = Self.naturalKeys.count
        let spacing = 3.0 * scale

        GeometryReader { geo in
            let totalW = max(1, geo.size.width)
            let totalH = max(1, geo.size.height)
            let colW = totalW / CGFloat(naturalCount)
            let accW = colW * 0.66
            let accH = totalH * 0.56

            ZStack(alignment: .topLeading) {
                // Bottom 8 main natural Braun keycaps
                HStack(spacing: spacing) {
                    ForEach(Self.naturalKeys, id: \.midi) { key in
                        let pressed = activeMidi == key.midi
                        ZStack(alignment: .bottom) {
                            BraunKeycapSurface(
                                cornerRadius: 5 * scale,
                                isPressed: pressed,
                                isActive: pressed
                            )

                            Text(key.label)
                                .font(BraunTypography.keycap(size: 7.8 * scale, weight: pressed ? .bold : .semibold))
                                .monospacedDigit()
                                .foregroundStyle(pressed ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                                .padding(.bottom, 4 * scale)
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .offset(y: pressed ? 1.0 : 0)
                        .animation(.easeOut(duration: 0.05), value: pressed)
                    }
                }
                .frame(width: totalW, height: totalH)

                // Upper 5 dark anodized matte accidental keys (C#, D#, F#, G#, A#)
                ForEach(Self.accidentalKeys, id: \.midi) { acc in
                    let pressed = activeMidi == acc.midi
                    let centerX = acc.seamIndex * colW
                    let shape = RoundedRectangle(cornerRadius: 4.2 * scale, style: .continuous)

                    ZStack {
                        shape
                            .fill(
                                LinearGradient(
                                    colors: pressed
                                        ? [BraunPalette.thumbMid, BraunPalette.thumbBottom]
                                        : [BraunPalette.thumbCrown, BraunPalette.thumbTop, BraunPalette.thumbBottom],
                                    startPoint: .top,
                                    endPoint: .bottom
                                )
                            )
                            .overlay(
                                shape.strokeBorder(
                                    pressed ? BraunPalette.orange : Color.white.opacity(0.18),
                                    lineWidth: pressed ? 1.15 : 0.7
                                )
                            )
                            .shadow(
                                color: BraunPalette.controlShadow.opacity(pressed ? 0.35 : 0.72),
                                radius: (pressed ? 1.2 : 3.2) * scale,
                                x: (pressed ? 0.2 : 0.8) * scale,
                                y: (pressed ? 0.8 : 2.6) * scale
                            )

                        Text(acc.label)
                            .font(BraunTypography.keycap(size: 6.4 * scale, weight: .bold))
                            .foregroundStyle(pressed ? BraunPalette.orangeBright : Color.white.opacity(0.76))
                            .lineLimit(1)
                            .minimumScaleFactor(0.6)
                    }
                    .frame(width: accW, height: accH)
                    .position(x: centerX, y: accH * 0.5 + (pressed ? 1.0 : 0))
                    .animation(.easeOut(duration: 0.05), value: pressed)
                }
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        let pt = value.location
                        let hitMidi = resolveMidi(at: pt, colW: colW, accW: accW, accH: accH)
                        if activeMidi != hitMidi {
                            if let prev = activeMidi {
                                onNoteOff(prev)
                            }
                            activeMidi = hitMidi
                            feedback.impactOccurred(intensity: 0.5)
                            onNoteOn(hitMidi)
                        }
                    }
                    .onEnded { _ in
                        if let prev = activeMidi {
                            onNoteOff(prev)
                        }
                        activeMidi = nil
                    }
            )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Chromatic keyboard with accidentals")
        .accessibilityHint("Tap or slide across main notes and sharps above to play")
    }

    private func resolveMidi(at point: CGPoint, colW: CGFloat, accW: CGFloat, accH: CGFloat) -> Int {
        // Upper accidental keys win inside the top 58% of keyboard height
        if point.y <= accH + 2 {
            let halfHit = accW * 0.56
            for acc in Self.accidentalKeys {
                let cx = acc.seamIndex * colW
                if abs(point.x - cx) <= halfHit {
                    return acc.midi
                }
            }
        }
        let idx = min(max(Int(floor(point.x / max(1, colW))), 0), Self.naturalKeys.count - 1)
        return Self.naturalKeys[idx].midi
    }
}

// MARK: - Vertical Braun Capacitive Strum Plate

private struct KerfVerticalStrumStrip: View {
    let activeScale: KerfScale
    let scale: CGFloat
    let onStrumNote: (Int, Float) -> Void

    private static let stringCount = 12

    @Environment(\.colorScheme) private var colorScheme
    @State private var activeString: Int? = nil
    @State private var lastY: CGFloat? = nil
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        let radius = 7 * scale
        let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)

        GeometryReader { geo in
            let w = max(1, geo.size.width)
            let h = max(1, geo.size.height)
            let headerH = 14 * scale
            let padY = 6 * scale
            let trackH = max(1, h - headerH - padY)

            ZStack(alignment: .top) {
                // Recessed anodized Braun harp channel
                shape
                    .fill(
                        LinearGradient(
                            colors: [BraunPalette.lcdTop, BraunPalette.lcdMid, BraunPalette.lcdBottom],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                        .shadow(.inner(color: BraunPalette.innerShadow, radius: 4.0 * scale, x: 1.0 * scale, y: 2.2 * scale))
                    )
                    .overlay(
                        shape.strokeBorder(
                            LinearGradient(
                                colors: [BraunPalette.lcdBorder, BraunPalette.lcdBorder.opacity(0.72), BraunPalette.wellRimLight],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            ),
                            lineWidth: 1.1
                        )
                    )

                VStack(spacing: 0) {
                    Text("STRM")
                        .font(BraunTypography.moduleTitle(size: 6.4 * scale))
                        .tracking(0.55)
                        .foregroundStyle(BraunPalette.mutedLabel.opacity(0.88))
                        .frame(height: headerH)

                    // 12 precision horizontal metallic strum frets (high pitch at top, low at bottom)
                    VStack(spacing: 0) {
                        ForEach(0..<Self.stringCount, id: \.self) { row in
                            let degree = (Self.stringCount - 1) - row
                            let isLit = activeString == degree
                            let isRoot = (degree == 0 || degree == 5 || degree == 7 || degree == 11)
                            let barH = (isLit ? 3.2 : (isRoot ? 2.1 : 1.5)) * scale

                            ZStack {
                                if isLit {
                                    Capsule()
                                        .fill(BraunPalette.orange.opacity(0.24))
                                        .frame(width: w - 6 * scale, height: max(8 * scale, trackH / CGFloat(Self.stringCount)))
                                }

                                Capsule()
                                    .fill(
                                        isLit
                                            ? BraunPalette.orange
                                            : BraunPalette.lcdSegmentOn(for: colorScheme).opacity(isRoot ? 0.56 : 0.28)
                                    )
                                    .frame(width: w - (isRoot ? 9 : 13) * scale, height: barH)
                                    .shadow(
                                        color: isLit ? BraunPalette.orange.opacity(0.8) : .clear,
                                        radius: isLit ? 4 * scale : 0
                                    )
                            }
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        }
                    }
                    .padding(.bottom, padY)
                }
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        let relY = value.location.y - headerH
                        let norm = min(max(relY / trackH, 0), 0.999)
                        let row = Int(floor(norm * CGFloat(Self.stringCount)))
                        let degree = (Self.stringCount - 1) - row
                        if activeString != degree {
                            let speed = abs(value.location.y - (lastY ?? value.location.y))
                            let vel = Float(min(max(0.58 + speed * 0.018, 0.58), 1.0))
                            activeString = degree
                            feedback.impactOccurred(intensity: CGFloat(vel * 0.6))
                            let midi = 48 + activeScale.intervals12[min(max(degree, 0), 11)]
                            onStrumNote(midi, vel)
                        }
                        lastY = value.location.y
                    }
                    .onEnded { _ in
                        activeString = nil
                        lastY = nil
                    }
            )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Vertical strum plate")
        .accessibilityHint("Slide vertically up or down to strum notes in the active scale")
    }
}

// MARK: - Bach & Classic IDM Pattern Piano-Roll Visualizer

private struct KerfMelodyRollView: View {
    let pattern: KerfPatternPreset
    let activeStep: Int
    let scale: CGFloat

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let steps = pattern.melodySteps
        let shape = RoundedRectangle(cornerRadius: 7 * scale, style: .continuous)

        // Recessed Braun LCD 32-step melodic + counterpoint roll
        ZStack {
            shape
                .fill(
                    LinearGradient(
                        colors: [BraunPalette.lcdTop, BraunPalette.lcdMid, BraunPalette.lcdBottom],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                    .shadow(.inner(color: BraunPalette.innerShadow, radius: 4.0 * scale, x: 1.0 * scale, y: 2.2 * scale))
                )

            Canvas { context, size in
                let ink = BraunPalette.lcdSegmentOn(for: colorScheme)
                let padX = 8 * scale
                let padY = 8 * scale
                let plotW = max(1, size.width - padX * 2)
                let plotH = max(1, size.height - padY * 2)
                let count = max(1, steps.count)
                let colW = plotW / CGFloat(count)

                // Subtle measure grid (every 4 steps)
                for col in stride(from: 0, through: count, by: 4) {
                    let x = padX + CGFloat(col) * colW
                    var line = Path()
                    line.move(to: CGPoint(x: x, y: padY))
                    line.addLine(to: CGPoint(x: x, y: size.height - padY))
                    context.stroke(
                        line,
                        with: .color(ink.opacity(col % 8 == 0 ? 0.20 : 0.09)),
                        style: StrokeStyle(lineWidth: 0.7 * scale)
                    )
                }

                // Active playhead column highlight
                if activeStep >= 0 && activeStep < count {
                    let px = padX + CGFloat(activeStep) * colW
                    let colRect = CGRect(x: px, y: padY, width: colW, height: plotH)
                    context.fill(
                        Path(colRect),
                        with: .color(BraunPalette.orange.opacity(colorScheme == .dark ? 0.18 : 0.14))
                    )
                }

                // Determine pitch span cleanly
                let allNotes = steps.flatMap { [$0.note, $0.bassNote].compactMap { $0 } }
                let minMidi = CGFloat((allNotes.min() ?? 42) - 2)
                let maxMidi = CGFloat((allNotes.max() ?? 78) + 2)
                let span = max(12, maxMidi - minMidi)

                for (idx, step) in steps.enumerated() {
                    let isLit = idx == activeStep
                    let x = padX + CGFloat(idx) * colW + colW * 0.12
                    let w = max(2.2 * scale, colW * 0.76)

                    if let bass = step.bassNote {
                        let norm = (CGFloat(bass) - minMidi) / span
                        let y = padY + (1.0 - norm) * plotH
                        let rect = CGRect(x: x, y: y - 2.2 * scale, width: w, height: 4.4 * scale)
                        context.fill(
                            Path(roundedRect: rect, cornerRadius: 1.8 * scale),
                            with: .color(isLit ? BraunPalette.orangeBright : ink.opacity(0.45))
                        )
                    }

                    if let note = step.note {
                        let norm = (CGFloat(note) - minMidi) / span
                        let y = padY + (1.0 - norm) * plotH
                        let rect = CGRect(x: x, y: y - 2.8 * scale, width: w, height: 5.6 * scale)
                        context.fill(
                            Path(roundedRect: rect, cornerRadius: 2.2 * scale),
                            with: .color(isLit ? BraunPalette.orange : ink.opacity(0.86))
                        )
                    }
                }
            }
            .clipShape(shape)

            shape
                .strokeBorder(
                    LinearGradient(
                        colors: [BraunPalette.lcdBorder, BraunPalette.lcdBorder.opacity(0.72), BraunPalette.wellRimLight],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 1.1
                )
                .allowsHitTesting(false)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

// MARK: - Kerf Binary Pin-Matrix Step Sequencer (8 Steps x 8 Bits)

private struct KerfPinMatrixView: View {
    let sequence: [UInt8]
    let activeStep: Int
    let scale: CGFloat
    let onTogglePin: (Int, Int) -> Void

    private static let bitLabels = ["CUT", "WRP", "TRG", "ACC", "OCT", "P2", "P1", "P0"]

    @Environment(\.colorScheme) private var colorScheme
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var lastPaintedCell: (step: Int, bit: Int)? = nil
    @State private var paintTargetOn: Bool = true

    var body: some View {
        let steps = max(1, sequence.count)
        let labelW = 24 * scale
        let shape = RoundedRectangle(cornerRadius: 7 * scale, style: .continuous)

        VStack(spacing: 4 * scale) {
            // Step cursor amber LED bar along the top
            HStack(spacing: 4 * scale) {
                Color.clear.frame(width: labelW, height: 4 * scale)
                HStack(spacing: 4 * scale) {
                    ForEach(0..<steps, id: \.self) { step in
                        let lit = activeStep == step
                        Capsule()
                            .fill(lit ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                            .frame(maxWidth: .infinity)
                            .frame(height: 3.5 * scale)
                            .shadow(color: lit ? BraunPalette.amberLED.opacity(0.8) : .clear, radius: lit ? 3.5 * scale : 0)
                    }
                }
            }

            // Recessed pin-matrix socket field
            GeometryReader { geo in
                let gridW = max(1, geo.size.width - labelW - 4 * scale)
                let gridH = max(1, geo.size.height)
                let cellW = gridW / CGFloat(steps)
                let cellH = gridH / 8.0

                HStack(spacing: 4 * scale) {
                    VStack(spacing: 0) {
                        ForEach(0..<8, id: \.self) { row in
                            Text(Self.bitLabels[row])
                                .font(BraunTypography.scaleLabel(size: 7.0 * scale, weight: .semibold))
                                .foregroundStyle(BraunPalette.mutedLabel.opacity(0.82))
                                .frame(width: labelW, height: cellH, alignment: .trailing)
                        }
                    }

                    ZStack {
                        shape
                            .fill(
                                LinearGradient(
                                    colors: [BraunPalette.lcdTop, BraunPalette.lcdMid, BraunPalette.lcdBottom],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                )
                                .shadow(.inner(color: BraunPalette.innerShadow, radius: 4.0 * scale, x: 1.0 * scale, y: 2.2 * scale))
                            )

                        VStack(spacing: 0) {
                            ForEach(0..<8, id: \.self) { row in
                                let bit = 7 - row // top row = bit 7 (CUT), bottom = bit 0 (P0)
                                HStack(spacing: 0) {
                                    ForEach(0..<steps, id: \.self) { step in
                                        let isSet = (sequence[step] & UInt8(1 << bit)) != 0
                                        let isStepLit = activeStep == step
                                        let pinSize = min(cellW, cellH) * 0.56

                                        ZStack {
                                            if isStepLit {
                                                Rectangle()
                                                    .fill(BraunPalette.orange.opacity(colorScheme == .dark ? 0.11 : 0.08))
                                            }

                                            Circle()
                                                .fill(
                                                    isSet
                                                        ? BraunPalette.orange
                                                        : BraunPalette.lcdSegmentOn(for: colorScheme).opacity(0.14)
                                                )
                                                .frame(width: pinSize, height: pinSize)
                                                .overlay(
                                                    Circle()
                                                        .strokeBorder(
                                                            isSet ? BraunPalette.orangeBright.opacity(0.75) : Color.black.opacity(0.22),
                                                            lineWidth: 0.7
                                                        )
                                                )
                                                .shadow(
                                                    color: isSet ? BraunPalette.orange.opacity(0.55) : .clear,
                                                    radius: isSet ? 2.8 * scale : 0
                                                )
                                        }
                                        .frame(width: cellW, height: cellH)
                                    }
                                }
                            }
                        }
                        .clipShape(shape)

                        shape
                            .strokeBorder(
                                LinearGradient(
                                    colors: [BraunPalette.lcdBorder, BraunPalette.lcdBorder.opacity(0.72), BraunPalette.wellRimLight],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                lineWidth: 1.1
                            )
                            .allowsHitTesting(false)
                    }
                    .frame(width: gridW, height: gridH)
                    .contentShape(Rectangle())
                    .gesture(
                        DragGesture(minimumDistance: 0)
                            .onChanged { value in
                                let step = min(max(Int(floor(value.location.x / cellW)), 0), steps - 1)
                                let row = min(max(Int(floor(value.location.y / cellH)), 0), 7)
                                let bit = 7 - row
                                if let last = lastPaintedCell, last.step == step && last.bit == bit {
                                    return
                                }
                                let currentlySet = (sequence[step] & UInt8(1 << bit)) != 0
                                if lastPaintedCell == nil {
                                    paintTargetOn = !currentlySet
                                    onTogglePin(step, bit)
                                    feedback.impactOccurred(intensity: 0.5)
                                } else if currentlySet != paintTargetOn {
                                    onTogglePin(step, bit)
                                    feedback.impactOccurred(intensity: 0.35)
                                }
                                lastPaintedCell = (step, bit)
                            }
                            .onEnded { _ in
                                lastPaintedCell = nil
                            }
                    )
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Binary step sequencer pin matrix")
        .accessibilityHint("Tap or drag pins to program steps")
    }
}

private struct KerfPressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.96 : 1.0)
            .offset(y: configuration.isPressed ? 0.8 : 0)
            .animation(.easeOut(duration: 0.08), value: configuration.isPressed)
    }
}
