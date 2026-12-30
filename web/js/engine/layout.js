// Sheet layout. Pure Latin paragraphs keep the typewriter cell grid. Every other script wraps
// by real shaped width so the line fills the sheet up to the far margin.
import { isNewline, isSpace } from './glyph.js';

const RTL_RE = /[\u0590-\u08FF\uFB1D-\uFDFF\uFE70-\uFEFF]|\uD802[\uDC00-\uDFFF]|\uD83A[\uDC00-\uDFFF]/;

export function width(g) {
  if (isNewline(g)) return 0;
  const cp = g.c.codePointAt(0);
  const wide = cp >= 0x1f000 || (cp >= 0x2600 && cp <= 0x27bf) || (cp >= 0x1100 && cp <= 0x115f) || (cp >= 0x2e80 && cp <= 0xa4cf) ||
    (cp >= 0xac00 && cp <= 0xd7a3) || (cp >= 0xf900 && cp <= 0xfaff) || (cp >= 0xfe30 && cp <= 0xfe4f) || (cp >= 0xff00 && cp <= 0xff60) ||
    (cp >= 0xffe0 && cp <= 0xffe6) || cp >= 0x20000;
  return wide ? 2 : 1;
}

export function isRtlChar(ch) { return RTL_RE.test(ch); }

export function glyphText(g) {
  if (g.s && g.o != null) return g.o;
  return g.c;
}

function latinOnly(glyphs, from, to) {
  for (let i = from; i < to; i++) {
    const t = glyphs[i].c;
    if (t === '\n') continue;
    for (const ch of t) {
      const cp = ch.codePointAt(0);
      if (isRtlChar(ch)) return false;
      if (cp > 0x024f && cp !== 0x200c && cp !== 0x200d) return false;
    }
  }
  return true;
}

function paragraphRtl(glyphs, from, to) {
  for (let i = from; i < to; i++) if (isRtlChar(glyphs[i].c)) return true;
  return false;
}

function runText(glyphs, from, to) {
  let s = '';
  for (let i = from; i < to; i++) if (!isNewline(glyphs[i])) s += glyphText(glyphs[i]);
  return s;
}

/**
 * @param {number} columns monospace cell count (Latin grid, and the fallback when nothing measures)
 * @param {object} [opts]
 * @param {number} [opts.lineWidth]
 * @param {number} [opts.cell]
 * @param {(text: string, rtl: boolean) => number} [opts.measure]
 */
export function sheetLayout(glyphs, columns, cursor = glyphs.length, opts = {}) {
  const cpl = Math.max(1, columns);
  const cell = opts.cell > 0 ? opts.cell : 1;
  const lineWidth = opts.lineWidth > 0 ? opts.lineWidth : cpl * cell;
  const measure = typeof opts.measure === 'function' ? opts.measure : null;
  const n = glyphs.length;
  const rows = new Int32Array(n), cols = new Int32Array(n), widths = new Int32Array(n);
  const xs = new Float32Array(n), ws = new Float32Array(n), rtlAt = new Uint8Array(n);
  for (let i = 0; i < n; i++) widths[i] = width(glyphs[i]);

  let row = 0;
  let i = 0;
  let lastMeasured = false;
  while (i < n) {
    let pEnd = i;
    while (pEnd < n && !isNewline(glyphs[pEnd])) pEnd++;
    const rtl = paragraphRtl(glyphs, i, pEnd);
    const useMeasure = !!(measure && !latinOnly(glyphs, i, pEnd));
    lastMeasured = useMeasure;
    if (!useMeasure) row = layoutCells(glyphs, i, pEnd, cpl, cell, rows, cols, widths, xs, ws, rtlAt, rtl, row);
    else row = layoutMeasured(glyphs, i, pEnd, lineWidth, measure, rtl, rows, cols, xs, ws, rtlAt, row);
    if (pEnd < n) {
      rows[pEnd] = row; cols[pEnd] = 0; xs[pEnd] = 0; ws[pEnd] = 0; rtlAt[pEnd] = rtl ? 1 : 0;
      row += 1;
      i = pEnd + 1;
    } else i = pEnd;
  }

  const c = Math.min(Math.max(cursor, 0), n);
  let cr, cc, cx;
  if (n === 0) {
    cr = 0; cc = 0; cx = 0;
  } else if (c < n) {
    cr = rows[c]; cc = cols[c];
    cx = caretAt(glyphs, rows, xs, ws, rtlAt, c, lineWidth);
  } else if (isNewline(glyphs[n - 1])) {
    cr = rows[n - 1] + 1; cc = 0;
    cx = rtlAt[n - 1] ? lineWidth : 0;
  } else {
    const rtl = !!rtlAt[n - 1];
    const used = rtl ? lineWidth - xs[n - 1] : xs[n - 1] + ws[n - 1];
    const limit = lastMeasured ? lineWidth : cpl * cell;
    if (used >= limit - 0.05) {
      cr = rows[n - 1] + 1; cc = 0; cx = rtl ? lineWidth : 0;
    } else {
      cr = rows[n - 1];
      cc = cols[n - 1] + widths[n - 1];
      cx = rtl ? xs[n - 1] : xs[n - 1] + ws[n - 1];
    }
  }

  return {
    columns: cpl, rows, cols, widths, xs, ws, rtlAt,
    cursorRow: cr, cursorCol: cc, cursorX: cx,
    rowCount: Math.max(n ? rows[n - 1] : 0, cr) + 1,
    lineWidth, cell, measured: !!measure,
  };
}

function layoutCells(glyphs, from, to, cpl, cell, rows, cols, widths, xs, ws, rtlAt, rtl, row) {
  let col = 0;
  let i = from;
  while (i < to) {
    if (isSpace(glyphs[i])) {
      placeCell(i, row, col, 1, cell, rows, cols, xs, ws, rtlAt, rtl);
      col += 1; i += 1;
    } else {
      let j = i, wl = 0;
      while (j < to && !isSpace(glyphs[j])) { wl += widths[j]; j += 1; }
      if (col > 0 && col + wl > cpl && wl <= cpl) { row += 1; col = 0; }
      for (let k = i; k < j; k++) {
        if (col + widths[k] > cpl && col > 0) { row += 1; col = 0; }
        placeCell(k, row, col, widths[k], cell, rows, cols, xs, ws, rtlAt, rtl);
        col += widths[k];
      }
      i = j;
    }
  }
  return row;
}

function placeCell(i, row, col, w, cell, rows, cols, xs, ws, rtlAt, rtl) {
  rows[i] = row; cols[i] = col; rtlAt[i] = rtl ? 1 : 0;
  xs[i] = col * cell; ws[i] = w * cell;
}

function layoutMeasured(glyphs, from, to, lineWidth, measure, rtl, rows, cols, xs, ws, rtlAt, row) {
  const words = [];
  let cur = [];
  for (let i = from; i < to; i++) {
    if (isSpace(glyphs[i])) { cur.push(i); words.push(cur); cur = []; }
    else {
      if (cur.length && isSpace(glyphs[cur[cur.length - 1]])) { words.push(cur); cur = []; }
      cur.push(i);
    }
  }
  if (cur.length) words.push(cur);

  let line = [];
  const flush = () => {
    placeMeasured(glyphs, line, lineWidth, measure, rtl, rows, cols, xs, ws, rtlAt, row);
    row += 1;
    line = [];
  };
  const lineText = (extra) => {
    const idx = extra ? line.concat(extra) : line;
    if (!idx.length) return '';
    return runText(glyphs, idx[0], idx[idx.length - 1] + 1);
  };

  for (const word of words) {
    const solid = word.filter((k) => !isSpace(glyphs[k]));
    const wordW = solid.length ? measure(solid.map((k) => glyphText(glyphs[k])).join(''), rtl) : 0;
    const currentW = line.length ? measure(lineText(), rtl) : 0;
    if (line.length && solid.length && currentW + wordW > lineWidth + 0.5 && wordW <= lineWidth + 0.5) flush();
    if (wordW > lineWidth + 0.5) {
      for (const k of word) {
        if (line.length && !isSpace(glyphs[k])) {
          const w = measure(lineText([k]), rtl);
          if (w > lineWidth + 0.5) flush();
        }
        line.push(k);
      }
    } else {
      for (const k of word) line.push(k);
    }
  }
  if (line.length || from === to) {
    placeMeasured(glyphs, line, lineWidth, measure, rtl, rows, cols, xs, ws, rtlAt, row);
  }
  return row;
}

function placeMeasured(glyphs, line, lineWidth, measure, rtl, rows, cols, xs, ws, rtlAt, row) {
  if (!line.length) return;
  const prefixes = [0];
  let built = '';
  for (let n = 0; n < line.length; n++) {
    built += glyphText(glyphs[line[n]]);
    prefixes.push(measure(built, rtl));
  }
  for (let n = 0; n < line.length; n++) {
    const i = line[n];
    const adv = Math.max(0, prefixes[n + 1] - prefixes[n]);
    rows[i] = row;
    cols[i] = n;
    rtlAt[i] = rtl ? 1 : 0;
    ws[i] = adv;
    xs[i] = rtl ? lineWidth - prefixes[n + 1] : prefixes[n];
  }
}

/** Caret x, relative to the left edge of the text area, before glyph `cursor`. */
function caretAt(glyphs, rows, xs, ws, rtlAt, cursor, lineWidth) {
  if (cursor >= glyphs.length) return 0;
  if (isNewline(glyphs[cursor])) {
    // Caret on a newline sits at the end of the previous content on that row, or the start margin.
    return rtlAt[cursor] ? lineWidth : 0;
  }
  if (rtlAt[cursor]) return xs[cursor] + ws[cursor];
  return xs[cursor];
}

/**
 * Nearest cursor for a tap. `x` is relative to the text-area left edge.
 * `row` is the visual row under the tap.
 */
export function hitCursor(glyphs, layout, x, row) {
  const n = glyphs.length;
  if (!n) return 0;
  if (row >= layout.rowCount) return n;
  const r = Math.max(0, row);
  let first = -1, last = -1;
  for (let i = 0; i < n; i++) {
    if (isNewline(glyphs[i])) continue;
    if (layout.rows[i] === r) { if (first < 0) first = i; last = i; }
  }
  if (first < 0) {
    if (r <= 0) return 0;
    for (let i = 0; i < n; i++) if (isNewline(glyphs[i]) && layout.rows[i] === r - 1) return Math.min(i + 1, n);
    return n;
  }
  const rtl = !!layout.rtlAt[first];
  let best = first, bestD = Infinity;
  const consider = (cursor, cx) => {
    const d = Math.abs(x - cx);
    if (d < bestD) { bestD = d; best = cursor; }
  };
  consider(first, rtl ? layout.xs[first] + layout.ws[first] : layout.xs[first]);
  for (let i = first; i <= last; i++) {
    const after = i + 1;
    const cx = rtl ? layout.xs[i] : layout.xs[i] + layout.ws[i];
    consider(after, cx);
  }
  // A tap past the end of the line lands at the end of that line.
  const endCursor = last + 1;
  const endX = rtl ? layout.xs[last] : layout.xs[last] + layout.ws[last];
  if (rtl ? x < endX : x > endX) return endCursor;
  return Math.min(best, n);
}

/** Columns-equivalent progress of the caret, used by the margin bell when layout is measured. */
export function marginProgress(layout) {
  const span = layout.lineWidth || 1;
  if (layout.cursorX == null) return 0;
  // RTL caret travels from the right; progress is how far it has moved toward the left margin.
  const rtl = layout.cursorRow >= 0 && layout.rtlAt && [...layout.rtlAt].some(Boolean) && layout.cursorX < span * 0.999 && layout.cursorCol > 0;
  void rtl;
  return layout.cursorX;
}
