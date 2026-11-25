import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createStore, applyBook, applyProgress, subscribe, findQuest } from '../../main/resources/web/js/state.js';

const fixture = () => JSON.parse(readFileSync(new URL('./fixtures/book.json', import.meta.url), 'utf8'));

test('applyBook replaces the book and notifies', () => {
  const store = createStore();
  const events = [];
  subscribe(store, (e) => events.push(e));
  const book = fixture();
  applyBook(store, book);
  assert.equal(store.book, book);
  assert.deepEqual(events, [{ type: 'book' }]);
});

test('applyProgress merges tasks and reports changed ids', () => {
  const store = createStore();
  applyBook(store, fixture());
  const events = [];
  subscribe(store, (e) => events.push(e));
  applyProgress(store, { tasks: { t1: { progress: 3, progressText: '3 / 3', complete: true } } });
  const p = store.book.progress;
  assert.equal(p.tasks.t1.progress, 3);
  assert.equal(p.tasks.t2.progressText, '0 / 1');
  assert.equal(p.quests['00000000000000q1'].status, 'completed');
  assert.deepEqual(events, [{ type: 'progress', changed: { quests: [], tasks: ['t1'], rewards: [], chapters: [] } }]);
});

test('applyProgress handles quests, rewards and chapters', () => {
  const store = createStore();
  applyBook(store, fixture());
  const events = [];
  subscribe(store, (e) => events.push(e));
  applyProgress(store, {
    rewardsClaimed: { r1: true },
    chapters: { '00000000000000c2': { percent: 10, completed: false, unclaimed: false } },
  });
  assert.equal(store.book.progress.rewardsClaimed.r1, true);
  assert.equal(store.book.progress.chapters['00000000000000c2'].percent, 10);
  assert.equal(store.book.progress.chapters['00000000000000c1'].percent, 50);
  assert.deepEqual(events[0].changed, { quests: [], tasks: [], rewards: ['r1'], chapters: ['00000000000000c2'] });
});

test('applyProgress without a book is a no-op', () => {
  const store = createStore();
  applyProgress(store, { tasks: { t1: {} } });
  assert.equal(store.book, null);
});

test('findQuest locates nested quests', () => {
  const book = fixture();
  const found = findQuest(book, '00000000000000q3');
  assert.equal(found.quest.id, '00000000000000q3');
  assert.equal(found.chapter.id, '00000000000000c2');
  assert.equal(findQuest(book, 'nope'), null);
  assert.equal(findQuest(null, 'x'), null);
});
