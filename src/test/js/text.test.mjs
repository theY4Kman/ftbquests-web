import test from 'node:test';
import assert from 'node:assert/strict';
import { runStyle, stripLinks } from '../../main/resources/web/js/text.js';

test('bold italic underline strikethrough combine', () => {
  const s = runStyle({ text: 'x', bold: true, italic: true, underlined: true, strikethrough: true });
  assert.equal(s.css.fontWeight, 'bold');
  assert.equal(s.css.fontStyle, 'italic');
  assert.equal(s.css.textDecoration, 'underline line-through');
});

test('color only when present', () => {
  assert.equal(runStyle({ text: 'x', color: '#ff5555' }).css.color, '#ff5555');
  assert.equal('color' in runStyle({ text: 'x' }).css, false);
});

test('url and quest link', () => {
  const u = runStyle({ text: 'x', url: 'https://x.y' });
  assert.equal(u.href, 'https://x.y');
  const q = runStyle({ text: 'x', questLink: 'AB' });
  assert.equal(q.questLink, 'AB');
  assert.equal(q.href, null);
});

test('non-http urls are not links', () => {
  assert.equal(runStyle({ text: 'x', url: 'javascript:alert(1)' }).href, null);
});

test('hover concatenates run text', () => {
  assert.equal(runStyle({ text: 'x', hover: [{ text: 'a' }, { text: 'b' }] }).title, 'ab');
  assert.equal(runStyle({ text: 'x' }).title, null);
});

test('obfuscated class', () => {
  assert.equal(runStyle({ text: 'x', obfuscated: true }).className, 'obf');
  assert.equal(runStyle({ text: 'x' }).className, '');
});

test('chapter link', () => {
  const c = runStyle({ text: 'x', chapterLink: 'CH' });
  assert.equal(c.chapterLink, 'CH');
  assert.equal(c.questLink, null);
  assert.equal(runStyle({ text: 'x' }).chapterLink, null);
});

test('stripLinks drops quest, chapter and url links but keeps text and style', () => {
  const runs = [{ text: 'a', bold: true, questLink: 'Q' }, { text: 'b', url: 'https://x.y', chapterLink: 'C' }];
  const out = stripLinks(runs);
  assert.deepEqual(out, [{ text: 'a', bold: true }, { text: 'b' }]);
  assert.equal(runs[0].questLink, 'Q', 'input untouched');
  assert.deepEqual(stripLinks(undefined), []);
});
