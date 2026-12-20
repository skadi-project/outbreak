package com.skadiproject.outbreak;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuration for the Outbreak mod.
 * All values from table 0.3 AGENT_PLAN.md are defined here with default values.
 *
 * <p>S30.3: класс подписан на шину, иначе {@link #onModConfigEvent} не
 * вызывался бы и предупреждения о больших лимитах не появлялись.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // ===== Game Settings =====
    public static final ModConfigSpec.BooleanValue SPAWN_INFECTED = BUILDER
            .comment("Should infected zombies spawn in the world?")
            .define("spawnInfected", true);

    public static final ModConfigSpec.IntValue SPAWN_CHANCE = BUILDER
            .comment("Chance (in percent) for infected to spawn naturally. Range: 0-100")
            .defineInRange("spawnChance", 5, 0, 100);

    // S30.3: лимиты числа зомби без верхних границ (PLAN.md 1.2.1, 5.2).
    // 0 = без лимита. Слишком большие значения могут привести к зависаниям,
    // лагам и вылетам игры — отсюда только предупреждения, а не пределы.
    public static final ModConfigSpec.IntValue MAX_ZOMBIES_PER_PLAYER = BUILDER
            .comment("Maximum number of zombies allowed per player. 0 = no limit.",
                    "No upper bound is enforced. Too large values may cause freezes, lag and game crashes.")
            .defineInRange("maxZombiesPerPlayer", 0, 0, Integer.MAX_VALUE);

    // S30.7: по умолчанию лимита мира НЕТ. Раньше здесь стояло 300, и даже при
    // maxZombiesPerPlayer = 0 спавн упирался в 300 — человек видел «не больше
    // ~100 зомби» и думал, что безлимит не работает. Лимит мира остаётся
    // настраиваемым: поставь положительное число, чтобы ограничить мир.
    public static final ModConfigSpec.IntValue MAX_ZOMBIES_PER_WORLD = BUILDER
            .comment("Maximum number of zombies allowed in the world. 0 = no limit (default).",
                    "No upper bound is enforced. Too large values may cause freezes, lag and game crashes.")
            .defineInRange("maxZombiesPerWorld", 0, 0, Integer.MAX_VALUE);

    // S30.3: порог предупреждения и параметры контроллера плотности (PLAN.md 5.2–5.3).
    public static final ModConfigSpec.IntValue LIMITS_WARN_THRESHOLD = BUILDER
            .comment("Zombie-per-player limit above which the mod logs a warning (one per key).",
                    "Not a cap: values above it are applied as is.")
            .defineInRange("limitsWarnThreshold", 150, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue SPAWN_BATCH_MAX_PER_TICK = BUILDER
            .comment("How many zombies the density controller may add per tick.")
            .defineInRange("spawnBatchMaxPerTick", 2, 1, 64);
    // S67.1: приоритет высоты игрока при выборе позиции спавна (поверхность, не пещера под ним)
    public static final ModConfigSpec.BooleanValue SPAWN_PREFER_PLAYER_HEIGHT = BUILDER
            .comment("Zombies spawn preferentially near the player's height, not in a cave beneath them (S67.1)")
            .define("spawnPreferPlayerHeight", true);
    public static final ModConfigSpec.BooleanValue THROTTLE_ENABLED = BUILDER
            .comment("Pause zombie growth while the server TPS is low (existing zombies are kept).")
            .define("throttleEnabled", true);
    public static final ModConfigSpec.DoubleValue THROTTLE_MIN_TPS = BUILDER
            .comment("Growth pauses below this TPS.")
            .defineInRange("throttleMinTps", 16.0, 1.0, 20.0);
    public static final ModConfigSpec.DoubleValue THROTTLE_RESUME_TPS = BUILDER
            .comment("Growth resumes above this TPS.")
            .defineInRange("throttleResumeTps", 18.0, 1.0, 20.0);
    public static final ModConfigSpec.IntValue DENSITY_WAVE_START = BUILDER
            .comment("Ordinary nighttime zombie target for one player on the first day of wave one.")
            .defineInRange("densityWaveStart", 100, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue DENSITY_WAVE_INCREMENT = BUILDER
            .comment("Increase in the per-player nighttime target over one full wave, spread over its days.")
            .defineInRange("densityWaveIncrement", 100, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.DoubleValue DENSITY_DAY_MULTIPLIER = BUILDER
            .comment("Daytime share of the ordinary nighttime zombie target, rounded up.")
            .defineInRange("densityDayMultiplier", 0.5, 0.0, 1.0);
    // S30.6: цель производительности (PLAN.md 5.4)
    public static final ModConfigSpec.DoubleValue PERF_TPS_TARGET = BUILDER
            .comment("Target server TPS for the default zombie density (PLAN.md 5.4).")
            .defineInRange("perfTpsTarget", 18.0, 1.0, 20.0);

    public static final ModConfigSpec.BooleanValue FORCED_MADNESS = BUILDER
            .comment("Force madness mode (overrides natural progression).")
            .define("forcedMadness", false);

    public static final ModConfigSpec.BooleanValue VIRAL_PROPAGATION = BUILDER
            .comment("Should infected spread the virus on death?")
            .define("viralPropagation", true);

    public static final ModConfigSpec.IntValue VIRAL_RADIUS = BUILDER
            .comment("Radius (in blocks) for viral spread. Range: 1-64")
            .defineInRange("viralRadius", 3, 1, 64);

    public static final ModConfigSpec.IntValue VIRAL_CHANCE = BUILDER
            .comment("Chance (in percent) for non-infected to become infected. Range: 0-100")
            .defineInRange("viralChance", 50, 0, 100);

    // ===== Player Settings =====
    public static final ModConfigSpec.BooleanValue PLAYER_IMMUNITY = BUILDER
            .comment("Should players be immune to the virus?")
            .define("playerImmunity", true);

    public static final ModConfigSpec.BooleanValue INFECTION_DISPLAY = BUILDER
            .comment("Should infection level be displayed on HUD?")
            .define("infectionDisplay", true);

    public static final ModConfigSpec.BooleanValue DEBUG = BUILDER
            .comment("Enable verbose debug logging")
            .define("debug", false);

    public static final ModConfigSpec.IntValue INFECTION_DECAY = BUILDER
            .comment("How many game ticks (1/20 second) it takes for infection to decrease by 1. Range: 1-1000")
            .defineInRange("infectionDecay", 600, 1, 1000);

    public static final ModConfigSpec.IntValue MAX_INFECTION = BUILDER
            .comment("Maximum infection level. Range: 1-100")
            .defineInRange("maxInfection", 100, 1, 100);

    // ===== World Settings =====
    public static final ModConfigSpec.BooleanValue INFECTED_DROP_ITEMS = BUILDER
            .comment("Should infected drop infected loot?")
            .define("infectedDropItems", true);

    public static final ModConfigSpec.IntValue INFECTED_LOOT_CHANCE = BUILDER
            .comment("Chance (in percent) for infected to drop loot. Range: 0-100")
            .defineInRange("infectedLootChance", 20, 0, 100);

    // ===== Infected drops (1.3.1, S39.2; PLAN.md 1.3.1 раздел 7) =====
    public static final ModConfigSpec.BooleanValue DROPS_ENABLED = BUILDER
            .comment("Enable extra drops from infected carriers (carrier materials and rotten flesh from infected animals).")
            .define("drops.enabled", true);

    public static final ModConfigSpec.IntValue DROPS_EXTRA_CHANCE = BUILDER
            .comment("Chance (in percent) for the carrier's extra materials to drop on death. Range: 0-100")
            .defineInRange("drops.extraChance", 35, 0, 100);

    public static final ModConfigSpec.IntValue DROPS_ROTTEN_FLESH_CHANCE = BUILDER
            .comment("Chance (in percent) for rotten flesh from infected animals. Range: 0-100")
            .defineInRange("drops.rottenFleshChance", 75, 0, 100);

    public static final ModConfigSpec.IntValue DROPS_ROTTEN_FLESH_MIN = BUILDER
            .comment("Minimum rotten flesh count from infected animals.")
            .defineInRange("drops.rottenFleshMin", 0, 0, 64);

    public static final ModConfigSpec.IntValue DROPS_ROTTEN_FLESH_MAX = BUILDER
            .comment("Maximum rotten flesh count from infected animals.")
            .defineInRange("drops.rottenFleshMax", 2, 0, 64);

    public static final ModConfigSpec.IntValue DROPS_STRING_COUNT = BUILDER
            .comment("String count from infected spider and cave spider carriers.")
            .defineInRange("drops.stringCount", 1, 0, 64);

    public static final ModConfigSpec.IntValue DROPS_BONE_COUNT = BUILDER
            .comment("Bone count from infected skeleton carriers.")
            .defineInRange("drops.boneCount", 1, 0, 64);

    public static final ModConfigSpec.IntValue DROPS_SPIDER_EYE_COUNT = BUILDER
            .comment("Spider eye count from infected spider and cave spider carriers.")
            .defineInRange("drops.spiderEyeCount", 1, 0, 64);

    public static final ModConfigSpec.IntValue DROPS_FEATHER_COUNT = BUILDER
            .comment("Feather count from infected chicken carriers.")
            .defineInRange("drops.featherCount", 1, 0, 64);

    public static final ModConfigSpec.IntValue DROPS_RABBIT_FOOT_COUNT = BUILDER
            .comment("Rabbit foot count from infected rabbit carriers.")
            .defineInRange("drops.rabbitFootCount", 1, 0, 64);

    // ===== Loot weights (1.3.1, S41.2; PLAN.md 1.3.1 раздел 5) =====
    // Эталонные веса записей под-таблицы medical_loot: JSON статичен,
    // ключи сверяются юнит/гейм-тестом (рассинхрон = ошибка, SPEC 5.1)
    public static final ModConfigSpec.IntValue LOOT_INFECTED_MEAT_WEIGHT = BUILDER
            .comment("Reference weight of infected_meat in the medical_loot sub-table (the loot table itself is static JSON; this value is verified by a test to match).")
            .defineInRange("loot.infectedMeatWeight", 12, 0, 1000);

    public static final ModConfigSpec.IntValue LOOT_BOSS_SERUM_WEIGHT = BUILDER
            .comment("Reference weight of boss_serum in the medical_loot sub-table (rare, 1 by default; verified by a test to match).")
            .defineInRange("loot.bossSerumWeight", 1, 0, 1000);

    public static final ModConfigSpec.IntValue DROPS_WOOL_COUNT = BUILDER
            .comment("Base wool count from infected sheep (range: count..count+1, 1-2 by default).")
            .defineInRange("drops.woolCount", 1, 0, 64);

    public static final ModConfigSpec.IntValue DROPS_LEATHER_COUNT = BUILDER
            .comment("Base leather count from infected cow and horse (range: count..count+1, 1-2 by default); rabbit gets exactly this count.")
            .defineInRange("drops.leatherCount", 1, 0, 64);

    // ===== Cure of infected mobs (1.3.1, S40.2; PLAN.md 1.3.1 раздел 7) =====
    public static final ModConfigSpec.BooleanValue CURE_INFECTED_MOBS = BUILDER
            .comment("Allow curing infected mobs back to their original form with the antidote syringe.")
            .define("cure.infectedMobs", true);

    public static final ModConfigSpec.BooleanValue CURE_IMMUNITY = BUILDER
            .comment("Grant infection immunity to a mob cured with the antidote (cured mob and cured zombie villager).")
            .define("cure.immunity", true);

    public static final ModConfigSpec.DoubleValue CURE_HEALTH_FRACTION = BUILDER
            .comment("Fraction of the infected zombie's max health transferred to the cured mob (capped by the mob's max health).")
            .defineInRange("cure.healthFraction", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.IntValue CURE_MIN_SECONDS = BUILDER
            .comment("Minimum cure duration in seconds (antidote conversion, human decision: 2-5 minutes, random).")
            .defineInRange("cure.minSeconds", 120, 0, 3600);

    public static final ModConfigSpec.IntValue CURE_MAX_SECONDS = BUILDER
            .comment("Maximum cure duration in seconds (random in min..max; max < min is clamped to min).")
            .defineInRange("cure.maxSeconds", 300, 0, 3600);

    public static final ModConfigSpec.BooleanValue WEATHER_AFFECTED = BUILDER
            .comment("Should weather affect infection spread?")
            .define("weatherAffected", true);

    public static final ModConfigSpec.BooleanValue NIGHT_ONLY = BUILDER
            .comment("Should infection spread only at night?")
            .define("nightOnly", false);

    // ===== Mob Replacement (S3.2) =====
    public static final ModConfigSpec.BooleanValue REPLACE_HOSTILE_MOBS = BUILDER
            .comment("At wave 1+ replace vanilla hostile mobs in the Overworld with InfectedZombie.")
            .define("replaceHostileMobs", true);

    public static final ModConfigSpec.BooleanValue INFECT_VILLAGERS = BUILDER
            .comment("At wave 1+ villagers become zombie villagers (S3.4).")
            .define("infectVillagers", true);

    public static final ModConfigSpec.BooleanValue INFECT_ANIMALS = BUILDER
            .comment("At wave 2+ passive and neutral animals (except tamed pets) become infected zombies (S3.5).")
            .define("infectAnimals", true);
    public static final ModConfigSpec.DoubleValue INFECT_ANIMAL_CHANCE = BUILDER
            .comment("Chance per valid animal replacement attempt (0..1; 0.5 = about half the attempts, S75.1).")
            .defineInRange("infectAnimalChance", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> REMOVED_BOSSES = BUILDER
            .comment("Entity type IDs that are removed from the world and blocked from spawning at any wave.")
            .defineListAllowEmpty("removedBosses",
                    List.of("minecraft:ender_dragon", "minecraft:wither"),
                    o -> o instanceof String s && s.contains(":"));

    // S4.2: заражение игрока при ударе (таблица 0.3: infection.hitChance)
    public static final ModConfigSpec.DoubleValue INFECTION_HIT_CHANCE_WAVE1 = BUILDER
            .comment("Infection chance on hit by InfectedZombie at wave 1, percent.")
            .defineInRange("infectionHitChanceWave1", 3.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue INFECTION_HIT_CHANCE_WAVE9 = BUILDER
            .comment("Infection chance on hit by InfectedZombie at wave 9 (linear between wave 1 and 9, capped after), percent.")
            .defineInRange("infectionHitChanceWave9", 20.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue INFECTION_HIT_CHANCE_MADNESS = BUILDER
            .comment("Infection chance on hit by InfectedZombie in Madness, percent.")
            .defineInRange("infectionHitChanceMadness", 30.0, 0.0, 100.0);
    // S4.4: длительность стадии заражения (таблица 0.3: infection.stageMinutes = 5 минут = 300 секунд)
    public static final ModConfigSpec.IntValue INFECTION_STAGE_SECONDS = BUILDER
            .comment("Duration of one infection stage in real seconds (default 300 = 5 minutes, 3 stages total = 15 minutes).")
            .defineInRange("infectionStageSeconds", 300, 5, 7200);

    // S4.7: заражение от Нижнего мира (таблица 0.3: nether.infectionThresholdMinutes)
    public static final ModConfigSpec.IntValue NETHER_INFECTION_THRESHOLD_MINUTES = BUILDER
            .comment("Accumulated real minutes in the Nether before infection stage 1 starts. Counter decays in the Overworld at the same rate.")
            .defineInRange("netherInfectionThresholdMinutes", 20, 1, 600);

    // S4.3: дебаффы от ударов (таблица 0.3: debuff.hitChance)
    public static final ModConfigSpec.DoubleValue DEBUFF_HIT_CHANCE_WAVE1 = BUILDER
            .comment("Debuff chance on hit by InfectedZombie at wave 1, percent.")
            .defineInRange("debuffHitChanceWave1", 5.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue DEBUFF_HIT_CHANCE_WAVE9 = BUILDER
            .comment("Debuff chance on hit by InfectedZombie at wave 9 (linear between wave 1 and 9, capped after), percent.")
            .defineInRange("debuffHitChanceWave9", 50.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue DEBUFF_HIT_CHANCE_MADNESS = BUILDER
            .comment("Debuff chance on hit by InfectedZombie in Madness, percent.")
            .defineInRange("debuffHitChanceMadness", 60.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue MAX_DEBUFFS = BUILDER
            .comment("Maximum concurrent mod debuffs on one player.")
            .defineInRange("maxDebuffs", 5, 1, 10);
    public static final ModConfigSpec.IntValue DEBUFF_BLINDNESS_SECONDS = BUILDER
            .comment("Blindness duration in seconds (permanent effects are unplayable; Blindness is time-limited).")
            .defineInRange("debuffBlindnessSeconds", 10, 1, 120);
    public static final ModConfigSpec.IntValue DEBUFF_NAUSEA_SECONDS = BUILDER
            .comment("Nausea duration in seconds (permanent effects are unplayable; Nausea is time-limited).")
            .defineInRange("debuffNauseaSeconds", 10, 1, 120);

    // S70.1: боевые дебаффы конечны (потолок длительности) и шанс наложения ниже
    public static final ModConfigSpec.IntValue DEBUFF_MAX_SECONDS = BUILDER
            .comment("Debuff duration cap in seconds: any combat debuff (incl. previously 'permanent') lasts at most this long (S70.1).")
            .defineInRange("debuffMaxSeconds", 60, 1, 120);
    public static final ModConfigSpec.DoubleValue DEBUFF_APPLY_CHANCE = BUILDER
            .comment("Multiplier applied to the hit-debuff chance (S70.1): lower than 1.4.2. 1.0 = old chance.")
            .defineInRange("debuffApplyChance", 0.5, 0.0, 1.0);

    // S5.3: время применения лекарств (таблица 0.3: items.useTime)
    public static final ModConfigSpec.IntValue USE_TIME_BANDAGE_SECONDS = BUILDER
            .comment("Bandage use duration in seconds.")
            .defineInRange("useTimeBandageSeconds", 2, 1, 60);
    public static final ModConfigSpec.IntValue USE_TIME_PILLS_SECONDS = BUILDER
            .comment("Pills use duration in seconds.")
            .defineInRange("useTimePillsSeconds", 1, 1, 60);
    public static final ModConfigSpec.IntValue USE_TIME_MEDKIT_SECONDS = BUILDER
            .comment("Medkit use duration in seconds.")
            .defineInRange("useTimeMedkitSeconds", 5, 1, 60);
    public static final ModConfigSpec.IntValue USE_TIME_ANTIDOTE_SECONDS = BUILDER
            .comment("Antidote syringe use duration in seconds.")
            .defineInRange("useTimeAntidoteSeconds", 3, 1, 60);
    // Прерывание применения (PLAN.md S5.3: «прерывается при движении или уроне (по умолчанию: при уроне)»)
    public static final ModConfigSpec.BooleanValue USE_INTERRUPT_ON_DAMAGE = BUILDER
            .comment("Using a medical item is interrupted when the user takes damage.")
            .define("interruptUseOnDamage", true);
    public static final ModConfigSpec.BooleanValue USE_INTERRUPT_ON_MOVEMENT = BUILDER
            .comment("Using a medical item is interrupted when the user moves (extra restriction, off by default).")
            .define("interruptUseOnMovement", false);
    // S5.4: лечение аптечкой (PLAN.md: «снимает все дебаффы и немного здоровья»)
    public static final ModConfigSpec.DoubleValue MEDKIT_HEAL_AMOUNT = BUILDER
            .comment("Health restored by medkit, in half-hearts (2.0 = one heart).")
            .defineInRange("medkitHealAmount", 6.0, 0.0, 20.0);

    // 1.4.0 (S44.1): части тела (таблица 0.3 AGENT_PLAN 1.4.0: секция [limb])
    public static final ModConfigSpec.BooleanValue LIMB_ENABLED = BUILDER
            .comment("Master switch for the limb damage system.")
            .define("limb.enabled", true);
    public static final ModConfigSpec.IntValue LIMB_MAX_HP_HEAD = BUILDER
            .comment("Max HP of the head limb. Reaching 0 is fatal when limb.headBreakFatal is enabled.")
            .defineInRange("limb.maxHpHead", 20, 1, 1000);
    public static final ModConfigSpec.IntValue LIMB_MAX_HP_TORSO = BUILDER
            .comment("Max HP of the torso limb. Broken torso causes bleeding.")
            .defineInRange("limb.maxHpTorso", 20, 1, 1000);
    public static final ModConfigSpec.IntValue LIMB_MAX_HP_ARM = BUILDER
            .comment("Max HP of each arm limb.")
            .defineInRange("limb.maxHpArm", 10, 1, 1000);
    public static final ModConfigSpec.IntValue LIMB_MAX_HP_LEG = BUILDER
            .comment("Max HP of each leg limb.")
            .defineInRange("limb.maxHpLeg", 10, 1, 1000);
    public static final ModConfigSpec.DoubleValue LIMB_INJURED_THRESHOLD = BUILDER
            .comment("Fraction of max HP below which a limb counts as injured (debuffs apply).")
            .defineInRange("limb.injuredThreshold", 0.5, 0.05, 1.0);
    public static final ModConfigSpec.DoubleValue LIMB_TRANSFER_FACTOR = BUILDER
            .comment("Multiplier applied to incoming damage when transferred to a limb.")
            .defineInRange("limb.transferFactor", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue LIMB_FALL_MIN_DAMAGE = BUILDER
            .comment("Minimum fall damage (in HP) that starts damaging legs.")
            .defineInRange("limb.fallMinDamage", 3.0, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue LIMB_HEAD_BREAK_FATAL = BUILDER
            .comment("If true, head limb reaching 0 HP kills the player instantly (confirmed 2026-12-10).")
            .define("limb.headBreakFatal", true);
    public static final ModConfigSpec.IntValue LIMB_BLEED_INTERVAL_SECONDS = BUILDER
            .comment("Interval between bleeding ticks when the torso is broken, seconds.")
            .defineInRange("limb.bleedIntervalSeconds", 30, 1, 600);
    public static final ModConfigSpec.DoubleValue LIMB_BLEED_DAMAGE = BUILDER
            .comment("HP lost per bleeding tick when the torso is broken.")
            .defineInRange("limb.bleedDamage", 1.0, 0.0, 20.0);
    public static final ModConfigSpec.IntValue LIMB_HEAD_NAUSEA_SECONDS = BUILDER
            .comment("Nausea episode duration when the head is injured, seconds.")
            .defineInRange("limb.headNauseaSeconds", 10, 1, 120);
    public static final ModConfigSpec.IntValue LIMB_BLIND_FLASH_SECONDS = BUILDER
            .comment("Blindness flash duration when the head is broken, seconds.")
            .defineInRange("limb.blindFlashSeconds", 3, 1, 60);
    public static final ModConfigSpec.DoubleValue LIMB_SPLINT_RESTORE = BUILDER
            .comment("Fraction of max HP a splint restores a broken arm/leg to.")
            .defineInRange("limb.splintRestore", 0.5, 0.05, 1.0);
    public static final ModConfigSpec.IntValue LIMB_SPLINT_USE_SECONDS = BUILDER
            .comment("Splint use duration, seconds.")
            .defineInRange("limb.splintUseSeconds", 5, 1, 60);
    public static final ModConfigSpec.DoubleValue LIMB_MEDKIT_HEAL = BUILDER
            .comment("Fraction of max HP the medkit restores each limb to (0 disables).")
            .defineInRange("limb.medkitHeal", 0.5, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue LIMB_NATURAL_REGEN_PER_MINUTE = BUILDER
            .comment("Natural regeneration of injured (not broken) limbs per minute, HP (0 disables; full HP and food 18+ required).")
            .defineInRange("limb.naturalRegenPerMinute", 2.0, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue LIMB_RESET_ON_DEATH = BUILDER
            .comment("Reset limb HP on player death (respawn healthy, like infection).")
            .define("limb.resetOnDeath", true);
    public static final ModConfigSpec.IntValue LIMB_TICK_INTERVAL = BUILDER
            .comment("Server tick interval of the limb effect recalculation, ticks.")
            .defineInRange("limb.tickInterval", 10, 2, 100);


    // S5.5: шансы антидота по стадиям (таблица 0.3: infection.cureChance = [1.00, 0.75, 0.50])
    public static final ModConfigSpec.DoubleValue CURE_CHANCE_STAGE1 = BUILDER
            .comment("Antidote cure chance at infection stage 1, percent.")
            .defineInRange("cureChanceStage1", 100.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue CURE_CHANCE_STAGE2 = BUILDER
            .comment("Antidote cure chance at infection stage 2, percent.")
            .defineInRange("cureChanceStage2", 75.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue CURE_CHANCE_STAGE3 = BUILDER
            .comment("Antidote cure chance at infection stage 3, percent.")
            .defineInRange("cureChanceStage3", 50.0, 0.0, 100.0);

    // S5.6: заражение при употреблении сырого заражённого мяса (PLAN.md: «даёт шанс заражения»)
    public static final ModConfigSpec.DoubleValue INFECTED_MEAT_INFECTION_CHANCE = BUILDER
            .comment("Chance of infection when eating raw infected meat, percent.")
            .defineInRange("infectedMeatInfectionChance", 50.0, 0.0, 100.0);

    // S5.7: шанс лекарства в сундуках структур (PLAN.md: «шансы настраиваются»)
    public static final ModConfigSpec.DoubleValue CHEST_MEDICAL_LOOT_CHANCE = BUILDER
            .comment("Chance for a structure chest to contain medical loot, percent.")
            .defineInRange("chestMedicalLootChance", 40.0, 0.0, 100.0);

    // S6.1: настройка атрибутов и весов видов зомби (множители поверх JSON-описаний)
    public static final ModConfigSpec.DoubleValue VARIANT_HEALTH_SCALE = BUILDER
            .comment("Multiplier applied to every zombie variant's maxHealth.")
            .defineInRange("variantHealthScale", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.DoubleValue VARIANT_SPEED_SCALE = BUILDER
            .comment("Multiplier applied to every zombie variant's speed.")
            .defineInRange("variantSpeedScale", 1.0, 0.1, 10.0);
    public static final ModConfigSpec.DoubleValue VARIANT_DAMAGE_SCALE = BUILDER
            .comment("Multiplier applied to every zombie variant's attackDamage.")
            .defineInRange("variantDamageScale", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue VARIANT_WEIGHT_SCALE = BUILDER
            .comment("Multiplier applied to every zombie variant's spawn weight.")
            .defineInRange("variantWeightScale", 1.0, 0.0, 10.0);

    // S6.3: отбрасывание Тяжеловеса (PLAN.md: «отбрасывает игрока»)
    public static final ModConfigSpec.DoubleValue BRUTE_KNOCKBACK_STRENGTH = BUILDER
            .comment("Horizontal knockback strength applied by Brute's attack.")
            .defineInRange("bruteKnockbackStrength", 1.2, 0.0, 5.0);
    public static final ModConfigSpec.DoubleValue BRUTE_KNOCKBACK_UP = BUILDER
            .comment("Vertical knockback applied by Brute's attack.")
            .defineInRange("bruteKnockbackUp", 0.5, 0.0, 3.0);

    // S6.4: взрыв Подрывника при смерти (PLAN.md: «взрывается при смерти и рушит блоки»)
    public static final ModConfigSpec.DoubleValue BOMBER_EXPLOSION_POWER = BUILDER
            .comment("Explosion power of Bomber's death explosion (creeper is 3.0).")
            .defineInRange("bomberExplosionPower", 3.0, 0.5, 10.0);

    // S6.5: виды волн 8-9 (PLAN.md 5.2)
    public static final ModConfigSpec.DoubleValue ARMADILLO_ARMOR = BUILDER
            .comment("Armadillo's armor value (vanilla zombie has 2).")
            .defineInRange("armadilloArmor", 12.0, 0.0, 30.0);
    public static final ModConfigSpec.DoubleValue ARMADILLO_TOUGHNESS = BUILDER
            .comment("Armadillo's armor toughness value (vanilla zombie has 0).")
            .defineInRange("armadilloToughness", 4.0, 0.0, 20.0);
    public static final ModConfigSpec.DoubleValue ARMADILLO_PROJECTILE_RESISTANCE = BUILDER
            .comment("Armadillo's projectile resistance, percent of arrow damage reduced.")
            .defineInRange("armadilloProjectileResistance", 50.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue TOXIC_CLOUD_DURATION_TICKS = BUILDER
            .comment("Duration of Toxic's death poison cloud in ticks.")
            .defineInRange("toxicCloudDurationTicks", 200, 20, 12000);
    public static final ModConfigSpec.DoubleValue TOXIC_CLOUD_RADIUS = BUILDER
            .comment("Radius of Toxic's death poison cloud in blocks.")
            .defineInRange("toxicCloudRadius", 3.0, 1.0, 10.0);
    public static final ModConfigSpec.DoubleValue MUTANT_REGEN_HP = BUILDER
            .comment("Health restored by Mutant's regeneration per second.")
            .defineInRange("mutantRegenHp", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue QUEEN_INFECTION_MULTIPLIER = BUILDER
            .comment("Multiplier of infection chance for Queen's attacks.")
            .defineInRange("queenInfectionMultiplier", 3.0, 1.0, 10.0);
    public static final ModConfigSpec.IntValue QUEEN_SPAWN_INTERVAL_TICKS = BUILDER
            .comment("Interval between baby zombie spawns by Queen, in ticks.")
            .defineInRange("queenSpawnIntervalTicks", 200, 20, 12000);
    public static final ModConfigSpec.IntValue QUEEN_MAX_BABIES = BUILDER
            .comment("Maximum number of baby zombies a Queen can spawn in her lifetime.")
            .defineInRange("queenMaxBabies", 4, 1, 64);

    // S7.1: пороговые волны умений зомби (PLAN.md раздел 4)
    public static final ModConfigSpec.IntValue SKILL_DOORS_WAVE = BUILDER
            .comment("Wave from which zombies can open doors.")
            .defineInRange("skillDoorsWave", 2, 1, 999);
    public static final ModConfigSpec.IntValue SKILL_JUMP_WAVE = BUILDER
            .comment("Wave from which zombies can jump over 1-block obstacles.")
            .defineInRange("skillJumpWave", 3, 1, 999);
    public static final ModConfigSpec.IntValue SKILL_BREAK_WAVE = BUILDER
            .comment("Wave from which zombies can break blocks (break level 1).")
            .defineInRange("skillBreakWave", 4, 1, 999);
    public static final ModConfigSpec.IntValue SKILL_BUILD_WAVE = BUILDER
            .comment("Wave from which zombies can place blocks (stairs, bridges).")
            .defineInRange("skillBuildWave", 5, 1, 999);
    public static final ModConfigSpec.IntValue SKILL_CLIMB_WAVE = BUILDER
            .comment("Wave from which zombies can climb walls (spider-like).")
            .defineInRange("skillClimbWave", 6, 1, 999);
    public static final ModConfigSpec.IntValue SKILL_CROWD_WAVE = BUILDER
            .comment("Wave from which zombies gather in crowds and flank fortifications.")
            .defineInRange("skillCrowdWave", 7, 1, 999);
    public static final ModConfigSpec.IntValue SKILL_STORAGE_WAVE = BUILDER
            .comment("Wave from which zombies prioritize storage blocks when player is far.")
            .defineInRange("skillStorageWave", 8, 1, 999);

    // S7.3: ломка блоков (PLAN.md раздел 4: уровни прочности по волнам)
    public static final ModConfigSpec.DoubleValue BREAK_LEVEL1_MAX_HARDNESS = BUILDER
            .comment("Break level 1 (wave skillBreakWave): max block hardness (dirt, sand, gravel, leaves, wool, glass).")
            .defineInRange("breakLevel1MaxHardness", 1.0, 0.1, 50.0);
    public static final ModConfigSpec.DoubleValue BREAK_LEVEL2_MAX_HARDNESS = BUILDER
            .comment("Break level 2 (wave skillBuildWave): max block hardness (wood, doors, cobblestone, bricks).")
            .defineInRange("breakLevel2MaxHardness", 2.5, 0.1, 50.0);
    public static final ModConfigSpec.DoubleValue BREAK_LEVEL3_MAX_HARDNESS = BUILDER
            .comment("Break level 3 (wave skillClimbWave): max block hardness (stone, ores, iron blocks).")
            .defineInRange("breakLevel3MaxHardness", 5.0, 0.1, 50.0);
    public static final ModConfigSpec.IntValue BREAK_LEVEL4_WAVE = BUILDER
            .comment("Wave from which zombies break all blocks except protected ones (level 4).")
            .defineInRange("breakLevel4Wave", 8, 1, 999);
    public static final ModConfigSpec.DoubleValue BREAK_SPEED_MULTIPLIER = BUILDER
            .comment("Base break time multiplier (1.0 = bare hand time of a player). Higher = slower breaking.")
            .defineInRange("breakSpeedMultiplier", 1.0, 0.1, 20.0);
    public static final ModConfigSpec.DoubleValue DIGGER_BREAK_SPEED_MULTIPLIER = BUILDER
            .comment("Digger variant break speed multiplier (breaks 3x faster: time divided by this).")
            .defineInRange("diggerBreakSpeedMultiplier", 3.0, 1.0, 20.0);
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> PROTECTED_BLOCKS = BUILDER
            .comment("Block IDs zombies can never break (full ids like 'minecraft:bedrock').",
                    "In Madness mode these are still protected; adjust the list to allow more.")
            .defineList("protectedBlocks",
                    java.util.List.of("minecraft:bedrock", "minecraft:obsidian",
                            "minecraft:crying_obsidian", "minecraft:end_portal_frame",
                            "minecraft:end_portal", "minecraft:nether_portal",
                            "minecraft:reinforced_deepslate", "minecraft:command_block",
                            "minecraft:barrier", "minecraft:portal"),
                    o -> true);

    // S7.4: строительство (PLAN.md раздел 4, волна 5: ступеньки и мосты)
    public static final ModConfigSpec.IntValue BUILD_COOLDOWN_TICKS = BUILDER
            .comment("Ticks between block placements by a building zombie (foreman divides this by his multiplier).")
            .defineInRange("buildCooldownTicks", 10, 1, 200);
    public static final ModConfigSpec.DoubleValue FOREMAN_BUILD_SPEED_MULTIPLIER = BUILDER
            .comment("Foreman variant builds this many times faster (cooldown divided by this).")
            .defineInRange("foremanBuildSpeedMultiplier", 3.0, 1.0, 20.0);
    public static final ModConfigSpec.IntValue BUILD_START_SUPPLY = BUILDER
            .comment("Starting block supply for zombies with the building skill (they also pick up BlockItems from the ground).")
            .defineInRange("buildStartSupply", 8, 0, 64);
    public static final ModConfigSpec.IntValue BUILD_MAX_SUPPLY = BUILDER
            .comment("Maximum block supply a building zombie can carry.")
            .defineInRange("buildMaxSupply", 16, 1, 128);
    public static final ModConfigSpec.ConfigValue<String> BUILD_BLOCK_ID = BUILDER
            .comment("Block id zombies place when building stairs and bridges.")
            .define("buildBlockId", "minecraft:cobblestone");

    // S7.5: лазание по стенам (PLAN.md раздел 4, волна 6, поведение паука)
    public static final ModConfigSpec.DoubleValue CLIMB_SPEED = BUILDER
            .comment("Vertical climb speed (blocks per tick) when a zombie climbs a wall. Vanilla spider uses 0.2.")
            .defineInRange("climbSpeed", 0.2, 0.05, 1.0);
    public static final ModConfigSpec.DoubleValue CLIMBER_SPEED_MULTIPLIER = BUILDER
            .comment("Climber variant climbs this many times faster.")
            .defineInRange("climberSpeedMultiplier", 3.0, 1.0, 10.0);

    // S7.6: групповое поведение (PLAN.md раздел 4, волна 7: толпы и обход укреплений)
    public static final ModConfigSpec.DoubleValue CROWD_RADIUS = BUILDER
            .comment("Radius (blocks) in which a zombie looks for fellow zombies moving to the same target.")
            .defineInRange("crowdRadius", 16.0, 2.0, 64.0);
    public static final ModConfigSpec.IntValue CROWD_REPATH_TICKS = BUILDER
            .comment("Ticks between crowd/detour path recalculations (performance budget, rule 6).")
            .defineInRange("crowdRepathTicks", 20, 1, 200);
    public static final ModConfigSpec.IntValue DETOUR_DISTANCE = BUILDER
            .comment("Max sideways distance (blocks) a zombie probes when looking for a detour around fortifications.")
            .defineInRange("detourDistance", 6, 1, 32);

    // S7.7: приоритет хранилищ (PLAN.md раздел 10, волна 8)
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> STORAGE_BLOCKS = BUILDER
            .comment("Blocks zombies treat as storages (full ids or '#tag' entries).",
                    "Only blocks with an inventory (Container block entities) count.")
            .defineList("storageBlocks",
                    java.util.List.of("minecraft:chest", "minecraft:trapped_chest",
                            "minecraft:barrel", "minecraft:shulker_box",
                            "minecraft:white_shulker_box", "minecraft:orange_shulker_box",
                            "minecraft:magenta_shulker_box", "minecraft:light_blue_shulker_box",
                            "minecraft:yellow_shulker_box", "minecraft:lime_shulker_box",
                            "minecraft:pink_shulker_box", "minecraft:gray_shulker_box",
                            "minecraft:light_gray_shulker_box", "minecraft:cyan_shulker_box",
                            "minecraft:purple_shulker_box", "minecraft:blue_shulker_box",
                            "minecraft:brown_shulker_box", "minecraft:green_shulker_box",
                            "minecraft:red_shulker_box", "minecraft:black_shulker_box",
                            "minecraft:hopper", "minecraft:dispenser", "minecraft:dropper",
                            "minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker"),
                    o -> true);
    public static final ModConfigSpec.IntValue STORAGE_SEARCH_RADIUS = BUILDER
            .comment("Radius (blocks) in which zombies on wave 8+ look for storages when the player is far.")
            .defineInRange("storageSearchRadius", 24, 2, 64);
    public static final ModConfigSpec.IntValue STORAGE_PLAYER_FAR_DISTANCE = BUILDER
            .comment("The player must be farther than this (blocks) for zombies to prioritize storages.")
            .defineInRange("storagePlayerFarDistance", 32, 1, 256);
    public static final ModConfigSpec.IntValue STORAGE_REPATH_TICKS = BUILDER
            .comment("Ticks between storage searches per zombie (performance budget, rule 6).")
            .defineInRange("storageRepathTicks", 60, 1, 400);

    // S7.8: ограничения производительности (PLAN.md, правило 6)
    public static final ModConfigSpec.IntValue REPATH_BUDGET_PER_TICK = BUILDER
            .comment("Max path recalculations (heavy navigation.moveTo calls) per tick across all zombies.",
                    "Excess recalculations are deferred to the next tick instead of spiking.")
            .defineInRange("repathBudgetPerTick", 10, 1, 1000);
    public static final ModConfigSpec.IntValue MAX_BREAKING_ZOMBIES_PER_PLAYER = BUILDER
            .comment("Max zombies breaking blocks simultaneously near players (128-block radius).",
                    "Set to 1000 or higher to disable the limit.")
            .defineInRange("maxBreakingZombiesPerPlayer", 8, 1, 1000);
    public static final ModConfigSpec.IntValue MAX_BUILDING_ZOMBIES_PER_PLAYER = BUILDER
            .comment("Max zombies building blocks simultaneously near players (128-block radius).",
                    "Set to 1000 or higher to disable the limit.")
            .defineInRange("maxBuildingZombiesPerPlayer", 8, 1, 1000);
    public static final ModConfigSpec.IntValue BREAK_STUCK_DELAY_TICKS = BUILDER
            .comment("A zombie only starts breaking a block after pushing against it this many ticks",
                    "(prevents breaking jumpable 1-block steps and breaking near the player instead of attacking).")
            .defineInRange("breakStuckDelayTicks", 20, 1, 200);

    // S8.1: толпы каждую ночь (PLAN.md раздел 3: волна 10+, сутки 100+)
    public static final ModConfigSpec.IntValue NIGHT_CROWD_START_WAVE = BUILDER
            .comment("First wave with nightly zombie crowds (madness starts here by default).")
            .defineInRange("nightCrowdStartWave", 10, 1, 1000);
    public static final ModConfigSpec.IntValue NIGHT_CROWD_BASE = BUILDER
            .comment("Crowd size at the start wave, per player.")
            .defineInRange("nightCrowdBase", 10, 1, 100);
    public static final ModConfigSpec.IntValue NIGHT_CROWD_PER_WAVE = BUILDER
            .comment("Crowd size growth per wave above the start wave, per player.",
                    "Capped by maxZombiesPerPlayer and maxZombiesPerWorld.")
            .defineInRange("nightCrowdPerWave", 2, 0, 50);
    public static final ModConfigSpec.DoubleValue NIGHT_CROWD_SCALE_PER_WAVE = BUILDER
            .comment("Crowd zombie health growth per wave above the start wave (multiplier per wave).")
            .defineInRange("nightCrowdScalePerWave", 0.05, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue NIGHT_CROWD_DAMAGE_PER_WAVE = BUILDER
            .comment("Crowd zombie attack damage growth per wave above the start wave (multiplier per wave).")
            .defineInRange("nightCrowdDamagePerWave", 0.05, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue NIGHT_CROWD_SCALE_MAX = BUILDER
            .comment("Maximum health/damage multiplier for crowd zombies (overflow protection).")
            .defineInRange("nightCrowdScaleMax", 10.0, 1.0, 100.0);

    // S8.3: боссы (PLAN.md: волны 10, 20, 30... по кругу из пяти)
    public static final ModConfigSpec.DoubleValue BOSS_ENHANCED_MULTIPLIER = BUILDER
            .comment("Health/damage multiplier for bosses on their second+ cycle (waves after 50).")
            .defineInRange("bossEnhancedMultiplier", 2.0, 1.0, 20.0);
    public static final ModConfigSpec.IntValue BOSS_BAR_RANGE = BUILDER
            .comment("Players within this radius (blocks) see the boss health bar.")
            .defineInRange("bossBarRange", 48, 8, 256);
    // S8.4: трофеи боссов (PLAN.md: редкая сыворотка + звезда Нижнего мира вместо Иссушителя)
    public static final ModConfigSpec.IntValue BOSS_SERUM_DROP_COUNT = BUILDER
            .comment("Boss serum items dropped by each boss.")
            .defineInRange("bossSerumDropCount", 1, 0, 64);
    public static final ModConfigSpec.IntValue BOSS_NETHER_STAR_DROP_COUNT = BUILDER
            .comment("Nether stars dropped by each boss (replaces the Wither as a beacon source).")
            .defineInRange("bossNetherStarDropCount", 1, 0, 64);

    // S9.1: планировщик событий (PLAN.md раздел 11: шансы растут с волнами)
    public static final ModConfigSpec.IntValue EVENT_SUPPLY_DROP_BASE = BUILDER
            .comment("Base chance (%) of supply crate event each morning at wave 1.")
            .defineInRange("eventSupplyDropBase", 5, 0, 100);
    public static final ModConfigSpec.IntValue EVENT_BLOOD_MOON_BASE = BUILDER
            .comment("Base chance (%) of blood moon each morning at wave 1.")
            .defineInRange("eventBloodMoonBase", 5, 0, 100);
    public static final ModConfigSpec.IntValue EVENT_BLUE_MOON_BASE = BUILDER
            .comment("Base chance (%) of blue moon each morning at wave 1.")
            .defineInRange("eventBlueMoonBase", 5, 0, 100);
    public static final ModConfigSpec.IntValue EVENT_HORDE_BASE = BUILDER
            .comment("Base chance (%) of horde event each morning at wave 1.")
            .defineInRange("eventHordeBase", 5, 0, 100);
    public static final ModConfigSpec.IntValue EVENT_FOG_BASE = BUILDER
            .comment("Base chance (%) of fog event each morning at wave 1.")
            .defineInRange("eventFogBase", 5, 0, 100);
    public static final ModConfigSpec.IntValue EVENT_CHANCE_PER_WAVE = BUILDER
            .comment("Chance (%) added per wave above 1 for every event.")
            .defineInRange("eventChancePerWave", 2, 0, 100);
    public static final ModConfigSpec.IntValue EVENT_CHANCE_MAX = BUILDER
            .comment("Maximum chance (%) for any event.")
            .defineInRange("eventChanceMax", 40, 1, 100);
    public static final ModConfigSpec.IntValue EVENT_BLOOD_MOON_DAYS = BUILDER
            .comment("Duration of the blood moon event in days.")
            .defineInRange("eventBloodMoonDays", 1, 1, 30);
    public static final ModConfigSpec.IntValue EVENT_BLUE_MOON_DAYS = BUILDER
            .comment("Base duration of the blue moon event in days (shortens with waves: 3 early, 1 in madness).")
            .defineInRange("eventBlueMoonDays", 3, 1, 30);
    public static final ModConfigSpec.IntValue EVENT_FOG_DAYS = BUILDER
            .comment("Duration of the fog event in days.")
            .defineInRange("eventFogDays", 1, 1, 30);

    // S9.2: ящик с припасами (PLAN.md раздел 10/11)
    public static final ModConfigSpec.IntValue SUPPLY_DROP_MIN_RADIUS = BUILDER
            .comment("Minimum distance (blocks) from the player to search for a supply crate spot.")
            .defineInRange("supplyDropMinRadius", 200, 0, 4000);
    public static final ModConfigSpec.IntValue SUPPLY_DROP_MAX_RADIUS = BUILDER
            .comment("Maximum distance (blocks) from the player to search for a supply crate spot.")
            .defineInRange("supplyDropMaxRadius", 1000, 16, 4000);
    public static final ModConfigSpec.IntValue SUPPLY_DROP_ATTEMPTS = BUILDER
            .comment("Random spot attempts before giving up (performance guard, rule 6).")
            .defineInRange("supplyDropAttempts", 20, 1, 100);
    public static final ModConfigSpec.IntValue SUPPLY_MED_ITEMS = BUILDER
            .comment("Random mode: part of N = supplyMedItems + supplyFoodItems medicine+food stacks (split by weights). Guaranteed mode: guaranteed medicine kinds (1 = bandage only).")
            .defineInRange("supplyMedItems", 3, 1, 3);
    public static final ModConfigSpec.IntValue SUPPLY_FOOD_ITEMS = BUILDER
            .comment("Random mode: part of N = supplyMedItems + supplyFoodItems medicine+food stacks (split by weights). Guaranteed mode: guaranteed food kinds (up to 4 vanilla foods).")
            .defineInRange("supplyFoodItems", 4, 1, 4);
    public static final ModConfigSpec.IntValue SUPPLY_ANTIDOTE_CHANCE = BUILDER
            .comment("Chance (%) of an antidote syringe in a supply crate.")
            .defineInRange("supplyAntidoteChance", 35, 0, 100);
    // S74.1: случайный лут ящика (random по умолчанию), ванильное полезное бонусом (раздел 3 PLANv1_4_4)
    public static final ModConfigSpec.ConfigValue<String> SUPPLY_LOOT_MODE = BUILDER
            .comment("Crate loot mode: random (weighted pools, default) or guaranteed (fixed 1.4.3 set).")
            .define("supplyLootMode", "random");
    public static final ModConfigSpec.IntValue SUPPLY_BONUS_CHANCE = BUILDER
            .comment("Chance (%) to add one vanilla 'useful' item (supplyBonusItems) to a random crate.")
            .defineInRange("supplyBonusChance", 50, 0, 100);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SUPPLY_BONUS_ITEMS = BUILDER
            .comment("Vanilla 'useful' item ids for the random crate bonus (unknown ids are skipped).")
            .defineList("supplyBonusItems", List.of("minecraft:torch", "minecraft:coal", "minecraft:iron_ingot",
                    "minecraft:wheat", "minecraft:wheat_seeds", "minecraft:stick"), s -> true);
    public static final ModConfigSpec.IntValue SUPPLY_MED_WEIGHT = BUILDER
            .comment("Random-mode medicine pool weight (relative to supplyFoodWeight): medicine stacks = floor(N * medWeight / (medWeight + foodWeight)), clamped to 1..N-1; N = supplyMedItems + supplyFoodItems.")
            .defineInRange("supplyMedWeight", 3, 1, 10);
    public static final ModConfigSpec.IntValue SUPPLY_FOOD_WEIGHT = BUILDER
            .comment("Random-mode food pool weight (relative to supplyMedWeight): food stacks = N - medicine stacks; N = supplyMedItems + supplyFoodItems.")
            .defineInRange("supplyFoodWeight", 3, 1, 10);
    public static final ModConfigSpec.IntValue SUPPLY_BONUS_WEIGHT = BUILDER
            .comment("Random-mode bonus weight: effective bonus chance (%) = clamp(round(supplyBonusChance * weight / 2), 0, 100); default 2 = unchanged chance.")
            .defineInRange("supplyBonusWeight", 2, 1, 10);
    public static final ModConfigSpec.IntValue SUPPLY_CROWD_TIMER_MINUTES = BUILDER
            .comment("Minutes after the first crate opening before zombies converge on it.")
            .defineInRange("supplyCrowdTimerMinutes", 5, 1, 60);
    public static final ModConfigSpec.IntValue SUPPLY_CROWD_COUNT = BUILDER
            .comment("Zombies that converge on an opened crate (capped by world budget).")
            .defineInRange("supplyCrowdCount", 8, 1, 64);

    // S9.3: кровавая луна (PLAN.md раздел 11: красное небо, зомби сильнее)
    public static final ModConfigSpec.DoubleValue BLOOD_MOON_HEALTH_MULT = BUILDER
            .comment("Zombie health multiplier during a blood moon night.")
            .defineInRange("bloodMoonHealthMult", 1.5, 1.0, 10.0);
    public static final ModConfigSpec.DoubleValue BLOOD_MOON_DAMAGE_MULT = BUILDER
            .comment("Zombie damage multiplier during a blood moon night.")
            .defineInRange("bloodMoonDamageMult", 1.5, 1.0, 10.0);
    public static final ModConfigSpec.DoubleValue BLOOD_MOON_SPAWN_MULT = BUILDER
            .comment("Spawn chance multiplier during a blood moon night.")
            .defineInRange("bloodMoonSpawnMult", 2.0, 1.0, 10.0);
    public static final ModConfigSpec.DoubleValue BLOOD_MOON_CROWD_MULT = BUILDER
            .comment("Night crowd size multiplier during a blood moon night.")
            .defineInRange("bloodMoonCrowdMult", 2.0, 1.0, 5.0);

    // S9.5: орда и туман (PLAN.md раздел 11)
    public static final ModConfigSpec.IntValue HORDE_BASE_SIZE = BUILDER
            .comment("Horde size per player at wave 1.")
            .defineInRange("hordeBaseSize", 8, 1, 64);
    public static final ModConfigSpec.IntValue HORDE_PER_WAVE = BUILDER
            .comment("Horde size added per wave above 1.")
            .defineInRange("hordePerWave", 2, 0, 16);
    public static final ModConfigSpec.DoubleValue HORDE_INNER_RADIUS = BUILDER
            .comment("Inner radius (blocks) of the horde spawn ring around a player.")
            .defineInRange("hordeInnerRadius", 20.0, 8.0, 64.0);
    public static final ModConfigSpec.DoubleValue HORDE_RING_WIDTH = BUILDER
            .comment("Width (blocks) of the horde spawn ring around a player.")
            .defineInRange("hordeRingWidth", 12.0, 1.0, 32.0);
    public static final ModConfigSpec.IntValue HORDE_PLACEMENT_ATTEMPTS = BUILDER
            .comment("Maximum position attempts per horde zombie in the starting batch.")
            .defineInRange("hordePlacementAttempts", 6, 1, 16);

    // S10.1: ночные рейды на деревни (PLAN.md раздел 9)
    public static final ModConfigSpec.BooleanValue VILLAGE_RAIDS_ENABLED = BUILDER
            .comment("Enable night village raids (wave 1+, player near a village).")
            .define("villageRaidsEnabled", true);
    public static final ModConfigSpec.IntValue VILLAGE_RAID_START_WAVE = BUILDER
            .comment("Wave number when village raids become possible.")
            .defineInRange("villageRaidStartWave", 1, 1, 100);
    public static final ModConfigSpec.IntValue VILLAGE_RAID_PLAYER_RADIUS = BUILDER
            .comment("Player must be within this radius (blocks) of village POIs for a raid.")
            .defineInRange("villageRaidPlayerRadius", 128, 16, 1024);
    public static final ModConfigSpec.IntValue VILLAGE_RAID_PROTECT_RADIUS = BUILDER
            .comment("Villagers within this radius of a player are protected from infection.")
            .defineInRange("villageRaidProtectRadius", 24, 4, 128);
    public static final ModConfigSpec.IntValue VILLAGE_RAID_BASE = BUILDER
            .comment("Zombies per village raid at the starting wave.")
            .defineInRange("villageRaidBase", 6, 1, 64);
    public static final ModConfigSpec.IntValue VILLAGE_RAID_PER_WAVE = BUILDER
            .comment("Extra zombies per wave above the starting wave.")
            .defineInRange("villageRaidPerWave", 2, 0, 16);
    // S59.1: присутствие жителей — доказательство, что POI-точка деревня,
    // а не безлюдная база игрока (PLANv1_4_2 раздел 4)
    public static final ModConfigSpec.IntValue VILLAGE_RAID_VILLAGER_RADIUS = BUILDER
            .comment("A village POI counts as a raid target only if a living villager is within this radius (blocks) of it.")
            .defineInRange("villageRaidVillagerRadius", 32, 1, 128);
    public static final ModConfigSpec.IntValue VILLAGE_RAID_MAX_CANDIDATES = BUILDER
            .comment("Maximum number of village POI candidates examined per raid target search (nearest first).")
            .defineInRange("villageRaidMaxCandidates", 8, 1, 64);
    // S72.1: не начинать модовый рейд деревни, у которой идёт ванильный рейд разбойников
    public static final ModConfigSpec.BooleanValue VILLAGE_RAID_SKIP_DURING_VANILLA_RAID = BUILDER
            .comment("Do not start a mod village raid at a village with an active vanilla pillager raid.")
            .define("villageRaidSkipDuringVanillaRaid", true);
    // S72.1: титул/анонс/звук рейда — «замашки на сюжет о выжившей цивилизации» (оставлены)
    public static final ModConfigSpec.BooleanValue VILLAGE_RAID_ANNOUNCE = BUILDER
            .comment("Announce a village raid (title, sound, chat with coordinates). Story flair kept on.")
            .define("villageRaidAnnounce", true);
    // S72.1: рейд только при игроке рядом с деревней (по умолчанию старое поведение 1.4.3)
    public static final ModConfigSpec.BooleanValue VILLAGE_RAID_REQUIRE_PLAYER_NEAR = BUILDER
            .comment("Start a raid only when a player is near the village (radius villageRaidPlayerRadius).")
            .define("villageRaidRequirePlayerNear", true);
    // S73.1: шлем зомби заражённых деревень (удалённое заражение + ночной рейд) — не сгорают моментально на солнце
    public static final ModConfigSpec.BooleanValue VILLAGE_INFECTED_HELMET_ENABLED = BUILDER
            .comment("Give zombies of infected-village paths (remote infection, night raid) a helmet so they do not burn instantly in the sun.")
            .define("villageInfectedHelmetEnabled", true);
    public static final ModConfigSpec.DoubleValue VILLAGE_INFECTED_HELMET_CHANCE = BUILDER
            .comment("Chance (0..1) to give a helmet to an infected-village zombie (0 = old behaviour).")
            .defineInRange("villageInfectedHelmetChance", 1.0, 0.0, 1.0);
    public static final ModConfigSpec.ConfigValue<String> VILLAGE_INFECTED_HELMET_ITEM = BUILDER
            .comment("Item id for the infected-village zombie helmet (vanilla id, e.g. minecraft:leather_helmet).")
            .define("villageInfectedHelmetItem", "minecraft:leather_helmet");

    // S10.3: Нижний мир (PLAN.md раздел 9: стержни ифрита только из сундуков крепостей)
    public static final ModConfigSpec.IntValue NETHER_BLAZE_ROD_COUNT = BUILDER
            .comment("Blaze rods added to each nether fortress chest (0 = disable).")
            .defineInRange("netherBlazeRodCount", 2, 0, 16);

    // S10.4: Энд заблокирован (PLAN.md раздел 9: портал не работает)
    public static final ModConfigSpec.BooleanValue END_BLOCKED = BUILDER
            .comment("Block the End dimension entirely (portal activation and travel).")
            .define("endBlocked", true);
    public static final ModConfigSpec.IntValue ENDERMAN_PEARL_COUNT = BUILDER
            .comment("Ender pearls dropped by an infected enderman zombie (origin=enderman).")
            .defineInRange("endermanPearlCount", 1, 0, 8);
    public static final ModConfigSpec.IntValue ENDERMAN_PEARL_CHANCE = BUILDER
            .comment("Chance (%) of enderman-origin zombies dropping ender pearls.")
            .defineInRange("endermanPearlChance", 100, 0, 100);

    static final ModConfigSpec SPEC = BUILDER.build();

    @SubscribeEvent
    public static void onModConfigEvent(final ModConfigEvent event) {
        // S30.3: одна строка предупреждения на ключ при загрузке и /outbreak reload
        if (event instanceof ModConfigEvent.Loading || event instanceof ModConfigEvent.Reloading) {
            warnLargeLimits();
        }
    }

    /**
     * S30.3: предупреждения о слишком больших лимитах зомби ({@code PLAN.md} 5.2.3).
     * Верхних границ нет намеренно; вместо них — одно сообщение на ключ при
     * загрузке конфига и после {@code /outbreak reload}.
     */
    public static void warnLargeLimits() {
        try {
            int threshold = LIMITS_WARN_THRESHOLD.get();
            warnLimit("maxZombiesPerPlayer", MAX_ZOMBIES_PER_PLAYER.get(), threshold);
            warnLimit("maxZombiesPerWorld", MAX_ZOMBIES_PER_WORLD.get(), threshold * 3);
        } catch (IllegalStateException e) {
            // Конфиг ещё не загружен (вызов до загрузки) — предупреждать не о чем
        }
    }

    private static void warnLimit(String key, int value, int threshold) {
        if (value > threshold) {
            Outbreak.LOGGER.warn("[Outbreak] {} = {} is above the warning threshold {}: "
                    + "too many zombies may cause freezes, lag and game crashes", key, value, threshold);
        }
    }

    // S73.1: кэш предмета шлема зомби заражённых деревень (конфиг без reload — парс по требованию)
    private static String lastHelmetItemId = "";
    private static ItemStack lastHelmetStack = ItemStack.EMPTY;

    /** S73.1: предмет шлема для зомби путей заражённой деревни (конфиг villageInfectedHelmetItem). */
    public static ItemStack villageInfectedHelmetItem() {
        String id = VILLAGE_INFECTED_HELMET_ITEM.get();
        if (!lastHelmetItemId.equals(id)) {
            lastHelmetItemId = id;
            ResourceLocation location = ResourceLocation.tryParse(id);
            var item = location == null ? null : BuiltInRegistries.ITEM.get(location);
            if (item == null || item == net.minecraft.world.item.Items.AIR) {
                lastHelmetStack = ItemStack.EMPTY;
                Outbreak.LOGGER.warn("[Outbreak] villageInfectedHelmetItem '{}' unknown — infected-village zombies spawn without a helmet", id);
            } else {
                lastHelmetStack = new ItemStack(item);
            }
        }
        // F02: caller экипирует сущность; отдаём независимую копию, а не общий mutable-шаблон
        return lastHelmetStack.copy();
    }
}
