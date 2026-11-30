package io.github.they4kman.ftbquestsweb.model;

import java.util.List;

public record TaskView(String id, List<TextRun> title, List<String> icon, boolean hideProgressNumbers) {}
