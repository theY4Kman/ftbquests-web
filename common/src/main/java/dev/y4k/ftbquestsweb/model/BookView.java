package dev.y4k.ftbquestsweb.model;

import java.util.List;
import org.jetbrains.annotations.Nullable;

public record BookView(boolean inWorld, @Nullable ThemeView theme, List<GroupView> groups,
    @Nullable ProgressView progress) {
  public static BookView empty() {
    return new BookView(false, null, List.of(), null);
  }
}
