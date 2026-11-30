package io.github.they4kman.ftbquestsweb.text;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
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
  /** Where a quest-book link (CHANGE_PAGE click) leads: a quest or a chapter code string. */
  public record Link(boolean chapter, String id) {
    public static Link quest(String id) {
      return new Link(false, id);
    }

    public static Link chapter(String id) {
      return new Link(true, id);
    }
  }

  /** Resolves an id parsed from a CHANGE_PAGE click to a link target, or null if it leads nowhere. */
  @FunctionalInterface
  public interface LinkResolver {
    @Nullable Link resolve(long id);
  }

  /** Without a quest file to look objects up in: treat every parsable id as a quest. */
  public static final LinkResolver ANY_QUEST = id -> Link.quest(QuestObjectBase.getCodeString(id));

  private TextRuns() {}

  public static List<TextRun> of(Component c) {
    return of(c, ANY_QUEST);
  }

  public static List<TextRun> of(Component c, LinkResolver links) {
    List<TextRun> out = new ArrayList<>();
    c.visit((style, text) -> {
      if (!text.isEmpty()) {
        add(out, toRun(style, text, links));
      }
      return Optional.empty();
    }, Style.EMPTY);
    return out;
  }

  public static List<List<DescLine>> description(List<String> raw, List<Component> lines,
      Function<Icon, List<String>> iconRef) {
    return description(raw, lines, iconRef, ANY_QUEST);
  }

  /**
   * Splits a quest description into pages exactly like FTB's Quest.buildDescriptionIndex (raw lines equal
   * to Quest.PAGEBREAK_CODE separate pages; no trailing empty page) and ViewQuestPanel (parsed lines by
   * index, bounded by the parsed list). Lines whose contents (searched recursively through siblings) are
   * an ImageComponent become DescLine.Image.
   */
  public static List<List<DescLine>> description(List<String> raw, List<Component> lines,
      Function<Icon, List<String>> iconRef, LinkResolver links) {
    List<List<DescLine>> pages = new ArrayList<>();
    int start = 0;
    for (int i = 0; i < raw.size(); i++) {
      if (raw.get(i).equals(Quest.PAGEBREAK_CODE)) {
        pages.add(page(lines, start, i - 1, iconRef, links));
        start = i + 1;
      }
    }
    if (start < raw.size()) {
      pages.add(page(lines, start, raw.size() - 1, iconRef, links));
    }
    return pages;
  }

  private static List<DescLine> page(List<Component> lines, int first, int last,
      Function<Icon, List<String>> iconRef, LinkResolver links) {
    List<DescLine> page = new ArrayList<>();
    for (int i = first; i <= last && i < lines.size(); i++) {
      Component line = lines.get(i);
      ImageComponent img = findImage(line);
      if (img != null) {
        page.add(new DescLine.Image(iconRef.apply(img.getImage()), img.getWidth(), img.getHeight(),
            img.getAlign().name().toLowerCase(java.util.Locale.ROOT), img.isFit()));
      } else {
        page.add(new DescLine.Text(of(line, links)));
      }
    }
    return page;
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

  private static TextRun toRun(Style style, String text, LinkResolver links) {
    TextColor tc = style.getColor();
    String color = tc == null ? null : String.format("#%06x", tc.getValue());
    String questLink = null;
    String chapterLink = null;
    String url = null;
    ClickEvent click = style.getClickEvent();
    if (click != null) {
      if (click.getAction() == ClickEvent.Action.CHANGE_PAGE) {
        // Same parsing as FTB's ViewQuestPanel click handler.
        Link link = QuestObjectBase.parseHexId(click.getValue()).map(links::resolve).orElse(null);
        if (link != null && link.chapter()) {
          chapterLink = link.id();
        } else if (link != null) {
          questLink = link.id();
        }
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
        hover = of(tip, links);
      }
    }
    return new TextRun(text, color, style.isBold(), style.isItalic(), style.isUnderlined(),
        style.isStrikethrough(), style.isObfuscated(), questLink, chapterLink, url, hover);
  }

  private static void add(List<TextRun> out, TextRun r) {
    if (!out.isEmpty()) {
      TextRun p = out.get(out.size() - 1);
      if (sameStyle(p, r)) {
        out.set(out.size() - 1, new TextRun(p.text() + r.text(), p.color(), p.bold(), p.italic(),
            p.underlined(), p.strikethrough(), p.obfuscated(), p.questLink(), p.chapterLink(), p.url(),
            p.hover()));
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
        && java.util.Objects.equals(a.chapterLink(), b.chapterLink())
        && java.util.Objects.equals(a.url(), b.url())
        && java.util.Objects.equals(a.hover(), b.hover());
  }
}
