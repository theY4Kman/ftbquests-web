package io.github.they4kman.ftbquestsweb.text;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import io.github.they4kman.ftbquestsweb.model.DescLine;
import io.github.they4kman.ftbquestsweb.model.TextRun;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.jetbrains.annotations.Nullable;

/** Flattens Minecraft text components into style-annotated runs. */
public final class TextRuns {
  /** Mirrors dev.ftb.mods.ftbquests.quest.Quest.PAGEBREAK_CODE. */
  private static final String PAGEBREAK_CODE = "{@pagebreak}";

  private TextRuns() {}

  public static List<TextRun> of(Component c) {
    List<TextRun> out = new ArrayList<>();
    c.visit((style, text) -> {
      if (!text.isEmpty()) {
        add(out, toRun(style, text));
      }
      return Optional.empty();
    }, Style.EMPTY);
    return out;
  }

  /**
   * Splits FTB description lines into pages at pagebreak lines; lines whose contents (searched
   * recursively through siblings) are an ImageComponent become DescLine.Image.
   */
  public static List<List<DescLine>> description(List<Component> lines, Function<Icon, List<String>> iconRef) {
    List<List<DescLine>> pages = new ArrayList<>();
    List<DescLine> page = new ArrayList<>();
    for (Component line : lines) {
      if (line.getString().trim().equals(PAGEBREAK_CODE)) {
        pages.add(page);
        page = new ArrayList<>();
        continue;
      }
      ImageComponent img = findImage(line);
      if (img != null) {
        page.add(new DescLine.Image(iconRef.apply(img.image), img.width, img.height,
            img.align.name().toLowerCase(java.util.Locale.ROOT), img.fit));
      } else {
        page.add(new DescLine.Text(of(line)));
      }
    }
    pages.add(page);
    return pages;
  }

  @Nullable
  private static ImageComponent findImage(Component c) {
    if (c.getContents() instanceof ImageComponent img) {
      return img;
    }
    for (Component sibling : c.getSiblings()) {
      ImageComponent found = findImage(sibling);
      if (found != null) {
        return found;
      }
    }
    return null;
  }

  private static TextRun toRun(Style style, String text) {
    TextColor tc = style.getColor();
    String color = tc == null ? null : String.format("#%06x", tc.getValue());
    String questLink = null;
    String url = null;
    ClickEvent click = style.getClickEvent();
    if (click != null) {
      if (click.getAction() == ClickEvent.Action.CHANGE_PAGE) {
        questLink = click.getValue();
      } else if (click.getAction() == ClickEvent.Action.OPEN_URL) {
        String v = click.getValue();
        String lower = v.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
          url = v;
        }
      }
    }
    List<TextRun> hover = null;
    HoverEvent he = style.getHoverEvent();
    if (he != null) {
      Component tip = he.getValue(HoverEvent.Action.SHOW_TEXT);
      if (tip != null) {
        hover = of(tip);
      }
    }
    return new TextRun(text, color, style.isBold(), style.isItalic(), style.isUnderlined(),
        style.isStrikethrough(), style.isObfuscated(), questLink, url, hover);
  }

  private static void add(List<TextRun> out, TextRun r) {
    if (!out.isEmpty()) {
      TextRun p = out.get(out.size() - 1);
      if (sameStyle(p, r)) {
        out.set(out.size() - 1, new TextRun(p.text() + r.text(), p.color(), p.bold(), p.italic(),
            p.underlined(), p.strikethrough(), p.obfuscated(), p.questLink(), p.url(), p.hover()));
        return;
      }
    }
    out.add(r);
  }

  private static boolean sameStyle(TextRun a, TextRun b) {
    return java.util.Objects.equals(a.color(), b.color()) && a.bold() == b.bold()
        && a.italic() == b.italic() && a.underlined() == b.underlined()
        && a.strikethrough() == b.strikethrough() && a.obfuscated() == b.obfuscated()
        && java.util.Objects.equals(a.questLink(), b.questLink())
        && java.util.Objects.equals(a.url(), b.url())
        && java.util.Objects.equals(a.hover(), b.hover());
  }
}
