// Cycling icons (pure). Multi-frame icons advance one frame per second, like FTB's animated icons.

export function frameAt(icon, nowMs) {
  if (!icon || !icon.length) return null;
  return icon[Math.floor(nowMs / 1000) % icon.length];
}
