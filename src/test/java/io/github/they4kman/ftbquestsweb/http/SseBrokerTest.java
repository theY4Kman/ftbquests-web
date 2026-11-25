package io.github.they4kman.ftbquestsweb.http;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SseBrokerTest {
    @Test
    void newSubscriberGetsCurrentBookFirst() {
        SseBroker broker = new SseBroker();
        broker.publishBook("{\"a\":1}");
        List<String> frames = new ArrayList<>();
        broker.subscribe(frames::add);
        broker.publishProgress("{\"p\":1}");
        assertEquals(List.of("event: book\ndata: {\"a\":1}\n\n", "event: progress\ndata: {\"p\":1}\n\n"), frames);
    }

    @Test
    void closedSubscriberStopsReceiving() {
        SseBroker broker = new SseBroker();
        List<String> frames = new ArrayList<>();
        SseBroker.Subscription sub = broker.subscribe(frames::add);
        sub.close();
        broker.publishProgress("{\"p\":1}");
        broker.publishBook("{\"b\":2}");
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
        broker.subscribe(frames::add);
        broker.publishProgress("{\"p\":1}");
        broker.publishProgress("{\"p\":2}");
        assertEquals(3, frames.size());
        assertEquals(2, calls[0]);
    }
}
