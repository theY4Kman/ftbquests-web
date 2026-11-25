import test from 'node:test';
import assert from 'node:assert/strict';
import { frameAt } from '../../main/resources/web/js/icons.js';

test('frameAt cycles one frame per second', () => {
  assert.equal(frameAt(['a', 'b'], 0), 'a');
  assert.equal(frameAt(['a', 'b'], 1500), 'b');
  assert.equal(frameAt(['a', 'b'], 2000), 'a');
  assert.equal(frameAt([], 0), null);
  assert.equal(frameAt(undefined, 0), null);
});
