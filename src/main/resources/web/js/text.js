// Rich text runs (TextRun JSON) -> styled DOM. Run text is only ever set via textContent.

const SAFE_URL = /^https?:\/\//i;
const OBF_GLYPHS = 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789#$%&?!';

export function runStyle(run) {
  const css = {};
  if (run.color) css.color = run.color;
  if (run.bold) css.fontWeight = 'bold';
  if (run.italic) css.fontStyle = 'italic';
  const deco = [run.underlined && 'underline', run.strikethrough && 'line-through'].filter(Boolean);
  if (deco.length) css.textDecoration = deco.join(' ');
  return {
    css,
    className: run.obfuscated ? 'obf' : '',
    href: run.url && SAFE_URL.test(run.url) ? run.url : null,
    questLink: run.questLink || null,
    chapterLink: run.chapterLink || null,
    title: run.hover?.length ? run.hover.map((h) => h.text).join('') : null,
  };
}

let obfTimer = null;
function startObfTicker(doc) {
  if (obfTimer) return;
  obfTimer = setInterval(() => {
    for (const el of doc.querySelectorAll('.obf[data-text]')) {
      el.textContent = [...el.dataset.text]
        .map((c) => (/\s/.test(c) ? c : OBF_GLYPHS[Math.floor(Math.random() * OBF_GLYPHS.length)]))
        .join('');
    }
  }, 100);
}

// Same runs without any links (for text placed inside another link).
export function stripLinks(runs) {
  return (runs || []).map(({ questLink, chapterLink, url, ...rest }) => rest);
}

export function renderRuns(doc, runs, { onQuestLink, onChapterLink } = {}) {
  const frag = doc.createDocumentFragment();
  for (const run of runs || []) {
    const style = runStyle(run);
    let el;
    if (style.href) {
      el = doc.createElement('a');
      el.href = style.href;
      el.target = '_blank';
      el.rel = 'noopener';
    } else if (style.questLink || style.chapterLink) {
      el = doc.createElement('a');
      el.href = '#';
      el.addEventListener('click', (e) => {
        e.preventDefault();
        if (style.questLink) onQuestLink?.(style.questLink);
        else onChapterLink?.(style.chapterLink);
      });
    } else {
      el = doc.createElement('span');
    }
    el.textContent = run.text ?? '';
    Object.assign(el.style, style.css);
    if (style.className) {
      el.className = style.className;
      el.dataset.text = run.text ?? '';
      startObfTicker(doc);
    }
    if (style.title) el.title = style.title;
    frag.append(el);
  }
  return frag;
}
