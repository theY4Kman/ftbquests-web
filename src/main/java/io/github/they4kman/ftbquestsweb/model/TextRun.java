package io.github.they4kman.ftbquestsweb.model;

import java.util.List;
import org.jetbrains.annotations.Nullable;

public record TextRun(String text, @Nullable String color, boolean bold, boolean italic,
    boolean underlined, boolean strikethrough, boolean obfuscated,
    @Nullable String questLink, @Nullable String url, @Nullable List<TextRun> hover) {}
