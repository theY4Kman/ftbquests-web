package io.github.they4kman.ftbquestsweb.http;

public interface IconSource {
    /** 200 PNG, 404 unknown id, 503 timeout. */
    HttpResult icon(String id);
}
