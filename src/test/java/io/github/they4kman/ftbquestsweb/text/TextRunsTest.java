package io.github.they4kman.ftbquestsweb.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import io.github.they4kman.ftbquestsweb.model.DescLine;
import io.github.they4kman.ftbquestsweb.model.TextRun;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

class TextRunsTest {
  @Test
  void plainLiteral() {
    List<TextRun> runs = TextRuns.of(Component.literal("hi"));
    assertEquals(1, runs.size());
    TextRun r = runs.get(0);
    assertEquals("hi", r.text());
    assertNull(r.color());
    assertFalse(r.bold());
    assertFalse(r.italic());
    assertFalse(r.underlined());
    assertFalse(r.strikethrough());
    assertFalse(r.obfuscated());
    assertNull(r.questLink());
    assertNull(r.url());
    assertNull(r.hover());
  }

  @Test
  void styledSiblings() {
    Component c = Component.literal("a").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
        .append(Component.literal("b"));
    List<TextRun> runs = TextRuns.of(c);
    assertEquals(1, runs.size());
    assertEquals("ab", runs.get(0).text());
    assertEquals("#ff5555", runs.get(0).color());
    assertTrue(runs.get(0).bold());
  }

  @Test
  void differingStylesNotMerged() {
    Component c = Component.literal("a").append(Component.literal("b").withStyle(ChatFormatting.ITALIC));
    List<TextRun> runs = TextRuns.of(c);
    assertEquals(2, runs.size());
    assertTrue(runs.get(1).italic());
  }

  @Test
  void questLink() {
    Component c = Component.literal("x").withStyle(
        Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, "0123456789ABCDEF")));
    assertEquals("0123456789ABCDEF", TextRuns.of(c).get(0).questLink());
  }

  @Test
  void urlOnlyHttp() {
    Component ok = Component.literal("x").withStyle(
        Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, "https://x.y")));
    Component bad = Component.literal("x").withStyle(
        Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, "file:///etc")));
    assertEquals("https://x.y", TextRuns.of(ok).get(0).url());
    assertNull(TextRuns.of(bad).get(0).url());
  }

  @Test
  void hoverText() {
    Component c = Component.literal("x").withStyle(
        Style.EMPTY.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("tip"))));
    assertEquals("tip", TextRuns.of(c).get(0).hover().get(0).text());
  }

  @Test
  void pageBreaks() {
    List<List<DescLine>> pages = TextRuns.description(
        List.of(Component.literal("a"), Component.literal("{@pagebreak}"), Component.literal("b")),
        i -> List.of());
    assertEquals(2, pages.size());
    assertEquals(1, pages.get(0).size());
    assertTrue(pages.get(0).get(0) instanceof DescLine.Text);
    assertEquals(1, pages.get(1).size());
    assertTrue(pages.get(1).get(0) instanceof DescLine.Text);
  }

  @Test
  void imageLine() {
    ImageComponent img = new ImageComponent();
    img.width = 64;
    img.height = 32;
    img.align = ImageComponent.ImageAlign.LEFT;
    img.fit = true;
    Component line = Component.empty().append(MutableComponent.create(img));
    Function<Icon, List<String>> ref = i -> List.of("ref");
    List<List<DescLine>> pages = TextRuns.description(List.of(line), ref);
    assertEquals(1, pages.size());
    assertEquals(new DescLine.Image(ref.apply(img.image), 64, 32, "left", true), pages.get(0).get(0));
  }
}
