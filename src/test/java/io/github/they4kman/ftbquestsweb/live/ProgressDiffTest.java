package io.github.they4kman.ftbquestsweb.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.they4kman.ftbquestsweb.model.BookView;
import io.github.they4kman.ftbquestsweb.model.ChapterState;
import io.github.they4kman.ftbquestsweb.model.Extraction;
import io.github.they4kman.ftbquestsweb.model.ProgressDelta;
import io.github.they4kman.ftbquestsweb.model.ProgressView;
import io.github.they4kman.ftbquestsweb.model.QuestState;
import io.github.they4kman.ftbquestsweb.model.TaskState;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ProgressDiffTest {
    private static ProgressView view(Map<String, QuestState> quests, Map<String, TaskState> tasks,
                                     Map<String, Boolean> rewards, Map<String, ChapterState> chapters) {
        return new ProgressView(quests, tasks, rewards, chapters);
    }

    private static ProgressView baseline() {
        Map<String, QuestState> quests = new LinkedHashMap<>();
        quests.put("q1", new QuestState("in_progress", "", java.util.List.of(), false, false, 50, false));
        Map<String, TaskState> tasks = new LinkedHashMap<>();
        tasks.put("t1", new TaskState(12, "12/20", false));
        tasks.put("t2", new TaskState(3, "3/3", true));
        Map<String, Boolean> rewards = new LinkedHashMap<>();
        rewards.put("r1", false);
        Map<String, ChapterState> chapters = new LinkedHashMap<>();
        chapters.put("c1", new ChapterState(40, false, false));
        return view(quests, tasks, rewards, chapters);
    }

    @Test
    void unchangedIsEmpty() {
        assertTrue(ProgressDiff.diff(baseline(), baseline()).isEmpty());
    }

    @Test
    void changedTaskOnly() {
        ProgressView prev = baseline();
        Map<String, TaskState> tasks = new LinkedHashMap<>(prev.tasks());
        tasks.put("t1", new TaskState(13, "13/20", false));
        ProgressView next = view(prev.quests(), tasks, prev.rewardsClaimed(), prev.chapters());

        ProgressDelta delta = ProgressDiff.diff(prev, next);

        assertEquals(Map.of("t1", new TaskState(13, "13/20", false)), delta.tasks());
        assertTrue(delta.quests().isEmpty());
        assertTrue(delta.chapters().isEmpty());
        assertTrue(delta.rewardsClaimed().isEmpty());
    }

    @Test
    void rewardClaimed() {
        ProgressView prev = baseline();
        Map<String, Boolean> rewards = new LinkedHashMap<>(prev.rewardsClaimed());
        rewards.put("r1", true);
        ProgressView next = view(prev.quests(), prev.tasks(), rewards, prev.chapters());

        ProgressDelta delta = ProgressDiff.diff(prev, next);

        assertEquals(Map.of("r1", true), delta.rewardsClaimed());
        assertTrue(delta.tasks().isEmpty());
    }

    @Test
    void newEntryIncluded() {
        ProgressView prev = baseline();
        Map<String, QuestState> quests = new LinkedHashMap<>(prev.quests());
        QuestState fresh = new QuestState("available", "", java.util.List.of(), false, false, 0, false);
        quests.put("q2", fresh);
        ProgressView next = view(quests, prev.tasks(), prev.rewardsClaimed(), prev.chapters());

        ProgressDelta delta = ProgressDiff.diff(prev, next);

        assertEquals(Map.of("q2", fresh), delta.quests());
    }

    @Test
    void revealChangeForcesFullBook() {
        BookView book = BookView.empty();
        Extraction prev = new Extraction(book, Set.of("q1"));
        Extraction next = new Extraction(book, Set.of("q1", "q2"));

        assertTrue(ProgressDiff.needsFullBook(prev, next));
    }

    @Test
    void identicalRevealKeysDoNotForceFullBook() {
        BookView book = BookView.empty();
        Extraction prev = new Extraction(book, Set.of("q1", "q2"));
        Extraction next = new Extraction(book, Set.of("q2", "q1"));

        assertFalse(ProgressDiff.needsFullBook(prev, next));
    }
}
