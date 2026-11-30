import test from 'node:test';
import assert from 'node:assert/strict';
import { plainText, iconSrc } from '../../main/resources/web/js/chapters.js';
import { cssColor } from '../../main/resources/web/js/state.js';

test('plainText joins runs', () => {
  assert.equal(plainText([{ text: 'a' }, { text: 'b' }]), 'ab');
  assert.equal(plainText(undefined), '');
});
test('iconSrc uses the first frame, none when empty', () => {
  assert.equal(iconSrc(['x', 'y']), '/icon/x.png');
  assert.equal(iconSrc([]), null);
});
test('cssColor converts #AARRGGBB to #RRGGBBAA', () => {
  assert.equal(cssColor('#99112233', 'd'), '#11223399');
  assert.equal(cssColor('#112233', 'd'), '#112233');
  assert.equal(cssColor(undefined, 'd'), 'd');
});
