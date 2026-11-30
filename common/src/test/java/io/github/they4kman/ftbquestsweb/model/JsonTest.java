package io.github.they4kman.ftbquestsweb.model;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {
  @Test
  void emptyBook() {
    JsonObject o = JsonParser.parseString(Json.book(BookView.empty())).getAsJsonObject();
    assertFalse(o.get("inWorld").getAsBoolean());
    assertEquals(0, o.getAsJsonArray("groups").size());
    assertFalse(o.has("theme"));
  }

  @Test
  void descLineDiscriminator() {
    QuestDetails d = new QuestDetails(
        List.of(List.of(new DescLine.Text(List.of()), new DescLine.Image(List.of("i1"), 100, 50, "left", true))),
        List.of(), List.of());
    QuestView q = new QuestView("q", 0, 0, 1, 1, "circle", List.of(), 1, List.of(), List.of(),
        List.of(), false, false, false, false, 0, "all_completed", List.of(), 0, d);
    ChapterView c = new ChapterView("c", List.of(), List.of(), "circle", List.of(q), List.of(), List.of(), Map.of());
    BookView b = new BookView(true, null, List.of(new GroupView("g", List.of(), List.of(), List.of(c))), null);
    String json = Json.book(b);
    JsonArray lines = JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("groups").get(0)
        .getAsJsonObject().getAsJsonArray("chapters").get(0).getAsJsonObject().getAsJsonArray("quests").get(0)
        .getAsJsonObject().getAsJsonObject("details").getAsJsonArray("pages").get(0).getAsJsonArray();
    assertEquals("text", lines.get(0).getAsJsonObject().get("type").getAsString());
    assertEquals("image", lines.get(1).getAsJsonObject().get("type").getAsString());
    assertEquals(100, lines.get(1).getAsJsonObject().get("width").getAsInt());
  }

  @Test
  void nullsOmitted() {
    TextRun r = new TextRun("a", null, false, false, false, false, false, null, null, null, null);
    JsonObject expected = JsonParser.parseString(
        "{\"text\":\"a\",\"bold\":false,\"italic\":false,\"underlined\":false,\"strikethrough\":false,\"obfuscated\":false}")
        .getAsJsonObject();
    BookView b = new BookView(true, null, List.of(new GroupView("g", List.of(r), List.of(), List.of())), null);
    JsonObject got = JsonParser.parseString(Json.book(b)).getAsJsonObject()
        .getAsJsonArray("groups").get(0).getAsJsonObject().getAsJsonArray("title").get(0).getAsJsonObject();
    assertEquals(expected, got);
  }

  @Test
  void questViewRequiresContract() {
    DepView dep = new DepView("000000000000000A", "000000000000000C", List.of());
    DepView chapterDep = new DepView(null, "000000000000000D", List.of());
    QuestView q = new QuestView("q", 0, 0, 1, 1, "circle", List.of(), 1, List.of(), List.of(),
        List.of(), false, true, true, true, 2, "one_completed", List.of(dep, chapterDep), 3, null);
    JsonObject o = JsonParser.parseString(new com.google.gson.Gson().toJson(q)).getAsJsonObject();
    assertTrue(o.get("hideDependentLines").getAsBoolean());
    assertEquals("one_completed", o.get("dependencyRequirement").getAsString());
    assertEquals(3, o.get("hiddenRequires").getAsInt());
    JsonArray requires = o.getAsJsonArray("requires");
    assertEquals("000000000000000A", requires.get(0).getAsJsonObject().get("quest").getAsString());
    assertEquals("000000000000000C", requires.get(0).getAsJsonObject().get("chapter").getAsString());
    assertFalse(requires.get(1).getAsJsonObject().has("quest"));
  }

  @Test
  void deltaRoundTrip() {
    Map<String, QuestState> q = new LinkedHashMap<>();
    q.put("abc", new QuestState("completed", "#ffffff", List.of(), false, false, 100, false));
    ProgressDelta d = new ProgressDelta(q, Map.of(), Map.of(), Map.of());
    assertFalse(d.isEmpty());
    JsonObject o = JsonParser.parseString(Json.delta(d)).getAsJsonObject();
    assertEquals("completed", o.getAsJsonObject("quests").getAsJsonObject("abc").get("status").getAsString());
  }
}
