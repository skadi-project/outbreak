package com.skadiproject.outbreak;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * S5.4: эффекты предметов лечения (PLAN.md раздел 8).
 *
 * <p>Дебаффы мода снимаются и из записи в {@link InfectionData}, и из
 * ванильных эффектов игрока — по тем же правилам, что и /outbreak cure:
 * <ul>
 *   <li>бинт — один лёгкий дебафф (любой, кроме Иссушения) + Иссушение всегда;</li>
 *   <li>таблетки — ровно Тошнота, Голод, Слепота;</li>
 *   <li>аптечка — все дебаффы и немного здоровья (конфиг).</li>
 * </ul>
 *
 * <p>«Лёгкий» дебафф — всё из таблицы волн PLAN.md раздел 7, кроме Иссушения:
 * Слабость, Замедление, Тошнота, Усталость, Голод, Слепота. Иссушение
 * («кровотечение») бинтом снимается всегда вместе с лёгким.
 *
 * <p>Работает с любым {@link LivingEntity}: эффекты и снятие эффектов —
 * общая серверная логика существ. Заражение есть только у игроков, для
 * других существ записи дебаффов просто нет.
 */
public final class MedicalItemEffects {

    private MedicalItemEffects() {
    }

    /** Иссушение — «кровотечение», снимается бинтом всегда. */
    public static final String WITHER = "minecraft:wither";

    /** Лёгкие дебаффы (снимаются бинтом по одному). */
    private static final List<String> LIGHT_DEBUFFS = List.of(
            "minecraft:weakness", "minecraft:slowness", "minecraft:nausea",
            "minecraft:mining_fatigue", "minecraft:hunger", "minecraft:blindness");

    /** Таблетки: ровно этот набор. */
    private static final List<String> PILLS_SET = List.of(
            "minecraft:nausea", "minecraft:hunger", "minecraft:blindness");

    /**
     * Результат применения: сколько каких дебаффов снято.
     * 1.4.0 (S46.3): добавлен компонент {@code bleedingStopped} (бинт/аптечка
     * останавливают кровотечение торса). Старый трёхаргументный конструктор
     * сохранён для совместимости.
     */
    public record Result(int debuffsRemoved, boolean witherRemoved, float healed, boolean bleedingStopped) {
        public Result(int debuffsRemoved, boolean witherRemoved, float healed) {
            this(debuffsRemoved, witherRemoved, healed, false);
        }
    }

    /** Бинт: один лёгкий дебафф (первый из записанных) и Иссушение; останавливает кровотечение торса (1.4.0). */
    public static Result applyBandage(LivingEntity entity) {
        InfectionData data = dataOf(entity);
        String light = data.getDebuffs().stream()
                .map(InfectionData.DebuffEntry::effectId)
                .filter(LIGHT_DEBUFFS::contains)
                .findFirst()
                .orElse(null);
        boolean wither = data.getDebuffs().stream()
                .anyMatch(d -> d.effectId().equals(WITHER));

        int removed = 0;
        if (light != null) {
            removed += removeDebuff(entity, data, light);
        }
        if (wither) {
            removed += removeDebuff(entity, data, WITHER);
        }
        // 1.4.0 (S46.3, PLAN 4.2): расширение — остановка кровотечения
        boolean bleedingStopped = LimbsMedicalEffects.bandageStopBleeding(entity);
        return new Result(removed, wither, 0.0F, bleedingStopped);
    }

    /** Таблетки: снимают ровно Тошноту, Голод, Слепоту. */
    public static Result applyPills(LivingEntity entity) {
        InfectionData data = dataOf(entity);
        int removed = 0;
        for (String id : PILLS_SET) {
            removed += removeDebuff(entity, data, id);
        }
        return new Result(removed, false, 0.0F);
    }

    /** Аптечка: все дебаффы, немного здоровья (конфиг) и все части на 50% максимума (1.4.0). */
    public static Result applyMedkit(LivingEntity entity) {
        InfectionData data = dataOf(entity);
        int removed = removeAllDebuffEffects(entity, data);
        // 1.4.0 (S46.3, PLAN 4.3): расширение — восстановление частей
        boolean wasBleeding = entity instanceof net.minecraft.world.entity.player.Player player
                && LimbData.get(player).isBleeding();
        LimbsMedicalEffects.medkitHealLimbs(entity);
        float heal = Config.MEDKIT_HEAL_AMOUNT.get().floatValue();
        if (heal > 0) {
            entity.heal(heal);
        }
        return new Result(removed, false, heal, wasBleeding);
    }

    /** Данные заражения игрока; у других существ — заглушка без записей. */
    private static InfectionData dataOf(LivingEntity entity) {
        if (entity instanceof Player player) {
            return InfectionData.get(player);
        }
        return new InfectionData();
    }

    /** Full cure shared by the antidote, serum and administrative command. */
    public static void clearInfection(Player player) {
        InfectionData data = InfectionData.get(player);
        removeAllDebuffEffects(player, data);
        data.clearAll();
    }

    private static int removeAllDebuffEffects(LivingEntity entity, InfectionData data) {
        var debuffs = data.getDebuffs();
        for (var entry : debuffs) {
            removeDebuff(entity, entry);
        }
        data.clearDebuffs();
        return debuffs.size();
    }

    /** Снимает один дебафф из данных и из ванильных эффектов. 1 — снят, 0 — не было. */
    private static int removeDebuff(LivingEntity entity, InfectionData data, String effectId) {
        for (var entry : data.getDebuffs()) {
            if (entry.effectId().equals(effectId)) {
                removeDebuff(entity, entry);
                data.removeDebuff(effectId);
                return 1;
            }
        }
        return 0;
    }

    private static void removeDebuff(LivingEntity entity, InfectionData.DebuffEntry entry) {
        ResourceLocation id = ResourceLocation.tryParse(entry.effectId());
        if (id == null) {
            if (WarnOnce.first("bad-debuff-id:" + entry.effectId())) {
                Outbreak.LOGGER.warn("[Outbreak] Unknown/invalid debuff effect id: {}", entry.effectId());
            }
            return;
        }
        MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(id);
        if (effect != null) {
            var active = entity.getEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect));
            if (active != null) {
                WaveDebuffEffects.remove(entity, active, entry);
            }
        }
    }
}
