// Page bootstrap: SSE -> store -> panels. Selection lives in the URL hash.
import { createStore, applyBook, applyProgress, subscribe, findQuest, findChapter, cssColor, resolveLink } from './state.js';
import { parseHash, formatHash } from './hash.js';
import { createChapterList } from './chapters.js';
import { renderMap } from './mapview.js';
import { renderDetails, updateDetailsProgress } from './details.js';

const store = createStore();

// Current selection; only ever changed by user action (or clearing when it disappears).
const selection = { ...parseHash(location.hash) };
let defaulted = false;

// Panel render hooks. Tasks 10 and 11 call registerPanel('map' | 'details', {...}).
//   render(ctx)           - on every book change or selection change
//   onProgress(ctx, changed) - on progress deltas (optional)
// ctx = { store, book, selection, select }
const panels = { map: null, details: null };
export function registerPanel(name, hooks) {
  panels[name] = { container: document.getElementById(name === 'map' ? 'map-panel' : 'details-panel'), ...hooks };
  if (store.book?.inWorld) panels[name].render?.(context(), panels[name].container);
}

function context() {
  return { store, book: store.book, selection: { ...selection }, select };
}

const chapterList = createChapterList(document.getElementById('chapter-list'), (id) => select({ chapter: id, quest: null }));

function select({ chapter, quest }) {
  if (quest && !chapter) chapter = findQuest(store.book, quest)?.chapter.id ?? null;
  selection.chapter = chapter ?? null;
  selection.quest = quest ?? null;
  writeHash();
  chapterList.setSelected(selection.chapter);
  renderPanels();
}

// A user clicked a link to { quest } or { chapter }: follow it only if the target is in the book, so a
// dead link never clears the current selection.
function followLink(target) {
  const next = resolveLink(store.book, target);
  if (next) select(next);
}

function writeHash() {
  const next = formatHash(selection);
  if (next !== location.hash && (next || location.hash)) history.replaceState(null, '', next || location.pathname);
}

function renderPanels() {
  const ctx = context();
  for (const panel of Object.values(panels)) panel?.render?.(ctx, panel.container);
}

// Chapter map (center column). Clicking a quest is a user action, so it may change the selection.
let mapHandle = null;
registerPanel('map', {
  render(ctx, container) {
    mapHandle = renderMap(container, ctx.store, {
      selectedChapter: ctx.selection.chapter,
      selectedQuest: ctx.selection.quest,
      onSelect: (quest) => ctx.select({ quest }),
    });
  },
  onProgress(ctx, changed) {
    mapHandle?.onProgress(changed);
  },
});

// Quest details (right column). Quest links are user clicks, so they may change selection.
registerPanel('details', {
  render(ctx, container) {
    renderDetails(container, ctx.store, ctx.selection.quest, { onLink: followLink });
  },
  onProgress(ctx, changed, container) {
    updateDetailsProgress(container, ctx.store, changed, { onLink: followLink });
  },
});

function validateSelection(book) {
  if (selection.quest) {
    const found = findQuest(book, selection.quest);
    if (!found || (selection.chapter && found.chapter.id !== selection.chapter)) selection.quest = null;
    else selection.chapter = found.chapter.id;
  }
  if (selection.chapter && !findChapter(book, selection.chapter)) {
    selection.chapter = null;
    selection.quest = null;
  }
  // First-chapter default applies once, when nothing was selected at load.
  if (!defaulted && book.inWorld) {
    defaulted = true;
    if (!selection.chapter) selection.chapter = book.groups?.find((g) => g.chapters?.length)?.chapters[0].id ?? null;
  }
}

function applyTheme(book) {
  const colors = book.theme?.colors ?? {};
  const root = document.documentElement.style;
  root.setProperty('--text', cssColor(colors.text, '#ffffff'));
  root.setProperty('--background', cssColor(colors.background, '#00000099'));
}

subscribe(store, (event) => {
  const book = store.book;
  if (event.type === 'book') {
    document.getElementById('waiting').hidden = book.inWorld;
    document.getElementById('app').hidden = !book.inWorld;
    if (!book.inWorld) return;
    applyTheme(book);
    validateSelection(book);
    writeHash();
    chapterList.renderBook(book, selection.chapter);
    renderPanels();
  } else if (event.type === 'progress' && book?.inWorld) {
    chapterList.updateProgress(book, event.changed.chapters);
    const ctx = context();
    for (const panel of Object.values(panels)) panel?.onProgress?.(ctx, event.changed, panel.container);
  }
});

window.addEventListener('hashchange', () => {
  Object.assign(selection, parseHash(location.hash));
  if (store.book?.inWorld) {
    validateSelection(store.book);
    chapterList.setSelected(selection.chapter);
    renderPanels();
  }
});

// Live connection. EventSource retries by itself; if it gives up (CLOSED) we reconnect ourselves. The
// first frame after (re)connecting is always a full book.
const RECONNECT_MS = 3000;
function setConnected(connected) {
  document.getElementById('disconnected').hidden = connected;
}
function connect() {
  const events = new EventSource('/api/events');
  events.addEventListener('open', () => setConnected(true));
  events.addEventListener('error', () => {
    setConnected(false);
    if (events.readyState === EventSource.CLOSED) {
      events.close();
      setTimeout(connect, RECONNECT_MS);
    }
  });
  events.addEventListener('book', (e) => {
    setConnected(true);
    applyBook(store, JSON.parse(e.data));
  });
  events.addEventListener('progress', (e) => applyProgress(store, JSON.parse(e.data)));
}

document.getElementById('waiting').hidden = false;
connect();
