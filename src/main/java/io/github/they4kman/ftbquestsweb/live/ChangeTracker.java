package io.github.they4kman.ftbquestsweb.live;

/** Collects "something changed" flags from mixin hooks (client thread) until the next tick flushes them. */
public final class ChangeTracker {
    public enum Flush { NONE, PROGRESS, STRUCTURE, LEFT_WORLD }

    public static final ChangeTracker INSTANCE = new ChangeTracker();

    private boolean progress;
    private boolean structure;
    private boolean leftWorld;

    public synchronized void markProgress() {
        progress = true;
    }

    public synchronized void markStructure() {
        structure = true;
    }

    public synchronized void markLeftWorld() {
        leftWorld = true;
    }

    /** Highest-priority pending flag (LEFT_WORLD > STRUCTURE > PROGRESS), then reset. */
    public synchronized Flush takeFlush() {
        Flush result = leftWorld ? Flush.LEFT_WORLD
                : structure ? Flush.STRUCTURE
                : progress ? Flush.PROGRESS
                : Flush.NONE;
        progress = false;
        structure = false;
        leftWorld = false;
        return result;
    }
}
