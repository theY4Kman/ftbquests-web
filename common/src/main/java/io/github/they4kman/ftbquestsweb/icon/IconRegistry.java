package io.github.they4kman.ftbquestsweb.icon;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/** Maps icons to short stable ids so the JSON model can reference them; equal icons share an id. */
public final class IconRegistry<I> {
    private static final Logger LOGGER = LoggerFactory.getLogger(IconRegistry.class);
    static final int LARGE = 20_000;

    private final Map<I, String> idsByIcon = new HashMap<>();
    private final Map<String, I> iconsById = new HashMap<>();
    private final Function<I, List<I>> frames;
    private final Predicate<I> empty;
    private final int large;
    private int counter;
    private boolean warnedLarge;

    /**
     * @param frames the frames of an animated icon, or null if the icon is not an animation
     * @param empty  whether an icon draws nothing (and so gets no id)
     */
    public IconRegistry(Function<I, List<I>> frames, Predicate<I> empty) {
        this(frames, empty, LARGE);
    }

    IconRegistry(Function<I, List<I>> frames, Predicate<I> empty, int large) {
        this.frames = frames;
        this.empty = empty;
        this.large = large;
    }

    /** Animation: one id per frame. Empty icon: no ids. Otherwise a single id. */
    public synchronized List<String> ref(I icon) {
        List<I> animation = frames.apply(icon);
        if (animation != null) {
            List<String> ids = new ArrayList<>();
            for (I frame : animation) {
                ids.addAll(ref(frame));
            }
            return ids;
        }
        if (empty.test(icon)) {
            return List.of();
        }
        String id = idsByIcon.get(icon);
        if (id == null) {
            id = "i" + counter++;
            idsByIcon.put(icon, id);
            iconsById.put(id, icon);
            if (!warnedLarge && iconsById.size() > large) {
                warnedLarge = true;
                LOGGER.warn("FTB Quests Web icon registry holds over {} icons; an icon may not have stable"
                        + " equality (please report this with your modpack)", large);
            }
        }
        return List.of(id);
    }

    public synchronized Optional<I> get(String id) {
        return Optional.ofNullable(iconsById.get(id));
    }

    synchronized boolean warnedLarge() {
        return warnedLarge;
    }

    public synchronized void clear() {
        idsByIcon.clear();
        iconsById.clear();
    }
}
