package io.github.they4kman.ftbquestsweb.live;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChangeTrackerTest {
    @Test
    void priority() {
        ChangeTracker t = new ChangeTracker();
        assertEquals(ChangeTracker.Flush.NONE, t.takeFlush());
        t.markProgress();
        t.markStructure();
        assertEquals(ChangeTracker.Flush.STRUCTURE, t.takeFlush());
        assertEquals(ChangeTracker.Flush.NONE, t.takeFlush());
        t.markLeftWorld();
        t.markStructure();
        assertEquals(ChangeTracker.Flush.LEFT_WORLD, t.takeFlush());
        t.markProgress();
        assertEquals(ChangeTracker.Flush.PROGRESS, t.takeFlush());
    }

    @Test
    void resetOutranksStructureButNotLeavingWorld() {
        ChangeTracker t = new ChangeTracker();
        t.markStructure();
        t.markReset();
        t.markProgress();
        assertEquals(ChangeTracker.Flush.RESET, t.takeFlush());
        assertEquals(ChangeTracker.Flush.NONE, t.takeFlush());
        t.markReset();
        t.markLeftWorld();
        assertEquals(ChangeTracker.Flush.LEFT_WORLD, t.takeFlush());
    }
}
