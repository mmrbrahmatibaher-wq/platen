// Port of domain/TypewriterEngine.kt — the pure typewriter model shared by the whole app.
import * as Graphemes from './graphemes.js';
import { CorrectionMode, TypeEvent, glyph, isNewline, isSpace } from './glyph.js';
import { sheetLayout } from './layout.js';

export const MAX_ACTIVE = 3000;
export const OVERSTRIKE = '\u25A0';
export const MARGIN_SHARE = 0.85;
export const bellFor = (columns) => (columns >= 12 ? Math.ceil(columns * MARGIN_SHARE) : 0);

export class TypewriterEngine {
  constructor(initial = [], limit = MAX_ACTIVE) {
    this.limit = limit;
    this.list = [];
    this.mode = CorrectionMode.STRIKE;
    this._columns = 40;
    this.bellColumn = 0;
    this.cursor = 0;
    /** Optional shaped-width measurer and line width, set by the stage. */
    this.measure = null;
    this.lineWidth = 0;
    this.cell = 1;
    this.reset(initial);
  }
  get columns() { return this._columns; }
  set columns(v) { this._columns = Math.max(1, v); }
  get glyphs() { return this.list.map((g) => ({ ...g })); }
  get size() { return this.list.length; }
  get activeCount() { return this.list.length; }
  get isFull() { return this.list.length >= this.limit; }

  reset(glyphs) {
    this.list = [];
    for (const g of glyphs) if (g.c && g.c.length > 0) this.list.push({ ...g });
    this.cursor = this.list.length;
  }

  setCursor(index) {
    this.cursor = Math.min(Math.max(index | 0, 0), this.list.length);
  }

  lineStart() {
    for (let i = this.cursor - 1; i >= 0; i--) if (isNewline(this.list[i])) return i + 1;
    return 0;
  }
  lineEnd() {
    for (let i = this.cursor; i < this.list.length; i++) if (isNewline(this.list[i])) return i;
    return this.list.length;
  }
  column() { return this.cursor - this.lineStart(); }

  /** Full readable text of the sheet (overstrikes read as the key typed on top). */
  fieldText() {
    let s = '';
    for (const g of this.list) s += g.s && g.o != null ? g.o : g.c;
    return s;
  }
  activeText() { return this.fieldText(); }

  /** UTF-16 offset of the caret inside fieldText(). */
  caretOffset() {
    let n = 0;
    for (let i = 0; i < this.cursor; i++) {
      const g = this.list[i];
      n += (g.s && g.o != null ? g.o : g.c).length;
    }
    return n;
  }

  /** Glyph index for a UTF-16 offset in fieldText(). */
  glyphIndexAt(offset) {
    let n = 0;
    const target = Math.max(0, offset | 0);
    for (let i = 0; i < this.list.length; i++) {
      if (n >= target) return i;
      const g = this.list[i];
      n += (g.s && g.o != null ? g.o : g.c).length;
    }
    return this.list.length;
  }

  layoutOpts() {
    if (this.measure && this.lineWidth > 0) return { lineWidth: this.lineWidth, cell: this.cell || 1, measure: this.measure };
    return {};
  }
  layout() { return sheetLayout(this.list, this.columns, this.cursor, this.layoutOpts()); }

  lineCursorCol() {
    return this.layout().cursorCol;
  }

  /** 0..1 progress of the caret across the current line, from the starting margin. */
  lineProgress() {
    const lay = this.layout();
    const span = lay.lineWidth || this.columns;
    if (!(span > 0)) return 0;
    const rtl = this.cursor < this.list.length ? !!lay.rtlAt[this.cursor]
      : this.cursor > 0 && !isNewline(this.list[this.cursor - 1]) && !!lay.rtlAt[this.cursor - 1];
    const x = lay.cursorX || 0;
    return rtl ? (span - x) / span : x / span;
  }

  type(input) {
    if (!input) return [];
    const normalized = input.replace(/\r\n/g, '\n').replace(/\r/g, '\n').replace(/\t/g, ' ');
    const events = [];
    for (const cluster of Graphemes.split(normalized)) {
      const clean = sanitize(cluster);
      if (clean == null) continue;
      if (clean === '\n') {
        if (this.list.length >= this.limit) { events.push(TypeEvent.LIMIT); break; }
        this.list.splice(this.cursor, 0, glyph('\n'));
        this.cursor++;
        events.push(TypeEvent.RETURN);
        continue;
      }
      const before = this.bellMetric();
      const inserted = this.mode === CorrectionMode.DELETE || this.cursor >= this.list.length;
      if (!inserted) {
        const g = this.list[this.cursor];
        if (clean === ' ') events.push(TypeEvent.SPACE);
        else if (!g.s && g.c === clean) events.push(TypeEvent.KEY);
        else if (isSpace(g) && !g.s) { this.list[this.cursor] = glyph(clean); events.push(TypeEvent.KEY); }
        else { this.list[this.cursor] = glyph(g.c, true, clean); events.push(TypeEvent.STRIKE); }
        this.cursor++;
      } else {
        const prev = this.cursor > 0 ? this.list[this.cursor - 1] : null;
        if (prev && !prev.s && !isNewline(prev) && Graphemes.split(prev.c + clean).length === 1) {
          this.list[this.cursor - 1] = { ...prev, c: prev.c + clean };
          continue;
        }
        if (this.list.length >= this.limit) { events.push(TypeEvent.LIMIT); break; }
        this.list.splice(this.cursor, 0, glyph(clean));
        this.cursor++;
        events.push(clean === ' ' ? TypeEvent.SPACE : TypeEvent.KEY);
      }
      if (this.crossedBell(before, this.bellMetric())) events.push(TypeEvent.BELL);
    }
    return events;
  }

  /** Bell metric: column on the Latin grid, or 0..1 progress on a measured line. */
  bellMetric() {
    const lay = this.layout();
    const measured = this.measure && this.lineWidth > 0 && this.cursorLineMeasured(lay);
    if (measured) return this.lineProgress();
    return lay.cursorCol;
  }
  cursorLineMeasured(lay) {
    const i = this.cursor < this.list.length ? this.cursor : this.cursor - 1;
    if (i < 0 || i >= this.list.length) return false;
    // A measured line stores advances that are not whole cells.
    return Math.abs((lay.ws[i] || 0) - (lay.widths[i] || 0) * (lay.cell || 1)) > 0.01 || !!lay.rtlAt[i];
  }
  crossedBell(before, after) {
    const measured = this.measure && this.lineWidth > 0 && typeof before === 'number' && before <= 1 && after <= 1 && this.columns >= 12 && this.cursorLineMeasured(this.layout());
    if (measured) return before < MARGIN_SHARE && after >= MARGIN_SHARE;
    const bell = this.bellColumn > 0 ? this.bellColumn : 0;
    return bell > 0 && before < bell && after >= bell;
  }

  /** Remove the glyph at the caret (used when an IME edit deletes forward from a known offset). */
  deleteForward() {
    if (this.cursor >= this.list.length) return null;
    this.list.splice(this.cursor, 1);
    return TypeEvent.ERASE;
  }

  /** STRIKE: step back one glyph, stopping at the start of the line. DELETE: erase, newlines too. */
  backspace() {
    if (this.mode === CorrectionMode.DELETE) {
      if (this.cursor === 0) return null;
      this.list.splice(this.cursor - 1, 1);
      this.cursor--;
      return TypeEvent.ERASE;
    }
    if (this.cursor <= this.lineStart()) return null;
    this.cursor--;
    return TypeEvent.BACKSPACE;
  }

  lastFinishedLine() {
    const l = this.list;
    if (l.length === 0 || !isNewline(l[l.length - 1])) return '';
    let start = l.length - 1;
    while (start > 0 && !isNewline(l[start - 1])) start--;
    let s = '';
    for (let i = start; i < l.length - 1; i++) s += visible(l[i]);
    return s;
  }
  currentLine() {
    let s = '';
    for (let i = this.lineStart(); i < this.lineEnd(); i++) s += visible(this.list[i]);
    return s;
  }
  toLineEnd() { this.cursor = this.lineEnd(); }
  toLineStart() { this.cursor = this.lineStart(); }
}

const visible = (g) => (g.s ? OVERSTRIKE : g.c);

function sanitize(cluster) {
  if (cluster === '\n') return cluster;
  let sb = '';
  for (let i = 0; i < cluster.length;) {
    const cp = cluster.codePointAt(i);
    const len = cp > 0xffff ? 2 : 1;
    const control = cp < 0x20 || (cp >= 0x7f && cp <= 0x9f);
    if (!Graphemes.isLoneSurrogate(cp) && !control && cp !== 0xffff) sb += cluster.slice(i, i + len);
    i += len;
  }
  return sb.length ? sb : null;
}

/**
 * What the IME did to the field. The change is the span between the common prefix and the
 * common suffix, so an edit in the middle of the note is reported at its own offset.
 */
export function inputDiff(old, now) {
  if (old === now) return { at: old.length, deleteGlyphs: 0, insert: '' };
  let p = 0;
  const max = Math.min(old.length, now.length);
  while (p < max && old[p] === now[p]) p++;
  let s = 0;
  while (s < old.length - p && s < now.length - p && old[old.length - 1 - s] === now[now.length - 1 - s]) s++;
  const bounds = Graphemes.boundaries(old);
  let aligned = 0;
  for (const b of bounds) { if (b <= p) aligned = b; else break; }
  const low = (c) => c >= 0xdc00 && c <= 0xdfff;
  if (aligned > 0 && aligned < now.length && low(now.charCodeAt(aligned))) {
    const prev = bounds.filter((b) => b < aligned);
    aligned = prev.length ? prev[prev.length - 1] : 0;
  }
  // Don't let the kept suffix start inside a cluster of the old text.
  let oldEnd = old.length - s;
  for (const b of bounds) { if (b >= oldEnd) { oldEnd = b; break; } }
  if (oldEnd < aligned) oldEnd = aligned;
  const deleted = Graphemes.count(old.slice(aligned, oldEnd));
  const newEnd = Math.max(aligned, now.length - (old.length - oldEnd));
  const tail = now.slice(aligned, newEnd);
  let insert = '';
  for (let i = 0; i < tail.length; i++) {
    const c = tail.charCodeAt(i);
    const high = (x) => x >= 0xd800 && x <= 0xdbff;
    if (high(c)) { if (i + 1 < tail.length && low(tail.charCodeAt(i + 1))) insert += tail[i]; }
    else if (low(c)) { if (i > 0 && high(tail.charCodeAt(i - 1))) insert += tail[i]; }
    else insert += tail[i];
  }
  return { at: aligned, deleteGlyphs: deleted, insert };
}

/** Carriage.nearMargin */
export const nearMargin = (cursorCol, columns) => columns >= 12 && cursorCol >= Math.ceil(columns * MARGIN_SHARE);
export const nearMarginProgress = (progress, columns) => columns >= 12 && progress >= MARGIN_SHARE;
