package dev.y4k.ftbquestsweb.model;

import java.util.List;

public record QuestDetails(List<List<DescLine>> pages, List<TaskView> tasks, List<RewardView> rewards) {}
