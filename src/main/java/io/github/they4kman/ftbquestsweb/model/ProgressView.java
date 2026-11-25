package io.github.they4kman.ftbquestsweb.model;

import java.util.Map;

public record ProgressView(Map<String, QuestState> quests, Map<String, TaskState> tasks,
    Map<String, Boolean> rewardsClaimed, Map<String, ChapterState> chapters) {}
