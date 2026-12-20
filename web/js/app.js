import {
  BAND_LABELS,
  PATTERN_CATEGORIES,
  ARP_MODES,
  PATTERNS
} from './data.js';
import { BrownBlasterAudioEngine } from './audio-engine.js';

const engine = new BrownBlasterAudioEngine();

// DOM references
const appEl = document.getElementById('app');
const wordmarkEl = document.getElementById('wordmark');
const grilleBtn = document.getElementById('grille-btn');
const grilleCanvas = document.getElementById('grille-canvas');
const resetBtn = document.getElementById('reset-btn');
const themeBtn = document.getElementById('theme-btn');
const modeToggleBtn = document.getElementById('mode-toggle-btn');

const brownDeck = document.getElementById('brown-deck');
const synthDeck = document.getElementById('synth-deck');
const eqBay = document.getElementById('eq-bay');
const spectrumCanvas = document.getElementById('spectrum-canvas');
const faderBank = document.getElementById('fader-bank');
const volumeKnob = document.getElementById('volume-knob');
const volumeTicks = document.getElementById('volume-ticks');
const timerSegSvg = document.getElementById('timer-seg-svg');
const timerButtons = document.getElementById('timer-buttons');

const synthScopeCanvas = document.getElementById('synth-scope-canvas');
const synthEngineBadge = document.getElementById('synth-engine-badge');
const synthEngineName = document.getElementById('synth-engine-name');
const synthSegSvg = document.getElementById('synth-seg-svg');
const synthLcdUnit = document.getElementById('synth-lcd-unit');
const synthBpmDrag = document.getElementById('synth-bpm-drag');
const bpmDownBtn = document.getElementById('bpm-down');
const bpmUpBtn = document.getElementById('bpm-up');
const synthVolumeKnob = document.getElementById('synth-volume-knob');
const synthKnobRow = document.getElementById('synth-knob-row');
const seqBtn = document.getElementById('seq-btn');
const rndBtn = document.getElementById('rnd-btn');
const hairBtn = document.getElementById('hair-btn');
const eightbitBtn = document.getElementById('eightbit-btn');
const fxOutBtn = document.getElementById('fx-out-btn');
const exitSynthBtn = document.getElementById('exit-synth-btn');
const catTabs = document.getElementById('cat-tabs');
const patternSelect = document.getElementById('pattern-select');
const patPrevBtn = document.getElementById('pat-prev');
const patNextBtn = document.getElementById('pat-next');
const arpBtn = document.getElementById('arp-btn');
const arpModeLabel = document.getElementById('arp-mode-label');
const arpHoldBtn = document.getElementById('arp-hold-btn');
const arpClrBtn = document.getElementById('arp-clr-btn');
const pianoWrap = document.getElementById('piano-wrap');

const fxDialog = document.getElementById('fx-dialog');
const fxList = document.getElementById('fx-list');
const midiConnectBtn = document.getElementById('midi-connect-btn');
const midiStatus = document.getElementById('midi-status');
const midiOutSelect = document.getElementById('midi-out-select');
const midiOutToggle = document.getElementById('midi-out-toggle');
const clockSeg = document.getElementById('clock-seg');

let spectrumVisible = false;
let selectedCategory = 0;
let temporaryLcdOverride = null; // { text, unit, until }
const faderInputs = [];
const synthKnobEls = [];

// ---------- 1. Dark Mode Toggle (modern-web-guidance) ----------
const colorSchemeMeta = document.querySelector('meta[name="color-scheme"]');
const darkMQ = window.matchMedia('(prefers-color-scheme: dark)');

function getCurrentScheme() {
  const stored = colorSchemeMeta.content;
  if (stored === 'light' || stored === 'dark') return stored;
  return darkMQ.matches ? 'dark' : 'light';
}

themeBtn.addEventListener('click', () => {
  const target = getCurrentScheme() === 'dark' ? 'light' : 'dark';
  const system = darkMQ.matches ? 'dark' : 'light';
  try {
    if (target !== system) {
      localStorage.setItem('color-scheme', target);
      colorSchemeMeta.content = target;
    } else {
      localStorage.removeItem('color-scheme');
      colorSchemeMeta.content = 'light dark';
    }
  } catch {
    colorSchemeMeta.content = target;
  }
  drawSpeakerGrille();
});

window.addEventListener('storage', (e) => {
  if (e.key === 'color-scheme') {
    colorSchemeMeta.content = e.newValue ?? 'light dark';
    drawSpeakerGrille();
  }
});

darkMQ.addEventListener('change', () => drawSpeakerGrille());

// ---------- 2. Safari closedby="any" Fallback (modern-web-guidance) ----------
if (!('closedBy' in HTMLDialogElement.prototype)) {
  const outside = (e, dialog) => {
    const r = dialog.getBoundingClientRect();
    return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
  };
  for (const dialog of document.querySelectorAll('dialog[closedby="any"]')) {
    let pressedOutside = false;
    dialog.addEventListener('pointerdown', (e) => { pressedOutside = outside(e, dialog); });
    dialog.addEventListener('pointerup', (e) => {
      if (pressedOutside && outside(e, dialog)) dialog.close();
    });
  }
}

// ---------- 3. Crisp SVG 7-Segment Display ----------
const SEG_MAP = {
  '0': 0b1111110, '1': 0b0110000, '2': 0b1101101, '3': 0b1111001,
  '4': 0b0110011, '5': 0b1011011, '6': 0b1011111, '7': 0b1110000,
  '8': 0b1111111, '9': 0b1111011, '-': 0b0000001, ' ': 0b0000000,
  'E': 0b1001111, 'X': 0b0110111, 't': 0b0001111, 'S': 0b1011011,
  'A': 0b1110111, 'C': 0b1001110, 'd': 0b0111101, 'F': 0b1000111,
  'H': 0b0110111, 'I': 0b0110000, 'L': 0b0001110, 'n': 0b0010101,
  'O': 0b1111110, 'P': 0b1100111, 'r': 0b0000101, 'U': 0b0111110
};

function renderSevenSeg(svgEl, text, showColon = false) {
  const chars = text.split('');
  const digitW = 28;
  const gap = 8;
  const colonW = showColon ? 12 : 0;
  const totalW = chars.length * digitW + (chars.length - 1) * gap + colonW;
  svgEl.setAttribute('viewBox', `0 0 ${Math.max(120, totalW + 12)} 46`);

  let x = (Math.max(120, totalW + 12) - totalW) * 0.5;
  let markup = '';

  const segPolys = (ox) => [
    // a (top), b (top-right), c (bot-right), d (bot), e (bot-left), f (top-left), g (mid)
    `${ox + 4},4 ${ox + 22},4 ${ox + 19},8 ${ox + 7},8`,
    `${ox + 23},5 ${ox + 25},8 ${ox + 24},21 ${ox + 21},22 ${ox + 19},19 ${ox + 20},8`,
    `${ox + 21},24 ${ox + 24},25 ${ox + 23},38 ${ox + 21},41 ${ox + 18},38 ${ox + 19},26`,
    `${ox + 4},42 ${ox + 20},42 ${ox + 17},38 ${ox + 7},38`,
    `${ox + 3},25 ${ox + 6},24 ${ox + 5},37 ${ox + 2},40 ${ox + 1},37 ${ox + 2},26`,
    `${ox + 4},5 ${ox + 7},8 ${ox + 6},20 ${ox + 3},22 ${ox + 1},19 ${ox + 2},8`,
    `${ox + 5},23 ${ox + 8},21 ${ox + 18},21 ${ox + 21},23 ${ox + 18},25 ${ox + 8},25`
  ];

  chars.forEach((ch, idx) => {
    if (showColon && idx === 2) {
      markup += `<circle cx="${x + 4}" cy="15" r="2.4" class="seg-on"/>`;
      markup += `<circle cx="${x + 4}" cy="31" r="2.4" class="seg-on"/>`;
      x += colonW;
    }
    const mask = SEG_MAP[ch] ?? 0;
    const polys = segPolys(x);
    for (let s = 0; s < 7; s++) {
      const bit = (mask >> (6 - s)) & 1;
      markup += `<polygon points="${polys[s]}" class="${bit ? 'seg-on' : 'seg-off'}"/>`;
    }
    x += digitW + gap;
  });

  svgEl.innerHTML = markup;
}

// ---------- 4. Speaker Grille Perforations ----------
function drawSpeakerGrille() {
  const ctx = grilleCanvas.getContext('2d');
  const w = grilleCanvas.width;
  const h = grilleCanvas.height;
  ctx.clearRect(0, 0, w, h);

  const isDark = getCurrentScheme() === 'dark';
  const holeColor = isDark ? 'rgba(7,8,10,0.94)' : 'rgba(39,38,36,0.82)';
  const rimColor = isDark ? 'rgba(255,255,255,0.08)' : 'rgba(255,255,255,0.72)';

  const spacing = 8;
  const radius = 1.65;
  for (let y = 6; y <= h - 6; y += spacing) {
    for (let x = 8; x <= w - 8; x += spacing) {
      ctx.fillStyle = rimColor;
      ctx.beginPath();
      ctx.arc(x + 0.5, y + 0.8, radius, 0, Math.PI * 2);
      ctx.fill();

      ctx.fillStyle = holeColor;
      ctx.beginPath();
      ctx.arc(x, y, radius, 0, Math.PI * 2);
      ctx.fill();
    }
  }
}

grilleBtn.addEventListener('click', () => {
  if (engine.mode === 'synth') {
    engine.setMode('brown');
    return;
  }
  spectrumVisible = !spectrumVisible;
  eqBay.classList.toggle('spectrum-mode', spectrumVisible);
  grilleBtn.classList.toggle('active', spectrumVisible);
});

// ---------- 5. 12-Band EQ Faders (Native <input type="range">) ----------
function buildFaders() {
  faderBank.innerHTML = '';
  BAND_LABELS.forEach((label, i) => {
    const col = document.createElement('div');
    col.className = 'fader-col';

    const trackWrap = document.createElement('div');
    trackWrap.className = 'fader-track-wrap';

    const ticks = document.createElement('div');
    ticks.className = 'fader-ticks';
    ticks.setAttribute('aria-hidden', 'true');
    for (let t = 0; t < 9; t++) ticks.appendChild(document.createElement('span'));
    trackWrap.appendChild(ticks);

    const input = document.createElement('input');
    input.type = 'range';
    input.className = 'eq-slider';
    input.min = '-12';
    input.max = '12';
    input.step = '0.1';
    input.value = String(engine.bandGains[i]);
    input.setAttribute('aria-label', `${label} Hz band`);
    input.setAttribute('aria-valuetext', `${engine.bandGains[i].toFixed(1)} dB`);

    const syncSlider = () => {
      const val = parseFloat(input.value);
      input.style.setProperty('--attr-min', input.min);
      input.style.setProperty('--attr-max', input.max);
      input.style.setProperty('--control-value', String(val));
      input.setAttribute('aria-valuetext', `${val.toFixed(1)} dB`);
    };

    input.addEventListener('input', () => {
      syncSlider();
      engine.setBandGain(i, parseFloat(input.value));
    });

    syncSlider();
    faderInputs.push(input);
    trackWrap.appendChild(input);

    const lbl = document.createElement('span');
    lbl.className = 'band-label';
    lbl.textContent = label;

    col.appendChild(trackWrap);
    col.appendChild(lbl);
    faderBank.appendChild(col);
  });
}

function syncFadersFromEngine() {
  faderInputs.forEach((input, i) => {
    const val = engine.bandGains[i];
    input.value = String(val);
    input.style.setProperty('--control-value', String(val));
    input.setAttribute('aria-valuetext', `${val.toFixed(1)} dB`);
  });
}

resetBtn.addEventListener('click', () => engine.resetBands());
modeToggleBtn.addEventListener('click', () => {
  engine.setMode(engine.mode === 'brown' ? 'synth' : 'brown');
});

// ---------- 6. Rotary Knobs (Volume + Synth + FX) ----------
function buildVolumeTicks() {
  volumeTicks.innerHTML = '';
  for (let i = 0; i <= 20; i++) {
    const tick = document.createElement('span');
    tick.className = `dial-tick${i % 2 === 0 ? ' major' : ''}`;
    const deg = -135 + (i / 20) * 270;
    tick.style.transform = `rotate(${deg}deg)`;
    volumeTicks.appendChild(tick);
  }
}

function setKnobAngle(el, norm, isOff = false) {
  const deg = -135 + Math.min(1, Math.max(0, norm)) * 270;
  el.style.transform = `rotate(${deg}deg)`;
  el.classList.toggle('off', isOff);
  el.setAttribute('aria-valuenow', String(Math.round(norm * 100)));
}

function bindRotaryKnob(el, getVal, setVal, onTap = null) {
  let startY = 0;
  let startVal = 0;
  let moved = false;

  el.addEventListener('pointerdown', (e) => {
    e.preventDefault();
    el.setPointerCapture(e.pointerId);
    startY = e.clientY;
    startVal = getVal();
    moved = false;
  });

  el.addEventListener('pointermove', (e) => {
    if (!el.hasPointerCapture(e.pointerId)) return;
    const dy = startY - e.clientY;
    if (Math.abs(dy) > 4) moved = true;
    if (moved) {
      const next = Math.min(1, Math.max(0, startVal + dy / 150));
      setVal(next);
    }
  });

  el.addEventListener('pointerup', (e) => {
    if (el.hasPointerCapture(e.pointerId)) el.releasePointerCapture(e.pointerId);
    if (!moved && onTap) onTap();
  });

  el.addEventListener('keydown', (e) => {
    if (e.key === 'ArrowUp' || e.key === 'ArrowRight') {
      e.preventDefault();
      setVal(Math.min(1, getVal() + 0.05));
    } else if (e.key === 'ArrowDown' || e.key === 'ArrowLeft') {
      e.preventDefault();
      setVal(Math.max(0, getVal() - 0.05));
    } else if ((e.key === 'Enter' || e.key === ' ') && onTap) {
      e.preventDefault();
      onTap();
    }
  });
}

bindRotaryKnob(
  volumeKnob,
  () => (engine.powerOn ? engine.volume : 0),
  (v) => engine.setVolume(v),
  () => engine.togglePower()
);

bindRotaryKnob(
  synthVolumeKnob,
  () => (engine.powerOn ? engine.volume : 0),
  (v) => engine.setVolume(v),
  () => engine.togglePower()
);

// ---------- 7. Sleep Timer + Hidden BraunPflaster Triggers ----------
const heldTimerButtons = new Set();
let easterEggTimer = null;

timerButtons.querySelectorAll('button[data-min]').forEach((btn) => {
  const mins = Number(btn.dataset.min);

  btn.addEventListener('pointerdown', () => {
    heldTimerButtons.add(mins);
    btn.classList.add('pressed');
    clearTimeout(easterEggTimer);

    // Trigger 1: Hold 15 + 60 together
    if (heldTimerButtons.has(15) && heldTimerButtons.has(60)) {
      easterEggTimer = setTimeout(() => {
        engine.setMode('synth');
      }, 550);
    }
    // Trigger 2: All sliders at min + hold 60
    else if (mins === 60 && engine.allBandsAtMin()) {
      easterEggTimer = setTimeout(() => {
        engine.setMode('synth');
      }, 650);
    }
  });

  const release = () => {
    heldTimerButtons.delete(mins);
    btn.classList.remove('pressed');
    clearTimeout(easterEggTimer);
  };

  btn.addEventListener('pointerup', release);
  btn.addEventListener('pointercancel', release);
  btn.addEventListener('pointerleave', release);

  btn.addEventListener('click', async () => {
    if (engine.mode === 'synth') return;
    if (!engine.powerOn) await engine.setPower(true);
    if (engine.sleepRemainingSec > 0 && Math.ceil(engine.sleepRemainingSec / 60) === mins) {
      engine.clearSleepTimer();
    } else {
      engine.setSleepMinutes(mins);
    }
  });
});

// ---------- 8. BraunPflaster Synth Controls ----------
function buildSynthKnobs() {
  synthKnobRow.innerHTML = '';
  synthKnobEls.length = 0;
  const keys = ['p1', 'p2', 'p3', 'p4'];
  const labels = engine.getActiveKnobLabels();
  keys.forEach((key, idx) => {
    const cell = document.createElement('div');
    cell.className = 'knob-cell';

    const knob = document.createElement('div');
    knob.className = 'rotary-knob param-knob';
    knob.tabIndex = 0;
    knob.setAttribute('role', 'slider');
    knob.setAttribute('aria-valuemin', '0');
    knob.setAttribute('aria-valuemax', '100');
    knob.setAttribute('aria-label', labels[idx]);
    knob.innerHTML = '<span class="knob-indicator"></span>';

    bindRotaryKnob(knob, () => engine[key], (v) => engine.setSynthParam(key, v));

    const lbl = document.createElement('span');
    lbl.className = 'knob-label';
    lbl.textContent = labels[idx];

    cell.appendChild(knob);
    cell.appendChild(lbl);
    synthKnobRow.appendChild(cell);
    synthKnobEls.push({ knob, lbl, key });
  });
}

function bindHoldDragButton(btn, onTap, getVal, setVal, label) {
  let startY = 0;
  let startVal = 0;
  let dragging = false;
  let holdTimer = null;

  btn.addEventListener('pointerdown', (e) => {
    btn.setPointerCapture(e.pointerId);
    startY = e.clientY;
    startVal = getVal();
    dragging = false;
    holdTimer = setTimeout(() => {
      dragging = true;
      showTempLcd(String(getVal()).padStart(3, ' '), label);
    }, 280);
  });

  btn.addEventListener('pointermove', (e) => {
    if (!btn.hasPointerCapture(e.pointerId)) return;
    const dy = startY - e.clientY;
    if (Math.abs(dy) > 10) {
      clearTimeout(holdTimer);
      dragging = true;
    }
    if (dragging) {
      const next = Math.min(128, Math.max(0, Math.round(startVal + dy * 0.65)));
      setVal(next);
      showTempLcd(String(next).padStart(3, ' '), label);
    }
  });

  btn.addEventListener('pointerup', (e) => {
    clearTimeout(holdTimer);
    if (btn.hasPointerCapture(e.pointerId)) btn.releasePointerCapture(e.pointerId);
    if (!dragging) onTap();
  });
}

function showTempLcd(text, unit) {
  temporaryLcdOverride = { text, unit, until: performance.now() + 1400 };
  updateSynthUI();
}

bindHoldDragButton(
  seqBtn,
  () => engine.toggleSequencer(),
  () => engine.swing,
  (v) => engine.setSwing(v),
  'SWING'
);

bindHoldDragButton(
  rndBtn,
  () => engine.randomizeMelody(),
  () => engine.turing,
  (v) => engine.setTuring(v),
  'TURING'
);

hairBtn.addEventListener('click', () => engine.cycleHairMode());
eightbitBtn.addEventListener('click', () => engine.cycleEightBitMode());
exitSynthBtn.addEventListener('click', () => engine.setMode('brown'));
bpmDownBtn.addEventListener('click', () => engine.setBpm(engine.bpm - 2));
bpmUpBtn.addEventListener('click', () => engine.setBpm(engine.bpm + 2));

// Drag BPM LCD up/down
let bpmDragStartY = 0;
let bpmDragStartVal = 120;
synthBpmDrag.addEventListener('pointerdown', (e) => {
  synthBpmDrag.setPointerCapture(e.pointerId);
  bpmDragStartY = e.clientY;
  bpmDragStartVal = engine.bpm;
});
synthBpmDrag.addEventListener('pointermove', (e) => {
  if (!synthBpmDrag.hasPointerCapture(e.pointerId)) return;
  const dy = bpmDragStartY - e.clientY;
  engine.setBpm(bpmDragStartVal + dy * 0.5);
});
synthBpmDrag.addEventListener('pointerup', (e) => {
  if (synthBpmDrag.hasPointerCapture(e.pointerId)) synthBpmDrag.releasePointerCapture(e.pointerId);
});

// Category Tabs & 100 Patterns
function buildCategoryTabs() {
  catTabs.innerHTML = '';
  PATTERN_CATEGORIES.forEach((name, idx) => {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = `tactile-key cat-tab${idx === selectedCategory ? ' active' : ''}`;
    btn.textContent = name;
    btn.setAttribute('role', 'tab');
    btn.setAttribute('aria-selected', String(idx === selectedCategory));
    btn.addEventListener('click', () => {
      selectedCategory = idx;
      const firstInCat = PATTERNS.find(p => p.cat === idx);
      if (firstInCat) engine.selectPattern(firstInCat.id);
      buildCategoryTabs();
      populatePatternSelect();
    });
    catTabs.appendChild(btn);
  });
}

function populatePatternSelect() {
  const list = PATTERNS.filter(p => p.cat === selectedCategory);
  patternSelect.innerHTML = '';
  for (const pat of list) {
    const opt = document.createElement('option');
    opt.value = String(pat.id);
    opt.textContent = pat.name;
    if (pat.id === engine.patternIndex) opt.selected = true;
    patternSelect.appendChild(opt);
  }
}

patternSelect.addEventListener('change', () => {
  engine.selectPattern(Number(patternSelect.value));
});

patPrevBtn.addEventListener('click', () => {
  engine.selectPattern(engine.patternIndex - 1);
  selectedCategory = PATTERNS[engine.patternIndex].cat;
  buildCategoryTabs();
  populatePatternSelect();
});

patNextBtn.addEventListener('click', () => {
  engine.selectPattern(engine.patternIndex + 1);
  selectedCategory = PATTERNS[engine.patternIndex].cat;
  buildCategoryTabs();
  populatePatternSelect();
});

// Arpeggiator buttons
arpBtn.addEventListener('click', () => engine.cycleArpMode());
arpHoldBtn.addEventListener('click', () => engine.toggleArpLatch());
arpClrBtn.addEventListener('click', () => engine.clearArpLatch());

// ---------- 9. Piano Keyboard (Accidentals Above Naturals) ----------
const NATURAL_NOTES = [
  { note: 60, label: 'C' }, { note: 62, label: 'D' }, { note: 64, label: 'E' },
  { note: 65, label: 'F' }, { note: 67, label: 'G' }, { note: 69, label: 'A' },
  { note: 71, label: 'B' }, { note: 72, label: 'C5' }, { note: 74, label: 'D5' },
  { note: 76, label: 'E5' }
];
const ACCIDENTAL_SLOTS = [
  { note: 61, label: 'C#' }, { note: 63, label: 'D#' }, null,
  { note: 66, label: 'F#' }, { note: 68, label: 'G#' }, { note: 70, label: 'A#' },
  null, { note: 73, label: 'C#' }, { note: 75, label: 'D#' }, null
];
const pianoKeyEls = new Map();

function buildPiano() {
  pianoWrap.innerHTML = '';
  pianoKeyEls.clear();

  const accRow = document.createElement('div');
  accRow.className = 'piano-accidentals';
  ACCIDENTAL_SLOTS.forEach((slot) => {
    if (!slot) {
      const sp = document.createElement('span');
      sp.className = 'piano-spacer';
      accRow.appendChild(sp);
      return;
    }
    const key = makePianoKey(slot.note, slot.label, 'accidental');
    accRow.appendChild(key);
  });

  const natRow = document.createElement('div');
  natRow.className = 'piano-naturals';
  NATURAL_NOTES.forEach((slot) => {
    const key = makePianoKey(slot.note, slot.label, 'natural');
    natRow.appendChild(key);
  });

  pianoWrap.appendChild(accRow);
  pianoWrap.appendChild(natRow);
}

function makePianoKey(midiNote, label, kind) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = `piano-key ${kind}`;
  btn.textContent = label;
  btn.dataset.note = String(midiNote);

  btn.addEventListener('pointerdown', (e) => {
    e.preventDefault();
    btn.setPointerCapture(e.pointerId);
    btn.classList.add('playing');
    engine.noteOn(midiNote, 0.85, true);
  });

  const stop = () => {
    btn.classList.remove('playing');
    engine.noteOff(midiNote, true);
  };
  btn.addEventListener('pointerup', stop);
  btn.addEventListener('pointercancel', stop);

  pianoKeyEls.set(midiNote, btn);
  return btn;
}

// Computer keyboard -> Piano + Shift+B shortcut for BraunPflaster
const KEY_MAP = {
  a: 60, w: 61, s: 62, e: 63, d: 64, f: 65, t: 66, g: 67, y: 68, h: 69, u: 70, j: 71,
  k: 72, o: 73, l: 74, p: 75, ';': 76
};
const activeKeys = new Set();

window.addEventListener('keydown', (e) => {
  if (e.target.tagName === 'INPUT' || e.target.tagName === 'SELECT') return;
  if (e.shiftKey && e.key.toLowerCase() === 'b') {
    engine.setMode(engine.mode === 'brown' ? 'synth' : 'brown');
    return;
  }
  if (engine.mode !== 'synth') return;
  const k = e.key.toLowerCase();
  if (KEY_MAP[k] && !activeKeys.has(k)) {
    activeKeys.add(k);
    const note = KEY_MAP[k];
    pianoKeyEls.get(note)?.classList.add('playing');
    engine.noteOn(note, 0.85, true);
  }
});

window.addEventListener('keyup', (e) => {
  const k = e.key.toLowerCase();
  if (KEY_MAP[k] && activeKeys.has(k)) {
    activeKeys.delete(k);
    const note = KEY_MAP[k];
    pianoKeyEls.get(note)?.classList.remove('playing');
    engine.noteOff(note, true);
  }
});

// ---------- 10. FX/OUT Native Modal Dialog (11 Reorderable FX + Web MIDI) ----------
fxOutBtn.addEventListener('click', () => {
  renderFXList();
  updateMidiUI();
  fxDialog.showModal();
});

let dragSrcIdx = -1;

function renderFXList() {
  fxList.innerHTML = '';
  engine.fxChain.forEach((fx, idx) => {
    const card = document.createElement('div');
    card.className = `fx-card${fx.enabled ? ' enabled' : ''}`;
    card.draggable = true;
    card.dataset.index = String(idx);

    card.addEventListener('dragstart', (e) => {
      dragSrcIdx = idx;
      card.classList.add('dragging');
      e.dataTransfer.effectAllowed = 'move';
    });
    card.addEventListener('dragend', () => card.classList.remove('dragging'));
    card.addEventListener('dragover', (e) => {
      e.preventDefault();
      e.dataTransfer.dropEffect = 'move';
    });
    card.addEventListener('drop', (e) => {
      e.preventDefault();
      if (dragSrcIdx >= 0 && dragSrcIdx !== idx) {
        engine.reorderFX(dragSrcIdx, idx);
        renderFXList();
      }
      dragSrcIdx = -1;
    });

    const top = document.createElement('div');
    top.className = 'fx-card-top';

    const title = document.createElement('div');
    title.className = 'fx-card-title';
    title.innerHTML = `<span class="fx-drag-handle" aria-hidden="true">⋮⋮</span><span>${fx.name}</span>`;

    const actions = document.createElement('div');
    actions.className = 'fx-card-actions';

    const upBtn = document.createElement('button');
    upBtn.type = 'button';
    upBtn.className = 'tactile-key mini-key';
    upBtn.textContent = '↑';
    upBtn.disabled = idx === 0;
    upBtn.setAttribute('aria-label', `Move ${fx.name} up`);
    upBtn.addEventListener('click', () => { engine.reorderFX(idx, idx - 1); renderFXList(); });

    const dnBtn = document.createElement('button');
    dnBtn.type = 'button';
    dnBtn.className = 'tactile-key mini-key';
    dnBtn.textContent = '↓';
    dnBtn.disabled = idx === engine.fxChain.length - 1;
    dnBtn.setAttribute('aria-label', `Move ${fx.name} down`);
    dnBtn.addEventListener('click', () => { engine.reorderFX(idx, idx + 1); renderFXList(); });

    const togBtn = document.createElement('button');
    togBtn.type = 'button';
    togBtn.className = `tactile-key mini-toggle${fx.enabled ? ' active' : ''}`;
    togBtn.textContent = fx.enabled ? 'ON' : 'OFF';
    togBtn.addEventListener('click', () => { engine.toggleFX(idx); renderFXList(); });

    actions.append(upBtn, dnBtn, togBtn);
    top.append(title, actions);

    const knobGrid = document.createElement('div');
    knobGrid.className = 'fx-knob-grid';
    const pKeys = ['p1', 'p2', 'p3', 'p4'];
    fx.knobs.forEach((kName, kIdx) => {
      const item = document.createElement('div');
      item.className = 'fx-knob-item';

      const knob = document.createElement('div');
      knob.className = 'rotary-knob fx-knob';
      knob.tabIndex = 0;
      knob.setAttribute('role', 'slider');
      knob.setAttribute('aria-valuemin', '0');
      knob.setAttribute('aria-valuemax', '100');
      knob.setAttribute('aria-label', `${fx.name} ${kName}`);
      knob.innerHTML = '<span class="knob-indicator"></span>';
      setKnobAngle(knob, fx[pKeys[kIdx]], !fx.enabled);

      bindRotaryKnob(
        knob,
        () => engine.fxChain[idx][pKeys[kIdx]],
        (v) => {
          engine.setFXParam(idx, kIdx, v);
          setKnobAngle(knob, v, !engine.fxChain[idx].enabled);
        }
      );

      const lbl = document.createElement('span');
      lbl.className = 'fx-knob-label';
      lbl.textContent = kName;
      item.append(knob, lbl);
      knobGrid.appendChild(item);
    });

    card.append(top, knobGrid);
    fxList.appendChild(card);
  });
}

// Web MIDI controls
midiConnectBtn.addEventListener('click', async () => {
  const res = await engine.initMIDI();
  midiStatus.textContent = res.supported
    ? `${res.inputs} in · ${res.outputs} out`
    : res.message;
  updateMidiUI();
});

midiOutSelect.addEventListener('change', () => {
  engine.setMidiOutPort(midiOutSelect.value);
});

midiOutToggle.addEventListener('click', () => {
  engine.setMidiOutEnabled(!engine.midiOutEnabled);
});

clockSeg.querySelectorAll('button[data-clock]').forEach((btn) => {
  btn.addEventListener('click', () => {
    engine.setClockMode(Number(btn.dataset.clock));
  });
});

function updateMidiUI() {
  if (engine.midiAccess) {
    midiStatus.textContent = `${engine.midiInputs.length} in · ${engine.midiOutputs.length} out`;
    midiOutSelect.disabled = engine.midiOutputs.length === 0;
    midiOutSelect.innerHTML = '';
    if (engine.midiOutputs.length === 0) {
      midiOutSelect.innerHTML = '<option value="">No MIDI outputs</option>';
    } else {
      for (const out of engine.midiOutputs) {
        const opt = document.createElement('option');
        opt.value = out.id;
        opt.textContent = out.name || out.id;
        if (out.id === engine.selectedMidiOutId) opt.selected = true;
        midiOutSelect.appendChild(opt);
      }
    }
  }
  midiOutToggle.textContent = engine.midiOutEnabled ? 'OUT ON' : 'OUT OFF';
  midiOutToggle.classList.toggle('active', engine.midiOutEnabled);
  clockSeg.querySelectorAll('button[data-clock]').forEach((btn) => {
    btn.classList.toggle('active', Number(btn.dataset.clock) === engine.clockMode);
  });
}

// ---------- 11. UI State Sync & Animation Loop ----------
function updateTimerUI() {
  const sec = engine.sleepRemainingSec;
  if (sec > 0) {
    const mm = String(Math.floor(sec / 60)).padStart(2, '0');
    const ss = String(sec % 60).padStart(2, '0');
    renderSevenSeg(timerSegSvg, `${mm}${ss}`, true);
  } else {
    renderSevenSeg(timerSegSvg, '----', true);
  }
  const activeMin = sec > 0 ? Math.ceil(sec / 60) : 0;
  timerButtons.querySelectorAll('button[data-min]').forEach((btn) => {
    btn.classList.toggle('active', Number(btn.dataset.min) === activeMin);
  });
}

function updateSynthUI() {
  const badge = engine.getActiveEngineBadge();
  synthEngineBadge.textContent = badge.tag;
  synthEngineName.textContent = badge.name;

  const labels = engine.getActiveKnobLabels();
  synthKnobEls.forEach((item, idx) => {
    item.lbl.textContent = labels[idx];
    item.knob.setAttribute('aria-label', labels[idx]);
    setKnobAngle(item.knob, engine[item.key], !engine.powerOn);
  });

  const now = performance.now();
  if (temporaryLcdOverride && now < temporaryLcdOverride.until) {
    renderSevenSeg(synthSegSvg, temporaryLcdOverride.text, false);
    synthLcdUnit.textContent = temporaryLcdOverride.unit;
  } else if (engine.clockMode === 2) {
    renderSevenSeg(synthSegSvg, 'EXt', false);
    synthLcdUnit.textContent = 'EXT';
  } else {
    renderSevenSeg(synthSegSvg, String(engine.bpm).padStart(3, ' '), false);
    synthLcdUnit.textContent = 'BPM';
  }

  seqBtn.classList.toggle('active', engine.seqRunning);
  hairBtn.classList.toggle('hair-active', engine.synthMode === 'hair');
  eightbitBtn.classList.toggle('active', engine.synthMode === 'eightbit');

  arpModeLabel.textContent = ARP_MODES[engine.arpMode];
  arpBtn.classList.toggle('active', engine.arpMode > 0);
  arpHoldBtn.classList.toggle('active', engine.arpLatch);

  // Highlight scale notes & latched/active notes
  const scalePC = engine.getPatternPitchClasses();
  pianoKeyEls.forEach((btn, note) => {
    const pc = ((note % 12) + 12) % 12;
    btn.classList.toggle('in-scale', scalePC.has(pc));
    btn.classList.toggle('latched', engine.latchedNotes.has(note));
    btn.classList.toggle('playing', engine.activeStepNote === note || engine.heldNotes.has(note));
  });
}

function updateAllUI() {
  const isSynth = engine.mode === 'synth';
  appEl.dataset.mode = engine.mode;
  wordmarkEl.textContent = isSynth ? 'BraunPflaster' : 'BrownBlaster32';
  document.title = isSynth ? 'BraunPflaster' : 'BrownBlaster32';
  brownDeck.hidden = isSynth;
  synthDeck.hidden = !isSynth;
  resetBtn.hidden = isSynth;
  modeToggleBtn.textContent = isSynth ? 'EQ' : 'SYNTH';
  modeToggleBtn.classList.toggle('active', isSynth);
  modeToggleBtn.setAttribute('aria-label', isSynth ? 'Switch to BrownBlaster32 equalizer' : 'Switch to BraunPflaster synthesizer');

  const displayVol = engine.powerOn ? engine.volume : 0;
  setKnobAngle(volumeKnob, displayVol, !engine.powerOn);
  setKnobAngle(synthVolumeKnob, displayVol, !engine.powerOn);

  syncFadersFromEngine();
  updateTimerUI();
  updateSynthUI();
  updateMidiUI();
}

engine.subscribe(() => updateAllUI());

// Live Canvas Render Loop (Spectrum Analyzer + Synth Scope)
function renderVisuals() {
  if (engine.mode === 'brown' && spectrumVisible) {
    const dpr = window.devicePixelRatio || 1;
    const rect = spectrumCanvas.getBoundingClientRect();
    if (rect.width > 0 && rect.height > 0) {
      const targetW = Math.round(rect.width * dpr);
      const targetH = Math.round(rect.height * dpr);
      if (spectrumCanvas.width !== targetW || spectrumCanvas.height !== targetH) {
        spectrumCanvas.width = targetW;
        spectrumCanvas.height = targetH;
      }
      const ctx = spectrumCanvas.getContext('2d');
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.clearRect(0, 0, rect.width, rect.height);

      const pts = engine.getSpectrumPoints(96);
      const isDark = getCurrentScheme() === 'dark';
      const stroke = isDark ? 'rgba(220, 240, 220, 0.92)' : 'rgba(28, 32, 27, 0.84)';
      const fillTop = isDark ? 'rgba(184, 224, 190, 0.36)' : 'rgba(28, 32, 27, 0.30)';
      const fillBot = isDark ? 'rgba(106, 163, 117, 0.02)' : 'rgba(28, 32, 27, 0.03)';

      const padTop = 14;
      const padBot = 28;
      const plotH = Math.max(20, rect.height - padTop - padBot);

      ctx.beginPath();
      for (let i = 0; i < pts.length; i++) {
        const x = (i / (pts.length - 1)) * rect.width;
        const y = padTop + (1 - pts[i]) * plotH;
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }

      ctx.strokeStyle = stroke;
      ctx.lineWidth = 2;
      ctx.stroke();

      ctx.lineTo(rect.width, padTop + plotH);
      ctx.lineTo(0, padTop + plotH);
      ctx.closePath();
      const grad = ctx.createLinearGradient(0, padTop, 0, padTop + plotH);
      grad.addColorStop(0, fillTop);
      grad.addColorStop(1, fillBot);
      ctx.fillStyle = grad;
      ctx.fill();
    }
  } else if (engine.mode === 'synth') {
    const ctx = synthScopeCanvas.getContext('2d');
    const w = synthScopeCanvas.width;
    const h = synthScopeCanvas.height;
    ctx.clearRect(0, 0, w, h);

    const isDark = getCurrentScheme() === 'dark';
    ctx.strokeStyle = isDark ? 'rgba(217, 230, 214, 0.88)' : 'rgba(28, 32, 27, 0.82)';
    ctx.lineWidth = 1.8;
    ctx.beginPath();
    const s = engine.scopeSamples;
    for (let i = 0; i < s.length; i++) {
      const x = (i / (s.length - 1)) * w;
      const y = h * 0.5 - Math.max(-1, Math.min(1, s[i] * 2.1)) * (h * 0.42);
      if (i === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    }
    ctx.stroke();
  }
  requestAnimationFrame(renderVisuals);
}

// Initialize
buildFaders();
buildVolumeTicks();
buildSynthKnobs();
buildCategoryTabs();
populatePatternSelect();
buildPiano();
drawSpeakerGrille();

// Default to BraunPflaster synth mode on bp32.* or ?mode=synth
const params = new URLSearchParams(window.location.search);
if (window.location.hostname.toLowerCase().startsWith('bp32.') || params.get('mode') === 'synth') {
  engine.mode = 'synth';
}

updateAllUI();
requestAnimationFrame(renderVisuals);
