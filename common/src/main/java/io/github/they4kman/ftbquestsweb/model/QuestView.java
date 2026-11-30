package io.github.they4kman.ftbquestsweb.model;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * {@code dependencies}: same-chapter shown dependencies (map lines). {@code requires}: every dependency the
 * player can see, for the details panel, with {@code hiddenRequires} counting the ones they can't.
 * {@code dependencyRequirement} is FTB's DependencyRequirement id (e.g. "all_completed").
 */
public record QuestView(String id, double x, double y, double width, double height, String shape,
    List<String> icon, double iconScale, List<TextRun> title, List<TextRun> subtitle,
    List<String> dependencies, boolean hideDependencyLines, boolean hideDependentLines, boolean optional,
    boolean repeatable, int minRequiredDependencies, String dependencyRequirement, List<DepView> requires,
    int hiddenRequires, @Nullable QuestDetails details) {}
