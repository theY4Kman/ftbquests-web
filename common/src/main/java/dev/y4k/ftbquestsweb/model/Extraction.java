package dev.y4k.ftbquestsweb.model;

import java.util.Set;

public record Extraction(BookView book, Set<String> revealKey) {}
