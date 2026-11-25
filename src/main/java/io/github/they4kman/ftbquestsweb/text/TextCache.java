package io.github.they4kman.ftbquestsweb.text;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Memoizes flattened text (titles, descriptions) between structure changes, which are the only time FTB
 * text can change (edits, a new quest file, or a language/resource reload). Client thread only; cached
 * values must be immutable once returned.
 */
public final class TextCache {
    private final Map<String, Object> values = new HashMap<>();

    @SuppressWarnings("unchecked")
    public <V> V get(String key, Supplier<V> compute) {
        Object v = values.get(key);
        if (v == null) {
            v = compute.get();
            values.put(key, v);
        }
        return (V) v;
    }

    public void clear() {
        values.clear();
    }
}
