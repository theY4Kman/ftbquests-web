package io.github.they4kman.ftbquestsweb.http;

import org.slf4j.LoggerFactory;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

public final class WebServer {
    private static final Logger LOGGER = LoggerFactory.getLogger(WebServer.class);
    private static final Duration DEFAULT_PING = Duration.ofSeconds(15);
    private static final Map<String, String> TYPES = Map.of(
            "html", "text/html; charset=utf-8",
            "css", "text/css; charset=utf-8",
            "js", "text/javascript; charset=utf-8",
            "mjs", "text/javascript; charset=utf-8",
            "otf", "font/otf",
            "png", "image/png",
            "json", "application/json");

    private final String bindAddress;
    private final int port;
    private final SseBroker broker;
    private final IconSource icons;
    private final AssetSource assets;
    private final Duration pingInterval;
    private @Nullable HttpServer server;
    private @Nullable ExecutorService executor;

    public WebServer(String bindAddress, int port, SseBroker broker, IconSource icons, AssetSource assets) {
        this(bindAddress, port, broker, icons, assets, DEFAULT_PING);
    }

    WebServer(String bindAddress, int port, SseBroker broker, IconSource icons, AssetSource assets,
              Duration pingInterval) {
        this.bindAddress = bindAddress;
        this.port = port;
        this.broker = broker;
        this.icons = icons;
        this.assets = assets;
        this.pingInterval = pingInterval;
    }

    /** @return false (and logs) if binding fails; never throws */
    public boolean start() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress(bindAddress, port), 0);
            ExecutorService ex = Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "ftbquestsweb-http");
                t.setDaemon(true);
                return t;
            });
            s.setExecutor(ex);
            s.createContext("/", this::handle);
            s.start();
            server = s;
            executor = ex;
            return true;
        } catch (IOException | RuntimeException e) {
            LOGGER.error("FTB Quests Web could not bind {}:{}: {}", bindAddress, port, e.toString());
            return false;
        }
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    public int boundPort() {
        HttpServer s = server;
        return s == null ? -1 : s.getAddress().getPort();
    }

    private void handle(HttpExchange ex) throws IOException {
        try {
            if (!"GET".equals(ex.getRequestMethod())) {
                send(ex, 405, "text/plain", new byte[0]);
                return;
            }
            String path = ex.getRequestURI().getPath();
            if (path.contains("..") || path.contains("\\")) {
                send(ex, 404, "text/plain", new byte[0]);
            } else if (path.equals("/api/book")) {
                send(ex, 200, "application/json; charset=utf-8", broker.currentBook().getBytes(StandardCharsets.UTF_8));
            } else if (path.equals("/api/events")) {
                events(ex);
            } else if (path.startsWith("/icon/") && path.endsWith(".png")) {
                String id = path.substring("/icon/".length(), path.length() - ".png".length());
                HttpResult r = icons.icon(id);
                send(ex, r.status(), r.status() == 200 ? "image/png" : "text/plain", r.body());
            } else if (path.startsWith("/asset/")) {
                asset(ex, path.substring("/asset/".length()));
            } else {
                staticFile(ex, path);
            }
        } catch (RuntimeException e) {
            LOGGER.warn("FTB Quests Web request failed: {}", e.toString());
            send(ex, 500, "text/plain", new byte[0]);
        } finally {
            ex.close();
        }
    }

    private void asset(HttpExchange ex, String rest) throws IOException {
        int slash = rest.indexOf('/');
        Optional<byte[]> data = slash <= 0 ? Optional.empty() : assets.asset(rest.substring(0, slash), rest.substring(slash + 1));
        if (data.isEmpty()) {
            send(ex, 404, "text/plain", new byte[0]);
        } else {
            send(ex, 200, contentType(rest), data.get());
        }
    }

    private void staticFile(HttpExchange ex, String path) throws IOException {
        String file = path.equals("/") ? "index.html" : path.substring(1);
        byte[] body = null;
        if (!file.isEmpty() && !file.endsWith("/")) {
            try (InputStream in = WebServer.class.getResourceAsStream("/web/" + file)) {
                if (in != null) {
                    body = in.readAllBytes();
                }
            }
        }
        if (body == null) {
            send(ex, 404, "text/plain", new byte[0]);
        } else {
            send(ex, 200, contentType(file), body);
        }
    }

    private void events(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "text/event-stream");
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.sendResponseHeaders(200, 0);
        LinkedBlockingQueue<Supplier<String>> queue = new LinkedBlockingQueue<>();
        try (SseBroker.Subscription sub = broker.subscribe(queue::add);
             OutputStream out = ex.getResponseBody()) {
            while (!Thread.currentThread().isInterrupted()) {
                Supplier<String> frame = queue.poll(pingInterval.toMillis(), TimeUnit.MILLISECONDS);
                // Serializes lazily here, on the HTTP thread, not on the game tick.
                out.write((frame != null ? frame.get() : ": ping\n\n").getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        } catch (IOException e) {
            // client disconnected; subscription closed by try-with-resources
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String contentType(String file) {
        int dot = file.lastIndexOf('.');
        String ext = dot < 0 ? "" : file.substring(dot + 1).toLowerCase();
        return TYPES.getOrDefault(ext, "application/octet-stream");
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream out = ex.getResponseBody()) {
                out.write(body);
            }
        }
    }
}
