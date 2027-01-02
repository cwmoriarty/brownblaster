// Minimal zero-dependency Standard MIDI File (.mid Type 0 & Type 1) parser
// Quantizes the first 32 or 64 sixteenth-note steps into { name, bpm, notes, bass } locally in the browser.

function readVLQ(view, state, limit = view.byteLength) {
  let val = 0;
  for (let i = 0; i < 4; i++) {
    if (state.off >= limit) return val;
    const b = view.getUint8(state.off++);
    val = (val << 7) | (b & 0x7F);
    if ((b & 0x80) === 0) break;
  }
  return val;
}

export function parseMidiFile(arrayBuffer, fileName = 'Imported MIDI') {
  const view = new DataView(arrayBuffer);
  if (view.byteLength < 14) throw new Error('File too small to be a MIDI file.');
  const magic = String.fromCharCode(view.getUint8(0), view.getUint8(1), view.getUint8(2), view.getUint8(3));
  if (magic !== 'MThd') throw new Error('Invalid MIDI header (missing MThd).');

  const headerLen = view.getUint32(4, false);
  if (headerLen < 6 || 8 + headerLen > view.byteLength) {
    throw new Error('Invalid MIDI header length.');
  }
  const trackCount = view.getUint16(10, false);
  const division = view.getUint16(12, false);
  if (division & 0x8000) throw new Error('SMPTE timecode MIDI files are not supported.');
  const ticksPerBeat = Math.max(1, division);

  let off = 8 + headerLen;
  let bpm = 120;
  const noteEvents = []; // { tick, note, vel }

  for (let t = 0; t < trackCount && off + 8 <= view.byteLength; t++) {
    const tMagic = String.fromCharCode(view.getUint8(off), view.getUint8(off + 1), view.getUint8(off + 2), view.getUint8(off + 3));
    const tLen = view.getUint32(off + 4, false);
    off += 8;
    const trackEnd = Math.min(view.byteLength, off + tLen);
    if (tMagic !== 'MTrk') {
      off = trackEnd;
      continue;
    }

    const st = { off };
    let tick = 0;
    let runningStatus = 0;

    while (st.off < trackEnd) {
      tick += readVLQ(view, st, trackEnd);
      if (st.off >= trackEnd) break;
      let status = view.getUint8(st.off);
      if (status < 0x80) {
        if (runningStatus === 0) {
          st.off++;
          continue;
        }
        status = runningStatus;
      } else {
        st.off++;
        runningStatus = status < 0xF0 ? status : 0;
      }

      if (status === 0xFF) {
        if (st.off >= trackEnd) break;
        const metaType = view.getUint8(st.off++);
        const len = readVLQ(view, st, trackEnd);
        if (metaType === 0x51 && len === 3 && st.off + 3 <= trackEnd) {
          const usPerBeat = (view.getUint8(st.off) << 16) | (view.getUint8(st.off + 1) << 8) | view.getUint8(st.off + 2);
          if (usPerBeat > 0) bpm = Math.min(220, Math.max(40, Math.round(60000000 / usPerBeat)));
        }
        st.off = Math.min(trackEnd, st.off + len);
      } else if (status === 0xF0 || status === 0xF7) {
        const len = readVLQ(view, st, trackEnd);
        st.off = Math.min(trackEnd, st.off + len);
      } else {
        const cmd = status & 0xF0;
        const ch = status & 0x0F;
        if (cmd === 0xC0 || cmd === 0xD0) {
          st.off = Math.min(trackEnd, st.off + 1);
        } else {
          const d1 = st.off < trackEnd ? view.getUint8(st.off++) : 0;
          const d2 = st.off < trackEnd ? view.getUint8(st.off++) : 0;
          // Ignore GM percussion channel 10 (index 9)
          if (cmd === 0x90 && d2 > 0 && ch !== 9) {
            noteEvents.push({ tick, note: d1, vel: d2 });
          }
        }
      }
    }
    off = trackEnd;
  }

  if (noteEvents.length === 0) throw new Error('No pitched notes found in MIDI file.');

  noteEvents.sort((a, b) => a.tick - b.tick);
  const firstTick = noteEvents[0].tick;
  const ticksPer16th = ticksPerBeat / 4.0;
  const maxStep = Math.round((noteEvents[noteEvents.length - 1].tick - firstTick) / ticksPer16th);
  const stepCount = maxStep >= 32 ? 64 : 32;

  const notes = new Array(stepCount).fill(null);
  const bass = new Array(stepCount).fill(null);

  for (const ev of noteEvents) {
    const step = Math.round((ev.tick - firstTick) / ticksPer16th);
    if (step < 0 || step >= stepCount) continue;
    // Highest simultaneous note -> lead melody; lowest (< C4) -> bass
    if (ev.note < 57) {
      if (bass[step] == null || ev.note < bass[step]) bass[step] = ev.note;
    } else {
      if (notes[step] == null || ev.note > notes[step]) notes[step] = ev.note;
    }
  }

  // Fallback if all notes were below 57
  if (notes.every((n) => n == null)) {
    for (let i = 0; i < stepCount; i++) {
      notes[i] = bass[i] != null ? bass[i] + 12 : null;
      bass[i] = null;
    }
  }

  const cleanName = fileName.replace(/\.[^.]+$/, '').slice(0, 28) || 'MIDI Import';
  return { name: `MIDI · ${cleanName}`, bpm, notes, bass };
}
