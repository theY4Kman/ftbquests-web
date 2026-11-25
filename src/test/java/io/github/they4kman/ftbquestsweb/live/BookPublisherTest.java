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
    private final List<String> frames = new ArrayList<>();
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
        SseBroker broker = new SseBroker();
        broker.subscribe(frames::add);
        frames.clear(); // drop the initial book frame
        publisher = new BookPublisher(() -> current, broker, () -> structureRuns++);
    }

    @Test
    void structurePublishesBookAndClears() {
        publisher.apply(ChangeTracker.Flush.STRUCTURE);
        assertEquals(1, frames.size());
        assertTrue(frames.get(0).startsWith("event: book\n"));
        assertEquals(1, structureRuns);
    }

    @Test
    void noneDoesNothing() {
        publisher.apply(ChangeTracker.Flush.NONE);
        assertTrue(frames.isEmpty());
        assertEquals(0, structureRuns);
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
        // previous extraction forgotten: next progress sends a full book
        frames.clear();
        publisher.apply(ChangeTracker.Flush.PROGRESS);
        assertTrue(frames.get(0).startsWith("event: book\n"));
    }

    @Test
    void throwingExtractorDoesNotEscapeAndRecovers() {
        boolean[] fail = {true};
        SseBroker broker = new SseBroker();
        broker.subscribe(frames::add);
        frames.clear();
        BookPublisher p = new BookPublisher(() -> {
            if (fail[0]) {
                throw new IllegalStateException("mid-sync");
            }
            return current;
        }, broker, () -> { });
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
}
