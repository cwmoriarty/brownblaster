import {
  BAND_LABELS,
  DEFAULT_BAND_GAINS,
  FX_DEFS,
  PATTERN_CATEGORIES,
  ARP_MODES,
  PATTERNS,
  SOUND_PATCHES
} from './data.js';
import { BrownBlasterAudioEngine } from './audio-engine.js';
import { parseMidiFile } from './midi-import.js';

const engine = new BrownBlasterAudioEngine();
let loadedFromShareHash = false;

// Set initial mode before first render: URL patch hash > bp32.* / ?mode=synth > default brown
const initParams = new URLSearchParams(window.location.search);
if (window.location.hash.startsWith('#p=')) {
  loadedFromShareHash = engine.importPatchHash(window.location.hash);
} else if (window.location.hostname.toLowerCase().startsWith('bp32.') || initParams.get('mode') === 'synth') {
  engine.setInitialMode('synth');
}

// DOM references
const appEl = document.getElementById('app');
const wordmarkEl = document.getElementById('wordmark');
const grilleBtn = document.getElementById('grille-btn');
const grilleCanvas = document.getElementById('grille-canvas');
const resetBtn = document.getElementById('reset-btn');
const themeBtn = document.getElementById('theme-btn');
const modeToggleBtn = document.getElementById('mode-toggle-btn');
const recBtn = document.getElementById('rec-btn');
const shareBtn = document.getElementById('share-btn');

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
const playPatchBtn = document.getElementById('play-patch-btn');
const synthEngineBadge = document.getElementById('synth-engine-badge');
const synthEngineName = document.getElementById('synth-engine-name');
const enginePrevBtn = document.getElementById('engine-prev-btn');
const engineNextBtn = document.getElementById('engine-next-btn');
const synthSegSvg = document.getElementById('synth-seg-svg');
const synthLcdUnit = document.getElementById('synth-lcd-unit');
const synthBpmDrag = document.getElementById('synth-bpm-drag');
const bpmDownBtn = document.getElementById('bpm-down');
const bpmUpBtn = document.getElementById('bpm-up');
const synthVolumeKnob = document.getElementById('synth-volume-knob');
const synthKnobRow = document.getElementById('synth-knob-row');
const seqBtn = document.getElementById('seq-btn');
const rndBtn = document.getElementById('rnd-btn');
const kerfBtn = document.getElementById('kerf-btn');
const hairBtn = document.getElementById('hair-btn');
const eightbitBtn = document.getElementById('eightbit-btn');
const fxOutBtn = document.getElementById('fx-out-btn');
const catTabs = document.getElementById('cat-tabs');
const patternSelect = document.getElementById('pattern-select');
const patPrevBtn = document.getElementById('pat-prev');
const patNextBtn = document.getElementById('pat-next');
const catalogBtn = document.getElementById('catalog-btn');
const catalogDialog = document.getElementById('catalog-dialog');
const catalogPatchesEl = document.getElementById('catalog-patches');
const catalogSearchEl = document.getElementById('catalog-search');
const catalogCountEl = document.getElementById('catalog-count');
const catalogFiltersEl = document.getElementById('catalog-filters');
const catalogListEl = document.getElementById('catalog-list');
const midiImportBtn = document.getElementById('midi-import-btn');
const midiFileInput = document.getElementById('midi-file-input');
const arpBtn = document.getElementById('arp-btn');
const arpModeLabel = document.getElementById('arp-mode-label');
const arpHoldBtn = document.getElementById('arp-hold-btn');
const arpClrBtn = document.getElementById('arp-clr-btn');
const octDownBtn = document.getElementById('oct-down');
const octUpBtn = document.getElementById('oct-up');
const pianoWrap = document.getElementById('piano-wrap');

const fxDialog = document.getElementById('fx-dialog');
const fxList = document.getElementById('fx-list');
const midiConnectBtn = document.getElementById('midi-connect-btn');
const midiLearnBtn = document.getElementById('midi-learn-btn');
const midiStatus = document.getElementById('midi-status');
const midiOutSelect = document.getElementById('midi-out-select');
const midiOutToggle = document.getElementById('midi-out-toggle');
const clockSeg = document.getElementById('clock-seg');

let spectrumVisible = false;
let selectedCategory = 0;
let temporaryLcdOverride = null; // { text, unit }
let tempLcdTimer = null;
let rafId = 0;
let lastMidiOutPortsSignature = null;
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

function onSchemeChanged() {
  drawSpeakerGrille();
  drawScopeFrame();
  ensureVisualLoop();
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
  onSchemeChanged();
});

window.addEventListener('storage', (e) => {
  if (e.key === 'color-scheme') {
    colorSchemeMeta.content = e.newValue ?? 'light dark';
    onSchemeChanged();
  }
});

darkMQ.addEventListener('change', onSchemeChanged);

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

// ---------- 3. Memoized Crisp SVG 7-Segment Display ----------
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
  const cacheKey = `${text}|${showColon ? 1 : 0}`;
  if (svgEl.dataset.rendered === cacheKey) return;
  svgEl.dataset.rendered = cacheKey;

  const chars = text.split('');
  const digitW = 28;
  const gap = 8;
  const colonW = showColon ? 12 : 0;
  const totalW = chars.length * digitW + (chars.length - 1) * gap + colonW;
  const boxW = Math.max(120, totalW + 12);
  svgEl.setAttribute('viewBox', `0 0 ${boxW} 46`);

  let x = (boxW - totalW) * 0.5;
  let markup = '';

  const segPolys = (ox) => [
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
      const colonClass = text === '----' ? 'seg-off' : 'seg-on';
      markup += `<circle cx="${x + 4}" cy="15" r="2.4" class="${colonClass}"/>`;
      markup += `<circle cx="${x + 4}" cy="31" r="2.4" class="${colonClass}"/>`;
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

// ---------- 4. Retina DPR Speaker Grille Perforations ----------
function drawSpeakerGrille() {
  const rect = grilleCanvas.getBoundingClientRect();
  const dpr = window.devicePixelRatio || 1;
  const cssW = rect.width > 10 ? rect.width : 420;
  const cssH = rect.height > 8 ? rect.height : 28;
  const targetW = Math.round(cssW * dpr);
  const targetH = Math.round(cssH * dpr);
  if (grilleCanvas.width !== targetW || grilleCanvas.height !== targetH) {
    grilleCanvas.width = targetW;
    grilleCanvas.height = targetH;
  }

  const ctx = grilleCanvas.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, cssW, cssH);

  const isDark = getCurrentScheme() === 'dark';
  const holeColor = isDark ? 'rgba(4,5,7,0.96)' : 'rgba(39,38,36,0.82)';
  const rimColor = isDark ? 'rgba(255,255,255,0.14)' : 'rgba(255,255,255,0.72)';

  const spacing = 7;
  const radius = 1.45;
  const cols = Math.max(1, Math.floor((cssW - 12) / spacing));
  const rows = Math.max(1, Math.floor((cssH - 8) / spacing));
  const startX = (cssW - cols * spacing) * 0.5;
  const startY = (cssH - rows * spacing) * 0.5;

  for (let r = 0; r <= rows; r++) {
    const y = startY + r * spacing;
    for (let c = 0; c <= cols; c++) {
      const x = startX + c * spacing;
      ctx.fillStyle = rimColor;
      ctx.beginPath();
      ctx.arc(x + 0.45, y + 0.65, radius, 0, Math.PI * 2);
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
  grilleBtn.setAttribute('aria-pressed', String(spectrumVisible));
  ensureVisualLoop();
});

// ---------- 5. 12-Band EQ Faders (Native <input type="range">) ----------
function syncSingleFaderDOM(input, val) {
  if (parseFloat(input.value) !== val) input.value = String(val);
  input.style.setProperty('--control-value', String(val));
  input.setAttribute('aria-valuetext', `${val.toFixed(1)} dB`);
}

function buildFaders() {
  faderBank.innerHTML = '';
  faderInputs.length = 0;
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
    input.style.setProperty('--attr-min', '-12');
    input.style.setProperty('--attr-max', '12');
    input.setAttribute('aria-label', `${label} Hz band`);
    syncSingleFaderDOM(input, engine.bandGains[i]);

    input.addEventListener('input', () => {
      const val = parseFloat(input.value);
      syncSingleFaderDOM(input, val);
      if (!engine.powerOn) engine.setPower(true);
      engine.setBandGain(i, val);
    });

    input.addEventListener('dblclick', () => {
      const defVal = DEFAULT_BAND_GAINS[i];
      syncSingleFaderDOM(input, defVal);
      engine.setBandGain(i, defVal);
    });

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

function syncAllFadersFromEngine() {
  faderInputs.forEach((input, i) => syncSingleFaderDOM(input, engine.bandGains[i]));
}

resetBtn.addEventListener('click', () => engine.resetBands());
modeToggleBtn.addEventListener('click', () => {
  engine.setMode(engine.mode === 'brown' ? 'synth' : 'brown');
});

recBtn.addEventListener('click', () => engine.toggleRecording());

let shareFlashTimer = null;
shareBtn.addEventListener('click', async () => {
  const hash = engine.exportPatchHash();
  try { history.replaceState(null, '', hash); } catch {}
  const fullUrl = `${window.location.origin}${window.location.pathname}${window.location.search}${hash}`;
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(fullUrl);
    }
  } catch { /* URL is already updated in address bar */ }
  shareBtn.classList.add('copied');
  shareBtn.title = 'Patch link copied';
  clearTimeout(shareFlashTimer);
  shareFlashTimer = setTimeout(() => {
    shareBtn.classList.remove('copied');
    shareBtn.title = 'Copy shareable patch link';
  }, 1500);
});

window.addEventListener('hashchange', () => {
  if (window.location.hash.startsWith('#p=') && engine.importPatchHash(window.location.hash)) {
    selectedCategory = PATTERNS[engine.patternIndex].cat;
    syncCategoryTabs();
    populatePatternSelect();
    buildPiano();
    updateAllUI();
  }
});

// ---------- 6. Rotary Knobs (Volume + Synth + FX) ----------
function buildDialTicks(container, count = 20, majorEvery = 2) {
  if (!container) return;
  container.innerHTML = '';
  for (let i = 0; i <= count; i++) {
    const tick = document.createElement('span');
    tick.className = `dial-tick${i % majorEvery === 0 ? ' major' : ''}`;
    const deg = -135 + (i / count) * 270;
    tick.style.transform = `rotate(${deg}deg)`;
    container.appendChild(tick);
  }
}

function buildVolumeTicks() {
  buildDialTicks(volumeTicks, 20, 2);
  buildDialTicks(document.getElementById('synth-volume-ticks'), 12, 3);
}

function setKnobAngle(el, norm, isOff = false) {
  const clamped = Math.min(1, Math.max(0, norm));
  const pct = Math.round(clamped * 100);
  const deg = -135 + clamped * 270;
  el.style.transform = `rotate(${deg.toFixed(2)}deg)`;
  el.classList.toggle('off', isOff);
  el.setAttribute('aria-valuenow', String(pct));
  el.setAttribute('aria-valuetext', isOff ? 'Off' : `${pct}%`);
}

function bindRotaryKnob(el, getVal, setVal, onTap = null, onCommit = null, onReset = null, learnTarget = null) {
  let startY = 0;
  let startVal = 0;
  let moved = false;
  let activePid = null;

  el.addEventListener('pointerdown', (e) => {
    if (e.button !== undefined && e.button !== 0) return;
    e.preventDefault();
    if (learnTarget && engine.midiLearnArmed) {
      engine.selectMidiLearnTarget(learnTarget);
    }
    activePid = e.pointerId;
    el.setPointerCapture(e.pointerId);
    startY = e.clientY;
    startVal = getVal();
    moved = false;
  });

  el.addEventListener('pointermove', (e) => {
    if (e.pointerId !== activePid) return;
    const dy = startY - e.clientY;
    if (!moved && Math.abs(dy) > 4) moved = true;
    if (moved) {
      const next = Math.min(1, Math.max(0, startVal + dy / 150));
      setVal(next);
    }
  });

  const finish = (e, allowTap) => {
    if (e.pointerId !== activePid) return;
    activePid = null;
    if (el.hasPointerCapture(e.pointerId)) el.releasePointerCapture(e.pointerId);
    if (moved) {
      if (onCommit) onCommit();
    } else if (allowTap && onTap) {
      onTap();
    }
  };

  el.addEventListener('pointerup', (e) => finish(e, true));
  el.addEventListener('pointercancel', (e) => finish(e, false));

  el.addEventListener('wheel', (e) => {
    e.preventDefault();
    const delta = e.deltaY < 0 ? 0.03 : -0.03;
    setVal(Math.min(1, Math.max(0, getVal() + delta)));
    if (onCommit) onCommit();
  }, { passive: false });

  if (onReset) {
    el.addEventListener('dblclick', (e) => {
      e.preventDefault();
      onReset();
      if (onCommit) onCommit();
    });
  }

  el.addEventListener('keydown', (e) => {
    if (e.key === 'ArrowUp' || e.key === 'ArrowRight') {
      e.preventDefault();
      setVal(Math.min(1, getVal() + 0.05));
      if (onCommit) onCommit();
    } else if (e.key === 'ArrowDown' || e.key === 'ArrowLeft') {
      e.preventDefault();
      setVal(Math.max(0, getVal() - 0.05));
      if (onCommit) onCommit();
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
  () => engine.togglePower(),
  () => engine.commitVolume(),
  () => engine.setVolume(0.72, true),
  'volume'
);

bindRotaryKnob(
  synthVolumeKnob,
  () => (engine.powerOn ? engine.volume : 0),
  (v) => engine.setVolume(v),
  () => engine.togglePower(),
  () => engine.commitVolume(),
  () => engine.setVolume(0.72, true),
  'volume'
);

// ---------- 7. Sleep Timer + Easter-Egg BP32 Triggers ----------
const heldTimerButtons = new Set();
let easterEggTimer = null;
let suppressTimerClickUntil = 0;

timerButtons.querySelectorAll('button[data-min]').forEach((btn) => {
  const mins = Number(btn.dataset.min);

  btn.addEventListener('pointerdown', () => {
    heldTimerButtons.add(mins);
    btn.classList.add('pressed');
    clearTimeout(easterEggTimer);

    if (heldTimerButtons.has(15) && heldTimerButtons.has(60)) {
      easterEggTimer = setTimeout(() => {
        suppressTimerClickUntil = performance.now() + 1200;
        heldTimerButtons.clear();
        engine.setMode('synth');
      }, 550);
    } else if (mins === 60 && engine.allBandsAtMin()) {
      easterEggTimer = setTimeout(() => {
        suppressTimerClickUntil = performance.now() + 1200;
        heldTimerButtons.clear();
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

  btn.addEventListener('click', async () => {
    if (engine.mode === 'synth' || performance.now() < suppressTimerClickUntil) return;
    if (!engine.powerOn) await engine.setPower(true);
    if (engine.sleepPresetMin === mins && engine.sleepRemainingSec > 0) {
      engine.clearSleepTimer();
    } else {
      engine.setSleepMinutes(mins);
    }
  });
});

// ---------- 8. BP32 Synth Controls ----------
function buildSynthKnobs() {
  synthKnobRow.innerHTML = '';
  synthKnobEls.length = 0;
  const keys = ['p1', 'p2', 'p3', 'p4'];
  const defaults = [0.44, 0.56, 0.42, 0.58];
  const labels = engine.getActiveKnobLabels();
  keys.forEach((key, idx) => {
    const cell = document.createElement('div');
    cell.className = 'knob-cell';

    const dialWrap = document.createElement('div');
    dialWrap.className = 'dial-wrap param-dial';

    const ticks = document.createElement('div');
    ticks.className = 'dial-ticks param-ticks';
    ticks.setAttribute('aria-hidden', 'true');
    buildDialTicks(ticks, 10, 2);

    const knob = document.createElement('div');
    knob.className = 'rotary-knob param-knob';
    knob.tabIndex = 0;
    knob.setAttribute('role', 'slider');
    knob.setAttribute('aria-valuemin', '0');
    knob.setAttribute('aria-valuemax', '100');
    knob.setAttribute('aria-label', labels[idx]);
    knob.innerHTML = '<span class="knob-indicator"></span>';

    dialWrap.appendChild(ticks);
    dialWrap.appendChild(knob);

    bindRotaryKnob(
      knob,
      () => engine[key],
      (v) => {
        engine.setSynthParam(key, v);
        const curLbl = engine.getActiveKnobLabels()[idx];
        showTempLcd(String(Math.round(v * 100)).padStart(3, ' '), curLbl);
      },
      null,
      null,
      () => {
        engine.setSynthParam(key, defaults[idx]);
        const curLbl = engine.getActiveKnobLabels()[idx];
        showTempLcd(String(Math.round(defaults[idx] * 100)).padStart(3, ' '), curLbl);
      },
      key
    );

    const lbl = document.createElement('span');
    lbl.className = 'knob-label';
    lbl.textContent = labels[idx];

    cell.appendChild(dialWrap);
    cell.appendChild(lbl);
    synthKnobRow.appendChild(cell);
    synthKnobEls.push({ knob, lbl, key });
  });
}

function showTempLcd(text, unit) {
  temporaryLcdOverride = { text, unit };
  clearTimeout(tempLcdTimer);
  tempLcdTimer = setTimeout(() => {
    temporaryLcdOverride = null;
    updateSynthLcdReadout();
  }, 1400);
  updateSynthLcdReadout();
}

function bindHoldDragButton(btn, onTap, getVal, setVal, label) {
  let startY = 0;
  let startVal = 0;
  let dragging = false;
  let holdTimer = null;
  let activePid = null;

  btn.addEventListener('pointerdown', (e) => {
    if (e.button !== undefined && e.button !== 0) return;
    activePid = e.pointerId;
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
    if (e.pointerId !== activePid) return;
    const dy = startY - e.clientY;
    if (!dragging && Math.abs(dy) > 10) {
      clearTimeout(holdTimer);
      dragging = true;
    }
    if (dragging) {
      const next = Math.min(128, Math.max(0, Math.round(startVal + dy * 0.65)));
      setVal(next);
      showTempLcd(String(next).padStart(3, ' '), label);
    }
  });

  const end = (e, allowTap) => {
    if (e.pointerId !== activePid) return;
    activePid = null;
    clearTimeout(holdTimer);
    if (btn.hasPointerCapture(e.pointerId)) btn.releasePointerCapture(e.pointerId);
    if (allowTap && !dragging) onTap();
  };

  btn.addEventListener('pointerup', (e) => end(e, true));
  btn.addEventListener('pointercancel', (e) => end(e, false));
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

kerfBtn.addEventListener('click', () => engine.setKerfMode());
hairBtn.addEventListener('click', () => engine.cycleHairMode());
eightbitBtn.addEventListener('click', () => engine.cycleEightBitMode());
enginePrevBtn.addEventListener('click', () => engine.stepSubEngine(-1));
engineNextBtn.addEventListener('click', () => engine.stepSubEngine(1));
bpmDownBtn.addEventListener('click', () => engine.setBpm(engine.bpm - 2));
bpmUpBtn.addEventListener('click', () => engine.setBpm(engine.bpm + 2));

// Drag BPM LCD up/down
let bpmDragPid = null;
let bpmDragStartY = 0;
let bpmDragStartVal = 120;
synthBpmDrag.addEventListener('pointerdown', (e) => {
  bpmDragPid = e.pointerId;
  synthBpmDrag.setPointerCapture(e.pointerId);
  bpmDragStartY = e.clientY;
  bpmDragStartVal = engine.bpm;
});
synthBpmDrag.addEventListener('pointermove', (e) => {
  if (e.pointerId !== bpmDragPid) return;
  const dy = bpmDragStartY - e.clientY;
  engine.setBpm(bpmDragStartVal + dy * 0.5);
});
const endBpmDrag = (e) => {
  if (e.pointerId !== bpmDragPid) return;
  bpmDragPid = null;
  if (synthBpmDrag.hasPointerCapture(e.pointerId)) synthBpmDrag.releasePointerCapture(e.pointerId);
};
synthBpmDrag.addEventListener('pointerup', endBpmDrag);
synthBpmDrag.addEventListener('pointercancel', endBpmDrag);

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
      syncCategoryTabs();
      populatePatternSelect();
    });
    catTabs.appendChild(btn);
  });
}

function syncCategoryTabs() {
  const tabs = catTabs.children;
  for (let i = 0; i < tabs.length; i++) {
    const active = i === selectedCategory;
    tabs[i].classList.toggle('active', active);
    tabs[i].setAttribute('aria-selected', String(active));
  }
}

function populatePatternSelect() {
  const list = PATTERNS.filter(p => p.cat === selectedCategory);
  patternSelect.innerHTML = '';
  const frag = document.createDocumentFragment();
  if (engine.customPatternName) {
    const customOpt = document.createElement('option');
    customOpt.value = '__custom__';
    customOpt.textContent = engine.customPatternName;
    customOpt.selected = true;
    frag.appendChild(customOpt);
  }
  const isLargeBach = selectedCategory === 0 && list.length > 99;
  for (let i = 0; i < list.length; i++) {
    const pat = list[i];
    const opt = document.createElement('option');
    opt.value = String(pat.id);
    opt.textContent = isLargeBach ? `${String(i + 1).padStart(4, '0')} · ${pat.name}` : pat.name;
    if (!engine.customPatternName && pat.id === engine.patternIndex) opt.selected = true;
    frag.appendChild(opt);
  }
  patternSelect.appendChild(frag);
}

patternSelect.addEventListener('change', () => {
  if (patternSelect.value === '__custom__') return;
  engine.selectPattern(Number(patternSelect.value));
});

async function handleMidiFile(file) {
  if (!file) return;
  try {
    const buf = await file.arrayBuffer();
    const parsed = parseMidiFile(buf, file.name);
    engine.loadCustomPattern(parsed);
    populatePatternSelect();
    if (!engine.seqRunning) await engine.startSequencer();
  } catch (err) {
    showTempLcd('Err', 'MIDI');
    console.warn('MIDI import error:', err);
  }
}

midiImportBtn.addEventListener('click', () => midiFileInput.click());
midiFileInput.addEventListener('change', () => {
  const file = midiFileInput.files && midiFileInput.files[0];
  midiFileInput.value = '';
  handleMidiFile(file);
});

synthDeck.addEventListener('dragover', (e) => {
  if (e.dataTransfer && Array.from(e.dataTransfer.types || []).includes('Files')) {
    e.preventDefault();
    synthDeck.classList.add('midi-drag-over');
  }
});
synthDeck.addEventListener('dragleave', () => synthDeck.classList.remove('midi-drag-over'));
synthDeck.addEventListener('drop', (e) => {
  synthDeck.classList.remove('midi-drag-over');
  const file = e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files[0];
  if (file && /\.(mid|midi)$/i.test(file.name)) {
    e.preventDefault();
    handleMidiFile(file);
  }
});

playPatchBtn.addEventListener('click', async () => {
  playPatchBtn.hidden = true;
  loadedFromShareHash = false;
  await engine.setPower(true);
  if (engine.mode === 'synth' && !engine.seqRunning) {
    await engine.startSequencer();
  }
});

patPrevBtn.addEventListener('click', (e) => {
  const step = e.shiftKey ? 32 : 1;
  engine.selectPattern(engine.patternIndex - step);
  const cat = PATTERNS[engine.patternIndex].cat;
  if (cat !== selectedCategory) {
    selectedCategory = cat;
    syncCategoryTabs();
    populatePatternSelect();
  } else {
    patternSelect.value = String(engine.patternIndex);
  }
});

patNextBtn.addEventListener('click', (e) => {
  const step = e.shiftKey ? 32 : 1;
  engine.selectPattern(engine.patternIndex + step);
  const cat = PATTERNS[engine.patternIndex].cat;
  if (cat !== selectedCategory) {
    selectedCategory = cat;
    syncCategoryTabs();
    populatePatternSelect();
  } else {
    patternSelect.value = String(engine.patternIndex);
  }
});

// Catalog Search, Favorites & Curated Sound Patches Dialog
let catalogFilter = 'all'; // 'all' | 'fav' | 0..4
const favoriteIds = new Set();
try {
  const savedFavs = JSON.parse(localStorage.getItem('bb_favs_v1') || '[]');
  if (Array.isArray(savedFavs)) savedFavs.forEach(id => { if (Number.isInteger(id)) favoriteIds.add(id); });
} catch {}

function saveFavorites() {
  try { localStorage.setItem('bb_favs_v1', JSON.stringify([...favoriteIds])); } catch {}
}

function buildCatalogPatches() {
  if (!catalogPatchesEl) return;
  catalogPatchesEl.innerHTML = '';
  for (const patch of SOUND_PATCHES) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'tactile-key patch-chip';
    btn.textContent = patch.name;
    btn.addEventListener('click', async () => {
      engine.applySoundPatch(patch);
      if (!engine.powerOn) await engine.setPower(true);
      if (!engine.seqRunning) await engine.startSequencer();
      updateAllUI();
      catalogDialog.close();
    });
    catalogPatchesEl.appendChild(btn);
  }
}

function buildCatalogFilters() {
  if (!catalogFiltersEl) return;
  const defs = [
    { key: 'all', label: 'ALL' },
    { key: 0, label: 'BACH' },
    { key: 1, label: 'CLASS' },
    { key: 2, label: 'IDM·TEC' },
    { key: 3, label: 'CHIP' },
    { key: 4, label: 'CINEMA' },
    { key: 'fav', label: '★' }
  ];
  catalogFiltersEl.innerHTML = '';
  for (const d of defs) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = `tactile-key cat-tab${catalogFilter === d.key ? ' active' : ''}`;
    btn.textContent = d.label;
    btn.addEventListener('click', () => {
      catalogFilter = d.key;
      buildCatalogFilters();
      renderCatalogList();
    });
    catalogFiltersEl.appendChild(btn);
  }
}

function renderCatalogList() {
  if (!catalogListEl) return;
  const q = (catalogSearchEl?.value || '').trim().toLowerCase();
  const matches = [];
  for (let i = 0; i < PATTERNS.length; i++) {
    const p = PATTERNS[i];
    if (catalogFilter === 'fav' && !favoriteIds.has(p.id)) continue;
    if (typeof catalogFilter === 'number' && p.cat !== catalogFilter) continue;
    if (q) {
      const numStr = String(p.id + 1).padStart(4, '0');
      if (!p.name.toLowerCase().includes(q) && !numStr.includes(q)) continue;
    }
    matches.push(p);
  }
  if (catalogCountEl) catalogCountEl.textContent = matches.length.toLocaleString();
  catalogListEl.innerHTML = '';
  const frag = document.createDocumentFragment();
  const limit = Math.min(matches.length, 140);
  for (let i = 0; i < limit; i++) {
    const p = matches[i];
    const row = document.createElement('div');
    row.className = `catalog-row${p.id === engine.patternIndex ? ' active' : ''}`;
    row.setAttribute('role', 'option');
    row.setAttribute('aria-selected', String(p.id === engine.patternIndex));

    const num = document.createElement('span');
    num.className = 'catalog-num';
    num.textContent = String(p.id + 1).padStart(4, '0');

    const name = document.createElement('span');
    name.className = 'catalog-name';
    name.textContent = p.name;

    const bpm = document.createElement('span');
    bpm.className = 'catalog-bpm';
    bpm.textContent = `${p.bpm}`;

    const fav = document.createElement('button');
    fav.type = 'button';
    const isFav = favoriteIds.has(p.id);
    fav.className = `catalog-fav${isFav ? ' is-fav' : ''}`;
    fav.textContent = isFav ? '★' : '☆';
    fav.setAttribute('aria-label', isFav ? 'Remove favorite' : 'Add favorite');
    fav.addEventListener('click', (ev) => {
      ev.stopPropagation();
      if (favoriteIds.has(p.id)) favoriteIds.delete(p.id);
      else favoriteIds.add(p.id);
      saveFavorites();
      renderCatalogList();
    });

    row.addEventListener('click', async () => {
      engine.selectPattern(p.id);
      selectedCategory = p.cat;
      syncCategoryTabs();
      populatePatternSelect();
      if (!engine.powerOn) await engine.setPower(true);
      if (!engine.seqRunning) await engine.startSequencer();
      catalogDialog.close();
    });

    row.append(num, name, bpm, fav);
    frag.appendChild(row);
  }
  catalogListEl.appendChild(frag);
}

function openCatalogDialog() {
  buildCatalogPatches();
  buildCatalogFilters();
  renderCatalogList();
  catalogDialog.showModal();
  catalogSearchEl?.focus();
}

catalogBtn?.addEventListener('click', openCatalogDialog);
catalogSearchEl?.addEventListener('input', renderCatalogList);
catalogDialog?.addEventListener('click', (e) => {
  if (e.target === catalogDialog) catalogDialog.close();
});

// Arpeggiator & Octave buttons
arpBtn.addEventListener('click', () => engine.cycleArpMode());
arpHoldBtn.addEventListener('click', () => engine.toggleArpLatch());
arpClrBtn.addEventListener('click', () => engine.clearArpLatch());
octDownBtn.addEventListener('click', () => {
  engine.setOctaveShift(engine.octaveShift - 1);
  showTempLcd(`${engine.octaveShift >= 0 ? ' ' : '-'}${Math.abs(engine.octaveShift)} `.slice(0, 3), 'OCT');
});
octUpBtn.addEventListener('click', () => {
  engine.setOctaveShift(engine.octaveShift + 1);
  showTempLcd(`${engine.octaveShift >= 0 ? ' ' : '-'}${Math.abs(engine.octaveShift)} `.slice(0, 3), 'OCT');
});

// ---------- 9. In-Scale / In-Sequence Multi-Touch & Glissando Braun Keyboard ----------
const NOTE_NAMES = ['C', 'C#', 'D', 'D#', 'E', 'F', 'F#', 'G', 'G#', 'A', 'A#', 'B'];
const NATURAL_PCS = new Set([0, 2, 4, 5, 7, 9, 11]);
const pianoKeyEls = new Map();
const pointerToNote = new Map(); // pointerId -> midiNote (supports multi-touch chords & finger glissando)
let currentKeyboardNaturals = [];
let currentKeyboardAccidentals = [];

function buildInScaleLayout(rawPitchClasses) {
  const pcs = rawPitchClasses && rawPitchClasses.size > 0 ? rawPitchClasses : NATURAL_PCS;
  const octOff = (engine.octaveShift || 0) * 12;

  // Primary octave C4..C5 shifted by octaveShift
  const natMidis = [];
  for (let m = 60 + octOff; m <= 72 + octOff; m++) {
    const pc = ((m % 12) + 12) % 12;
    if (pcs.has(pc) && NATURAL_PCS.has(pc)) natMidis.push(m);
  }
  if (natMidis.length < 5) {
    for (let m = 73 + octOff; m <= 79 + octOff && natMidis.length < 6; m++) {
      const pc = ((m % 12) + 12) % 12;
      if (pcs.has(pc) && NATURAL_PCS.has(pc)) natMidis.push(m);
    }
  }

  const minScan = Math.min(60 + octOff, (natMidis[0] ?? (60 + octOff)) - 1);
  const maxScan = Math.max(71 + octOff, natMidis[natMidis.length - 1] ?? (72 + octOff));
  let accMidis = [];
  for (let m = minScan; m <= maxScan; m++) {
    const pc = ((m % 12) + 12) % 12;
    if (pcs.has(pc) && !NATURAL_PCS.has(pc)) accMidis.push(m);
  }

  if (natMidis.length === 0) {
    const fallback = accMidis.length > 0 ? accMidis : [60, 62, 64, 67, 69];
    return {
      naturals: fallback.map((midi, idx) => ({ midi, label: NOTE_NAMES[midi % 12], seamIndex: idx })),
      accidentals: []
    };
  }

  // Deduplicate accidental pitch classes
  const seenAcc = new Set();
  accMidis = accMidis.filter((m) => {
    const pc = m % 12;
    if (seenAcc.has(pc)) return false;
    seenAcc.add(pc);
    return true;
  });

  const seenNat = new Set();
  const naturals = natMidis.map((midi, idx) => {
    const base = NOTE_NAMES[midi % 12];
    const label = seenNat.has(base) ? `${base}${Math.floor(midi / 12) - 1}` : base;
    seenNat.add(base);
    return { midi, label, seamIndex: idx };
  });

  // Group accidentals by insertion seam between naturals so multiple accidentals never overlap
  const buckets = new Map();
  for (const midi of accMidis) {
    let k = natMidis.findIndex((n) => n > midi);
    if (k === -1) k = natMidis.length;
    if (!buckets.has(k)) buckets.set(k, []);
    buckets.get(k).push(midi);
  }

  const accidentals = [];
  for (const [k, group] of buckets.entries()) {
    const count = group.length;
    group.forEach((midi, j) => {
      const offset = count === 1 ? 0 : (j - (count - 1) * 0.5) * 0.42;
      const seam = Math.max(0.35, Math.min(naturals.length - 0.35, k + offset));
      accidentals.push({ midi, label: NOTE_NAMES[midi % 12], seamIndex: seam });
    });
  }
  accidentals.sort((a, b) => a.midi - b.midi);
  return { naturals, accidentals };
}

function buildPiano() {
  const { naturals, accidentals } = buildInScaleLayout(engine.getPatternPitchClasses());
  currentKeyboardNaturals = naturals;
  currentKeyboardAccidentals = accidentals;

  pianoWrap.innerHTML = '';
  pianoKeyEls.clear();

  const natRow = document.createElement('div');
  natRow.className = 'piano-naturals';
  natRow.style.gridTemplateColumns = `repeat(${Math.max(1, naturals.length)}, minmax(0, 1fr))`;
  naturals.forEach((slot) => {
    natRow.appendChild(makePianoKey(slot.midi, slot.label, 'natural'));
  });
  pianoWrap.appendChild(natRow);

  if (accidentals.length > 0) {
    const accLayer = document.createElement('div');
    accLayer.className = 'piano-accidentals-overlay';
    const natCount = Math.max(1, naturals.length);
    const widthPct = Math.min(13.5, (100 / natCount) * 0.64);
    accidentals.forEach((slot) => {
      const key = makePianoKey(slot.midi, slot.label, 'accidental');
      const centerPct = (slot.seamIndex / natCount) * 100;
      key.style.left = `${Math.max(widthPct * 0.52, Math.min(100 - widthPct * 0.52, centerPct)).toFixed(2)}%`;
      key.style.width = `${widthPct.toFixed(2)}%`;
      accLayer.appendChild(key);
    });
    pianoWrap.appendChild(accLayer);
  }
  updateAllPianoKeysVisual();
}

function makePianoKey(midiNote, label, kind) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = `piano-key ${kind}`;
  btn.dataset.note = String(midiNote);
  btn.innerHTML = `<span class="latch-led" aria-hidden="true"></span><span>${label}</span>`;
  btn.addEventListener('keydown', (e) => {
    if ((e.key === 'Enter' || e.key === ' ') && !e.repeat) {
      e.preventDefault();
      if (engine.arpMode > 0 && engine.arpLatch) {
        engine.toggleArpLatchNote(midiNote);
      } else {
        engine.noteOn(midiNote, 0.85, true);
      }
    }
  });
  btn.addEventListener('keyup', (e) => {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      if (!(engine.arpMode > 0 && engine.arpLatch)) {
        engine.noteOff(midiNote, true);
      }
    }
  });
  pianoKeyEls.set(midiNote, btn);
  return btn;
}

function noteAtPoint(clientX, clientY) {
  const el = document.elementFromPoint(clientX, clientY);
  const keyBtn = el && el.closest ? el.closest('.piano-key') : null;
  return keyBtn ? Number(keyBtn.dataset.note) : null;
}

function refreshSinglePianoKeyVisual(note) {
  const btn = pianoKeyEls.get(note);
  if (!btn) return;
  let pointerHeld = false;
  for (const n of pointerToNote.values()) {
    if (n === note) { pointerHeld = true; break; }
  }
  const active = pointerHeld ||
    engine.activeStepNote === note ||
    engine.heldNotes.has(note) ||
    engine.directActiveNotes.has(note);
  btn.classList.toggle('playing', active);
  btn.classList.toggle('latched', engine.latchedNotes.has(note));
}

pianoWrap.addEventListener('pointerdown', (e) => {
  const note = noteAtPoint(e.clientX, e.clientY);
  if (note == null) return;
  e.preventDefault();
  pianoWrap.setPointerCapture(e.pointerId);
  if (engine.arpMode > 0 && engine.arpLatch) {
    pointerToNote.set(e.pointerId, note);
    engine.toggleArpLatchNote(note);
    refreshSinglePianoKeyVisual(note);
    return;
  }
  pointerToNote.set(e.pointerId, note);
  engine.noteOn(note, 0.85, true);
  refreshSinglePianoKeyVisual(note);
});

pianoWrap.addEventListener('pointermove', (e) => {
  if (!pointerToNote.has(e.pointerId)) return;
  const prev = pointerToNote.get(e.pointerId);
  const next = noteAtPoint(e.clientX, e.clientY);
  if (next === prev) return;
  if (engine.arpMode > 0 && engine.arpLatch) {
    pointerToNote.set(e.pointerId, next);
    if (next != null) engine.toggleArpLatchNote(next);
    if (prev != null) refreshSinglePianoKeyVisual(prev);
    if (next != null) refreshSinglePianoKeyVisual(next);
    return;
  }
  if (prev != null) {
    pointerToNote.set(e.pointerId, null);
    engine.noteOff(prev, true);
    refreshSinglePianoKeyVisual(prev);
  }
  if (next != null) {
    pointerToNote.set(e.pointerId, next);
    engine.noteOn(next, 0.85, true);
    refreshSinglePianoKeyVisual(next);
  }
});

function releasePianoPointer(e) {
  if (!pointerToNote.has(e.pointerId)) return;
  const prev = pointerToNote.get(e.pointerId);
  pointerToNote.delete(e.pointerId);
  if (pianoWrap.hasPointerCapture(e.pointerId)) {
    pianoWrap.releasePointerCapture(e.pointerId);
  }
  if (prev != null && !(engine.arpMode > 0 && engine.arpLatch)) {
    engine.noteOff(prev, true);
  }
  if (prev != null) refreshSinglePianoKeyVisual(prev);
}

pianoWrap.addEventListener('pointerup', releasePianoPointer);
pianoWrap.addEventListener('pointercancel', releasePianoPointer);

// Dynamic In-Scale Computer Keyboard -> Active Naturals (A..;) & Accidentals (W..P)
const NAT_KEY_ORDER = ['a', 's', 'd', 'f', 'g', 'h', 'j', 'k', 'l', ';'];
const ACC_KEY_ORDER = ['w', 'e', 't', 'y', 'u', 'o', 'p'];
const activeKeyNotes = new Map(); // keyChar -> midiNote

function resolveKeyMidi(k) {
  const ni = NAT_KEY_ORDER.indexOf(k);
  if (ni >= 0 && ni < currentKeyboardNaturals.length) return currentKeyboardNaturals[ni].midi;
  const ai = ACC_KEY_ORDER.indexOf(k);
  if (ai >= 0 && ai < currentKeyboardAccidentals.length) return currentKeyboardAccidentals[ai].midi;
  return null;
}

function releaseAllInputNotes() {
  activeKeyNotes.clear();
  pointerToNote.clear();
  engine.releaseAllManualNotes();
}

window.addEventListener('blur', releaseAllInputNotes);
document.addEventListener('visibilitychange', () => {
  if (document.hidden) releaseAllInputNotes();
});

window.addEventListener('keydown', (e) => {
  if (e.metaKey || e.ctrlKey || e.altKey) return;
  if (e.target.tagName === 'INPUT' || e.target.tagName === 'SELECT') return;
  if (e.shiftKey && e.key.toLowerCase() === 'b' && !e.repeat) {
    engine.setMode(engine.mode === 'brown' ? 'synth' : 'brown');
    return;
  }
  if (fxDialog.open || catalogDialog?.open) return;
  if (e.key === '/' && engine.mode === 'synth' && !e.repeat) {
    e.preventDefault();
    openCatalogDialog();
    return;
  }
  // Space toggles SEQ in BP32 mode or Power in BrownBlaster32 mode (unless a button is focused)
  if (e.code === 'Space' && !e.repeat && e.target.tagName !== 'BUTTON') {
    e.preventDefault();
    if (engine.mode === 'synth') engine.toggleSequencer();
    else engine.togglePower();
    return;
  }
  if (engine.mode !== 'synth') return;
  const k = e.key.toLowerCase();
  if (k === 'z' && !e.repeat) {
    engine.setOctaveShift(engine.octaveShift - 1);
    showTempLcd(`${engine.octaveShift >= 0 ? ' ' : '-'}${Math.abs(engine.octaveShift)} `.slice(0, 3), 'OCT');
    return;
  }
  if (k === 'x' && !e.repeat) {
    engine.setOctaveShift(engine.octaveShift + 1);
    showTempLcd(`${engine.octaveShift >= 0 ? ' ' : '-'}${Math.abs(engine.octaveShift)} `.slice(0, 3), 'OCT');
    return;
  }
  if (!activeKeyNotes.has(k)) {
    const note = resolveKeyMidi(k);
    if (note != null) {
      activeKeyNotes.set(k, note);
      if (engine.arpMode > 0 && engine.arpLatch) {
        engine.toggleArpLatchNote(note);
      } else {
        engine.noteOn(note, 0.85, true);
      }
      refreshSinglePianoKeyVisual(note);
    }
  }
});

window.addEventListener('keyup', (e) => {
  const k = e.key.toLowerCase();
  if (activeKeyNotes.has(k)) {
    const note = activeKeyNotes.get(k);
    activeKeyNotes.delete(k);
    if (!(engine.arpMode > 0 && engine.arpLatch)) {
      engine.noteOff(note, true);
    }
    refreshSinglePianoKeyVisual(note);
  }
});

// ---------- 10. FX/OUT Native Modal Dialog (11 Reorderable FX + Web MIDI) ----------
fxOutBtn.addEventListener('click', () => {
  renderFXList();
  updateMidiUI(true);
  fxDialog.showModal();
});

let dragSrcIdx = -1;

function renderFXList() {
  fxList.innerHTML = '';
  engine.fxChain.forEach((fx, idx) => {
    const card = document.createElement('div');
    card.className = `fx-card${fx.enabled ? ' enabled' : ''}`;
    card.dataset.index = String(idx);

    const top = document.createElement('div');
    top.className = 'fx-card-top';

    const title = document.createElement('div');
    title.className = 'fx-card-title';
    const handle = document.createElement('span');
    handle.className = 'fx-drag-handle';
    handle.setAttribute('aria-hidden', 'true');
    handle.textContent = '⋮⋮';
    // Only enable HTML5 card drag when grabbing the drag handle so knob drags never collide
    handle.addEventListener('pointerdown', () => { card.draggable = true; });
    handle.addEventListener('pointerup', () => { card.draggable = false; });

    const nameSpan = document.createElement('span');
    nameSpan.textContent = fx.name;
    title.append(handle, nameSpan);

    card.addEventListener('dragstart', (e) => {
      dragSrcIdx = idx;
      card.classList.add('dragging');
      e.dataTransfer.effectAllowed = 'move';
    });
    card.addEventListener('dragend', () => {
      card.draggable = false;
      card.classList.remove('dragging');
    });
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
    togBtn.setAttribute('aria-pressed', String(fx.enabled));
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

      const defFX = FX_DEFS.find((d) => d.id === fx.id);
      bindRotaryKnob(
        knob,
        () => engine.fxChain[idx][pKeys[kIdx]],
        (v) => {
          engine.setFXParam(idx, kIdx, v);
          setKnobAngle(knob, v, !engine.fxChain[idx].enabled);
        },
        null,
        null,
        defFX ? () => {
          const dv = defFX.defaults[kIdx];
          engine.setFXParam(idx, kIdx, dv);
          setKnobAngle(knob, dv, !engine.fxChain[idx].enabled);
        } : null,
        `fx:${fx.id}:${kIdx}`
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
  updateMidiUI(true);
});

midiLearnBtn.addEventListener('click', () => {
  engine.toggleMidiLearn();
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

function updateMidiUI(forcePorts = false) {
  if (engine.midiAccess) {
    midiStatus.textContent = `${engine.midiInputs.length} in · ${engine.midiOutputs.length} out`;
    midiOutSelect.disabled = engine.midiOutputs.length === 0;
    const sig = engine.midiOutputs.map(o => `${o.id}:${o.name}`).join('|');
    if (forcePorts || sig !== lastMidiOutPortsSignature) {
      lastMidiOutPortsSignature = sig;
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
    } else if (midiOutSelect.value !== engine.selectedMidiOutId) {
      midiOutSelect.value = engine.selectedMidiOutId;
    }
  }
  midiOutToggle.textContent = engine.midiOutEnabled ? 'OUT ON' : 'OUT OFF';
  midiOutToggle.classList.toggle('active', engine.midiOutEnabled);
  midiOutToggle.setAttribute('aria-pressed', String(engine.midiOutEnabled));
  midiLearnBtn.classList.toggle('active', engine.midiLearnArmed);
  midiLearnBtn.setAttribute('aria-pressed', String(engine.midiLearnArmed));
  midiLearnBtn.textContent = engine.midiLearnArmed
    ? (engine.midiLearnTarget ? 'MOVE CC...' : 'TOUCH KNOB')
    : 'MIDI LEARN';
  clockSeg.querySelectorAll('button[data-clock]').forEach((btn) => {
    const active = Number(btn.dataset.clock) === engine.clockMode;
    btn.classList.toggle('active', active);
    btn.setAttribute('aria-pressed', String(active));
  });
}

// ---------- 11. Targeted UI State Sync & On-Demand rAF Loop ----------
function updateVolumeKnobsUI() {
  const displayVol = engine.powerOn ? engine.volume : 0;
  setKnobAngle(volumeKnob, displayVol, !engine.powerOn);
  setKnobAngle(synthVolumeKnob, displayVol, !engine.powerOn);
}

function updateTimerUI() {
  const sec = engine.sleepRemainingSec;
  if (sec > 0) {
    const mm = String(Math.floor(sec / 60)).padStart(2, '0');
    const ss = String(sec % 60).padStart(2, '0');
    renderSevenSeg(timerSegSvg, `${mm}${ss}`, true);
  } else {
    renderSevenSeg(timerSegSvg, '----', true);
  }
  timerButtons.querySelectorAll('button[data-min]').forEach((btn) => {
    btn.classList.toggle('active', sec > 0 && Number(btn.dataset.min) === engine.sleepPresetMin);
  });
}

function updateSynthLcdReadout() {
  if (temporaryLcdOverride) {
    renderSevenSeg(synthSegSvg, temporaryLcdOverride.text, false);
    synthLcdUnit.textContent = temporaryLcdOverride.unit;
  } else if (engine.clockMode === 2) {
    renderSevenSeg(synthSegSvg, 'EXt', false);
    synthLcdUnit.textContent = 'EXT';
  } else {
    renderSevenSeg(synthSegSvg, String(engine.bpm).padStart(3, ' '), false);
    synthLcdUnit.textContent = 'BPM';
  }
}

function updateAllPianoKeysVisual() {
  pianoKeyEls.forEach((_, note) => refreshSinglePianoKeyVisual(note));
}

function updateSynthUI() {
  const badge = engine.getActiveEngineBadge();
  synthEngineBadge.textContent = badge.tag;
  synthEngineName.textContent = badge.name;
  enginePrevBtn.hidden = !badge.hasSubEngines;
  engineNextBtn.hidden = !badge.hasSubEngines;

  const labels = engine.getActiveKnobLabels();
  synthKnobEls.forEach((item, idx) => {
    if (item.lbl.textContent !== labels[idx]) {
      item.lbl.textContent = labels[idx];
      item.knob.setAttribute('aria-label', labels[idx]);
    }
    setKnobAngle(item.knob, engine[item.key], !engine.powerOn);
  });

  updateSynthLcdReadout();

  seqBtn.classList.toggle('active', engine.seqRunning);
  seqBtn.setAttribute('aria-pressed', String(engine.seqRunning));
  kerfBtn.classList.toggle('active', engine.synthMode === 'kerf');
  hairBtn.classList.toggle('hair-active', engine.synthMode === 'hair');
  eightbitBtn.classList.toggle('active', engine.synthMode === 'eightbit');

  arpModeLabel.textContent = ARP_MODES[engine.arpMode];
  arpBtn.classList.toggle('active', engine.arpMode > 0);
  arpHoldBtn.classList.toggle('active', engine.arpLatch);
  arpHoldBtn.setAttribute('aria-pressed', String(engine.arpLatch));

  updateAllPianoKeysVisual();
}

function updateModeChrome() {
  const isSynth = engine.mode === 'synth';
  appEl.dataset.mode = engine.mode;
  wordmarkEl.textContent = isSynth ? 'BP32' : 'BrownBlaster32';
  document.title = isSynth ? 'BP32' : 'BrownBlaster32';
  brownDeck.hidden = isSynth;
  synthDeck.hidden = !isSynth;
  resetBtn.hidden = isSynth;
  playPatchBtn.hidden = !(loadedFromShareHash && isSynth && !engine.powerOn);
  modeToggleBtn.textContent = isSynth ? 'EQ' : 'SYNTH';
  modeToggleBtn.classList.toggle('active', isSynth);
  modeToggleBtn.setAttribute(
    'aria-label',
    isSynth ? 'EQ — Switch to BrownBlaster32 equalizer' : 'SYNTH — Switch to BP32 synthesizer'
  );
  document.documentElement.classList.remove('init-synth');
}

function updateAllUI() {
  updateModeChrome();
  updateVolumeKnobsUI();
  syncAllFadersFromEngine();
  updateTimerUI();
  updateSynthUI();
  updateMidiUI(false);
  ensureVisualLoop();
}

// Targeted O(1) event subscription — zero DOM thrashing during sequencer steps or knob drags
engine.subscribe((event, _, detail) => {
  switch (event) {
    case 'step':
      if (detail) {
        if (detail.prevNote != null) refreshSinglePianoKeyVisual(detail.prevNote);
        if (detail.note != null) refreshSinglePianoKeyVisual(detail.note);
      }
      break;
    case 'note':
    case 'arp':
      arpModeLabel.textContent = ARP_MODES[engine.arpMode];
      arpBtn.classList.toggle('active', engine.arpMode > 0);
      arpHoldBtn.classList.toggle('active', engine.arpLatch);
      arpHoldBtn.setAttribute('aria-pressed', String(engine.arpLatch));
      pianoKeyEls.forEach((_, note) => refreshSinglePianoKeyVisual(note));
      break;
    case 'band':
      if (detail && faderInputs[detail.index]) {
        syncSingleFaderDOM(faderInputs[detail.index], detail.db);
      }
      break;
    case 'bands':
      syncAllFadersFromEngine();
      break;
    case 'volume':
    case 'power':
      if (engine.powerOn) {
        loadedFromShareHash = false;
        playPatchBtn.hidden = true;
      }
      updateVolumeKnobsUI();
      if (engine.mode === 'synth') updateSynthUI();
      updateTimerUI();
      drawScopeFrame();
      ensureVisualLoop();
      break;
    case 'timer':
      updateTimerUI();
      break;
    case 'bpm':
    case 'swing':
    case 'turing':
      updateSynthLcdReadout();
      break;
    case 'pattern':
      buildPiano();
      updateSynthUI();
      ensureVisualLoop();
      break;
    case 'synth':
      buildPiano();
      updateSynthUI();
      ensureVisualLoop();
      break;
    case 'seq':
      updateSynthUI();
      ensureVisualLoop();
      break;
    case 'midi':
      updateMidiUI(false);
      updateSynthLcdReadout();
      break;
    case 'record':
      recBtn.classList.toggle('recording', engine.isRecording);
      recBtn.setAttribute('aria-pressed', String(engine.isRecording));
      recBtn.title = engine.isRecording ? 'Stop recording and save WAV' : 'Record lossless stereo WAV';
      break;
    case 'patch':
      selectedCategory = PATTERNS[engine.patternIndex].cat;
      syncCategoryTabs();
      populatePatternSelect();
      buildPiano();
      updateAllUI();
      break;
    case 'fxParam':
    case 'fx':
      break;
    default:
      updateAllUI();
      break;
  }
});

// Retina DPR Oscilloscope Frame + On-Demand Spectrum / Scope Animation Loop
function drawScopeFrame() {
  if (engine.mode !== 'synth') return;
  const rect = synthScopeCanvas.getBoundingClientRect();
  const dpr = window.devicePixelRatio || 1;
  const cssW = rect.width > 20 ? rect.width : 280;
  const cssH = rect.height > 12 ? rect.height : 54;
  const targetW = Math.round(cssW * dpr);
  const targetH = Math.round(cssH * dpr);
  if (synthScopeCanvas.width !== targetW || synthScopeCanvas.height !== targetH) {
    synthScopeCanvas.width = targetW;
    synthScopeCanvas.height = targetH;
  }

  const ctx = synthScopeCanvas.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, cssW, cssH);

  const isDark = getCurrentScheme() === 'dark';
  ctx.strokeStyle = isDark ? 'rgba(217, 230, 214, 0.88)' : 'rgba(28, 32, 27, 0.82)';
  ctx.lineWidth = 1.8;
  ctx.lineJoin = 'round';
  ctx.beginPath();
  const s = engine.scopeSamples;
  for (let i = 0; i < s.length; i++) {
    const x = (i / (s.length - 1)) * cssW;
    const y = cssH * 0.5 - Math.max(-1, Math.min(1, s[i] * 2.1)) * (cssH * 0.42);
    if (i === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  }
  ctx.stroke();

  // Vintage hairline 32-step playhead indicator along bottom edge of LCD scope
  const totalSteps = Math.max(1, engine.workingNotes.length);
  const stepW = cssW / totalSteps;
  const barY = cssH - 3.5;
  for (let i = 0; i < totalSteps; i++) {
    const hasNote = engine.workingNotes[i] != null;
    const isCur = engine.seqRunning && ((engine.seqStep - 1 + totalSteps) % totalSteps) === i;
    if (!hasNote && !isCur) continue;
    ctx.fillStyle = isCur
      ? (isDark ? 'rgba(240, 93, 38, 0.95)' : 'rgba(232, 84, 30, 0.95)')
      : (isDark ? 'rgba(217, 230, 214, 0.28)' : 'rgba(28, 32, 27, 0.28)');
    ctx.fillRect(i * stepW + 0.6, barY, Math.max(1.5, stepW - 1.4), isCur ? 3.0 : 2.0);
  }
}

function drawSpectrumFrame() {
  const dpr = window.devicePixelRatio || 1;
  const rect = spectrumCanvas.getBoundingClientRect();
  if (rect.width <= 0 || rect.height <= 0) return false;

  const targetW = Math.round(rect.width * dpr);
  const targetH = Math.round(rect.height * dpr);
  if (spectrumCanvas.width !== targetW || spectrumCanvas.height !== targetH) {
    spectrumCanvas.width = targetW;
    spectrumCanvas.height = targetH;
  }
  const ctx = spectrumCanvas.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, rect.width, rect.height);

  const { points: pts, active } = engine.getSpectrumPoints();
  if (!active && !engine.powerOn) return false;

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
  return active;
}

function tickVisuals() {
  rafId = 0;
  let keepRunning = false;
  if (engine.mode === 'brown' && spectrumVisible) {
    keepRunning = drawSpectrumFrame();
  } else if (engine.mode === 'synth') {
    drawScopeFrame();
    keepRunning = engine.powerOn;
  }
  if (keepRunning) {
    rafId = requestAnimationFrame(tickVisuals);
  }
}

function ensureVisualLoop() {
  const shouldRun =
    (engine.mode === 'brown' && spectrumVisible) ||
    (engine.mode === 'synth' && engine.powerOn);
  if (shouldRun && !rafId) {
    rafId = requestAnimationFrame(tickVisuals);
  }
}

// Redraw Retina canvases cleanly on resize / orientation change
if (typeof ResizeObserver !== 'undefined') {
  const ro = new ResizeObserver(() => {
    drawSpeakerGrille();
    if (engine.mode === 'synth') drawScopeFrame();
    ensureVisualLoop();
  });
  ro.observe(grilleBtn);
  ro.observe(synthScopeCanvas);
}

// Initialize
selectedCategory = PATTERNS[engine.patternIndex].cat;
buildFaders();
buildVolumeTicks();
buildSynthKnobs();
buildCategoryTabs();
populatePatternSelect();
buildPiano();
updateAllUI();
drawSpeakerGrille();
drawScopeFrame();

// Register offline PWA service worker (HTTPS / localhost only)
if ('serviceWorker' in navigator && (window.location.protocol === 'https:' || window.location.hostname === '127.0.0.1' || window.location.hostname === 'localhost')) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('./sw.js').catch(() => {});
  });
}
