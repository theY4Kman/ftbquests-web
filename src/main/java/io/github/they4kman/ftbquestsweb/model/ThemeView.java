package io.github.they4kman.ftbquestsweb.model;

import java.util.List;
import java.util.Map;

/** {@code labels}: FTB's own translated UI strings the page shows (e.g. "optional", "repeatable"). */
public record ThemeView(Map<String, String> colors, Map<String, List<String>> icons, Map<String, String> labels) {}
