package io.github.they4kman.ftbquestsweb;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class WebConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> BIND_ADDRESS;
    public static final ModConfigSpec.IntValue PORT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        BIND_ADDRESS = builder
                .comment("Address the quest book web server binds to")
                .define("bindAddress", "127.0.0.1");
        PORT = builder
                .comment("Port the quest book web server listens on")
                .defineInRange("port", 8765, 1, 65535);
        SPEC = builder.build();
    }

    private WebConfig() {
    }
}
