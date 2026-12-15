package com.skadiproject.outbreak;

import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

/**
 * Реестр кодов origin — из какого моба появился InfectedZombie.
 * Диапазоны по AGENT_PLAN.md:
 *   0     — неизвестно / тип без кода
 *   1-10  — ванильные враждебные мобы
 *   11-20 — жители и торговцы
 *   21-40 — животные (заполняется в S3.5; S75.1 добавил восемь «остальных мирных» 27-34 из checks/infected_zombie)
 */
public final class MobOrigins {

    // 1-10: враждебные мобы
    public static final int ZOMBIE = 1;
    public static final int SKELETON = 2;
    public static final int CREEPER = 3;
    public static final int SPIDER = 4;
    public static final int ENDERMAN = 5;
    public static final int WITCH = 6;
    public static final int DROWNED = 7;
    public static final int HUSK = 8;
    public static final int STRAY = 9;
    public static final int CAVE_SPIDER = 10;

    // 11-20: жители и торговцы
    public static final int VILLAGER = 11;

    // 21-34: животные (S3.5: шесть прежних 21-26 + восемь «остальных мирных» 1.21.1 для S75: 27-34)
    // S75.1: коды 27-34 (8 «остальных мирных» из checks/infected_zombie), 21-40 допустимы в idsInRange
    public static final int COW = 21;
    public static final int PIG = 22;
    public static final int SHEEP = 23;
    public static final int CHICKEN = 24;
    public static final int HORSE = 25;
    public static final int RABBIT = 26;
    public static final int BEE = 27;
    public static final int DOLPHIN = 28;
    public static final int FOX = 29;
    public static final int GOAT = 30;
    public static final int LLAMA = 31;
    public static final int PANDA = 32;
    public static final int POLAR_BEAR = 33;
    public static final int WOLF = 34;

    private static final Map<ResourceLocation, Integer> CODES = Map.ofEntries(
            Map.entry(ResourceLocation.withDefaultNamespace("zombie"), ZOMBIE),
            Map.entry(ResourceLocation.withDefaultNamespace("skeleton"), SKELETON),
            Map.entry(ResourceLocation.withDefaultNamespace("creeper"), CREEPER),
            Map.entry(ResourceLocation.withDefaultNamespace("spider"), SPIDER),
            Map.entry(ResourceLocation.withDefaultNamespace("enderman"), ENDERMAN),
            Map.entry(ResourceLocation.withDefaultNamespace("witch"), WITCH),
            Map.entry(ResourceLocation.withDefaultNamespace("drowned"), DROWNED),
            Map.entry(ResourceLocation.withDefaultNamespace("husk"), HUSK),
            Map.entry(ResourceLocation.withDefaultNamespace("stray"), STRAY),
            Map.entry(ResourceLocation.withDefaultNamespace("cave_spider"), CAVE_SPIDER),
            Map.entry(ResourceLocation.withDefaultNamespace("villager"), VILLAGER),
            Map.entry(ResourceLocation.withDefaultNamespace("cow"), COW),
            Map.entry(ResourceLocation.withDefaultNamespace("pig"), PIG),
            Map.entry(ResourceLocation.withDefaultNamespace("sheep"), SHEEP),
            Map.entry(ResourceLocation.withDefaultNamespace("chicken"), CHICKEN),
            Map.entry(ResourceLocation.withDefaultNamespace("horse"), HORSE),
            Map.entry(ResourceLocation.withDefaultNamespace("rabbit"), RABBIT),
            Map.entry(ResourceLocation.withDefaultNamespace("bee"), BEE),
            Map.entry(ResourceLocation.withDefaultNamespace("dolphin"), DOLPHIN),
            Map.entry(ResourceLocation.withDefaultNamespace("fox"), FOX),
            Map.entry(ResourceLocation.withDefaultNamespace("goat"), GOAT),
            Map.entry(ResourceLocation.withDefaultNamespace("llama"), LLAMA),
            Map.entry(ResourceLocation.withDefaultNamespace("panda"), PANDA),
            Map.entry(ResourceLocation.withDefaultNamespace("polar_bear"), POLAR_BEAR),
            Map.entry(ResourceLocation.withDefaultNamespace("wolf"), WOLF));

    private MobOrigins() {
    }

    /**
     * Код origin для типа сущности; 0, если типу не назначен код.
     */
    public static int codeFor(EntityType<?> type) {
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return key == null ? 0 : CODES.getOrDefault(key, 0);
    }

    /**
     * S23.2: код origin по ванильному идентификатору (путь ресурса);
     * 0 — идентификатор не входит в реестр.
     */
    public static int codeForId(String path) {
        return CODES.getOrDefault(ResourceLocation.withDefaultNamespace(path), 0);
    }

    /**
     * S23.1: идентификаторы origin с кодами в диапазоне [minCode, maxCode],
     * отсортированные по коду (порядок вкладки). Клиент знает этот класс:
     * константы в коде, синхронизация не нужна.
     */
    public static java.util.List<String> idsInRange(int minCode, int maxCode) {
        return CODES.entrySet().stream()
                .map(e -> Map.entry(e.getKey().getPath(), e.getValue()))
                .filter(e -> e.getValue() >= minCode && e.getValue() <= maxCode)
                .sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * 1.3.1 (S39.1): идентификатор носителя по коду — обратное отображение
     * {@link #CODES}; null — код неизвестен (0, 12-20, 27-30).
     */
    public static String idFor(int code) {
        for (var entry : CODES.entrySet()) {
            if (entry.getValue() == code) {
                return entry.getKey().getPath();
            }
        }
        return null;
    }

    /**
     * 1.3.1 (S39.1): тип сущности носителя по коду; null — код неизвестен
     * или тип не зарегистрирован.
     */
    public static EntityType<?> typeFor(int code) {
        String id = idFor(code);
        if (id == null) {
            return null;
        }
        return BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.withDefaultNamespace(id));
    }
}
