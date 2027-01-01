# Changelog

All notable changes to Platen. Android `versionName` / `versionCode` in brackets.

## 4.4 [10] — 2026-12-31
- The Platen keyboard is redrawn to match a typewriter: round glass keys on metal stems, a basket of typebars behind the top row, and the matching typebar swinging up on each press. Cream and Darkmatter Edition are included. English, Persian, Arabic, dictation, sounds, and the size slider stay.

## 4.3 [9] — 2026-12-31
- Platen is also a phone keyboard. Enable it in Android keyboard settings, then choose Platen in the keyboard picker. It types in English, Persian and Arabic in other apps.
- The typewriter keys have chrome rings, cream glass faces and a visible downward press, with the matching typebar swinging up.

## 4.2 [8] — 2026-12-31
- Optional typewriter mode. On a phone, Platen’s own round keys replace the system keyboard.
  On a computer, a drawn machine follows the physical keys. English, Persian and Arabic layouts,
  five keyboard themes, and a click toggle. Turn the mode off to use the normal keyboard again.

## 4.1 [7] — 2026-12-31
- Persian, English and mixed lines wrap by the shaped width of the whole line and run to the
  5.5% margin on both sides. A word stays on the line when it fits; a word longer than the
  line is broken instead of leaving the line short.

## 4.0 [6] — 2026-12-30
- Lines fill the sheet up to the far margin in every script. Persian/Arabic wraps by shaped width,
  with joined letters and ZWNJ, instead of counting one monospace cell per letter.
- The caret can move: tap or click the sheet, or use arrows, Home and End. Typing inserts or
  overstrikes at the caret. Backspace-erases stays the default; overstrike stays optional.
- The app is free. The Studio screen, the three-note limit and the PDF lock are gone.
- Windows 10/11 x64 portable app with the same offline notes, sounds, export and shortcuts.
  Notes use a stable `platen://app` origin so they survive a restart.
- Side margins narrowed to about 5.5% of the paper so a line can run to the edge.
- The sheet can be scrolled with a drag or the mouse wheel to reach earlier lines.
- Bundled Noto Naskh Arabic and Noto Sans (SIL OFL 1.1) for Persian and other scripts.

## Web 3.2.0 — 2026-11-20
- First web version: a plain HTML/CSS/JS port of Android 3.2 (no build step, no dependencies,
  no CDN). Same stage, strike choreography, sounds, Morse mode, night lamp, themes, charms,
  prompts, Box, Studio, PNG and PDF export; notes live in the browser's `localStorage`.
- `node --test` suite mirroring the Kotlin domain tests (engine, graphemes, input diff, layout,
  Morse, titles, strike timeline, limits, jitter, prompts, pagination, geometry, PDF writer).
- GitHub Pages workflow (`.github/workflows/pages.yml`).
- Android build: release signing now reads environment variables or a git-ignored
  `keystore.properties`, and falls back to the debug key, so a fresh clone builds. App code is unchanged.

## 3.2 [5]
- **Backspace erases** is on by default and erases across line breaks; turn it off to get the
  classic overstrike (■) correction.
- New strike choreography: the T-lever rises and strikes, the letter inks at impact, the
  carriage steps after the hit, and the LEDs flash. Return has a bounce.
- Works in portrait and landscape with the drum; vertical toolbar on the right in landscape,
  and a cream pill under the rod in portrait.
- The first line of a note is its **title**: typed bold on the sheet and used in the Box and file names.
- The arched sheet slides down as soon as you type the first key; the caret blinks only when idle.

## 3.1 [4]
- **Morse mode**: type `<morsecode>` and press Enter, then choose 1 (Morse → English) or
  2 (English → Morse). Enter translates the line; an empty line exits.
- Morse reference chart (expandable panel or compact strip) with tap-to-type tiles.

## 3.0 [3]
- New stage: arched paper over a drum, a steel rod with rubber stops, a sliding carriage with
  three LEDs, and per-glyph ink variation (Special Elite).
- Sounds re-cut from full-quality CC0 FLAC recordings (48 kHz) with ±4 % pitch and ±10 % volume
  randomisation per strike, synced to the moment of impact; margin bell.
- Night lamp redrawn with warmth, intensity and beam controls.

## 2.0 [2]
- First set of real CC0 typewriter recordings (BigSoundBank, Freesound).
- Themes (Cream, Mint, Charcoal, Garden), enamel charms, night lamp.
- Export as an image (4:5), Story (9:16) and PDF (A4, US Letter, A5), with Studio unlocking PDF and unlimited notes.
- 120 writing prompts ("Need a first line?").

## 1.0 [1]
- First release: one-way typewriter notes (no editing, no going back), a 3,000-character sheet,
  the Box of notes, and three free notes.
