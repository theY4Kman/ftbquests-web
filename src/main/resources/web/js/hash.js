// Pure URL-hash helpers: "#c=<chapterId>&q=<questId>".

export function parseHash(hash) {
  const params = new URLSearchParams((hash || '').replace(/^#/, ''));
  return { chapter: params.get('c') || null, quest: params.get('q') || null };
}

export function formatHash({ chapter, quest }) {
  const params = new URLSearchParams();
  if (chapter) params.set('c', chapter);
  if (quest) params.set('q', quest);
  const s = params.toString();
  return s ? '#' + s : '';
}
