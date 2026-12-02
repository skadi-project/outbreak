package com.skadiproject.outbreak;

import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.server.level.ServerLevel;

/**
 * Управление умениями зомби по волнам (S7.1): при создании сущности и при
 * смене волны применяет набор ИИ-целей, соответствующий текущей волне.
 * Умения ниже волны снимаются (например, при `/outbreak wave set 1`
 * зомби возвращается к «ходьбе и атаке»).
 *
 * <p>Реальные цели: S7.1 подключает открывание дверей (волна 2) — это
 * ванильный механизм {@code setCanBreakDoors} + путь с дверями; остальные
 * умения получают свои цели в S7.2–S7.7 (здесь для них заглушка-маркер,
 * чтобы набор целей был виден в тестах).
 */
public final class ZombieSkillManager {

    /** Волна, при которой умения применялись последний раз (для тестов/отладки). */
    private static final String SKILLS_WAVE_KEY = "outbreak_skills_wave";

    private ZombieSkillManager() {
    }

    /**
     * Применяет к зомби цели умений, включённых на волне. Вызывается при
     * создании сущности и из слушателя смены волны для живых зомби.
     */
    public static void applySkills(InfectedZombie zombie, int wave) {
        if (zombie.level().isClientSide()) {
            return;
        }
        List<ZombieSkill> enabled = ZombieSkill.enabledAt(wave);

        // Волна 2: открывание дверей (S7.2): навигация может прокладывать
        // путь через двери + цель OpenDoorGoal
        zombie.setCanOpenDoors(enabled.contains(ZombieSkill.DOORS));
        // Волна 3: прыжок через препятствие в 1 блок
        zombie.setCanJump(enabled.contains(ZombieSkill.JUMP));
        // Волна 4: ломка блоков (уровни прочности проверяет сама цель)
        zombie.setCanBreakBlocks(enabled.contains(ZombieSkill.BREAK_BLOCKS));
        // Волна 5: строительство — ступеньки и мосты (цель проверяет геометрию)
        zombie.setCanBuild(enabled.contains(ZombieSkill.BUILD));
        // Волна 6: лазание по стенам (поведение паука)
        zombie.setCanClimb(enabled.contains(ZombieSkill.CLIMB));
        // Волна 7: толпы и обход укреплений
        zombie.setCanCrowd(enabled.contains(ZombieSkill.CROWD));
        // Волна 8: приоритет хранилищ, когда игрок далеко
        zombie.setCanRaidStorages(enabled.contains(ZombieSkill.STORAGE));

        // Волна запоминается в persistent data — для отладки и тестов
        zombie.getPersistentData().putInt(SKILLS_WAVE_KEY, wave);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.debug("[Outbreak] Skills for zombie {} at wave {}: {}",
                    zombie.getId(), wave, enabled);
        }
    }

    /**
     * Волна, при которой умения применялись последний раз (0 — никогда).
     */
    public static int appliedWave(InfectedZombie zombie) {
        return zombie.getPersistentData().getInt(SKILLS_WAVE_KEY);
    }

    /**
     * Слушатель смены волны: обновляет умения всем живым зомби мира.
     * Поиск ограничен загруженными сущностями (правило 6): волна меняется
     * редко, а незагруженные зомби получат умения на первом тике.
     */
    public static void onWaveStart(ServerLevel level, int wave) {
        for (InfectedZombie zombie : level.getEntitiesOfClass(InfectedZombie.class,
                new net.minecraft.world.phys.AABB(
                        level.getWorldBorder().getMinX() - 16, level.getMinBuildHeight(), level.getWorldBorder().getMinZ() - 16,
                        level.getWorldBorder().getMaxX() + 16, level.getMaxBuildHeight(), level.getWorldBorder().getMaxZ() + 16))) {
            applySkills(zombie, wave);
        }
    }
}
