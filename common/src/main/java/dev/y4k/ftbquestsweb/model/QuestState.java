package dev.y4k.ftbquestsweb.model;

import java.util.List;

public record QuestState(String status, String outline, List<String> badge, boolean dimmed,
    boolean lockIcon, int percent, boolean editorOnly) {}
