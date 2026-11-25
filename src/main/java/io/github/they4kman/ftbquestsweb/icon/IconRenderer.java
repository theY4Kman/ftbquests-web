package io.github.they4kman.ftbquestsweb.icon;

import dev.ftb.mods.ftblibrary.icon.Icon;

public interface IconRenderer {
    /** Called on the render thread only. */
    byte[] renderPng(Icon icon, int sizePx) throws Exception;
}
