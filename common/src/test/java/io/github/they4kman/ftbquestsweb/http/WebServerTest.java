package io.github.they4kman.ftbquestsweb.http;

import static org.junit.jupiter.api.Assertions.*;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WebServerTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G'};

    private final SseBroker broker = new SseBroker();
    private WebServer server;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void setUp() {
        IconSource icons = id -> switch (id) {
            case "slow" -> new HttpResult(503, new byte[0]);
            case "i1" -> new HttpResult(200, PNG);
            default -> new HttpResult(404, new byte[0]);
        };
        AssetSource assets = (ns, path) ->
                ns.equals("mod") && path.equals("a/b.png") ? Optional.of(PNG) : Optional.empty();
        server = new WebServer("127.0.0.1", 0, broker, icons, assets, Duration.ofMillis(100));
        assertTrue(server.start());
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.boundPort() + path);
    }

    private HttpResponse<byte[]> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path)).timeout(Duration.ofSeconds(5)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    @Test
    void servesIndex() throws Exception {
        HttpResponse<byte[]> r = get("/");
        assertEquals(200, r.statusCode());
        assertTrue(new String(r.body()).contains("FTB Quests Web"));
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("text/html"));
    }

    @Test
    void bookEndpoint() throws Exception {
        broker.publishBook(() -> "{\"x\":1}");
        HttpResponse<byte[]> r = get("/api/book");
        assertEquals(200, r.statusCode());
        assertEquals(broker.currentBook(), new String(r.body()));
        assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
    }

    @Test
    void eventStreamStartsWithBookAndPings() throws Exception {
        HttpResponse<Stream<String>> r = client.send(
                HttpRequest.newBuilder(uri("/api/events")).build(), HttpResponse.BodyHandlers.ofLines());
        assertEquals("text/event-stream", r.headers().firstValue("Content-Type").orElse("").split(";")[0]);
        try (Stream<String> lines = r.body()) {
            var it = lines.filter(l -> !l.isEmpty()).iterator();
            assertEquals("event: book", it.next());
            assertTrue(it.next().startsWith("data: "));
            assertEquals(": ping", it.next());
        }
    }

    @Test
    void iconRouting() throws Exception {
        assertEquals(503, get("/icon/slow.png").statusCode());
        HttpResponse<byte[]> r = get("/icon/i1.png");
        assertEquals(200, r.statusCode());
        assertEquals("image/png", r.headers().firstValue("Content-Type").orElse(""));
        assertArrayEquals(PNG, r.body());
        assertEquals(404, get("/icon/nope.png").statusCode());
    }

    @Test
    void assetRouting() throws Exception {
        assertEquals(200, get("/asset/mod/a/b.png").statusCode());
        assertEquals(404, get("/asset/mod/missing.png").statusCode());
    }

    @Test
    void missingFileIs404() throws Exception {
        assertEquals(404, get("/nope.html").statusCode());
    }

    @Test
    void pathTraversalRejected() throws Exception {
        assertEquals(404, get("/..%2F..%2Fsecret").statusCode());
    }

    @Test
    void startFailsCleanlyWhenPortTaken() throws Exception {
        try (ServerSocket ss = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            WebServer other = new WebServer("127.0.0.1", ss.getLocalPort(), broker, id -> null, (n, p) -> Optional.empty());
            assertFalse(other.start());
            other.stop();
        }
    }
}
