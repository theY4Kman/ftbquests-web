package io.github.they4kman.ftbquestsweb;

import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftblibrary.icon.Icon;
import io.github.they4kman.ftbquestsweb.extract.AssetService;
import io.github.they4kman.ftbquestsweb.extract.BookExtractor;
import io.github.they4kman.ftbquestsweb.http.SseBroker;
import io.github.they4kman.ftbquestsweb.http.WebServer;
import io.github.they4kman.ftbquestsweb.icon.GlIconRenderer;
import io.github.they4kman.ftbquestsweb.icon.FtbIcons;
import io.github.they4kman.ftbquestsweb.icon.IconRegistry;
import io.github.they4kman.ftbquestsweb.icon.IconRenderQueue;
import io.github.they4kman.ftbquestsweb.live.BookPublisher;
import io.github.they4kman.ftbquestsweb.live.ChangeTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkConstants;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

@Mod(FtbQuestsWeb.MOD_ID)
public class FtbQuestsWeb {
    public static final String MOD_ID = "ftbquestsweb";
    private static final Logger LOGGER = LogUtils.getLogger();

    private volatile @Nullable WebServer server;
    private volatile @Nullable IconRenderQueue<Icon> queue;
    private volatile @Nullable BookPublisher publisher;
    private volatile @Nullable String startFailure;
    private boolean failureReported;

    public FtbQuestsWeb() {
        ModLoadingContext ctx = ModLoadingContext.get();
        // Client-only mod: do not require presence on the server.
        ctx.registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (remote, isServer) -> true));
        ctx.registerConfig(ModConfig.Type.CLIENT, WebConfig.SPEC);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            var modBus = FMLJavaModLoadingContext.get().getModEventBus();
            modBus.addListener(this::onClientSetup);
            modBus.addListener(this::onRegisterReloadListeners);
            MinecraftForge.EVENT_BUS.addListener(this::onClientTick);
            MinecraftForge.EVENT_BUS.addListener(this::onRenderTick);
            MinecraftForge.EVENT_BUS.addListener(this::onLoggingIn);
            MinecraftForge.EVENT_BUS.addListener(this::onLoggingOut);
            MinecraftForge.EVENT_BUS.addListener(this::onShutdown);
        }
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        IconRegistry<Icon> registry = FtbIcons.newRegistry();
        IconRenderQueue<Icon> iconQueue = new IconRenderQueue<>(registry, new GlIconRenderer(), IconRenderQueue.TIMEOUT);
        SseBroker broker = new SseBroker();
        BookExtractor extractor = new BookExtractor(registry);
        queue = iconQueue;
        // Text caches go stale on any structure change; icon ids only with a new quest file, a resource
        // reload, or leaving the world (spec: clearing them more often churns ids and re-renders icons).
        publisher = new BookPublisher(extractor::extract, broker, extractor::clearCaches, () -> {
            registry.clear();
            iconQueue.clear();
        });

        String address = WebConfig.BIND_ADDRESS.get();
        int port = WebConfig.PORT.get();
        WebServer web = new WebServer(address, port, broker, iconQueue, new AssetService());
        if (web.start()) {
            server = web;
            LOGGER.info("FTB Quests Web at http://{}:{}/", address, port);
        } else {
            startFailure = "FTB Quests Web: couldn't start on " + address + ":" + port
                    + " — port in use? See log.";
        }
    }

    private void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager ->
                ChangeTracker.INSTANCE.markReset());
    }

    private void onClientTick(TickEvent.ClientTickEvent event) {
        BookPublisher p = publisher;
        if (event.phase == TickEvent.Phase.END && p != null) {
            p.apply(ChangeTracker.INSTANCE.takeFlush()); // client thread
        }
    }

    private void onRenderTick(TickEvent.RenderTickEvent event) {
        IconRenderQueue<Icon> q = queue;
        if (event.phase == TickEvent.Phase.END && q != null) {
            q.drain(4);
        }
    }

    private void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        if (startFailure != null && !failureReported) {
            failureReported = true;
            event.getPlayer().sendSystemMessage(Component.literal(startFailure).withStyle(ChatFormatting.RED));
        }
    }

    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ChangeTracker.INSTANCE.markLeftWorld();
    }

    private void onShutdown(GameShuttingDownEvent event) {
        WebServer s = server;
        if (s != null) {
            s.stop();
        }
    }
}
