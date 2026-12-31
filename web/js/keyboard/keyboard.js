import { h } from '../ui/dom.js';
import { keyTheme } from './themes.js';
import { languageOf, legendForCode, nextLanguage, phoneRows, PHYSICAL_ROWS, zwnjFor } from './layouts.js';

export function touchKeyboardWanted() {
  return window.matchMedia?.('(pointer: coarse)').matches || window.innerWidth < 720;
}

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
    this.repeatTimer = 0;
    this.repeatDelay = 0;
  }

  mount() {
    this.el = h('div', { class: 'tw-keys', 'data-tag': 'typewriterKeyboard' });
    this.host.append(this.el);
    this.render();
  }

  unmount() {
    this.stopRepeat();
    this.el?.remove();
    this.el = null;
  }

  configure({ lang, theme, mode }) {
    this.lang = lang || 'en';
    this.themeId = theme || 'classic';
    this.mode = mode || 'phone';
    this.render();
  }

  render() {
    if (!this.el) return;
    const theme = keyTheme(this.themeId);
    const lang = languageOf(this.lang);
    this.el.className = `tw-keys ${this.mode}${lang.rtl && this.mode === 'phone' ? ' rtl' : ''}`;
    this.el.style.setProperty('--tw-base', theme.base);
    this.el.style.setProperty('--tw-edge', theme.baseEdge);
    this.el.style.setProperty('--tw-rim', theme.rim);
    this.el.style.setProperty('--tw-face', theme.face);
    this.el.style.setProperty('--tw-ink', theme.ink);
    this.el.style.setProperty('--tw-space', theme.space);
    this.el.style.setProperty('--tw-back', theme.back);
    this.el.style.setProperty('--tw-back-ink', theme.backInk);
    this.el.style.setProperty('--tw-bar', theme.bar);
    this.el.style.setProperty('--tw-shadow', theme.shadow);
    this.el.replaceChildren();
    const plate = h('div', { class: 'tw-plate', text: 'PLATEN' });
    this.el.append(plate, this.typebars());
    if (this.mode === 'desktop') this.renderDesktop(lang);
    else this.renderPhone(lang);
  }

  typebars() {
    const bars = h('div', { class: 'tw-bars', 'aria-hidden': 'true' });
    for (let i = 0; i < 18; i++) bars.append(h('span', { class: 'tw-bar' }));
    return bars;
  }

  renderPhone(lang) {
    const rows = phoneRows(this.lang, { shift: this.shift, symbols: this.symbols });
    rows.forEach((row, ri) => {
      const line = h('div', { class: 'tw-row' });
      if (ri === 2) line.append(this.fnKey(this.shift ? '⇧' : 'shift', 'shift', () => { this.shift = !this.shift; this.render(); }));
      for (const ch of row) line.append(this.letterKey(ch, ch));
      if (ri === 2) line.append(this.fnKey('⌫', 'back', () => this.handlers.backspace(), true));
      this.el.append(line);
    });
    const bottom = h('div', { class: 'tw-row tw-bottom' });
    bottom.append(this.fnKey(this.symbols ? 'ABC' : '123', 'sym', () => { this.symbols = !this.symbols; this.shift = false; this.render(); }));
    bottom.append(this.fnKey(lang.short, 'lang', () => this.handlers.language(nextLanguage(this.lang))));
    if (zwnjFor(this.lang)) bottom.append(this.fnKey('نیم', 'zwnj', () => this.press('\u200c')));
    bottom.append(this.spaceKey());
    bottom.append(this.fnKey('↵', 'enter', () => this.press('\n')));
    bottom.append(this.fnKey('⌨', 'hide', () => this.handlers.disable()));
    this.el.append(bottom);
  }

  renderDesktop(lang) {
    PHYSICAL_ROWS.forEach((row) => {
      const line = h('div', { class: 'tw-row' });
      for (const code of row) {
        const legend = legendForCode(this.lang, code, this.shift) || code;
        const key = this.letterKey(legend, code);
        key.dataset.code = code;
        line.append(key);
      }
      this.el.append(line);
    });
    const bottom = h('div', { class: 'tw-row tw-bottom' });
    const space = this.spaceKey();
    space.dataset.code = 'Space';
    bottom.append(this.fnKey(lang.short, 'lang', () => {}), space, this.fnKey('↵', 'enter', () => {}));
    bottom.querySelector('[data-tag=tw-enter]')?.setAttribute('data-code', 'Enter');
    this.el.append(bottom);
    this.el.querySelector('[data-tag=tw-back]')?.setAttribute('data-code', 'Backspace');
  }

  letterKey(label, id) {
    const key = h('button', {
      class: 'tw-key', type: 'button', 'data-tag': 'tw-key', 'data-id': id, text: label,
      onPointerdown: (e) => { if (this.mode !== 'phone') return; e.preventDefault(); this.flash(key); this.press(label); },
    });
    return key;
  }

  fnKey(label, tag, action, repeat = false) {
    const key = h('button', {
      class: `tw-key tw-fn${tag === 'back' ? ' tw-back' : ''}`, type: 'button', 'data-tag': `tw-${tag}`, text: label,
      onPointerdown: (e) => {
        if (this.mode !== 'phone') return;
        e.preventDefault();
        this.flash(key);
        action();
        if (repeat) this.startRepeat(action);
      },
      onPointerup: () => this.stopRepeat(),
      onPointerleave: () => this.stopRepeat(),
      onPointercancel: () => this.stopRepeat(),
    });
    return key;
  }

  spaceKey() {
    return h('button', {
      class: 'tw-space', type: 'button', 'data-tag': 'tw-space', 'aria-label': 'Space',
      onPointerdown: (e) => { if (this.mode !== 'phone') return; e.preventDefault(); this.flash(e.currentTarget); this.press(' '); },
    });
  }

  press(text) {
    this.handlers.type(text);
    this.jolt();
    if (this.shift && this.mode === 'phone' && !this.symbols) { this.shift = false; this.render(); }
  }

  flash(key) {
    key.classList.add('down');
    const bars = this.el?.querySelectorAll('.tw-bar');
    const bar = bars?.[Math.floor(Math.random() * (bars.length || 1))];
    bar?.classList.add('strike');
    setTimeout(() => { key.classList.remove('down'); bar?.classList.remove('strike'); }, 110);
  }

  jolt() {
    if (!this.el) return;
    const dx = (Math.random() - 0.5) * 3;
    const dy = (Math.random() - 0.5) * 2;
    this.el.style.transform = `translate(${dx}px, ${dy}px)`;
    clearTimeout(this._jolt);
    this._jolt = setTimeout(() => { if (this.el) this.el.style.transform = ''; }, 70);
  }

  /** Animate the on-screen key that matches a physical KeyboardEvent.code. */
  pressCode(code, down) {
    if (!this.el) return;
    const key = this.el.querySelector(`[data-code="${code}"]`);
    if (key) {
      key.classList.toggle('down', down);
      if (down) this.flash(key);
    }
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
