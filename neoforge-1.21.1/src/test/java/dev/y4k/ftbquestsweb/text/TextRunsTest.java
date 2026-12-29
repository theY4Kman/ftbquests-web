package dev.y4k.ftbquestsweb.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftbquests.util.component.Alignment;
import dev.ftb.mods.ftbquests.util.component.ImageContentLine;
import dev.ftb.mods.ftbquests.util.component.PageBreakContentLine;
import dev.ftb.mods.ftbquests.util.component.QuestDescriptionLine;
import dev.ftb.mods.ftbquests.util.component.TextContentLine;
import dev.y4k.ftbquestsweb.model.DescLine;
import dev.y4k.ftbquestsweb.model.TextRun;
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
    assertNull(r.chapterLink());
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
  void questLinkIsNormalizedLikeFtbParseHexId() {
    Component lower = Component.literal("x").withStyle(
        Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, "abc")));
    TextRun r = TextRuns.of(lower).get(0);
    assertEquals("0000000000000ABC", r.questLink());
    assertNull(r.chapterLink());
    Component padded = Component.literal("x").withStyle(
        Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, "0123456789ABCDEF")));
    assertEquals("0123456789ABCDEF", TextRuns.of(padded).get(0).questLink());
  }

  @Test
  void unparsableQuestLinkIsNotALink() {
    // FTB 2001.4.13 parseHexId does not accept a '#' prefix or non-hex text.
    for (String raw : List.of("#abc", "nope", "")) {
      Component c = Component.literal("x").withStyle(
          Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, raw)));
      TextRun r = TextRuns.of(c).get(0);
      assertNull(r.questLink(), raw);
      assertNull(r.chapterLink(), raw);
    }
  }

  @Test
  void resolverDecidesQuestOrChapterLink() {
    TextRuns.LinkResolver resolver = id -> switch ((int) id) {
      case 0xc -> TextRuns.Link.chapter("000000000000000C");
      case 0xa -> TextRuns.Link.quest("000000000000000A");
      default -> null;
    };
    Function<String, TextRun> run = raw -> TextRuns.of(Component.literal("x").withStyle(
        Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, raw))), resolver).get(0);
    assertEquals("000000000000000C", run.apply("c").chapterLink());
    assertNull(run.apply("c").questLink());
    assertEquals("000000000000000A", run.apply("A").questLink());
    TextRun unknown = run.apply("b");
    assertNull(unknown.questLink());
    assertNull(unknown.chapterLink());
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

  private static List<List<DescLine>> desc(String... raw) {
    List<QuestDescriptionLine> parsed = java.util.Arrays.stream(raw)
        .<QuestDescriptionLine>map(s -> s.equals("{@pagebreak}") ? PageBreakContentLine.INSTANCE
            : new TextContentLine(Component.literal(s))).toList();
    return TextRuns.description(parsed, i -> List.of(), TextRuns.ANY_QUEST);
  }

  private static List<String> texts(List<DescLine> page) {
    return page.stream().map(l -> ((DescLine.Text) l).runs().stream().map(TextRun::text)
        .reduce("", String::concat)).toList();
  }

  @Test
  void pageBreaksFollowTypedDescription() {
    List<List<DescLine>> pages = desc("a", "{@pagebreak}", "b", "c");
    assertEquals(2, pages.size());
    assertEquals(List.of("a"), texts(pages.get(0)));
    assertEquals(List.of("b", "c"), texts(pages.get(1)));
  }

  @Test
  void pageBreakEdgeCasesMatchBuildDescriptionIndex() {
    assertEquals(1, desc("a", "{@pagebreak}").size(), "no trailing empty page");
    List<List<DescLine>> leading = desc("{@pagebreak}", "a");
    assertEquals(2, leading.size(), "a leading break gives an empty first page");
    assertTrue(leading.get(0).isEmpty());
    assertEquals(0, desc().size());
    assertEquals(1, desc(" {@pagebreak}").size(), "ordinary text stays on the current page");
    List<List<DescLine>> twice = desc("a", "{@pagebreak}", "{@pagebreak}", "b");
    assertEquals(3, twice.size());
    assertTrue(twice.get(1).isEmpty());
  }

  @Test
  void typedImage() {
    ImageContentLine img = ImageContentLine.createDefault();
    img.setResource("minecraft:textures/item/apple.png");
    img.setWidth(24);
    img.setHeight(16);
    img.setAlign(Alignment.RIGHT);
    img.setFit(true);
    var pages = TextRuns.description(List.of(img), i -> List.of("image"), TextRuns.ANY_QUEST);
    assertEquals(new DescLine.Image(List.of("image"), 24, 16, "right", true), pages.get(0).get(0));
  }

  @Test
  void imageLine() {
    ImageComponent img = new ImageComponent();
    img.setWidth(64);
    img.setHeight(32);
    img.setAlign(ImageComponent.ImageAlign.LEFT);
    img.setFit(true);
    Component line = Component.empty().append(MutableComponent.create(img));
    Function<Icon, List<String>> ref = i -> List.of("ref");
    List<List<DescLine>> pages = TextRuns.description(List.of(new TextContentLine(line)), ref, TextRuns.ANY_QUEST);
    assertEquals(1, pages.size());
    assertEquals(new DescLine.Image(ref.apply(img.getImage()), 64, 32, "left", true), pages.get(0).get(0));
  }
}
