package com.skadiproject.outbreak;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Клиентский конфиг (config/outbreak-client.toml):
 * настройки HUD индикатора волны.
 */
public class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue HUD_ENABLED = BUILDER
            .comment("Show the wave indicator HUD")
            .define("hudEnabled", true);

    public static final ModConfigSpec.IntValue HUD_X = BUILDER
            .comment("HUD X offset from the left screen edge (pixels)")
            .defineInRange("hudX", 4, 0, 4096);

    public static final ModConfigSpec.IntValue HUD_Y = BUILDER
            .comment("HUD Y offset from the top screen edge (pixels)")
            .defineInRange("hudY", 4, 0, 4096);

    public static final ModConfigSpec.DoubleValue HUD_SCALE = BUILDER
            .comment("HUD text scale (1.0 = normal)")
            .defineInRange("hudScale", 1.0, 0.5, 4.0);

    public static final ModConfigSpec.BooleanValue HUD_SHOW_CAP = BUILDER
            .comment("Show the zombie limit on the HUD")
            .define("hudShowCap", false);

    static final ModConfigSpec SPEC = BUILDER.build();
}
