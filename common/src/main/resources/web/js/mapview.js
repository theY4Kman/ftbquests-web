// Chapter map rendering (DOM): pan/zoom viewport, quest nodes, dependency lines.
import { layout, dependencyLines, lineColors, fitView } from './map.js';
import { frameAt } from './icons.js';
import { findQuest, findChapter, cssColor, questMarkers } from './state.js';
import { plainText } from './chapters.js';

const SVG_NS = 'http://www.w3.org/2000/svg';
const MIN_ZOOM = 0.25;
const MAX_ZOOM = 4;
const DRAG_THRESHOLD = 4;
const FLASH_MS = 1500;
const MAX_ICON_RETRIES = 30;
const FIT_MARGIN = 24;

const maps = new WeakMap(); // container -> map state (survives re-renders, keeps pan/zoom)

// --- cycling icons: one shared timer updates every <img data-icon> ---

let ticker = null;
function startTicker() {
  if (ticker) return;
  ticker = setInterval(() => {
    const now = Date.now();
    for (const img of document.querySelectorAll('img[data-icon]')) {
      const id = frameAt(img.dataset.icon.split(','), now);
      const src = `/icon/${id}.png`;
      if (id && img.getAttribute('src') !== src) img.src = src;
    }
  }, 1000);
}

// Shared by the details panel. Empty icon lists get no src (so no /icon/null.png request).
export function iconImg(icon, className) {
  const img = document.createElement('img');
  img.className = className;
  img.alt = '';
  img.draggable = false;
  const ids = icon || [];
  if (ids.length > 1) {
    img.dataset.icon = ids.join(',');
    startTicker();
  }
  if (!ids.length) return img;
  img.src = `/icon/${frameAt(ids, Date.now())}.png`;
  let retries = 0;
  img.addEventListener('error', () => {
    if (retries++ >= MAX_ICON_RETRIES) return;
    setTimeout(() => {
      const src = img.getAttribute('src');
      img.removeAttribute('src');
      img.src = src;
    }, 2000);
  });
  return img;
}

// --- nodes ---

function box(el, x, y, w, h) {
  Object.assign(el.style, { left: `${x}px`, top: `${y}px`, width: `${w}px`, height: `${h}px` });
}

function maskLayer(shape, layerName, className, color) {
  const el = document.createElement('div');
  el.className = `layer ${className}`;
  const url = `url(/asset/ftbquests/textures/shapes/${shape}/${layerName}.png)`;
  el.style.maskImage = url;
  el.style.webkitMaskImage = url;
  el.style.backgroundColor = color;
  return el;
}

function questState(book, id) {
  return book.progress?.quests?.[id];
}

function buildNode(book, chapter, item) {
  const quest = item.kind === 'link' ? findQuest(book, item.ref.questId)?.quest : item.ref;
  if (!quest) return null;
  const state = questState(book, quest.id);
  const rawShape = item.ref.shape;
  const shape = !rawShape || rawShape === 'default' ? chapter.defaultShape || 'circle' : rawShape;

  const node = document.createElement('div');
  node.className = `node ${item.kind}`;
  node.dataset.quest = quest.id;
  const markers = questMarkers(book, quest);
  node.title = [plainText(quest.title), ...markers.map((m) => m.text)].join('\n');
  box(node, item.x, item.y, item.w, item.h);

  node.append(
    maskLayer(shape, 'shape', 'shape', '#555555'),
    maskLayer(shape, 'background', 'background', 'rgba(255,255,255,0.588)'),
    maskLayer(shape, 'outline', 'outline', cssColor(state?.outline, '#808080')),
  );

  if (quest.icon?.length) {
    const s = ((item.w * 2) / 3) * (quest.iconScale ?? 1);
    const img = iconImg(quest.icon, 'icon');
    box(img, (item.w - s) / 2, (item.h - s) / 2, s, s);
    node.append(img);
  }

  const sel = document.createElement('div');
  sel.className = 'selection';
  sel.append(maskLayer(shape, 'outline', 'outline', '#ffffff'), maskLayer(shape, 'background', 'background', '#ffffff'));
  node.append(sel);

  if (state?.dimmed) node.append(maskLayer(shape, 'shape', 'dim', 'rgba(0,0,0,0.392)'));

  const s = item.w * (3 / 8);
  if (state?.badge?.length) {
    const badge = iconImg(state.badge, 'badge');
    box(badge, item.w - s, 0, s, s);
    node.append(badge);
  }
  if (markers.length) {
    const tag = document.createElement('div');
    tag.className = 'markers';
    for (const m of markers) {
      const span = document.createElement('span');
      span.className = `marker ${m.kind}`;
      span.textContent = m.kind === 'optional' ? '?' : '↻';
      tag.append(span);
    }
    node.append(tag);
  }
  const lock = book.theme?.icons?.lock;
  if (state?.lockIcon && lock?.length) {
    const img = iconImg(lock, 'lock');
    box(img, item.w - Math.floor(s), item.h - 1 - Math.floor(s), Math.floor(s), Math.floor(s));
    node.append(img);
  }
  return node;
}

function buildImage(item) {
  const { ref } = item;
  const img = iconImg(ref.icon, 'chapter-image');
  box(img, item.x, item.y, item.w, item.h);
  img.style.opacity = String((ref.alpha ?? 255) / 255);
  img.style.transformOrigin = ref.alignToCorner ? '0 0' : '50% 50%';
  img.style.transform = `rotate(${ref.rotation || 0}deg)`;
  return img;
}

// --- lines ---

function drawLines(m, chapter, book, selectedQuest) {
  const colors = lineColors(chapter);
  m.svg.replaceChildren();
  const all = dependencyLines(chapter, book.progress);
  const add = (l, color, dimmed) => {
    const el = document.createElementNS(SVG_NS, 'line');
    el.setAttribute('x1', l.x1);
    el.setAttribute('y1', l.y1);
    el.setAttribute('x2', l.x2);
    el.setAttribute('y2', l.y2);
    el.style.stroke = cssColor(color, '#ffffff');
    if (dimmed) el.style.opacity = '0.5';
    m.svg.append(el);
  };
  // Pass 1: ordinary lines; those touching the selected quest are drawn highlighted in pass 2.
  for (const l of all) {
    if (l.from !== selectedQuest && l.to !== selectedQuest && !l.onlyWhenSelected) add(l, l.color, l.dimmed);
  }
  if (selectedQuest) {
    for (const l of all) {
      if (l.from === selectedQuest) add(l, colors.requiredFor, false);
      else if (l.to === selectedQuest) add(l, colors.requires, false);
    }
  }
}

// --- viewport ---

function applyView(m) {
  const { x, y, zoom } = m.view;
  m.world.style.transform = `translate(${x}px, ${y}px) scale(${zoom})`;
}

// Fit the whole chapter in view (only on first show / chapter switch; re-renders keep pan and zoom).
function fitChapter(m, layoutSize) {
  const rect = m.viewport.getBoundingClientRect();
  m.view = fitView(rect.width, rect.height, layoutSize.width, layoutSize.height, FIT_MARGIN, MIN_ZOOM, MAX_ZOOM);
  applyView(m);
}

function createMap(container) {
  const viewport = document.createElement('div');
  viewport.className = 'map-viewport';
  const world = document.createElement('div');
  world.className = 'map-world';
  const svg = document.createElementNS(SVG_NS, 'svg');
  svg.setAttribute('class', 'map-lines');
  svg.setAttribute('overflow', 'visible');
  const items = document.createElement('div');
  items.className = 'map-items';
  world.append(svg, items);
  viewport.append(world);
  container.replaceChildren(viewport);

  const m = { viewport, world, svg, items, view: { x: 0, y: 0, zoom: 1 }, chapterId: null, opts: null, nodes: new Map(), flashTimers: new Map() };

  // Wheel zoom only while the pointer is over the map; the page itself keeps scrolling elsewhere.
  viewport.addEventListener('wheel', (e) => {
    e.preventDefault();
    const rect = viewport.getBoundingClientRect();
    const mx = e.clientX - rect.left;
    const my = e.clientY - rect.top;
    const zoom = Math.min(MAX_ZOOM, Math.max(MIN_ZOOM, m.view.zoom * Math.exp(-e.deltaY * 0.0015)));
    const ratio = zoom / m.view.zoom;
    m.view = { zoom, x: mx - (mx - m.view.x) * ratio, y: my - (my - m.view.y) * ratio };
    applyView(m);
  }, { passive: false });

  let drag = null;
  viewport.addEventListener('pointerdown', (e) => {
    if (e.button !== 0) return;
    drag = { sx: e.clientX, sy: e.clientY, ox: m.view.x, oy: m.view.y, moved: false, pointer: e.pointerId };
  });
  viewport.addEventListener('pointermove', (e) => {
    if (!drag || e.pointerId !== drag.pointer) return;
    const dx = e.clientX - drag.sx;
    const dy = e.clientY - drag.sy;
    if (!drag.moved && Math.hypot(dx, dy) < DRAG_THRESHOLD) return;
    if (!drag.moved) {
      drag.moved = true;
      viewport.setPointerCapture(e.pointerId);
      viewport.classList.add('dragging');
    }
    m.view = { ...m.view, x: drag.ox + dx, y: drag.oy + dy };
    applyView(m);
  });
  const endDrag = (e) => {
    if (!drag || e.pointerId !== drag.pointer) return;
    const wasDrag = drag.moved;
    drag = null;
    viewport.classList.remove('dragging');
    if (wasDrag) {
      m.suppressClick = true;
      setTimeout(() => { m.suppressClick = false; }, 0);
    }
  };
  viewport.addEventListener('pointerup', endDrag);
  viewport.addEventListener('pointercancel', endDrag);

  items.addEventListener('click', (e) => {
    if (m.suppressClick) return;
    const node = e.target.closest('.node');
    if (node && m.opts) m.opts.onSelect(node.dataset.quest);
  });
  return m;
}

function markSelected(m, selectedQuest) {
  for (const [id, els] of m.nodes) for (const el of els) el.classList.toggle('selected', id === selectedQuest);
}

// Draws (or redraws) the map for the selected chapter. A redraw of the same chapter keeps the pan/zoom;
// switching chapter fits the chapter to the view. Returns { onProgress(changed) } for incremental updates.
export function renderMap(container, store, { selectedChapter, selectedQuest, onSelect }) {
  let m = maps.get(container);
  if (!m || !container.contains(m.viewport)) {
    m = createMap(container);
    maps.set(container, m);
  }
  m.opts = { onSelect };
  const book = store.book;
  const chapter = findChapter(book, selectedChapter);
  m.items.replaceChildren();
  m.nodes.clear();
  m.chapter = chapter;
  if (!chapter) {
    m.svg.replaceChildren();
    m.chapterId = null;
    return { onProgress() {} };
  }

  const lay = layout(chapter);
  Object.assign(m.world.style, { width: `${lay.width}px`, height: `${lay.height}px` });
  m.svg.setAttribute('width', lay.width);
  m.svg.setAttribute('height', lay.height);
  for (const item of lay.items) {
    const el = item.kind === 'image' ? buildImage(item) : buildNode(book, chapter, item);
    if (!el) continue;
    m.items.append(el);
    if (item.kind !== 'image') {
      const key = el.dataset.quest;
      if (!m.nodes.has(key)) m.nodes.set(key, []);
      m.nodes.get(key).push(el);
      el.__item = item;
    }
  }
  markSelected(m, selectedQuest);
  drawLines(m, chapter, book, selectedQuest);
  if (m.chapterId !== chapter.id) {
    m.chapterId = chapter.id;
    fitChapter(m, lay);
  }
  m.selectedQuest = selectedQuest;
  return { onProgress: (changed) => onProgress(m, store, changed) };
}

function onProgress(m, store, changed) {
  const book = store.book;
  const chapter = m.chapter;
  if (!chapter) return;
  let any = false;
  for (const id of changed.quests || []) {
    const els = m.nodes.get(id);
    if (!els) continue;
    any = true;
    els.forEach((old, i) => {
      const fresh = buildNode(book, chapter, old.__item);
      if (!fresh) return;
      fresh.__item = old.__item;
      fresh.classList.toggle('selected', id === m.selectedQuest);
      fresh.classList.add('flash');
      clearTimeout(m.flashTimers.get(fresh.dataset.quest + i));
      m.flashTimers.set(fresh.dataset.quest + i, setTimeout(() => fresh.classList.remove('flash'), FLASH_MS));
      old.replaceWith(fresh);
      els[i] = fresh;
    });
  }
  if (any) drawLines(m, chapter, book, m.selectedQuest);
}
