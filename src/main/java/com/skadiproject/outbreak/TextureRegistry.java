package com.skadiproject.outbreak;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.resources.ResourceLocation;

/**
 * Реестр внешнего вида зомби (S14.2). Только данные: какой архетип,
 * какая ванильная модель-владелец, какая текстура. Здесь нет клиентских
 * классов, поэтому реестр доступен и на выделенном сервере (GameTest).
 *
 * <p>Геометрия берётся из ванильных моделей (см. {@link #archetype}),
 * собственных кубов нет — подмена внешнего вида выполняется текстурой.
 *
 * <p>Приоритет выбора: двойник игрока → босс → вид → origin → база.
 */
public final class TextureRegistry {

    /** Архетип: определяет ванильную модель и размер PNG. */
    public enum Archetype {
        HUMANOID("humanoid", 64, 64),
        SKELETON("skeleton", 64, 32),
        ENDERMAN("enderman", 64, 32),
        CREEPER("creeper", 64, 32),
        SPIDER("spider", 64, 32),
        CHICKEN("chicken", 64, 32),
        RABBIT("rabbit", 64, 32),
        COW("cow", 64, 32),
        PIG("pig", 64, 32),
        SHEEP("sheep", 64, 32),
        HORSE("horse", 64, 64),
        WITCH("witch", 64, 128),
        ZOMBIE_VILLAGER("zombie_villager", 64, 64);

        private final String key;
        private final int width;
        private final int height;

        Archetype(String key, int width, int height) {
            this.key = key;
            this.width = width;
            this.height = height;
        }

        /** Ключ архетипа для каталога и генератора текстур. */
        public String key() {
            return key;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }
    }

    /** Запись реестра: архетип плюс путь текстуры без «assets/outbreak/» и «.png». */
    public record Entry(String id, Archetype archetype, String texture, boolean boss) {
        /** Локация основной текстуры. */
        public ResourceLocation textureLocation() {
            return ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, texture + ".png");
        }

        /** Есть ли у вида слой свечения (S14.5). */
        public boolean hasGlow() {
            return GLOW_IDS.contains(id);
        }

        /** Локация слоя свечения; null — слоя нет. */
        public ResourceLocation glowLocation() {
            return hasGlow()
                    ? ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, texture + "_glow.png")
                    : null;
        }

        /** Есть ли слой усиленного облика (S18.6). */
        public boolean hasEmpoweredLayer() {
            return boss;
        }

        /** Локация слоя усиления; null — слоя нет. */
        public ResourceLocation empoweredLocation() {
            return hasEmpoweredLayer()
                    ? ResourceLocation.fromNamespaceAndPath(Outbreak.MODID,
                            texture + "_empowered.png")
                    : null;
        }
    }

    /** Виды и носители со слоем свечения (совпадает с GLOW_IDS генератора). */
    private static final java.util.Set<String> GLOW_IDS = java.util.Set.of(
            "digger", "spitter", "screamer", "bomber", "phantom", "toxic", "mutant", "queen",
            "patient_zero", "colossus", "hive_queen", "executioner", "necromancer",
            "origin_enderman", "origin_spider", "origin_cave_spider", "origin_stray");

    /** Текстура базового заражённого: используется, если вида нет. */
    public static final String BASE_TEXTURE = "textures/entity/infected_zombie/infected_zombie";
    /** Слой «гниль» двойника игрока (S16.1). */
    public static final String DOUBLE_ROT_TEXTURE = "textures/entity/zombie/double_rot";

    private static final String DIR = "textures/entity/infected_zombie/";
    private static final Map<String, Entry> BY_VARIANT = new HashMap<>();
    private static final Map<Integer, Entry> BY_ORIGIN = new HashMap<>();

    private static void variant(String id, Archetype archetype) {
        BY_VARIANT.put(id, new Entry(id, archetype, DIR + id, isBoss(id)));
    }

    private static void carrier(int origin, String id, Archetype archetype) {
        BY_ORIGIN.put(origin, new Entry(id, archetype, DIR + id, false));
    }

    private static boolean isBoss(String id) {
        return switch (id) {
            case "patient_zero", "colossus", "hive_queen", "executioner", "necromancer" -> true;
            default -> false;
        };
    }

    static {
        // A. База и двойник
        variant("infected_zombie", Archetype.HUMANOID);
        variant("player_double", Archetype.HUMANOID);

        // E. Виды
        variant("runner", Archetype.HUMANOID);
        variant("brute", Archetype.HUMANOID);
        variant("digger", Archetype.HUMANOID);
        variant("spitter", Archetype.HUMANOID);
        variant("screamer", Archetype.HUMANOID);
        variant("foreman", Archetype.HUMANOID);
        variant("climber", Archetype.HUMANOID);
        variant("tracker", Archetype.HUMANOID);
        variant("bomber", Archetype.HUMANOID);
        variant("phantom", Archetype.HUMANOID);
        variant("toxic", Archetype.HUMANOID);
        variant("armadillo", Archetype.HUMANOID);
        variant("mutant", Archetype.HUMANOID);
        variant("queen", Archetype.HUMANOID);

        // F. Боссы
        variant("patient_zero", Archetype.HUMANOID);
        variant("colossus", Archetype.HUMANOID);
        variant("hive_queen", Archetype.HUMANOID);
        variant("executioner", Archetype.HUMANOID);
        variant("necromancer", Archetype.HUMANOID);

        // C, D. Носители по коду origin (MobOrigins)
        carrier(MobOrigins.ZOMBIE, "origin_zombie", Archetype.HUMANOID);
        carrier(MobOrigins.SKELETON, "origin_skeleton", Archetype.HUMANOID);
        carrier(MobOrigins.CREEPER, "origin_creeper", Archetype.HUMANOID);
        carrier(MobOrigins.SPIDER, "origin_spider", Archetype.HUMANOID);
        carrier(MobOrigins.ENDERMAN, "origin_enderman", Archetype.HUMANOID);
        carrier(MobOrigins.WITCH, "origin_witch", Archetype.HUMANOID);
        carrier(MobOrigins.DROWNED, "origin_drowned", Archetype.HUMANOID);
        carrier(MobOrigins.HUSK, "origin_husk", Archetype.HUMANOID);
        carrier(MobOrigins.STRAY, "origin_stray", Archetype.HUMANOID);
        carrier(MobOrigins.CAVE_SPIDER, "origin_cave_spider", Archetype.HUMANOID);
        carrier(MobOrigins.COW, "origin_cow", Archetype.HUMANOID);
        carrier(MobOrigins.PIG, "origin_pig", Archetype.HUMANOID);
        carrier(MobOrigins.SHEEP, "origin_sheep", Archetype.HUMANOID);
        carrier(MobOrigins.CHICKEN, "origin_chicken", Archetype.HUMANOID);
        carrier(MobOrigins.HORSE, "origin_horse", Archetype.HUMANOID);
        carrier(MobOrigins.RABBIT, "origin_rabbit", Archetype.HUMANOID);
        // S75.1: восемь «остальных мирных» видов — текстуры checks/infected_zombie/origin_*.png → assets
        carrier(MobOrigins.BEE, "origin_bee", Archetype.HUMANOID);
        carrier(MobOrigins.DOLPHIN, "origin_dolphin", Archetype.HUMANOID);
        carrier(MobOrigins.FOX, "origin_fox", Archetype.HUMANOID);
        carrier(MobOrigins.GOAT, "origin_goat", Archetype.HUMANOID);
        carrier(MobOrigins.LLAMA, "origin_llama", Archetype.HUMANOID);
        carrier(MobOrigins.PANDA, "origin_panda", Archetype.HUMANOID);
        carrier(MobOrigins.POLAR_BEAR, "origin_polar_bear", Archetype.HUMANOID);
        carrier(MobOrigins.WOLF, "origin_wolf", Archetype.HUMANOID);
    }

    private TextureRegistry() {
    }

    /** Запись по идентификатору вида (null — базовой). */
    public static Entry byVariant(String variantId) {
        if (variantId == null || variantId.isEmpty() || ZombieVariants.BASE_ID.equals(variantId)) {
            return BY_VARIANT.get("infected_zombie");
        }
        return BY_VARIANT.get(variantId);
    }

    /** S75.1: id носителя текстуры (origin_bee/...) по коду происхождения (21-34), null — без носителя. */
    public static String carrierIdForOrigin(int origin) {
        Entry entry = BY_ORIGIN.get(origin);
        return entry == null ? null : entry.id();
    }

    /** Запись по коду origin; null — код неизвестен или это житель. */
    public static Entry byOrigin(int origin) {
        return BY_ORIGIN.get(origin);
    }

    /*
     * Ветка dev-1.1-fix, решение 18: все зомби, включая носителей, рисуются
     * ванильной гуманоидной моделью 64x64 (ZombieModel), потому что рендерер
     * один на всех. Поэтому у всех записей архетип HUMANOID — размер текстуры
     * и раскладка UV единые. Отличимость оригинала задаётся раскраской зон.
     */

    /**
     * Выбор записи с приоритетом: двойник игрока, босс, вид, origin, база.
     *
     * @param playerDouble  зомби — двойник игрока (скин игрока, слой гнили)
     * @param variantId     идентификатор вида или null
     * @param origin        код MobOrigins (0 — неизвестно)
     */
    public static Entry pick(boolean playerDouble, String variantId, int origin) {
        if (playerDouble) {
            return BY_VARIANT.get("player_double");
        }
        Entry byId = byVariant(variantId);
        if (byId != null && (byId.boss() || !"infected_zombie".equals(byId.id()))) {
            return byId;
        }
        Entry carrier = byOrigin(origin);
        if (carrier != null) {
            return carrier;
        }
        return BY_VARIANT.get("infected_zombie");
    }

    /** Число зарегистрированных видов и боссов. */
    public static int variantCount() {
        return BY_VARIANT.size();
    }

    /** Число зарегистрированных носителей. */
    public static int carrierCount() {
        return BY_ORIGIN.size();
    }
}
