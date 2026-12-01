package dev.y4k.ftbquestsweb.icon;

public interface IconRenderer<I> {
    /** Called on the render thread only. */
    byte[] renderPng(I icon, int sizePx) throws Exception;
}
