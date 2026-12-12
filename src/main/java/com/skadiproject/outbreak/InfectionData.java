package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * S4.1: данные заражения игрока.
 *
 * <p>Хранится как Data Attachment на игроке ({@link Outbreak#INFECTION_DATA}),
 * поэтому автоматически сохраняется в данные игрока и переживает выход из мира.
 *
 * <ul>
 *   <li>стадия заражения (0 — здоров, 1–3 — стадии по PLAN.md раздел 6);</li>
 *   <li>оставшееся время текущей стадии в тиках реального времени сервера
 *       (5 реальных минут на стадию, отсчёт подключается в S4.4);</li>
 *   <li>счётчик пребывания в Нижнем мире в тиках (используется в S4.6);</li>
 *   <li>список активных дебаффов мода (S4.3): какой эффект, какой уровень,
 *       бесконечный или ограниченный по времени.</li>
 * </ul>
 */
public class InfectionData implements INBTSerializable<CompoundTag> {

    /** Максимальная стадия заражения. */
    public static final int MAX_STAGE = 3;

    /** Один активный дебафф мода. */
    public record DebuffEntry(String effectId, int amplifier, int durationTicks, boolean sourceTagged) {
        public DebuffEntry(String effectId, int amplifier, int durationTicks) {
            this(effectId, amplifier, durationTicks, false);
        }
        /** Длительность «постоянного» эффекта (до излечения). */
        public static final int PERMANENT = -1;

        public static DebuffEntry permanent(String effectId, int amplifier) {
            return new DebuffEntry(effectId, amplifier, PERMANENT);
        }

        public boolean isPermanent() {
            return durationTicks == PERMANENT;
        }
    }

    /** Стадия заражения: 0 — здоров. */
    private int stage;
    /** Оставшееся время текущей стадии, тики реального серверного времени. */
    private int stageTicksLeft;
    /** Счётчик пребывания в Нижнем мире, тики. */
    private int netherTicks;
    /** Активные дебаффы, наложенные модом. */
    private final List<DebuffEntry> debuffs = new ArrayList<>();

    public InfectionData() {
    }

    // --- Доступ -----------------------------------------------------------

    /** Данные заражения конкретного игрока. */
    public static InfectionData get(Player player) {
        return player.getData(Outbreak.INFECTION_DATA);
    }

    /** Заражён ли игрок (стадия 1–3). */
    public boolean isInfected() {
        return stage > 0;
    }

    public int getStage() {
        return stage;
    }

    /** Установить стадию (0 — вылечить полностью). */
    public void setStage(int value) {
        this.stage = Math.max(0, Math.min(MAX_STAGE, value));
    }

    /** Остаток времени текущей стадии в тиках. */
    public int getStageTicksLeft() {
        return stageTicksLeft;
    }

    public void setStageTicksLeft(int ticks) {
        this.stageTicksLeft = Math.max(0, ticks);
    }

    /** Счётчик пребывания в Нижнем мире, тики. */
    public int getNetherTicks() {
        return netherTicks;
    }

    public void addNetherTicks(int ticks) {
        if (ticks > 0) {
            this.netherTicks += ticks;
        }
    }

    public void resetNetherTicks() {
        this.netherTicks = 0;
    }

    /** Счётчик убывает в Верхнем мире (1:1 с ростом), но не ниже нуля. */
    public void decayNetherTicks(int ticks) {
        if (ticks > 0) {
            this.netherTicks = Math.max(0, this.netherTicks - ticks);
        }
    }

    // --- Дебаффы ----------------------------------------------------------

    /** Активные дебаффы мода (только чтение). */
    public List<DebuffEntry> getDebuffs() {
        return List.copyOf(debuffs);
    }

    /** Добавить/обновить дебафф (повторное наложение того же эффекта перезаписывает уровень). */
    public void addDebuff(DebuffEntry entry) {
        debuffs.removeIf(d -> d.effectId().equals(entry.effectId()));
        debuffs.add(entry);
    }

    /** Убрать один дебафф по id эффекта. */
    public void removeDebuff(String effectId) {
        debuffs.removeIf(d -> d.effectId().equals(effectId));
    }

    /** Снять все дебаффы мода. */
    public void clearDebuffs() {
        debuffs.clear();
    }

    /** Полностью вылечить: стадия 0, таймеры сброшены, дебаффов нет. */
    public void clearAll() {
        setStage(0);
        stageTicksLeft = 0;
        netherTicks = 0;
        clearDebuffs();
    }

    // --- Сериализация -----------------------------------------------------

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Stage", stage);
        tag.putInt("StageTicksLeft", stageTicksLeft);
        tag.putInt("NetherTicks", netherTicks);
        ListTag list = new ListTag();
        for (DebuffEntry d : debuffs) {
            CompoundTag e = new CompoundTag();
            e.putString("Effect", d.effectId());
            e.putInt("Amplifier", d.amplifier());
            e.putInt("Duration", d.durationTicks());
            e.putBoolean("SourceTagged", d.sourceTagged());
            list.add(e);
        }
        tag.put("Debuffs", list);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        stage = Math.max(0, Math.min(MAX_STAGE, tag.getInt("Stage")));
        stageTicksLeft = Math.max(0, tag.getInt("StageTicksLeft"));
        netherTicks = Math.max(0, tag.getInt("NetherTicks"));
        debuffs.clear();
        ListTag list = tag.getList("Debuffs", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            debuffs.add(new DebuffEntry(e.getString("Effect"), e.getInt("Amplifier"), e.getInt("Duration"),
                    e.getBoolean("SourceTagged")));
        }
    }
}
