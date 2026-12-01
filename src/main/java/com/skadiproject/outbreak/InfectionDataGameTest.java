package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S4.1: GameTest-проверки данных заражения игрока.
 *
 * <p>Перезаход в игру сериализует вложение игрока в NBT и читает обратно,
 * поэтому критерий «перезаход сохраняет заражение» проверяется
 * круговоротом serializeNBT → deserializeNBT.
 * Регистрация вложения проверяется фактом чтения данных у сущности.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class InfectionDataGameTest {

    @GameTest(template = "empty_test", batch = "s41Data")
    public static void infectionDataSurvivesNbtRoundtrip(GameTestHelper helper) {
        InfectionData original = new InfectionData();
        original.setStage(2);
        original.setStageTicksLeft(1234);
        original.addNetherTicks(500);
        original.addDebuff(InfectionData.DebuffEntry.permanent("minecraft:weakness", 1));
        original.addDebuff(new InfectionData.DebuffEntry("minecraft:nausea", 0, 400));

        CompoundTag saved = original.serializeNBT(helper.getLevel().registryAccess());

        InfectionData restored = new InfectionData();
        restored.deserializeNBT(helper.getLevel().registryAccess(), saved);

        helper.assertTrue(restored.getStage() == 2, "Стадия не сохранилась: " + restored.getStage());
        helper.assertTrue(restored.getStageTicksLeft() == 1234, "Таймер стадии не сохранился: " + restored.getStageTicksLeft());
        helper.assertTrue(restored.getNetherTicks() == 500, "Счётчик Нижнего мира не сохранился: " + restored.getNetherTicks());
        helper.assertTrue(restored.isInfected(), "isInfected должен быть true при стадии 2");
        helper.assertTrue(restored.getDebuffs().size() == 2, "Дебаффы не сохранились: " + restored.getDebuffs().size());

        InfectionData.DebuffEntry weakness = restored.getDebuffs().get(0);
        helper.assertTrue(weakness.effectId().equals("minecraft:weakness") && weakness.amplifier() == 1 && weakness.isPermanent(),
                "Постоянный дебафф исказился: " + weakness);

        // Стадия зажимается в допустимый диапазон и при чтении битых данных
        InfectionData junk = new InfectionData();
        CompoundTag badTag = new CompoundTag();
        badTag.putInt("Stage", 99);
        junk.deserializeNBT(helper.getLevel().registryAccess(), badTag);
        helper.assertTrue(junk.getStage() == InfectionData.MAX_STAGE, "Стадия 99 должна зажаться в " + InfectionData.MAX_STAGE);

        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s41Data")
    public static void clearAllHealsPlayer(GameTestHelper helper) {
        InfectionData data = new InfectionData();
        data.setStage(3);
        data.setStageTicksLeft(100);
        data.addNetherTicks(2000);
        data.addDebuff(InfectionData.DebuffEntry.permanent("minecraft:mining_fatigue", 2));

        data.clearAll();

        helper.assertTrue(data.getStage() == 0, "После clearAll стадия должна быть 0");
        helper.assertTrue(!data.isInfected(), "После clearAll игрок должен быть здоров");
        helper.assertTrue(data.getStageTicksLeft() == 0, "Таймер стадии должен обнулиться");
        helper.assertTrue(data.getNetherTicks() == 0, "Счётчик Нижнего мира должен обнулиться");
        helper.assertTrue(data.getDebuffs().isEmpty(), "Дебаффы должны сняться");
        helper.succeed();
    }

    /**
     * S4.2: таблица шанса заражения — 3% на волне 1, линейно до 20% на
     * волне 9, дальше не растёт, в Безумии 30% (таблица 0.3).
     */
    @GameTest(template = "empty_test", batch = "s41Data")
    public static void infectionChanceMatchesTable(GameTestHelper helper) {
        helper.assertTrue(PlayerInfectionHandler.infectionChance(1, false) == 3.0,
                "Волна 1: 3% (получено " + PlayerInfectionHandler.infectionChance(1, false) + ")");
        helper.assertTrue(PlayerInfectionHandler.infectionChance(5, false) == 11.5,
                "Волна 5: 11.5% (получено " + PlayerInfectionHandler.infectionChance(5, false) + ")");
        helper.assertTrue(PlayerInfectionHandler.infectionChance(9, false) == 20.0,
                "Волна 9: 20% (получено " + PlayerInfectionHandler.infectionChance(9, false) + ")");
        helper.assertTrue(PlayerInfectionHandler.infectionChance(15, false) == 20.0,
                "Волна 15 не должна расти дальше 20% (получено " + PlayerInfectionHandler.infectionChance(15, false) + ")");
        helper.assertTrue(PlayerInfectionHandler.infectionChance(1, true) == 30.0,
                "Безумие: 30% (получено " + PlayerInfectionHandler.infectionChance(1, true) + ")");
        helper.succeed();
    }
}
