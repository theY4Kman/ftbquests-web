// Quest details panel (right column).
import { findQuest, requiresLabel, questMarkers } from './state.js';
import { renderRuns, stripLinks } from './text.js';
import { iconImg } from './mapview.js';

const panels = new WeakMap(); // container -> { questId, page }
const FLASH_MS = 900;

function el(tag, className, text) {
  const e = document.createElement(tag);
  if (className) e.className = className;
  if (text != null) e.textContent = text;
  return e;
}

function runsEl(tag, className, runs, opts) {
  const e = el(tag, className);
  e.append(renderRuns(document, runs, opts));
  return e;
}

function descLine(line, opts) {
  if (line.type === 'image') {
    const img = iconImg(line.icon, 'desc-image');
    if (line.width) img.style.width = `${line.width}px`;
    if (line.height) img.style.height = `${line.height}px`;
    if (line.fit) img.style.maxWidth = '100%';
    const wrap = el('div', 'desc-line image');
    wrap.style.textAlign = line.align || 'left';
    wrap.append(img);
    return wrap;
  }
  const p = runsEl('p', 'desc-line', line.runs, opts);
  if (!line.runs?.length) p.textContent = '\u00a0'; // preserve blank lines
  return p;
}

function checkMark(done) {
  return el('span', `check${done ? ' done' : ''}`, done ? '✔' : '');
}

function taskRow(book, task) {
  const state = book.progress?.tasks?.[task.id];
  const row = el('li', `row task${state?.complete ? ' complete' : ''}`);
  row.dataset.task = task.id;
  row.append(iconImg(task.icon, 'icon'), runsEl('span', 'title', task.title));
  const text = !task.hideProgressNumbers && state?.progressText ? state.progressText : '';
  row.append(el('span', 'progress', text), checkMark(!!state?.complete));
  return row;
}

function rewardRow(book, reward) {
  const claimed = !!book.progress?.rewardsClaimed?.[reward.id];
  const row = el('li', `row reward${claimed ? ' complete' : ''}`);
  row.dataset.reward = reward.id;
  row.append(iconImg(reward.icon, 'icon'), runsEl('span', 'title', reward.title), checkMark(claimed));
  return row;
}

function section(title, rows) {
  const s = el('section', 'section');
  s.append(el('h3', null, title));
  const ul = el('ul', 'rows');
  ul.append(...rows);
  s.append(ul);
  return s;
}

function flash(row) {
  row.classList.remove('flash');
  void row.offsetWidth; // restart the CSS animation
  row.classList.add('flash');
  setTimeout(() => row.classList.remove('flash'), FLASH_MS);
}

// onLink({ quest } | { chapter }) is called for user clicks on quest links and dependencies.
export function renderDetails(container, store, questId, { onLink } = {}) {
  const book = store.book;
  const found = findQuest(book, questId);
  let st = panels.get(container);
  if (!st) panels.set(container, (st = { questId: null, page: 0 }));
  if (!found) {
    st.questId = null;
    container.replaceChildren(el('p', 'empty', 'Select a quest.'));
    return;
  }
  if (st.questId !== questId) {
    st.questId = questId;
    st.page = 0;
  }
  const { quest } = found;
  const opts = { onQuestLink: (q) => onLink?.({ quest: q }), onChapterLink: (c) => onLink?.({ chapter: c }) };
  const root = el('div', 'details');

  const head = el('div', 'details-head');
  head.append(iconImg(quest.icon, 'icon'), runsEl('h2', 'title', quest.title, opts));
  root.append(head);
  if (quest.subtitle?.length) root.append(runsEl('p', 'subtitle', quest.subtitle, opts));
  const markers = questMarkers(book, quest);
  if (markers.length) {
    const p = el('p', 'quest-markers');
    for (const m of markers) p.append(el('span', `quest-marker ${m.kind}`, m.text));
    root.append(p);
  }

  const d = quest.details;
  if (!d) {
    root.append(el('p', 'locked', 'Complete the required quests first.'));
  } else {
    const pages = d.pages || [];
    if (st.page >= pages.length) st.page = 0;
    if (pages.length > 1) {
      const tabs = el('div', 'page-tabs');
      pages.forEach((_, i) => {
        const b = el('button', `page-tab${i === st.page ? ' selected' : ''}`, `${i + 1}/${pages.length}`);
        b.type = 'button';
        b.addEventListener('click', () => {
          st.page = i;
          renderDetails(container, store, questId, { onLink });
        });
        tabs.append(b);
      });
      root.append(tabs);
    }
    const desc = el('div', 'description');
    for (const line of pages[st.page] || []) desc.append(descLine(line, opts));
    root.append(desc);
    if (d.tasks?.length) root.append(section('Tasks', d.tasks.map((t) => taskRow(book, t))));
    if (d.rewards?.length) root.append(section('Rewards', d.rewards.map((r) => rewardRow(book, r))));
  }

  // Every dependency the player can see (any chapter); hidden ones are only counted, like in game.
  const deps = quest.requires || [];
  if (deps.length || quest.hiddenRequires > 0) {
    const s = el('section', 'section requires');
    s.append(el('h3', null, requiresLabel(quest)));
    const ul = el('ul', 'rows');
    for (const dep of deps) {
      const li = el('li', 'row');
      const a = runsEl('a', 'dep-link', stripLinks(dep.title)); // no <a> inside this <a>
      a.href = '#';
      a.addEventListener('click', (e) => {
        e.preventDefault();
        onLink?.(dep.quest ? { quest: dep.quest } : { chapter: dep.chapter });
      });
      li.append(a);
      ul.append(li);
    }
    if (quest.hiddenRequires > 0) {
      ul.append(el('li', 'row hidden-deps', `${deps.length ? '+ ' : ''}${quest.hiddenRequires} hidden`));
    }
    s.append(ul);
    root.append(s);
  }
  container.replaceChildren(root);
}

// Re-renders when the shown quest's tasks/rewards changed, flashing the changed rows.
export function updateDetailsProgress(container, store, changed, opts) {
  const st = panels.get(container);
  if (!st?.questId) return;
  const d = findQuest(store.book, st.questId)?.quest.details;
  if (!d) return;
  const tasks = (changed.tasks || []).filter((id) => d.tasks?.some((t) => t.id === id));
  const rewards = (changed.rewards || []).filter((id) => d.rewards?.some((r) => r.id === id));
  if (!tasks.length && !rewards.length) return;
  renderDetails(container, store, st.questId, opts);
  for (const id of tasks) container.querySelector(`[data-task="${id}"]`) && flash(container.querySelector(`[data-task="${id}"]`));
  for (const id of rewards) container.querySelector(`[data-reward="${id}"]`) && flash(container.querySelector(`[data-reward="${id}"]`));
}
