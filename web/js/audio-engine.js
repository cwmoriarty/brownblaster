import {
  BAND_FREQUENCIES,
  DEFAULT_BAND_GAINS,
  FX_DEFS,
  PATTERNS,
  PLAITS_ENGINES,
  EIGHT_BIT_ENGINES
} from './data.js';

export class BrownBlasterAudioEngine {
  constructor() {
    this.ctx = null;
    this.worklet = null;
    this.analyser = null;
    this.fftData = null;
    this.ready = false;

    this.mode = 'brown'; // 'brown' | 'synth'
    this.powerOn = false; // starts off until user gesture enables audio
    this.volume = 0.72;
    this.lastActiveVolume = 0.72;
    this.bandGains = [...DEFAULT_BAND_GAINS];

    // Sleep timer
    this.sleepRemainingSec = 0;
    this.sleepInterval = null;

    // Synth state
    this.synthMode = 'kerf'; // 'kerf' | 'hair' | 'eightbit'
    this.hairEngine = 0;
    this.eightBitEngine = 0;
    this.p1 = 0.48;
    this.p2 = 0.52;
    this.p3 = 0.36;
    this.p4 = 0.55;

    // Sequencer + Turing + Swing
    this.patternIndex = 0;
    this.bpm = PATTERNS[0].bpm;
    this.seqRunning = false;
    this.seqStep = 0;
    this.swing = 0; // 0..128
    this.turing = 0; // 0..128 (0 = locked, 128 = pure random)
    this.workingNotes = [...PATTERNS[0].notes];
    this.workingBass = [...PATTERNS[0].bass];
    this.seqTimer = null;
    this.activeStepNote = null;

    // Arpeggiator
    this.arpMode = 0; // 0=OFF, 1=UP, 2=DOWN, 3=UP-DN, 4=RAND
    this.arpLatch = false;
    this.heldNotes = new Set();
    this.latchedNotes = new Set();
    this.arpStepIndex = 0;
    this.arpDir = 1;

    // FX chain (11 slots)
    this.fxChain = FX_DEFS.map(def => ({
      id: def.id,
      key: def.key,
      name: def.name,
      short: def.short,
      knobs: def.knobs,
      enabled: def.defaultEnabled,
      p1: def.defaults[0],
      p2: def.defaults[1],
      p3: def.defaults[2],
      p4: def.defaults[3]
    }));

    // Live oscilloscope samples from AudioWorklet
    this.scopeSamples = new Float32Array(128);

    // Web MIDI
    this.midiAccess = null;
    this.midiInputs = [];
    this.midiOutputs = [];
    this.selectedMidiOutId = '';
    this.midiOutEnabled = false;
    this.clockMode = 0; // 0=OFF, 1=SEND, 2=EXT
    this.clockTimer = null;
    this.extClockAccum = 0;

    this.listeners = new Set();
    this._loadPersisted();
  }

  _loadPersisted() {
    try {
      const savedGains = JSON.parse(localStorage.getItem('bb_band_gains') || 'null');
      if (Array.isArray(savedGains) && savedGains.length === 12) {
        this.bandGains = savedGains.map(v => Math.min(12, Math.max(-12, Number(v) || 0)));
      }
      const savedVol = Number(localStorage.getItem('bb_volume'));
      if (Number.isFinite(savedVol) && savedVol > 0.05 && savedVol <= 1) {
        this.volume = savedVol;
        this.lastActiveVolume = savedVol;
      }
    } catch { /* ignore storage errors */ }
  }

  _persist() {
    try {
      localStorage.setItem('bb_band_gains', JSON.stringify(this.bandGains));
      if (this.volume > 0.05) localStorage.setItem('bb_volume', String(this.volume));
    } catch { /* ignore */ }
  }

  subscribe(fn) {
    this.listeners.add(fn);
    return () => this.listeners.delete(fn);
  }

  emit(event = 'state') {
    for (const fn of this.listeners) fn(event, this);
  }

  async ensureAudio() {
    if (this.ready) {
      if (this.ctx.state === 'suspended') await this.ctx.resume();
      return;
    }
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    this.ctx = new AudioCtx({ latencyHint: 'interactive' });
    await this.ctx.audioWorklet.addModule('./js/dsp-processor.js');
    this.worklet = new AudioWorkletNode(this.ctx, 'brownblaster-processor', {
      numberOfInputs: 0,
      numberOfOutputs: 1,
      outputChannelCount: [2]
    });
    this.analyser = this.ctx.createAnalyser();
    this.analyser.fftSize = 16384;
    this.analyser.smoothingTimeConstant = 0.78;
    this.fftData = new Float32Array(this.analyser.frequencyBinCount);

    this.worklet.connect(this.analyser);
    this.analyser.connect(this.ctx.destination);

    this.worklet.port.onmessage = (e) => {
      if (e.data && e.data.type === 'scope') {
        this.scopeSamples = e.data.samples;
      }
    };

    this.ready = true;
    this._syncAllToWorklet();
  }

  _syncAllToWorklet() {
    if (!this.worklet) return;
    const p = this.worklet.port;
    p.postMessage({ type: 'mode', mode: this.mode });
    p.postMessage({ type: 'power', on: this.powerOn });
    p.postMessage({ type: 'volume', value: this.volume });
    p.postMessage({ type: 'bands', gains: this.bandGains });
    p.postMessage({
      type: 'synthParams',
      synthMode: this.synthMode,
      hairEngine: this.hairEngine,
      eightBitEngine: this.eightBitEngine,
      p1: this.p1, p2: this.p2, p3: this.p3, p4: this.p4
    });
    p.postMessage({ type: 'fxChain', chain: this.fxChain });
  }

  async setPower(on) {
    if (on) await this.ensureAudio();
    this.powerOn = !!on;
    if (this.powerOn && this.volume <= 0.04) {
      this.volume = Math.max(0.25, this.lastActiveVolume);
    }
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'power', on: this.powerOn });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
    }
    if (!this.powerOn) {
      this.stopSequencer();
      this.clearSleepTimer();
    }
    this.emit('power');
  }

  async togglePower() {
    await this.setPower(!this.powerOn);
  }

  async setVolume(v) {
    const clamped = Math.min(1, Math.max(0, v));
    // Dead-zone power switch: easily turns off near 0, takes small turn (>0.06) to enable
    if (clamped <= 0.025) {
      this.volume = 0;
      if (this.powerOn) {
        this.powerOn = false;
        this.stopSequencer();
      }
    } else if (!this.powerOn && clamped >= 0.06) {
      await this.ensureAudio();
      this.powerOn = true;
      this.volume = clamped;
      this.lastActiveVolume = clamped;
    } else {
      this.volume = clamped;
      if (this.powerOn && clamped > 0.05) this.lastActiveVolume = clamped;
    }
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'power', on: this.powerOn });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
    }
    this._persist();
    this.emit('volume');
  }

  async setBandGain(index, db) {
    const clamped = Math.min(12, Math.max(-12, db));
    this.bandGains[index] = clamped;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'band', index, db: clamped });
    }
    this._persist();
    this.emit('band');
  }

  resetBands() {
    this.bandGains = [...DEFAULT_BAND_GAINS];
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'bands', gains: this.bandGains });
    }
    this._persist();
    this.emit('bands');
  }

  allBandsAtMin() {
    return this.bandGains.every(g => g <= -11.5);
  }

  async setMode(mode) {
    if (this.mode === mode) return;
    await this.ensureAudio();
    this.mode = mode;
    if (mode === 'synth' && !this.powerOn) {
      this.powerOn = true;
      if (this.volume <= 0.04) this.volume = Math.max(0.5, this.lastActiveVolume);
    }
    if (mode === 'brown') {
      this.stopSequencer();
    }
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'mode', mode: this.mode });
      this.worklet.port.postMessage({ type: 'power', on: this.powerOn });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
    }
    this.emit('mode');
  }

  // Sleep Timer
  setSleepMinutes(minutes) {
    this.clearSleepTimer();
    if (minutes <= 0) return;
    this.sleepRemainingSec = minutes * 60;
    this.sleepInterval = setInterval(() => {
      if (!this.powerOn) {
        this.clearSleepTimer();
        return;
      }
      this.sleepRemainingSec = Math.max(0, this.sleepRemainingSec - 1);
      if (this.sleepRemainingSec === 0) {
        this.setPower(false);
        this.clearSleepTimer();
      }
      this.emit('timer');
    }, 1000);
    this.emit('timer');
  }

  clearSleepTimer() {
    if (this.sleepInterval) {
      clearInterval(this.sleepInterval);
      this.sleepInterval = null;
    }
    this.sleepRemainingSec = 0;
    this.emit('timer');
  }

  // Live FFT spectrum aligned to the 12 fader columns
  getSpectrumPoints(pointCount = 96) {
    const out = new Float32Array(pointCount);
    if (!this.analyser || !this.powerOn || this.mode !== 'brown') return out;
    this.analyser.getFloatFrequencyData(this.fftData);
    const binHz = this.ctx.sampleRate / this.analyser.fftSize;
    const maxBin = this.fftData.length - 1;
    for (let i = 0; i < pointCount; i++) {
      const u = i / Math.max(1, pointCount - 1);
      const hz = this._frequencyForNormalizedX(u);
      const binF = hz / binHz;
      const b0 = Math.min(maxBin, Math.max(0, Math.floor(binF)));
      const b1 = Math.min(maxBin, b0 + 1);
      const frac = binF - b0;
      const db = this.fftData[b0] * (1 - frac) + this.fftData[b1] * frac;
      // Map -96 dB .. -18 dB -> 0 .. 1
      out[i] = Math.min(1, Math.max(0, (db + 96) / 78));
    }
    return out;
  }

  _frequencyForNormalizedX(u) {
    const freqs = BAND_FREQUENCIES;
    const count = freqs.length;
    const pos = u * count - 0.5;
    if (pos <= 0) {
      const ratio = freqs[1] / freqs[0];
      return freqs[0] * Math.pow(ratio, pos);
    }
    const last = count - 1;
    if (pos >= last) {
      const ratio = freqs[last] / freqs[last - 1];
      return freqs[last] * Math.pow(ratio, pos - last);
    }
    const lo = Math.floor(pos);
    const frac = pos - lo;
    return freqs[lo] * Math.pow(freqs[lo + 1] / freqs[lo], frac);
  }

  // Synth parameters
  setSynthParam(key, value) {
    const c = Math.min(1, Math.max(0, value));
    this[key] = c;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'synthParams', [key]: c });
    }
    this.emit('synth');
  }

  cycleHairMode() {
    if (this.synthMode !== 'hair') {
      this.synthMode = 'hair';
    } else {
      this.hairEngine = (this.hairEngine + 1) % PLAITS_ENGINES.length;
    }
    if (this.worklet) {
      this.worklet.port.postMessage({
        type: 'synthParams',
        synthMode: this.synthMode,
        hairEngine: this.hairEngine
      });
    }
    this.emit('synth');
  }

  cycleEightBitMode() {
    if (this.synthMode !== 'eightbit') {
      this.synthMode = 'eightbit';
    } else {
      this.eightBitEngine = (this.eightBitEngine + 1) % EIGHT_BIT_ENGINES.length;
    }
    if (this.worklet) {
      this.worklet.port.postMessage({
        type: 'synthParams',
        synthMode: this.synthMode,
        eightBitEngine: this.eightBitEngine
      });
    }
    this.emit('synth');
  }

  setKerfMode() {
    this.synthMode = 'kerf';
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'synthParams', synthMode: 'kerf' });
    }
    this.emit('synth');
  }

  getActiveKnobLabels() {
    if (this.synthMode === 'hair') return PLAITS_ENGINES[this.hairEngine].knobs;
    if (this.synthMode === 'eightbit') return EIGHT_BIT_ENGINES[this.eightBitEngine].knobs;
    return ['STRIKE', 'BORE', 'DRIFT', 'DECAY'];
  }

  getActiveEngineBadge() {
    if (this.synthMode === 'hair') {
      const e = PLAITS_ENGINES[this.hairEngine];
      return { tag: `HAIR · ${e.bank}`, name: e.name, lcd: e.lcd };
    }
    if (this.synthMode === 'eightbit') {
      const e = EIGHT_BIT_ENGINES[this.eightBitEngine];
      return { tag: `8BIT · ${e.bank}`, name: e.name, lcd: e.lcd };
    }
    return { tag: 'KERF', name: 'BraunPflaster', lcd: 'KRF' };
  }

  // Notes + Arpeggiator
  async noteOn(note, vel = 0.85, fromKeyboard = true) {
    await this.ensureAudio();
    if (!this.powerOn) {
      this.powerOn = true;
      if (this.volume <= 0.04) this.volume = Math.max(0.5, this.lastActiveVolume);
      this.worklet.port.postMessage({ type: 'power', on: true });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
    }

    if (fromKeyboard && this.arpMode > 0) {
      if (this.arpLatch && this.heldNotes.size === 0) {
        this.latchedNotes.clear();
      }
      this.heldNotes.add(note);
      if (this.arpLatch) this.latchedNotes.add(note);
      if (!this.seqRunning) this.startSequencer();
      this.emit('arp');
      return;
    }

    this.worklet.port.postMessage({ type: 'noteOn', note, vel });
    this._sendMidiNoteOn(note, Math.round(vel * 127));
    this.emit('note');
  }

  noteOff(note, fromKeyboard = true) {
    if (fromKeyboard && this.arpMode > 0) {
      this.heldNotes.delete(note);
      this.emit('arp');
      return;
    }
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'noteOff', note });
    }
    this._sendMidiNoteOff(note);
  }

  cycleArpMode() {
    this.arpMode = (this.arpMode + 1) % 5;
    if (this.arpMode === 0) {
      this.heldNotes.clear();
      this.latchedNotes.clear();
    }
    this.emit('arp');
  }

  toggleArpLatch() {
    this.arpLatch = !this.arpLatch;
    if (!this.arpLatch) {
      this.latchedNotes.clear();
    } else {
      for (const n of this.heldNotes) this.latchedNotes.add(n);
    }
    this.emit('arp');
  }

  clearArpLatch() {
    this.latchedNotes.clear();
    this.heldNotes.clear();
    this.emit('arp');
  }

  // Patterns & Sequencer
  selectPattern(index) {
    const idx = ((index % PATTERNS.length) + PATTERNS.length) % PATTERNS.length;
    this.patternIndex = idx;
    const pat = PATTERNS[idx];
    this.bpm = pat.bpm;
    this.workingNotes = [...pat.notes];
    this.workingBass = [...pat.bass];
    this.seqStep = 0;
    this.emit('pattern');
  }

  randomizeMelody() {
    const pat = PATTERNS[this.patternIndex];
    const scaleSet = this.getPatternPitchClasses();
    const scale = Array.from(scaleSet).sort((a, b) => a - b);
    if (scale.length === 0) return;
    this.workingNotes = pat.notes.map(() => {
      if (Math.random() < 0.22) return null;
      const pc = scale[Math.floor(Math.random() * scale.length)];
      const oct = Math.random() < 0.35 ? 60 : 72;
      return oct + pc;
    });
    this.emit('pattern');
  }

  getPatternPitchClasses() {
    const pat = PATTERNS[this.patternIndex];
    const set = new Set();
    for (const n of pat.notes) if (n != null) set.add(((n % 12) + 12) % 12);
    for (const b of pat.bass) if (b != null) set.add(((b % 12) + 12) % 12);
    return set;
  }

  setBpm(bpm) {
    this.bpm = Math.min(220, Math.max(40, Math.round(bpm)));
    if (this.clockMode === 1 && this.seqRunning) this._restartClockSender();
    this.emit('bpm');
  }

  setSwing(val) {
    this.swing = Math.min(128, Math.max(0, Math.round(val)));
    this.emit('swing');
  }

  setTuring(val) {
    this.turing = Math.min(128, Math.max(0, Math.round(val)));
    this.emit('turing');
  }

  async toggleSequencer() {
    if (this.seqRunning) {
      this.stopSequencer();
    } else {
      await this.startSequencer();
    }
  }

  async startSequencer() {
    await this.ensureAudio();
    if (!this.powerOn) await this.setPower(true);
    this.seqRunning = true;
    this.seqStep = 0;
    this.arpStepIndex = 0;
    this.extClockAccum = 0;
    if (this.clockMode === 1) {
      this._sendMidiRaw([0xFA]); // Start
      this._restartClockSender();
    }
    if (this.clockMode !== 2) {
      this._scheduleNextStep();
    }
    this.emit('seq');
  }

  stopSequencer() {
    this.seqRunning = false;
    if (this.seqTimer) {
      clearTimeout(this.seqTimer);
      this.seqTimer = null;
    }
    if (this.clockTimer) {
      clearInterval(this.clockTimer);
      this.clockTimer = null;
    }
    if (this.clockMode === 1) this._sendMidiRaw([0xFC]); // Stop
    if (this.activeStepNote != null) {
      this._sendMidiNoteOff(this.activeStepNote);
      this.activeStepNote = null;
    }
    if (this.worklet) this.worklet.port.postMessage({ type: 'allNotesOff' });
    this.emit('seq');
  }

  _scheduleNextStep() {
    if (!this.seqRunning || this.clockMode === 2) return;
    this._advanceStep();
    const baseMs = (60000 / this.bpm) / 4; // 16th note
    const swingRatio = (this.swing / 128) * 0.34;
    const isOdd = (this.seqStep % 2) === 1;
    const stepMs = baseMs * (isOdd ? (1 + swingRatio) : (1 - swingRatio));
    this.seqTimer = setTimeout(() => this._scheduleNextStep(), Math.max(25, stepMs));
  }

  _advanceStep() {
    if (!this.worklet) return;
    if (this.activeStepNote != null) {
      this._sendMidiNoteOff(this.activeStepNote);
      this.activeStepNote = null;
    }

    // Arpeggiator takes priority when active & notes held/latched
    const arpPool = this.arpMode > 0
      ? Array.from(this.arpLatch ? (this.latchedNotes.size ? this.latchedNotes : this.heldNotes) : this.heldNotes).sort((a, b) => a - b)
      : [];

    if (arpPool.length > 0) {
      let note;
      if (this.arpMode === 1) { // UP
        note = arpPool[this.arpStepIndex % arpPool.length];
        this.arpStepIndex++;
      } else if (this.arpMode === 2) { // DOWN
        const rev = [...arpPool].reverse();
        note = rev[this.arpStepIndex % rev.length];
        this.arpStepIndex++;
      } else if (this.arpMode === 3) { // UP-DN
        if (arpPool.length === 1) {
          note = arpPool[0];
        } else {
          const cycle = [...arpPool, ...arpPool.slice(1, -1).reverse()];
          note = cycle[this.arpStepIndex % cycle.length];
          this.arpStepIndex++;
        }
      } else { // RAND
        note = arpPool[Math.floor(Math.random() * arpPool.length)];
      }
      this.worklet.port.postMessage({ type: 'noteOn', note, vel: 0.85 });
      this._sendMidiNoteOn(note, 108);
      this.activeStepNote = note;
      this.seqStep = (this.seqStep + 1) % Math.max(1, this.workingNotes.length);
      this.emit('step');
      return;
    }

    const len = this.workingNotes.length;
    const idx = this.seqStep % len;

    // Music Thing Modular Turing Machine mutation
    if (this.turing > 0) {
      const prob = this.turing / 128;
      if (Math.random() < prob) {
        const scale = Array.from(this.getPatternPitchClasses());
        if (scale.length > 0) {
          if (Math.random() < 0.2) {
            this.workingNotes[idx] = null;
          } else {
            const pc = scale[Math.floor(Math.random() * scale.length)];
            this.workingNotes[idx] = (Math.random() < 0.35 ? 60 : 72) + pc;
          }
        }
      }
    }

    const note = this.workingNotes[idx];
    const bass = this.workingBass[idx];
    if (note != null) {
      this.worklet.port.postMessage({ type: 'noteOn', note, vel: 0.82 });
      this._sendMidiNoteOn(note, 104);
      this.activeStepNote = note;
    }
    if (bass != null) {
      this.worklet.port.postMessage({ type: 'noteOn', note: bass, vel: 0.62 });
    }
    this.seqStep = (this.seqStep + 1) % len;
    this.emit('step');
  }

  // FX Rack
  toggleFX(index) {
    this.fxChain[index].enabled = !this.fxChain[index].enabled;
    this._syncFX();
  }

  setFXParam(index, paramIdx, value) {
    const key = ['p1', 'p2', 'p3', 'p4'][paramIdx];
    this.fxChain[index][key] = Math.min(1, Math.max(0, value));
    this._syncFX();
  }

  reorderFX(fromIndex, toIndex) {
    if (fromIndex === toIndex || fromIndex < 0 || toIndex < 0) return;
    const [moved] = this.fxChain.splice(fromIndex, 1);
    this.fxChain.splice(toIndex, 0, moved);
    this._syncFX();
  }

  _syncFX() {
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'fxChain', chain: this.fxChain });
    }
    this.emit('fx');
  }

  // Web MIDI API
  async initMIDI() {
    if (!navigator.requestMIDIAccess) {
      return { supported: false, message: 'Web MIDI is not supported in this browser.' };
    }
    try {
      this.midiAccess = await navigator.requestMIDIAccess({ sysex: false });
      this._refreshMIDIPorts();
      this.midiAccess.onstatechange = () => this._refreshMIDIPorts();
      return { supported: true, inputs: this.midiInputs.length, outputs: this.midiOutputs.length };
    } catch (err) {
      return { supported: false, message: err.message || 'MIDI permission denied.' };
    }
  }

  _refreshMIDIPorts() {
    if (!this.midiAccess) return;
    this.midiInputs = Array.from(this.midiAccess.inputs.values());
    this.midiOutputs = Array.from(this.midiAccess.outputs.values());
    for (const input of this.midiInputs) {
      input.onmidimessage = (ev) => this._onMIDIMessage(ev.data);
    }
    if (!this.selectedMidiOutId && this.midiOutputs.length > 0) {
      this.selectedMidiOutId = this.midiOutputs[0].id;
    }
    this.emit('midi');
  }

  setMidiOutEnabled(on) {
    this.midiOutEnabled = !!on;
    this.emit('midi');
  }

  setMidiOutPort(id) {
    this.selectedMidiOutId = id;
    this.emit('midi');
  }

  setClockMode(mode) {
    this.clockMode = mode; // 0=OFF, 1=SEND, 2=EXT
    if (this.clockTimer) {
      clearInterval(this.clockTimer);
      this.clockTimer = null;
    }
    if (mode === 1 && this.seqRunning) this._restartClockSender();
    if (mode === 2 && this.seqTimer) {
      clearTimeout(this.seqTimer);
      this.seqTimer = null;
    }
    this.emit('midi');
  }

  _restartClockSender() {
    if (this.clockTimer) clearInterval(this.clockTimer);
    const pulseMs = (60000 / this.bpm) / 24;
    this.clockTimer = setInterval(() => this._sendMidiRaw([0xF8]), Math.max(4, pulseMs));
  }

  _sendMidiRaw(bytes) {
    if (!this.midiAccess || !this.selectedMidiOutId) return;
    const out = this.midiAccess.outputs.get(this.selectedMidiOutId);
    if (out) out.send(bytes);
  }

  _sendMidiNoteOn(note, vel) {
    if (!this.midiOutEnabled) return;
    this._sendMidiRaw([0x90, note & 0x7F, vel & 0x7F]);
  }

  _sendMidiNoteOff(note) {
    if (!this.midiOutEnabled) return;
    this._sendMidiRaw([0x80, note & 0x7F, 0]);
  }

  _onMIDIMessage(data) {
    if (!data || data.length === 0) return;
    const status = data[0];
    // Real-time MIDI Clock (24 PPQN)
    if (status === 0xF8 && this.clockMode === 2 && this.seqRunning) {
      this.extClockAccum += 4.0 / 24.0; // 6 pulses = 1 sixteenth note
      if (this.extClockAccum >= 1.0 - 1e-9) {
        this.extClockAccum = Math.max(0, this.extClockAccum - 1.0);
        this._advanceStep();
      }
      return;
    }
    if (status === 0xFA && this.clockMode === 2) {
      this.startSequencer();
      return;
    }
    if (status === 0xFC && this.clockMode === 2) {
      this.stopSequencer();
      return;
    }
    const cmd = status & 0xF0;
    const d1 = data[1] ?? 0;
    const d2 = data[2] ?? 0;
    if (cmd === 0x90 && d2 > 0) {
      if (this.mode !== 'synth') this.setMode('synth');
      this.noteOn(d1, d2 / 127, true);
    } else if (cmd === 0x80 || (cmd === 0x90 && d2 === 0)) {
      this.noteOff(d1, true);
    } else if (cmd === 0xB0) {
      const norm = d2 / 127;
      if (d1 === 7) this.setVolume(norm);
      else if (d1 === 1 || d1 === 74) this.setSynthParam('p1', norm);
      else if (d1 === 71) this.setSynthParam('p2', norm);
      else if (d1 === 73) this.setSynthParam('p3', norm);
      else if (d1 === 72) this.setSynthParam('p4', norm);
      else if (d1 === 20) this.setBpm(40 + norm * 180);
      else if (d1 === 21) this.setSwing(d2);
      else if (d1 === 22) this.setTuring(d2);
    }
  }
}
