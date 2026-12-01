package dev.y4k.ftbquestsweb.model;

import java.util.Map;

public record ProgressView(Map<String, QuestState> quests, Map<String, TaskState> tasks,
    Map<String, Boolean> rewardsClaimed, Map<String, ChapterState> chapters) {}
