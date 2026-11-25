package io.github.they4kman.ftbquestsweb.model;

import java.util.List;

public record ImageView(List<String> icon, double x, double y, double width, double height,
    double rotation, int alpha, int order, boolean alignToCorner) {}
