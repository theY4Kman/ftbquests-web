package io.github.they4kman.ftbquestsweb.model;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * A dependency the player can see, for the details panel. {@code quest} is null when the dependency is
 * not a quest (e.g. a chapter); {@code chapter} is the chapter to select.
 */
public record DepView(@Nullable String quest, @Nullable String chapter, List<TextRun> title) {}
