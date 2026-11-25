package io.github.they4kman.ftbquestsweb.icon;

import dev.ftb.mods.ftblibrary.icon.Icon;
import io.github.they4kman.ftbquestsweb.http.HttpResult;
import io.github.they4kman.ftbquestsweb.http.IconSource;

import java.time.Duration;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Bridges HTTP threads (which wait for an icon) and the render thread (which renders in {@link #drain}).
 * A future completed with {@code null} means "not available now" (503); an exceptional one means 500.
 */
public final class IconRenderQueue implements IconSource {
    public static final int SIZE_PX = 64;
    public static final Duration TIMEOUT = Duration.ofSeconds(3);

    private static final HttpResult NOT_FOUND = new HttpResult(404, new byte[0]);
    private static final HttpResult UNAVAILABLE = new HttpResult(503, new byte[0]);
    private static final HttpResult ERROR = new HttpResult(500, new byte[0]);

    private record Job(String id, Icon icon, CompletableFuture<byte[]> future) {}

    private final IconRegistry registry;
    private final IconRenderer renderer;
    private final Duration timeout;
    private final ConcurrentHashMap<String, byte[]> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Job> pending = new ConcurrentHashMap<>();
    private final Queue<Job> queue = new ConcurrentLinkedQueue<>();

    public IconRenderQueue(IconRegistry registry, IconRenderer renderer, Duration timeout) {
        this.registry = registry;
        this.renderer = renderer;
        this.timeout = timeout;
    }

    /** HTTP thread. */
    @Override
    public HttpResult icon(String id) {
        byte[] cached = cache.get(id);
        if (cached != null) {
            return new HttpResult(200, cached);
        }
        Optional<Icon> icon = registry.get(id);
        if (icon.isEmpty()) {
            return NOT_FOUND;
        }
        Job job = pending.computeIfAbsent(id, k -> {
            Job j = new Job(k, icon.get(), new CompletableFuture<>());
            queue.add(j);
            return j;
        });
        try {
            byte[] png = job.future().get(timeout.toNanos(), TimeUnit.NANOSECONDS);
            return png == null ? UNAVAILABLE : new HttpResult(200, png);
        } catch (TimeoutException e) {
            if (pending.remove(id, job)) {
                queue.remove(job);
            }
            job.future().complete(null);
            return UNAVAILABLE;
        } catch (ExecutionException e) {
            return ERROR;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return UNAVAILABLE;
        }
    }

    /** Render thread: renders up to {@code maxJobs} queued icons; only successes are cached. */
    public void drain(int maxJobs) {
        for (int i = 0; i < maxJobs; i++) {
            Job job = queue.poll();
            if (job == null) {
                return;
            }
            if (job.future().isDone()) {
                i--;
                continue;
            }
            try {
                byte[] png = renderer.renderPng(job.icon(), SIZE_PX);
                if (pending.remove(job.id(), job)) {
                    cache.put(job.id(), png);
                }
                job.future().complete(png);
            } catch (Throwable t) {
                pending.remove(job.id(), job);
                job.future().completeExceptionally(t);
            }
        }
    }

    /** Drops the cache and pending jobs; waiting callers get 503. */
    public void clear() {
        cache.clear();
        Job job;
        while ((job = queue.poll()) != null) {
            job.future().complete(null);
        }
        for (Job j : pending.values()) {
            j.future().complete(null);
        }
        pending.clear();
    }
}
