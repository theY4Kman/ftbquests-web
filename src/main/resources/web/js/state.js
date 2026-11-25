// Pure state store (no DOM access).

export function createStore() {
  return { book: null, listeners: [] };
}

function notify(store, event) {
  for (const fn of [...store.listeners]) fn(event);
}

export function subscribe(store, fn) {
  store.listeners.push(fn);
  return () => {
    const i = store.listeners.indexOf(fn);
    if (i >= 0) store.listeners.splice(i, 1);
  };
}

export function applyBook(store, book) {
  store.book = book;
  notify(store, { type: 'book' });
}

const PROGRESS_MAPS = [
  ['quests', 'quests'],
  ['tasks', 'tasks'],
  ['rewardsClaimed', 'rewards'],
  ['chapters', 'chapters'],
];

export function applyProgress(store, delta) {
  if (!store.book) return;
  const progress = (store.book.progress ??= { quests: {}, tasks: {}, rewardsClaimed: {}, chapters: {} });
  const changed = { quests: [], tasks: [], rewards: [], chapters: [] };
  for (const [mapKey, changedKey] of PROGRESS_MAPS) {
    const incoming = (delta && delta[mapKey]) || {};
    const target = (progress[mapKey] ??= {});
    for (const [id, value] of Object.entries(incoming)) {
      target[id] = value;
      changed[changedKey].push(id);
    }
  }
  notify(store, { type: 'progress', changed });
}

export function findQuest(book, id) {
  if (!book || !id) return null;
  for (const group of book.groups || []) {
    for (const chapter of group.chapters || []) {
      const quest = (chapter.quests || []).find((q) => q.id === id);
      if (quest) return { quest, chapter };
    }
  }
  return null;
}

export function findChapter(book, id) {
  if (!book || !id) return null;
  for (const group of book.groups || []) {
    const chapter = (group.chapters || []).find((c) => c.id === id);
    if (chapter) return chapter;
  }
  return null;
}

// Where a user's link click leads: { chapter, quest } if the target is in the book, else null (ignore it).
export function resolveLink(book, { quest, chapter } = {}) {
  if (quest) {
    const found = findQuest(book, quest);
    return found ? { chapter: found.chapter.id, quest: found.quest.id } : null;
  }
  if (chapter) return findChapter(book, chapter) ? { chapter, quest: null } : null;
  return null;
}

// Heading of the details panel's dependency list. Same precedence as FTB Quest.checkDependencies:
// min required dependencies, then DependencyRequirement (one/all, completed/started).
export function requiresLabel({ minRequiredDependencies = 0, dependencyRequirement = 'all_completed' } = {}) {
  const suffix = dependencyRequirement.endsWith('_started') ? ' (started)' : '';
  if (minRequiredDependencies > 0) return `Requires ${minRequiredDependencies} of${suffix}:`;
  return `Requires ${dependencyRequirement.startsWith('one_') ? 'any' : 'all'} of${suffix}:`;
}

// Optional / repeatable markers: FTB's own tooltip lines, sent translated in theme.labels.
export function questMarkers(book, quest) {
  const labels = book?.theme?.labels || {};
  const out = [];
  if (quest.optional) out.push({ kind: 'optional', text: labels.optional || '[Optional Quest]' });
  if (quest.repeatable) out.push({ kind: 'repeatable', text: labels.repeatable || 'Repeatable Quest' });
  return out;
}

// Theme colors arrive as Color4I strings: "#RRGGBB" or "#AARRGGBB". CSS wants "#RRGGBBAA".
export function cssColor(value, fallback) {
  if (typeof value !== 'string') return fallback;
  const m = /^#([0-9a-fA-F]{8})$/.exec(value);
  if (m) return '#' + m[1].slice(2) + m[1].slice(0, 2);
  return /^#[0-9a-fA-F]{6}$/.test(value) ? value : fallback;
}
