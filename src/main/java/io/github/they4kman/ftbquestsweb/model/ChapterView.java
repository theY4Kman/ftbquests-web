package io.github.they4kman.ftbquestsweb.model;

import java.util.List;
import java.util.Map;

public record ChapterView(String id, List<TextRun> title, List<String> icon, String defaultShape,
    List<QuestView> quests, List<LinkView> links, List<ImageView> images,
    Map<String, String> lineColors) {}
