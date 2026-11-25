package io.github.they4kman.ftbquestsweb.extract;

/** Pure mirror of the status/badge decision in FTB Quests' QuestButton.draw. */
public final class QuestStatus {
  private QuestStatus() {}

  public static StatusResult of(StatusInput in) {
    String status;
    if (!in.canStart()) {
      status = "locked";
    } else if (in.completed()) {
      status = "completed";
    } else if (in.started() && in.depsComplete()) {
      status = "started";
    } else {
      status = "not_started";
    }

    Badge badge = Badge.NONE;
    if (in.canStart() && in.completed()) {
      if (in.unclaimedRewards()) {
        badge = Badge.ALERT;
      } else if (in.pinned()) {
        badge = Badge.PIN;
      } else {
        badge = Badge.CHECK;
      }
    } else if (in.canStart() && in.started() && in.flexibleAllTasksDone()) {
      badge = Badge.FLEX_CHECK;
    }
    if (badge == Badge.NONE && in.pinned()) {
      badge = Badge.PIN;
    }

    return new StatusResult(status, badge, !in.canStart() || !in.depsComplete());
  }
}
