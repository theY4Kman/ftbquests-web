package io.github.they4kman.ftbquestsweb.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextCacheTest {
    @Test
    void computesOncePerKeyUntilCleared() {
        TextCache cache = new TextCache();
        int[] calls = {0};
        List<String> first = cache.get("t:1", () -> {
            calls[0]++;
            return List.of("a");
        });
        List<String> again = cache.get("t:1", () -> {
            calls[0]++;
            return List.of("b");
        });
        assertSame(first, again);
        assertEquals(1, calls[0]);
        cache.get("t:2", () -> {
            calls[0]++;
            return List.of("c");
        });
        assertEquals(2, calls[0]);
        cache.clear();
        assertEquals(List.of("d"), cache.get("t:1", () -> {
            calls[0]++;
            return List.of("d");
        }));
        assertEquals(3, calls[0]);
    }
}
