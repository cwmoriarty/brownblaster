import {
  BAND_FREQUENCIES,
  DEFAULT_BAND_GAINS,
  FX_DEFS,
  PATTERNS,
  PLAITS_ENGINES,
  EIGHT_BIT_ENGINES
} from './data.js';

const SPECTRUM_POINTS = 96;

export class BrownBlasterAudioEngine {
  constructor() {
    this.ctx = null;
    this.worklet = null;
    this.analyser = null;
    this.fftData = null;
    this.ready = false;
    this._initPromise = null;

    this.mode = 'brown'; // 'brown' | 'synth'
    this.powerOn = false;
    this.volume = 0.72;
    this.lastActiveVolume = 0.72;
    this.bandGains = [...DEFAULT_BAND_GAINS];

    // Monotonic wall-clock sleep timer (immune to background-tab setInterval throttling)
    this.sleepEndTimeMs = 0;
    this.sleepPresetMin = 0;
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

    // Sequencer + Turing + Swing (clocked sample-accurately inside AudioWorklet)
    this.patternIndex = 0;
    this.bpm = PATTERNS[0].bpm;
    this.seqRunning = false;
    this.seqStep = 0;
    this.swing = 0; // 0..128
    this.turing = 0; // 0..128
    this.workingNotes = [...PATTERNS[0].notes];
    this.workingBass = [...PATTERNS[0].bass];
    this._cachedScaleArray = null;
    this._cachedScaleSet = null;
    this.activeStepNote = null;
    this._stepGateTimer = null;
    this._midiGateTimers = new Set();

    // Arpeggiator + Manual Keyboard tracking
    this.arpMode = 0; // 0=OFF, 1=UP, 2=DOWN, 3=UP-DN, 4=RAND
    this.arpLatch = false;
    this.heldNotes = new Set();
    this.latchedNotes = new Set();
    this.directActiveNotes = new Set();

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

    // Preallocated visualization buffers (zero per-frame allocations)
    this.scopeSamples = new Float32Array(128);
    this.spectrumOut = new Float32Array(SPECTRUM_POINTS);
    this._spectrumBins = null;

    // Web MIDI
    this.midiAccess = null;
    this.midiInputs = [];
    this.midiOutputs = [];
    this.selectedMidiOutId = '';
    this.midiOutEnabled = false;
    this.clockMode = 0; // 0=OFF, 1=SEND, 2=EXT

    this.listeners = new Set();
    this._persistTimer = null;
    this._loadPersisted();
    this._rebuildScaleCache();

    if (typeof document !== 'undefined') {
      document.addEventListener('visibilitychange', () => {
        if (!document.hidden) {
          this._tickSleepTimer();
          if (this.powerOn && this.ctx && (this.ctx.state === 'suspended' || this.ctx.state === 'interrupted')) {
            this.ctx.resume().catch(() => {});
          }
        }
      });
    }
  }

  setInitialMode(mode) {
    if (!this.ready) {
      this.mode = mode === 'synth' ? 'synth' : 'brown';
    }
  }

  _loadPersisted() {
    try {
      const savedGains = JSON.parse(localStorage.getItem('bb_band_gains') || 'null');
      if (Array.isArray(savedGains) && savedGains.length === 12) {
        this.bandGains = savedGains.map(v => Math.min(12, Math.max(-12, Number(v) || 0)));
      }
      const savedVol = Number(localStorage.getItem('bb_volume'));
      if (Number.isFinite(savedVol) && savedVol >= 0.12 && savedVol <= 1) {
        this.volume = savedVol;
        this.lastActiveVolume = savedVol;
      }
    } catch { /* ignore storage restrictions */ }
  }

  _persistSoon() {
    if (this._persistTimer) return;
    this._persistTimer = setTimeout(() => {
      this._persistTimer = null;
      try {
        localStorage.setItem('bb_band_gains', JSON.stringify(this.bandGains));
        if (this.lastActiveVolume >= 0.12) {
          localStorage.setItem('bb_volume', String(this.lastActiveVolume));
        }
      } catch { /* ignore */ }
    }, 180);
  }

  subscribe(fn) {
    this.listeners.add(fn);
    return () => this.listeners.delete(fn);
  }

  emit(event = 'state', detail = null) {
    for (const fn of this.listeners) fn(event, this, detail);
  }

  async ensureAudio() {
    if (this.ready && this.ctx) {
      if (this.ctx.state === 'suspended' || this.ctx.state === 'interrupted') {
        await this.ctx.resume();
      }
      return;
    }
    if (this._initPromise) {
      await this._initPromise;
      if (this.ctx && (this.ctx.state === 'suspended' || this.ctx.state === 'interrupted')) {
        await this.ctx.resume();
      }
      return;
    }

    this._initPromise = (async () => {
      // Enable iOS 17+ Safari playback session so audio plays even when hardware Silent switch is on
      try {
        if (typeof navigator !== 'undefined' && 'audioSession' in navigator && navigator.audioSession) {
          navigator.audioSession.type = 'playback';
        }
      } catch { /* ignore on unsupported browsers */ }

      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      const ctx = new AudioCtx({ latencyHint: 'interactive' });
      // Kick off resume inside the user-gesture call stack before awaiting module load (critical for iOS Safari)
      if (ctx.state === 'suspended') {
        ctx.resume().catch(() => {});
      }

      await ctx.audioWorklet.addModule('./js/dsp-processor.js');
      const worklet = new AudioWorkletNode(ctx, 'brownblaster-processor', {
        numberOfInputs: 0,
        numberOfOutputs: 1,
        outputChannelCount: [2]
      });

      const analyser = ctx.createAnalyser();
      analyser.fftSize = 16384;
      analyser.smoothingTimeConstant = 0.65;

      worklet.connect(analyser);
      analyser.connect(ctx.destination);

      ctx.addEventListener('statechange', () => {
        if (this.powerOn && (ctx.state === 'suspended' || ctx.state === 'interrupted')) {
          // Will auto-resume on next touch/visibility restore
          this.emit('contextState');
        }
      });

      worklet.port.onmessage = (e) => this._onWorkletMessage(e.data);

      this.ctx = ctx;
      this.worklet = worklet;
      this.analyser = analyser;
      this.fftData = new Float32Array(analyser.frequencyBinCount);
      this._buildSpectrumBins(ctx.sampleRate, analyser.fftSize);
      this.ready = true;
      this._syncAllToWorklet();

      if (ctx.state === 'suspended') {
        await ctx.resume();
      }
    })();

    try {
      await this._initPromise;
    } catch (err) {
      this._initPromise = null;
      throw err;
    }
  }

  _onWorkletMessage(msg) {
    if (!msg) return;
    if (msg.type === 'scope') {
      this.scopeSamples.set(msg.samples);
      return;
    }
    if (msg.type === 'clockTicks') {
      for (let i = 0; i < msg.count; i++) this._sendMidiRaw([0xF8]);
      return;
    }
    if (msg.type === 'step') {
      const prevNote = this.activeStepNote;
      this.seqStep = msg.step;
      this.activeStepNote = msg.note;

      if (this._stepGateTimer) clearTimeout(this._stepGateTimer);
      if (msg.note != null) {
        this._sendScheduledMidiNote(msg.note, 104, msg.gateMs || 90);
        this._stepGateTimer = setTimeout(() => {
          const cleared = this.activeStepNote;
          this.activeStepNote = null;
          this.emit('step', { prevNote: cleared, note: null });
        }, Math.max(30, msg.gateMs || 90));
      }
      if (msg.bass != null) {
        this._sendScheduledMidiNote(msg.bass, 84, Math.round((msg.gateMs || 90) * 1.15));
      }
      this.emit('step', { prevNote, note: msg.note });
    }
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
    p.postMessage({
      type: 'seqPattern',
      notes: this.workingNotes,
      bass: this.workingBass,
      scale: this._cachedScaleArray,
      bpm: this.bpm,
      resetStep: true
    });
    p.postMessage({
      type: 'seqTransport',
      running: this.seqRunning,
      bpm: this.bpm,
      swing: this.swing,
      turing: this.turing,
      clockMode: this.clockMode
    });
    this._syncArpToWorklet(true);
    p.postMessage({ type: 'fxChain', chain: this.fxChain });
  }

  async setPower(on) {
    if (on) await this.ensureAudio();
    this.powerOn = !!on;
    if (this.powerOn && this.volume <= 0.04) {
      this.volume = Math.max(0.15, this.lastActiveVolume);
    }
    if (!this.powerOn) {
      this.stopSequencer();
      this.releaseAllManualNotes();
      this.clearSleepTimer();
      this.scopeSamples.fill(0);
    }
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'power', on: this.powerOn });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
    }
    this.emit('power');
  }

  async togglePower() {
    await this.setPower(!this.powerOn);
  }

  async setVolume(v, commit = false) {
    const clamped = Math.min(1, Math.max(0, v));
    // Dead-zone power switch: turns off at <= 0.025, requires >= 0.06 turn to enable
    if (clamped <= 0.025) {
      this.volume = 0;
      if (this.powerOn) {
        this.powerOn = false;
        this.stopSequencer();
        this.releaseAllManualNotes();
        this.clearSleepTimer();
      }
    } else if (!this.powerOn && clamped >= 0.06) {
      await this.ensureAudio();
      this.powerOn = true;
      this.volume = clamped;
    } else {
      this.volume = clamped;
    }
    if (commit && this.powerOn && this.volume >= 0.06) {
      this.lastActiveVolume = this.volume;
      this._persistSoon();
    }
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'power', on: this.powerOn });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
    }
    this.emit('volume');
  }

  commitVolume() {
    if (this.powerOn && this.volume >= 0.06) {
      this.lastActiveVolume = this.volume;
      this._persistSoon();
    }
  }

  setBandGain(index, db) {
    const clamped = Math.min(12, Math.max(-12, db));
    this.bandGains[index] = clamped;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'band', index, db: clamped });
    }
    this._persistSoon();
    this.emit('band', { index, db: clamped });
  }

  resetBands() {
    this.bandGains = [...DEFAULT_BAND_GAINS];
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'bands', gains: this.bandGains });
    }
    this._persistSoon();
    this.emit('bands');
  }

  allBandsAtMin() {
    return this.bandGains.every(g => g <= -11.5);
  }

  async setMode(mode) {
    if (this.mode === mode) return;
    if (mode === 'brown') {
      this.stopSequencer();
      this.releaseAllManualNotes();
    }
    this.mode = mode;
    if (this.powerOn) {
      await this.ensureAudio();
    }
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'mode', mode: this.mode });
    }
    this.emit('mode');
  }

  // Monotonic Wall-Clock Sleep Timer
  setSleepMinutes(minutes) {
    this.clearSleepTimer(false);
    if (minutes <= 0) {
      this.emit('timer');
      return;
    }
    this.sleepPresetMin = minutes;
    this.sleepEndTimeMs = Date.now() + minutes * 60000;
    this.sleepRemainingSec = minutes * 60;
    this.sleepInterval = setInterval(() => this._tickSleepTimer(), 500);
    this.emit('timer');
  }

  _tickSleepTimer() {
    if (!this.sleepEndTimeMs) return;
    if (!this.powerOn) {
      this.clearSleepTimer();
      return;
    }
    const rem = Math.max(0, Math.ceil((this.sleepEndTimeMs - Date.now()) / 1000));
    if (rem !== this.sleepRemainingSec) {
      this.sleepRemainingSec = rem;
      if (rem === 0) {
        this.clearSleepTimer(false);
        this.setPower(false);
        return;
      }
      this.emit('timer');
    }
  }

  clearSleepTimer(shouldEmit = true) {
    if (this.sleepInterval) {
      clearInterval(this.sleepInterval);
      this.sleepInterval = null;
    }
    this.sleepEndTimeMs = 0;
    this.sleepPresetMin = 0;
    this.sleepRemainingSec = 0;
    if (shouldEmit) this.emit('timer');
  }

  // Fractional-octave integrated Live Spectrum Analyzer (matches iOS SpectrumAnalyzer)
  _buildSpectrumBins(sampleRate, fftSize) {
    const binHz = sampleRate / fftSize;
    const maxBin = (fftSize >> 1) - 1;
    const halfOct = 0.055;
    const refSpanFactor = Math.pow(2.0, 0.25) - Math.pow(2.0, -0.25);
    const bins = new Array(SPECTRUM_POINTS);

    for (let i = 0; i < SPECTRUM_POINTS; i++) {
      const u = i / (SPECTRUM_POINTS - 1);
      const f = this._frequencyForNormalizedX(u);
      const fLo = f * Math.pow(2.0, -halfOct);
      const fHi = f * Math.pow(2.0, halfOct);
      const lo = Math.max(1, Math.min(maxBin - 1, Math.floor(fLo / binHz)));
      const hi = Math.max(lo, Math.min(maxBin, Math.ceil(fHi / binHz)));
      const actualSpanHz = (hi - lo + 1) * binHz;
      // Equalize fractional-octave bandwidth + +1.8 dB/oct visual compensation so 0 dB fader aligns across all 12 bands
      const bwRef = (f * refSpanFactor) / Math.max(binHz, actualSpanHz);
      bins[i] = { lo, hi, bwRef };
    }
    this._spectrumBins = bins;
  }

  getSpectrumPoints() {
    const out = this.spectrumOut;
    if (!this.analyser || !this.powerOn || this.mode !== 'brown' || !this._spectrumBins) {
      let anyNonZero = false;
      for (let i = 0; i < SPECTRUM_POINTS; i++) {
        if (out[i] > 0.002) {
          out[i] *= 0.82;
          anyNonZero = true;
        } else {
          out[i] = 0;
        }
      }
      return { points: out, active: anyNonZero };
    }

    this.analyser.getFloatFrequencyData(this.fftData);
    const fft = this.fftData;
    const bins = this._spectrumBins;
    const minDB = -62.0;
    const invSpan = 1.0 / 50.0; // -62 dB .. -12 dB

    for (let i = 0; i < SPECTRUM_POINTS; i++) {
      const { lo, hi, bwRef } = bins[i];
      let powerSum = 0.0;
      for (let b = lo; b <= hi; b++) {
        const db = fft[b];
        if (db > -140) powerSum += Math.pow(10.0, db * 0.1);
      }
      const bandPower = powerSum * bwRef;
      const bandDB = bandPower > 1e-14 ? 10.0 * Math.log10(bandPower) : minDB;
      const norm = Math.min(1.0, Math.max(0.0, (bandDB - minDB) * invSpan));
      // Fast rise, smooth decay
      const alpha = norm > out[i] ? 0.42 : 0.22;
      out[i] += alpha * (norm - out[i]);
    }
    return { points: out, active: true };
  }

  _frequencyForNormalizedX(u) {
    const freqs = BAND_FREQUENCIES;
    const count = freqs.length;
    const pos = u * count - 0.5;
    if (pos <= 0) return freqs[0] * Math.pow(freqs[1] / freqs[0], pos);
    const last = count - 1;
    if (pos >= last) return freqs[last] * Math.pow(freqs[last] / freqs[last - 1], pos - last);
    const lo = Math.floor(pos);
    return freqs[lo] * Math.pow(freqs[lo + 1] / freqs[lo], pos - lo);
  }

  // Synth Parameters & Engines
  setSynthParam(key, value) {
    const c = Math.min(1, Math.max(0, value));
    this[key] = c;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'synthParams', [key]: c });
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

  stepSubEngine(delta) {
    if (this.synthMode === 'hair') {
      const n = PLAITS_ENGINES.length;
      this.hairEngine = ((this.hairEngine + delta) % n + n) % n;
      if (this.worklet) {
        this.worklet.port.postMessage({ type: 'synthParams', hairEngine: this.hairEngine });
      }
      this.emit('synth');
    } else if (this.synthMode === 'eightbit') {
      const n = EIGHT_BIT_ENGINES.length;
      this.eightBitEngine = ((this.eightBitEngine + delta) % n + n) % n;
      if (this.worklet) {
        this.worklet.port.postMessage({ type: 'synthParams', eightBitEngine: this.eightBitEngine });
      }
      this.emit('synth');
    }
  }

  getActiveKnobLabels() {
    if (this.synthMode === 'hair') return PLAITS_ENGINES[this.hairEngine].knobs;
    if (this.synthMode === 'eightbit') return EIGHT_BIT_ENGINES[this.eightBitEngine].knobs;
    return ['STRIKE', 'BORE', 'DRIFT', 'DECAY'];
  }

  getActiveEngineBadge() {
    if (this.synthMode === 'hair') {
      const e = PLAITS_ENGINES[this.hairEngine];
      return { tag: `HAIR · ${e.bank}`, name: e.name, lcd: e.lcd, hasSubEngines: true };
    }
    if (this.synthMode === 'eightbit') {
      const e = EIGHT_BIT_ENGINES[this.eightBitEngine];
      return { tag: `8BIT · ${e.bank}`, name: e.name, lcd: e.lcd, hasSubEngines: true };
    }
    return { tag: 'KERF', name: 'BraunPflaster', lcd: 'KRF', hasSubEngines: false };
  }

  // Notes + Latching Arpeggiator (immune to stuck notes across Arp/Mode transitions)
  _getArpPoolArray() {
    if (this.arpMode === 0) return [];
    const src = this.arpLatch
      ? (this.latchedNotes.size > 0 ? this.latchedNotes : this.heldNotes)
      : this.heldNotes;
    return Array.from(src).sort((a, b) => a - b);
  }

  _syncArpToWorklet(resetIndex = false) {
    if (!this.worklet) return;
    this.worklet.port.postMessage({
      type: 'arpState',
      arpMode: this.arpMode,
      pool: this._getArpPoolArray(),
      resetIndex
    });
  }

  async noteOn(note, vel = 0.85, fromKeyboard = true) {
    await this.ensureAudio();
    if (!this.powerOn) {
      this.powerOn = true;
      if (this.volume <= 0.04) this.volume = Math.max(0.5, this.lastActiveVolume);
      this.worklet.port.postMessage({ type: 'power', on: true });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
      this.emit('power');
    }

    if (fromKeyboard && this.arpMode > 0) {
      const wasEmpty = this.heldNotes.size === 0;
      if (this.arpLatch && wasEmpty) {
        this.latchedNotes.clear();
      }
      this.heldNotes.add(note);
      if (this.arpLatch) this.latchedNotes.add(note);
      this._syncArpToWorklet(wasEmpty);
      if (!this.seqRunning) await this.startSequencer();
      this.emit('arp');
      return;
    }

    this.directActiveNotes.add(note);
    this.worklet.port.postMessage({ type: 'noteOn', note, vel });
    this._sendMidiNoteOn(note, Math.round(vel * 127));
    this.emit('note');
  }

  noteOff(note, fromKeyboard = true) {
    let changedArp = false;
    if (fromKeyboard && this.heldNotes.has(note)) {
      this.heldNotes.delete(note);
      this._syncArpToWorklet(false);
      changedArp = true;
    }
    if (this.directActiveNotes.has(note) || !fromKeyboard) {
      this.directActiveNotes.delete(note);
      if (this.worklet) {
        this.worklet.port.postMessage({ type: 'noteOff', note });
      }
      this._sendMidiNoteOff(note);
    }
    if (changedArp) this.emit('arp');
    else this.emit('note');
  }

  releaseAllManualNotes() {
    for (const note of this.directActiveNotes) {
      if (this.worklet) this.worklet.port.postMessage({ type: 'noteOff', note });
      this._sendMidiNoteOff(note);
    }
    this.directActiveNotes.clear();
    if (this.heldNotes.size > 0) {
      this.heldNotes.clear();
      this._syncArpToWorklet(false);
    }
    this.emit('note');
  }

  cycleArpMode() {
    this.arpMode = (this.arpMode + 1) % 5;
    if (this.arpMode === 0) {
      this.heldNotes.clear();
      this.latchedNotes.clear();
    } else if (this.directActiveNotes.size > 0) {
      // Transfer any currently held manual keys cleanly into the arpeggiator without stuck drones
      for (const note of this.directActiveNotes) {
        if (this.worklet) this.worklet.port.postMessage({ type: 'noteOff', note });
        this._sendMidiNoteOff(note);
        this.heldNotes.add(note);
        if (this.arpLatch) this.latchedNotes.add(note);
      }
      this.directActiveNotes.clear();
    }
    this._syncArpToWorklet(true);
    this.emit('arp');
  }

  toggleArpLatch() {
    this.arpLatch = !this.arpLatch;
    if (!this.arpLatch) {
      this.latchedNotes.clear();
    } else {
      for (const n of this.heldNotes) this.latchedNotes.add(n);
    }
    this._syncArpToWorklet(false);
    this.emit('arp');
  }

  async toggleArpLatchNote(note) {
    await this.ensureAudio();
    if (!this.powerOn) {
      this.powerOn = true;
      if (this.volume <= 0.04) this.volume = Math.max(0.5, this.lastActiveVolume);
      this.worklet.port.postMessage({ type: 'power', on: true });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
      this.emit('power');
    }
    if (this.latchedNotes.has(note)) {
      this.latchedNotes.delete(note);
    } else {
      this.latchedNotes.add(note);
    }
    this._syncArpToWorklet(this.latchedNotes.size === 1);
    if (this.latchedNotes.size > 0 && !this.seqRunning) {
      await this.startSequencer();
    }
    this.emit('arp');
  }

  clearArpLatch() {
    this.latchedNotes.clear();
    this.heldNotes.clear();
    this._syncArpToWorklet(true);
    this.emit('arp');
  }

  // Patterns & Sequencer
  _rebuildScaleCache() {
    const pat = PATTERNS[this.patternIndex];
    const set = new Set();
    for (const n of pat.notes) if (n != null) set.add(((n % 12) + 12) % 12);
    for (const b of pat.bass) if (b != null) set.add(((b % 12) + 12) % 12);
    this._cachedScaleSet = set;
    this._cachedScaleArray = Array.from(set).sort((a, b) => a - b);
  }

  getPatternPitchClasses() {
    return this._cachedScaleSet;
  }

  selectPattern(index) {
    const idx = ((index % PATTERNS.length) + PATTERNS.length) % PATTERNS.length;
    this.patternIndex = idx;
    const pat = PATTERNS[idx];
    this.bpm = pat.bpm;
    this.workingNotes = [...pat.notes];
    this.workingBass = [...pat.bass];
    this.seqStep = 0;
    this._rebuildScaleCache();
    if (this.worklet) {
      this.worklet.port.postMessage({
        type: 'seqPattern',
        notes: this.workingNotes,
        bass: this.workingBass,
        scale: this._cachedScaleArray,
        bpm: this.bpm,
        resetStep: true
      });
    }
    this.emit('pattern');
  }

  randomizeMelody() {
    const pat = PATTERNS[this.patternIndex];
    const scale = this._cachedScaleArray;
    if (!scale || scale.length === 0) return;
    this.workingNotes = pat.notes.map(() => {
      if (Math.random() < 0.22) return null;
      const pc = scale[Math.floor(Math.random() * scale.length)];
      return (Math.random() < 0.35 ? 60 : 72) + pc;
    });
    if (this.worklet) {
      this.worklet.port.postMessage({
        type: 'seqPattern',
        notes: this.workingNotes,
        bass: this.workingBass,
        scale: this._cachedScaleArray
      });
    }
    this.emit('pattern');
  }

  setBpm(bpm) {
    const next = Math.min(220, Math.max(40, Math.round(bpm)));
    if (next === this.bpm) return;
    this.bpm = next;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'seqTransport', bpm: this.bpm });
    }
    this.emit('bpm');
  }

  setSwing(val) {
    const next = Math.min(128, Math.max(0, Math.round(val)));
    if (next === this.swing) return;
    this.swing = next;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'seqTransport', swing: this.swing });
    }
    this.emit('swing');
  }

  setTuring(val) {
    const next = Math.min(128, Math.max(0, Math.round(val)));
    if (next === this.turing) return;
    this.turing = next;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'seqTransport', turing: this.turing });
    }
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
    if (!this.powerOn) {
      this.powerOn = true;
      if (this.volume <= 0.04) this.volume = Math.max(0.5, this.lastActiveVolume);
      this.worklet.port.postMessage({ type: 'power', on: true });
      this.worklet.port.postMessage({ type: 'volume', value: this.volume });
    }
    this.seqRunning = true;
    this.seqStep = 0;
    if (this.clockMode === 1) this._sendMidiRaw([0xFA]); // MIDI Start
    if (this.worklet) {
      this.worklet.port.postMessage({
        type: 'seqTransport',
        running: true,
        bpm: this.bpm,
        swing: this.swing,
        turing: this.turing,
        clockMode: this.clockMode
      });
    }
    this.emit('seq');
  }

  stopSequencer() {
    const wasRunning = this.seqRunning;
    this.seqRunning = false;
    if (this._stepGateTimer) {
      clearTimeout(this._stepGateTimer);
      this._stepGateTimer = null;
    }
    this.activeStepNote = null;
    if (wasRunning && this.clockMode === 1) this._sendMidiRaw([0xFC]); // MIDI Stop
    this._flushScheduledMidiNotes();
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'seqTransport', running: false });
    }
    this.emit('seq');
  }

  // FX Rack (lightweight per-knob worklet messages)
  toggleFX(index) {
    if (index < 0 || index >= this.fxChain.length) return;
    const enabled = !this.fxChain[index].enabled;
    this.fxChain[index].enabled = enabled;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'fxToggle', index, enabled });
    }
    this.emit('fx');
  }

  setFXParam(index, paramIdx, value) {
    if (index < 0 || index >= this.fxChain.length) return;
    const key = ['p1', 'p2', 'p3', 'p4'][paramIdx];
    const clamped = Math.min(1, Math.max(0, value));
    this.fxChain[index][key] = clamped;
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'fxParam', index, key, value: clamped });
    }
    this.emit('fxParam', { index, paramIdx, value: clamped });
  }

  reorderFX(fromIndex, toIndex) {
    if (fromIndex === toIndex || fromIndex < 0 || toIndex < 0) return;
    const [moved] = this.fxChain.splice(fromIndex, 1);
    this.fxChain.splice(toIndex, 0, moved);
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
    if (this.selectedMidiOutId && !this.midiAccess.outputs.has(this.selectedMidiOutId)) {
      this.selectedMidiOutId = '';
    }
    if (!this.selectedMidiOutId && this.midiOutputs.length > 0) {
      this.selectedMidiOutId = this.midiOutputs[0].id;
    }
    this.emit('midi');
  }

  setMidiOutEnabled(on) {
    this.midiOutEnabled = !!on;
    if (!this.midiOutEnabled) this._flushScheduledMidiNotes();
    this.emit('midi');
  }

  setMidiOutPort(id) {
    this._flushScheduledMidiNotes();
    this.selectedMidiOutId = id;
    this.emit('midi');
  }

  setClockMode(mode) {
    this.clockMode = mode; // 0=OFF, 1=SEND, 2=EXT
    if (this.worklet) {
      this.worklet.port.postMessage({ type: 'seqTransport', clockMode: mode });
    }
    this.emit('midi');
  }

  _sendMidiRaw(bytes) {
    if (!this.midiAccess || !this.selectedMidiOutId) return;
    const out = this.midiAccess.outputs.get(this.selectedMidiOutId);
    if (out) {
      try { out.send(bytes); } catch { /* ignore disconnected port errors */ }
    }
  }

  _sendMidiNoteOn(note, vel) {
    if (!this.midiOutEnabled) return;
    this._sendMidiRaw([0x90, note & 0x7F, vel & 0x7F]);
  }

  _sendMidiNoteOff(note) {
    if (!this.midiOutEnabled) return;
    this._sendMidiRaw([0x80, note & 0x7F, 0]);
  }

  _sendScheduledMidiNote(note, vel, gateMs) {
    if (!this.midiOutEnabled) return;
    const n = note & 0x7F;
    this._sendMidiRaw([0x90, n, vel & 0x7F]);
    const entry = {
      note: n,
      timer: setTimeout(() => {
        this._midiGateTimers.delete(entry);
        this._sendMidiRaw([0x80, n, 0]);
      }, gateMs)
    };
    this._midiGateTimers.add(entry);
  }

  _flushScheduledMidiNotes() {
    for (const entry of this._midiGateTimers) {
      clearTimeout(entry.timer);
      this._sendMidiRaw([0x80, entry.note, 0]);
    }
    this._midiGateTimers.clear();
  }

  _onMIDIMessage(data) {
    if (!data || data.length === 0) return;
    const status = data[0];
    if (status === 0xF8) {
      if (this.clockMode === 2 && this.worklet) {
        this.worklet.port.postMessage({ type: 'extTick' });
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
      if (d1 === 7) this.setVolume(norm, true);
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
