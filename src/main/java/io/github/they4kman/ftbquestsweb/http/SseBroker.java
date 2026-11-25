package io.github.they4kman.ftbquestsweb.http;

import io.github.they4kman.ftbquestsweb.model.BookView;
import io.github.they4kman.ftbquestsweb.model.Json;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class SseBroker {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private final List<Consumer<String>> sinks = new CopyOnWriteArrayList<>();
    private final Object lock = new Object();
    private String book = Json.book(BookView.empty());

    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }

    public void publishBook(String bookJson) {
        synchronized (lock) {
            book = bookJson;
            broadcast(frame("book", bookJson));
        }
    }

    public void publishProgress(String deltaJson) {
        synchronized (lock) {
            broadcast(frame("progress", deltaJson));
        }
    }

    public String currentBook() {
        synchronized (lock) {
            return book;
        }
    }

    /** The sink receives full SSE frames; the first is always the current book. */
    public Subscription subscribe(Consumer<String> sink) {
        synchronized (lock) {
            sink.accept(frame("book", book));
            sinks.add(sink);
        }
        return () -> sinks.remove(sink);
    }

    private void broadcast(String frame) {
        for (Consumer<String> sink : sinks) {
            try {
                sink.accept(frame);
            } catch (RuntimeException e) {
                LOGGER.warn("FTB Quests Web dropping failing SSE sink: {}", e.toString());
                sinks.remove(sink); // a bad sink must not abort the broadcast or reach the game tick
            }
        }
    }

    private static String frame(String event, String json) {
        return "event: " + event + "\ndata: " + json + "\n\n";
    }
}
