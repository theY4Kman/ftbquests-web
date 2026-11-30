package io.github.they4kman.ftbquestsweb.icon;

public interface IconRenderer<I> {
    /** Called on the render thread only. */
    byte[] renderPng(I icon, int sizePx) throws Exception;
}
