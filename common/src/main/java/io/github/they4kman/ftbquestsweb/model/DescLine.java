package io.github.they4kman.ftbquestsweb.model;

import java.util.List;

public sealed interface DescLine permits DescLine.Text, DescLine.Image {
  record Text(List<TextRun> runs) implements DescLine {}

  record Image(List<String> icon, int width, int height, String align, boolean fit) implements DescLine {}
}
