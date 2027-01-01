import test from 'node:test';
import assert from 'node:assert/strict';
import { legendForCode, nextLanguage, phoneRows, zwnjFor } from '../js/keyboard/layouts.js';
import { KEY_THEMES } from '../js/keyboard/themes.js';
import { DEFAULT_SETTINGS } from '../js/store.js';

test('typewriter mode defaults off and layouts cover English, Persian and Arabic', () => {
  assert.equal(DEFAULT_SETTINGS.typewriterMode, false);
  assert.equal(KEY_THEMES.length, 7);
  const fa = phoneRows('fa').flat().join('');
  assert.ok(fa.includes('پ') && fa.includes('چ') && fa.includes('ی') && fa.includes('ک'));
  assert.equal(zwnjFor('fa'), '\u200c');
  assert.equal(legendForCode('fa', 'KeyQ'), 'ض');
  assert.equal(legendForCode('en', 'KeyA'), 'a');
  assert.equal(nextLanguage('en'), 'fa');
  assert.equal(nextLanguage('ar'), 'en');
  const ar = phoneRows('ar').flat().join('');
  assert.ok(ar.includes('ي') && ar.includes('ك'));
});
