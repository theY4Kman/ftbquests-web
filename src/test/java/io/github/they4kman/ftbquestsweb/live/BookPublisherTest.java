package io.github.they4kman.ftbquestsweb.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.they4kman.ftbquestsweb.http.SseBroker;
import io.github.they4kman.ftbquestsweb.model.BookView;
import io.github.they4kman.ftbquestsweb.model.ChapterState;
import io.github.they4kman.ftbquestsweb.model.Extraction;
import io.github.they4kman.ftbquestsweb.model.ProgressView;
import io.github.they4kman.ftbquestsweb.model.QuestState;
import io.github.they4kman.ftbquestsweb.model.TaskState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BookPublisherTest {
    private Extraction current;
    private int structureRuns;
    private int resetRuns;
    private int extractions;
    private final List<String> frames = new ArrayList<>();
    private SseBroker broker;
    private BookPublisher publisher;

    private static Extraction extraction(long taskProgress, Set<String> reveal) {
        ProgressView progress = new ProgressView(
                Map.of("q1", new QuestState("in_progress", "", List.of(), false, false, 0, false)),
                Map.of("t1", new TaskState(taskProgress, taskProgress + "/4", false),
                        "t2", new TaskState(0, "0/1", false)),
                Map.of(), Map.of("c1", new ChapterState(0, false, false)));
        return new Extraction(new BookView(true, null, List.of(), progress), reveal);
    }

    @BeforeEach
    void setUp() {
        current = extraction(0, Set.of("a"));
        broker = new SseBroker();
        broker.subscribe(f -> frames.add(f.get()));
        frames.clear(); // drop the initial book frame
        publisher = new BookPublisher(() -> {
            extractions++;
            return current;
        }, broker, () -> structureRuns++, () -> resetRuns++);
    }

    private void idle(int ticks) {
        for (int i = 0; i < ticks; i++) {
            publisher.apply(ChangeTracker.Flush.NONE);
        }
    }

    @Test
    void structurePublishesBookAndClearsCachesButNotIcons() {
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: book\n"));
        assertEquals(1, structureRuns);
        assertEquals(0, resetRuns);
    }

    @Test
    void resetClearsIconsAndCachesThenPublishesBook() {
        publisher.apply(ChangeTracker.Flush.RESET);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: book\n"));
        assertEquals(1, structureRuns);
        assertEquals(1, resetRuns);
    }

    @Test
    void noneDoesNothing() {
        publisher.apply(ChangeTracker.Flush.NONE);
        assertTrue(frames.isEmpty());
        assertEquals(0, structureRuns);
        assertEquals(0, extractions);
    }

    @Test
    void progressPublishesDeltaOnly() {
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        frames.clear();
        current = extraction(2, Set.of("a"));
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: progress\n"));
        assertTrue(frames.get(0).contains("t1"));
        assertFalse(frames.get(0).contains("t2"));
        assertEquals(1, structureRuns);
    }

    @Test
    void progressDeltaUpdatesCurrentBookForNewPages() {
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        current = extraction(3, Set.of("a"));
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        assertTrue(frames.get(frames.size() - 1).startsWith("event: progress\n"));
        assertTrue(broker.currentBook().contains("\"progressText\":\"3/4\""), broker.currentBook());
        List<String> late = new ArrayList<>();
        broker.subscribe(f -> late.add(f.get()));
        assertTrue(late.get(0).startsWith("event: book\n"));
        assertTrue(late.get(0).contains("\"progressText\":\"3/4\""));
    }

    @Test
    void progressIsCoalescedWithoutLosingChanges() {
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        current = extraction(1, Set.of("a"));
        publisher.apply(ChangeTracker.Flush.PROGRESS); // first progress applies at once
        frames.clear();
        int before = extractions;
        current = extraction(2, Set.of("a"));
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        current = extraction(3, Set.of("a"));
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        idle(BookPublisher.PROGRESS_INTERVAL_TICKS - 3);
        assertTrue(frames.isEmpty(), "progress within the interval is deferred");
        assertEquals(before, extractions);
        idle(1);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).contains("\"progressText\":\"3/4\""));
        assertEquals(before + 1, extractions);
        idle(BookPublisher.PROGRESS_INTERVAL_TICKS * 2);
        assertEquals(1, frames.size(), "nothing more once flushed");
    }

    @Test
    void structureIsNotDelayedByCoalescingAndAbsorbsPendingProgress() {
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        frames.clear();
        publisher.apply(ChangeTracker.Flush.PROGRESS); // deferred
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: book\n"));
        idle(BookPublisher.PROGRESS_INTERVAL_TICKS * 2);
        assertEquals(1, frames.size());
    }

    @Test
    void progressWithoutChangesPublishesNothing() {
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        frames.clear();
        current = extraction(0, Set.of("a"));
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        assertTrue(frames.isEmpty());
    }

    @Test
    void progressWithoutPreviousPublishesBook() {
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: book\n"));
        assertEquals(0, structureRuns);
    }

    @Test
    void revealChangeForcesFullBook() {
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        frames.clear();
        current = extraction(0, Set.of("a", "b"));
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: book\n"));
        assertEquals(1, structureRuns);
    }

    @Test
    void leavingWorldPublishesEmptyBook() {
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        frames.clear();
        publisher.apply(ChangeTracker.Flush.LEFT_WORLD);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: book\n"));
        assertTrue(frames.get(0).contains("\"inWorld\":false"));
        assertEquals(2, structureRuns);
        assertEquals(1, resetRuns);
        // previous extraction forgotten: next progress sends a full book
        frames.clear();
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        assertTrue(frames.get(0).startsWith("event: book\n"));
    }

    @Test
    void throwingExtractorDoesNotEscapeAndRecovers() {
        boolean[] fail = {true};
        SseBroker b = new SseBroker();
        b.subscribe(f -> frames.add(f.get()));
        frames.clear();
        BookPublisher p = new BookPublisher(() -> {
            if (fail[0]) {
                throw new IllegalStateException("mid-sync");
            }
            return current;
        }, b, () -> { }, () -> { });
        p.apply(ChangeTracker.Flush.STRUCTURE); // must not throw
        assertTrue(frames.isEmpty());
        fail[0] = false;
        for (int i = 0; i < BookPublisher.RETRY_TICKS - 2; i++) {
            p.apply(ChangeTracker.Flush.NONE);
        }
        assertTrue(frames.isEmpty(), "retry is rate limited");
        for (int i = 0; i < 3; i++) {
            p.apply(ChangeTracker.Flush.NONE);
        }
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: book\n"));
    }

    @Test
    void resetDuringBackoffStillClearsIconsOnRetry() {
        boolean[] fail = {true};
        int[] resets = {0};
        BookPublisher p = new BookPublisher(() -> {
            if (fail[0]) {
                throw new IllegalStateException("mid-sync");
            }
            return current;
        }, broker, () -> { }, () -> resets[0]++);
        p.apply(ChangeTracker.Flush.STRUCTURE);
        fail[0] = false;
        p.apply(ChangeTracker.Flush.RESET); // during backoff
        assertEquals(0, resets[0]);
        for (int i = 0; i < BookPublisher.RETRY_TICKS; i++) {
            p.apply(ChangeTracker.Flush.NONE);
        }
        assertEquals(1, resets[0]);
    }
}
