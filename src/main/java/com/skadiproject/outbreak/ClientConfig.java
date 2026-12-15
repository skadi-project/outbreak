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

    // 1.4.0 (S47.3): HUD-силуэт частей тела
    public static final ModConfigSpec.BooleanValue LIMB_HUD_ENABLED = BUILDER
            .comment("Show the limb silhouette HUD")
            .define("limbHudEnabled", true);
    public static final ModConfigSpec.IntValue LIMB_HUD_X = BUILDER
            .comment("Limb HUD X offset from the left screen edge (pixels)")
            .defineInRange("limbHudX", 8, 0, 4096);
    public static final ModConfigSpec.IntValue LIMB_HUD_Y = BUILDER
            .comment("Limb HUD Y offset from the top screen edge (pixels; below the wave HUD and the infection stage badge)")
            .defineInRange("limbHudY", 40, 0, 4096);
    public static final ModConfigSpec.DoubleValue LIMB_HUD_SCALE = BUILDER
            .comment("Limb HUD silhouette scale (1.0 = normal)")
            .defineInRange("limbHudScale", 1.0, 0.5, 4.0);

    // S4.6: симптомы заражения
    public static final ModConfigSpec.BooleanValue HEARTBEAT_ENABLED = BUILDER
            .comment("Play the infection heartbeat sound (faster and louder per stage)")
            .define("heartbeatEnabled", true);
    public static final ModConfigSpec.BooleanValue SCREEN_EFFECTS_ENABLED = BUILDER
            .comment("Screen darkening pulse while infected (red overlay at stage 3)")
            .define("screenEffectsEnabled", true);
    public static final ModConfigSpec.BooleanValue SYMPTOMS_BADGE_ENABLED = BUILDER
            .comment("Show the infection stage badge in the HUD")
            .define("symptomsBadgeEnabled", true);

    // S63.1: индикатор заражения в Нижнем мире (таймер до заражения)
    public static final ModConfigSpec.BooleanValue INFECTION_TIMER_ENABLED = BUILDER
            .comment("Show the infection countdown timer in the HUD (nether only)")
            .define("infectionTimerEnabled", true);
    public static final ModConfigSpec.BooleanValue INFECTION_TIMER_NETHER_ONLY = BUILDER
            .comment("Show the infection timer only in the Nether")
            .define("infectionTimerNetherOnly", true);

    // S14.2: внешний вид зомби
    public static final ModConfigSpec.BooleanValue CUSTOM_MODELS = BUILDER
            .comment("Use the 1.1 zombie textures. false returns the 1.0 look")
            .define("customModels", true);

    public static final ModConfigSpec.BooleanValue MODEL_GLOW = BUILDER
            .comment("Use glow layers (eyes, veins) on zombie textures")
            .define("modelGlow", true);

    public static final ModConfigSpec.BooleanValue CUSTOM_ZOMBIE_VILLAGER = BUILDER
            .comment("Use the Outbreak zombie villager texture (profession layers stay)")
            .define("customZombieVillager", true);

    // S19.1: порог падения FPS при замере (PLAN 0.3)
    public static final ModConfigSpec.IntValue MAX_FPS_DROP_PERCENT = BUILDER
            .comment("Allowed FPS loss with custom models on, percent (S19.1)")
            .defineInRange("maxFpsDropPercent", 15, 0, 100);

    static final ModConfigSpec SPEC = BUILDER.build();
}
