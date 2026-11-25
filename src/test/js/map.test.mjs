import test from 'node:test';
import assert from 'node:assert/strict';
import { layout, dependencyLines, BUTTON_SIZE, BUTTON_SPACING } from '../../main/resources/web/js/map.js';

const q = (id, x, y, extra = {}) => ({ id, x, y, width: 1, height: 1, dependencies: [], hideDependencyLines: false, ...extra });
const colors = { completed: '#FF00FF00', uncompleted: '#FF808080', requires: '#FFFF0000', requiredFor: '#FF0000FF' };

test('constants', () => {
  assert.equal(BUTTON_SIZE, 24);
  assert.equal(BUTTON_SPACING, 4);
});

test('layout of two size-1 quests', () => {
  const l = layout({ quests: [q('A', 0, 0), q('B', 2, 1)], links: [], images: [] });
  const [a, b] = l.items;
  assert.deepEqual({ x: a.x, y: a.y, w: a.w, h: a.h, kind: a.kind, id: a.id }, { x: 2, y: 2, w: 24, h: 24, kind: 'quest', id: 'A' });
  assert.equal(b.x, 58);
  assert.equal(b.y, 30);
  assert.equal(l.width, 84);
  assert.equal(l.height, 56);
});

test('layout of a single size-2 quest', () => {
  const l = layout({ quests: [q('A', 0, 0, { width: 2, height: 2 })], links: [], images: [] });
  const a = l.items[0];
  assert.deepEqual({ x: a.x, y: a.y, w: a.w, h: a.h }, { x: 4, y: 4, w: 48, h: 48 });
  assert.equal(l.width, 56);
});

test('layout includes links and images (images first, by order) and handles empty chapters', () => {
  const l = layout({
    quests: [q('A', 0, 0)],
    links: [{ id: 'L', questId: 'A', x: 1, y: 0, width: 1, height: 1 }],
    images: [{ x: 0, y: 0, width: 4, height: 4, order: 2 }, { x: 0, y: 0, width: 2, height: 2, order: 1 }],
  });
  assert.deepEqual(l.items.map((i) => i.kind), ['image', 'image', 'quest', 'link']);
  assert.equal(l.items[0].ref.order, 1);
  assert.deepEqual(layout({ quests: [] }), { items: [], width: 0, height: 0 });
});

test('dependencyLines colors, skips foreign and hidden', () => {
  const chapter = {
    lineColors: colors,
    quests: [
      q('A', 0, 0),
      q('B', 2, 0, { dependencies: ['A', 'OTHER'] }),
      q('C', 4, 0, { dependencies: ['B'], hideDependencyLines: true }),
      q('D', 6, 0, { dependencies: ['B'] }),
    ],
    links: [], images: [],
  };
  const progress = { quests: { B: { status: 'completed' } } };
  const lines = dependencyLines(chapter, progress);
  assert.equal(lines.length, 2);
  const ba = lines.find((l) => l.to === 'B');
  assert.equal(ba.from, 'A');
  assert.equal(ba.color, colors.completed);
  assert.deepEqual([ba.x1, ba.y1, ba.x2, ba.y2], [14, 14, 70, 14]);
  const db = lines.find((l) => l.to === 'D');
  assert.equal(db.color, colors.uncompleted);
});
