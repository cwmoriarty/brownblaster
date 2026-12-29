import SwiftUI
import UIKit

// MARK: - Kerf FX Rack + Connect to a Device Sheet (Opened by clicking "Out" in Kerf Mode)

struct KerfFXOutputSheet: View {
    @Bindable var engine: BrownNoiseEngine
    var router: AudioOutputRouter

    @Environment(\.dismiss) private var dismiss
    @State private var draggedFX: KerfFXType? = nil
    @State private var dragOffsetY: CGFloat = 0
    @State private var dragOriginDelta: CGFloat = 0
    @State private var cardHeight: CGFloat = 128
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)
    @State private var swapFeedback = UIImpactFeedbackGenerator(style: .medium)

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    fxSection
                    connectToDeviceDivider
                    OutputDevicePickerContent(router: router)
                    Text("DSP engines include open-source topologies inspired by Mutable Instruments Plaits (MIT License, Émilie Gillet).")
                        .font(.system(size: 11, weight: .regular))
                        .foregroundStyle(BraunPalette.mutedLabel)
                        .padding(.top, 4)
                }
                .padding(16)
            }
            .scrollDisabled(draggedFX != nil)
            .background(BraunPalette.chassis.ignoresSafeArea())
            .navigationTitle("FX & Output")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        feedback.impactOccurred(intensity: 0.5)
                        withAnimation(.easeInOut(duration: 0.2)) {
                            engine.resetKerfFXChain()
                        }
                    } label: {
                        Image(systemName: "arrow.counterclockwise")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(BraunPalette.mutedLabel)
                    }
                    .accessibilityLabel("Reset FX chain")
                }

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

    private var fxSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("EFFECTS CHAIN · DRAG TO REORDER")
                    .font(BraunTypography.moduleTitle(size: 10))
                    .tracking(0.75)
                    .foregroundStyle(BraunPalette.mutedLabel)

                Spacer()

                Text("\(engine.activeKerfFXCount) ON")
                    .font(BraunTypography.scaleLabel(size: 9, weight: .bold))
                    .tracking(0.5)
                    .foregroundStyle(engine.activeKerfFXCount > 0 ? BraunPalette.orange : BraunPalette.mutedLabel)
            }

            VStack(spacing: 10) {
                ForEach(Array(engine.kerfFXSlots.enumerated()), id: \.element.id) { index, slot in
                    let isDraggingThis = draggedFX == slot.type
                    KerfFXUnitCard(
                        slot: slot,
                        orderNumber: index + 1,
                        isDragging: isDraggingThis,
                        onToggle: {
                            feedback.impactOccurred(intensity: 0.55)
                            engine.toggleKerfFX(slot.type)
                        },
                        onChangeKnob: { knob, value in
                            engine.setKerfFXParam(slot.type, knob: knob, value: value)
                        },
                        onDragChanged: { dy in
                            if draggedFX == nil {
                                draggedFX = slot.type
                                dragOriginDelta = 0
                                feedback.impactOccurred(intensity: 0.6)
                            }
                            guard draggedFX == slot.type else { return }
                            let stepH = max(96, cardHeight + 10)
                            var adjusted = dy - dragOriginDelta
                            guard let currentIdx = engine.kerfFXSlots.firstIndex(where: { $0.type == slot.type }) else { return }
                            if adjusted > stepH * 0.52 && currentIdx < engine.kerfFXSlots.count - 1 {
                                withAnimation(.spring(response: 0.24, dampingFraction: 0.84)) {
                                    engine.moveKerfFX(from: currentIdx, to: currentIdx + 1)
                                }
                                dragOriginDelta += stepH
                                adjusted -= stepH
                                swapFeedback.impactOccurred(intensity: 0.55)
                            } else if adjusted < -stepH * 0.52 && currentIdx > 0 {
                                withAnimation(.spring(response: 0.24, dampingFraction: 0.84)) {
                                    engine.moveKerfFX(from: currentIdx, to: currentIdx - 1)
                                }
                                dragOriginDelta -= stepH
                                adjusted += stepH
                                swapFeedback.impactOccurred(intensity: 0.55)
                            }
                            dragOffsetY = adjusted
                        },
                        onDragEnded: {
                            withAnimation(.spring(response: 0.24, dampingFraction: 0.85)) {
                                draggedFX = nil
                                dragOffsetY = 0
                                dragOriginDelta = 0
                            }
                        }
                    )
                    .background(
                        GeometryReader { geo in
                            Color.clear.onAppear {
                                if geo.size.height > 80 {
                                    cardHeight = geo.size.height
                                }
                            }
                        }
                    )
                    .offset(y: isDraggingThis ? dragOffsetY : 0)
                    .scaleEffect(isDraggingThis ? 1.02 : 1.0)
                    .zIndex(isDraggingThis ? 10 : 0)
                    .shadow(
                        color: isDraggingThis ? Color.black.opacity(0.24) : .clear,
                        radius: isDraggingThis ? 12 : 0,
                        x: 0,
                        y: isDraggingThis ? 6 : 0
                    )
                }
            }
            .coordinateSpace(name: "fxChainSpace")
        }
    }

    private var connectToDeviceDivider: some View {
        VStack(alignment: .leading, spacing: 6) {
            Rectangle()
                .fill(BraunPalette.border.opacity(0.8))
                .frame(height: 1)
                .padding(.vertical, 2)

            Text("CONNECT TO A DEVICE")
                .font(BraunTypography.moduleTitle(size: 11))
                .tracking(0.8)
                .foregroundStyle(BraunPalette.charcoal)
        }
    }
}

private struct KerfFXUnitCard: View {
    let slot: KerfFXSlotState
    let orderNumber: Int
    let isDragging: Bool
    let onToggle: () -> Void
    let onChangeKnob: (Int, Float) -> Void
    let onDragChanged: (CGFloat) -> Void
    let onDragEnded: () -> Void

    var body: some View {
        let labels = slot.type.knobLabels

        BraunPanel(
            cornerRadius: 11,
            accentTint: slot.isEnabled ? BraunPalette.orange.opacity(0.05) : .clear,
            accentBorder: isDragging
                ? BraunPalette.orange
                : (slot.isEnabled ? BraunPalette.orange.opacity(0.45) : nil)
        ) {
            VStack(spacing: 8) {
                HStack(spacing: 8) {
                    // Dedicated tactile Braun drag-and-drop grip handle
                    KerfDragGripHandle(isDragging: isDragging)
                        .gesture(
                            DragGesture(minimumDistance: 2, coordinateSpace: .named("fxChainSpace"))
                                .onChanged { value in
                                    onDragChanged(value.translation.height)
                                }
                                .onEnded { _ in
                                    onDragEnded()
                                }
                        )

                    Text("\(orderNumber)")
                        .font(BraunTypography.scaleLabel(size: 9, weight: .bold))
                        .monospacedDigit()
                        .foregroundStyle(BraunPalette.mutedLabel)
                        .frame(width: 14, alignment: .center)

                    Circle()
                        .fill(slot.isEnabled ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                        .frame(width: 7, height: 7)
                        .shadow(color: slot.isEnabled ? BraunPalette.amberLED.opacity(0.8) : .clear, radius: 3)

                    Text(slot.type.displayName)
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundStyle(slot.isEnabled ? BraunPalette.charcoal : BraunPalette.mutedLabel)

                    Spacer()

                    Button(action: onToggle) {
                        Text(slot.isEnabled ? "ON" : "OFF")
                            .font(BraunTypography.keycap(size: 9.5, weight: .bold))
                            .tracking(0.5)
                            .foregroundStyle(slot.isEnabled ? BraunPalette.orange : BraunPalette.mutedLabel)
                            .frame(width: 44, height: 24)
                    }
                    .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5, isActive: slot.isEnabled))
                    .accessibilityLabel("\(slot.type.displayName) power")
                    .accessibilityValue(slot.isEnabled ? "On" : "Off")
                }

                // 4 tactile Braun rotary knobs for every FX unit
                HStack(spacing: 4) {
                    fxKnob(label: labels.0, knobIndex: 0, value: slot.p1)
                    fxKnob(label: labels.1, knobIndex: 1, value: slot.p2)
                    fxKnob(label: labels.2, knobIndex: 2, value: slot.p3)
                    fxKnob(label: labels.3, knobIndex: 3, value: slot.p4)
                }
                .opacity(slot.isEnabled ? 1.0 : 0.56)
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 10)
        }
    }

    private func fxKnob(label: String, knobIndex: Int, value: Float) -> some View {
        let binding = Binding<Float>(
            get: { value },
            set: { onChangeKnob(knobIndex, $0) }
        )
        return VStack(spacing: 2) {
            BraunRotaryKnob(volume: binding, showScaleNumbers: false)
                .frame(height: 50)
            Text(label)
                .font(BraunTypography.moduleTitle(size: 7.8))
                .tracking(0.45)
                .foregroundStyle(BraunPalette.mutedLabel)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
        .accessibilityLabel("\(slot.type.displayName) \(label)")
    }
}

private struct KerfDragGripHandle: View {
    let isDragging: Bool

    var body: some View {
        VStack(spacing: 3) {
            ForEach(0..<3, id: \.self) { _ in
                HStack(spacing: 3) {
                    Circle().frame(width: 2.8, height: 2.8)
                    Circle().frame(width: 2.8, height: 2.8)
                }
            }
        }
        .foregroundStyle(isDragging ? BraunPalette.orange : BraunPalette.mutedLabel.opacity(0.72))
        .frame(width: 26, height: 28)
        .contentShape(Rectangle())
        .accessibilityLabel("Reorder effect")
        .accessibilityHint("Drag up or down to change effect order")
    }
}

// MARK: - Bluetooth MIDI Pairing & Full Parameter CC Map Sheet

struct KerfBluetoothMIDISheet: View {
    @Bindable var engine: BrownNoiseEngine

    @Environment(\.dismiss) private var dismiss
    @State private var showFXTargets = false
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    var body: some View {
        let midi = engine.midiManager
        let filteredTargets = KerfMidiTarget.allCases.filter { $0.isFX == showFXTargets }

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    statusCard(midi: midi)
                    midiOutAndClockSection(midi: midi)
                    btCentralSection(midi: midi)
                    ccMapSection(midi: midi, targets: filteredTargets)
                }
                .padding(16)
            }
            .background(BraunPalette.chassis.ignoresSafeArea())
            .navigationTitle("Bluetooth MIDI")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        midi.learningTarget = nil
                        dismiss()
                    }
                    .fontWeight(.semibold)
                    .foregroundStyle(BraunPalette.orange)
                }
            }
            .onAppear {
                midi.startIfNeeded()
            }
        }
        .presentationDetents([.large])
        .presentationBackground(BraunPalette.chassis)
    }

    private func statusCard(midi: KerfMIDIManager) -> some View {
        BraunPanel(
            accentBorder: midi.isConnected ? BraunPalette.orange.opacity(0.45) : nil
        ) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(midi.isConnected ? BraunPalette.orange.opacity(0.15) : BraunPalette.wellRecess)
                        .frame(width: 40, height: 40)

                    Image(systemName: "pianokeys")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(midi.isConnected ? BraunPalette.orange : BraunPalette.mutedLabel)
                }

                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(midi.isConnected ? BraunPalette.amberLED : BraunPalette.inactiveLED)
                            .frame(width: 7, height: 7)
                            .shadow(color: midi.isConnected ? BraunPalette.amberLED.opacity(0.8) : .clear, radius: 3)

                        Text(midi.isConnected ? "MIDI ACTIVE" : "WAITING FOR MIDI")
                            .font(BraunTypography.moduleTitle(size: 10))
                            .tracking(0.6)
                            .foregroundStyle(BraunPalette.mutedLabel)

                        if midi.isExternalClockLocked {
                            Text("EXT CLK")
                                .font(BraunTypography.keycap(size: 8, weight: .bold))
                                .foregroundStyle(BraunPalette.orange)
                                .padding(.horizontal, 5)
                                .padding(.vertical, 1.5)
                                .background(
                                    RoundedRectangle(cornerRadius: 3.5, style: .continuous)
                                        .fill(BraunPalette.orange.opacity(0.14))
                                )
                        }
                    }

                    let allConnected = Array(NSOrderedSet(array: midi.connectedSources + midi.connectedDestinations)) as? [String] ?? (midi.connectedSources + midi.connectedDestinations)
                    Text(allConnected.isEmpty ? "Virtual Out Ready" : allConnected.joined(separator: ", "))
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(BraunPalette.charcoal)

                    Text(midi.lastEventSummary)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(BraunPalette.mutedLabel)
                        .lineLimit(1)
                }

                Spacer()

                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    midi.refreshSources()
                } label: {
                    Image(systemName: "arrow.clockwise")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(BraunPalette.charcoal)
                        .frame(width: 30, height: 28)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 6))
                .accessibilityLabel("Refresh MIDI devices")
            }
            .padding(14)
        }
    }

    private func midiOutAndClockSection(midi: KerfMIDIManager) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("MIDI OUT & CLOCK SYNC")
                .font(BraunTypography.moduleTitle(size: 10))
                .tracking(0.7)
                .foregroundStyle(BraunPalette.mutedLabel)

            BraunPanel {
                VStack(spacing: 10) {
                    // Row 1: MIDI Notes Out toggle + Channel 1..16 stepper
                    HStack(spacing: 10) {
                        VStack(alignment: .leading, spacing: 1) {
                            Text("MIDI Out Notes")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(BraunPalette.charcoal)
                            Text(
                                midi.connectedDestinations.isEmpty
                                    ? "BP32 virtual port"
                                    : midi.connectedDestinations.joined(separator: ", ")
                            )
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(BraunPalette.mutedLabel)
                            .lineLimit(1)
                        }

                        Spacer()

                        // Output MIDI Channel 1..16
                        HStack(spacing: 4) {
                            Button {
                                feedback.impactOccurred(intensity: 0.45)
                                midi.midiOutChannel = midi.midiOutChannel > 1 ? midi.midiOutChannel - 1 : 16
                            } label: {
                                Image(systemName: "minus")
                                    .font(.system(size: 9, weight: .bold))
                                    .foregroundStyle(BraunPalette.charcoal)
                                    .frame(width: 24, height: 24)
                            }
                            .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5))
                            .accessibilityLabel("Previous MIDI channel")

                            Text("CH \(midi.midiOutChannel)")
                                .font(BraunTypography.scaleLabel(size: 10, weight: .bold))
                                .monospacedDigit()
                                .foregroundStyle(BraunPalette.charcoal)
                                .frame(width: 36, alignment: .center)

                            Button {
                                feedback.impactOccurred(intensity: 0.45)
                                midi.midiOutChannel = midi.midiOutChannel < 16 ? midi.midiOutChannel + 1 : 1
                            } label: {
                                Image(systemName: "plus")
                                    .font(.system(size: 9, weight: .bold))
                                    .foregroundStyle(BraunPalette.charcoal)
                                    .frame(width: 24, height: 24)
                            }
                            .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5))
                            .accessibilityLabel("Next MIDI channel")
                        }

                        Button {
                            feedback.impactOccurred(intensity: 0.5)
                            midi.midiOutNotesEnabled.toggle()
                        } label: {
                            Text(midi.midiOutNotesEnabled ? "ON" : "OFF")
                                .font(BraunTypography.keycap(size: 9.5, weight: .bold))
                                .foregroundStyle(midi.midiOutNotesEnabled ? BraunPalette.orange : BraunPalette.mutedLabel)
                                .frame(width: 44, height: 24)
                        }
                        .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5, isActive: midi.midiOutNotesEnabled))
                        .accessibilityLabel("MIDI Out notes")
                        .accessibilityValue(midi.midiOutNotesEnabled ? "On" : "Off")
                    }

                    Divider()
                        .overlay(BraunPalette.border.opacity(0.6))

                    // Row 2: Clock Sync 3-way selector (OFF | SEND | SYNC)
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text("Clock Sync (24 PPQN)")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(BraunPalette.charcoal)
                            Spacer()
                            Text(
                                midi.isExternalClockLocked
                                    ? "Locked \(Int(engine.kerfBPM.rounded())) BPM"
                                    : midi.midiClockMode.summary
                            )
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(midi.isExternalClockLocked ? BraunPalette.orange : BraunPalette.mutedLabel)
                            .lineLimit(1)
                        }

                        HStack(spacing: 6) {
                            ForEach(KerfMidiClockMode.allCases) { mode in
                                let active = midi.midiClockMode == mode
                                Button {
                                    feedback.impactOccurred(intensity: 0.5)
                                    midi.midiClockMode = mode
                                } label: {
                                    Text(mode.label)
                                        .font(BraunTypography.keycap(size: 9.5, weight: .bold))
                                        .tracking(0.4)
                                        .foregroundStyle(active ? BraunPalette.orange : BraunPalette.charcoal)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 28)
                                }
                                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5.5, isActive: active))
                                .accessibilityLabel("MIDI Clock \(mode.label)")
                            }
                        }
                    }
                }
                .padding(12)
            }
        }
    }

    private func btCentralSection(midi: KerfMIDIManager) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("BLUETOOTH LE MIDI DEVICES")
                .font(BraunTypography.moduleTitle(size: 10))
                .tracking(0.7)
                .foregroundStyle(BraunPalette.mutedLabel)

            BraunPanel {
                BluetoothMIDICentralRepresentable {
                    midi.refreshSources()
                }
                .frame(height: 220)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            }
        }
    }

    private func ccMapSection(midi: KerfMIDIManager, targets: [KerfMidiTarget]) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("MIDI CC MAP & LEARN")
                    .font(BraunTypography.moduleTitle(size: 10))
                    .tracking(0.7)
                    .foregroundStyle(BraunPalette.mutedLabel)

                Spacer()

                Button {
                    feedback.impactOccurred(intensity: 0.45)
                    midi.resetCCDefaults()
                } label: {
                    Text("Reset CC")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(BraunPalette.orange)
                }
                .buttonStyle(.plain)
            }

            let synthCount = KerfMidiTarget.allCases.filter { !$0.isFX }.count
            let fxCount = KerfMidiTarget.allCases.filter { $0.isFX }.count

            HStack(spacing: 6) {
                Button {
                    showFXTargets = false
                } label: {
                    Text("SYNTH (\(synthCount))")
                        .font(BraunTypography.keycap(size: 10, weight: .bold))
                        .foregroundStyle(!showFXTargets ? BraunPalette.orange : BraunPalette.charcoal)
                        .frame(maxWidth: .infinity)
                        .frame(height: 30)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 6, isActive: !showFXTargets))

                Button {
                    showFXTargets = true
                } label: {
                    Text("FX RACK (\(fxCount))")
                        .font(BraunTypography.keycap(size: 10, weight: .bold))
                        .foregroundStyle(showFXTargets ? BraunPalette.orange : BraunPalette.charcoal)
                        .frame(maxWidth: .infinity)
                        .frame(height: 30)
                }
                .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 6, isActive: showFXTargets))
            }

            BraunPanel {
                VStack(spacing: 0) {
                    ForEach(Array(targets.enumerated()), id: \.element.id) { idx, target in
                        let isLearning = midi.learningTarget == target
                        if idx > 0 {
                            Divider()
                                .overlay(BraunPalette.border.opacity(0.6))
                                .padding(.horizontal, 12)
                        }
                        HStack(spacing: 10) {
                            Text(target.displayName)
                                .font(.system(size: 13, weight: .medium))
                                .foregroundStyle(BraunPalette.charcoal)

                            Spacer()

                            Text("CC \(midi.ccNumber(for: target))")
                                .font(BraunTypography.scaleLabel(size: 10.5, weight: .bold))
                                .monospacedDigit()
                                .foregroundStyle(BraunPalette.mutedLabel)
                                .frame(width: 44, alignment: .trailing)

                            Button {
                                feedback.impactOccurred(intensity: 0.5)
                                midi.beginLearn(target: target)
                            } label: {
                                Text(isLearning ? "MOVE..." : "LEARN")
                                    .font(BraunTypography.keycap(size: 9, weight: .bold))
                                    .foregroundStyle(isLearning ? BraunPalette.orange : BraunPalette.charcoal.opacity(0.84))
                                    .frame(width: 56, height: 24)
                            }
                            .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 5, isActive: isLearning))
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                    }
                }
            }
        }
    }
}

// MARK: - Searchable 1,092-Song Catalog Sheet (1,024 Bach BWV + 68 Classics/Original)

struct KerfCatalogSheet: View {
    @Bindable var engine: BrownNoiseEngine
    @Environment(\.dismiss) private var dismiss
    @State private var query: String = ""
    @State private var filterCategory: KerfPatternCategory? = nil
    @State private var feedback = UIImpactFeedbackGenerator(style: .light)

    private var filtered: [KerfPatternPreset] {
        let base = filterCategory.map { KerfPatternPreset.presets(in: $0) } ?? KerfPatternPreset.allCases
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else { return base }
        return base.filter {
            $0.name.localizedCaseInsensitiveContains(q)
                || $0.shortLabel.localizedCaseInsensitiveContains(q)
                || String(format: "%04d", $0.rawValue + 1).contains(q)
        }
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            filterPill(label: "ALL", category: nil)
                            ForEach(KerfPatternCategory.allCases) { cat in
                                filterPill(label: cat.label, category: cat)
                            }
                        }
                        .padding(.vertical, 2)
                    }
                    .listRowInsets(EdgeInsets(top: 6, leading: 12, bottom: 6, trailing: 12))
                }

                Section("\(filtered.count) SONGS") {
                    ForEach(filtered) { preset in
                        let isSelected = preset == engine.kerfPattern
                        Button {
                            feedback.impactOccurred(intensity: 0.5)
                            engine.selectKerfPattern(preset, applyDefaultTempo: true)
                            dismiss()
                        } label: {
                            HStack(spacing: 10) {
                                Text(String(format: "%04d", preset.rawValue + 1))
                                    .font(BraunTypography.scaleLabel(size: 10, weight: .bold))
                                    .monospacedDigit()
                                    .foregroundStyle(isSelected ? BraunPalette.orange : BraunPalette.mutedLabel)
                                    .frame(width: 34, alignment: .leading)

                                Text(preset.name)
                                    .font(.system(size: 13.5, weight: isSelected ? .semibold : .regular))
                                    .foregroundStyle(isSelected ? BraunPalette.orange : BraunPalette.charcoal)
                                    .lineLimit(1)

                                Spacer()

                                Text("\(Int(preset.defaultBPM))")
                                    .font(BraunTypography.scaleLabel(size: 10, weight: .semibold))
                                    .monospacedDigit()
                                    .foregroundStyle(BraunPalette.mutedLabel)
                            }
                        }
                    }
                }
            }
            .searchable(text: $query, prompt: "BWV, Goldberg, Fugue, Chorale…")
            .navigationTitle("Catalog · 1,092")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                        .fontWeight(.semibold)
                        .foregroundStyle(BraunPalette.orange)
                }
            }
        }
        .presentationDetents([.large])
    }

    private func filterPill(label: String, category: KerfPatternCategory?) -> some View {
        let active = filterCategory == category
        return Button {
            feedback.impactOccurred(intensity: 0.4)
            filterCategory = category
        } label: {
            Text(label)
                .font(BraunTypography.keycap(size: 10, weight: .bold))
                .foregroundStyle(active ? BraunPalette.orange : BraunPalette.charcoal)
                .padding(.horizontal, 10)
                .frame(height: 28)
        }
        .buttonStyle(BraunKeycapButtonStyle(cornerRadius: 6, isActive: active))
    }
}
