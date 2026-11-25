import test from 'node:test';
import assert from 'node:assert/strict';
import { parseHash, formatHash } from '../../main/resources/web/js/hash.js';

test('parses chapter and quest', () => {
  assert.deepEqual(parseHash('#c=AA&q=BB'), { chapter: 'AA', quest: 'BB' });
});
test('empty and partial hashes yield nulls', () => {
  assert.deepEqual(parseHash(''), { chapter: null, quest: null });
  assert.deepEqual(parseHash('#'), { chapter: null, quest: null });
  assert.deepEqual(parseHash('#c=AA'), { chapter: 'AA', quest: null });
});
test('formatHash round-trips', () => {
  for (const sel of [{ chapter: 'AA', quest: 'BB' }, { chapter: 'AA', quest: null }, { chapter: null, quest: null }]) {
    assert.deepEqual(parseHash(formatHash(sel)), sel);
  }
});
