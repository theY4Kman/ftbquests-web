package dev.y4k.ftbquestsweb.model;

import java.util.List;

public record TaskView(String id, List<TextRun> title, List<String> icon, boolean hideProgressNumbers) {}
