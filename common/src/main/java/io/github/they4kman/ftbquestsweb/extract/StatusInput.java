package io.github.they4kman.ftbquestsweb.extract;

public record StatusInput(boolean canStart, boolean completed, boolean started, boolean depsComplete,
    boolean unclaimedRewards, boolean pinned, boolean flexibleAllTasksDone) {}
