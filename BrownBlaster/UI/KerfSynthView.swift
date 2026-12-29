import SwiftUI
import UIKit

/// Hidden vintage-styled synthesizer ("BP32") unlocked by setting all 12 EQ sliders
/// to OFF and holding `60`, or by simultaneously holding `15` and `60`.
struct KerfSynthView: View {
    @Bindable var engine: BrownNoiseEngine
    var router: AudioOutputRouter
    @Binding var themeMode: AppThemeMode
    let width: CGFloat
    let height: CGFloat
    let isWide: Bool
    let scale: CGFloat
    let onOpenOutputSheet: () -> Void

    @State private var isSequencerView = false
    @State private var selectedCategory: KerfPatternCategory = .bach
    @State private var isShowingFXSheet = false
    @State private var isShowingMIDISheet = false
    @State private var isShowingCatalogSheet = false
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var heavyFeedback = UIImpactFeedbackGenerator(style: .medium)
    @State private var bpmDragStart: Float? = nil

    private var activeKeyboardPitchClasses: Set<Int> {
        if engine.kerfSequencerRunning {
            return engine.kerfPattern.pitchClasses
        }
        return engine.kerfScale.pitchClasses
    }

    var body: some View {
        Group {
            if isWide {
                landscapeLayout
            } else {
                portraitLayout
            }
        }
        .frame(width: width, height: height)
        .onAppear {
            selectedCategory = engine.kerfPattern.category
        }
        .onChange(of: engine.kerfPattern) { _, newPattern in
            selectedCategory = newPattern.category
        }
        .sheet(isPresented: $isShowingFXSheet) {
            KerfFXOutputSheet(engine: engine, router: router)
        }
        .sheet(isPresented: $isShowingMIDISheet) {
            KerfBluetoothMIDISheet(engine: engine)
        }
        .sheet(isPresented: $isShowingCatalogSheet) {
            KerfCatalogSheet(engine: engine)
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
        let dialsH = rightUsable * 0.36
        let seqH = rightUsable * 0.30
        let bottomH = rightUsable * 0.34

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
                landscapeBottomRow(panelWidth: rightW)
                    .frame(height: bottomH)
            }
            .frame(width: rightW, height: height)
        }
    }

    private var portraitLayout: some View {
        let gap = 9 * scale
        let headerH = 42 * scale
        let bodyH = max(280, height - headerH - gap * 4)
        let bottomH = min(108 * scale, max(80 * scale, bodyH * 0.132))
        let midH = min(168 * scale, max(122 * scale, bodyH * 0.22))
        let dialsH = min(116 * scale, max(88 * scale, bodyH * 0.16))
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

            waveOutputPanel(isPortrait: true)
                .frame(width: width, height: bottomH)
        }
    }

    // MARK: - Header Panel

    private func headerPanel(showGrille: Bool) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            HStack(spacing: 9 * scale) {
                Text("BP32")
                    .font(BraunTypography.wordmark(size: 16 * scale))
                    .tracking(-0.35)
                    .foregroundStyle(BraunPalette.charcoal)
                    .lineLimit(1)
                    .fixedSize(horizontal: true, vertical: false)

                if showGrille {
                    Button {
                        feedback.impactOccurred(intensity: 0.55)
                        withAnimation(.easeInOut(duration: 0.2)) {
                            isSequencerView.toggle()
                        }
                    } label: {
                        BraunSpeakerGrille(isActive: isSequencerView)
                            .frame(height: 22 * scale)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(KerfPressStyle())
                    .accessibilityLabel("Speaker grille")
                    .accessibilityValue(isSequencerView ? "Melody sequencer" : "Carving block")
                    .accessibilityHint("Switches between the carving block and melody sequencer")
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

    // MARK: - Main Block / Melody Sequencer Viewport

    private func mainViewportPanel(compact: Bool) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            Group {
                if isSequencerView {
                    sequencerViewport(compact: compact)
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
        let keyboardH = (compact ? 50 : 60) * scale
        let isHairMode = engine.kerfWaveFamily == .hair
        let isEightBitMode = engine.kerfWaveFamily == .eightBit

        return VStack(spacing: (compact ? 6 : 7) * scale) {
            if isHairMode {
                // Mutable Instruments Plaits engine navigator: < | [GRN/RED] ENGINE NAME | >
                let plaits = engine.kerfPlaitsEngine
                HStack(spacing: 4.5 * scale) {
                    Button {
                        feedback.impactOccurred(intensity: 0.45)
                        engine.stepPlaitsEngine(delta: -1)
                    } label: {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 8.5 * scale, weight: .bold))
                            .foregroundStyle(BraunPalette.charcoal)
                            .frame(width: 26 * scale, height: toolH)
                    }
                    .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                    .accessibilityLabel("Previous Plaits engine")

                    Button {
                        feedback.impactOccurred(intensity: 0.5)
                        engine.selectOrCycleHairEngine()
                    } label: {
                        HStack(spacing: 5.5 * scale) {
                            Text(plaits.bankLabel)
                                .font(BraunTypography.keycap(size: (compact ? 6.6 : 7.0) * scale, weight: .bold))
                                .tracking(0.4)
                                .foregroundStyle(plaits.isRedBank ? BraunPalette.orange : BraunPalette.plaitsGreen)
                                .padding(.horizontal, 4.5 * scale)
                                .padding(.vertical, 1.5 * scale)
                                .background(
                                    RoundedRectangle(cornerRadius: 3 * scale, style: .continuous)
                                        .fill((plaits.isRedBank ? BraunPalette.orange : BraunPalette.plaitsGreen).opacity(0.14))
                                )

                            Text(plaits.displayName.uppercased())
                                .font(BraunTypography.keycap(size: (compact ? 7.8 : 8.4) * scale, weight: .bold))
                                .tracking(0.35)
                                .foregroundStyle(BraunPalette.charcoal)
                                .lineLimit(1)
                                .minimumScaleFactor(0.65)
                        }
                        .padding(.horizontal, 8 * scale)
                        .frame(maxWidth: .infinity)
                        .frame(height: toolH)
                        .background(
                            RoundedRectangle(cornerRadius: 5 * scale, style: .continuous)
                                .fill(BraunPalette.wellRecess.opacity(0.65))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 5 * scale, style: .continuous)
                                        .strokeBorder(BraunPalette.border.opacity(0.85), lineWidth: 0.75)
                                )
                        )
                    }
                    .buttonStyle(KerfPressStyle())
                    .accessibilityLabel("Active Plaits engine \(plaits.displayName)")
                    .accessibilityHint("Tap to cycle to the next Plaits synth algorithm")

                    Button {
                        feedback.impactOccurred(intensity: 0.45)
                        engine.stepPlaitsEngine(delta: 1)
                    } label: {
                        Image(systemName: "chevron.right")
                            .font(.system(size: 8.5 * scale, weight: .bold))
                            .foregroundStyle(BraunPalette.charcoal)
                            .frame(width: 26 * scale, height: toolH)
                    }
                    .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                    .accessibilityLabel("Next Plaits engine")
                }
                .frame(height: toolH)

                // Live Mutable Plaits waveform LCD (drag X/Y to sweep Timbre & Morph live)
                KerfEngineLCDCanvas(
                    samples: plaits.previewWaveform(
                        harmonics: engine.kerfStrike,
                        timbre: engine.kerfBore,
                        morph: engine.kerfDrift
                    ),
                    xParam: engine.kerfBore,
                    yParam: engine.kerfDrift,
                    scale: scale,
                    accessibilityLabelText: "Plaits waveform display",
                    accessibilityValueText: plaits.displayName,
                    onDragXY: { x, y in
                        engine.kerfBore = x
                        engine.kerfDrift = y
                    }
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else if isEightBitMode {
                // 10 Retro 8-Bit Video Game Sound Generators (PWM, Triangle & HPF)
                let chip = engine.kerfEightBitEngine
                let badgeColor: Color = {
                    switch chip.bankLabel {
                    case "PWM": return BraunPalette.orange
                    case "TRI": return BraunPalette.plaitsGreen
                    default:    return BraunPalette.charcoal
                    }
                }()
                HStack(spacing: 4.5 * scale) {
                    Button {
                        feedback.impactOccurred(intensity: 0.45)
                        engine.stepEightBitEngine(delta: -1)
                    } label: {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 8.5 * scale, weight: .bold))
                            .foregroundStyle(BraunPalette.charcoal)
                            .frame(width: 26 * scale, height: toolH)
                    }
                    .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                    .accessibilityLabel("Previous 8-bit generator")

                    Button {
                        feedback.impactOccurred(intensity: 0.5)
                        engine.selectOrCycleEightBitEngine()
                    } label: {
                        HStack(spacing: 5.5 * scale) {
                            Text(chip.bankLabel)
                                .font(BraunTypography.keycap(size: (compact ? 6.6 : 7.0) * scale, weight: .bold))
                                .tracking(0.4)
                                .foregroundStyle(badgeColor)
                                .padding(.horizontal, 4.5 * scale)
                                .padding(.vertical, 1.5 * scale)
                                .background(
                                    RoundedRectangle(cornerRadius: 3 * scale, style: .continuous)
                                        .fill(badgeColor.opacity(0.14))
                                )

                            Text(chip.displayName.uppercased())
                                .font(BraunTypography.keycap(size: (compact ? 7.8 : 8.4) * scale, weight: .bold))
                                .tracking(0.35)
                                .foregroundStyle(BraunPalette.charcoal)
                                .lineLimit(1)
                                .minimumScaleFactor(0.65)
                        }
                        .padding(.horizontal, 8 * scale)
                        .frame(maxWidth: .infinity)
                        .frame(height: toolH)
                        .background(
                            RoundedRectangle(cornerRadius: 5 * scale, style: .continuous)
                                .fill(BraunPalette.wellRecess.opacity(0.65))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 5 * scale, style: .continuous)
                                        .strokeBorder(BraunPalette.border.opacity(0.85), lineWidth: 0.75)
                                )
                        )
                    }
                    .buttonStyle(KerfPressStyle())
                    .accessibilityLabel("Active 8-bit generator \(chip.displayName)")
                    .accessibilityHint("Tap to cycle to the next 8-bit video game generator")

                    Button {
                        feedback.impactOccurred(intensity: 0.45)
                        engine.stepEightBitEngine(delta: 1)
                    } label: {
                        Image(systemName: "chevron.right")
                            .font(.system(size: 8.5 * scale, weight: .bold))
                            .foregroundStyle(BraunPalette.charcoal)
                            .frame(width: 26 * scale, height: toolH)
                    }
                    .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale))
                    .accessibilityLabel("Next 8-bit generator")
                }
                .frame(height: toolH)

                // Live 8-bit PWM / Triangle / HPF waveform LCD (drag X/Y to sweep knobs 2 & 3 live)
                KerfEngineLCDCanvas(
                    samples: chip.previewWaveform(
                        p1: engine.kerfStrike,
                        p2: engine.kerfBore,
                        p3: engine.kerfDrift
                    ),
                    xParam: engine.kerfBore,
                    yParam: engine.kerfDrift,
                    scale: scale,
                    accessibilityLabelText: "8-bit waveform display",
                    accessibilityValueText: chip.displayName,
                    onDragXY: { x, y in
                        engine.kerfBore = x
                        engine.kerfDrift = y
                    }
                )
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                // 5 carving tools + gesture loop toggle + block reset icon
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

                // Full-width sculpted acoustic block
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
            }

            // Latching Arpeggiator controls + In-sequence / in-scale Braun keyboard
            HStack(spacing: 5 * scale) {
                arpControlColumn(compact: compact)
                    .frame(width: (compact ? 38 : 44) * scale, height: keyboardH)

                KerfInScaleKeyboard(
                    activePitchClasses: activeKeyboardPitchClasses,
                    octaveShift: engine.kerfOctaveShift,
                    isArpLatchMode: engine.kerfArpMode != .off && engine.kerfArpLatch,
                    latchedNotes: engine.kerfArpLatchedNotes,
                    arpPlayingNote: engine.kerfArpPlayingNote,
                    scale: scale,
                    onNoteOn: { midi in engine.triggerKerfMidiNote(midi, velocity: 0.92, sustain: true) },
                    onNoteOff: { midi in engine.releaseKerfMidiNote(midi) },
                    onToggleArpNote: { midi in engine.toggleKerfArpNote(midi) }
                )
                .frame(height: keyboardH)
            }
        }
    }

    private func arpControlColumn(compact: Bool) -> some View {
        let arpActive = engine.kerfArpMode != .off
        let hasLatched = !engine.kerfArpLatchedNotes.isEmpty
        let holdLabel = hasLatched ? "CLR" : (engine.kerfArpLatch ? "HLD" : "MOM")

        return VStack(spacing: 4 * scale) {
            Button {
                feedback.impactOccurred(intensity: 0.55)
                engine.cycleKerfArpMode()
            } label: {
                ZStack(alignment: .topTrailing) {
                    Text(engine.kerfArpMode.shortLabel)
                        .font(BraunTypography.keycap(size: (compact ? 7.2 : 7.8) * scale, weight: .bold))
                        .tracking(0.3)
                        .foregroundStyle(arpActive ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                        .lineLimit(1)
                        .minimumScaleFactor(0.65)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)

                    if arpActive {
                        Circle()
                            .fill(BraunPalette.amberLED)
                            .frame(width: 4.2 * scale, height: 4.2 * scale)
                            .shadow(color: BraunPalette.amberLED.opacity(0.85), radius: 2 * scale)
                            .padding(3 * scale)
                    }
                }
            }
            .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale, isActive: arpActive))
            .simultaneousGesture(
                LongPressGesture(minimumDuration: 0.45).onEnded { _ in
                    heavyFeedback.impactOccurred(intensity: 0.65)
                    engine.disableKerfArp()
                }
            )
            .accessibilityLabel("Arpeggiator mode")
            .accessibilityValue(engine.kerfArpMode.displayName)
            .accessibilityHint("Tap to cycle Off, Up, Down, Up-Down, and Random. Hold to turn off.")

            Button {
                feedback.impactOccurred(intensity: 0.5)
                engine.toggleKerfArpHoldOrClear()
            } label: {
                HStack(spacing: 2 * scale) {
                    Text(holdLabel)
                        .font(BraunTypography.keycap(size: (compact ? 6.8 : 7.4) * scale, weight: .bold))
                        .tracking(0.25)
                        .foregroundStyle(
                            hasLatched
                                ? BraunPalette.orange
                                : (engine.kerfArpLatch && arpActive ? BraunPalette.charcoal : BraunPalette.mutedLabel)
                        )
                        .lineLimit(1)
                        .minimumScaleFactor(0.65)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .buttonStyle(
                BraunKeycapButtonStyle(
                    cornerRadius: 5 * scale,
                    isActive: hasLatched || (arpActive && engine.kerfArpLatch)
                )
            )
            .accessibilityLabel(hasLatched ? "Clear latched arpeggiator notes" : "Arpeggiator latch hold")
            .accessibilityValue(hasLatched ? "\(engine.kerfArpLatchedNotes.count) notes latched" : (engine.kerfArpLatch ? "Hold on" : "Momentary"))

            HStack(spacing: 2.5 * scale) {
                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    engine.shiftKerfOctave(-1)
                } label: {
                    Text("−")
                        .font(BraunTypography.keycap(size: (compact ? 9.0 : 10.0) * scale, weight: .bold))
                        .foregroundStyle(engine.kerfOctaveShift < 0 ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 4 * scale, isActive: engine.kerfOctaveShift < 0))
                .accessibilityLabel("Octave down")

                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    engine.shiftKerfOctave(1)
                } label: {
                    Text("+")
                        .font(BraunTypography.keycap(size: (compact ? 9.0 : 10.0) * scale, weight: .bold))
                        .foregroundStyle(engine.kerfOctaveShift > 0 ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 4 * scale, isActive: engine.kerfOctaveShift > 0))
                .accessibilityLabel("Octave up")
            }
            .frame(height: (compact ? 17 : 20) * scale)
        }
    }

    private func sequencerViewport(compact: Bool) -> some View {
        let tabH = (compact ? 20 : 22) * scale
        let stripH = (compact ? 22 : 25) * scale
        let categoryPresets = KerfPatternPreset.presets(in: selectedCategory)

        return VStack(spacing: (compact ? 5.5 : 6.5) * scale) {
            // 32/64-step melodic + counterpoint/bass LCD piano roll (live Turing Machine steps when mutated)
            KerfMelodyRollView(
                pattern: engine.kerfPattern,
                activeStep: engine.isPlaying && engine.kerfSequencerRunning ? engine.kerfCurrentStep : -1,
                scale: scale,
                overrideSteps: engine.kerfTuringDisplaySteps
            )
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            // Category selector tabs: BACH · IDM·TEC · VGM · PC · TV
            HStack(spacing: 4.0 * scale) {
                ForEach(KerfPatternCategory.allCases) { category in
                    let isSelected = selectedCategory == category
                    Button {
                        feedback.impactOccurred(intensity: 0.45)
                        selectedCategory = category
                        if engine.kerfPattern.category != category,
                           let first = KerfPatternPreset.presets(in: category).first {
                            engine.selectKerfPattern(first, applyDefaultTempo: true)
                        }
                    } label: {
                        Text(category.label)
                            .font(BraunTypography.keycap(size: 7.2 * scale, weight: isSelected ? .bold : .semibold))
                            .tracking(0.35)
                            .foregroundStyle(isSelected ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.80))
                            .lineLimit(1)
                            .minimumScaleFactor(0.65)
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                    .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 4.5 * scale, isActive: isSelected))
                    .accessibilityLabel("\(category.label) category")
                }

                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    isShowingCatalogSheet = true
                } label: {
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 8.5 * scale, weight: .bold))
                        .foregroundStyle(BraunPalette.charcoal.opacity(0.84))
                        .frame(width: 24 * scale, height: tabH)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 4.5 * scale))
                .accessibilityLabel("Search 1,092 songs")
            }
            .frame(height: tabH)

            // One-tap pattern buttons for the active category
            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    LazyHStack(spacing: 4.5 * scale) {
                        ForEach(categoryPresets) { preset in
                            let selected = preset == engine.kerfPattern
                            Button {
                                feedback.impactOccurred(intensity: 0.5)
                                engine.selectKerfPattern(preset, applyDefaultTempo: true)
                            } label: {
                                Text(preset.shortLabel)
                                    .font(BraunTypography.keycap(size: 7.4 * scale, weight: selected ? .bold : .semibold))
                                    .foregroundStyle(selected ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                                    .padding(.horizontal, 7.5 * scale)
                                    .frame(height: stripH - 2 * scale)
                            }
                            .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5 * scale, isActive: selected))
                            .id(preset.id)
                        }
                    }
                }
                .onChange(of: engine.kerfPattern) { _, newPattern in
                    withAnimation(.easeOut(duration: 0.18)) {
                        proxy.scrollTo(newPattern.id, anchor: .center)
                    }
                }
            }
            .frame(height: stripH)
        }
    }

    // MARK: - Rotary Dial Panels (Dynamic for Hair Plaits vs STRIKE · BORE · DRIFT · DECAY)

    private var activeKnobLabels: (String, String, String, String) {
        switch engine.kerfWaveFamily {
        case .hair:     return engine.kerfPlaitsEngine.knobLabels
        case .eightBit: return engine.kerfEightBitEngine.knobLabels
        default:        return ("STRIKE", "BORE", "DRIFT", "DECAY")
        }
    }

    private var portraitDialsPanel: some View {
        let labels = activeKnobLabels
        return BraunPanel(cornerRadius: 11 * scale) {
            HStack(spacing: 4 * scale) {
                knobTile(title: labels.0, value: $engine.kerfStrike, showNumbers: false)
                knobTile(title: labels.1, value: $engine.kerfBore, showNumbers: false)
                knobTile(title: labels.2, value: $engine.kerfDrift, showNumbers: false)
                knobTile(title: labels.3, value: $engine.kerfDecay, showNumbers: false)
            }
            .padding(.horizontal, 6 * scale)
            .padding(.vertical, 6 * scale)
        }
    }

    private var landscapeDialsPanel: some View {
        let labels = activeKnobLabels
        return BraunPanel(cornerRadius: 11 * scale) {
            HStack(spacing: 3 * scale) {
                knobTile(title: labels.0, value: $engine.kerfStrike, showNumbers: false)
                knobTile(title: labels.1, value: $engine.kerfBore, showNumbers: false)
                knobTile(title: labels.2, value: $engine.kerfDrift, showNumbers: false)
                knobTile(title: labels.3, value: $engine.kerfDecay, showNumbers: false)
            }
            .padding(.horizontal, 6 * scale)
            .padding(.vertical, 6 * scale)
        }
    }

    private func knobTile(title: String, value: Binding<Float>, showNumbers: Bool) -> some View {
        VStack(spacing: 2 * scale) {
            BraunRotaryKnob(
                volume: value,
                showScaleNumbers: showNumbers,
                accessibilityLabelText: title
            )
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            moduleLabel(title)
                .frame(height: 11 * scale)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func volumePanel(showNumbers: Bool) -> some View {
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
                    .padding(.top, 2 * scale)

                    moduleLabel("VOLUME")
                        .frame(height: 11 * scale)
                }
                .padding(.horizontal, 8 * scale)
                .padding(.vertical, 6 * scale)

                Circle()
                    .fill(engine.isPlaying ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                    .frame(width: 5.2 * scale, height: 5.2 * scale)
                    .overlay(Circle().strokeBorder(Color.black.opacity(0.18), lineWidth: 0.45))
                    .shadow(
                        color: engine.isPlaying ? BraunPalette.amberLED.opacity(0.8) : .clear,
                        radius: engine.isPlaying ? 3.0 * scale : 0
                    )
                    .padding(.top, 8 * scale)
                    .padding(.trailing, 8 * scale)
            }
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
        if engine.kerfStatusFlash != nil {
            return engine.kerfStatusUnit
        }
        return engine.midiManager.isExternalClockLocked ? "EXT" : "BPM"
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

                moduleLabel("SYNTH")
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
        KerfHoldScrubKeycap(
            title: "SEQ",
            isActive: engine.kerfSequencerRunning,
            showBadgeDot: engine.kerfSwing > 0,
            badgeColor: BraunPalette.amberLED,
            value: engine.kerfSwing,
            scale: scale,
            accessibilityLabelText: "Step sequencer and swing",
            accessibilityValueText: "\(engine.kerfSequencerRunning ? "Running" : "Stopped"), swing \(engine.kerfSwing)",
            accessibilityHintText: "Tap to start or stop sequencer. Hold and drag up or down to set swing from 0 to 128.",
            onTap: {
                feedback.impactOccurred(intensity: 0.55)
                engine.kerfSequencerRunning.toggle()
            },
            onScrubBegin: {
                engine.setKerfSwing(engine.kerfSwing, holdLCD: true)
            },
            onScrubChange: { newValue in
                engine.setKerfSwing(newValue, holdLCD: true)
            },
            onScrubEnd: { _ in
                engine.finishKerfLCDHold()
            }
        )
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
        let turingSummary: String = {
            if engine.kerfTuringAmount == 0 {
                return engine.kerfTuringLockedLoop ? "Turing locked" : "Locked"
            } else if engine.kerfTuringAmount >= 128 {
                return "Turing pure random 128"
            } else {
                return "Turing \(engine.kerfTuringAmount)"
            }
        }()

        return KerfHoldScrubKeycap(
            title: "RND",
            isActive: engine.kerfTuringAmount > 0,
            showBadgeDot: engine.kerfTuringAmount > 0 || engine.kerfTuringLockedLoop,
            badgeColor: engine.kerfTuringAmount > 0 ? BraunPalette.amberLED : BraunPalette.orange.opacity(0.65),
            value: engine.kerfTuringAmount,
            scale: scale,
            accessibilityLabelText: "Randomize melody and Turing Machine",
            accessibilityValueText: turingSummary,
            accessibilityHintText: "Tap to randomize melody without changing the synth engine. Hold and drag up or down for Turing Machine from 0 lock to 128 pure randomness.",
            onTap: {
                heavyFeedback.impactOccurred(intensity: 0.65)
                engine.randomizeKerfPatch()
            },
            onScrubBegin: {
                engine.setKerfTuringAmount(engine.kerfTuringAmount, holdLCD: true)
            },
            onScrubChange: { newValue in
                engine.setKerfTuringAmount(newValue, holdLCD: true)
            },
            onScrubEnd: { didDrag in
                if !didDrag {
                    let toggled = engine.kerfTuringAmount == 0 ? 32 : 0
                    engine.setKerfTuringAmount(toggled, holdLCD: false)
                } else {
                    engine.finishKerfLCDHold()
                }
            }
        )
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
        .accessibilityLabel("Exit BP32 synthesizer")
        .accessibilityHint("Returns to BrownBlaster noise generator")
    }

    // MARK: - Bottom Wave / Output & Landscape Volume Split (No Power Button)

    private func landscapeBottomRow(panelWidth: CGFloat) -> some View {
        let gap = 9 * scale
        let usable = max(0, panelWidth - gap)
        let volW = usable * 0.34
        let waveW = usable * 0.66

        return HStack(spacing: gap) {
            volumePanel(showNumbers: false)
                .frame(width: volW)

            waveOutputPanel(isPortrait: false)
                .frame(width: waveW)
        }
    }

    private func waveOutputPanel(isPortrait: Bool) -> some View {
        BraunPanel(cornerRadius: 11 * scale) {
            HStack(spacing: (isPortrait ? 7 : 4) * scale) {
                ForEach(KerfWaveFamily.allCases) { family in
                    waveColumn(family, isPortrait: isPortrait)
                }
                outputShortcutColumn(isPortrait: isPortrait)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .padding(.horizontal, (isPortrait ? 10 : 6) * scale)
            .padding(.vertical, 7 * scale)
        }
    }

    private func waveColumn(_ family: KerfWaveFamily, isPortrait: Bool) -> some View {
        let isActive = engine.kerfWaveFamily == family
        let keyH = (isPortrait ? 34 : 26) * scale
        let symbol: String = {
            switch family {
            case .mask: return "square.split.2x1"
            case .bend: return "waveform.path"
            case .eightBit: return "stairs"
            case .hair: return "wind"
            }
        }()

        return Button {
            feedback.impactOccurred(intensity: 0.55)
            switch family {
            case .hair:
                engine.selectOrCycleHairEngine()
            case .eightBit:
                engine.selectOrCycleEightBitEngine()
            default:
                engine.kerfWaveFamily = family
            }
        } label: {
            VStack(spacing: 4 * scale) {
                Capsule()
                    .fill(isActive ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                    .frame(width: 13 * scale, height: 3.0 * scale)
                    .overlay(Capsule().strokeBorder(Color.black.opacity(0.18), lineWidth: 0.45))
                    .shadow(color: isActive ? BraunPalette.amberLED.opacity(0.75) : .clear, radius: isActive ? 3.2 * scale : 0)

                Image(systemName: symbol)
                    .font(.system(size: (isPortrait ? 13 : 11) * scale, weight: isActive ? .semibold : .medium))
                    .foregroundStyle(isActive ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                    .frame(maxWidth: .infinity)
                    .frame(height: keyH)
                    .background(BraunKeycapSurface(cornerRadius: 5.5 * scale, isPressed: false, isActive: isActive))

                Text(family.label)
                    .font(BraunTypography.scaleLabel(size: 7.5 * scale, weight: isActive ? .semibold : .medium))
                    .foregroundStyle(isActive ? BraunPalette.charcoal : BraunPalette.mutedLabel)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(KerfPressStyle())
        .accessibilityLabel(
            family == .hair ? "Hair Plaits synth" : (family == .eightBit ? "8-bit chip synth" : "\(family.label) wave family")
        )
        .accessibilityValue(
            isActive
                ? (family == .hair ? engine.kerfPlaitsEngine.displayName : (family == .eightBit ? engine.kerfEightBitEngine.displayName : "Active"))
                : "Inactive"
        )
    }

    private func outputShortcutColumn(isPortrait: Bool) -> some View {
        let keyH = (isPortrait ? 34 : 26) * scale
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

                Text("FX/OUT")
                    .font(BraunTypography.scaleLabel(size: 7.5 * scale, weight: isFXOrExternal ? .semibold : .medium))
                    .foregroundStyle(isFXOrExternal ? BraunPalette.charcoal : BraunPalette.mutedLabel)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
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

                    // Subtle drafting grid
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

// MARK: - In-Scale / In-Sequence Braun Keyboard (Natural Row + Matching Dark Accidentals Above)

private struct KerfKeyboardNote: Identifiable {
    let midi: Int
    let label: String
    let seamIndex: CGFloat
    var id: Int { midi }
}

private struct KerfInScaleKeyboard: View {
    let activePitchClasses: Set<Int>
    let octaveShift: Int
    let isArpLatchMode: Bool
    let latchedNotes: Set<Int>
    let arpPlayingNote: Int
    let scale: CGFloat
    let onNoteOn: (Int) -> Void
    let onNoteOff: (Int) -> Void
    let onToggleArpNote: (Int) -> Void

    private static let noteNames = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
    private static let naturalPitchClasses: Set<Int> = [0, 2, 4, 5, 7, 9, 11]

    @State private var activeMidi: Int? = nil
    @State private var lastToggledMidi: Int? = nil
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    private var layout: (naturals: [KerfKeyboardNote], accidentals: [KerfKeyboardNote]) {
        Self.buildLayout(for: activePitchClasses, octaveShift: octaveShift)
    }

    var body: some View {
        let built = layout
        let naturals = built.naturals
        let accidentals = built.accidentals
        let naturalCount = max(1, naturals.count)
        let spacing = 3.0 * scale

        GeometryReader { geo in
            let totalW = max(1, geo.size.width)
            let totalH = max(1, geo.size.height)
            let colW = totalW / CGFloat(naturalCount)
            let accW = min(colW * 0.64, 38 * scale)
            let accH = totalH * 0.55

            ZStack(alignment: .topLeading) {
                // Bottom row: strictly in-key natural Braun keycaps
                HStack(spacing: spacing) {
                    ForEach(naturals) { key in
                        let isLatched = latchedNotes.contains(key.midi)
                        let isSounding = arpPlayingNote == key.midi
                        let pressed = activeMidi == key.midi || isSounding
                        ZStack(alignment: .bottom) {
                            BraunKeycapSurface(
                                cornerRadius: 5 * scale,
                                isPressed: pressed,
                                isActive: pressed || isLatched
                            )

                            VStack(spacing: 1.5 * scale) {
                                if isLatched {
                                    Circle()
                                        .fill(isSounding ? BraunPalette.orange : BraunPalette.amberLED)
                                        .frame(width: 4 * scale, height: 4 * scale)
                                        .shadow(color: BraunPalette.amberLED.opacity(0.8), radius: 2 * scale)
                                }
                                Text(key.label)
                                    .font(BraunTypography.keycap(size: 7.8 * scale, weight: (pressed || isLatched) ? .bold : .semibold))
                                    .monospacedDigit()
                                    .foregroundStyle((pressed || isLatched) ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                            }
                            .padding(.bottom, 4 * scale)
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .offset(y: pressed ? 1.0 : 0)
                        .animation(.easeOut(duration: 0.05), value: pressed)
                    }
                }
                .frame(width: totalW, height: totalH)

                // Upper row: strictly in-key dark matte accidental keycaps positioned above main notes
                ForEach(accidentals) { acc in
                    let isLatched = latchedNotes.contains(acc.midi)
                    let isSounding = arpPlayingNote == acc.midi
                    let pressed = activeMidi == acc.midi || isSounding
                    let centerX = min(max(acc.seamIndex * colW, accW * 0.52), totalW - accW * 0.52)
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
                                    (pressed || isLatched) ? BraunPalette.orange : Color.white.opacity(0.18),
                                    lineWidth: (pressed || isLatched) ? 1.25 : 0.7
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
                            .foregroundStyle((pressed || isLatched) ? BraunPalette.orangeBright : Color.white.opacity(0.78))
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
                        let hitMidi = resolveMidi(
                            at: value.location,
                            naturals: naturals,
                            accidentals: accidentals,
                            totalW: totalW,
                            colW: colW,
                            accW: accW,
                            accH: accH
                        )
                        if isArpLatchMode {
                            if lastToggledMidi != hitMidi {
                                lastToggledMidi = hitMidi
                                activeMidi = hitMidi
                                feedback.impactOccurred(intensity: 0.5)
                                onToggleArpNote(hitMidi)
                            }
                        } else if activeMidi != hitMidi {
                            if let prev = activeMidi {
                                onNoteOff(prev)
                            }
                            activeMidi = hitMidi
                            feedback.impactOccurred(intensity: 0.5)
                            onNoteOn(hitMidi)
                        }
                    }
                    .onEnded { _ in
                        if isArpLatchMode {
                            lastToggledMidi = nil
                            activeMidi = nil
                        } else {
                            if let prev = activeMidi {
                                onNoteOff(prev)
                            }
                            activeMidi = nil
                        }
                    }
            )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(isArpLatchMode ? "Latching arpeggiator keyboard" : "In-key synthesizer keyboard")
        .accessibilityHint(
            isArpLatchMode
                ? "Tap keys to latch or unlatch notes in the arpeggiator chord"
                : "Tap or slide across notes belonging to the active sequence or scale"
        )
    }

    private func resolveMidi(
        at point: CGPoint,
        naturals: [KerfKeyboardNote],
        accidentals: [KerfKeyboardNote],
        totalW: CGFloat,
        colW: CGFloat,
        accW: CGFloat,
        accH: CGFloat
    ) -> Int {
        if point.y <= accH + 2 && !accidentals.isEmpty {
            let halfHit = accW * 0.56
            var bestMidi: Int? = nil
            var bestDist: CGFloat = halfHit + 1
            for acc in accidentals {
                let cx = min(max(acc.seamIndex * colW, accW * 0.52), totalW - accW * 0.52)
                let dist = abs(point.x - cx)
                if dist <= halfHit && dist < bestDist {
                    bestDist = dist
                    bestMidi = acc.midi
                }
            }
            if let hit = bestMidi {
                return hit
            }
        }
        let idx = min(max(Int(floor(point.x / max(1, colW))), 0), naturals.count - 1)
        return naturals[idx].midi
    }

    private static func buildLayout(for rawPitchClasses: Set<Int>, octaveShift: Int = 0) -> (naturals: [KerfKeyboardNote], accidentals: [KerfKeyboardNote]) {
        let pcs = rawPitchClasses.isEmpty ? naturalPitchClasses : rawPitchClasses
        let octOff = min(max(octaveShift, -2), 2) * 12

        // Primary octave C4..C5 shifted by octaveShift
        var natMidis = ((60 + octOff)...(72 + octOff)).filter { pcs.contains((($0 % 12) + 12) % 12) && naturalPitchClasses.contains((($0 % 12) + 12) % 12) }
        // If sparse (e.g. pentatonic / narrow motif), expand slightly upward so bottom row has 5+ comfortable keys
        if natMidis.count < 5 {
            for m in (73 + octOff)...(79 + octOff) where natMidis.count < 6 {
                let pc = ((m % 12) + 12) % 12
                if pcs.contains(pc) && naturalPitchClasses.contains(pc) {
                    natMidis.append(m)
                }
            }
        }

        // Collect strictly in-key accidentals spanning the natural key range
        let minScan = min(60 + octOff, (natMidis.first ?? (60 + octOff)) - 1)
        let maxScan = max(71 + octOff, (natMidis.last ?? (72 + octOff)))
        var accMidis = (minScan...maxScan).filter { pcs.contains((($0 % 12) + 12) % 12) && !naturalPitchClasses.contains((($0 % 12) + 12) % 12) }

        // Edge fallback: if a pitch set has zero naturals, place accidentals directly on the main row
        if natMidis.isEmpty {
            let fallback = accMidis.isEmpty ? [60, 62, 64, 67, 69].map { $0 + octOff } : accMidis
            return (
                naturals: fallback.enumerated().map { idx, m in
                    KerfKeyboardNote(midi: m, label: noteNames[((m % 12) + 12) % 12], seamIndex: CGFloat(idx))
                },
                accidentals: []
            )
        }

        // Keep at most one octave copy of each accidental pitch class in standard order
        var seenAccPC = Set<Int>()
        accMidis = accMidis.filter { seenAccPC.insert($0 % 12).inserted }

        // Label naturals (append octave digit when a note name repeats in the row, e.g. C and C5)
        var seenNatNames = Set<String>()
        let naturals: [KerfKeyboardNote] = natMidis.enumerated().map { idx, midi in
            let base = noteNames[midi % 12]
            let label = seenNatNames.contains(base) ? "\(base)\((midi / 12) - 1)" : base
            seenNatNames.insert(base)
            return KerfKeyboardNote(midi: midi, label: label, seamIndex: CGFloat(idx))
        }

        // Group accidentals by insertion boundary `k` in naturals so multiple accidentals never collide
        var buckets: [Int: [Int]] = [:]
        for midi in accMidis {
            let k = natMidis.firstIndex(where: { $0 > midi }) ?? natMidis.count
            buckets[k, default: []].append(midi)
        }

        var accidentals: [KerfKeyboardNote] = []
        for (k, group) in buckets.sorted(by: { $0.key < $1.key }) {
            let baseSeam: CGFloat
            if k == 0 {
                baseSeam = 0.34
            } else if k >= natMidis.count {
                baseSeam = CGFloat(natMidis.count) - 0.34
            } else {
                baseSeam = CGFloat(k)
            }

            if group.count == 1 {
                let m = group[0]
                accidentals.append(KerfKeyboardNote(midi: m, label: noteNames[m % 12], seamIndex: baseSeam))
            } else {
                let spread = min(0.56, 0.28 * CGFloat(group.count - 1))
                for (i, m) in group.enumerated() {
                    let frac = CGFloat(i) / CGFloat(group.count - 1) - 0.5
                    let seam = baseSeam + frac * spread
                    accidentals.append(KerfKeyboardNote(midi: m, label: noteNames[m % 12], seamIndex: seam))
                }
            }
        }

        return (naturals: naturals, accidentals: accidentals)
    }
}

// MARK: - 32-Step Melodic + Counterpoint Roll Visualizer

private struct KerfMelodyRollView: View {
    let pattern: KerfPatternPreset
    let activeStep: Int
    let scale: CGFloat
    var overrideSteps: [(note: Int?, bass: Int?)]? = nil

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let displaySteps: [(note: Int?, bass: Int?)] = {
            if let custom = overrideSteps, !custom.isEmpty {
                return custom
            }
            return pattern.melodySteps.map { ($0.note, $0.bassNote) }
        }()
        let shape = RoundedRectangle(cornerRadius: 7 * scale, style: .continuous)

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
                let count = max(1, displaySteps.count)
                let colW = plotW / CGFloat(count)

                let gridStride = count >= 64 ? 8 : 4
                for col in stride(from: 0, through: count, by: gridStride) {
                    let x = padX + CGFloat(col) * colW
                    var line = Path()
                    line.move(to: CGPoint(x: x, y: padY))
                    line.addLine(to: CGPoint(x: x, y: size.height - padY))
                    context.stroke(
                        line,
                        with: .color(ink.opacity(col % (gridStride * 2) == 0 ? 0.20 : 0.09)),
                        style: StrokeStyle(lineWidth: 0.7 * scale)
                    )
                }

                if activeStep >= 0 && activeStep < count {
                    let px = padX + CGFloat(activeStep) * colW
                    let colRect = CGRect(x: px, y: padY, width: max(2.0 * scale, colW), height: plotH)
                    context.fill(
                        Path(colRect),
                        with: .color(BraunPalette.orange.opacity(colorScheme == .dark ? 0.18 : 0.14))
                    )
                }

                let allNotes = displaySteps.flatMap { [$0.note, $0.bass].compactMap { $0 } }
                let minMidi = CGFloat((allNotes.min() ?? 42) - 2)
                let maxMidi = CGFloat((allNotes.max() ?? 78) + 2)
                let span = max(12, maxMidi - minMidi)

                for (idx, step) in displaySteps.enumerated() {
                    let isLit = idx == activeStep
                    let x = padX + CGFloat(idx) * colW + colW * 0.10
                    let w = max(1.8 * scale, colW * 0.78)

                    if let bass = step.bass {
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

private struct KerfEngineLCDCanvas: View {
    let samples: [Float]
    let xParam: Float
    let yParam: Float
    let scale: CGFloat
    let accessibilityLabelText: String
    let accessibilityValueText: String
    let onDragXY: (Float, Float) -> Void

    @Environment(\.colorScheme) private var colorScheme
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var lastBucket: Int = -1

    var body: some View {
        let radius = 7 * scale
        let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)

        GeometryReader { geo in
            ZStack {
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

                    // Subtle drafting grid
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

                    guard samples.count >= 2 else { return }
                    let denom = CGFloat(samples.count - 1)
                    var pts: [CGPoint] = []
                    pts.reserveCapacity(samples.count)
                    for i in 0..<samples.count {
                        let u = CGFloat(i) / denom
                        let x = padX + u * plotW
                        let val = CGFloat(min(max(samples[i], -1), 1))
                        let y = midY - val * (plotH * 0.44)
                        pts.append(CGPoint(x: x, y: y))
                    }

                    // Layered Plaits contour echoes
                    for layer in stride(from: 3, through: 1, by: -1) {
                        let frac = CGFloat(layer) / 4.0
                        let yShift = frac * 9 * scale
                        let compress = 1.0 - frac * 0.26
                        var echo = Path()
                        for (idx, pt) in pts.enumerated() {
                            let y = midY + (pt.y - midY) * compress + yShift
                            if idx == 0 { echo.move(to: CGPoint(x: pt.x, y: y)) }
                            else { echo.addLine(to: CGPoint(x: pt.x, y: y)) }
                        }
                        context.stroke(
                            echo,
                            with: .color(ink.opacity((1.0 - frac) * 0.22)),
                            style: StrokeStyle(lineWidth: 0.95 * scale, lineCap: .round, lineJoin: .round)
                        )
                    }

                    var wavePath = Path()
                    wavePath.move(to: pts[0])
                    for i in 1..<pts.count { wavePath.addLine(to: pts[i]) }

                    var fillPath = wavePath
                    fillPath.addLine(to: CGPoint(x: padX + plotW, y: size.height - padY))
                    fillPath.addLine(to: CGPoint(x: padX, y: size.height - padY))
                    fillPath.closeSubpath()

                    let fillColors: [Color] = colorScheme == .dark
                        ? [Color(hex: 0xB8E0BE, opacity: 0.30), Color(hex: 0x8EC498, opacity: 0.12), Color(hex: 0x6AA375, opacity: 0.03)]
                        : [Color(hex: 0x1C201B, opacity: 0.26), Color(hex: 0x1C201B, opacity: 0.10), Color(hex: 0x1C201B, opacity: 0.02)]
                    context.fill(
                        fillPath,
                        with: .linearGradient(
                            Gradient(colors: fillColors),
                            startPoint: CGPoint(x: 0, y: padY),
                            endPoint: CGPoint(x: 0, y: size.height - padY)
                        )
                    )

                    if colorScheme == .dark {
                        context.stroke(
                            wavePath,
                            with: .color(Color(hex: 0x95E09D, opacity: 0.30)),
                            style: StrokeStyle(lineWidth: 4.0 * scale, lineCap: .round, lineJoin: .round)
                        )
                    }
                    context.stroke(
                        wavePath,
                        with: .color(colorScheme == .dark ? Color(hex: 0xDCF0DC, opacity: 0.95) : Color(hex: 0x1C201B, opacity: 0.88)),
                        style: StrokeStyle(lineWidth: 1.9 * scale, lineCap: .round, lineJoin: .round)
                    )

                    // Interactive Braun XY reticle mapped to knobs 2 (X) & 3 (Y)
                    let cx = padX + CGFloat(min(max(xParam, 0), 1)) * plotW
                    let cy = padY + (1.0 - CGFloat(min(max(yParam, 0), 1))) * plotH
                    var vCross = Path()
                    vCross.move(to: CGPoint(x: cx, y: padY))
                    vCross.addLine(to: CGPoint(x: cx, y: size.height - padY))
                    context.stroke(vCross, with: .color(BraunPalette.orange.opacity(0.28)), style: StrokeStyle(lineWidth: 0.85 * scale))

                    var hCross = Path()
                    hCross.move(to: CGPoint(x: padX, y: cy))
                    hCross.addLine(to: CGPoint(x: size.width - padX, y: cy))
                    context.stroke(hCross, with: .color(BraunPalette.orange.opacity(0.28)), style: StrokeStyle(lineWidth: 0.85 * scale))

                    let r = 6.0 * scale
                    let ring = Path(ellipseIn: CGRect(x: cx - r, y: cy - r, width: r * 2, height: r * 2))
                    context.fill(ring, with: .color(BraunPalette.orange.opacity(0.22)))
                    context.stroke(ring, with: .color(BraunPalette.orange), style: StrokeStyle(lineWidth: 1.5 * scale))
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
                        let x = Float(min(max((value.location.x - padX) / plotW, 0), 1))
                        let y = Float(min(max(1.0 - (value.location.y - padY) / plotH, 0), 1))
                        let bucket = Int(x * 10) * 16 + Int(y * 10)
                        if bucket != lastBucket {
                            lastBucket = bucket
                            feedback.impactOccurred(intensity: 0.26)
                        }
                        onDragXY(x, y)
                    }
                    .onEnded { _ in
                        lastBucket = -1
                    }
            )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityLabelText)
        .accessibilityValue(accessibilityValueText)
        .accessibilityHint("Drag horizontally and vertically to modulate sound parameters")
    }
}

/// Tactile Braun keycap that acts as a standard tap button and also enters a 0...128 vertical
/// scrub control when pressed & held (>= 220ms) or dragged vertically (>= 10pt).
private struct KerfHoldScrubKeycap: View {
    let title: String
    let isActive: Bool
    let showBadgeDot: Bool
    let badgeColor: Color
    let value: Int
    let scale: CGFloat
    let accessibilityLabelText: String
    let accessibilityValueText: String
    let accessibilityHintText: String
    let onTap: () -> Void
    let onScrubBegin: () -> Void
    let onScrubChange: (Int) -> Void
    let onScrubEnd: (Bool) -> Void

    @State private var isPressed = false
    @State private var isScrubbing = false
    @State private var didDrag = false
    @State private var startValue = 0
    @State private var lastEmittedValue = 0
    @State private var anchorY: CGFloat = 0
    @State private var currentY: CGFloat = 0
    @State private var holdTask: Task<Void, Never>? = nil
    @State private var tickFeedback = UIImpactFeedbackGenerator(style: .light)
    @State private var holdFeedback = UIImpactFeedbackGenerator(style: .medium)

    var body: some View {
        let highlighted = isActive || isScrubbing

        ZStack(alignment: .topTrailing) {
            Text(title)
                .font(BraunTypography.keycap(size: 9.2 * scale, weight: highlighted ? .bold : .semibold))
                .foregroundStyle(highlighted ? BraunPalette.orange : BraunPalette.charcoal)
                .frame(maxWidth: .infinity, maxHeight: .infinity)

            if showBadgeDot {
                Circle()
                    .fill(badgeColor)
                    .frame(width: 4.0 * scale, height: 4.0 * scale)
                    .shadow(color: badgeColor.opacity(0.7), radius: 2.0 * scale)
                    .padding(.top, 3.0 * scale)
                    .padding(.trailing, 3.2 * scale)
            }
        }
        .background(
            BraunKeycapSurface(
                cornerRadius: 5.5 * scale,
                isPressed: isPressed,
                isActive: highlighted
            )
        )
        .offset(y: isPressed ? 1.1 : 0)
        .animation(.easeOut(duration: 0.08), value: isPressed)
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .onChanged { gesture in
                    currentY = gesture.location.y
                    if !isPressed {
                        isPressed = true
                        isScrubbing = false
                        didDrag = false
                        startValue = value
                        lastEmittedValue = value
                        anchorY = gesture.startLocation.y
                        holdTask?.cancel()
                        holdTask = Task { @MainActor in
                            try? await Task.sleep(nanoseconds: 220_000_000)
                            guard !Task.isCancelled, isPressed, !isScrubbing else { return }
                            isScrubbing = true
                            anchorY = currentY
                            startValue = value
                            lastEmittedValue = value
                            holdFeedback.impactOccurred(intensity: 0.72)
                            onScrubBegin()
                        }
                    }

                    if !isScrubbing && abs(gesture.translation.height) >= 10 {
                        holdTask?.cancel()
                        holdTask = nil
                        isScrubbing = true
                        didDrag = true
                        anchorY = gesture.startLocation.y
                        startValue = value
                        lastEmittedValue = value
                        holdFeedback.impactOccurred(intensity: 0.65)
                        onScrubBegin()
                    }

                    if isScrubbing {
                        let dy = -(gesture.location.y - anchorY)
                        if abs(dy) >= 4 {
                            didDrag = true
                        }
                        let nextVal = min(max(startValue + Int((dy / 1.2).rounded()), 0), 128)
                        if nextVal != lastEmittedValue {
                            let prev = lastEmittedValue
                            lastEmittedValue = nextVal
                            if nextVal == 0 || nextVal == 128 {
                                holdFeedback.impactOccurred(intensity: 0.72)
                            } else if nextVal / 4 != prev / 4 {
                                tickFeedback.impactOccurred(intensity: 0.34)
                            }
                            onScrubChange(nextVal)
                        }
                    }
                }
                .onEnded { _ in
                    holdTask?.cancel()
                    holdTask = nil
                    let wasScrubbing = isScrubbing
                    let hadDrag = didDrag
                    isPressed = false
                    isScrubbing = false
                    didDrag = false
                    if wasScrubbing {
                        onScrubEnd(hadDrag)
                    } else {
                        onTap()
                    }
                }
        )
        .onDisappear {
            holdTask?.cancel()
            holdTask = nil
        }
        .accessibilityElement(children: .ignore)
        .accessibilityAddTraits(.isButton)
        .accessibilityLabel(accessibilityLabelText)
        .accessibilityValue(accessibilityValueText)
        .accessibilityHint(accessibilityHintText)
        .accessibilityAction {
            onTap()
        }
        .accessibilityAdjustableAction { direction in
            switch direction {
            case .increment:
                onScrubChange(min(128, value + 8))
                onScrubEnd(true)
            case .decrement:
                onScrubChange(max(0, value - 8))
                onScrubEnd(true)
            @unknown default:
                break
            }
        }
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
