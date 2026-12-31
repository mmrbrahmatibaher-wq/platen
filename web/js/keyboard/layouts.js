// Data-driven typewriter layouts. Phone keys follow each language's own order.
// Desktop legends follow physical KeyboardEvent.code positions.

export const LANGUAGES = [
  { id: 'en', label: 'English', short: 'EN', rtl: false },
  { id: 'fa', label: 'فارسی', short: 'فا', rtl: true },
  { id: 'ar', label: 'العربية', short: 'عر', rtl: true },
];

const EN = {
  letters: [
    ['q', 'w', 'e', 'r', 't', 'y', 'u', 'i', 'o', 'p'],
    ['a', 's', 'd', 'f', 'g', 'h', 'j', 'k', 'l'],
    ['z', 'x', 'c', 'v', 'b', 'n', 'm'],
  ],
  shift: [
    ['Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P'],
    ['A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L'],
    ['Z', 'X', 'C', 'V', 'B', 'N', 'M'],
  ],
};

const FA = {
  letters: [
    ['ض', 'ص', 'ث', 'ق', 'ف', 'غ', 'ع', 'ه', 'خ', 'ح', 'ج', 'چ'],
    ['ش', 'س', 'ی', 'ب', 'ل', 'ا', 'ت', 'ن', 'م', 'ک', 'گ'],
    ['ظ', 'ط', 'ز', 'ر', 'ذ', 'د', 'پ', 'و'],
  ],
  shift: [
    ['ً', 'ٌ', 'ٍ', 'ريال', '،', '؛', ',', ']', '[', '\\', '}', '{'],
    ['َ', 'ُ', 'ِ', 'ّ', 'ۀ', 'آ', 'ـ', '«', '»', ':', '"'],
    ['ة', 'ي', 'ژ', 'ؤ', 'إ', 'أ', 'ء', '<', '>'],
  ],
};

const AR = {
  letters: [
    ['ض', 'ص', 'ث', 'ق', 'ف', 'غ', 'ع', 'ه', 'خ', 'ح', 'ج'],
    ['ش', 'س', 'ي', 'ب', 'ل', 'ا', 'ت', 'ن', 'م', 'ك', 'ط'],
    ['ذ', 'ء', 'ؤ', 'ر', 'ى', 'ة', 'و', 'ز', 'ظ'],
  ],
  shift: [
    ['َ', 'ً', 'ُ', 'ٌ', 'لإ', 'إ', '‘', '÷', '×', '؛', '<', '>'],
    ['ِ', 'ٍ', ']', '[', 'لأ', 'أ', 'ـ', '،', '/', ':', '"'],
    ['ْ', 'ّ', '}', '{', 'لآ', 'آ', '’', ',', '.', '؟'],
  ],
};

const SYMBOLS = [
  ['1', '2', '3', '4', '5', '6', '7', '8', '9', '0'],
  ['-', '/', ':', ';', '(', ')', '$', '&', '@', '"'],
  ['.', ',', '?', '!', "'", '٪', '٫', '٬'],
];

const BY_LANG = { en: EN, fa: FA, ar: AR };

/** Physical key positions, used only for desktop legends. */
export const PHYSICAL_ROWS = [
  ['KeyQ', 'KeyW', 'KeyE', 'KeyR', 'KeyT', 'KeyY', 'KeyU', 'KeyI', 'KeyO', 'KeyP'],
  ['KeyA', 'KeyS', 'KeyD', 'KeyF', 'KeyG', 'KeyH', 'KeyJ', 'KeyK', 'KeyL'],
  ['KeyZ', 'KeyX', 'KeyC', 'KeyV', 'KeyB', 'KeyN', 'KeyM'],
];

const CODE_LEGEND = {
  en: {
    KeyQ: 'Q', KeyW: 'W', KeyE: 'E', KeyR: 'R', KeyT: 'T', KeyY: 'Y', KeyU: 'U', KeyI: 'I', KeyO: 'O', KeyP: 'P',
    KeyA: 'A', KeyS: 'S', KeyD: 'D', KeyF: 'F', KeyG: 'G', KeyH: 'H', KeyJ: 'J', KeyK: 'K', KeyL: 'L',
    KeyZ: 'Z', KeyX: 'X', KeyC: 'C', KeyV: 'V', KeyB: 'B', KeyN: 'N', KeyM: 'M',
  },
  fa: {
    KeyQ: 'ض', KeyW: 'ص', KeyE: 'ث', KeyR: 'ق', KeyT: 'ف', KeyY: 'غ', KeyU: 'ع', KeyI: 'ه', KeyO: 'خ', KeyP: 'ح',
    KeyA: 'ش', KeyS: 'س', KeyD: 'ی', KeyF: 'ب', KeyG: 'ل', KeyH: 'ا', KeyJ: 'ت', KeyK: 'ن', KeyL: 'م',
    KeyZ: 'ظ', KeyX: 'ط', KeyC: 'ز', KeyV: 'ر', KeyB: 'ذ', KeyN: 'د', KeyM: 'پ',
  },
  ar: {
    KeyQ: 'ض', KeyW: 'ص', KeyE: 'ث', KeyR: 'ق', KeyT: 'ف', KeyY: 'غ', KeyU: 'ع', KeyI: 'ه', KeyO: 'خ', KeyP: 'ح',
    KeyA: 'ش', KeyS: 'س', KeyD: 'ي', KeyF: 'ب', KeyG: 'ل', KeyH: 'ا', KeyJ: 'ت', KeyK: 'ن', KeyL: 'م',
    KeyZ: 'ئ', KeyX: 'ء', KeyC: 'ؤ', KeyV: 'ر', KeyB: 'لا', KeyN: 'ى', KeyM: 'ة',
  },
};

export function languageOf(id) {
  return LANGUAGES.find((l) => l.id === id) || LANGUAGES[0];
}

export function nextLanguage(id) {
  const i = LANGUAGES.findIndex((l) => l.id === id);
  return LANGUAGES[(i + 1) % LANGUAGES.length].id;
}

/** Rows of key descriptors for the phone keyboard. */
export function phoneRows(lang, { shift = false, symbols = false } = {}) {
  if (symbols) return SYMBOLS;
  const pack = BY_LANG[lang] || EN;
  return shift ? pack.shift : pack.letters;
}

export function legendForCode(lang, code, shift = false) {
  const table = CODE_LEGEND[lang] || CODE_LEGEND.en;
  const base = table[code];
  if (!base) return '';
  if (lang === 'en' && !shift) return base.toLowerCase();
  return base;
}

export function zwnjFor(lang) {
  return lang === 'fa' || lang === 'ar' ? '\u200c' : '';
}
