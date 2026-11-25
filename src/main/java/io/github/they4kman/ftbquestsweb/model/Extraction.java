package io.github.they4kman.ftbquestsweb.model;

import java.util.Set;

public record Extraction(BookView book, Set<String> revealKey) {}
