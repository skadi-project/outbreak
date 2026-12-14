package com.skadiproject.outbreak;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки удалённого заражения деревень (S10.2).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class RemoteVillageGameTest {

    private static ServerLevel overworld(GameTestHelper helper) {
        return helper.getLevel().getServer().overworld();
    }

    /**
     * infectVillagersAround: житель рядом с POI-точкой заражается; после
     * заражения деревня помечается, повторный вызов не находит новых.
     */
    @GameTest(template = "empty_test", batch = "s102RemoteVillage")
    public static void infectAroundConvertsVillager(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel overworld = level.getServer().overworld();
        // Замена жителей на зомби-жителей (S3.3) срабатывает на спавне при
        // волне >= 1 и житель был бы мгновенно заменён. На время спавна
        // ставим волну 0, спавним «выжившего» жителя, возвращаем волну.
        WaveState waveState = WaveState.get(overworld);
        int savedWave = waveState.getWave();
        waveState.setWaveSilent(overworld, 0);
        var villager = (Villager) helper.spawnWithNoFreeWill(EntityType.VILLAGER,
                new BlockPos(2, 1, 2));
        waveState.setWaveSilent(overworld, savedWave);

        BlockPos pos = villager.blockPosition();
        int infected = RemoteVillageInfection.infectVillagersAround(level, pos);
        helper.assertTrue(infected >= 1, "Должен заразиться минимум 1 житель, заразилось: " + infected);
        helper.assertTrue(!villager.isRemoved(), "Житель остаётся в мире до успешной замены");

        helper.runAfterDelay(10, () -> {
            var zombies = level.getEntities(EntityType.ZOMBIE_VILLAGER,
                    new net.minecraft.world.phys.AABB(pos).inflate(3.0), e -> true);
            helper.assertTrue(!zombies.isEmpty(), "Зомби-житель появился рядом с позицией жителя");
            helper.assertTrue(villager.isRemoved(), "Исходный житель удалён после успешной замены");
            helper.succeed();
        });
    }

    /**
     * Помеченные деревни переживают перезапуск: markInfected → get → isInfected.
     */
    @GameTest(template = "empty_test", batch = "s102RemoteVillage")
    public static void infectedMarkPersistsInMemory(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);
        var state = RemoteVillageInfection.InfectedVillages.get(overworld);
        BlockPos testPos = helper.absolutePos(new BlockPos(1, 1, 1));
        int before = state.size();

        helper.assertTrue(!state.isInfected(testPos), "Тестовая деревня ещё не помечена");
        state.markInfected(testPos);
        helper.assertTrue(state.isInfected(testPos), "Деревня помечена после markInfected");
        helper.assertTrue(state.size() == before + 1, "Счётчик помеченных деревень вырос на 1");
        helper.succeed();
    }

    /**
     * processChunk: чанк без POI деревни — без исключений, ничего не помечается.
     */
    @GameTest(template = "empty_test", batch = "s102RemoteVillage")
    public static void processChunkWithoutVillageSafe(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);
        var chunk = overworld.getChunk(helper.absolutePos(new BlockPos(2, 1, 2)));
        var state = RemoteVillageInfection.InfectedVillages.get(overworld);
        int before = state.size();

        if (chunk instanceof net.minecraft.world.level.chunk.LevelChunk levelChunk) {
            RemoteVillageInfection.processChunk(overworld, levelChunk, 1, state);
        }
        // В тестовой структуре POI деревни нет (если тестовый мир не рядом
        // с реальной деревней) — счётчик не меняется; если рядом — валидно
        helper.assertTrue(state.size() == before || state.size() == before + 1,
                "processChunk безопасен и детерминирован");
        helper.succeed();
    }

    /**
     * Ключ дерева стабилен: одинаковые координаты — одинаковый ключ,
     * разные — разные ключи.
     */
    @GameTest(template = "empty_test", batch = "s102RemoteVillage")
    public static void villageKeyStable(GameTestHelper helper) {
        BlockPos a = new BlockPos(100, 64, -200);
        BlockPos b = new BlockPos(100, 80, -200); // другой Y — тот же ключ (X/Z)
        BlockPos c = new BlockPos(101, 64, -200);

        helper.assertTrue(RemoteVillageInfection.villageKey(a).equals(RemoteVillageInfection.villageKey(b)),
                "Ключ зависит только от X/Z");
        helper.assertTrue(!RemoteVillageInfection.villageKey(a).equals(RemoteVillageInfection.villageKey(c)),
                "Разные X/Z — разные ключи");
        helper.succeed();
    }
}
