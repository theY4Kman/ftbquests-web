package io.github.they4kman.ftbquestsweb.model;

import java.util.Map;

public record ProgressDelta(Map<String, QuestState> quests, Map<String, TaskState> tasks,
    Map<String, Boolean> rewardsClaimed, Map<String, ChapterState> chapters) {
  public boolean isEmpty() {
    return quests.isEmpty() && tasks.isEmpty() && rewardsClaimed.isEmpty() && chapters.isEmpty();
  }
}
