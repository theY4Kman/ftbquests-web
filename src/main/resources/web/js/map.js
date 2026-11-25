// Chapter map geometry (pure). Mirrors FTB QuestPanel.alignWidgets (v2001.4.13) without the scroll margin.

export const BUTTON_SIZE = 24;
export const BUTTON_SPACING = 4;

const DEFAULT_LINE_COLORS = { completed: '#FF00FF00', uncompleted: '#FF808080', requires: '#FFFFFFFF', requiredFor: '#FFFFFFFF' };

export function lineColors(chapter) {
  return { ...DEFAULT_LINE_COLORS, ...(chapter.lineColors || {}) };
}

// Items in draw order: images (by order), then quests, then links.
export function layout(chapter) {
  const bs = BUTTON_SIZE;
  const bp = BUTTON_SPACING;
  const entries = [
    ...[...(chapter.images || [])].sort((a, b) => (a.order ?? 0) - (b.order ?? 0)).map((ref) => ({ kind: 'image', id: null, ref })),
    ...(chapter.quests || []).map((ref) => ({ kind: 'quest', id: ref.id, ref })),
    ...(chapter.links || []).map((ref) => ({ kind: 'link', id: ref.id, ref })),
  ];
  if (!entries.length) return { items: [], width: 0, height: 0 };

  let minX = Infinity, minY = Infinity, maxX = -Infinity, maxY = -Infinity;
  for (const { ref } of entries) {
    minX = Math.min(minX, ref.x - ref.width / 2);
    minY = Math.min(minY, ref.y - ref.height / 2);
    maxX = Math.max(maxX, ref.x + ref.width / 2);
    maxY = Math.max(maxY, ref.y + ref.height / 2);
  }

  const items = entries.map(({ kind, id, ref }) => ({
    kind,
    id,
    ref,
    x: (ref.x - minX - ref.width / 2) * (bs + bp) + bp / 2 + (bp * (ref.width - 1)) / 2,
    y: (ref.y - minY - ref.height / 2) * (bs + bp) + bp / 2 + (bp * (ref.height - 1)) / 2,
    w: bs * ref.width,
    h: bs * ref.height,
  }));
  return { items, width: (maxX - minX) * (bs + bp), height: (maxY - minY) * (bs + bp) };
}

// One line per (shown quest, dependency on this chapter). `from` is the dependency, `to` the dependent.
// `dimmed` marks lines of unavailable quests (FTB halves their alpha).
export function dependencyLines(chapter, progress) {
  const colors = lineColors(chapter);
  const rects = new Map(layout(chapter).items.filter((i) => i.kind === 'quest').map((i) => [i.id, i]));
  const lines = [];
  for (const quest of chapter.quests || []) {
    if (quest.hideDependencyLines) continue;
    const to = rects.get(quest.id);
    const state = progress?.quests?.[quest.id];
    const dimmed = !!state?.dimmed;
    const complete = !dimmed && state?.status === 'completed';
    for (const depId of quest.dependencies || []) {
      const from = rects.get(depId);
      if (!from) continue;
      lines.push({
        from: depId,
        to: quest.id,
        x1: from.x + from.w / 2,
        y1: from.y + from.h / 2,
        x2: to.x + to.w / 2,
        y2: to.y + to.h / 2,
        color: complete ? colors.completed : colors.uncompleted,
        dimmed,
      });
    }
  }
  return lines;
}
