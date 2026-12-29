package dev.y4k.ftbquestsweb.icon;

import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.IconAnimation;

/** Binds the shared icon registry to FTB Library icons. */
public final class FtbIcons {
    private FtbIcons() {
    }

    public static IconRegistry<Icon> newRegistry() {
        return new IconRegistry<>(icon -> icon instanceof IconAnimation animation ? animation.list : null,
                Icon::isEmpty, icon -> icon.getClass() == Color4I.class
                        ? Integer.toString(((Color4I) icon).rgba()) : null);
    }
}
