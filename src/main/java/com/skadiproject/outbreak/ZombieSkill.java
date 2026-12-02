package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

/**
 * Реестр умений зомби по волнам (S7.1, PLAN.md раздел 4):
 * с каждой волной набор умений растёт. Пороговые волны — в конфиге
 * (правило 4: все пороги выносятся в конфиг).
 *
 * <table>
 * <tr><th>Умение</th><th>Волна (по умолчанию)</th><th>Реальная цель (Goal)</th></tr>
 * <tr><td>DOORS</td><td>2</td><td>открывают двери (S7.2)</td></tr>
 * <tr><td>JUMP</td><td>3</td><td>прыжок через препятствие в 1 блок (S7.2)</td></tr>
 * <tr><td>BREAK_BLOCKS</td><td>4</td><td>ломка блоков (S7.3)</td></tr>
 * <tr><td>BUILD</td><td>5</td><td>строительство (S7.4)</td></tr>
 * <tr><td>CLIMB</td><td>6</td><td>лазание по стенам (S7.5)</td></tr>
 * <tr><td>CROWD</td><td>7</td><td>толпа, обход укреплений (S7.6)</td></tr>
 * <tr><td>STORAGE</td><td>8</td><td>приоритет хранилищ (S7.7)</td></tr>
 * </table>
 */
public enum ZombieSkill {
    /** Волна 2: зомби открывают двери. */
    DOORS(2),
    /** Волна 3: прыгают через препятствие в 1 блок. */
    JUMP(3),
    /** Волна 4: ломают блоки (уровень прочности 1). */
    BREAK_BLOCKS(4),
    /** Волна 5: ставят блоки (ступеньки, мосты). */
    BUILD(5),
    /** Волна 6: лазают по стенам (поведение паука). */
    CLIMB(6),
    /** Волна 7: сбиваются в толпы, обходят укрепления. */
    CROWD(7),
    /** Волна 8: приоритет хранилищ, если игрок далеко. */
    STORAGE(8);

    /** Волна из таблицы PLAN.md 4 — используется, если конфиг недоступен. */
    private final int defaultWave;

    ZombieSkill(int defaultWave) {
        this.defaultWave = defaultWave;
    }

    /**
     * Волна, с которой умение включено (из конфига).
     */
    public int minWave() {
        return switch (this) {
            case DOORS -> Config.SKILL_DOORS_WAVE.get();
            case JUMP -> Config.SKILL_JUMP_WAVE.get();
            case BREAK_BLOCKS -> Config.SKILL_BREAK_WAVE.get();
            case BUILD -> Config.SKILL_BUILD_WAVE.get();
            case CLIMB -> Config.SKILL_CLIMB_WAVE.get();
            case CROWD -> Config.SKILL_CROWD_WAVE.get();
            case STORAGE -> Config.SKILL_STORAGE_WAVE.get();
        };
    }

    public int defaultWave() {
        return this.defaultWave;
    }

    /**
     * Умения, включённые на данной волне, в порядке появления.
     * На волне 1 список пуст, с каждой волной набор растёт.
     */
    public static List<ZombieSkill> enabledAt(int wave) {
        List<ZombieSkill> enabled = new ArrayList<>();
        for (ZombieSkill skill : values()) {
            if (wave >= skill.minWave()) {
                enabled.add(skill);
            }
        }
        return enabled;
    }
}
