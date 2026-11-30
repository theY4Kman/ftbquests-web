package io.github.they4kman.ftbquestsweb.extract;

/** Pure mirrors of the task/reward filtering in FTB Quests' ViewQuestPanel.addWidgets. */
public final class DetailVisibility {
  private DetailVisibility() {}

  /** True when the task list stops after this task (sequential quest, not editing, task incomplete). */
  public static boolean stopsAfterTask(boolean canEdit, boolean sequential, boolean taskCompleted) {
    return !canEdit && sequential && !taskCompleted;
  }

  public static boolean rewardVisible(boolean canEdit, boolean blocked, boolean invisibleAutoClaim) {
    return canEdit || (!blocked && !invisibleAutoClaim);
  }
}
