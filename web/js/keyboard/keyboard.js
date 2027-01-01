import { h } from '../ui/dom.js';
import { keyTheme } from './themes.js';
import { languageOf, legendForCode, nextLanguage, phoneRows, zwnjFor } from './layouts.js';

export function touchKeyboardWanted() {
  return window.matchMedia?.('(pointer: coarse)').matches || window.innerWidth < 720;
}

const images = {};
function sprite(name) {
  if (!images[name]) {
    const img = new Image();
    img.src = `assets/keys/${name}`;
    images[name] = img;
  }
  return images[name];
}

const SPRITES = [
  'key_cream.png', 'key_dark.png', 'key_red.png', 'key_red_dark.png', 'typebar.png', 'typebar_dark.png',
  'space_cream.png', 'space_dark.png', 'enter_cream.png', 'enter_dark.png',
  'stem_cream.png', 'stem_dark.png', 'pill_cream.png', 'pill_dark.png', 'back_red.png', 'back_red_dark.png',
];

export class TypewriterKeyboard {
  constructor(host, handlers) {
    this.host = host;
    this.handlers = handlers;
    this.shift = false;
    this.symbols = false;
    this.lang = 'en';
    this.themeId = 'classic';
    this.mode = 'phone';
    this.el = null;
    this.canvas = null;
    this.slots = [];
    this.pressed = -1;
    this.pressedCode = '';
    this.repeatTimer = 0;
    this.repeatDelay = 0;
    this.keyD = 32;
  }

  mount() {
    this.el = h('div', { class: 'tw-keys', 'data-tag': 'typewriterKeyboard' });
    this.canvas = h('canvas', { class: 'tw-canvas' });
    this.el.append(this.canvas);
    this.host.append(this.el);
    this.canvas.addEventListener('pointerdown', (e) => this.onPointer(e));
    this.canvas.addEventListener('pointerup', () => this.release());
    this.canvas.addEventListener('pointercancel', () => this.release());
    this.render();
  }

  unmount() {
    this.stopRepeat();
    this.el?.remove();
    this.el = null;
    this.canvas = null;
  }

  configure({ lang, theme, mode }) {
    this.lang = lang || 'en';
    this.themeId = theme || 'classic';
    this.mode = mode || 'phone';
    this.render();
  }

  dark() {
    return this.themeId === 'dark' || this.themeId === 'darkmatter' || this.themeId === 'gold';
  }

  render() {
    if (!this.el || !this.canvas) return;
    const theme = keyTheme(this.themeId);
    this.el.className = `tw-keys ${this.mode}`;
    this.el.style.setProperty('--tw-base', theme.base);
    this.el.style.setProperty('--tw-edge', theme.baseEdge);
    const width = this.el.clientWidth || this.host.clientWidth || 390;
    const height = this.mode === 'desktop' ? 292 : 286;
    const dpr = Math.min(2, window.devicePixelRatio || 1);
    this.canvas.width = Math.round(width * dpr);
    this.canvas.height = Math.round(height * dpr);
    this.canvas.style.width = '100%';
    this.canvas.style.height = `${height}px`;
    this.layout(width, height);
    this.paint();
    for (const name of SPRITES) {
      const img = sprite(name);
      if (!img.complete) img.onload = () => this.paint();
    }
  }

  layout(width, height) {
    const lang = languageOf(this.lang);
    const rows = phoneRows(this.lang, { shift: this.shift, symbols: this.symbols });
    const rtl = lang.rtl && !this.symbols;
    const top = this.mode === 'desktop' ? 64 : 78;
    const gapGuess = 2;
    let fitD = this.mode === 'desktop' ? 52 : 36.4;
    const span = this.mode === 'desktop' ? Math.min(width, 860) - 48 : width - 16;
    rows.forEach((row, ri) => {
      const units = ri === 2 ? 1.42 + row.length + 1 : row.length;
      const gaps = ri === 2 ? row.length + 1 : Math.max(0, row.length - 1);
      fitD = Math.min(fitD, (span - gapGuess * gaps) / units);
    });
    const keyD = fitD;
    const longest = rows.reduce((n, row) => Math.max(n, row.length), 0);
    const machine = this.mode === 'desktop'
      ? Math.min(width - 24, Math.max(520, longest * (keyD + 4) + 80))
      : width;
    this.keyD = keyD;
    this.keysTop = top;
    this.machineLeft = (width - machine) / 2;
    this.machineW = machine;
    const gap = 2;
    const pitch = keyD * 0.72;
    this.pitch = pitch;
    this.slots = [];
    rows.forEach((row, ri) => {
      const labels = rtl ? [...row].reverse() : row;
      const scale = 0.93 + ri * 0.035;
      const dia = keyD * scale;
      const capH = dia * 0.97;
      const y = top + ri * pitch;
      if (ri === 2) {
        const shiftW = dia * 1.42;
        const backD = dia;
        const lettersW = labels.length * dia + Math.max(0, labels.length - 1) * gap;
        const rowW = shiftW + gap + lettersW + gap + backD;
        let x = this.machineLeft + (this.machineW - rowW) / 2;
        this.slots.push({ x, y: y + capH * 0.08, w: shiftW, h: capH * 0.84, label: '⇧', kind: 'shift' });
        x += shiftW + gap;
        labels.forEach((ch) => {
          this.slots.push({ x, y, w: dia, h: capH, label: ch, kind: 'text', payload: ch });
          x += dia + gap;
        });
        this.slots.push({ x, y, w: backD, h: capH, label: '×', kind: 'back', code: 'Backspace' });
      } else {
        const rowW = labels.length * dia + (labels.length - 1) * gap;
        let x = this.machineLeft + (this.machineW - rowW) / 2;
        labels.forEach((ch) => {
          this.slots.push({ x, y, w: dia, h: capH, label: ch, kind: 'text', payload: ch });
          x += dia + gap;
        });
      }
    });
    const letterBottom = this.slots.reduce((m, s) => Math.max(m, s.y + s.h), top);
    const y = letterBottom + 4;
    const dia = keyD;
    const capH = dia * 0.97;
    let x = this.machineLeft + 6;
    this.slots.push({ x, y, w: dia, h: capH, label: this.symbols ? 'ABC' : '123', kind: 'sym' });
    x += dia + gap;
    this.slots.push({ x, y, w: dia, h: capH, label: lang.short, kind: 'lang' });
    x += dia + gap;
    if (zwnjFor(this.lang) && !this.symbols) {
      this.slots.push({ x, y, w: dia, h: capH, label: 'نیم', kind: 'text', payload: '\u200c' });
      x += dia + gap;
    }
    const enterW = dia * 1.72;
    const enterLeft = this.machineLeft + this.machineW - 6 - enterW;
    const barH = capH * 0.78;
    const barTop = y + (capH - barH) / 2;
    const spaceLeft = x + 8;
    const spaceRight = enterLeft - gap;
    const spaceW = Math.min(spaceRight - spaceLeft, this.mode === 'desktop' ? spaceRight - spaceLeft : dia * 5.4);
    const spaceX = (spaceLeft + spaceRight - spaceW) / 2;
    this.slots.push({ x: spaceX, y: barTop, w: Math.max(40, spaceW), h: barH, label: '', kind: 'space', code: 'Space' });
    this.slots.push({ x: enterLeft, y: barTop, w: enterW, h: barH, label: '↵', kind: 'enter', code: 'Enter' });
  }

  paint() {
    if (!this.canvas) return;
    const ctx = this.canvas.getContext('2d');
    const dpr = this.canvas.width / (this.canvas.clientWidth || 1);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    const width = this.canvas.clientWidth;
    const height = this.canvas.clientHeight;
    const dark = this.dark();
    const g = ctx.createLinearGradient(0, 0, 0, height);
    g.addColorStop(0, dark ? '#3a3a3e' : '#e4e6ea');
    g.addColorStop(1, dark ? '#242428' : '#d0d3d8');
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, width, height);
    const keysTopWell = this.keysTop || 58;
    ctx.fillStyle = dark ? 'rgba(0,0,0,0.14)' : 'rgba(60,64,72,0.07)';
    ctx.beginPath();
    ctx.ellipse(width / 2, keysTopWell + 1, width * 0.32, 7, 0, 0, Math.PI * 2);
    ctx.fill();

    const active = this.pressed >= 0 ? this.pressed : this.activeFromCode();
    this.drawBars(ctx, width, dark, active, 'rest');
    this.drawBars(ctx, width, dark, active, 'shaft');
    this.slots.forEach((slot, i) => this.drawStems(ctx, slot, dark, i === active));
    this.slots.forEach((slot, i) => this.drawSlot(ctx, slot, dark, i === active));
    this.drawBars(ctx, width, dark, active, 'head');
  }

  activeFromCode() {
    if (!this.pressedCode) return -1;
    const kind = this.pressedCode === 'Backspace' ? 'back'
      : this.pressedCode === 'Space' ? 'space'
        : this.pressedCode === 'Enter' ? 'enter'
          : this.pressedCode.startsWith('Shift') ? 'shift' : '';
    if (kind) return this.slots.findIndex((s) => s.kind === kind);
    const legend = legendForCode(this.lang, this.pressedCode, this.shift);
    return this.slots.findIndex((s) => s.label === legend);
  }

  drawBars(ctx, width, dark, active, pass) {
    const bar = sprite(dark ? 'typebar_dark.png' : 'typebar.png');
    if (!bar.complete || !bar.naturalWidth) return;
    const count = 24;
    const machineL = this.machineLeft || 0;
    const machineW = this.machineW || width;
    const left = machineL + machineW * 0.20;
    const span = machineW * 0.60;
    const keysTop = this.keysTop || 58;
    const space = this.slots.find((s) => s.kind === 'space');
    const footY = (space ? space.y + space.h : keysTop + this.keyD * 3.4) + 14;
    const activeBar = active >= 0
      ? Math.max(0, Math.min(23, Math.round(((this.slots[active].x + this.slots[active].w / 2) - left) / span * 23)))
      : -1;
    const headSrc = [18, 4, bar.naturalWidth - 36, 112];
    const shaftSrc = [26, 124, bar.naturalWidth - 52, bar.naturalHeight - 130];
    const headH = this.keyD * 0.62;
    const headW = this.keyD * 0.22;
    for (let i = 0; i < count; i++) {
      const struck = i === activeBar;
      if (pass === 'rest' && struck) continue;
      if (pass !== 'rest' && !struck) continue;
      const t = i / (count - 1);
      const arc = Math.sin(t * Math.PI);
      const restHead = keysTop - headH * 0.92 - arc * 4.5;
      const lift = struck ? Math.min(26, Math.max(0, restHead - 40)) : 0;
      const toward = struck ? (0.5 - t) * machineW * 0.10 : 0;
      const lean = (t - 0.5) * 7 + (struck ? (0.5 - t) * 18 : 0);
      const shaftW = this.keyD * (struck ? 0.050 : 0.040);
      const px = left + t * span + toward;
      const head = restHead - lift;
      ctx.save();
      ctx.translate(px, footY);
      ctx.rotate((lean * Math.PI) / 180);
      if (pass !== 'head') {
        ctx.drawImage(bar, shaftSrc[0], shaftSrc[1], shaftSrc[2], shaftSrc[3], -shaftW / 2, head + headH * 0.78 - footY, shaftW, footY - (head + headH * 0.78));
      }
      if (pass !== 'shaft') {
        const headBottom = pass === 'head' ? Math.min(head + headH, keysTop - 1) : head + headH;
        if (headBottom > head) {
          ctx.drawImage(bar, headSrc[0], headSrc[1], headSrc[2], headSrc[3], -headW / 2, head - footY, headW, headBottom - head);
        }
        if (pass === 'head' && keysTop - 1 > head + headH * 0.78) {
          ctx.drawImage(bar, shaftSrc[0], shaftSrc[1], shaftSrc[2], shaftSrc[3], -shaftW / 2, head + headH * 0.78 - footY, shaftW, (keysTop - 1) - (head + headH * 0.78));
        }
      }
      ctx.restore();
    }
  }

  drawStems(ctx, slot, dark, down) {
    const stem = sprite(dark ? 'stem_dark.png' : 'stem_cream.png');
    if (!stem.complete || !stem.naturalWidth) return;
    const y = slot.y + slot.h - 2 + (down ? 8 : 0);
    const stemH = this.keyD * (slot.kind === 'space' ? 0.38 : slot.kind === 'enter' || slot.kind === 'shift' ? 0.24 : 0.26);
    const stemW = this.keyD * (slot.kind === 'space' ? 0.038 : 0.040);
    const fracs = slot.kind === 'space' ? [0.28, 0.38, 0.62, 0.72] : [0.5];
    for (const f of fracs) {
      const cx = slot.x + slot.w * f;
      ctx.drawImage(stem, cx - stemW / 2, y, stemW, stemH);
    }
  }

  drawSlot(ctx, slot, dark, down) {
    const name = slot.kind === 'space' ? (dark ? 'space_dark.png' : 'space_cream.png')
      : slot.kind === 'enter' ? (dark ? 'enter_dark.png' : 'enter_cream.png')
        : slot.kind === 'back' ? (dark ? 'key_red_dark.png' : 'key_red.png')
          : slot.kind === 'shift' ? (dark ? 'pill_dark.png' : 'pill_cream.png')
            : (dark ? 'key_dark.png' : 'key_cream.png');
    const img = sprite(name);
    const y = slot.y + (down ? 8 : 0);
    ctx.fillStyle = dark ? 'rgba(18,18,22,0.35)' : 'rgba(18,18,22,0.18)';
    ctx.beginPath();
    ctx.ellipse(slot.x + slot.w / 2, y + slot.h + 0.6, slot.w * 0.28, 1.4, 0, 0, Math.PI * 2);
    ctx.fill();
    if (img.complete && img.naturalWidth) ctx.drawImage(img, slot.x, y, slot.w, slot.h);
    const ink = slot.kind === 'back' ? '#fff' : dark ? '#e8e8ec' : '#202024';
    const cx = slot.x + slot.w / 2;
    const cy = y + slot.h / 2;
    const u = slot.h;
    ctx.strokeStyle = ink;
    ctx.fillStyle = ink;
    ctx.lineWidth = Math.max(1.2, u * 0.055);
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    if (slot.kind === 'shift') {
      ctx.beginPath();
      ctx.moveTo(cx, cy - u * 0.20);
      ctx.lineTo(cx - u * 0.18, cy + 0.01 * u);
      ctx.lineTo(cx - u * 0.07, cy + 0.01 * u);
      ctx.lineTo(cx - u * 0.07, cy + u * 0.18);
      ctx.lineTo(cx + u * 0.07, cy + u * 0.18);
      ctx.lineTo(cx + u * 0.07, cy + 0.01 * u);
      ctx.lineTo(cx + u * 0.18, cy + 0.01 * u);
      ctx.closePath();
      if (this.shift) ctx.fill();
      else ctx.stroke();
      return;
    }
    if (slot.kind === 'back') {
      ctx.beginPath();
      ctx.moveTo(cx - u * 0.22, cy);
      ctx.lineTo(cx - u * 0.06, cy - u * 0.14);
      ctx.lineTo(cx + u * 0.20, cy - u * 0.14);
      ctx.lineTo(cx + u * 0.20, cy + u * 0.14);
      ctx.lineTo(cx - u * 0.06, cy + u * 0.14);
      ctx.closePath();
      ctx.stroke();
      ctx.beginPath();
      ctx.moveTo(cx + u * 0.01, cy - u * 0.06);
      ctx.lineTo(cx + u * 0.12, cy + u * 0.06);
      ctx.moveTo(cx + u * 0.12, cy - u * 0.06);
      ctx.lineTo(cx + u * 0.01, cy + u * 0.06);
      ctx.stroke();
      return;
    }
    if (slot.kind === 'lang') {
      ctx.beginPath();
      ctx.arc(cx, cy, u * 0.28, 0, Math.PI * 2);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(cx - u * 0.10, cy - u * 0.06, u * 0.035, 0, Math.PI * 2);
      ctx.arc(cx + u * 0.10, cy - u * 0.06, u * 0.035, 0, Math.PI * 2);
      ctx.fill();
      ctx.beginPath();
      ctx.arc(cx, cy + u * 0.02, u * 0.14, 0.2, Math.PI - 0.2);
      ctx.stroke();
      return;
    }
    if (slot.kind === 'enter') {
      ctx.beginPath();
      ctx.moveTo(cx + u * 0.16, cy - u * 0.14);
      ctx.lineTo(cx + u * 0.16, cy + u * 0.04);
      ctx.lineTo(cx - u * 0.14, cy + u * 0.04);
      ctx.moveTo(cx - u * 0.14, cy + u * 0.04);
      ctx.lineTo(cx - u * 0.04, cy - u * 0.05);
      ctx.moveTo(cx - u * 0.14, cy + u * 0.04);
      ctx.lineTo(cx - u * 0.04, cy + u * 0.13);
      ctx.stroke();
      return;
    }
    if (!slot.label) return;
    const rtl = /[\u0600-\u06FF]/.test(slot.label);
    const shown = !rtl && slot.label.length === 1 && /[a-z]/i.test(slot.label) ? slot.label.toUpperCase() : slot.label;
    let size = slot.kind === 'sym' || slot.kind === 'lang' || shown.length > 2 ? slot.h * 0.28 : slot.h * 0.42;
    ctx.font = `${size}px ${rtl ? '"Noto Naskh Arabic"' : '"Special Elite"'}, serif`;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    while (ctx.measureText(shown).width > slot.w * 0.62 && size > slot.h * 0.20) {
      size -= 0.6;
      ctx.font = `${size}px ${rtl ? '"Noto Naskh Arabic"' : '"Special Elite"'}, serif`;
    }
    ctx.fillText(shown, cx, cy);
  }

  onPointer(e) {
    if (this.mode !== 'phone') return;
    const rect = this.canvas.getBoundingClientRect();
    const x = e.clientX - rect.left;
    const y = e.clientY - rect.top;
    const i = this.slots.findIndex((s) => x >= s.x && x <= s.x + s.w && y >= s.y && y <= s.y + s.h + this.keyD * 0.3);
    if (i < 0) return;
    e.preventDefault();
    this.pressed = i;
    this.paint();
    this.activate(this.slots[i]);
    if (this.slots[i].kind === 'back') this.startRepeat(() => this.handlers.backspace());
  }

  release() {
    this.stopRepeat();
    this.pressed = -1;
    this.paint();
  }

  activate(slot) {
    if (slot.kind === 'text') this.press(slot.payload || slot.label);
    else if (slot.kind === 'space') this.press(' ');
    else if (slot.kind === 'back') this.handlers.backspace();
    else if (slot.kind === 'enter') this.press('\n');
    else if (slot.kind === 'shift') { this.shift = !this.shift; this.render(); }
    else if (slot.kind === 'sym') { this.symbols = !this.symbols; this.shift = false; this.render(); }
    else if (slot.kind === 'lang') this.handlers.language(nextLanguage(this.lang));
    this.jolt();
  }

  press(text) {
    this.handlers.type(text);
    if (this.shift && !this.symbols) { this.shift = false; this.render(); }
  }

  jolt() {
    if (!this.el) return;
    const dx = (Math.random() - 0.5) * 3;
    const dy = (Math.random() - 0.5) * 2;
    this.el.style.transform = `translate(${dx}px, ${dy}px)`;
    clearTimeout(this._jolt);
    this._jolt = setTimeout(() => { if (this.el) this.el.style.transform = ''; }, 70);
  }

  pressCode(code, down) {
    this.pressedCode = down ? code : '';
    this.paint();
    if (down) this.jolt();
  }

  setShift(on) {
    if (this.shift === on) return;
    this.shift = on;
    if (this.mode === 'desktop') this.render();
  }

  startRepeat(action) {
    this.stopRepeat();
    this.repeatDelay = setTimeout(() => {
      this.repeatTimer = setInterval(action, 55);
    }, 380);
  }

  stopRepeat() {
    clearTimeout(this.repeatDelay);
    clearInterval(this.repeatTimer);
    this.repeatDelay = 0;
    this.repeatTimer = 0;
  }
}

function roundRect(ctx, x, y, w, h, r) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r);
  ctx.arcTo(x, y, x + w, y, r);
  ctx.closePath();
}
