package io.github.they4kman.ftbquestsweb.extract;

import io.github.they4kman.ftbquestsweb.http.AssetSource;
import java.io.InputStream;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Serves PNG textures from the client resource manager; reads happen on the client thread. */
public final class AssetService implements AssetSource {
  private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
  private static final Pattern PATH = Pattern.compile("textures/[a-z0-9_/.-]+\\.png");
  private static final long TIMEOUT_SECONDS = 2;

  @Override
  public Optional<byte[]> asset(String namespace, String path) {
    if (!NAMESPACE.matcher(namespace).matches() || !PATH.matcher(path).matches() || path.contains("..")) {
      return Optional.empty();
    }
    ResourceLocation location = ResourceLocation.tryBuild(namespace, path);
    if (location == null) {
      return Optional.empty();
    }
    Minecraft mc = Minecraft.getInstance();
    try {
      if (mc.isSameThread()) {
        return read(mc, location);
      }
      return mc.submit(() -> read(mc, location)).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return Optional.empty();
    } catch (Exception e) {
      return Optional.empty();
    }
  }

  private static Optional<byte[]> read(Minecraft mc, ResourceLocation location) {
    return mc.getResourceManager().getResource(location).map(resource -> {
      try (InputStream in = resource.open()) {
        return in.readAllBytes();
      } catch (Exception e) {
        return null;
      }
    });
  }
}
