package io.github.they4kman.ftbquestsweb.http;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class SseBrokerTest {
    private static Supplier<String> json(String s) {
        return () -> s;
    }

    @Test
    void newSubscriberGetsCurrentBookFirst() {
        SseBroker broker = new SseBroker();
        broker.publishBook(json("{\"a\":1}"));
        List<String> frames = new ArrayList<>();
        broker.subscribe(f -> frames.add(f.get()));
        broker.publishProgress(json("{\"a\":2}"), "{\"p\":1}");
        assertEquals(List.of("event: book\ndata: {\"a\":1}\n\n", "event: progress\ndata: {\"p\":1}\n\n"), frames);
    }

    @Test
    void progressReplacesCurrentBookForLateSubscribers() {
        SseBroker broker = new SseBroker();
        broker.publishBook(json("{\"v\":1}"));
        broker.publishProgress(json("{\"v\":2}"), "{\"p\":1}");
        assertEquals("{\"v\":2}", broker.currentBook());
        List<String> frames = new ArrayList<>();
        broker.subscribe(f -> frames.add(f.get()));
        assertEquals(List.of("event: book\ndata: {\"v\":2}\n\n"), frames);
    }

    @Test
    void bookIsSerializedLazilyAndOnlyOnce() {
        SseBroker broker = new SseBroker();
        AtomicInteger calls = new AtomicInteger();
        List<Supplier<String>> frames = new ArrayList<>();
        broker.subscribe(frames::add);
        broker.publishBook(() -> {
            calls.incrementAndGet();
            return "{}";
        });
        assertEquals(0, calls.get(), "publishing must not serialize");
        broker.currentBook();
        frames.get(1).get();
        broker.currentBook();
        assertEquals(1, calls.get());
    }

    @Test
    void closedSubscriberStopsReceiving() {
        SseBroker broker = new SseBroker();
        List<String> frames = new ArrayList<>();
        SseBroker.Subscription sub = broker.subscribe(f -> frames.add(f.get()));
        sub.close();
        broker.publishProgress(json("{}"), "{\"p\":1}");
        broker.publishBook(json("{\"b\":2}"));
        assertEquals(1, frames.size());
    }

    @Test
    void throwingSinkIsRemovedAndOthersStillReceive() {
        SseBroker broker = new SseBroker();
        List<String> frames = new ArrayList<>();
        int[] calls = {0};
        broker.subscribe(f -> {
            if (calls[0]++ > 0) {
                throw new IllegalStateException("boom");
            }
        });
        broker.subscribe(f -> frames.add(f.get()));
        broker.publishProgress(json("{}"), "{\"p\":1}");
        broker.publishProgress(json("{}"), "{\"p\":2}");
        assertEquals(3, frames.size());
        assertEquals(2, calls[0]);
    }
}
