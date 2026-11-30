package io.github.they4kman.ftbquestsweb.live;

/** Collects "something changed" flags from mixin hooks (client thread) until the next tick flushes them. */
public final class ChangeTracker {
    /**
     * In increasing priority; a higher flush implies everything a lower one does. RESET is a structure
     * change that also invalidates icon ids (new quest file from the server, or a resource reload).
     */
    public enum Flush {
        NONE, PROGRESS, STRUCTURE, RESET, LEFT_WORLD;

        public Flush max(Flush other) {
            return other.ordinal() > ordinal() ? other : this;
        }
    }

    public static final ChangeTracker INSTANCE = new ChangeTracker();

    private Flush pending = Flush.NONE;

    public synchronized void markProgress() {
        pending = pending.max(Flush.PROGRESS);
    }

    public synchronized void markStructure() {
        pending = pending.max(Flush.STRUCTURE);
    }

    public synchronized void markReset() {
        pending = pending.max(Flush.RESET);
    }

    public synchronized void markLeftWorld() {
        pending = pending.max(Flush.LEFT_WORLD);
    }

    /** Highest-priority pending flag, then reset. */
    public synchronized Flush takeFlush() {
        Flush result = pending;
        pending = Flush.NONE;
        return result;
    }
}
