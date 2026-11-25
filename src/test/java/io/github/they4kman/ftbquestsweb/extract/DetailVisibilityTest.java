package io.github.they4kman.ftbquestsweb.extract;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DetailVisibilityTest {
  @Test
  void sequentialStopsAtFirstIncompleteTaskUnlessEditing() {
    assertEquals(true, DetailVisibility.stopsAfterTask(false, true, false));
    assertEquals(false, DetailVisibility.stopsAfterTask(false, true, true));
    assertEquals(false, DetailVisibility.stopsAfterTask(false, false, false));
    assertEquals(false, DetailVisibility.stopsAfterTask(true, true, false));
  }

  @Test
  void rewardVisibility() {
    assertEquals(true, DetailVisibility.rewardVisible(false, false, false));
    assertEquals(false, DetailVisibility.rewardVisible(false, true, false));
    assertEquals(false, DetailVisibility.rewardVisible(false, false, true));
    assertEquals(true, DetailVisibility.rewardVisible(true, true, true));
  }
}
