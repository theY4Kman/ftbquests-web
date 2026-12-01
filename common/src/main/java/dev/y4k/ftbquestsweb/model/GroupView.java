package dev.y4k.ftbquestsweb.model;

import java.util.List;

public record GroupView(String id, List<TextRun> title, List<String> icon, List<ChapterView> chapters) {}
