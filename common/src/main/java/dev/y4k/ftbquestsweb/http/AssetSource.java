package dev.y4k.ftbquestsweb.http;

import java.util.Optional;

public interface AssetSource {
    Optional<byte[]> asset(String namespace, String path);
}
