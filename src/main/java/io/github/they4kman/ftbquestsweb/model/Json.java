package io.github.they4kman.ftbquestsweb.model;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializer;

public final class Json {
  private static final Gson PLAIN = new Gson();

  private static final Gson GSON = new GsonBuilder()
      .registerTypeHierarchyAdapter(DescLine.class, (JsonSerializer<DescLine>) (src, type, ctx) -> {
        JsonObject o = new JsonObject();
        o.addProperty("type", src instanceof DescLine.Image ? "image" : "text");
        JsonElement body = PLAIN.toJsonTree(src, src.getClass());
        o.asMap().putAll(body.getAsJsonObject().asMap());
        return o;
      })
      .create();

  private Json() {}

  public static String book(BookView b) {
    return GSON.toJson(b);
  }

  public static String delta(ProgressDelta d) {
    return GSON.toJson(d);
  }
}
