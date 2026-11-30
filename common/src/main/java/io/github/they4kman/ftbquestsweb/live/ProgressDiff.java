package io.github.they4kman.ftbquestsweb.live;

import io.github.they4kman.ftbquestsweb.model.Extraction;
import io.github.they4kman.ftbquestsweb.model.ProgressDelta;
import io.github.they4kman.ftbquestsweb.model.ProgressView;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

final class ProgressDiff {
    private ProgressDiff() {}

    /** Entries in {@code next} that are new or not equal() to {@code prev}'s. */
    static ProgressDelta diff(ProgressView prev, ProgressView next) {
        return new ProgressDelta(
                changed(prev.quests(), next.quests()),
                changed(prev.tasks(), next.tasks()),
                changed(prev.rewardsClaimed(), next.rewardsClaimed()),
                changed(prev.chapters(), next.chapters()));
    }

    /** True when a full book must be sent instead of a delta. */
    static boolean needsFullBook(Extraction prev, Extraction next) {
        return !prev.revealKey().equals(next.revealKey());
    }

    private static <V> Map<String, V> changed(Map<String, V> prev, Map<String, V> next) {
        Map<String, V> out = new LinkedHashMap<>();
        for (Map.Entry<String, V> e : next.entrySet()) {
            if (!prev.containsKey(e.getKey()) || !Objects.equals(prev.get(e.getKey()), e.getValue())) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }
}
