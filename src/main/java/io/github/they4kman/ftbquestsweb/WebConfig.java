package io.github.they4kman.ftbquestsweb;

import net.minecraftforge.common.ForgeConfigSpec;

public final class WebConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.ConfigValue<String> BIND_ADDRESS;
    public static final ForgeConfigSpec.IntValue PORT;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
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
