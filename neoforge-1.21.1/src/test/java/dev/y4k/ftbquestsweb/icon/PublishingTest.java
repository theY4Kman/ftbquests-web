package dev.y4k.ftbquestsweb.icon;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.IconAnimation;
import dev.y4k.ftbquestsweb.http.HttpResult;
import dev.y4k.ftbquestsweb.http.SseBroker;
import dev.y4k.ftbquestsweb.http.WebServer;
import dev.y4k.ftbquestsweb.live.BookPublisher;
import dev.y4k.ftbquestsweb.live.ChangeTracker.Flush;
import dev.y4k.ftbquestsweb.model.BookView;
import dev.y4k.ftbquestsweb.model.Extraction;
import dev.y4k.ftbquestsweb.model.GroupView;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import org.junit.jupiter.api.Test;

class PublishingTest {
    // Inherit the actual FTB 2101.1.41 getJson/hashCode + Object.toString cycle.
    private static final class CustomIcon extends Icon {
        @Override public void draw(GuiGraphics graphics, int x, int y, int w, int h) {}
    }

    @Test
    void publishCustomAnimationOverLoopback() throws Exception {
        IconRegistry<Icon> registry = FtbIcons.newRegistry();
        Icon custom = new CustomIcon();
        Icon animation = IconAnimation.fromList(List.of(custom, Color4I.rgb(0x336699), custom), false);
        SseBroker broker = new SseBroker();
        List<String> events = new ArrayList<>();
        broker.subscribe(frame -> events.add(frame.get()));
        events.clear();
        BookPublisher publisher = new BookPublisher(() -> {
            GroupView group = new GroupView("fixture", List.of(), registry.ref(animation), List.of());
            return new Extraction(new BookView(true, null, List.of(group), null), Set.of());
        }, broker, () -> {}, registry::clear);
        WebServer server = new WebServer("127.0.0.1", 0, broker,
                id -> new HttpResult(404, new byte[0]), (ns, path) -> Optional.empty());
        assertTrue(server.start());
        try (HttpClient client = HttpClient.newHttpClient()) {
            publisher.apply(Flush.RESET);
            publisher.apply(Flush.STRUCTURE);
            URI base = URI.create("http://127.0.0.1:" + server.boundPort());
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(base.resolve("/api/book"))
                    .timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            var book = JsonParser.parseString(response.body()).getAsJsonObject();
            assertTrue(book.get("inWorld").getAsBoolean());
            var frames = book.getAsJsonArray("groups").get(0).getAsJsonObject().get("icon");
            assertEquals(JsonParser.parseString("[\"i0\",\"i1\",\"i0\"]"), frames);
            assertEquals(2, events.size());
            assertTrue(events.get(0).startsWith("event: book\n"));
            assertSame(custom, registry.get("i0").orElseThrow());
            assertNotEquals(List.of("i0"), registry.ref(new CustomIcon()));
            publisher.apply(Flush.LEFT_WORLD);
            assertTrue(registry.get("i0").isEmpty());
        } finally {
            server.stop();
        }
    }
}
