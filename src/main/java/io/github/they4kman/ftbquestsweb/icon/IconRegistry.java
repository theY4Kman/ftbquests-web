package io.github.they4kman.ftbquestsweb.icon;

import dev.ftb.mods.ftblibrary.icon.Icon;
import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftblibrary.icon.IconAnimation;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Maps icons to short stable ids so the JSON model can reference them; equal icons share an id. */
public final class IconRegistry {
    private static final Logger LOGGER = LogUtils.getLogger();
    static final int LARGE = 20_000;

    private final Map<Icon, String> idsByIcon = new HashMap<>();
    private final Map<String, Icon> iconsById = new HashMap<>();
    private final int large;
    private int counter;
    private boolean warnedLarge;

    public IconRegistry() {
        this(LARGE);
    }

    IconRegistry(int large) {
        this.large = large;
    }

    /** Animation: one id per frame. Empty icon: no ids. Otherwise a single id. */
    public synchronized List<String> ref(Icon icon) {
        if (icon instanceof IconAnimation animation) {
            List<String> ids = new ArrayList<>();
            for (Icon frame : animation.list) {
                ids.addAll(ref(frame));
            }
            return ids;
        }
        if (icon.isEmpty()) {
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

    public synchronized Optional<Icon> get(String id) {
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
