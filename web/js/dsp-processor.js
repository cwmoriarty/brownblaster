// BrownBlaster32 + BraunPflaster Real-Time AudioWorkletProcessor
// Runs 12-band steep Butterworth stereo brown noise OR 6-voice polyphonic synth + 11 reorderable FX.

const BAND_FREQUENCIES = [32, 45, 63, 90, 125, 180, 250, 350, 500, 700, 1000, 2000];
const CROSSOVER_EDGES = [
  26.9896, 37.9473, 53.2447, 75.2994, 106.066, 150.0, 212.132,
  295.804, 418.33, 591.608, 836.66, 1414.2136, 2450.0
];
const DEFAULT_BAND_GAINS = [4.0, 3.1, 2.2, 1.3, 0.4, -0.5, -1.4, -2.3, -3.2, -4.1, -5.0, -6.0];

function linearGainForDB(gainDB) {
  if (gainDB <= -11.9) return 0.0;
  const clamped = Math.min(Math.max(gainDB, -12.0), 12.0);
  const base = Math.pow(10.0, clamped / 20.0);
  if (clamped < -6.0) {
    const t = (clamped + 12.0) / 6.0;
    const smooth = t * t * (3.0 - 2.0 * t);
    return base * smooth;
  }
  return base;
}

function softLimit(x) {
  const knee = 0.85;
  const headroom = 0.13;
  const ax = Math.abs(x);
  if (ax <= knee) return x;
  const limited = knee + headroom * Math.tanh((ax - knee) / headroom);
  return x >= 0 ? limited : -limited;
}

function makeBiquad(type, freq, sr, q = 0.70710678) {
  const f = Math.min(Math.max(freq, 10), sr * 0.45);
  const w0 = (2 * Math.PI * f) / sr;
  const cosw0 = Math.cos(w0);
  const sinw0 = Math.sin(w0);
  const alpha = sinw0 / (2 * q);
  let b0, b1, b2, a0, a1, a2;
  if (type === 'lpf') {
    b0 = (1 - cosw0) * 0.5;
    b1 = 1 - cosw0;
    b2 = (1 - cosw0) * 0.5;
    a0 = 1 + alpha;
    a1 = -2 * cosw0;
    a2 = 1 - alpha;
  } else {
    b0 = (1 + cosw0) * 0.5;
    b1 = -(1 + cosw0);
    b2 = (1 + cosw0) * 0.5;
    a0 = 1 + alpha;
    a1 = -2 * cosw0;
    a2 = 1 - alpha;
  }
  const inv = 1 / a0;
  return { b0: b0 * inv, b1: b1 * inv, b2: b2 * inv, a1: a1 * inv, a2: a2 * inv };
}

function runBiquad(c, s, x) {
  const y = c.b0 * x + s.z1;
  s.z1 = c.b1 * x - c.a1 * y + s.z2;
  s.z2 = c.b2 * x - c.a2 * y;
  return y;
}

class BrownBlasterProcessor extends AudioWorkletProcessor {
  constructor() {
    super();
    this.sr = sampleRate;
    this.mode = 'brown'; // 'brown' | 'synth'
    this.powerOn = true;
    this.volume = 0.72;
    this.smoothVol = 0.0;

    // 12-band stereo brown noise filterbank (4th-order Butterworth HPF + LPF per band)
    this.bands = [];
    const q1 = 0.5411961;
    const q2 = 1.3065630;
    for (let i = 0; i < 12; i++) {
      const fLo = CROSSOVER_EDGES[i];
      const fHi = CROSSOVER_EDGES[i + 1];
      // Energy compensation so narrow low bands have musical brown noise loudness
      const bw = Math.max(8, fHi - fLo);
      const norm = Math.min(18.0, Math.sqrt(this.sr / (2.0 * bw)) * 0.13);
      this.bands.push({
        targetGain: linearGainForDB(DEFAULT_BAND_GAINS[i]),
        currentGain: linearGainForDB(DEFAULT_BAND_GAINS[i]),
        norm,
        seedL: (0x12345678 + i * 2654435761) >>> 0,
        seedR: (0x9E3779B9 + i * 2246822519) >>> 0,
        hp1: makeBiquad('hpf', fLo, this.sr, q1),
        hp2: makeBiquad('hpf', fLo, this.sr, q2),
        lp1: makeBiquad('lpf', fHi, this.sr, q1),
        lp2: makeBiquad('lpf', fHi, this.sr, q2),
        stL: [{ z1: 0, z2: 0 }, { z1: 0, z2: 0 }, { z1: 0, z2: 0 }, { z1: 0, z2: 0 }],
        stR: [{ z1: 0, z2: 0 }, { z1: 0, z2: 0 }, { z1: 0, z2: 0 }, { z1: 0, z2: 0 }]
      });
    }

    // Synth state
    this.synthMode = 'kerf'; // 'kerf' | 'hair' | 'eightbit'
    this.hairEngine = 0;
    this.eightBitEngine = 0;
    this.p1 = 0.48; // STRIKE / Harmonics
    this.p2 = 0.52; // BORE / Timbre
    this.p3 = 0.36; // DRIFT / Morph
    this.p4 = 0.55; // DECAY
    this.noiseSeed = 0x5A17D3F1;

    // 6-voice polyphonic pool
    this.voices = [];
    for (let i = 0; i < 6; i++) {
      this.voices.push({
        active: false,
        note: 60,
        freq: 261.63,
        vel: 0.8,
        age: 0,
        env: 0,
        gate: false,
        phase: 0,
        phase2: 0,
        phase3: 0,
        subPhase: 0,
        lp: 0,
        bp: 0,
        hpPrevIn: 0,
        hpPrevOut: 0,
        pan: (i % 2 === 0 ? -1 : 1) * (0.12 + (i % 3) * 0.08)
      });
    }

    // 11 FX rack state
    this.fxChain = [
      { id: 0, enabled: false, p1: 0.45, p2: 0.62, p3: 0.35, p4: 0.55 }, // Distortion
      { id: 1, enabled: true,  p1: 0.52, p2: 0.42, p3: 0.25, p4: 0.34 }, // Reverb
      { id: 2, enabled: false, p1: 0.62, p2: 0.58, p3: 0.38, p4: 0.64 }, // Reverse Bloom
      { id: 3, enabled: false, p1: 0.44, p2: 0.45, p3: 0.52, p4: 0.38 }, // Delay
      { id: 4, enabled: false, p1: 0.34, p2: 0.68, p3: 0.46, p4: 0.72 }, // Phaser
      { id: 5, enabled: false, p1: 0.28, p2: 0.60, p3: 0.42, p4: 0.68 }, // Flanger
      { id: 6, enabled: false, p1: 0.42, p2: 0.36, p3: 0.22, p4: 0.55 }, // Bitcrush
      { id: 7, enabled: false, p1: 0.36, p2: 0.58, p3: 0.65, p4: 0.48 }, // Chorus
      { id: 8, enabled: false, p1: 0.42, p2: 0.48, p3: 0.34, p4: 0.72 }, // Tape
      { id: 9, enabled: false, p1: 0.58, p2: 0.52, p3: 0.30, p4: 0.65 }, // Granular Freeze
      { id: 10, enabled: false, p1: 0.38, p2: 0.68, p3: 0.46, p4: 0.78 } // Harmonic Tremolo
    ];

    this._initFXBuffers();

    // Waveform ring for synth LCD
    this.scopeBuf = new Float32Array(128);
    this.scopeIdx = 0;
    this.scopeCounter = 0;

    this.port.onmessage = (e) => this._onMessage(e.data);
  }

  _initFXBuffers() {
    const sr = this.sr;
    // Distortion tone LP
    this.distLpL = 0; this.distLpR = 0;

    // Reverb (4 combs + 2 allpasses per channel + pre-delay)
    const combLens = [1116, 1188, 1277, 1356].map(n => Math.max(64, Math.round(n * sr / 44100)));
    this.revCombsL = combLens.map(n => ({ buf: new Float32Array(n), idx: 0, lp: 0 }));
    this.revCombsR = combLens.map(n => ({ buf: new Float32Array(n + 23), idx: 0, lp: 0 }));
    const apLens = [556, 441].map(n => Math.max(32, Math.round(n * sr / 44100)));
    this.revApL = apLens.map(n => ({ buf: new Float32Array(n), idx: 0 }));
    this.revApR = apLens.map(n => ({ buf: new Float32Array(n + 19), idx: 0 }));
    this.revPreBufL = new Float32Array(Math.ceil(sr * 0.12));
    this.revPreBufR = new Float32Array(Math.ceil(sr * 0.12));
    this.revPreIdx = 0;

    // Reverse Bloom (tamed multi-tap rising-envelope bloom)
    const bloomLen = Math.ceil(sr * 1.4);
    this.bloomBufL = new Float32Array(bloomLen);
    this.bloomBufR = new Float32Array(bloomLen);
    this.bloomIdx = 0;
    this.bloomLpL = 0; this.bloomLpR = 0;

    // Stereo Delay
    const dlyLen = Math.ceil(sr * 1.2);
    this.dlyBufL = new Float32Array(dlyLen);
    this.dlyBufR = new Float32Array(dlyLen);
    this.dlyIdx = 0;
    this.dlyLpL = 0; this.dlyLpR = 0;

    // Phaser
    this.phsPhase = 0;
    this.phsApL = [0, 0, 0, 0];
    this.phsApR = [0, 0, 0, 0];
    this.phsFbL = 0; this.phsFbR = 0;

    // Flanger
    const flgLen = Math.ceil(sr * 0.03);
    this.flgBufL = new Float32Array(flgLen);
    this.flgBufR = new Float32Array(flgLen);
    this.flgIdx = 0;
    this.flgPhase = 0;

    // Bitcrush
    this.crushCount = 0;
    this.crushHoldL = 0; this.crushHoldR = 0;

    // Chorus
    const choLen = Math.ceil(sr * 0.06);
    this.choBufL = new Float32Array(choLen);
    this.choBufR = new Float32Array(choLen);
    this.choIdx = 0;
    this.choPhase = 0;

    // Tape
    const tapeLen = Math.ceil(sr * 0.04);
    this.tapeBufL = new Float32Array(tapeLen);
    this.tapeBufR = new Float32Array(tapeLen);
    this.tapeIdx = 0;
    this.tapePhase = 0;
    this.tapeLpL = 0; this.tapeLpR = 0;

    // Granular Freeze
    const frzLen = Math.ceil(sr * 0.6);
    this.frzBufL = new Float32Array(frzLen);
    this.frzBufR = new Float32Array(frzLen);
    this.frzWrite = 0;
    this.frzGrainPos = 0;
    this.frzShimPos = 0;

    // Harmonic Tremolo
    this.tremPhase = 0;
    this.tremLpL = 0; this.tremLpR = 0;
  }

  _rand() {
    let x = this.noiseSeed;
    x ^= x << 13;
    x ^= x >>> 17;
    x ^= x << 5;
    this.noiseSeed = x >>> 0;
    return (this.noiseSeed / 2147483648.0) - 1.0;
  }

  _onMessage(msg) {
    switch (msg.type) {
      case 'mode':
        this.mode = msg.mode;
        break;
      case 'power':
        this.powerOn = !!msg.on;
        break;
      case 'volume':
        this.volume = Math.min(Math.max(msg.value, 0), 1);
        break;
      case 'band':
        if (msg.index >= 0 && msg.index < 12) {
          this.bands[msg.index].targetGain = linearGainForDB(msg.db);
        }
        break;
      case 'bands':
        for (let i = 0; i < 12 && i < msg.gains.length; i++) {
          this.bands[i].targetGain = linearGainForDB(msg.gains[i]);
        }
        break;
      case 'synthParams':
        if (msg.synthMode !== undefined) this.synthMode = msg.synthMode;
        if (msg.hairEngine !== undefined) this.hairEngine = msg.hairEngine;
        if (msg.eightBitEngine !== undefined) this.eightBitEngine = msg.eightBitEngine;
        if (msg.p1 !== undefined) this.p1 = msg.p1;
        if (msg.p2 !== undefined) this.p2 = msg.p2;
        if (msg.p3 !== undefined) this.p3 = msg.p3;
        if (msg.p4 !== undefined) this.p4 = msg.p4;
        break;
      case 'noteOn':
        this._triggerNote(msg.note, msg.vel ?? 0.82);
        break;
      case 'noteOff':
        this._releaseNote(msg.note);
        break;
      case 'allNotesOff':
        for (const v of this.voices) v.gate = false;
        break;
      case 'fxChain':
        if (Array.isArray(msg.chain)) {
          this.fxChain = msg.chain.map(s => ({
            id: s.id,
            enabled: !!s.enabled,
            p1: s.p1, p2: s.p2, p3: s.p3, p4: s.p4
          }));
        }
        break;
    }
  }

  _triggerNote(note, vel) {
    let v = this.voices.find(vc => vc.active && vc.note === note);
    if (!v) v = this.voices.find(vc => !vc.active);
    if (!v) {
      v = this.voices.reduce((oldest, vc) => (vc.age > oldest.age ? vc : oldest), this.voices[0]);
    }
    v.active = true;
    v.note = note;
    v.freq = 440 * Math.pow(2, (note - 69) / 12);
    v.vel = Math.min(Math.max(vel, 0.05), 1.0);
    v.age = 0;
    v.env = 1.0;
    v.gate = true;
    v.phase = 0;
    v.phase2 = 0;
    v.phase3 = 0;
    v.subPhase = 0;
  }

  _releaseNote(note) {
    for (const v of this.voices) {
      if (v.active && v.note === note) v.gate = false;
    }
  }

  _renderVoiceSample(v) {
    const dt = v.freq / this.sr;
    const p1 = this.p1, p2 = this.p2, p3 = this.p3, p4 = this.p4;
    const twoPi = 2 * Math.PI;
    v.phase = (v.phase + dt) % 1.0;
    v.subPhase = (v.subPhase + dt * 0.5) % 1.0;
    let raw = 0;

    if (this.synthMode === 'kerf') {
      const detune = 1.0 + (p3 - 0.5) * 0.025;
      v.phase2 = (v.phase2 + dt * detune) % 1.0;
      const saw = (2 * v.phase - 1) * 0.55 + (2 * v.phase2 - 1) * 0.45;
      const tri = 1 - 4 * Math.abs(v.phase - 0.5);
      const strikeNoise = v.age < this.sr * 0.015 ? this._rand() * p1 * (1 - v.age / (this.sr * 0.015)) : 0;
      const body = saw * (0.35 + p1 * 0.65) + tri * (0.65 - p1 * 0.4) + strikeNoise * 0.65;
      // Resonant state-variable filter (BORE)
      const cut = Math.min(0.42, (160 + Math.pow(p2, 2) * 7200 * (0.3 + v.env * 0.7)) / this.sr);
      const q = 0.75 - p2 * 0.45;
      v.lp += cut * v.bp;
      const hp = body - v.lp - q * v.bp;
      v.bp += cut * hp;
      raw = Math.tanh(v.lp * 1.45);
    } else if (this.synthMode === 'hair') {
      const eng = this.hairEngine;
      switch (eng) {
        case 0: { // Virtual Analog
          const pw = 0.1 + p2 * 0.8;
          const sq = v.phase < pw ? 0.7 : -0.7;
          v.phase2 = (v.phase2 + dt * (1.0 + p1 * 0.04)) % 1.0;
          const saw = 2 * v.phase2 - 1;
          raw = sq * (1 - p3 * 0.55) + saw * (0.35 + p3 * 0.65);
          break;
        }
        case 1: { // Waveshaper
          const tri = 1 - 4 * Math.abs(v.phase - 0.5);
          raw = Math.sin((tri + (p3 - 0.5) * 0.6) * (1 + p2 * 4.5) * Math.PI * 0.5);
          break;
        }
        case 2: { // 2-Op FM
          const ratios = [0.5, 1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 7.0];
          const r = ratios[Math.min(7, Math.floor(p1 * 8))];
          v.phase2 = (v.phase2 + dt * r) % 1.0;
          const mod = Math.sin(v.phase2 * twoPi + p3 * v.lp * 2.2) * (p2 * 4.5 * (0.25 + v.env * 0.75));
          v.lp = Math.sin(v.phase2 * twoPi);
          raw = Math.sin(v.phase * twoPi + mod);
          break;
        }
        case 3: { // Grain Formant
          const win = 0.5 * (1 - Math.cos(v.phase * twoPi));
          const env = Math.pow(win, 0.6 + p3 * 2.2);
          raw = Math.sin(v.phase * twoPi * (2.0 + p2 * 7.0 + p1 * 3.0)) * env * 1.1;
          break;
        }
        case 4: { // Harmonic Additive
          let s = 0;
          const center = 1 + p1 * 5;
          for (let k = 1; k <= 6; k++) {
            const amp = Math.exp(-Math.abs(k - center) * (0.3 + p2 * 1.1)) * (k % 2 === 0 ? (0.3 + p3 * 0.7) : 1);
            s += Math.sin(v.phase * twoPi * k) * amp;
          }
          raw = Math.tanh(s * 0.45);
          break;
        }
        case 5: { // Wavetable
          const base = Math.sin(v.phase * twoPi) * (1 - p1) + (2 * v.phase - 1) * p1;
          raw = Math.tanh((base + Math.sin(v.phase * twoPi * (2 + Math.floor(p2 * 5))) * (0.25 + p3 * 0.65)) * 0.85);
          break;
        }
        case 6: { // Chord
          const chords = [[1, 1.25, 1.5], [1, 1.2, 1.5], [1, 1.25, 1.5, 1.875], [1, 1.2, 1.5, 1.78], [1, 1.333, 1.5]];
          const ch = chords[Math.min(chords.length - 1, Math.floor(p1 * chords.length))];
          v.phase2 = (v.phase2 + dt * ch[1]) % 1.0;
          v.phase3 = (v.phase3 + dt * ch[2]) % 1.0;
          raw = (Math.sin(v.phase * twoPi) + Math.sin(v.phase2 * twoPi) + Math.sin(v.phase3 * twoPi)) * 0.34;
          if (p3 > 0.3) raw = Math.tanh(raw * (1 + p3 * 1.8));
          break;
        }
        case 7: { // Speech Formant
          const f1 = 2 + p2 * 3.5;
          const f2 = 5 + p1 * 6;
          raw = (Math.sin(v.phase * twoPi * f1) * 0.55 + Math.sin(v.phase * twoPi * f2) * 0.35) * (0.6 + 0.4 * Math.sin(v.phase * twoPi + p3 * 2));
          break;
        }
        case 8: { // Swarm Saw
          v.phase2 = (v.phase2 + dt * (1 + 0.015 + p1 * 0.04)) % 1.0;
          v.phase3 = (v.phase3 + dt * (1 - 0.014 - p1 * 0.035)) % 1.0;
          raw = Math.tanh(((2 * v.phase - 1) + (2 * v.phase2 - 1) + (2 * v.phase3 - 1)) * (0.28 + p3 * 0.25));
          break;
        }
        case 9: { // Filtered Noise
          const n = this._rand();
          const cut = Math.min(0.45, (v.freq * (0.6 + p2 * 4.0)) / this.sr);
          const q = Math.max(0.08, 0.7 - p3 * 0.6);
          v.lp += cut * v.bp;
          const hp = n - v.lp - q * v.bp;
          v.bp += cut * hp;
          raw = Math.tanh(v.bp * 1.6);
          break;
        }
        case 10: { // Particle Dust
          const trig = Math.abs(this._rand()) > (0.985 - p2 * 0.06) ? this._rand() : 0;
          const cut = Math.min(0.45, (v.freq * (1 + p1 * 3)) / this.sr);
          v.lp += cut * v.bp;
          const hp = trig * 6 - v.lp - (0.35 - p3 * 0.25) * v.bp;
          v.bp += cut * hp;
          raw = Math.tanh(v.bp);
          break;
        }
        case 11: { // String
          const bright = 0.25 + p2 * 0.75;
          const s = Math.sin(v.phase * twoPi) + Math.sin(v.phase * twoPi * (2 + p1 * 0.04)) * bright * 0.5 + Math.sin(v.phase * twoPi * (3 + p1 * 0.12)) * bright * 0.25;
          raw = Math.tanh(s * 0.62);
          break;
        }
        case 12: { // Modal Bell
          const inh = p1 * 0.4;
          const s = Math.sin(v.phase * twoPi) + Math.sin(v.phase * twoPi * (2.756 + inh)) * (0.35 + p2 * 0.45) * v.env + Math.sin(v.phase * twoPi * 5.404) * p2 * 0.28 * v.env * v.env;
          raw = Math.tanh(s * 0.6);
          break;
        }
        case 13: { // Analog Kick
          const sweep = Math.exp(-v.age / (this.sr * (0.015 + p1 * 0.045)));
          const kFreq = (48 + p2 * 45) * (1 + sweep * (3.2 + p1 * 3.0));
          v.phase2 = (v.phase2 + kFreq / this.sr) % 1.0;
          raw = Math.tanh(Math.sin(v.phase2 * twoPi) * (1.2 + p3 * 2.2));
          break;
        }
        case 14: { // Analog Snare
          const body = Math.sin(v.phase * twoPi) * Math.exp(-v.age / (this.sr * 0.05));
          const noise = this._rand() * (0.25 + p3 * 0.85) * Math.exp(-v.age / (this.sr * (0.04 + p4 * 0.18)));
          raw = Math.tanh((body * (0.6 + p1 * 0.6) + noise) * 1.1);
          break;
        }
        default: { // 15: Metallic Hat
          const m = Math.sin(v.phase * twoPi * (6.2 + p1 * 4)) * Math.sin(v.phase * twoPi * (11.7 + p2 * 5)) + this._rand() * 0.55;
          const hp = 0.85 * (v.hpPrevOut + m - v.hpPrevIn);
          v.hpPrevIn = m; v.hpPrevOut = hp;
          raw = Math.tanh(hp * 1.1);
          break;
        }
      }
    } else {
      // 10 Classic 8-bit Video Game Sound Generators
      const eng = this.eightBitEngine;
      let hpfMix = p3 * 0.6;
      switch (eng) {
        case 0: { // NES Pulse
          const pw = 0.1 + p1 * 0.4;
          const sq = v.phase < pw ? 0.78 : -0.78;
          const steps = Math.max(2, 16 - p2 * 12);
          raw = Math.round(sq * steps) / steps;
          break;
        }
        case 1: { // SID PWM
          const lfo = Math.sin(v.age * twoPi * (1.2 + p2 * 5.0) / this.sr);
          const pw = Math.min(0.92, Math.max(0.08, 0.15 + p1 * 0.65 + lfo * (0.08 + p2 * 0.25)));
          raw = v.phase < pw ? 0.78 : -0.78;
          break;
        }
        case 2: { // Dual PWM
          const pw = 0.12 + p1 * 0.65;
          v.phase2 = (v.phase2 + dt * (1.004 + p2 * 0.025)) % 1.0;
          raw = ((v.phase < pw ? 0.5 : -0.5) + (v.phase2 < (1 - pw) ? 0.5 : -0.5)) * 0.82;
          break;
        }
        case 3: { // NES 4-bit Tri
          const tri = 1 - 4 * Math.abs(v.phase - 0.5);
          const lv = Math.max(3, 16 - p1 * 12);
          const sub = 1 - 4 * Math.abs(v.subPhase - 0.5);
          raw = (Math.round(tri * lv) / lv + sub * p2 * 0.45) / (1 + p2 * 0.45);
          break;
        }
        case 4: { // GB Wave Tri
          const knee = 0.12 + p1 * 0.76;
          const wave = v.phase < knee ? (2 * (v.phase / knee) - 1) : (1 - 2 * ((v.phase - knee) / (1 - knee)));
          const lv = Math.max(2, 14 - p2 * 11);
          raw = Math.round(wave * lv) / lv;
          break;
        }
        case 5: { // SID Tri Ring
          const triA = 1 - 4 * Math.abs(v.phase - 0.5);
          const mult = 1 + Math.floor(p1 * 5) * 0.5;
          v.phase2 = (v.phase2 + dt * mult) % 1.0;
          const triB = 1 - 4 * Math.abs(v.phase2 - 0.5);
          raw = triA * (1 - p2 * 0.65) + (triA * triB) * (0.3 + p2 * 0.85);
          break;
        }
        case 6: { // HPF Pulse
          const pw = 0.1 + p3 * 0.42;
          raw = (v.phase < pw ? 0.8 : -0.8);
          hpfMix = 0.25 + p1 * 0.65;
          break;
        }
        case 7: { // HPF Triangle
          const tri = 1 - 4 * Math.abs(v.phase - 0.5);
          raw = Math.sin(tri * (1 + p3 * 3.5) * Math.PI * 0.5);
          hpfMix = 0.25 + p1 * 0.65;
          break;
        }
        case 8: { // Atari Poly HPF
          const pw = 0.15 + p3 * 0.4;
          const sq = v.phase < pw ? 0.65 : -0.65;
          const poly = (((v.age >> 2) * (3 + Math.floor(p1 * 9))) ^ (v.age >> 4)) & 1 ? 0.7 : -0.7;
          raw = sq * (1 - p1 * 0.6) + poly * (0.25 + p1 * 0.6);
          hpfMix = 0.25 + p2 * 0.68;
          break;
        }
        default: { // 9: Chip Arp PWM
          const pw = 0.12 + p2 * 0.4;
          const arpStep = Math.floor(v.age / (this.sr * 0.045)) % 3;
          const mult = arpStep === 0 ? 1.0 : (arpStep === 1 ? (1.2 + p1 * 0.133) : 1.5);
          v.phase2 = (v.phase2 + dt * mult) % 1.0;
          raw = v.phase2 < pw ? 0.8 : -0.8;
          break;
        }
      }
      const alpha = 0.92 - hpfMix * 0.55;
      const hp = alpha * (v.hpPrevOut + raw - v.hpPrevIn);
      v.hpPrevIn = raw;
      v.hpPrevOut = hp;
      raw = raw * (1 - hpfMix * 0.72) + hp * (hpfMix * 0.95);
    }

    // Envelope decay
    const decaySec = 0.06 + Math.pow(p4, 1.8) * 2.2;
    const releaseMul = v.gate ? Math.exp(-1 / (decaySec * this.sr)) : Math.exp(-1 / (Math.min(decaySec, 0.18) * this.sr));
    v.env *= releaseMul;
    v.age++;
    if (v.env < 0.0005) {
      v.active = false;
      v.env = 0;
    }
    return raw * v.env * v.vel * 0.34;
  }

  _processFX(l, r) {
    const sr = this.sr;
    const twoPi = 2 * Math.PI;
    for (let i = 0; i < this.fxChain.length; i++) {
      const fx = this.fxChain[i];
      if (!fx.enabled) continue;
      const { id, p1, p2, p3, p4 } = fx;
      const dryG = Math.cos(p4 * 0.5 * Math.PI);
      const wetG = Math.sin(p4 * 0.5 * Math.PI);

      switch (id) {
        case 0: { // Distortion (DRIVE, TONE, ASYM, MIX)
          const drv = 1.0 + p1 * 12.0;
          const bias = (p3 - 0.5) * 0.45;
          const wL = Math.tanh((l + bias) * drv) - Math.tanh(bias * drv);
          const wR = Math.tanh((r + bias) * drv) - Math.tanh(bias * drv);
          const a = 0.05 + p2 * 0.85;
          this.distLpL += a * (wL - this.distLpL);
          this.distLpR += a * (wR - this.distLpR);
          const trim = 1.0 / (1.0 + p1 * 0.55);
          l = l * dryG + this.distLpL * trim * wetG * 1.15;
          r = r * dryG + this.distLpR * trim * wetG * 1.15;
          break;
        }
        case 1: { // Reverb (DECAY, DAMP, PRE, MIX)
          const preLen = this.revPreBufL.length;
          const preDelay = Math.max(1, Math.floor(p3 * preLen * 0.9));
          this.revPreBufL[this.revPreIdx] = l;
          this.revPreBufR[this.revPreIdx] = r;
          const rd = (this.revPreIdx - preDelay + preLen) % preLen;
          const inL = this.revPreBufL[rd];
          const inR = this.revPreBufR[rd];
          this.revPreIdx = (this.revPreIdx + 1) % preLen;

          const fb = 0.66 + p1 * 0.28;
          const damp = 0.15 + p2 * 0.65;
          let sumL = 0, sumR = 0;
          for (let c = 0; c < 4; c++) {
            const cl = this.revCombsL[c];
            const outL = cl.buf[cl.idx];
            cl.lp = outL * (1 - damp) + cl.lp * damp;
            cl.buf[cl.idx] = inL + cl.lp * fb;
            cl.idx = (cl.idx + 1) % cl.buf.length;
            sumL += outL;

            const cr = this.revCombsR[c];
            const outR = cr.buf[cr.idx];
            cr.lp = outR * (1 - damp) + cr.lp * damp;
            cr.buf[cr.idx] = inR + cr.lp * fb;
            cr.idx = (cr.idx + 1) % cr.buf.length;
            sumR += outR;
          }
          sumL *= 0.28; sumR *= 0.28;
          for (let a = 0; a < 2; a++) {
            const al = this.revApL[a];
            const bL = al.buf[al.idx];
            al.buf[al.idx] = sumL + bL * 0.5;
            sumL = bL - sumL * 0.5;
            al.idx = (al.idx + 1) % al.buf.length;

            const ar = this.revApR[a];
            const bR = ar.buf[ar.idx];
            ar.buf[ar.idx] = sumR + bR * 0.5;
            sumR = bR - sumR * 0.5;
            ar.idx = (ar.idx + 1) % ar.buf.length;
          }
          l = l * dryG + sumL * wetG * 1.25;
          r = r * dryG + sumR * wetG * 1.25;
          break;
        }
        case 2: { // Reverse Bloom (SWELL, SIZE, DAMP, MIX) — tamed, zero self-oscillation
          const len = this.bloomBufL.length;
          const sizeSamples = Math.floor((0.18 + p2 * 0.72) * sr);
          const taps = [0.22, 0.44, 0.68, 0.92];
          const weights = [0.16, 0.26, 0.36, 0.46];
          let wL = 0, wR = 0;
          for (let t = 0; t < 4; t++) {
            const off = Math.floor(sizeSamples * taps[t]);
            const idxL = (this.bloomIdx - off + len) % len;
            const idxR = (this.bloomIdx - Math.floor(off * 0.96) + len) % len;
            const wt = weights[t] * (0.55 + p1 * 0.45);
            wL += this.bloomBufL[idxL] * wt;
            wR += this.bloomBufR[idxR] * wt;
          }
          const dampA = 0.85 - p3 * 0.65;
          this.bloomLpL += dampA * (wL - this.bloomLpL);
          this.bloomLpR += dampA * (wR - this.bloomLpR);
          const fb = Math.min(0.62, 0.22 + p2 * 0.38);
          this.bloomBufL[this.bloomIdx] = Math.tanh(l + this.bloomLpR * fb);
          this.bloomBufR[this.bloomIdx] = Math.tanh(r + this.bloomLpL * fb);
          this.bloomIdx = (this.bloomIdx + 1) % len;
          l = l * dryG + this.bloomLpL * wetG * 1.1;
          r = r * dryG + this.bloomLpR * wetG * 1.1;
          break;
        }
        case 3: { // Delay (TIME, FDBK, TONE, MIX)
          const len = this.dlyBufL.length;
          const dtL = Math.max(64, Math.floor((0.08 + p1 * 0.75) * sr));
          const dtR = Math.max(64, Math.floor(dtL * 0.75));
          const rdL = (this.dlyIdx - dtL + len) % len;
          const rdR = (this.dlyIdx - dtR + len) % len;
          const tapL = this.dlyBufL[rdL];
          const tapR = this.dlyBufR[rdR];
          const toneA = 0.1 + p3 * 0.8;
          this.dlyLpL += toneA * (tapL - this.dlyLpL);
          this.dlyLpR += toneA * (tapR - this.dlyLpR);
          const fb = p2 * 0.78;
          this.dlyBufL[this.dlyIdx] = l + this.dlyLpR * fb;
          this.dlyBufR[this.dlyIdx] = r + this.dlyLpL * fb;
          this.dlyIdx = (this.dlyIdx + 1) % len;
          l = l * dryG + this.dlyLpL * wetG * 1.15;
          r = r * dryG + this.dlyLpR * wetG * 1.15;
          break;
        }
        case 4: { // Phaser (RATE, DEPTH, FDBK, MIX)
          this.phsPhase = (this.phsPhase + (0.12 + p1 * 3.8) / sr) % 1.0;
          const lfoL = 0.5 + 0.5 * Math.sin(this.phsPhase * twoPi);
          const lfoR = 0.5 + 0.5 * Math.cos(this.phsPhase * twoPi);
          const coefL = -0.2 - lfoL * p2 * 0.65;
          const coefR = -0.2 - lfoR * p2 * 0.65;
          let sL = l + this.phsFbL * (p3 * 0.62);
          let sR = r + this.phsFbR * (p3 * 0.62);
          for (let k = 0; k < 4; k++) {
            const yL = coefL * sL + this.phsApL[k];
            this.phsApL[k] = sL - coefL * yL;
            sL = yL;
            const yR = coefR * sR + this.phsApR[k];
            this.phsApR[k] = sR - coefR * yR;
            sR = yR;
          }
          this.phsFbL = sL; this.phsFbR = sR;
          l = l * dryG + (l + sL) * 0.58 * wetG;
          r = r * dryG + (r + sR) * 0.58 * wetG;
          break;
        }
        case 5: { // Flanger (RATE, DEPTH, FDBK, MIX)
          const len = this.flgBufL.length;
          this.flgPhase = (this.flgPhase + (0.08 + p1 * 2.5) / sr) % 1.0;
          const dL = (0.0008 + (0.5 + 0.5 * Math.sin(this.flgPhase * twoPi)) * (0.006 * p2)) * sr;
          const dR = (0.0008 + (0.5 + 0.5 * Math.cos(this.flgPhase * twoPi)) * (0.006 * p2)) * sr;
          const rdL = (this.flgIdx - Math.floor(dL) + len) % len;
          const rdR = (this.flgIdx - Math.floor(dR) + len) % len;
          const wL = this.flgBufL[rdL];
          const wR = this.flgBufR[rdR];
          this.flgBufL[this.flgIdx] = l + wL * (p3 * 0.68);
          this.flgBufR[this.flgIdx] = r + wR * (p3 * 0.68);
          this.flgIdx = (this.flgIdx + 1) % len;
          l = l * dryG + (l + wL) * 0.62 * wetG;
          r = r * dryG + (r + wR) * 0.62 * wetG;
          break;
        }
        case 6: { // Bitcrush (BITS, RATE, JITTER, MIX)
          const holdN = Math.max(1, Math.floor(1 + p2 * 24 + (p3 > 0.05 ? Math.abs(this._rand()) * p3 * 6 : 0)));
          if (++this.crushCount >= holdN) {
            this.crushCount = 0;
            const steps = Math.pow(2, 2 + (1 - p1) * 10);
            this.crushHoldL = Math.round(l * steps) / steps;
            this.crushHoldR = Math.round(r * steps) / steps;
          }
          l = l * dryG + this.crushHoldL * wetG * 1.05;
          r = r * dryG + this.crushHoldR * wetG * 1.05;
          break;
        }
        case 7: { // Chorus (RATE, DEPTH, WIDTH, MIX)
          const len = this.choBufL.length;
          this.choPhase = (this.choPhase + (0.18 + p1 * 3.2) / sr) % 1.0;
          const dL = (0.012 + Math.sin(this.choPhase * twoPi) * 0.008 * p2) * sr;
          const dR = (0.014 + Math.sin(this.choPhase * twoPi + p3 * Math.PI) * 0.008 * p2) * sr;
          const rdL = (this.choIdx - Math.floor(dL) + len) % len;
          const rdR = (this.choIdx - Math.floor(dR) + len) % len;
          const wL = this.choBufL[rdL];
          const wR = this.choBufR[rdR];
          this.choBufL[this.choIdx] = l;
          this.choBufR[this.choIdx] = r;
          this.choIdx = (this.choIdx + 1) % len;
          l = l * dryG + (l * 0.55 + wL * 0.65) * wetG;
          r = r * dryG + (r * 0.55 + wR * 0.65) * wetG;
          break;
        }
        case 8: { // Tape (WOW, DRIVE, AGE, MIX)
          const len = this.tapeBufL.length;
          this.tapePhase = (this.tapePhase + (0.4 + p1 * 2.4) / sr) % 1.0;
          const wow = (0.005 + (0.5 + 0.5 * Math.sin(this.tapePhase * twoPi)) * p1 * 0.006) * sr;
          const rd = (this.tapeIdx - Math.floor(wow) + len) % len;
          const dL = this.tapeBufL[rd];
          const dR = this.tapeBufR[rd];
          this.tapeBufL[this.tapeIdx] = l;
          this.tapeBufR[this.tapeIdx] = r;
          this.tapeIdx = (this.tapeIdx + 1) % len;
          const tapeGain = 1.0 + p2 * 3.8;
          const tapeTrim = 1.06 / (1.0 + p2 * 2.35);
          const sL = Math.tanh(dL * tapeGain) * tapeTrim;
          const sR = Math.tanh(dR * tapeGain) * tapeTrim;
          const ageA = 0.88 - p3 * 0.68;
          this.tapeLpL += ageA * (sL - this.tapeLpL);
          this.tapeLpR += ageA * (sR - this.tapeLpR);
          l = l * dryG + this.tapeLpL * wetG * 1.06;
          r = r * dryG + this.tapeLpR * wetG * 1.06;
          break;
        }
        case 9: { // Granular Freeze (FREEZE, SIZE, SHIMR, MIX)
          const len = this.frzBufL.length;
          const grainLen = Math.max(512, Math.floor((0.06 + p2 * 0.34) * sr));
          const frozen = p1 > 0.5;
          if (!frozen) {
            this.frzBufL[this.frzWrite] = l;
            this.frzBufR[this.frzWrite] = r;
            this.frzWrite = (this.frzWrite + 1) % len;
          }
          const base = (this.frzWrite - grainLen + len) % len;
          const ph1 = this.frzGrainPos / grainLen;
          const ph2 = (ph1 + 0.5) % 1.0;
          const w1 = 0.5 * (1 - Math.cos(ph1 * twoPi));
          const w2 = 0.5 * (1 - Math.cos(ph2 * twoPi));
          const i1 = (base + Math.floor(ph1 * grainLen)) % len;
          const i2 = (base + Math.floor(ph2 * grainLen)) % len;
          let gL = this.frzBufL[i1] * w1 + this.frzBufL[i2] * w2;
          let gR = this.frzBufR[i1] * w1 + this.frzBufR[i2] * w2;
          if (p3 > 0.05) {
            const si = (base + Math.floor((this.frzShimPos % grainLen))) % len;
            gL += this.frzBufL[si] * p3 * 0.45;
            gR += this.frzBufR[si] * p3 * 0.45;
          }
          this.frzGrainPos = (this.frzGrainPos + 1) % grainLen;
          this.frzShimPos = (this.frzShimPos + 2) % grainLen;
          l = l * dryG + gL * wetG * 1.15;
          r = r * dryG + gR * wetG * 1.15;
          break;
        }
        case 10: { // Harmonic Tremolo (RATE, DEPTH, XOVER, MIX)
          this.tremPhase = (this.tremPhase + (0.6 + p1 * 9.5) / sr) % 1.0;
          const lfo = Math.sin(this.tremPhase * twoPi);
          const xFreq = 180 + p3 * 1600;
          const a = Math.min(0.45, (twoPi * xFreq) / sr);
          this.tremLpL += a * (l - this.tremLpL);
          this.tremLpR += a * (r - this.tremLpR);
          const hiL = l - this.tremLpL;
          const hiR = r - this.tremLpR;
          const loMod = 1.0 - p2 * (0.5 + 0.5 * lfo);
          const hiMod = 1.0 - p2 * (0.5 - 0.5 * lfo);
          const wL = (this.tremLpL * loMod + hiL * hiMod) * (1.0 + p2 * 0.45);
          const wR = (this.tremLpR * loMod + hiR * hiMod) * (1.0 + p2 * 0.45);
          l = l * dryG + wL * wetG;
          r = r * dryG + wR * wetG;
          break;
        }
      }
    }
    return [l, r];
  }

  process(inputs, outputs) {
    const out = outputs[0];
    if (!out || out.length === 0) return true;
    const outL = out[0];
    const outR = out[1] || out[0];
    const frames = outL.length;

    const targetVol = this.powerOn ? this.volume : 0.0;

    if (this.mode === 'brown') {
      for (let i = 0; i < frames; i++) {
        this.smoothVol += (targetVol - this.smoothVol) * 0.0025;
        let sumL = 0;
        let sumR = 0;
        for (let b = 0; b < 12; b++) {
          const band = this.bands[b];
          band.currentGain += (band.targetGain - band.currentGain) * 0.003;
          if (band.currentGain < 1e-6 && band.targetGain === 0) {
            continue;
          }
          // Fast xorshift32 per channel per band
          let sL = band.seedL;
          sL ^= sL << 13; sL ^= sL >>> 17; sL ^= sL << 5;
          band.seedL = sL >>> 0;
          let xL = (band.seedL / 2147483648.0) - 1.0;

          let sR = band.seedR;
          sR ^= sR << 13; sR ^= sR >>> 17; sR ^= sR << 5;
          band.seedR = sR >>> 0;
          let xR = (band.seedR / 2147483648.0) - 1.0;

          xL = runBiquad(band.hp1, band.stL[0], xL);
          xL = runBiquad(band.hp2, band.stL[1], xL);
          xL = runBiquad(band.lp1, band.stL[2], xL);
          xL = runBiquad(band.lp2, band.stL[3], xL);

          xR = runBiquad(band.hp1, band.stR[0], xR);
          xR = runBiquad(band.hp2, band.stR[1], xR);
          xR = runBiquad(band.lp1, band.stR[2], xR);
          xR = runBiquad(band.lp2, band.stR[3], xR);

          const g = band.currentGain * band.norm;
          sumL += xL * g;
          sumR += xR * g;
        }
        outL[i] = softLimit(sumL * this.smoothVol);
        outR[i] = softLimit(sumR * this.smoothVol);
      }
    } else {
      for (let i = 0; i < frames; i++) {
        this.smoothVol += (targetVol - this.smoothVol) * 0.0025;
        let l = 0, r = 0;
        for (let vi = 0; vi < this.voices.length; vi++) {
          const v = this.voices[vi];
          if (!v.active) continue;
          const s = this._renderVoiceSample(v);
          l += s * (0.5 - v.pan * 0.5);
          r += s * (0.5 + v.pan * 0.5);
        }
        const [fxL, fxR] = this._processFX(l, r);
        const fL = softLimit(fxL * this.smoothVol * 1.4);
        const fR = softLimit(fxR * this.smoothVol * 1.4);
        outL[i] = fL;
        outR[i] = fR;

        // Decimate into 128-point oscilloscope ring
        if ((this.scopeCounter++ & 3) === 0) {
          this.scopeBuf[this.scopeIdx] = (fL + fR) * 0.5;
          this.scopeIdx = (this.scopeIdx + 1) & 127;
        }
      }
      if ((this.scopeCounter & 1023) < frames) {
        this.port.postMessage({ type: 'scope', samples: this.scopeBuf.slice() });
      }
    }
    return true;
  }
}

registerProcessor('brownblaster-processor', BrownBlasterProcessor);
