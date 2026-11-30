package io.github.they4kman.ftbquestsweb.model;

import java.util.List;

public record QuestDetails(List<List<DescLine>> pages, List<TaskView> tasks, List<RewardView> rewards) {}
