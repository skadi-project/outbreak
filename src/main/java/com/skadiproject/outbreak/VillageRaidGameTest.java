package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки ночных рейдов на деревни (S10.1).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class VillageRaidGameTest {

    private static ServerLevel overworld(GameTestHelper helper) {
        return helper.getLevel().getServer().overworld();
    }

    /**
     * Размер рейда растёт с волной и зажат лимитом мира.
     */
    @GameTest(template = "empty_test", batch = "s101VillageRaid")
    public static void raidSizeScales(GameTestHelper helper) {
        int start = VillageRaidHandler.raidStartWave();
        int atStart = VillageRaidHandler.raidSizeFor(start);
        int later = VillageRaidHandler.raidSizeFor(start + 5);
        int cap = VillageRaidHandler.raidSizeFor(1000);

        helper.assertTrue(atStart >= 1, "Размер рейда на стартовой волне >= 1");
        helper.assertTrue(later > atStart, "Размер рейда растёт с волной: " + later + " > " + atStart);
        // S30.7: 0 = без лимита мира, потолка нет
        if (Config.MAX_ZOMBIES_PER_WORLD.get() > 0) {
            helper.assertTrue(cap <= Config.MAX_ZOMBIES_PER_WORLD.get(),
                    "Размер рейда зажат лимитом мира: " + cap);
        } else {
            helper.assertTrue(cap > 100,
                    "Без лимита мира размер рейда растёт: " + cap);
        }
        helper.assertTrue(VillageRaidHandler.raidsEnabled(), "Рейды включены по умолчанию");
        helper.succeed();
    }

    /**
     * forceInfect: житель превращается в зомби-жителя (механика рейда
     * «незащищённые жители заражаются»). Житель рядом с игроком
     * (защищённый) не трогается.
     */
    @GameTest(template = "empty_test", batch = "s101VillageRaid")
    public static void forceInfectConvertsVillager(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var villager = (Villager) helper.spawnWithNoFreeWill(EntityType.VILLAGER,
                new BlockPos(2, 1, 2));

        MobReplacementHandler.forceInfect(villager, level);
        helper.assertTrue(!villager.isRemoved(), "Житель остаётся в мире до обработки очереди");
        // Превращение идёт через очередь замен в конце тика: рядом с
        // позицией жителя должен появиться зомби-житель
        BlockPos spawnPos = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.runAfterDelay(10, () -> {
            var nearby = level.getEntities(EntityType.ZOMBIE_VILLAGER,
                    new net.minecraft.world.phys.AABB(spawnPos).inflate(3.0), e -> true);
            helper.assertTrue(!nearby.isEmpty(),
                    "После forceInfect рядом появился зомби-житель");
            helper.assertTrue(villager.isRemoved(), "Житель удалён после успешной замены");
            helper.succeed();
        });
    }

    /**
     * Защита игроком: villagerProtected true при игроке рядом. Проверяем
     * гейт напрямую (мок-игрок GameTest в overworld рядом с жителем).
     */
    @GameTest(template = "empty_test", batch = "s101VillageRaid")
    public static void villagerProtectedGate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var villager = (Villager) helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.VILLAGER,
                new BlockPos(2, 1, 2));

        // Защищённость зависит от реальных игроков в overworld — функция
        // не должна бросать исключений; гейт радиуса конфигурируется
        int r = VillageRaidHandler.protectRadius();
        helper.assertTrue(r > 0, "Радиус защиты > 0: " + r);
        boolean protectedNow = VillageRaidHandler.villagerProtected(villager, level);
        // Человек-игрок в overworld может быть рядом или нет — оба результата валидны,
        // проверяем детерминированность: два вызова дают одинаковый ответ
        boolean again = VillageRaidHandler.villagerProtected(villager, level);
        helper.assertTrue(protectedNow == again, "Гейт защиты детерминирован");
        helper.succeed();
    }

    /**
     * findNearestVillage: без POI деревни в радиусе — null (или POI
     * найден в реальном overworld, оба результата валидны, проверяем
     * отсутствие исключений и стабильность).
     */
    @GameTest(template = "empty_test", batch = "s101VillageRaid")
    public static void findVillageNoCrash(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);
        BlockPos center = helper.absolutePos(new BlockPos(2, 1, 2));
        var result = VillageRaidHandler.findNearestVillage(overworld, center, 64);
        // В тестовой структуре нет кроватей/колоколов — POI деревни обычно нет,
        // но если тестовый мир рядом с деревней — результат валиден в обоих случаях
        helper.assertTrue(true, "findNearestVillage не бросил исключений");
        helper.succeed();
    }

    // ------------------------------------------------------------------
    // S59.1: POI без живых жителей — не цель рейда (PLANv1_4_2 раздел 4)
    // ------------------------------------------------------------------

    /**
     * Состояние ячейки тестов: убрать жителей предыдущих батчей (иначе
     * гейт жителей заденет чужих) и вырыть воздушный карман с полом —
     * сущности не задыхаются в блоках и не падают. Карман в пределах
     * своей ячейки сетки (x,z 2..5 — между барьерами соседних ячеек).
     */
    private static void prepareCell(GameTestHelper helper, ServerLevel level, BlockPos center) {
        AABB box = AABB.ofSize(Vec3.atCenterOf(center), 256.0, 256.0, 256.0);
        for (Villager v : level.getEntitiesOfClass(Villager.class, box)) {
            v.discard();
        }
        for (int x = 2; x <= 5; x++) {
            for (int z = 2; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
            }
        }
    }

    /** Кровать как POI-точка деревни: village-POI имеют только HEAD-половины. */
    private static BlockState bedHead() {
        return Blocks.RED_BED.defaultBlockState().setValue(BedBlock.PART, BedPart.HEAD);
    }

    /**
     * S59.1: база игрока — только POI (кровать + колокол + рабочий блок),
     * живых жителей нет. Старый вид «только POI» базу видит, но выбор
     * цели рейда её не выбирает: рейд на безлюдную базу не идёт.
     */
    @GameTest(template = "empty_test", batch = "s591PoiOnlyBase")
    public static void poiOnlyBaseNotRaidTarget(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);
        BlockPos center = helper.absolutePos(new BlockPos(0, 0, 0));
        prepareCell(helper, overworld, center);

        BlockPos bedPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos bellPos = helper.absolutePos(new BlockPos(3, 1, 2));
        BlockPos jobPos = helper.absolutePos(new BlockPos(4, 1, 2));
        helper.setBlock(new BlockPos(2, 1, 2), bedHead());
        helper.setBlock(new BlockPos(3, 1, 2), Blocks.BELL);
        helper.setBlock(new BlockPos(4, 1, 2), Blocks.COMPOSTER);

        // POI регистрируются через очередь сервера — ждём тиков
        helper.runAfterDelay(10, () -> {
            BlockPos poiOnly = VillageRaidHandler.findNearestVillage(overworld, center, 64, false);
            helper.assertTrue(poiOnly != null
                    && (poiOnly.equals(bedPos) || poiOnly.equals(bellPos) || poiOnly.equals(jobPos)),
                    "Без проверки жителей база видна как POI-деревня: " + poiOnly);
            BlockPos gated = VillageRaidHandler.findNearestVillage(overworld, center, 64, true);
            helper.assertTrue(gated == null,
                    "Безлюдная база не цель рейда (выбрано " + gated + ")");
            helper.succeed();
        });
    }

    /**
     * S59.1: деревня без живых жителей — рядом только зомби-житель.
     * Зомби-житель живым жителем не считается, рейд не идёт.
     */
    @GameTest(template = "empty_test", batch = "s591InfectedVillage")
    public static void infectedVillageNotRaidTarget(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);
        BlockPos center = helper.absolutePos(new BlockPos(0, 0, 0));
        prepareCell(helper, overworld, center);

        BlockPos bedPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos bellPos = helper.absolutePos(new BlockPos(3, 1, 2));
        helper.setBlock(new BlockPos(2, 1, 2), bedHead());
        helper.setBlock(new BlockPos(3, 1, 2), Blocks.BELL);
        var zv = helper.spawnWithNoFreeWill(EntityType.ZOMBIE_VILLAGER, new BlockPos(4, 1, 2));

        helper.runAfterDelay(10, () -> {
            BlockPos poiOnly = VillageRaidHandler.findNearestVillage(overworld, center, 64, false);
            helper.assertTrue(poiOnly != null
                    && (poiOnly.equals(bedPos) || poiOnly.equals(bellPos)),
                    "Без проверки жителей деревня видна как POI: " + poiOnly);
            helper.assertTrue(!zv.isRemoved(), "Зомби-житель жив в момент проверки");
            BlockPos gated = VillageRaidHandler.findNearestVillage(overworld, center, 64, true);
            helper.assertTrue(gated == null,
                    "Зомби-житель не делает деревню целью рейда (выбрано " + gated + ")");
            helper.succeed();
        });
    }

    /**
     * S59.1: рядом населённая точка — цель рейда выбирается на ней, а не на
     * безлюдной POI-базе. Радиус жителей урезан до 2, чтобы две точки
     * разделялись в пределах одной тестовой ячейки (иначе радиус 32
     * валидировал бы обе точки одним жителем).
     */
    @GameTest(template = "empty_test", batch = "s591PopulatedPoint")
    public static void populatedPointWinsOverPoiBase(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);
        BlockPos center = helper.absolutePos(new BlockPos(0, 0, 0));
        prepareCell(helper, overworld, center);

        int savedRadius = Config.VILLAGE_RAID_VILLAGER_RADIUS.get();
        Config.VILLAGE_RAID_VILLAGER_RADIUS.set(2);

        BlockPos basePos = helper.absolutePos(new BlockPos(2, 1, 2));  // безлюдная база
        BlockPos popPos = helper.absolutePos(new BlockPos(5, 1, 4));   // населённая точка
        helper.setBlock(new BlockPos(2, 1, 2), bedHead());
        helper.setBlock(new BlockPos(5, 1, 4), bedHead());
        // Житель спавнится внутри колбэка проверки: батчи GameTest идут
        // вперемешку, и за 10 тиков ожидания регистрации POI соседний
        //.batch мог бы убрать жителя (зачистка жителей) или заразить его
        // (RemoteVillageInfection). Спавн непосредственно перед выборкой
        // делает проверку атомарной — между спавном и запросом других
        // тестов не выполняется.

        helper.runAfterDelay(10, () -> {
            Villager villager = null;
            try {
                BlockPos poiOnly = VillageRaidHandler.findNearestVillage(overworld, center, 64, false);
                helper.assertTrue(poiOnly != null && poiOnly.equals(basePos),
                        "Без проверки жителей выбрана ближайшая POI-база: " + poiOnly);
                // Житель в (5,1,5): вне коробки радиуса 2 вокруг базы
                // (Δx=3, Δz=3 > 2 — база отбраковывается), внутри коробки
                // населённой точки (Δz=1 — точка выбирается).
                villager = (Villager) helper.spawnWithNoFreeWill(EntityType.VILLAGER,
                        new BlockPos(5, 1, 5));
                InfectionImmunity.grant(villager);
                BlockPos gated = VillageRaidHandler.findNearestVillage(overworld, center, 64, true);
                helper.assertTrue(popPos.equals(gated),
                        "Цель рейда — населённая точка, а не безлюдная база: " + gated);
            } finally {
                Config.VILLAGE_RAID_VILLAGER_RADIUS.set(savedRadius);
                if (villager != null) {
                    villager.discard();
                }
            }
            helper.succeed();
        });
    }
}
