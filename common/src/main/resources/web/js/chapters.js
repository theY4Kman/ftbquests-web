// Chapter list (left column).

export function plainText(runs) {
  return (runs || []).map((r) => r.text).join('');
}

export function iconSrc(icon) {
  // Multi-frame icons cycle in the map (Task 10); the list shows the first frame.
  return icon && icon.length ? `/icon/${icon[0]}.png` : null;
}

function iconEl(icon, className) {
  const src = iconSrc(icon);
  const el = document.createElement(src ? 'img' : 'span');
  el.className = className;
  if (src) {
    el.src = src;
    el.alt = '';
  }
  return el;
}

function chapterState(book, id) {
  return book.progress?.chapters?.[id] ?? { percent: 0, completed: false, unclaimed: false };
}

function updateRow(row, state) {
  row.classList.toggle('completed', !!state.completed);
  row.querySelector('.percent').textContent = `${state.percent}%`;
  row.querySelector('.marker').textContent = state.unclaimed ? '!' : state.completed ? '✔' : '';
  row.querySelector('.marker').classList.toggle('unclaimed', !!state.unclaimed);
}

function flash(row) {
  row.classList.remove('flash');
  void row.offsetWidth; // restart the CSS animation
  row.classList.add('flash');
  row.addEventListener('animationend', () => row.classList.remove('flash'), { once: true });
}

// Returns { renderBook(book, selectedChapter), updateProgress(book, chapterIds), setSelected(id) }.
export function createChapterList(container, onSelect) {
  const rows = new Map();

  function setSelected(id) {
    for (const [chapterId, row] of rows) row.classList.toggle('selected', chapterId === id);
  }

  function renderBook(book, selectedChapter) {
    container.replaceChildren();
    rows.clear();
    for (const group of book.groups || []) {
      const heading = document.createElement('div');
      heading.className = 'group-heading';
      heading.append(iconEl(group.icon, 'icon'), plainText(group.title));
      container.append(heading);
      for (const chapter of group.chapters || []) {
        const row = document.createElement('button');
        row.type = 'button';
        row.className = 'chapter-row';
        row.dataset.chapter = chapter.id;
        const title = document.createElement('span');
        title.className = 'title';
        title.textContent = plainText(chapter.title);
        const percent = document.createElement('span');
        percent.className = 'percent';
        const marker = document.createElement('span');
        marker.className = 'marker';
        row.append(iconEl(chapter.icon, 'icon'), title, percent, marker);
        row.addEventListener('click', () => onSelect(chapter.id));
        updateRow(row, chapterState(book, chapter.id));
        rows.set(chapter.id, row);
        container.append(row);
      }
    }
    setSelected(selectedChapter);
  }

  function updateProgress(book, chapterIds) {
    for (const id of chapterIds) {
      const row = rows.get(id);
      if (!row) continue;
      updateRow(row, chapterState(book, id));
      flash(row);
    }
  }

  return { renderBook, updateProgress, setSelected };
}
