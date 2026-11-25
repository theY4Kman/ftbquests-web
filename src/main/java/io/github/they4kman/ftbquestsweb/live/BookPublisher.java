package io.github.they4kman.ftbquestsweb.live;

import io.github.they4kman.ftbquestsweb.http.SseBroker;
import io.github.they4kman.ftbquestsweb.model.BookView;
import io.github.they4kman.ftbquestsweb.model.Extraction;
import io.github.they4kman.ftbquestsweb.model.Json;
import io.github.they4kman.ftbquestsweb.model.ProgressDelta;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;

/** Turns tracked changes into SSE events. {@link #apply} must run on the client thread. */
public final class BookPublisher {
    private final Supplier<Extraction> extractor;
    private final SseBroker broker;
    private final Runnable onStructure;
    private @Nullable Extraction last;

    public BookPublisher(Supplier<Extraction> extractor, SseBroker broker, Runnable onStructure) {
        this.extractor = extractor;
        this.broker = broker;
        this.onStructure = onStructure;
    }

    public void apply(ChangeTracker.Flush flush) {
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
