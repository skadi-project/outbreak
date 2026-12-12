package com.skadiproject.outbreak;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * 1.4.0 (S44.1): прочность частей тела игрока.
 *
 * <p>Хранится как Data Attachment на игроке ({@link Outbreak#LIMB_DATA}),
 * автоматически сериализуется и переживает перезапуск мира. Отсутствие
 * вложения у старых игроков (миры 1.0–1.3.1) = все части здоровы —
 * конструктор читает максимумы из конфига.
 *
 * <ul>
 *   <li>{@code hp} — прочности в порядке {@link Limb#values()};</li>
 *   <li>{@code bleeding} — кровотечение сломанного торса (S45.4);</li>
 *   <li>{@code headWarned} — флаг однократного предупреждения о
 *       тяжело раненой голове (PLAN.md 1.4.0 раздел 2.6).</li>
 * </ul>
 *
 * <p>Урон пишет {@link #damage(Limb, float)} с капом на 0 и переливом
 * сломанной части в торс (SPEC 1.3); смерть от сломанной головы —
 * ответственность обработчика урона ({@code LimbDamageHandler}, S44.3),
 * этот класс только возвращает факт обнуления.
 */
public class LimbData implements INBTSerializable<CompoundTag> {

    /** Порог «тяжело ранена» (доля от максимума) — предупреждение головы и красный HUD. */
    public static final double CRITICAL_FRACTION = 0.25;

    private final int[] hp = new int[Limb.COUNT];
    /** Кровотечение сломанного торса. */
    private boolean bleeding;
    /** Предупреждение о тяжело раненой голове уже отправлено (однократность). */
    private boolean headWarned;
    /**
     * Дробный остаток естественной регенерации (S46.4): конфиг даёт
     * нецелые HP за пересчёт (2/мин ≈ 0.33 за 10 тиков) — копим и
     * применяем целыми. Не сериализуется: сбрасывается перезапуском.
     */
    private final double[] regenCarry = new double[Limb.COUNT];

    public LimbData() {
        restoreFull();
    }

    /** Заполняет все части до максимума из конфига и сбрасывает флаги. */
    public void restoreFull() {
        for (Limb limb : Limb.values()) {
            hp[limb.ordinal()] = limb.maxHp();
        }
        bleeding = false;
        headWarned = false;
    }

    /** Прочность части. */
    public int hp(Limb limb) {
        return hp[limb.ordinal()];
    }

    /** Доля прочности части (0..1) — для HUD и порогов. */
    public double fraction(Limb limb) {
        int max = limb.maxHp();
        return max <= 0 ? 1.0 : (double) hp[limb.ordinal()] / max;
    }

    /** Ранена: прочность ниже порога {@code limb.injuredThreshold}. */
    public boolean isInjured(Limb limb) {
        return fraction(limb) < Config.LIMB_INJURED_THRESHOLD.get();
    }

    /** Тяжело ранена: ниже 25 % (HUD-красный, предупреждение головы). */
    public boolean isCriticallyInjured(Limb limb) {
        return fraction(limb) < CRITICAL_FRACTION;
    }

    /** Сломана: прочность 0. */
    public boolean isBroken(Limb limb) {
        return hp[limb.ordinal()] <= 0;
    }

    /** Есть повреждение хоть одной части — фильтр тик-обработчика (S45.1). */
    public boolean hasAnyDamage() {
        for (Limb limb : Limb.values()) {
            if (hp[limb.ordinal()] < limb.maxHp()) {
                return true;
            }
        }
        return false;
    }

    /** Кровотечение сломанного торса. */
    public boolean isBleeding() {
        return bleeding;
    }

    /** Включить кровотечение (тик-обработчик при сломанном торсе). */
    public void setBleeding(boolean value) {
        bleeding = value;
    }

    /** Остановить кровотечение (бинт, аптечка, сброс). */
    public void stopBleeding() {
        bleeding = false;
    }

    /** Предупреждение о голове уже отправлено. */
    public boolean isHeadWarned() {
        return headWarned;
    }

    /** Отметить предупреждение как отправленное (S44.3). */
    public void setHeadWarned(boolean value) {
        headWarned = value;
    }

    /**
     * Нанести части урон с капом на 0. Перелив не выполняется — его делает
     * вызывающий обработчик (ему нужно решить судьбу головы).
     *
     * @return фактический урон, вошедший в часть (0, если часть уже сломана)
     */
    public int damage(Limb limb, float amount) {
        if (amount <= 0 || isBroken(limb)) {
            return 0;
        }
        int applied = Math.min(Math.round(amount), hp[limb.ordinal()]);
        hp[limb.ordinal()] -= applied;
        // Кровотечение начинается в момент перелома торса (SPEC 2.2) и
        // держится до бинта/аптечки/лечения торса — тик-обработчик его
        // НЕ переустанавливает (fix bandage-bleeding-ignored: остановка
        // бинта больше не затирается через полсекунды)
        if (limb == Limb.TORSO && hp[Limb.TORSO.ordinal()] <= 0) {
            bleeding = true;
        }
        return applied;
    }

    /**
     * Восстановить часть (шину, аптечка, регенерация) с капом на максимум.
     *
     * @return фактическое восстановление
     */
    public int heal(Limb limb, float amount) {
        if (amount <= 0) {
            return 0;
        }
        int max = limb.maxHp();
        int restored = Math.min(Math.round(amount), max - hp[limb.ordinal()]);
        hp[limb.ordinal()] += restored;
        // Голова восстановилась выше 25 % — предупреждение можно показать снова
        if (limb == Limb.HEAD && hp[Limb.HEAD.ordinal()] > max * CRITICAL_FRACTION) {
            headWarned = false;
        }
        // Торс не сломан — кровотечения нет
        if (limb == Limb.TORSO && hp[Limb.TORSO.ordinal()] > 0) {
            bleeding = false;
        }
        return restored;
    }

    /** Установить точное значение прочности (команда {@code limbs hurt/heal}, тесты). */
    public void setHp(Limb limb, int value) {
        hp[limb.ordinal()] = Math.max(0, Math.min(value, limb.maxHp()));
        regenCarry[limb.ordinal()] = 0.0;
    }

    /**
     * Добавить дробную регенерацию с накоплением (S46.4): целая часть
     * сразу в {@code heal}, остаток копится до следующего пересчёта.
     */
    public void addRegen(Limb limb, double amount) {
        if (amount <= 0 || isBroken(limb) || hp[limb.ordinal()] >= limb.maxHp()) {
            return;
        }
        double total = regenCarry[limb.ordinal()] + amount;
        int whole = (int) total;
        regenCarry[limb.ordinal()] = total - whole;
        if (whole > 0) {
            heal(limb, whole);
        }
    }

    /** Данные вложения игрока (создаётся при первом обращении, дефолт — здоров). */
    public static LimbData get(Player player) {
        return player.getData(Outbreak.LIMB_DATA);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        int[] copy = new int[Limb.COUNT];
        int[] maxima = new int[Limb.COUNT];
        for (Limb limb : Limb.values()) {
            int max = limb.maxHp();
            int i = limb.ordinal();
            copy[i] = hp[i] < max ? hp[i] : -1;
            maxima[i] = max;
        }
        tag.putIntArray("Hp", copy);
        tag.putIntArray("MaxHp", maxima);
        if (bleeding) {
            tag.putBoolean("Bleeding", true);
        }
        if (headWarned) {
            tag.putBoolean("HeadWarned", true);
        }
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        if (tag == null) {
            restoreFull();
            return;
        }
        int[] saved = tag.getIntArray("Hp");
        int[] savedMaxima = tag.getIntArray("MaxHp");
        for (Limb limb : Limb.values()) {
            int i = limb.ordinal();
            int value = i < saved.length ? saved[i] : -1;
            int max = limb.maxHp();
            int previousMax = i < savedMaxima.length && savedMaxima[i] > 0
                    ? savedMaxima[i] : legacyMax(limb, max);
            if (value < 0 || value >= previousMax) {
                hp[i] = max;
            } else if (value == 0) {
                hp[i] = 0;
            } else {
                // Keep the damage fraction without turning an intact limb into a fracture.
                hp[i] = Math.max(1, (int) ((long) value * max / previousMax));
            }
        }
        bleeding = tag.getBoolean("Bleeding");
        headWarned = tag.getBoolean("HeadWarned");
        if (!isBroken(Limb.TORSO)) {
            bleeding = false;
        }
    }

    private static int legacyMax(Limb limb, int currentMax) {
        // 1.4.0 did not store maxima. Assume its defaults only when moving to the new defaults.
        return switch (limb) {
            case HEAD, TORSO -> currentMax == 20 ? 60 : currentMax;
            case ARM_LEFT, ARM_RIGHT, LEG_LEFT, LEG_RIGHT -> currentMax == 10 ? 30 : currentMax;
        };
    }
}
