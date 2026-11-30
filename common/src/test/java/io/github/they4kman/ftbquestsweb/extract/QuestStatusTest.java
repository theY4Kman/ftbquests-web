package io.github.they4kman.ftbquestsweb.extract;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class QuestStatusTest {
  private static StatusInput in(boolean canStart, boolean completed, boolean started, boolean depsComplete,
      boolean unclaimed, boolean pinned, boolean flexDone) {
    return new StatusInput(canStart, completed, started, depsComplete, unclaimed, pinned, flexDone);
  }

  private static void check(StatusInput input, String status, Badge badge, boolean dimmed) {
    assertEquals(new StatusResult(status, badge, dimmed), QuestStatus.of(input));
  }

  @Test
  void lockedEvenIfCompleted() {
    check(in(false, true, false, false, false, false, false), "locked", Badge.NONE, true);
  }

  @Test
  void completedWithUnclaimedRewardsAlerts() {
    check(in(true, true, true, true, true, true, false), "completed", Badge.ALERT, false);
  }

  @Test
  void completedPinnedShowsPin() {
    check(in(true, true, true, true, false, true, false), "completed", Badge.PIN, false);
  }

  @Test
  void completedPlainShowsCheck() {
    check(in(true, true, true, true, false, false, false), "completed", Badge.CHECK, false);
  }

  @Test
  void startedWithDependenciesComplete() {
    check(in(true, false, true, true, false, false, false), "started", Badge.NONE, false);
  }

  @Test
  void startedWithDependenciesIncompleteIsNotStartedAndDimmed() {
    check(in(true, false, true, false, false, false, false), "not_started", Badge.NONE, true);
  }

  @Test
  void startedFlexibleAllTasksDoneShowsFlexCheck() {
    check(in(true, false, true, true, false, false, true), "started", Badge.FLEX_CHECK, false);
  }

  @Test
  void notStartedPinnedShowsPin() {
    check(in(true, false, false, true, false, true, false), "not_started", Badge.PIN, false);
  }
}
