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

// Theme colors arrive as Color4I strings: "#RRGGBB" or "#AARRGGBB". CSS wants "#RRGGBBAA".
export function cssColor(value, fallback) {
  if (typeof value !== 'string') return fallback;
  const m = /^#([0-9a-fA-F]{8})$/.exec(value);
  if (m) return '#' + m[1].slice(2) + m[1].slice(0, 2);
  return /^#[0-9a-fA-F]{6}$/.test(value) ? value : fallback;
}
