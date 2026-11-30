package io.github.they4kman.ftbquestsweb.live;

import org.slf4j.LoggerFactory;
import io.github.they4kman.ftbquestsweb.http.SseBroker;
import io.github.they4kman.ftbquestsweb.live.ChangeTracker.Flush;
import io.github.they4kman.ftbquestsweb.model.BookView;
import io.github.they4kman.ftbquestsweb.model.Extraction;
import io.github.they4kman.ftbquestsweb.model.Json;
import io.github.they4kman.ftbquestsweb.model.ProgressDelta;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Turns tracked changes into SSE events. {@link #apply} must run on the client thread.
 *
 * <p>Progress flushes are coalesced to at most one every {@link #PROGRESS_INTERVAL_TICKS} ticks (none
 * are lost: a deferred one runs once the interval has passed); structure, reset and leaving the world
 * apply at once. Full-book JSON is serialized lazily off the tick by {@link SseBroker}.
 */
public final class BookPublisher {
    private static final Logger LOGGER = LoggerFactory.getLogger(BookPublisher.class);
    static final int RETRY_TICKS = 20;
    static final int PROGRESS_INTERVAL_TICKS = 5;
    private static final int LOG_EVERY = 60;
    private static final long SLOW_FLUSH_NANOS = 20_000_000L;

    private final Supplier<Extraction> extractor;
    private final SseBroker broker;
    private final Runnable onStructure;
    private final Runnable onReset;
    private @Nullable Extraction last;
    private long tick;
    private long lastProgressTick = -PROGRESS_INTERVAL_TICKS;
    private Flush pending = Flush.NONE;
    private boolean retryPending;
    private long retryAtTick;
    private int failures;
    private boolean slowWarned;

    /**
     * @param onStructure runs before every structure rebuild (invalidates cached text)
     * @param onReset     runs before a rebuild for a new quest file / resource reload, and on leaving the
     *                    world (invalidates icon ids)
     */
    public BookPublisher(Supplier<Extraction> extractor, SseBroker broker, Runnable onStructure, Runnable onReset) {
        this.extractor = extractor;
        this.broker = broker;
        this.onStructure = onStructure;
        this.onReset = onReset;
    }

    /** Called every client tick. Never throws; after a failure it retries a full rebuild after a short delay. */
    public void apply(Flush flush) {
        tick++;
        if (flush == Flush.LEFT_WORLD) {
            retryPending = false;
            pending = Flush.NONE;
        } else {
            pending = pending.max(flush);
            if (retryPending) {
                if (tick < retryAtTick) {
                    return; // backing off; the retry rebuilds everything anyway
                }
                retryPending = false;
                pending = pending.max(Flush.STRUCTURE);
            }
            if (pending == Flush.NONE
                    || (pending == Flush.PROGRESS && tick - lastProgressTick < PROGRESS_INTERVAL_TICKS)) {
                return;
            }
            flush = pending;
            pending = Flush.NONE;
        }
        if (flush == Flush.PROGRESS) {
            lastProgressTick = tick;
        }
        try {
            doApply(flush);
        } catch (Throwable t) {
            last = null;
            retryPending = true;
            retryAtTick = tick + RETRY_TICKS;
            if (failures++ == 0) {
                LOGGER.error("FTB Quests Web failed to publish quest book; will retry", t);
            } else if (failures % LOG_EVERY == 0) {
                LOGGER.warn("FTB Quests Web still failing to publish quest book ({} failures): {}", failures, t.toString());
            }
            return;
        }
        failures = 0;
    }

    private void doApply(Flush flush) {
        switch (flush) {
            case NONE -> { }
            case LEFT_WORLD -> {
                onReset.run();
                onStructure.run();
                broker.publishBook(() -> Json.book(BookView.empty()));
                last = null;
            }
            case RESET, STRUCTURE -> {
                if (flush == Flush.RESET) {
                    onReset.run();
                }
                onStructure.run();
                long t0 = System.nanoTime();
                Extraction next = extractor.get();
                timing(flush, t0, System.nanoTime(), System.nanoTime());
                broker.publishBook(() -> Json.book(next.book()));
                last = next;
            }
            case PROGRESS -> {
                long t0 = System.nanoTime();
                Extraction next = extractor.get();
                long t1 = System.nanoTime();
                Extraction prev = last;
                if (prev == null || next.book().progress() == null || prev.book().progress() == null
                        || ProgressDiff.needsFullBook(prev, next)) {
                    timing(flush, t0, t1, System.nanoTime());
                    broker.publishBook(() -> Json.book(next.book()));
                } else {
                    ProgressDelta delta = ProgressDiff.diff(prev.book().progress(), next.book().progress());
                    timing(flush, t0, t1, System.nanoTime());
                    if (!delta.isEmpty()) {
                        broker.publishProgress(() -> Json.book(next.book()), Json.delta(delta));
                    }
                }
                last = next;
            }
        }
    }

    private void timing(Flush flush, long start, long extracted, long diffed) {
        if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("FTB Quests Web {} flush: extract {} ms, diff {} ms", flush,
                    (extracted - start) / 1e6, (diffed - extracted) / 1e6);
        }
        if (!slowWarned && diffed - start > SLOW_FLUSH_NANOS) {
            slowWarned = true;
            LOGGER.warn("FTB Quests Web {} flush took {} ms (extract {} ms, diff {} ms); further slow flushes"
                    + " are logged at debug level only", flush, (diffed - start) / 1e6,
                    (extracted - start) / 1e6, (diffed - extracted) / 1e6);
        }
    }
}
