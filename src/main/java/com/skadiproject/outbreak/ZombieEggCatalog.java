package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

/**
 * S23.1: каталог зомби для яиц призыва — единый источник списка яиц
 * (правило 20 AGENT_PLAN 1.2, TAB_SPEC.md раздел 8).
 *
 * <p>Виды и боссы заданы списком идентификаторов в коде (решение по PLAN 5:
 * «константа в коде с тестом на совпадение с данными») — данные вида
 * ({@code data/outbreak/zombie_variants/}) загружаются только на сервере и
 * недоступны клиенту при построении вкладки. GameTest
 * {@code ZombieEggGameTest.catalogMatchesData} сверяет списки с данными:
 * при добавлении JSON-вида без обновления каталога тест падает.
 * Носители берутся из {@link MobOrigins} (константы в коде, доступны на клиенте).
 *
 * <p>Новый вид или носитель получает яйцо автоматически: носители — сразу из
 * реестра origin, вид — после добавления идентификатора в список (тест
 * напомнит, сверив каталог с данными).
 */
public final class ZombieEggCatalog {

    /** Часть каталога: базовый зомби, вид, босс или носитель. */
    public enum Kind { BASE, VARIANT, BOSS, CARRIER_HOSTILE, CARRIER_ANIMAL }

    /** Одна запись каталога: идентификатор вида или носителя. */
    public record Entry(String id, Kind kind) {
    }

    /**
     * Носители без собственного яйца: origin {@code zombie} — зомби от зомби
     * это и есть базовый заражённый зомби, его яйцо — базовое (дубль убран
     * по команде человека, решение 25). Код origin в {@link MobOrigins}
     * остаётся: он нужен замене мобов.
     */
    private static final java.util.Set<String> CARRIERS_WITHOUT_EGG = java.util.Set.of("zombie");

    /** Виды (weight &gt; 0), порядок вкладки: по волне, при равенстве — по id. */
    public static final List<String> VARIANTS = List.of(
            "brute", "runner",           // волна 3
            "digger", "spitter",         // волна 4
            "foreman", "screamer",       // волна 5
            "climber", "tracker",        // волна 6
            "bomber", "phantom",         // волна 7
            "armadillo", "toxic",        // волна 8
            "mutant", "queen");          // волна 9

    /** Боссы (weight = 0), порядок вкладки: по волне, при равенстве — по id. */
    public static final List<String> BOSSES = List.of(
            "colossus", "executioner", "hive_queen", "necromancer", "patient_zero");

    private ZombieEggCatalog() {
    }

    /** Носители — враждебные (коды origin 1–10, без дубля базового зомби), по коду. */
    public static List<String> carriersHostile() {
        return MobOrigins.idsInRange(1, 10).stream()
                .filter(id -> !CARRIERS_WITHOUT_EGG.contains(id))
                .toList();
    }

    /** Носители — животные (коды origin 21–34: 6 прежних + 8 «остальных мирных» S75.1), по коду. */
    public static List<String> carriersAnimal() {
        return MobOrigins.idsInRange(21, 34);
    }

    /** Все записи каталога в порядке вкладки: базовый, виды, боссы, носители. */
    public static List<Entry> all() {
        List<Entry> entries = new ArrayList<>();
        entries.add(new Entry(ZombieVariants.BASE_ID, Kind.BASE));
        for (String id : VARIANTS) {
            entries.add(new Entry(id, Kind.VARIANT));
        }
        for (String id : BOSSES) {
            entries.add(new Entry(id, Kind.BOSS));
        }
        for (String id : carriersHostile()) {
            entries.add(new Entry(id, Kind.CARRIER_HOSTILE));
        }
        for (String id : carriersAnimal()) {
            entries.add(new Entry(id, Kind.CARRIER_ANIMAL));
        }
        return entries;
    }

    /**
     * Содержимое компонента для записи каталога: вид — в {@code variant},
     * носитель — в {@code origin}, базовый — оба пусты.
     */
    public static ZombieSpawn spawnFor(Entry entry) {
        return switch (entry.kind()) {
            case BASE -> ZombieSpawn.BASE;
            case VARIANT, BOSS -> ZombieSpawn.forVariant(entry.id());
            case CARRIER_HOSTILE, CARRIER_ANIMAL -> ZombieSpawn.forOrigin(entry.id());
        };
    }
}
