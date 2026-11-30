package io.github.they4kman.ftbquestsweb.icon;

import io.github.they4kman.ftbquestsweb.http.HttpResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class IconRenderQueueTest {
    private static final byte[] PNG = {1, 2, 3};

    private final IconRegistry<String> registry = new IconRegistry<>(icon -> null, String::isEmpty);
    private final AtomicInteger calls = new AtomicInteger();
    private volatile boolean fail;
    private final IconRenderer<String> renderer = (icon, size) -> {
        calls.incrementAndGet();
        if (fail) throw new IllegalStateException("boom");
        return PNG;
    };
    private final ExecutorService pool = Executors.newCachedThreadPool();

    private IconRenderQueue<String> queue(Duration timeout) {
        return new IconRenderQueue<>(registry, renderer, timeout);
    }

    private Future<HttpResult> async(IconRenderQueue<String> q, String id) {
        return pool.submit(() -> q.icon(id));
    }

    private void drainUntilDone(IconRenderQueue<String> q, Future<HttpResult> f) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!f.isDone() && System.nanoTime() < end) {
            q.drain(1);
            Thread.sleep(5);
        }
    }

    @Test
    void rendersOnDrain() throws Exception {
        IconRenderQueue<String> q = queue(Duration.ofSeconds(5));
        String id = registry.ref("red").get(0);
        Future<HttpResult> f = async(q, id);
        drainUntilDone(q, f);
        HttpResult r = f.get(1, TimeUnit.SECONDS);
        assertEquals(200, r.status());
        assertArrayEquals(PNG, r.body());
    }

    @Test
    void cacheHit() throws Exception {
        IconRenderQueue<String> q = queue(Duration.ofSeconds(5));
        String id = registry.ref("red").get(0);
        Future<HttpResult> f = async(q, id);
        drainUntilDone(q, f);
        f.get(1, TimeUnit.SECONDS);
        HttpResult second = q.icon(id);
        assertEquals(200, second.status());
        assertEquals(1, calls.get());
    }

    @Test
    void unknownId404() {
        assertEquals(404, queue(Duration.ofMillis(50)).icon("nope").status());
    }

    @Test
    void timeoutIsNotCached() throws Exception {
        IconRenderQueue<String> q = queue(Duration.ofMillis(50));
        String id = registry.ref("red").get(0);
        assertEquals(503, q.icon(id).status());
        assertEquals(0, calls.get());
        // retry: drain concurrently until the request lands inside its 50 ms window
        HttpResult r = null;
        for (int i = 0; i < 100 && (r == null || r.status() != 200); i++) {
            Future<HttpResult> attempt = async(q, id);
            while (!attempt.isDone()) q.drain(1);
            r = attempt.get(1, TimeUnit.SECONDS);
        }
        assertEquals(200, r.status());
    }

    @Test
    void renderErrorIs500AndNotCached() throws Exception {
        IconRenderQueue<String> q = queue(Duration.ofSeconds(5));
        String id = registry.ref("red").get(0);
        fail = true;
        Future<HttpResult> f = async(q, id);
        drainUntilDone(q, f);
        assertEquals(500, f.get(1, TimeUnit.SECONDS).status());
        fail = false;
        Future<HttpResult> g = async(q, id);
        drainUntilDone(q, g);
        assertEquals(200, g.get(1, TimeUnit.SECONDS).status());
    }

    @Test
    void clearCompletesPendingWith503() throws Exception {
        IconRenderQueue<String> q = queue(Duration.ofSeconds(10));
        String id = registry.ref("red").get(0);
        Future<HttpResult> f = async(q, id);
        Thread.sleep(100);
        q.clear();
        assertEquals(503, f.get(2, TimeUnit.SECONDS).status());
    }
}
