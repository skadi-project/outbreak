package com.skadiproject.outbreak;

import net.minecraft.resources.ResourceLocation;

/**
 * 1.4.0 (S44.1): части тела игрока для механики урона по конечностям.
 *
 * <p>Шесть частей (PLAN.md 1.4.0 раздел 2.1): голова, торс, две руки,
 * две ноги. Порядок {@link #values()} — канонический порядок массива
 * прочностей в {@link LimbData} и пакете синхронизации; не менять.
 *
 * <ul>
 *   <li>прочность каждой части — свой ключ конфига (таблица 0.3:
 *       {@code limb.maxHpHead} 60, {@code limb.maxHpTorso} 60,
 *       {@code limb.maxHpArm} 30, {@code limb.maxHpLeg} 30);</li>
 *   <li>голова при 0 прочности смертельна ({@code limb.headBreakFatal}),
 *       торс включает кровотечение, конечности — только дебаффы;</li>
 *   <li>{@link #id()} — идентификатор атрибут-модификаторов
 *       {@code outbreak:limb_<part>} (правило 14 AGENT_PLAN: снятие
 *       обязательно при восстановлении части, смерти и сбросе).</li>
 * </ul>
 */
public enum Limb {

    HEAD("head"),
    TORSO("torso"),
    ARM_LEFT("arm_left"),
    ARM_RIGHT("arm_right"),
    LEG_LEFT("leg_left"),
    LEG_RIGHT("leg_right");

    /** Число частей — размер массива прочностей в {@link LimbData}. */
    public static final int COUNT = values().length;

    /** Серийное имя части (строка для NBT/команд/ID модификаторов). */
    private final String serialName;

    Limb(String serialName) {
        this.serialName = serialName;
    }

    /** Серийное имя: {@code head}, {@code arm_left}, … (для команд и логов). */
    public String serialName() {
        return serialName;
    }

    /** Идентификатор атрибут-модификатора части: {@code outbreak:limb_head}, … */
    public ResourceLocation id() {
        return ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "limb_" + serialName);
    }

    /** Идентификатор модификатора запрета прыжка (общий для обеих ног). */
    public static ResourceLocation jumpModifierId() {
        return ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "limb_jump");
    }

    /** Максимальная прочность части из конфига (таблица 0.3). */
    public int maxHp() {
        return switch (this) {
            case HEAD -> Config.LIMB_MAX_HP_HEAD.get();
            case TORSO -> Config.LIMB_MAX_HP_TORSO.get();
            case ARM_LEFT, ARM_RIGHT -> Config.LIMB_MAX_HP_ARM.get();
            case LEG_LEFT, LEG_RIGHT -> Config.LIMB_MAX_HP_LEG.get();
        };
    }

    /** Разбор серийного имени (для команды {@code /outbreak limbs hurt}). */
    public static Limb bySerialName(String name) {
        for (Limb limb : values()) {
            if (limb.serialName.equals(name)) {
                return limb;
            }
        }
        return null;
    }
}
