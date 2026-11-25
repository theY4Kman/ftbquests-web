package io.github.they4kman.ftbquestsweb.model;

import java.util.List;
import org.jetbrains.annotations.Nullable;

public record QuestView(String id, double x, double y, double width, double height, String shape,
    List<String> icon, double iconScale, List<TextRun> title, List<TextRun> subtitle,
    List<String> dependencies, boolean hideDependencyLines, boolean optional,
    boolean repeatable, int minRequiredDependencies, @Nullable QuestDetails details) {}
