package io.github.they4kman.ftbquestsweb.model;

import java.util.List;
import java.util.Map;

public record ThemeView(Map<String, String> colors, Map<String, List<String>> icons) {}
