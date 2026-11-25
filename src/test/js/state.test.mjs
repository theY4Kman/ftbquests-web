import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createStore, applyBook, applyProgress, subscribe, findQuest, resolveLink, requiresLabel, questMarkers } from '../../main/resources/web/js/state.js';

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

test('resolveLink selects quests and chapters in the book, ignores the rest', () => {
  const book = fixture();
  assert.deepEqual(resolveLink(book, { quest: '00000000000000q3' }), { chapter: '00000000000000c2', quest: '00000000000000q3' });
  assert.deepEqual(resolveLink(book, { chapter: '00000000000000c3' }), { chapter: '00000000000000c3', quest: null });
  assert.equal(resolveLink(book, { quest: '00000000000000ZZ' }), null);
  assert.equal(resolveLink(book, { chapter: '00000000000000ZZ' }), null);
  assert.equal(resolveLink(book, {}), null);
  assert.equal(resolveLink(null, { quest: '00000000000000q3' }), null);
});

test('requiresLabel follows FTB precedence: min required, then one/all', () => {
  assert.equal(requiresLabel({ minRequiredDependencies: 0, dependencyRequirement: 'all_completed' }), 'Requires all of:');
  assert.equal(requiresLabel({ minRequiredDependencies: 0, dependencyRequirement: 'one_completed' }), 'Requires any of:');
  assert.equal(requiresLabel({ minRequiredDependencies: 2, dependencyRequirement: 'one_completed' }), 'Requires 2 of:');
  assert.equal(requiresLabel({ minRequiredDependencies: 0, dependencyRequirement: 'all_started' }), 'Requires all of (started):');
  assert.equal(requiresLabel({ minRequiredDependencies: 0, dependencyRequirement: 'one_started' }), 'Requires any of (started):');
  assert.equal(requiresLabel({ minRequiredDependencies: 3, dependencyRequirement: 'all_started' }), 'Requires 3 of (started):');
  assert.equal(requiresLabel({}), 'Requires all of:');
});

test('questMarkers uses the translated labels from the theme', () => {
  const book = { theme: { labels: { optional: '[Optional Quest]', repeatable: 'Repeatable Quest' } } };
  assert.deepEqual(questMarkers(book, { optional: true, repeatable: true }), [
    { kind: 'optional', text: '[Optional Quest]' },
    { kind: 'repeatable', text: 'Repeatable Quest' },
  ]);
  assert.deepEqual(questMarkers(book, { optional: false, repeatable: false }), []);
});

test('fixture: cross-chapter dependency in requires resolves to its quest and chapter', () => {
  const book = fixture();
  const q2 = findQuest(book, '00000000000000q2').quest;
  assert.equal(requiresLabel(q2), 'Requires any of:');
  const cross = q2.requires.find((d) => d.chapter !== '00000000000000c1');
  assert.deepEqual(resolveLink(book, { quest: cross.quest }), { chapter: '00000000000000c2', quest: '00000000000000q3' });
});
