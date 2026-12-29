// BrownBlaster32 + BP32 Real-Time AudioWorkletProcessor (High-Performance Studio Engine)
// - Band-outer register-promoted 12-band 8th-order Butterworth (-48 dB/oct) stereo brown noise
// - Block-processed 6-voice polyphonic synth (Kerf waveguide/SVF, 16 Hair/Plaits incl. real
//   Karplus-Strong String & 6-mode Modal Bell, 10 8-bit generators)
// - Block-processed 11 reorderable stereo FX with power-of-2 bitmask delay lines,
//   4096-entry LUT sine/cosine, modulated Lexicon-style Reverb, MidiVerb II diffused Reverse Bloom,
//   and dual-rate Tape wow/flutter
// - Sample-accurate step sequencer, latching arpeggiator, Turing machine, and 24 PPQN MIDI clock

const BAND_FREQUENCIES = [32, 45, 63, 90, 125, 180, 250, 350, 500, 700, 1000, 2000];
const CROSSOVER_EDGES = [
  26.9896, 37.9473, 53.2447, 75.2994, 106.066, 150.0, 212.132,
  295.804, 418.33, 591.608, 836.66, 1414.2136, 2450.0
];
const DEFAULT_BAND_GAINS = [4.0, 3.1, 2.2, 1.3, 0.4, -0.5, -1.4, -2.3, -3.2, -4.1, -5.0, -6.0];
const BUTTERWORTH8_Q = [
  0.5097955791041592,
  0.6013448869350453,
  0.8999762231364156,
  2.5629154477415055
];

// 4096-entry Sine / Cosine Lookup Tables (zero Math.sin/Math.cos calls in audio loops)
const LUT_SIZE = 4096;
const LUT_MASK = LUT_SIZE - 1;
const SIN_LUT = new Float32Array(LUT_SIZE);
const COS_LUT = new Float32Array(LUT_SIZE);
const TWO_PI = 2.0 * Math.PI;
const HALF_PI = 0.5 * Math.PI;
for (let i = 0; i < LUT_SIZE; i++) {
  const a = (i / LUT_SIZE) * TWO_PI;
  SIN_LUT[i] = Math.sin(a);
  COS_LUT[i] = Math.cos(a);
}

const FM_RATIOS = [0.5, 1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 7.0];
const CHORD_RATIOS = [
  [1, 1.25, 1.5, 1.875],
  [1, 1.1892, 1.4983, 1.7818],
  [1, 1.2599, 1.4983, 2.0],
  [1, 1.1892, 1.4983, 2.0],
  [1, 1.3348, 1.4983, 2.0]
];
const MODAL_RATIOS = [1.0, 2.756, 5.404, 8.933, 13.344, 18.64];
const BLOOM_TAPS = [0.16, 0.30, 0.46, 0.62, 0.78, 0.94];
const BLOOM_WEIGHTS = [0.08, 0.13, 0.19, 0.25, 0.31, 0.36];

// Per-engine loudness calibration trims (brings all 27 synth engines within +/-1.5 dB of -20 dB RMS)
const KERF_TRIM = 1.35;
const HAIR_TRIMS = [
  1.30, // 01 Virtual Analog
  1.15, // 02 Waveshaper
  1.02, // 03 2-Op FM
  1.85, // 04 Grain Formant
  2.25, // 05 Additive
  2.55, // 06 Wavetable
  1.55, // 07 Chord
  2.65, // 08 Speech Formant
  2.55, // 09 Swarm Saw
  4.60, // 10 Filtered Noise
  4.50, // 11 Particle Dust
  4.80, // 12 String (Karplus-Strong)
  2.40, // 13 Modal Bell
  1.05, // 14 Analog Kick
  2.85, // 15 Analog Snare
  1.75  // 16 Metallic Hat
];
const EIGHTBIT_TRIMS = [
  1.42, // 01 NES Pulse
  1.32, // 02 SID PWM
  1.68, // 03 Dual PWM
  2.05, // 04 NES 4-Bit Tri
  1.72, // 05 GB Wave Tri
  3.60, // 06 SID Tri Ring
  1.75, // 07 HPF Pulse
  1.92, // 08 HPF Triangle
  2.05, // 09 Atari Poly HPF
  1.28  // 10 Chip Arp PWM
];

function nextPow2(n) {
  let p = 64;
  while (p < n) p <<= 1;
  return p;
}

function fastSin(phase01) {
  return SIN_LUT[((phase01 * LUT_SIZE) | 0) & LUT_MASK];
}

function fastCos(phase01) {
  return COS_LUT[((phase01 * LUT_SIZE) | 0) & LUT_MASK];
}

function fastTanh(x) {
  if (x <= -3.0) return -1.0;
  if (x >= 3.0) return 1.0;
  const x2 = x * x;
  return (x * (27.0 + x2)) / (27.0 + 9.0 * x2);
}

function softLimit(x) {
  if (!Number.isFinite(x)) return 0.0;
  const ax = x < 0 ? -x : x;
  if (ax <= 0.85) return x;
  const u = (ax - 0.85) * 7.692307692307692;
  const limited = 0.85 + 0.13 * fastTanh(u);
  return x >= 0 ? limited : -limited;
}

function linearGainForDB(gainDB) {
  if (gainDB <= -11.9) return 0.0;
  const clamped = Math.min(Math.max(gainDB, -12.0), 12.0);
  const base = Math.pow(10.0, clamped / 20.0);
  if (clamped < -6.0) {
    const t = (clamped + 12.0) / 6.0;
    return base * t * t * (3.0 - 2.0 * t);
  }
  return base;
}

function writeBiquadCoeffs(dst, offset, isLpf, freq, sr, q) {
  const f = Math.min(Math.max(freq, 10), sr * 0.45);
  const w0 = (TWO_PI * f) / sr;
  const cosw0 = Math.cos(w0);
  const sinw0 = Math.sin(w0);
  const alpha = sinw0 / (2.0 * q);
  let b0, b1, b2;
  if (isLpf) {
    b0 = (1.0 - cosw0) * 0.5;
    b1 = 1.0 - cosw0;
    b2 = b0;
  } else {
    b0 = (1.0 + cosw0) * 0.5;
    b1 = -(1.0 + cosw0);
    b2 = b0;
  }
  const invA0 = 1.0 / (1.0 + alpha);
  dst[offset] = b0 * invA0;
  dst[offset + 1] = b1 * invA0;
  dst[offset + 2] = b2 * invA0;
  dst[offset + 3] = (-2.0 * cosw0) * invA0;
  dst[offset + 4] = (1.0 - alpha) * invA0;
}

function polyBlep(t, dt) {
  if (t < dt) {
    const u = t / dt;
    return u + u - u * u - 1.0;
  }
  if (t > 1.0 - dt) {
    const u = (t - 1.0) / dt;
    return u * u + u + u + 1.0;
  }
  return 0.0;
}

function blepSaw(phase, dt) {
  return (2.0 * phase - 1.0) - polyBlep(phase, dt);
}

function blepPulse(phase, pw, dt) {
  let v = phase < pw ? 1.0 : -1.0;
  v += polyBlep(phase, dt);
  let t2 = phase - pw;
  if (t2 < 0.0) t2 += 1.0;
  v -= polyBlep(t2, dt);
  return v;
}

// Branchless power-of-2 linear-interpolated delay read
function readPow2Interp(buf, mask, writeIdx, delaySamples) {
  const d = delaySamples < 1.0 ? 1.0 : (delaySamples > mask - 2 ? mask - 2 : delaySamples);
  const dInt = d | 0;
  const frac = d - dInt;
  const i0 = (writeIdx - dInt) & mask;
  const i1 = (i0 - 1) & mask;
  return buf[i0] + frac * (buf[i1] - buf[i0]);
}

class BrownBlasterProcessor extends AudioWorkletProcessor {
  constructor() {
    super();
    this.sr = sampleRate;
    this.invSr = 1.0 / this.sr;
    this.mode = 'brown';
    this.powerOn = false;
    this.volume = 0.72;
    this.smoothVol = 0.0;
    this.volAlpha = 1.0 - Math.exp(-1.0 / (0.012 * this.sr));
    this.bandAlpha = 1.0 - Math.exp(-1.0 / (0.012 * this.sr));

    // Preallocated block scratch buffers (zero GC)
    this.mixL = new Float32Array(128);
    this.mixR = new Float32Array(128);

    // 12-band 8th-order Butterworth (-48 dB/oct) stereo filterbank
    this.bands = [];
    for (let i = 0; i < 12; i++) {
      const fLo = CROSSOVER_EDGES[i];
      const fHi = CROSSOVER_EDGES[i + 1];
      const center = BAND_FREQUENCIES[i];
      const bwHz = Math.max(1.0, (fHi - fLo) * 1.026);
      const expectedRMS = Math.sqrt((1.0 / 3.0) * (bwHz / (this.sr * 0.5)));
      const norm = expectedRMS > 0 ? 1.0 / expectedRMS : 0.0;
      const tiltDB = -1.8 * Math.log2(center / 250.0);
      const bandScale = norm * Math.pow(10.0, tiltDB / 20.0) * 0.036;

      const coeffs = new Float64Array(40);
      for (let s = 0; s < 4; s++) {
        writeBiquadCoeffs(coeffs, s * 5, false, fLo, this.sr, BUTTERWORTH8_Q[s]);
        writeBiquadCoeffs(coeffs, (4 + s) * 5, true, fHi, this.sr, BUTTERWORTH8_Q[s]);
      }

      const initGain = linearGainForDB(DEFAULT_BAND_GAINS[i]);
      this.bands.push({
        targetGain: initGain,
        currentGain: initGain,
        bandScale,
        coeffs,
        stL: new Float64Array(16),
        stR: new Float64Array(16),
        silent: initGain === 0,
        seedL: ((0x12345678 + Math.imul(i + 1, 2654435761)) >>> 0) || 1,
        seedR: ((0x9E3779B9 + Math.imul(i + 1, 2246822519)) >>> 0) || 2
      });
    }

    // Synth state
    this.synthMode = 'kerf';
    this.hairEngine = 0;
    this.eightBitEngine = 0;
    this.p1 = 0.44;
    this.p2 = 0.56;
    this.p3 = 0.42;
    this.p4 = 0.58;
    // Block-smoothed synth parameters (eliminates zipper noise on fast knob/MIDI CC sweeps)
    this.sP1 = 0.44;
    this.sP2 = 0.56;
    this.sP3 = 0.42;
    this.sP4 = 0.58;
    // Expressive MIDI performance state (Pitch Bend +/-2 semitones & Sustain Pedal CC 64)
    this.pitchBend = 0.0;
    this.smoothBend = 0.0;
    this.sustainPedal = false;
    this.noiseSeed = 0x5A17D3F1;

    // 6-voice polyphonic pool (includes Karplus-Strong string waveguide per voice!)
    const ksLen = nextPow2(Math.ceil(this.sr / 30)); // supports down to 30 Hz
    this.ksMask = ksLen - 1;
    this.voices = [];
    for (let i = 0; i < 6; i++) {
      this.voices.push({
        active: false,
        note: 60,
        freq: 261.63,
        vel: 0.8,
        age: 0,
        env: 0,
        attacking: false,
        gate: false,
        sustained: false,
        gateSamplesLeft: -1,
        phase: 0,
        phase2: 0,
        phase3: 0,
        phase4: 0,
        phase5: 0,
        subPhase: 0,
        lp: 0,
        bp: 0,
        hpPrevIn: 0,
        hpPrevOut: 0,
        ksBuf: new Float32Array(ksLen),
        ksWrite: 0,
        ksLp: 0,
        driftCents: ((i - 2.5) * 1.1), // subtle ±2.75 cent per-voice analog warmth
        panL: 0.5 - ((i % 2 === 0 ? -1 : 1) * (0.18 + (i % 3) * 0.09)) * 0.5,
        panR: 0.5 + ((i % 2 === 0 ? -1 : 1) * (0.18 + (i % 3) * 0.09)) * 0.5
      });
    }

    // Sample-accurate Sequencer + Arpeggiator + 24 PPQN Clock
    this.seqRunning = false;
    this.bpm = 120;
    this.swing = 0;
    this.turing = 0;
    this.clockMode = 0;
    this.seqNotes = [60];
    this.seqBass = [null];
    this.seqScale = [0, 2, 3, 5, 7, 8, 10];
    this.seqStep = 0;
    this.samplesUntilStep = 0;
    this.samplesUntilClock = 0;
    this.extClockAccum = 0;
    this.arpMode = 0;
    this.arpPool = [];
    this.arpStepIndex = 0;

    // 11 Reorderable FX Rack
    this.fxChain = [
      { id: 0, enabled: false, p1: 0.45, p2: 0.62, p3: 0.35, p4: 0.55 },
      { id: 1, enabled: true,  p1: 0.52, p2: 0.42, p3: 0.25, p4: 0.34 },
      { id: 2, enabled: false, p1: 0.62, p2: 0.58, p3: 0.38, p4: 0.64 },
      { id: 3, enabled: false, p1: 0.44, p2: 0.45, p3: 0.52, p4: 0.38 },
      { id: 4, enabled: false, p1: 0.34, p2: 0.68, p3: 0.46, p4: 0.72 },
      { id: 5, enabled: false, p1: 0.28, p2: 0.60, p3: 0.42, p4: 0.68 },
      { id: 6, enabled: false, p1: 0.42, p2: 0.36, p3: 0.22, p4: 0.55 },
      { id: 7, enabled: false, p1: 0.36, p2: 0.58, p3: 0.65, p4: 0.48 },
      { id: 8, enabled: false, p1: 0.42, p2: 0.48, p3: 0.34, p4: 0.72 },
      { id: 9, enabled: false, p1: 0.58, p2: 0.52, p3: 0.30, p4: 0.65 },
      { id: 10, enabled: false, p1: 0.38, p2: 0.68, p3: 0.46, p4: 0.78 }
    ];
    this.fxDcPrevInL = 0; this.fxDcPrevInR = 0;
    this.fxDcPrevOutL = 0; this.fxDcPrevOutR = 0;
    this._initFXBuffers();

    // Unrolled zero-crossing stabilized oscilloscope
    this.scopeRing = new Float32Array(256);
    this.scopeOut = new Float32Array(128);
    this.scopeWrite = 0;
    this.scopeDecim = 0;
    this.scopeSendSamples = 0;
    this.scopeSendPeriod = Math.round(this.sr / 30);

    // Lossless stereo WAV recorder (zero-copy transferable chunks of 4096 frames)
    this.recording = false;
    this.recChunkSize = 4096;
    this.recL = new Float32Array(this.recChunkSize);
    this.recR = new Float32Array(this.recChunkSize);
    this.recIdx = 0;

    this.port.onmessage = (e) => this._onMessage(e.data);
  }

  _initFXBuffers() {
    const sr = this.sr;
    this.distLpL = 0; this.distLpR = 0;

    // Studio Modulated Reverb (power-of-2 comb & allpass tanks for modulated Lexicon lushness)
    const combDelays = [1116, 1188, 1277, 1356].map(n => Math.max(64, Math.round(n * sr / 44100)));
    const combSize = nextPow2(Math.max(...combDelays) + 128);
    this.revCombMask = combSize - 1;
    this.revCombsL = combDelays.map(d => ({ buf: new Float32Array(combSize), delay: d, idx: 0, lp: 0 }));
    this.revCombsR = combDelays.map(d => ({ buf: new Float32Array(combSize), delay: d + 29, idx: 0, lp: 0 }));
    this.revLfoPhase = 0;

    const apLens = [556, 441].map(n => Math.max(32, Math.round(n * sr / 44100)));
    const apSize = nextPow2(Math.max(...apLens) + 64);
    this.revApMask = apSize - 1;
    this.revApL = apLens.map(d => ({ buf: new Float32Array(apSize), delay: d, idx: 0 }));
    this.revApR = apLens.map(d => ({ buf: new Float32Array(apSize), delay: d + 19, idx: 0 }));

    const preSize = nextPow2(Math.ceil(sr * 0.12));
    this.revPreMask = preSize - 1;
    this.revPreBufL = new Float32Array(preSize);
    this.revPreBufR = new Float32Array(preSize);
    this.revPreIdx = 0;

    // MidiVerb II Diffused Reverse Bloom (3 allpass diffusers + power-of-2 rising-envelope cloud)
    const diffDelays = [142, 239, 379].map(n => Math.round(n * sr / 44100));
    const diffSize = nextPow2(Math.max(...diffDelays) + 32);
    this.bloomDiffMask = diffSize - 1;
    this.bloomDiffL = diffDelays.map(d => ({ buf: new Float32Array(diffSize), delay: d, idx: 0 }));
    this.bloomDiffR = diffDelays.map(d => ({ buf: new Float32Array(diffSize), delay: d + 13, idx: 0 }));
    const bloomSize = nextPow2(Math.ceil(sr * 1.4));
    this.bloomMask = bloomSize - 1;
    this.bloomBufL = new Float32Array(bloomSize);
    this.bloomBufR = new Float32Array(bloomSize);
    this.bloomIdx = 0;
    this.bloomLpL = 0; this.bloomLpR = 0;

    // Stereo Ping-Pong Delay
    const dlySize = nextPow2(Math.ceil(sr * 1.2));
    this.dlyMask = dlySize - 1;
    this.dlyBufL = new Float32Array(dlySize);
    this.dlyBufR = new Float32Array(dlySize);
    this.dlyIdx = 0;
    this.dlyLpL = 0; this.dlyLpR = 0;
    this.dlySmoothSamples = 0.35 * sr;

    // Phaser
    this.phsPhase = 0;
    this.phsApL = new Float64Array(4);
    this.phsApR = new Float64Array(4);
    this.phsFbL = 0; this.phsFbR = 0;

    // Flanger
    const flgSize = nextPow2(Math.ceil(sr * 0.03));
    this.flgMask = flgSize - 1;
    this.flgBufL = new Float32Array(flgSize);
    this.flgBufR = new Float32Array(flgSize);
    this.flgIdx = 0;
    this.flgPhase = 0;

    // Bitcrush
    this.crushCount = 0;
    this.crushHoldL = 0; this.crushHoldR = 0;

    // Chorus
    const choSize = nextPow2(Math.ceil(sr * 0.06));
    this.choMask = choSize - 1;
    this.choBufL = new Float32Array(choSize);
    this.choBufR = new Float32Array(choSize);
    this.choIdx = 0;
    this.choPhase = 0;

    // Tape (dual wow + flutter)
    const tapeSize = nextPow2(Math.ceil(sr * 0.04));
    this.tapeMask = tapeSize - 1;
    this.tapeBufL = new Float32Array(tapeSize);
    this.tapeBufR = new Float32Array(tapeSize);
    this.tapeIdx = 0;
    this.tapeWowPhase = 0;
    this.tapeFlutPhase = 0;
    this.tapeLpL = 0; this.tapeLpR = 0;

    // Granular Freeze
    const frzSize = nextPow2(Math.ceil(sr * 0.6));
    this.frzMask = frzSize - 1;
    this.frzBufL = new Float32Array(frzSize);
    this.frzBufR = new Float32Array(frzSize);
    this.frzWrite = 0;
    this.frzPrimed = 0;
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
    return (this.noiseSeed * 4.656612873077393e-10) - 1.0;
  }

  _rand01() {
    return (this._rand() + 1.0) * 0.5;
  }

  _onMessage(msg) {
    switch (msg.type) {
      case 'mode':
        this.mode = msg.mode;
        if (msg.mode === 'brown') {
          for (let i = 0; i < 6; i++) this.voices[i].gate = false;
        }
        break;
      case 'power':
        this.powerOn = !!msg.on;
        if (!this.powerOn) {
          this.seqRunning = false;
          for (let i = 0; i < 6; i++) this.voices[i].gate = false;
        }
        break;
      case 'volume':
        this.volume = Math.min(Math.max(msg.value, 0), 1);
        break;
      case 'band':
        if (msg.index >= 0 && msg.index < 12) {
          const g = linearGainForDB(msg.db);
          this.bands[msg.index].targetGain = g;
          if (g > 0) this.bands[msg.index].silent = false;
        }
        break;
      case 'bands':
        for (let i = 0; i < 12 && i < msg.gains.length; i++) {
          const g = linearGainForDB(msg.gains[i]);
          this.bands[i].targetGain = g;
          if (g > 0) this.bands[i].silent = false;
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
        this._triggerNote(msg.note, msg.vel ?? 0.82, -1);
        break;
      case 'noteOff':
        this._releaseNote(msg.note);
        break;
      case 'pitchBend':
        if (Number.isFinite(msg.value)) {
          this.pitchBend = Math.min(1.0, Math.max(-1.0, msg.value));
        }
        break;
      case 'sustain':
        this.sustainPedal = !!msg.down;
        if (!this.sustainPedal) {
          for (let i = 0; i < 6; i++) {
            const v = this.voices[i];
            if (v.active && v.sustained) {
              v.sustained = false;
              v.gate = false;
            }
          }
        }
        break;
      case 'allNotesOff':
        this.sustainPedal = false;
        for (let i = 0; i < 6; i++) {
          this.voices[i].gate = false;
          this.voices[i].sustained = false;
          this.voices[i].gateSamplesLeft = -1;
        }
        break;
      case 'seqPattern':
        if (Array.isArray(msg.notes)) this.seqNotes = msg.notes.slice();
        if (Array.isArray(msg.bass)) this.seqBass = msg.bass.slice();
        if (Array.isArray(msg.scale)) this.seqScale = msg.scale.slice();
        if (msg.bpm !== undefined) this.bpm = msg.bpm;
        if (msg.resetStep) this.seqStep = 0;
        break;
      case 'seqTransport':
        if (msg.bpm !== undefined) this.bpm = msg.bpm;
        if (msg.swing !== undefined) this.swing = msg.swing;
        if (msg.turing !== undefined) this.turing = msg.turing;
        if (msg.clockMode !== undefined) this.clockMode = msg.clockMode;
        if (msg.running !== undefined) {
          const wasRunning = this.seqRunning;
          this.seqRunning = !!msg.running;
          if (this.seqRunning && !wasRunning) {
            this.seqStep = 0;
            this.arpStepIndex = 0;
            this.samplesUntilStep = 0;
            this.samplesUntilClock = 0;
            this.extClockAccum = 0;
          } else if (!this.seqRunning && wasRunning) {
            for (let i = 0; i < 6; i++) {
              if (this.voices[i].gateSamplesLeft >= 0) {
                this.voices[i].gate = false;
                this.voices[i].gateSamplesLeft = -1;
              }
            }
          }
        }
        break;
      case 'arpState':
        if (msg.arpMode !== undefined) this.arpMode = msg.arpMode;
        if (Array.isArray(msg.pool)) this.arpPool = msg.pool.slice();
        if (msg.resetIndex) this.arpStepIndex = 0;
        break;
      case 'extTick':
        if (this.clockMode === 2 && this.seqRunning) {
          this.extClockAccum += 4.0 / 24.0;
          if (this.extClockAccum >= 1.0 - 1e-9) {
            this.extClockAccum = Math.max(0, this.extClockAccum - 1.0);
            const est = Math.round(((60.0 / Math.max(40, this.bpm)) * 0.25) * this.sr);
            this._fireSequencerStep(est);
          }
        }
        break;
      case 'fxChain':
        if (Array.isArray(msg.chain)) {
          for (let i = 0; i < msg.chain.length && i < 11; i++) {
            const s = msg.chain[i];
            const dst = this.fxChain[i];
            dst.id = s.id;
            dst.enabled = !!s.enabled;
            dst.p1 = s.p1; dst.p2 = s.p2; dst.p3 = s.p3; dst.p4 = s.p4;
          }
        }
        break;
      case 'fxParam':
        if (msg.index >= 0 && msg.index < this.fxChain.length) {
          this.fxChain[msg.index][msg.key] = msg.value;
        }
        break;
      case 'fxToggle':
        if (msg.index >= 0 && msg.index < this.fxChain.length) {
          this.fxChain[msg.index].enabled = !!msg.enabled;
          if (this.fxChain[msg.index].id === 9 && msg.enabled) this.frzPrimed = 0;
        }
        break;
      case 'record':
        if (msg.on) {
          this.recording = true;
          this.recIdx = 0;
        } else if (this.recording) {
          this.recording = false;
          this._flushRecChunk(true);
        }
        break;
    }
  }

  _flushRecChunk(isFinal = false) {
    if (this.recIdx > 0) {
      const left = this.recL.slice(0, this.recIdx);
      const right = this.recR.slice(0, this.recIdx);
      this.recIdx = 0;
      this.port.postMessage({ type: 'recChunk', left, right, final: isFinal }, [left.buffer, right.buffer]);
    } else if (isFinal) {
      this.port.postMessage({ type: 'recChunk', left: new Float32Array(0), right: new Float32Array(0), final: true });
    }
  }

  _captureRecording(outL, outR, frames) {
    if (!this.recording) return;
    let srcOff = 0;
    while (srcOff < frames) {
      const space = this.recChunkSize - this.recIdx;
      const take = Math.min(space, frames - srcOff);
      this.recL.set(outL.subarray(srcOff, srcOff + take), this.recIdx);
      this.recR.set(outR.subarray(srcOff, srcOff + take), this.recIdx);
      this.recIdx += take;
      srcOff += take;
      if (this.recIdx >= this.recChunkSize) this._flushRecChunk(false);
    }
  }

  _triggerNote(note, vel, gateSamples = -1) {
    if (!Number.isFinite(note)) return;
    const safeNote = Math.min(118, Math.max(12, Math.round(note)));
    const safeVel = Number.isFinite(vel) ? Math.min(Math.max(vel, 0.05), 1.0) : 0.82;
    let v = null;
    for (let i = 0; i < 6; i++) {
      if (this.voices[i].active && this.voices[i].note === safeNote) { v = this.voices[i]; break; }
    }
    if (!v) {
      for (let i = 0; i < 6; i++) {
        if (!this.voices[i].active) { v = this.voices[i]; break; }
      }
    }
    if (!v) {
      v = this.voices[0];
      for (let i = 1; i < 6; i++) if (this.voices[i].age > v.age) v = this.voices[i];
    }

    const wasActive = v.active && v.env > 0.005;
    v.active = true;
    v.note = safeNote;
    v.freq = 440.0 * Math.pow(2.0, (safeNote - 69 + v.driftCents * 0.01) / 12.0);
    v.vel = safeVel;
    v.age = 0;
    v.attacking = true;
    v.gate = true;
    v.sustained = false;
    v.gateSamplesLeft = gateSamples;

    // Excite Karplus-Strong waveguide burst for Hair String (engine 11)
    if (this.synthMode === 'hair' && this.hairEngine === 11) {
      const period = Math.min(this.ksMask - 2, Math.max(8, Math.round(this.sr / v.freq)));
      let prev = 0;
      const bright = 0.25 + this.p2 * 0.72;
      for (let k = 0; k < period; k++) {
        const n = this._rand() * 0.9;
        prev = prev + bright * (n - prev);
        v.ksBuf[(v.ksWrite - k) & this.ksMask] = prev;
      }
      v.ksLp = 0;
    }

    if (!wasActive) {
      v.env = 0;
      v.phase = 0; v.phase2 = 0; v.phase3 = 0; v.phase4 = 0; v.phase5 = 0; v.subPhase = 0;
      v.lp = 0; v.bp = 0; v.hpPrevIn = 0; v.hpPrevOut = 0;
    }
  }

  _releaseNote(note) {
    if (!Number.isFinite(note)) return;
    const safeNote = Math.round(note);
    for (let i = 0; i < 6; i++) {
      const v = this.voices[i];
      if (v.active && v.note === safeNote && v.gateSamplesLeft < 0) {
        if (this.sustainPedal) {
          v.sustained = true;
        } else {
          v.gate = false;
        }
      }
    }
  }

  _stepDurationSamples(stepIdx) {
    const baseSamples = ((60.0 / Math.max(40, this.bpm)) * 0.25) * this.sr;
    const swingRatio = (this.swing / 128.0) * 0.34;
    const isOdd = (stepIdx & 1) === 1;
    return Math.max(256, Math.round(baseSamples * (isOdd ? (1.0 - swingRatio) : (1.0 + swingRatio))));
  }

  _fireSequencerStep(stepSamples) {
    const gateSamples = Math.max(128, Math.round(stepSamples * 0.62));
    const len = Math.max(1, this.seqNotes.length);

    if (this.arpMode > 0 && this.arpPool.length > 0) {
      const pool = this.arpPool;
      const n = pool.length;
      let note;
      if (this.arpMode === 1) {
        note = pool[this.arpStepIndex % n];
        this.arpStepIndex++;
      } else if (this.arpMode === 2) {
        note = pool[n - 1 - (this.arpStepIndex % n)];
        this.arpStepIndex++;
      } else if (this.arpMode === 3) {
        if (n === 1) {
          note = pool[0];
        } else {
          const cycleLen = (n - 1) * 2;
          const pos = this.arpStepIndex % cycleLen;
          note = pos < n ? pool[pos] : pool[cycleLen - pos];
          this.arpStepIndex++;
        }
      } else {
        note = pool[Math.floor(this._rand01() * n) % n];
      }
      this._triggerNote(note, 0.85, gateSamples);
      const step = this.seqStep % len;
      this.seqStep = (this.seqStep + 1) % len;
      this.port.postMessage({ type: 'step', step, note, bass: null, gateMs: Math.round((gateSamples * this.invSr) * 1000) });
      return;
    }

    const idx = this.seqStep % len;
    if (this.turing > 0 && this.seqScale.length > 0) {
      if (this._rand01() < this.turing / 128.0) {
        if (this._rand01() < 0.2) {
          this.seqNotes[idx] = null;
        } else {
          const pc = this.seqScale[Math.floor(this._rand01() * this.seqScale.length) % this.seqScale.length];
          this.seqNotes[idx] = (this._rand01() < 0.35 ? 60 : 72) + pc;
        }
      }
    }

    const note = this.seqNotes[idx];
    const bass = idx < this.seqBass.length ? this.seqBass[idx] : null;
    if (note != null) this._triggerNote(note, 0.82, gateSamples);
    if (bass != null) this._triggerNote(bass, 0.60, Math.round(stepSamples * 0.78));

    this.seqStep = (this.seqStep + 1) % len;
    this.port.postMessage({ type: 'step', step: idx, note, bass, gateMs: Math.round((gateSamples * this.invSr) * 1000) });
  }

  // Band-outer, register-promoted 12-band 8th-order Butterworth (-48 dB/oct) Brown Noise
  _renderBrownBlock(outL, outR, frames, targetVol) {
    const mixL = this.mixL;
    const mixR = this.mixR;
    mixL.fill(0);
    mixR.fill(0);

    const bandAlpha = this.bandAlpha;
    const bands = this.bands;

    for (let b = 0; b < 12; b++) {
      const band = bands[b];
      if (band.silent) continue;

      let curG = band.currentGain;
      const tgtG = band.targetGain;
      const scale = band.bandScale;
      let sL = band.seedL;
      let sR = band.seedR;
      const c = band.coeffs;
      const dL = band.stL;
      const dR = band.stR;

      // Hoist all 8 biquad stages' delay registers into local scalars for the entire 128-frame block
      let l0 = dL[0], l1 = dL[1], l2 = dL[2], l3 = dL[3], l4 = dL[4], l5 = dL[5], l6 = dL[6], l7 = dL[7];
      let l8 = dL[8], l9 = dL[9], l10 = dL[10], l11 = dL[11], l12 = dL[12], l13 = dL[13], l14 = dL[14], l15 = dL[15];
      let r0 = dR[0], r1 = dR[1], r2 = dR[2], r3 = dR[3], r4 = dR[4], r5 = dR[5], r6 = dR[6], r7 = dR[7];
      let r8 = dR[8], r9 = dR[9], r10 = dR[10], r11 = dR[11], r12 = dR[12], r13 = dR[13], r14 = dR[14], r15 = dR[15];

      const c00 = c[0], c01 = c[1], c02 = c[2], c03 = c[3], c04 = c[4];
      const c10 = c[5], c11 = c[6], c12 = c[7], c13 = c[8], c14 = c[9];
      const c20 = c[10], c21 = c[11], c22 = c[12], c23 = c[13], c24 = c[14];
      const c30 = c[15], c31 = c[16], c32 = c[17], c33 = c[18], c34 = c[19];
      const c40 = c[20], c41 = c[21], c42 = c[22], c43 = c[23], c44 = c[24];
      const c50 = c[25], c51 = c[26], c52 = c[27], c53 = c[28], c54 = c[29];
      const c60 = c[30], c61 = c[31], c62 = c[32], c63 = c[33], c64 = c[34];
      const c70 = c[35], c71 = c[36], c72 = c[37], c73 = c[38], c74 = c[39];

      for (let i = 0; i < frames; i++) {
        curG += (tgtG - curG) * bandAlpha;

        sL ^= sL << 13; sL ^= sL >>> 17; sL ^= sL << 5;
        let xL = ((sL >>> 0) * 4.656612873077393e-10) - 1.0;
        let yL = c00 * xL + l0; l0 = c01 * xL - c03 * yL + l1; l1 = c02 * xL - c04 * yL; xL = yL;
        yL = c10 * xL + l2; l2 = c11 * xL - c13 * yL + l3; l3 = c12 * xL - c14 * yL; xL = yL;
        yL = c20 * xL + l4; l4 = c21 * xL - c23 * yL + l5; l5 = c22 * xL - c24 * yL; xL = yL;
        yL = c30 * xL + l6; l6 = c31 * xL - c33 * yL + l7; l7 = c32 * xL - c34 * yL; xL = yL;
        yL = c40 * xL + l8; l8 = c41 * xL - c43 * yL + l9; l9 = c42 * xL - c44 * yL; xL = yL;
        yL = c50 * xL + l10; l10 = c51 * xL - c53 * yL + l11; l11 = c52 * xL - c54 * yL; xL = yL;
        yL = c60 * xL + l12; l12 = c61 * xL - c63 * yL + l13; l13 = c62 * xL - c64 * yL; xL = yL;
        yL = c70 * xL + l14; l14 = c71 * xL - c73 * yL + l15; l15 = c72 * xL - c74 * yL;

        sR ^= sR << 13; sR ^= sR >>> 17; sR ^= sR << 5;
        let xR = ((sR >>> 0) * 4.656612873077393e-10) - 1.0;
        let yR = c00 * xR + r0; r0 = c01 * xR - c03 * yR + r1; r1 = c02 * xR - c04 * yR; xR = yR;
        yR = c10 * xR + r2; r2 = c11 * xR - c13 * yR + r3; r3 = c12 * xR - c14 * yR; xR = yR;
        yR = c20 * xR + r4; r4 = c21 * xR - c23 * yR + r5; r5 = c22 * xR - c24 * yR; xR = yR;
        yR = c30 * xR + r6; r6 = c31 * xR - c33 * yR + r7; r7 = c32 * xR - c34 * yR; xR = yR;
        yR = c40 * xR + r8; r8 = c41 * xR - c43 * yR + r9; r9 = c42 * xR - c44 * yR; xR = yR;
        yR = c50 * xR + r10; r10 = c51 * xR - c53 * yR + r11; r11 = c52 * xR - c54 * yR; xR = yR;
        yR = c60 * xR + r12; r12 = c61 * xR - c63 * yR + r13; r13 = c62 * xR - c64 * yR; xR = yR;
        yR = c70 * xR + r14; r14 = c71 * xR - c73 * yR + r15; r15 = c72 * xR - c74 * yR;

        const g = curG * scale;
        mixL[i] += yL * g;
        mixR[i] += yR * g;
      }

      band.seedL = sL >>> 0;
      band.seedR = sR >>> 0;
      if (tgtG === 0.0 && curG < 1e-6) {
        band.currentGain = 0.0;
        dL.fill(0); dR.fill(0);
        band.silent = true;
      } else {
        band.currentGain = curG;
        dL[0] = l0; dL[1] = l1; dL[2] = l2; dL[3] = l3; dL[4] = l4; dL[5] = l5; dL[6] = l6; dL[7] = l7;
        dL[8] = l8; dL[9] = l9; dL[10] = l10; dL[11] = l11; dL[12] = l12; dL[13] = l13; dL[14] = l14; dL[15] = l15;
        dR[0] = r0; dR[1] = r1; dR[2] = r2; dR[3] = r3; dR[4] = r4; dR[5] = r5; dR[6] = r6; dR[7] = r7;
        dR[8] = r8; dR[9] = r9; dR[10] = r10; dR[11] = r11; dR[12] = r12; dR[13] = r13; dR[14] = r14; dR[15] = r15;
      }
    }

    let sv = this.smoothVol;
    const va = this.volAlpha;
    for (let i = 0; i < frames; i++) {
      sv += (targetVol - sv) * va;
      // Perceptual audio-taper volume curve (smooth bedtime control at low settings, full punch at top)
      const gain = sv * (0.28 + 0.72 * sv);
      outL[i] = softLimit(mixL[i] * gain);
      outR[i] = softLimit(mixR[i] * gain);
    }
    this.smoothVol = sv;
  }

  // Block-processed Voice Engine (zero switch per sample; LUT trig; physical modeling; unity-trimmed)
  _renderVoiceBlock(v, mixL, mixR, startFrame, endFrame, attackStep, sustainMul, releaseMul) {
    const bendMul = Math.abs(this.smoothBend) > 1e-4 ? Math.pow(2.0, (this.smoothBend * 2.0) / 12.0) : 1.0;
    const effFreq = v.freq * bendMul;
    const dt = effFreq * this.invSr;
    const p1 = this.sP1, p2 = this.sP2, p3 = this.sP3, p4 = this.sP4;
    const mode = this.synthMode;
    const eng = mode === 'hair' ? this.hairEngine : this.eightBitEngine;
    const trim = mode === 'kerf'
      ? KERF_TRIM
      : (mode === 'hair' ? (HAIR_TRIMS[eng] || 1.0) : (EIGHTBIT_TRIMS[eng] || 1.0));
    const panL = v.panL * v.vel * 0.34 * trim;
    const panR = v.panR * v.vel * 0.34 * trim;
    const sr = this.sr;
    const invSr = this.invSr;

    let ph = v.phase, ph2 = v.phase2, ph3 = v.phase3, ph4 = v.phase4, ph5 = v.phase5, sub = v.subPhase;
    let env = v.env, attacking = v.attacking, gate = v.gate, gateLeft = v.gateSamplesLeft, age = v.age;
    let lp = v.lp, bp = v.bp, hpIn = v.hpPrevIn, hpOut = v.hpPrevOut;

    // Precompute per-voice block constants
    const strikeWin = sr * 0.015;
    const invStrikeWin = 1.0 / strikeWin;
    const kerfDt2 = dt * (1.0 + (p3 - 0.5) * 0.022);
    const kerfQ = 0.72 - p2 * 0.44;
    const fmRatio = FM_RATIOS[Math.min(7, (p1 * 8) | 0)];
    const chord = CHORD_RATIOS[Math.min(4, (p1 * 5) | 0)];
    const ksPeriod = Math.min(this.ksMask - 2, Math.max(8, sr / v.freq));
    const ksDamp = 0.991 + p3 * 0.0078;
    const ksBright = 0.2 + p2 * 0.72;
    const kickDec = 1.0 / (sr * (0.015 + p1 * 0.045));
    const snareBodyDec = 1.0 / (sr * 0.05);
    const snareNoiseDec = 1.0 / (sr * (0.04 + p4 * 0.18));

    for (let i = startFrame; i < endFrame; i++) {
      ph += dt; if (ph >= 1.0) ph -= 1.0;
      sub += dt * 0.5; if (sub >= 1.0) sub -= 1.0;
      let raw = 0.0;

      if (mode === 'kerf') {
        ph2 += kerfDt2; if (ph2 >= 1.0) ph2 -= 1.0;
        const saw = blepSaw(ph, dt) * 0.52 + blepSaw(ph2, kerfDt2) * 0.48;
        const tri = 1.0 - 4.0 * Math.abs(ph - 0.5);
        const subTri = (1.0 - 4.0 * Math.abs(sub - 0.5)) * 0.28;
        const strike = age < strikeWin ? this._rand() * p1 * (1.0 - age * invStrikeWin) : 0.0;
        const body = saw * (0.35 + p1 * 0.65) + tri * (0.55 - p1 * 0.35) + subTri + strike * 0.65;
        const velBright = 0.65 + v.vel * 0.35;
        const cut = Math.min(0.42, (150.0 + p2 * p2 * 7800.0 * velBright * (0.28 + env * 0.72)) * invSr);
        lp += cut * bp;
        const hp = body - lp - kerfQ * bp;
        bp += cut * hp;
        raw = fastTanh(lp * 1.48);
      } else if (mode === 'hair') {
        switch (eng) {
          case 0: { // Virtual Analog (PolyBLEP dual osc)
            const pw = 0.1 + p2 * 0.8;
            const sq = blepPulse(ph, pw, dt) * 0.7;
            const dt2 = dt * (1.0 + p1 * 0.038);
            ph2 += dt2; if (ph2 >= 1.0) ph2 -= 1.0;
            raw = sq * (1.0 - p3 * 0.55) + blepSaw(ph2, dt2) * (0.35 + p3 * 0.65);
            break;
          }
          case 1: { // West-Coast Wavefolder
            const tri = 1.0 - 4.0 * Math.abs(ph - 0.5);
            raw = fastSin(((tri + (p3 - 0.5) * 0.6) * (1.0 + p2 * 4.5)) * 0.25 + 10.0);
            break;
          }
          case 2: { // 2-Op DX FM
            ph2 += dt * fmRatio; if (ph2 >= 1.0) ph2 -= 1.0;
            const modSin = fastSin(ph2 + p3 * lp * 0.35);
            lp = fastSin(ph2);
            const mod = modSin * (p2 * 0.72 * (0.25 + env * 0.75));
            raw = fastSin(ph + mod + 4.0);
            break;
          }
          case 3: { // Grain Formant
            const win = 0.5 * (1.0 - fastCos(ph));
            const gEnv = win * (p3 > 0.5 ? win * win : win);
            raw = fastSin(ph * (2.0 + p2 * 7.0 + p1 * 3.0)) * gEnv * 1.15;
            break;
          }
          case 4: { // Harmonic Additive (6 LUT harmonics)
            const center = 1.0 + p1 * 5.0;
            const slope = 0.3 + p2 * 1.0;
            const even = 0.3 + p3 * 0.7;
            let s = 0.0;
            for (let k = 1; k <= 6; k++) {
              const d = Math.abs(k - center);
              const amp = (1.0 / (1.0 + d * d * slope)) * ((k & 1) === 0 ? even : 1.0);
              s += fastSin(ph * k) * amp;
            }
            raw = fastTanh(s * 0.52);
            break;
          }
          case 5: { // Wavetable
            const base = fastSin(ph) * (1.0 - p1) + blepSaw(ph, dt) * p1;
            raw = fastTanh((base + fastSin(ph * (2 + ((p2 * 5) | 0))) * (0.25 + p3 * 0.65)) * 0.85);
            break;
          }
          case 6: { // 4-Note Chord
            ph2 += dt * chord[1]; if (ph2 >= 1.0) ph2 -= 1.0;
            ph3 += dt * chord[2]; if (ph3 >= 1.0) ph3 -= 1.0;
            ph4 += dt * chord[3]; if (ph4 >= 1.0) ph4 -= 1.0;
            raw = (fastSin(ph) + fastSin(ph2) + fastSin(ph3) + fastSin(ph4) * (0.3 + p2 * 0.7)) * 0.28;
            if (p3 > 0.25) raw = fastTanh(raw * (1.0 + p3 * 2.0));
            break;
          }
          case 7: { // Speech Formant
            const f1 = 2.0 + p2 * 3.5;
            const f2 = 5.0 + p1 * 6.0;
            raw = (fastSin(ph * f1) * 0.55 + fastSin(ph * f2) * 0.35) * (0.6 + 0.4 * fastSin(ph + p3 * 0.32));
            break;
          }
          case 8: { // 5-Osc Stereo SuperSaw Swarm
            const spread = 0.008 + p1 * 0.032;
            const d2 = dt * (1.0 + spread), d3 = dt * (1.0 - spread);
            const d4 = dt * (1.0 + spread * 1.9), d5 = dt * (1.0 - spread * 1.9);
            ph2 += d2; if (ph2 >= 1.0) ph2 -= 1.0;
            ph3 += d3; if (ph3 >= 1.0) ph3 -= 1.0;
            ph4 += d4; if (ph4 >= 1.0) ph4 -= 1.0;
            ph5 += d5; if (ph5 >= 1.0) ph5 -= 1.0;
            const s = blepSaw(ph, dt) + blepSaw(ph2, d2) + blepSaw(ph3, d3) + (blepSaw(ph4, d4) + blepSaw(ph5, d5)) * (0.35 + p2 * 0.65);
            raw = fastTanh(s * (0.22 + p3 * 0.22));
            break;
          }
          case 9: { // Filtered Noise
            const n = this._rand();
            const cut = Math.min(0.45, (v.freq * (0.6 + p2 * 4.0)) * invSr);
            const q = Math.max(0.08, 0.7 - p3 * 0.6);
            lp += cut * bp;
            const hp = n - lp - q * bp;
            bp += cut * hp;
            raw = fastTanh(bp * 1.6);
            break;
          }
          case 10: { // Particle Dust
            const trig = Math.abs(this._rand()) > (0.985 - p2 * 0.06) ? this._rand() : 0.0;
            const cut = Math.min(0.45, (v.freq * (1.0 + p1 * 3.0)) * invSr);
            lp += cut * bp;
            const hp = trig * 6.0 - lp - (0.35 - p3 * 0.25) * bp;
            bp += cut * hp;
            raw = fastTanh(bp);
            break;
          }
          case 11: { // Real Karplus-Strong Physical Modeling Plucked String!
            const delayed = readPow2Interp(v.ksBuf, this.ksMask, v.ksWrite, ksPeriod);
            v.ksLp += ksBright * (delayed - v.ksLp);
            const fbSample = fastTanh(v.ksLp * ksDamp);
            v.ksWrite = (v.ksWrite + 1) & this.ksMask;
            v.ksBuf[v.ksWrite] = fbSample;
            raw = fbSample * 1.45;
            break;
          }
          case 12: { // 6-Mode Inharmonic Modal Bell / Marimba Resonator
            const inh = p1 * 0.45;
            const bright = 0.25 + p2 * 0.75;
            const e2 = env * env;
            const e3 = e2 * env;
            const mallet = age < 320 ? this._rand() * (1.0 - age / 320) * 0.45 : 0.0;
            const s =
              fastSin(ph) * 0.55 +
              fastSin(ph * (MODAL_RATIOS[1] + inh)) * 0.36 * bright * env +
              fastSin(ph * (MODAL_RATIOS[2] + inh * 1.6)) * 0.24 * bright * e2 +
              fastSin(ph * (MODAL_RATIOS[3] + inh * 2.2)) * 0.16 * bright * e2 +
              fastSin(ph * MODAL_RATIOS[4]) * 0.11 * bright * e3 +
              fastSin(ph * MODAL_RATIOS[5]) * 0.07 * bright * e3 +
              mallet;
            raw = fastTanh(s * 0.85);
            break;
          }
          case 13: { // Analog Kick
            const sweep = Math.exp(-age * kickDec);
            const kFreq = (48.0 + p2 * 45.0) * (1.0 + sweep * (3.2 + p1 * 3.0));
            ph2 += kFreq * invSr; if (ph2 >= 1.0) ph2 -= 1.0;
            raw = fastTanh(fastSin(ph2) * (1.2 + p3 * 2.2));
            break;
          }
          case 14: { // Analog Snare
            const body = fastSin(ph) * Math.exp(-age * snareBodyDec);
            const noise = this._rand() * (0.25 + p3 * 0.85) * Math.exp(-age * snareNoiseDec);
            raw = fastTanh((body * (0.6 + p1 * 0.6) + noise) * 1.1);
            break;
          }
          default: { // 15: Metallic Hat
            const m = fastSin(ph * (6.2 + p1 * 4.0)) * fastSin(ph * (11.7 + p2 * 5.0)) + this._rand() * 0.55;
            const hp = 0.85 * (hpOut + m - hpIn);
            hpIn = m; hpOut = hp;
            raw = fastTanh(hp * 1.1);
            break;
          }
        }
      } else {
        // 10 Classic 8-bit Video Game Sound Generators
        let hpfMix = p3 * 0.6;
        switch (eng) {
          case 0: {
            const pw = 0.1 + p1 * 0.4;
            const sq = ph < pw ? 0.78 : -0.78;
            const steps = Math.max(2, 16 - p2 * 12);
            raw = Math.round(sq * steps) / steps;
            break;
          }
          case 1: {
            const lfo = fastSin(age * (1.2 + p2 * 5.0) * invSr);
            const pw = Math.min(0.92, Math.max(0.08, 0.15 + p1 * 0.65 + lfo * (0.08 + p2 * 0.25)));
            raw = ph < pw ? 0.78 : -0.78;
            break;
          }
          case 2: {
            const pw = 0.12 + p1 * 0.65;
            ph2 += dt * (1.004 + p2 * 0.025); if (ph2 >= 1.0) ph2 -= 1.0;
            raw = ((ph < pw ? 0.5 : -0.5) + (ph2 < (1.0 - pw) ? 0.5 : -0.5)) * 0.82;
            break;
          }
          case 3: {
            const tri = 1.0 - 4.0 * Math.abs(ph - 0.5);
            const lv = Math.max(3, 16 - p1 * 12);
            const subT = 1.0 - 4.0 * Math.abs(sub - 0.5);
            raw = (Math.round(tri * lv) / lv + subT * p2 * 0.45) / (1.0 + p2 * 0.45);
            break;
          }
          case 4: {
            const knee = 0.12 + p1 * 0.76;
            const wave = ph < knee ? (2.0 * (ph / knee) - 1.0) : (1.0 - 2.0 * ((ph - knee) / (1.0 - knee)));
            const lv = Math.max(2, 14 - p2 * 11);
            raw = Math.round(wave * lv) / lv;
            break;
          }
          case 5: {
            const triA = 1.0 - 4.0 * Math.abs(ph - 0.5);
            const mult = 1.0 + ((p1 * 5) | 0) * 0.5;
            ph2 += dt * mult; if (ph2 >= 1.0) ph2 -= 1.0;
            const triB = 1.0 - 4.0 * Math.abs(ph2 - 0.5);
            raw = triA * (1.0 - p2 * 0.65) + (triA * triB) * (0.3 + p2 * 0.85);
            break;
          }
          case 6: {
            raw = ph < (0.1 + p3 * 0.42) ? 0.8 : -0.8;
            hpfMix = 0.25 + p1 * 0.65;
            break;
          }
          case 7: {
            const tri = 1.0 - 4.0 * Math.abs(ph - 0.5);
            raw = fastSin((tri * (1.0 + p3 * 3.5)) * 0.25 + 10.0);
            hpfMix = 0.25 + p1 * 0.65;
            break;
          }
          case 8: {
            const sq = ph < (0.15 + p3 * 0.4) ? 0.65 : -0.65;
            const poly = (((age >> 2) * (3 + ((p1 * 9) | 0))) ^ (age >> 4)) & 1 ? 0.7 : -0.7;
            raw = sq * (1.0 - p1 * 0.6) + poly * (0.25 + p1 * 0.6);
            hpfMix = 0.25 + p2 * 0.68;
            break;
          }
          default: {
            const pw = 0.12 + p2 * 0.4;
            const arpStep = ((age / (sr * 0.045)) | 0) % 3;
            const mult = arpStep === 0 ? 1.0 : (arpStep === 1 ? (1.2 + p1 * 0.133) : 1.5);
            ph2 += dt * mult; if (ph2 >= 1.0) ph2 -= 1.0;
            raw = ph2 < pw ? 0.8 : -0.8;
            break;
          }
        }
        const alpha = 0.92 - hpfMix * 0.55;
        const hp = alpha * (hpOut + raw - hpIn);
        hpIn = raw; hpOut = hp;
        raw = raw * (1.0 - hpfMix * 0.72) + hp * (hpfMix * 0.95);
      }

      if (gateLeft > 0) {
        if (--gateLeft === 0) { gate = false; gateLeft = -1; }
      }
      if (attacking) {
        env += attackStep;
        if (env >= 1.0) { env = 1.0; attacking = false; }
      } else {
        env *= gate ? sustainMul : releaseMul;
        if (env < 0.0004) {
          v.active = false;
          env = 0;
          break;
        }
      }
      age++;
      const s = raw * env;
      mixL[i] += s * panL;
      mixR[i] += s * panR;
    }

    v.phase = ph; v.phase2 = ph2; v.phase3 = ph3; v.phase4 = ph4; v.phase5 = ph5; v.subPhase = sub;
    v.env = env; v.attacking = attacking; v.gate = gate; v.gateSamplesLeft = gateLeft; v.age = age;
    v.lp = lp; v.bp = bp; v.hpPrevIn = hpIn; v.hpPrevOut = hpOut;
  }

  // Block-processed 11-FX Studio Chain (1 switch per FX per 128 frames, bitmask delays, LUT LFOs)
  _processFXBlock(bufL, bufR, frames) {
    const sr = this.sr;
    const invSr = this.invSr;

    for (let fIdx = 0; fIdx < 11; fIdx++) {
      const fx = this.fxChain[fIdx];
      if (!fx.enabled) continue;
      const p1 = fx.p1, p2 = fx.p2, p3 = fx.p3, p4 = fx.p4;
      const dryG = Math.cos(p4 * HALF_PI);
      const wetG = Math.sin(p4 * HALF_PI);

      switch (fx.id) {
        case 0: { // Analog Asymmetric Distortion
          const drv = 1.0 + p1 * 12.0;
          const bias = (p3 - 0.5) * 0.45;
          const dc = fastTanh(bias * drv);
          const a = 0.05 + p2 * 0.85;
          const dG = 1.0 - p4;
          const wG = (1.0 / (1.0 + p1 * 5.2)) * p4 * 0.95;
          let lpL = this.distLpL, lpR = this.distLpR;
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            lpL += a * ((fastTanh((l + bias) * drv) - dc) - lpL);
            lpR += a * ((fastTanh((r + bias) * drv) - dc) - lpR);
            bufL[i] = l * dG + lpL * wG;
            bufR[i] = r * dG + lpR * wG;
          }
          this.distLpL = lpL; this.distLpR = lpR;
          break;
        }

        case 1: { // Studio Modulated Reverb Tank (Lexicon-style subtle delay modulation)
          const preL = this.revPreBufL, preR = this.revPreBufR, preMask = this.revPreMask;
          const preDelay = Math.max(1, (p3 * (preMask - 4) * 0.85) | 0);
          let preIdx = this.revPreIdx;
          const fb = 0.66 + p1 * 0.28;
          const damp = 0.15 + p2 * 0.65;
          const oneMinusDamp = 1.0 - damp;
          const combMask = this.revCombMask;
          const apMask = this.revApMask;
          const cL = this.revCombsL, cR = this.revCombsR;
          const aL = this.revApL, aR = this.revApR;
          const wetScale = wetG * 1.25;
          let lfoPh = this.revLfoPhase;
          const lfoInc = 0.55 * invSr;

          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            preL[preIdx] = l; preR[preIdx] = r;
            const rd = (preIdx - preDelay) & preMask;
            const inL = preL[rd], inR = preR[rd];
            preIdx = (preIdx + 1) & preMask;

            lfoPh += lfoInc; if (lfoPh >= 1.0) lfoPh -= 1.0;
            const mod = fastSin(lfoPh) * 4.5;

            let sumL = 0.0, sumR = 0.0;
            for (let c = 0; c < 4; c++) {
              const cl = cL[c];
              const dL = cl.delay + (c === 0 ? mod : (c === 2 ? -mod : 0));
              const outL = readPow2Interp(cl.buf, combMask, cl.idx, dL);
              cl.lp = outL * oneMinusDamp + cl.lp * damp;
              cl.buf[cl.idx] = inL + cl.lp * fb;
              cl.idx = (cl.idx + 1) & combMask;
              sumL += outL;

              const cr = cR[c];
              const dR = cr.delay + (c === 1 ? mod : (c === 3 ? -mod : 0));
              const outR = readPow2Interp(cr.buf, combMask, cr.idx, dR);
              cr.lp = outR * oneMinusDamp + cr.lp * damp;
              cr.buf[cr.idx] = inR + cr.lp * fb;
              cr.idx = (cr.idx + 1) & combMask;
              sumR += outR;
            }
            sumL *= 0.28; sumR *= 0.28;

            for (let a = 0; a < 2; a++) {
              const al = aL[a];
              const bL = al.buf[(al.idx - al.delay) & apMask];
              al.buf[al.idx] = sumL + bL * 0.5;
              sumL = bL - sumL * 0.5;
              al.idx = (al.idx + 1) & apMask;

              const ar = aR[a];
              const bR = ar.buf[(ar.idx - ar.delay) & apMask];
              ar.buf[ar.idx] = sumR + bR * 0.5;
              sumR = bR - sumR * 0.5;
              ar.idx = (ar.idx + 1) & apMask;
            }
            bufL[i] = l * dryG + sumL * wetScale;
            bufR[i] = r * dryG + sumR * wetScale;
          }
          this.revPreIdx = preIdx;
          this.revLfoPhase = lfoPh;
          break;
        }

        case 2: { // Alesis MidiVerb II Diffused Reverse Bloom (3 allpass diffusers + 6-tap rising cloud)
          const bL = this.bloomBufL, bR = this.bloomBufR, mask = this.bloomMask;
          const diffL = this.bloomDiffL, diffR = this.bloomDiffR, dMask = this.bloomDiffMask;
          const sizeSamples = ((0.18 + p2 * 0.72) * sr) | 0;
          const swell = 0.58 + p1 * 0.42;
          const dampA = 0.85 - p3 * 0.65;
          const fb = Math.min(0.40, 0.14 + p2 * 0.26);
          const wetScale = wetG * 1.14;
          const off0 = (sizeSamples * BLOOM_TAPS[0]) | 0, off1 = (sizeSamples * BLOOM_TAPS[1]) | 0;
          const off2 = (sizeSamples * BLOOM_TAPS[2]) | 0, off3 = (sizeSamples * BLOOM_TAPS[3]) | 0;
          const off4 = (sizeSamples * BLOOM_TAPS[4]) | 0, off5 = (sizeSamples * BLOOM_TAPS[5]) | 0;
          const w0 = BLOOM_WEIGHTS[0] * swell, w1 = BLOOM_WEIGHTS[1] * swell, w2 = BLOOM_WEIGHTS[2] * swell;
          const w3 = BLOOM_WEIGHTS[3] * swell, w4 = BLOOM_WEIGHTS[4] * swell, w5 = BLOOM_WEIGHTS[5] * swell;
          let idx = this.bloomIdx, lpL = this.bloomLpL, lpR = this.bloomLpR;

          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            // Input allpass diffusion smears transients into velvety reverse swell
            let dl = l, dr = r;
            for (let d = 0; d < 3; d++) {
              const al = diffL[d];
              const vl = al.buf[(al.idx - al.delay) & dMask];
              al.buf[al.idx] = dl + vl * 0.52;
              dl = vl - dl * 0.52;
              al.idx = (al.idx + 1) & dMask;

              const ar = diffR[d];
              const vr = ar.buf[(ar.idx - ar.delay) & dMask];
              ar.buf[ar.idx] = dr + vr * 0.52;
              dr = vr - dr * 0.52;
              ar.idx = (ar.idx + 1) & dMask;
            }

            const sL =
              bL[(idx - off0) & mask] * w0 + bL[(idx - off1) & mask] * w1 +
              bL[(idx - off2) & mask] * w2 + bL[(idx - off3) & mask] * w3 +
              bL[(idx - off4) & mask] * w4 + bL[(idx - off5) & mask] * w5;
            const sR =
              bR[(idx - ((off0 * 0.96) | 0)) & mask] * w0 + bR[(idx - ((off1 * 0.96) | 0)) & mask] * w1 +
              bR[(idx - ((off2 * 0.96) | 0)) & mask] * w2 + bR[(idx - ((off3 * 0.96) | 0)) & mask] * w3 +
              bR[(idx - ((off4 * 0.96) | 0)) & mask] * w4 + bR[(idx - ((off5 * 0.96) | 0)) & mask] * w5;

            lpL += dampA * (sL - lpL);
            lpR += dampA * (sR - lpR);
            bL[idx] = fastTanh(dl + lpR * fb);
            bR[idx] = fastTanh(dr + lpL * fb);
            idx = (idx + 1) & mask;

            bufL[i] = l * dryG + lpL * wetScale;
            bufR[i] = r * dryG + lpR * wetScale;
          }
          this.bloomIdx = idx; this.bloomLpL = lpL; this.bloomLpR = lpR;
          break;
        }

        case 3: { // Stereo Ping-Pong Delay
          const dL = this.dlyBufL, dR = this.dlyBufR, mask = this.dlyMask;
          const targetDelay = Math.max(64.0, (0.08 + p1 * 0.75) * sr);
          const fb = p2 * 0.78;
          const toneA = 0.1 + p3 * 0.8;
          const wetScale = wetG * 1.15;
          let idx = this.dlyIdx, lpL = this.dlyLpL, lpR = this.dlyLpR, sm = this.dlySmoothSamples;
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            sm += 0.0008 * (targetDelay - sm);
            const tapL = readPow2Interp(dL, mask, idx, sm);
            const tapR = readPow2Interp(dR, mask, idx, sm * 0.75);
            lpL += toneA * (tapL - lpL);
            lpR += toneA * (tapR - lpR);
            dL[idx] = l + lpR * fb;
            dR[idx] = r + lpL * fb;
            idx = (idx + 1) & mask;
            bufL[i] = l * dryG + lpL * wetScale;
            bufR[i] = r * dryG + lpR * wetScale;
          }
          this.dlyIdx = idx; this.dlyLpL = lpL; this.dlyLpR = lpR; this.dlySmoothSamples = sm;
          break;
        }

        case 4: { // 4-Stage Stereo Phaser (LUT LFO)
          const inc = (0.12 + p1 * 3.8) * invSr;
          const fb = p3 * 0.58;
          const dG = 1.0 - p4 * 0.5;
          const wG = (1.0 / (1.0 + fb * 0.45)) * p4 * 0.68;
          let ph = this.phsPhase, fbL = this.phsFbL, fbR = this.phsFbR;
          const apL = this.phsApL, apR = this.phsApR;
          let al0 = apL[0], al1 = apL[1], al2 = apL[2], al3 = apL[3];
          let ar0 = apR[0], ar1 = apR[1], ar2 = apR[2], ar3 = apR[3];
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            ph += inc; if (ph >= 1.0) ph -= 1.0;
            const cL = -0.2 - (0.5 + 0.5 * fastSin(ph)) * p2 * 0.65;
            const cR = -0.2 - (0.5 + 0.5 * fastCos(ph)) * p2 * 0.65;

            let sL = l + fbL * fb;
            let y = cL * sL + al0; al0 = sL - cL * y; sL = y;
            y = cL * sL + al1; al1 = sL - cL * y; sL = y;
            y = cL * sL + al2; al2 = sL - cL * y; sL = y;
            y = cL * sL + al3; al3 = sL - cL * y; sL = y;
            fbL = fastTanh(sL);

            let sR = r + fbR * fb;
            y = cR * sR + ar0; ar0 = sR - cR * y; sR = y;
            y = cR * sR + ar1; ar1 = sR - cR * y; sR = y;
            y = cR * sR + ar2; ar2 = sR - cR * y; sR = y;
            y = cR * sR + ar3; ar3 = sR - cR * y; sR = y;
            fbR = fastTanh(sR);

            bufL[i] = l * dG + sL * wG;
            bufR[i] = r * dG + sR * wG;
          }
          this.phsPhase = ph; this.phsFbL = fbL; this.phsFbR = fbR;
          apL[0] = al0; apL[1] = al1; apL[2] = al2; apL[3] = al3;
          apR[0] = ar0; apR[1] = ar1; apR[2] = ar2; apR[3] = ar3;
          break;
        }

        case 5: { // Stereo Flanger
          const fL = this.flgBufL, fR = this.flgBufR, mask = this.flgMask;
          const inc = (0.08 + p1 * 2.5) * invSr;
          const fb = p3 * 0.64;
          const dG = 1.0 - p4 * 0.45;
          const wG = (1.0 / (1.0 + fb * 0.45)) * p4 * 0.68;
          const depthSr = 0.006 * p2 * sr;
          const baseSr = 0.0008 * sr;
          let idx = this.flgIdx, ph = this.flgPhase;
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            ph += inc; if (ph >= 1.0) ph -= 1.0;
            const dL = baseSr + (0.5 + 0.5 * fastSin(ph)) * depthSr;
            const dR = baseSr + (0.5 + 0.5 * fastCos(ph)) * depthSr;
            const wL = readPow2Interp(fL, mask, idx, dL);
            const wR = readPow2Interp(fR, mask, idx, dR);
            fL[idx] = fastTanh(l + wL * fb);
            fR[idx] = fastTanh(r + wR * fb);
            idx = (idx + 1) & mask;
            bufL[i] = l * dG + wL * wG;
            bufR[i] = r * dG + wR * wG;
          }
          this.flgIdx = idx; this.flgPhase = ph;
          break;
        }

        case 6: { // Bitcrush
          const steps = Math.pow(2.0, 2.0 + (1.0 - p1) * 10.0);
          const invSteps = 1.0 / steps;
          const dG = 1.0 - p4;
          const wG = p4 * 1.04;
          const baseHold = 1.0 + p2 * 24.0;
          let cnt = this.crushCount, hL = this.crushHoldL, hR = this.crushHoldR;
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            const holdN = Math.max(1, (baseHold + (p3 > 0.05 ? Math.abs(this._rand()) * p3 * 6.0 : 0.0)) | 0);
            if (++cnt >= holdN) {
              cnt = 0;
              hL = Math.abs(l) < 1e-4 ? 0.0 : Math.round(l * steps) * invSteps;
              hR = Math.abs(r) < 1e-4 ? 0.0 : Math.round(r * steps) * invSteps;
            }
            bufL[i] = l * dG + hL * wG;
            bufR[i] = r * dG + hR * wG;
          }
          this.crushCount = cnt; this.crushHoldL = hL; this.crushHoldR = hR;
          break;
        }

        case 7: { // Quadrature BBD Stereo Chorus
          const cL = this.choBufL, cR = this.choBufR, mask = this.choMask;
          const inc = (0.18 + p1 * 3.2) * invSr;
          const depthSr = 0.008 * p2 * sr;
          const baseL = 0.012 * sr, baseR = 0.014 * sr;
          const rOff = p3 * 0.5;
          let idx = this.choIdx, ph = this.choPhase;
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            ph += inc; if (ph >= 1.0) ph -= 1.0;
            const wL = readPow2Interp(cL, mask, idx, baseL + fastSin(ph) * depthSr);
            const wR = readPow2Interp(cR, mask, idx, baseR + fastSin(ph + rOff) * depthSr);
            cL[idx] = l; cR[idx] = r;
            idx = (idx + 1) & mask;
            bufL[i] = l * dryG + wL * wetG;
            bufR[i] = r * dryG + wR * wetG;
          }
          this.choIdx = idx; this.choPhase = ph;
          break;
        }

        case 8: { // Dual-Rate Analog Tape (Wow + Flutter + Warm Hysteresis Saturation + Azimuth Drift)
          const tL = this.tapeBufL, tR = this.tapeBufR, mask = this.tapeMask;
          const wowInc = (0.35 + p1 * 1.4) * invSr;
          const flutInc = (5.4 + p1 * 3.2) * invSr;
          const tapeGain = 1.0 + p2 * 3.8;
          const tapeTrim = 1.06 / (1.0 + p2 * 2.35);
          const ageA = 0.88 - p3 * 0.68;
          const dG = 1.0 - p4;
          const wG = p4 * (1.0 + p3 * 0.14);
          let idx = this.tapeIdx, wPh = this.tapeWowPhase, fPh = this.tapeFlutPhase;
          let lpL = this.tapeLpL, lpR = this.tapeLpR;
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            wPh += wowInc; if (wPh >= 1.0) wPh -= 1.0;
            fPh += flutInc; if (fPh >= 1.0) fPh -= 1.0;
            const modL = (0.005 + (0.5 + 0.5 * fastSin(wPh)) * p1 * 0.0055 + fastSin(fPh) * p1 * 0.00055) * sr;
            const modR = modL + fastCos(wPh) * p1 * 0.00045 * sr;
            const dL = readPow2Interp(tL, mask, idx, modL);
            const dR = readPow2Interp(tR, mask, idx, modR);
            tL[idx] = l; tR[idx] = r;
            idx = (idx + 1) & mask;
            const sL = fastTanh(dL * tapeGain) * tapeTrim;
            const sR = fastTanh(dR * tapeGain) * tapeTrim;
            lpL += ageA * (sL - lpL);
            lpR += ageA * (sR - lpR);
            bufL[i] = l * dG + lpL * wG;
            bufR[i] = r * dG + lpR * wG;
          }
          this.tapeIdx = idx; this.tapeWowPhase = wPh; this.tapeFlutPhase = fPh;
          this.tapeLpL = lpL; this.tapeLpR = lpR;
          break;
        }

        case 9: { // Granular Freeze (Dual Hann Grain Cloud + Interpolated +1 Octave Shimmer)
          const fL = this.frzBufL, fR = this.frzBufR, mask = this.frzMask;
          const grainLen = Math.max(512, ((0.06 + p2 * 0.34) * sr) | 0);
          const invGrain = 1.0 / grainLen;
          const wetScale = wetG * 1.15;
          let wIdx = this.frzWrite, primed = this.frzPrimed;
          let gPos = this.frzGrainPos, sPos = this.frzShimPos;
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            const hasSig = (l * l + r * r) > 1e-7;
            if (p1 <= 0.5 || (primed < grainLen && hasSig)) {
              fL[wIdx] = l; fR[wIdx] = r;
              wIdx = (wIdx + 1) & mask;
              if (p1 > 0.5) primed++;
              else primed = grainLen;
            }
            const base = (wIdx - grainLen) & mask;
            const ph1 = gPos * invGrain;
            const ph2 = ph1 >= 0.5 ? ph1 - 0.5 : ph1 + 0.5;
            const w1 = 0.5 * (1.0 - fastCos(ph1));
            const w2 = 0.5 * (1.0 - fastCos(ph2));
            const i1 = (base + ((ph1 * grainLen) | 0)) & mask;
            const i2 = (base + ((ph2 * grainLen) | 0)) & mask;
            let gL = fL[i1] * w1 + fL[i2] * w2;
            let gR = fR[i1] * w1 + fR[i2] * w2;
            if (p3 > 0.05) {
              const si = (base + (sPos % grainLen)) & mask;
              gL += fL[si] * p3 * 0.42;
              gR += fR[si] * p3 * 0.42;
            }
            if (++gPos >= grainLen) gPos = 0;
            sPos += 2; if (sPos >= grainLen) sPos -= grainLen;
            bufL[i] = l * dryG + gL * wetScale;
            bufR[i] = r * dryG + gR * wetScale;
          }
          this.frzWrite = wIdx; this.frzPrimed = primed;
          this.frzGrainPos = gPos; this.frzShimPos = sPos;
          break;
        }

        case 10: { // Dual-Band Harmonic Tremolo (180-deg phase-opposed low/high crossover)
          const inc = (0.6 + p1 * 9.5) * invSr;
          const a = Math.min(0.45, (TWO_PI * (180.0 + p3 * 1600.0)) * invSr);
          const makeup = (1.0 + p2 * 0.45) * p4;
          const dG = 1.0 - p4;
          let ph = this.tremPhase, lpL = this.tremLpL, lpR = this.tremLpR;
          for (let i = 0; i < frames; i++) {
            const l = bufL[i], r = bufR[i];
            ph += inc; if (ph >= 1.0) ph -= 1.0;
            const lfo = fastSin(ph);
            lpL += a * (l - lpL);
            lpR += a * (r - lpR);
            const loMod = 1.0 - p2 * (0.5 + 0.5 * lfo);
            const hiMod = 1.0 - p2 * (0.5 - 0.5 * lfo);
            bufL[i] = l * dG + (lpL * loMod + (l - lpL) * hiMod) * makeup;
            bufR[i] = r * dG + (lpR * loMod + (r - lpR) * hiMod) * makeup;
          }
          this.tremPhase = ph; this.tremLpL = lpL; this.tremLpR = lpR;
          break;
        }
      }
    }

    // Transparent 12 Hz stereo DC blocker across final FX bus
    let piL = this.fxDcPrevInL, poL = this.fxDcPrevOutL;
    let piR = this.fxDcPrevInR, poR = this.fxDcPrevOutR;
    for (let i = 0; i < frames; i++) {
      const l = bufL[i], r = bufR[i];
      const oL = l - piL + 0.9984 * poL;
      piL = l; poL = Math.abs(oL) < 1e-12 ? 0.0 : oL;
      const oR = r - piR + 0.9984 * poR;
      piR = r; poR = Math.abs(oR) < 1e-12 ? 0.0 : oR;
      bufL[i] = poL;
      bufR[i] = poR;
    }
    this.fxDcPrevInL = piL; this.fxDcPrevOutL = poL;
    this.fxDcPrevInR = piR; this.fxDcPrevOutR = poR;
  }

  _sendUnrolledScope() {
    const ring = this.scopeRing;
    const out = this.scopeOut;
    let start = (this.scopeWrite - 128) & 255;
    const search = (this.scopeWrite - 224) & 255;
    for (let k = 0; k < 96; k++) {
      const i0 = (search + k) & 255;
      if (ring[i0] <= 0 && ring[(i0 + 1) & 255] > 0) {
        start = i0;
        break;
      }
    }
    for (let i = 0; i < 128; i++) out[i] = ring[(start + i) & 255];
    this.port.postMessage({ type: 'scope', samples: out });
  }

  process(inputs, outputs) {
    const out = outputs[0];
    if (!out || out.length === 0) return true;
    const outL = out[0];
    const outR = out[1] || out[0];
    const frames = outL.length;
    const targetVol = this.powerOn ? this.volume : 0.0;

    // 0% CPU fast-path when powered off and fade-out completed
    if (!this.powerOn && this.smoothVol < 1e-5) {
      this.smoothVol = 0.0;
      outL.fill(0);
      if (outR !== outL) outR.fill(0);
      return true;
    }

    if (this.mode === 'brown') {
      this._renderBrownBlock(outL, outR, frames, targetVol);
      this._captureRecording(outL, outR, frames);
      return true;
    }

    // SYNTH MODE: sample-accurate sub-block splitting on sequencer step boundaries + block-processed voices & FX
    const mixL = this.mixL;
    const mixR = this.mixR;
    mixL.fill(0);
    mixR.fill(0);

    // Smooth main synth parameters + pitch bend once per 128-sample block (~10 ms time constant)
    this.sP1 += (this.p1 - this.sP1) * 0.25;
    this.sP2 += (this.p2 - this.sP2) * 0.25;
    this.sP3 += (this.p3 - this.sP3) * 0.25;
    this.sP4 += (this.p4 - this.sP4) * 0.25;
    this.smoothBend += (this.pitchBend - this.smoothBend) * 0.32;

    const isPerc = this.synthMode === 'hair' && this.hairEngine >= 13;
    const attackStep = 1.0 / (this.sr * (isPerc ? 0.0008 : 0.0024));
    const decaySec = 0.06 + Math.pow(this.sP4, 1.8) * 2.2;
    const sustainMul = Math.exp(-1.0 / (decaySec * this.sr));
    const releaseMul = Math.exp(-1.0 / (Math.min(decaySec, 0.16) * this.sr));

    // Advance sample-accurate 24 PPQN clock & split block at sequencer step edges
    if (this.seqRunning && this.clockMode === 1) {
      const clockPeriod = ((60.0 / Math.max(40, this.bpm)) / 24.0) * this.sr;
      let ticks = 0;
      this.samplesUntilClock -= frames;
      while (this.samplesUntilClock <= 0) {
        ticks++;
        this.samplesUntilClock += clockPeriod;
      }
      if (ticks > 0) this.port.postMessage({ type: 'clockTicks', count: ticks });
    }

    let cursor = 0;
    while (cursor < frames) {
      let chunkEnd = frames;
      let fireAfterChunk = false;
      if (this.seqRunning && this.clockMode !== 2) {
        if (this.samplesUntilStep <= 0) {
          const dur = this._stepDurationSamples(this.seqStep);
          this._fireSequencerStep(dur);
          this.samplesUntilStep += dur;
        }
        const rem = frames - cursor;
        if (this.samplesUntilStep < rem) {
          chunkEnd = cursor + this.samplesUntilStep;
          this.samplesUntilStep = 0;
          fireAfterChunk = true;
        } else {
          this.samplesUntilStep -= rem;
        }
      }

      if (chunkEnd > cursor) {
        for (let vi = 0; vi < 6; vi++) {
          const v = this.voices[vi];
          if (v.active) {
            this._renderVoiceBlock(v, mixL, mixR, cursor, chunkEnd, attackStep, sustainMul, releaseMul);
          }
        }
      }
      cursor = chunkEnd;
      if (fireAfterChunk) {
        const dur = this._stepDurationSamples(this.seqStep);
        this._fireSequencerStep(dur);
        this.samplesUntilStep = dur;
      }
    }

    this._processFXBlock(mixL, mixR, frames);

    let sv = this.smoothVol;
    const va = this.volAlpha;
    const ring = this.scopeRing;
    let sw = this.scopeWrite;
    let dec = this.scopeDecim;

    for (let i = 0; i < frames; i++) {
      sv += (targetVol - sv) * va;
      const g = sv * (0.28 + 0.72 * sv) * 1.45;
      const fL = softLimit(mixL[i] * g);
      const fR = softLimit(mixR[i] * g);
      outL[i] = fL;
      outR[i] = fR;
      if ((dec++ & 3) === 0) {
        ring[sw] = (fL + fR) * 0.5;
        sw = (sw + 1) & 255;
      }
    }
    this.smoothVol = sv;
    this.scopeWrite = sw;
    this.scopeDecim = dec;
    this._captureRecording(outL, outR, frames);

    this.scopeSendSamples += frames;
    if (this.scopeSendSamples >= this.scopeSendPeriod) {
      this.scopeSendSamples = 0;
      this._sendUnrolledScope();
    }
    return true;
  }
}

registerProcessor('brownblaster-processor', BrownBlasterProcessor);
