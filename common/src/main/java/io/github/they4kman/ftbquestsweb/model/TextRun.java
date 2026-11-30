package io.github.they4kman.ftbquestsweb.model;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/** At most one of questLink / chapterLink / url is set. Link ids are FTB code strings of objects in the file. */
public record TextRun(String text, @Nullable String color, boolean bold, boolean italic,
    boolean underlined, boolean strikethrough, boolean obfuscated,
    @Nullable String questLink, @Nullable String chapterLink, @Nullable String url,
    @Nullable List<TextRun> hover) {}
