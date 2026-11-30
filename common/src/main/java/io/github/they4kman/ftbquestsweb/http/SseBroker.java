package io.github.they4kman.ftbquestsweb.http;

import io.github.they4kman.ftbquestsweb.model.BookView;
import io.github.they4kman.ftbquestsweb.model.Json;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Holds the current book and fans SSE frames out to subscribers. Book JSON is passed as a supplier and
 * serialized lazily (at most once) by whichever thread first needs it, usually an HTTP thread, so the
 * game tick never pays for serializing the whole book. Suppliers must only read immutable data.
 */
public final class SseBroker {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(SseBroker.class);
    private final List<Consumer<Supplier<String>>> sinks = new CopyOnWriteArrayList<>();
    private final Object lock = new Object();
    private Supplier<String> book = memo(() -> Json.book(BookView.empty()));

    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }

    public void publishBook(Supplier<String> bookJson) {
        synchronized (lock) {
            book = memo(bookJson);
            broadcast(frame("book", book));
        }
    }

    /** Broadcasts a delta and makes {@code bookJson} (the book after the delta) the current book. */
    public void publishProgress(Supplier<String> bookJson, String deltaJson) {
        synchronized (lock) {
            book = memo(bookJson);
            broadcast(frame("progress", () -> deltaJson));
        }
    }

    public String currentBook() {
        Supplier<String> b;
        synchronized (lock) {
            b = book;
        }
        return b.get();
    }

    /** The sink receives full SSE frames (lazy); the first is always the current book. */
    public Subscription subscribe(Consumer<Supplier<String>> sink) {
        synchronized (lock) {
            sink.accept(frame("book", book));
            sinks.add(sink);
        }
        return () -> sinks.remove(sink);
    }

    private void broadcast(Supplier<String> frame) {
        for (Consumer<Supplier<String>> sink : sinks) {
            try {
                sink.accept(frame);
            } catch (RuntimeException e) {
                LOGGER.warn("FTB Quests Web dropping failing SSE sink: {}", e.toString());
                sinks.remove(sink); // a bad sink must not abort the broadcast or reach the game tick
            }
        }
    }

    private static Supplier<String> frame(String event, Supplier<String> json) {
        return memo(() -> "event: " + event + "\ndata: " + json.get() + "\n\n");
    }

    /** Thread-safe memoizing supplier. */
    static <T> Supplier<T> memo(Supplier<T> source) {
        return new Supplier<>() {
            private Supplier<T> src = source;
            private T value;

            @Override
            public synchronized T get() {
                if (src != null) {
                    value = src.get();
                    src = null;
                }
                return value;
            }
        };
    }
}
