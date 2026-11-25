package io.github.they4kman.ftbquestsweb.icon;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.IconAnimation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Maps icons to short stable ids so the JSON model can reference them; equal icons share an id. */
public final class IconRegistry {
    private final Map<Icon, String> idsByIcon = new HashMap<>();
    private final Map<String, Icon> iconsById = new HashMap<>();
    private int counter;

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
        }
        return List.of(id);
    }

    public synchronized Optional<Icon> get(String id) {
        return Optional.ofNullable(iconsById.get(id));
    }

    public synchronized void clear() {
        idsByIcon.clear();
        iconsById.clear();
    }
}
