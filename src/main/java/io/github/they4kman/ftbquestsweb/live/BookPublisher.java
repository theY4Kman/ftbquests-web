package io.github.they4kman.ftbquestsweb.live;

import io.github.they4kman.ftbquestsweb.http.SseBroker;
import io.github.they4kman.ftbquestsweb.model.BookView;
import io.github.they4kman.ftbquestsweb.model.Extraction;
import io.github.they4kman.ftbquestsweb.model.Json;
import io.github.they4kman.ftbquestsweb.model.ProgressDelta;
import com.mojang.logging.LogUtils;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** Turns tracked changes into SSE events. {@link #apply} must run on the client thread. */
public final class BookPublisher {
    private static final Logger LOGGER = LogUtils.getLogger();
    static final int RETRY_TICKS = 20;
    private static final int LOG_EVERY = 60;

    private final Supplier<Extraction> extractor;
    private final SseBroker broker;
    private final Runnable onStructure;
    private @Nullable Extraction last;
    private long tick;
    private boolean retryPending;
    private long retryAtTick;
    private int failures;

    public BookPublisher(Supplier<Extraction> extractor, SseBroker broker, Runnable onStructure) {
        this.extractor = extractor;
        this.broker = broker;
        this.onStructure = onStructure;
    }

    /** Called every client tick. Never throws; after a failure it retries a full rebuild after a short delay. */
    public void apply(ChangeTracker.Flush flush) {
        tick++;
        if (flush == ChangeTracker.Flush.LEFT_WORLD) {
            retryPending = false;
        } else if (retryPending) {
            if (tick < retryAtTick) {
                return; // backing off; the retry rebuilds everything anyway
            }
            retryPending = false;
            flush = ChangeTracker.Flush.STRUCTURE;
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

    private void doApply(ChangeTracker.Flush flush) {
        switch (flush) {
            case NONE -> { }
            case LEFT_WORLD -> {
                onStructure.run();
                broker.publishBook(Json.book(BookView.empty()));
                last = null;
            }
            case STRUCTURE -> {
                onStructure.run();
                Extraction next = extractor.get();
                broker.publishBook(Json.book(next.book()));
                last = next;
            }
            case PROGRESS -> {
                Extraction next = extractor.get();
                Extraction prev = last;
                if (prev == null || next.book().progress() == null || prev.book().progress() == null
                        || ProgressDiff.needsFullBook(prev, next)) {
                    broker.publishBook(Json.book(next.book()));
                } else {
                    ProgressDelta delta = ProgressDiff.diff(prev.book().progress(), next.book().progress());
                    if (!delta.isEmpty()) {
                        broker.publishProgress(Json.delta(delta));
                    }
                }
                last = next;
            }
        }
    }
}
