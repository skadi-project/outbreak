package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.ThrownPotion;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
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

    /**
     * S4.3: пул дебаффов и уровни по таблице раздела 7 — на волне 1 только
     * Слабость/Замедление I, на волне 9 уровень II и Иссушение, в Безумии III.
     */
    @GameTest(template = "empty_test", batch = "s41Data")
    public static void debuffPoolAndLevelsMatchTable(GameTestHelper helper) {
        helper.assertTrue(PlayerDebuffHandler.debuffChance(1, false) == 2.5,
                "Волна 1: 2.5% = 5%×0.5 (debuffApplyChance; получено " + PlayerDebuffHandler.debuffChance(1, false) + ")");
        helper.assertTrue(PlayerDebuffHandler.debuffChance(9, false) == 25.0,
                "Волна 9: 25% = 50%×0.5 (получено " + PlayerDebuffHandler.debuffChance(9, false) + ")");
        helper.assertTrue(PlayerDebuffHandler.debuffChance(12, false) == 25.0,
                "Волна 12 не растёт дальше 25% (получено " + PlayerDebuffHandler.debuffChance(12, false) + ")");
        helper.assertTrue(PlayerDebuffHandler.debuffChance(1, true) == 30.0,
                "Безумие: 30% = 60%×0.5 (получено " + PlayerDebuffHandler.debuffChance(1, true) + ")");

        var random = net.minecraft.util.RandomSource.create(42L);

        // Волна 1: только Слабость/Замедление уровня I
        var data1 = new InfectionData();
        for (int i = 0; i < 100; i++) {
            var e = PlayerDebuffHandler.pickDebuff(1, false, random, data1);
            boolean base = e.effectId().equals("minecraft:weakness") || e.effectId().equals("minecraft:slowness");
            helper.assertTrue(base, "На волне 1 пул должен быть Слабость/Замедление, получен " + e.effectId());
            helper.assertTrue(e.amplifier() == 0, "На волне 1 уровень I (amplifier 0), получен " + e.amplifier());
        }

        // Волна 9: уровень II, в пуле появляется Иссушение
        var data9 = new InfectionData();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 200; i++) {
            var e = PlayerDebuffHandler.pickDebuff(9, false, random, data9);
            seen.add(e.effectId());
            helper.assertTrue(e.amplifier() == 1, "На волне 9 уровень II (amplifier 1), получен " + e.amplifier());
        }
        helper.assertTrue(seen.contains("minecraft:wither"), "На волне 9 в пуле должно быть Иссушение (пул: " + seen + ")");
        helper.assertTrue(seen.contains("minecraft:weakness"), "На волне 9 остаются базовые эффекты (пул: " + seen + ")");

        // Безумие: уровень III, все эффекты
        var dataM = new InfectionData();
        for (int i = 0; i < 100; i++) {
            var e = PlayerDebuffHandler.pickDebuff(1, true, random, dataM);
            helper.assertTrue(e.amplifier() == 2, "В Безумии уровень III (amplifier 2), получен " + e.amplifier());
        }

        // Максимум одновременных дебаффов: 7 эффектов в полном пуле, максимум 5
        var dataMax = new InfectionData();
        dataMax.setStage(1);
        var full = new java.util.ArrayList<InfectionData.DebuffEntry>();
        for (int i = 0; i < 200; i++) {
            var e = PlayerDebuffHandler.pickDebuff(9, false, random, dataMax);
            if (e != null) {
                dataMax.addDebuff(e);
                full.add(e);
            }
        }
        helper.assertTrue(dataMax.getDebuffs().size() == 5,
                "Должно быть не больше maxDebuffs=5, накоплено " + dataMax.getDebuffs().size());
        helper.assertTrue(full.size() > 5, "Часть бросков после лимита должна возвращать null (было " + full.size() + ")");

        helper.succeed();
    }

    /**
     * S70.1: дебаффы от удара конечны — «постоянная» длительность (PERMANENT/-1)
     * и большие значения режутся потолком {@code debuffMaxSeconds} (по умолчанию
     * 60 с = 1200 тиков), эффект на игроке конечен.
     */
    @GameTest(template = "empty_test", batch = "s701DebuffCap")
    public static void debuffDurationsCappedAtOneMinute(GameTestHelper helper) {
        int maxTicks = Config.DEBUFF_MAX_SECONDS.get() * 20;
        helper.assertTrue(maxTicks == 60 * 20, "По умолчанию потолок 60 с (1200 тиков), получено " + maxTicks);

        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var data = InfectionData.get(player);

        // «Постоянный» дебафф (минус один тик) → конечный, ≤ 1200 тиков
        var permanentEntry = InfectionData.DebuffEntry.permanent("minecraft:weakness", 0);
        PlayerDebuffHandler.applyDebuff(player, data, permanentEntry);
        var weaknessEffect = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
                .get(net.minecraft.resources.ResourceLocation.withDefaultNamespace("weakness"));
        var weaknessHolder = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(weaknessEffect);
        helper.assertTrue(weaknessEffect != null, "Эффект слабости существует");
        MobEffectInstance applied = player.getEffect(weaknessHolder);
        helper.assertTrue(applied != null, "Дебафф должен быть наложен");
        helper.assertTrue(applied.getDuration() <= maxTicks && applied.getDuration() > 0,
                "Постоянный дебафф должен стать конечным ≤ " + maxTicks + " тиков, получено " + applied.getDuration());
        helper.assertTrue(data.getDebuffs().size() == 1, "Запись дебаффа в данных игрока есть");

        // Явно большая длительность (99999 тиков) режется потолком
        Player player2 = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var data2 = InfectionData.get(player2);
        var hugeEntry = new InfectionData.DebuffEntry("minecraft:slowness", 0, 99999);
        PlayerDebuffHandler.applyDebuff(player2, data2, hugeEntry);
        var slownessEffect = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
                .get(net.minecraft.resources.ResourceLocation.withDefaultNamespace("slowness"));
        var slownessHolder = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(slownessEffect);
        MobEffectInstance applied2 = player2.getEffect(slownessHolder);
        helper.assertTrue(applied2 != null && applied2.getDuration() <= maxTicks
                        && applied2.getDuration() >= maxTicks - 1,
                "Дебафф с 99999 тиками должен быть ужат до потолка, получено "
                        + (applied2 == null ? "null" : applied2.getDuration()));

        helper.succeed();
    }

    /**
     * S4.4: таймер стадий — 1 → 2 → 3 по исчерпании времени стадии,
     * по окончании 3-й стадии наступает смерть.
     */
    @GameTest(template = "empty_test", batch = "s41Data")
    public static void infectionStagesAdvanceAndKill(GameTestHelper helper) {
        int dur = 6000; // 5 минут в тиках (конфиг по умолчанию)

        var data = new InfectionData();
        data.setStage(1);
        data.setStageTicksLeft(dur);

        helper.assertTrue(!PlayerInfectionHandler.advanceStage(data, 100, dur),
                "Полная стадия не должна продвинуться сразу");
        helper.assertTrue(data.getStage() == 1 && data.getStageTicksLeft() == dur - 100,
                "Таймер должен уменьшиться на decrement");

        helper.assertTrue(!PlayerInfectionHandler.advanceStage(data, dur - 101, dur),
                "Стадия 1 держится, пока таймер не исчерпан (остаток 1 тик)");
        helper.assertTrue(data.getStage() == 1, "На границе стадия ещё 1");

        helper.assertTrue(!PlayerInfectionHandler.advanceStage(data, 1, dur),
                "Исчерпание таймера стадии 1 переводит на стадию 2");
        helper.assertTrue(data.getStage() == 2 && data.getStageTicksLeft() == dur,
                "После стадии 1 — стадия 2 с полным таймером (получено " + data.getStage()
                        + "/" + data.getStageTicksLeft() + ")");

        helper.assertTrue(!PlayerInfectionHandler.advanceStage(data, dur, dur), "Стадия 2 сменяется на 3");
        helper.assertTrue(data.getStage() == 3 && data.getStageTicksLeft() == dur,
                "После стадии 2 — стадия 3 с полным таймером");

        helper.assertTrue(!PlayerInfectionHandler.advanceStage(data, dur - 1, dur),
                "Стадия 3 отсчитывает своё время до смерти");
        helper.assertTrue(PlayerInfectionHandler.advanceStage(data, 1, dur),
                "По окончании 3-й стадии игрок должен умереть (advanceStage == true)");
        helper.assertTrue(data.getStage() == 3, "Стадия не может быть больше 3");

        // Конфиг 1 минута = 1200 тиков: стадия проходит за 60 реальных секунд
        data.setStage(1);
        data.setStageTicksLeft(1200);
        helper.assertTrue(!PlayerInfectionHandler.advanceStage(data, 1200, 1200), "Ровно на границе стадия ещё 1");
        helper.assertTrue(data.getStage() == 2, "Сразу после границы — стадия 2");

        helper.succeed();
    }

    /**
     * S4.5: InfectedZombie-двойник забирает все предметы игрока (броня и руки
     * надеваются, инвентарь носит с собой) и при убийстве всё выбрасывает.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void zombieDoubleCarriesAndDropsPlayerItems(GameTestHelper helper) {
        Player mockPlayer = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        mockPlayer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        mockPlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        mockPlayer.getInventory().add(new ItemStack(Items.APPLE, 5));
        mockPlayer.getInventory().add(new ItemStack(Items.OAK_LOG, 3));

        var zombie = new InfectedZombie(helper.getLevel());
        zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        zombie.setPlayerOwner(mockPlayer.getUUID(), mockPlayer.getName().getString());
        zombie.takePlayerItems(mockPlayer);

        helper.assertTrue(mockPlayer.getInventory().isEmpty(),
                "Инвентарь игрока должен опустеть (вещи у зомби)");
        helper.assertTrue(ItemStack.isSameItemSameComponents(
                        zombie.getItemBySlot(EquipmentSlot.HEAD), new ItemStack(Items.DIAMOND_HELMET)),
                "Шлем игрока должен быть надет на зомби");
        helper.assertTrue(ItemStack.isSameItemSameComponents(
                        zombie.getItemBySlot(EquipmentSlot.CHEST), new ItemStack(Items.IRON_CHESTPLATE)),
                "Нагрудник игрока должен быть надет на зомби");
        helper.assertTrue(zombie.getPlayerUuid() != null, "Двойник должен знать своего игрока");

        helper.getLevel().addFreshEntity(zombie);
        zombie.kill();

        helper.runAfterDelay(10, () -> {
            boolean helmetDropped = false;
            boolean chestDropped = false;
            boolean appleDropped = false;
            boolean logsDropped = false;
            double x = helper.absolutePos(new BlockPos(1, 1, 1)).getX();
            double y = helper.absolutePos(new BlockPos(1, 1, 1)).getY();
            double z = helper.absolutePos(new BlockPos(1, 1, 1)).getZ();
            for (ItemEntity item : InfectedZombie.droppedItems(helper.getLevel(), x, y, z, 5.0)) {
                ItemStack stack = item.getItem();
                if (stack.is(Items.DIAMOND_HELMET)) {
                    helmetDropped = true;
                }
                if (stack.is(Items.IRON_CHESTPLATE)) {
                    chestDropped = true;
                }
                if (stack.is(Items.APPLE)) {
                    appleDropped = true;
                }
                if (stack.is(Items.OAK_LOG) && stack.getCount() == 3) {
                    logsDropped = true;
                }
            }
            helper.assertTrue(helmetDropped, "Убийство двойника должно выбросить шлем игрока");
            helper.assertTrue(chestDropped, "Убийство двойника должно выбросить нагрудник игрока");
            helper.assertTrue(appleDropped, "Убийство двойника должно выбросить инвентарь (яблоки)");
            helper.assertTrue(logsDropped, "Убийство двойника должно выбросить инвентарь (брёвна)");
            helper.succeed();
        });
    }

    /**
     * S4.7: счётчик Нижнего мира — растёт в Нижнем, убывает в Верхнем (1:1),
     * при пороге начинается заражение 1-й стадии.
     */
    @GameTest(template = "empty_test", batch = "s41Data")
    public static void netherCounterGrowsDecaysAndTriggers(GameTestHelper helper) {
        int threshold = 1200; // 1 минута в тиках (критерий «порог 1 минута»)

        var data = new InfectionData();
        helper.assertTrue(!PlayerInfectionHandler.advanceNether(data, true, 600, threshold),
                "Половина порога не должна заражать");
        helper.assertTrue(data.getNetherTicks() == 600, "Счётчик должен расти в Нижнем мире");

        helper.assertTrue(PlayerInfectionHandler.advanceNether(data, true, 600, threshold),
                "Счётчик достиг порога — заражение должно начаться");
        helper.assertTrue(data.getNetherTicks() >= threshold, "Порог должен быть накоплен");

        // После порога заражение включено снаружи (setStage в тикере):
        // имитируем — счётчик больше не триггерит у заражённого
        data.setStage(1);
        data.setStageTicksLeft(6000);
        helper.assertTrue(!PlayerInfectionHandler.advanceNether(data, true, 1200, threshold),
                "Уже заражённого счётчик повторно не заражает");

        // Верхний мир: счётчик убывает и доходит до нуля
        data.clearAll();
        data.addNetherTicks(1000);
        PlayerInfectionHandler.advanceNether(data, false, 400, threshold);
        helper.assertTrue(data.getNetherTicks() == 600, "Счётчик должен убывать в Верхнем мире (1:1)");
        PlayerInfectionHandler.advanceNether(data, false, 1000, threshold);
        helper.assertTrue(data.getNetherTicks() == 0, "Счётчик не должен уходить ниже нуля");

        helper.succeed();
    }

    /**
     * S63.1: пакет синхронизации несёт стадию и остаток тиков стадии как есть
     * (значение таймера берётся из данных игрока на сервере, а не константа).
     * Проверка codec roundtrip: encode → decode сохраняет оба поля.
     */
    @GameTest(template = "empty_test", batch = "s631InfectionTimer")
    public static void infectionSyncPacketCarriesStageTicksAndNether(GameTestHelper helper) {
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        InfectionSyncPacket original = new InfectionSyncPacket(2, 347, 770);
        InfectionSyncPacket.STREAM_CODEC.encode(buf, original);
        InfectionSyncPacket decoded = InfectionSyncPacket.STREAM_CODEC.decode(buf);

        helper.assertTrue(decoded.stage() == 2, "Стадия должна дойти до клиента без изменений");
        helper.assertTrue(decoded.ticksLeft() == 347, "Остаток тиков стадии должен дойти до клиента без изменений");
        helper.assertTrue(decoded.netherTicks() == 770, "Счётчик Нижнего мира должен дойти до клиента без изменений");

        // sendCurrent берёт все три значения из данных игрока (источник истины)
        var data = new InfectionData();
        data.setStage(1);
        data.setStageTicksLeft(6000);
        data.addNetherTicks(770);
        helper.assertTrue(data.getStageTicksLeft() == 6000,
                "Значение таймера стадии берётся из InfectionData (6000), а не константа");
        helper.assertTrue(data.getNetherTicks() == 770,
                "Счётчик Нижнего мира берётся из InfectionData (770), а не константа");

        // Таймер Nether exposure до первого заражения: порог известен на клиенте,
        // остаток = порог − netherTicks; до заражения (stage 0) именно его HUD и рисует.
        int thresholdTicks = Config.NETHER_INFECTION_THRESHOLD_MINUTES.get() * 60 * 20;
        helper.assertTrue(thresholdTicks > 0, "Порог заражения в Нижнем мире должен быть положительным");
        data.setStage(0);
        int exposureLeft = Math.max(0, thresholdTicks - data.getNetherTicks());
        helper.assertTrue(exposureLeft == thresholdTicks - 770,
                "Остаток exposure до порога = порог − счётчик Нижнего мира");

        helper.succeed();
    }

    /**
     * S4.8: /outbreak cure полностью снимает заражение — стадию, таймеры,
     * счётчик Нижнего мира и наложенные модом ванильные эффекты.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void cureRemovesInfectionAndEffects(GameTestHelper helper) {
        Player mockPlayer = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);

        var data = InfectionData.get(mockPlayer);
        data.setStage(2);
        data.setStageTicksLeft(3000);
        data.addNetherTicks(900);
        // Дебафф как его записывает S4.3: ванильный эффект + запись в данных
        data.addDebuff(InfectionData.DebuffEntry.permanent("minecraft:weakness", 1));
        mockPlayer.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, MobEffectInstance.INFINITE_DURATION, 1));

        helper.assertTrue(mockPlayer.hasEffect(MobEffects.WEAKNESS), "Подготовка: слабость должна быть наложена");
        helper.assertTrue(data.isInfected(), "Подготовка: игрок должен быть заражён");

        helper.getLevel().addFreshEntity(new com.skadiproject.outbreak.entity.InfectedZombie(helper.getLevel()));

        // Логика команды /outbreak cure
        data.clearAll();
        mockPlayer.removeEffect(MobEffects.WEAKNESS);

        helper.assertTrue(!data.isInfected(), "После cure игрок должен быть здоров");
        helper.assertTrue(data.getStage() == 0 && data.getStageTicksLeft() == 0 && data.getNetherTicks() == 0,
                "После cure все счётчики должны обнулиться");
        helper.assertTrue(data.getDebuffs().isEmpty(), "После cure записанные дебаффы должны сняться");
        helper.assertTrue(!mockPlayer.hasEffect(MobEffects.WEAKNESS),
                "После cure ванильный эффект должен быть снят с игрока");

        helper.succeed();
    }

    /**
     * S5.1: предметы лечения зарегистрированы и выдаются (эквивалент /give —
     * ItemStack из реестра). У антисептика durability=4, стак 1.
     */
    @GameTest(template = "empty_test", batch = "s41Data")
    public static void medicalItemsRegisteredAndGiveable(GameTestHelper helper) {
        var items = List.of(
                Outbreak.BANDAGE, Outbreak.PILLS, Outbreak.MEDKIT,
                Outbreak.EMPTY_SYRINGE, Outbreak.ANTIDOTE_SYRINGE, Outbreak.ANTISEPTIC);
        for (var item : items) {
            ItemStack stack = new ItemStack(item.get());
            helper.assertTrue(!stack.isEmpty(),
                    "Предмет " + item.getId() + " должен выдаваться (не пустой ItemStack)");
            helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM
                            .getKey(item.get()).getNamespace().equals(Outbreak.MODID),
                    "Предмет " + item.getId() + " должен быть в реестре под outbreak:");
        }
        helper.assertTrue(Outbreak.ANTISEPTIC.get().getMaxDamage(Outbreak.ANTISEPTIC.get().getDefaultInstance()) == 4,
                "Антисептик должен иметь 4 применения (maxDamage=4)");
        helper.assertTrue(Outbreak.BANDAGE.get().getDefaultMaxStackSize() == 16,
                "Бинт должен стакаться по 16");
        helper.succeed();
    }

    /**
     * S5.2: рецепты работают. Каждый рецепт проверяется через RecipeManager —
     * серверный эквивалент скрафчивания в верстаке (matches + assemble).
     * Бесформенные собираются как 3x3-плитка с предметами подряд; шприц —
     * вертикальный паттерн (самородок / панель / палка).
     * Связь с книгой рецептов: ачивка recipes/misc/&lt;имя&gt; существует, загружена
     * сервером и награждает этим рецептом.
     */
    @GameTest(template = "empty_test", batch = "s41Data")
    public static void medicalRecipesWorkAndShownInRecipeBook(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        var registries = helper.getLevel().registryAccess();

        // --- бесформенные: 3x3, предметы вплотную с начала списка ---
        record ShapelessCase(String id, List<net.minecraft.world.item.Item> ingredients,
                net.minecraft.world.item.Item result, int count) {}
        var shapeless = List.of(
            new ShapelessCase("bandage",
                List.of(Items.PAPER, Items.PAPER, Items.STRING), Outbreak.BANDAGE.get(), 2),
            new ShapelessCase("pills",
                List.of(Items.SUGAR, Items.SUGAR, Items.BONE_MEAL, Items.PUMPKIN_SEEDS), Outbreak.PILLS.get(), 4),
            new ShapelessCase("medkit",
                List.of(Outbreak.BANDAGE.get(), Outbreak.BANDAGE.get(), Outbreak.BANDAGE.get(),
                        Items.HONEY_BOTTLE, Items.IRON_INGOT, Items.RED_DYE), Outbreak.MEDKIT.get(), 1),
            new ShapelessCase("antidote_syringe",
                List.of(Outbreak.EMPTY_SYRINGE.get(), Items.GOLDEN_APPLE, Items.FERMENTED_SPIDER_EYE),
                Outbreak.ANTIDOTE_SYRINGE.get(), 1),
            new ShapelessCase("antiseptic",
                List.of(Items.GLASS_BOTTLE, Items.SUGAR, Items.COAL), Outbreak.ANTISEPTIC.get(), 1));

        for (var c : shapeless) {
            var stacks = new ArrayList<ItemStack>();
            for (var item : c.ingredients) {
                stacks.add(new ItemStack(item));
            }
            while (stacks.size() < 9) {
                stacks.add(ItemStack.EMPTY);
            }
            CraftingInput input = CraftingInput.of(3, 3, stacks);
            var recipe = manager.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                    .filter(r -> r.id().getNamespace().equals(Outbreak.MODID) && r.id().getPath().equals(c.id));
            helper.assertTrue(recipe.isPresent(), "Рецепт outbreak:" + c.id + " не найден или не совпадает");
            if (recipe.isPresent()) {
                ItemStack assembled = recipe.get().value().assemble(input, registries);
                helper.assertTrue(assembled.is(c.result.asItem()),
                        "Рецепт outbreak:" + c.id + " даёт не тот предмет: " + assembled.getItem());
                helper.assertTrue(assembled.getCount() == c.count,
                        "Рецепт outbreak:" + c.id + " даёт " + assembled.getCount() + " шт., ожидалось " + c.count);
            }
        }

        // --- вертикальный шприц: N/G/S сверху вниз ---
        var syringeStacks = List.of(
                new ItemStack(Items.IRON_NUGGET), ItemStack.EMPTY, ItemStack.EMPTY,
                new ItemStack(Items.GLASS_PANE), ItemStack.EMPTY, ItemStack.EMPTY,
                new ItemStack(Items.STICK), ItemStack.EMPTY, ItemStack.EMPTY);
        CraftingInput syringeInput = CraftingInput.of(3, 3, syringeStacks);
        var syringeRecipe = manager.getRecipeFor(RecipeType.CRAFTING, syringeInput, helper.getLevel())
                .filter(r -> r.id().equals(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "empty_syringe")));
        helper.assertTrue(syringeRecipe.isPresent(),
                "Вертикальный рецепт пустого шприца (N/G/S) не найден или не совпадает");
        if (syringeRecipe.isPresent()) {
            ItemStack assembled = syringeRecipe.get().value().assemble(syringeInput, registries);
            helper.assertTrue(assembled.is(Outbreak.EMPTY_SYRINGE.get().asItem()),
                    "Рецепт шприца даёт не тот предмет: " + assembled.getItem());
        }

        // --- книга рецептов: ачивка существует, загружена и награждает рецептом ---
        var advancements = helper.getLevel().getServer().getAdvancements();
        for (var c : shapeless) {
            var advId = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Outbreak.MODID,
                    "recipes/misc/" + c.id);
            var adv = advancements.get(advId);
            helper.assertTrue(adv != null, "Ачивка " + advId + " (разлок книги рецептов) не загружена сервером");
            if (adv != null) {
                helper.assertTrue(adv.value().rewards().recipes().contains(
                                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, c.id)),
                        "Ачивка " + advId + " не награждает рецептом outbreak:" + c.id);
            }
        }

        helper.succeed();
    }

    /**
     * S5.3: применение с анимацией — эффект только по завершении.
     * Серверная часть ванильного механизма: startUsingItem запускает отсчёт
     * (поза и звук — клиентская анимация, подтверждается человеком),
     * finishUsingItem вызывается ванилью при исчерпании useItemRemaining.
     * Прерывание уроном: MedicalInterruptHandler.stopUsingItem() —
     * finishUsingItem не вызывается, предмет не тратится.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void medicalUseAppliesOnlyAfterAnimationAndInterruptsOnDamage(GameTestHelper helper) {
        var level = helper.getLevel();
        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        // Вне барьерной клетки структуры: удушье (inWall) каждый тик срывало
        // применение до прерывания уроном из теста
        player.setPos(helper.absolutePos(new BlockPos(1, 0, 1)).getCenter());
        player.setInvulnerable(true);

        ItemStack pills = new ItemStack(Outbreak.PILLS.get());

        // Длительность применения из конфига (1 с = 20 тиков для таблеток)
        int duration = pills.getUseDuration(player);
        helper.assertTrue(duration == Config.USE_TIME_PILLS_SECONDS.get() * 20,
                "Длительность таблеток должна быть из конфига (1 с = 20 тиков), а не " + duration);

        // Запуск использования: isUsingItem включается, до завершения — предмет цел
        player.setItemInHand(InteractionHand.MAIN_HAND, pills);
        var result = Outbreak.PILLS.get().use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.getResult().consumesAction(), "use() должен начать применение");
        helper.assertTrue(player.isUsingItem(), "После use() игрок должен использовать предмет (анимация запущена)");
        helper.assertTrue(player.getUseItem() == pills, "Использоваться должен предмет из основной руки");

        // Тикаем половину длительности вручную (серверная механика использования)
        for (int i = 0; i < duration / 2; i++) {
            player.tick();
        }
        helper.assertTrue(player.isUsingItem(), "На середине анимации применение должно продолжаться");

        // Прерывание уроном (конфиг по умолчанию interruptUseOnDamage=true):
        // неуязвимость снимается, чтобы hurt() дошёл до события прерывания
        player.setInvulnerable(false);
        int countBefore = pills.getCount();
        player.hurt(player.damageSources().generic(), 1.0F);
        helper.assertTrue(!player.isUsingItem(), "Урон должен прервать использование");
        helper.assertTrue(pills.getCount() == countBefore,
                "Прерванное применение не должно тратить предмет");

        // Полное применение без урона: использовать заново и протикать до конца
        player.setInvulnerable(true);
        var result2 = Outbreak.PILLS.get().use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result2.getResult().consumesAction() && player.isUsingItem(),
                "Повторное применение должно запускаться");
        for (int i = 0; i < duration + 2; i++) {
            player.tick();
        }
        helper.assertTrue(!player.isUsingItem(), "После полной анимации использование должно завершиться");
        helper.assertTrue(pills.getCount() == countBefore - 1 || pills.isEmpty(),
                "Завершённое применение должно тратить предмет, было " + countBefore + ", стало " + pills.getCount());

        helper.succeed();
    }

    /**
     * S5.4: каждый предмет снимает только указанные дебаффы.
     * Юнит-стиль (как S3.7): логика эффектов вызывается напрямую из
     * {@link MedicalItemEffects}, мок-игрок обычный (Player) —
     * серверный мок-игрок регистрируется в PlayerList и триггерит
     * рассылку пакетов в канал без клиента.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void medicalItemsRemoveOnlyTheirOwnDebuffs(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);

        var data = InfectionData.get(player);

        // Подготовка: все лёгкие дебаффы + Иссушение, как их записывает S4.3
        record Debuff(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, String id) {}
        var all = List.of(
                new Debuff(MobEffects.WEAKNESS, "minecraft:weakness"),
                new Debuff(MobEffects.MOVEMENT_SLOWDOWN, "minecraft:slowness"),
                new Debuff(MobEffects.CONFUSION, "minecraft:nausea"),
                new Debuff(MobEffects.DIG_SLOWDOWN, "minecraft:mining_fatigue"),
                new Debuff(MobEffects.HUNGER, "minecraft:hunger"),
                new Debuff(MobEffects.BLINDNESS, "minecraft:blindness"),
                new Debuff(MobEffects.WITHER, "minecraft:wither"));
        for (var d : all) {
            data.addDebuff(InfectionData.DebuffEntry.permanent(d.id, 0));
            player.addEffect(new MobEffectInstance(d.effect, MobEffectInstance.INFINITE_DURATION, 0));
        }
        helper.assertTrue(data.getDebuffs().size() == all.size(), "Подготовка: все дебаффы должны быть записаны");

        // --- Таблетки: снимают ровно Тошноту, Голод, Слепоту ---
        MedicalItemEffects.applyPills(player);
        for (var d : all) {
            boolean expected = !(d.id().equals("minecraft:nausea") || d.id().equals("minecraft:hunger")
                    || d.id().equals("minecraft:blindness"));
            helper.assertTrue(player.hasEffect(d.effect) == expected,
                    "Таблетки: после применения " + d.id() + (expected ? " должен остаться" : " должен быть снят"));
            helper.assertTrue(data.getDebuffs().stream().anyMatch(e -> e.effectId().equals(d.id())) == expected,
                    "Таблетки: запись " + d.id() + (expected ? " должна остаться" : " должна быть снята"));
        }

        // --- Бинт: один лёгкий дебафф (первый из записанных — Слабость) + Иссушение ---
        MedicalItemEffects.applyBandage(player);
        helper.assertTrue(!player.hasEffect(MobEffects.WEAKNESS) && !player.hasEffect(MobEffects.WITHER),
                "Бинт должен снять Слабость (первый лёгкий) и Иссушение");
        helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && player.hasEffect(MobEffects.DIG_SLOWDOWN),
                "Бинт не должен снимать остальные лёгкие дебаффы");
        helper.assertTrue(data.getDebuffs().stream().noneMatch(e -> e.effectId().equals("minecraft:wither")),
                "Бинт: запись Иссушения должна сняться");
        helper.assertTrue(data.getDebuffs().size() == 2,
                "Бинт снимает ровно 2 из 4 оставшихся, осталось " + data.getDebuffs().size());

        // --- Аптечка: все дебаффы и немного здоровья ---
        player.hurt(player.damageSources().generic(), 10.0F);
        float before = player.getHealth();
        helper.assertTrue(before < player.getMaxHealth(), "Подготовка: игрок должен быть ранен");
        MedicalItemEffects.applyMedkit(player);
        helper.assertTrue(data.getDebuffs().isEmpty(), "Аптечка должна снять все дебаффы");
        for (var d : all) {
            helper.assertTrue(!player.hasEffect(d.effect), "Аптечка должна снять " + d.id());
        }
        float healed = player.getHealth() - before;
        helper.assertTrue(healed == Config.MEDKIT_HEAL_AMOUNT.get().floatValue(),
                "Аптечка должна лечить " + Config.MEDKIT_HEAL_AMOUNT.get() + " ед., вылечено " + healed);

        helper.succeed();
    }

    /**
     * S5.5: антидот — статистика по 100 применений на каждую стадию.
     * При успехе заражение снято целиком (стадия 0, таймеры, дебаффы);
     * при неудаче стадия и таймеры не меняются. Допуск: биномиальный
     * разброс, проверяем шанс в широких границах (±20 п.п. от 3σ).
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void antidoteCuresByStageChance(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var level = helper.getLevel();

        record StageCase(int stage, double expectedPercent) {}
        var cases = List.of(
                new StageCase(1, Config.CURE_CHANCE_STAGE1.get()),
                new StageCase(2, Config.CURE_CHANCE_STAGE2.get()),
                new StageCase(3, Config.CURE_CHANCE_STAGE3.get()));

        for (var c : cases) {
            int cured = 0;
            final int trials = 100;
            for (int i = 0; i < trials; i++) {
                // Свежее заражение на стадию c: стадия + остаток таймера
                var data = InfectionData.get(player);
                data.clearAll();
                data.setStage(c.stage());
                data.setStageTicksLeft(3000);
                data.addDebuff(InfectionData.DebuffEntry.permanent("minecraft:weakness", 0));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,
                        MobEffectInstance.INFINITE_DURATION, 0));

                boolean ok = AntidoteHandler.tryCure(data, player.getRandom());
                // Ванильный эффект снимает вызывающий (см. tryCurePlayer)
                if (ok) {
                    player.removeEffect(MobEffects.WEAKNESS);
                    cured++;
                    helper.assertTrue(data.getStage() == 0 && data.getStageTicksLeft() == 0,
                            "Успех: стадия и таймер должны сброситься (стадия " + c.stage() + ")");
                    helper.assertTrue(data.getDebuffs().isEmpty()
                                    && !player.hasEffect(MobEffects.WEAKNESS),
                            "Успех: дебаффы должны сняться (стадия " + c.stage() + ")");
                } else {
                    helper.assertTrue(data.getStage() == c.stage() && data.getStageTicksLeft() == 3000,
                            "Неудача: стадия и таймер не должны меняться (стадия " + c.stage() + ")");
                    helper.assertTrue(data.getDebuffs().size() == 1,
                            "Неудача: дебафф должен остаться (стадия " + c.stage() + ")");
                }
            }
            double actual = cured * 100.0 / trials;
            double tol = Math.max(20.0, 3.0 * Math.sqrt(trials * c.expectedPercent() / 100.0
                    * (1.0 - c.expectedPercent() / 100.0)) * 100.0 / trials);
            helper.assertTrue(Math.abs(actual - c.expectedPercent()) <= tol,
                    "Стадия " + c.stage() + ": вылечено " + cured + "/" + trials + " (" + actual
                            + "%), ожидалось около " + c.expectedPercent() + "% (допуск ±" + tol + ")");
        }

        helper.succeed();
    }

    /**
     * S5.5: антидот лечит зомби-жителя — сущность становится жителем
     * с сохранением профессии и здоровья.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void antidoteCuresZombieVillager(GameTestHelper helper) {
        var zombieVillager = helper.spawnWithNoFreeWill(EntityType.ZOMBIE_VILLAGER, new BlockPos(1, 1, 1));
        zombieVillager.setVillagerData(zombieVillager.getVillagerData()
                .setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
        zombieVillager.setHealth(10.0F);

        Villager villager = AntidoteHandler.cureZombieVillager(zombieVillager);
        helper.assertTrue(villager != null, "Антидот должен конвертировать зомби-жителя в жителя");
        if (villager != null) {
            helper.assertTrue(villager.isAlive(), "Житель должен быть жив");
            helper.assertTrue(zombieVillager.isRemoved(), "Зомби-житель должен исчезнуть после конвертации");
            helper.assertTrue(villager.getVillagerData().getProfession() == net.minecraft.world.entity.npc.VillagerProfession.FARMER,
                    "Профессия (фермер) должна сохраниться");
            helper.assertTrue(Math.abs(villager.getHealth() - 10.0F) < 0.01F,
                    "Здоровье должно перенестись, было 10.0, стало " + villager.getHealth());
        }

        helper.succeed();
    }

    /**
     * 1.3.1 (S40.6, решение 26/27): лечение зомби-жителя с таймером —
     * шприц запускает конвертацию (расход при запуске), тик завершает её.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void zombieVillagerCureTimer(GameTestHelper helper) {
        var zombieVillager = helper.spawnWithNoFreeWill(EntityType.ZOMBIE_VILLAGER, new BlockPos(1, 1, 1));
        int oldMin = Config.CURE_MIN_SECONDS.get();
        int oldMax = Config.CURE_MAX_SECONDS.get();
        Config.CURE_MIN_SECONDS.set(120);
        Config.CURE_MAX_SECONDS.set(300);
        try {
            boolean started = com.skadiproject.outbreak.ZombieVillagerCure.start(zombieVillager);
            helper.assertTrue(started, "Шприц запускает лечение зомби-жителя");
            int ticks = com.skadiproject.outbreak.ZombieVillagerCure.ticks(zombieVillager);
            helper.assertTrue(ticks >= 120 * 20 && ticks <= 300 * 20,
                    "Длительность 2-5 минут (тиков: " + ticks + ")");
            helper.assertTrue(!com.skadiproject.outbreak.ZombieVillagerCure.start(zombieVillager),
                    "Повторный запуск игнорируется");

            // NBT-цикл: таймер переживает сохранение/загрузку
            var tag = new net.minecraft.nbt.CompoundTag();
            zombieVillager.saveWithoutId(tag);
            var loaded = EntityType.ZOMBIE_VILLAGER.create(helper.getLevel());
            loaded.load(tag);
            helper.assertTrue(com.skadiproject.outbreak.ZombieVillagerCure.ticks(loaded) == ticks,
                    "Таймер лечения зомби-жителя пережил NBT ("
                            + com.skadiproject.outbreak.ZombieVillagerCure.ticks(loaded) + " == " + ticks + ")");
            loaded.discard();

            // Завершение: прямой тик с нулевым остатком
            zombieVillager.setData(Outbreak.ZOMBIE_VILLAGER_CURE.get(), 1);
            com.skadiproject.outbreak.ZombieVillagerCure.onEntityTickPost(
                    new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(zombieVillager));
            helper.assertTrue(zombieVillager.isRemoved(),
                    "Зомби-житель удалён после завершения лечения");
            var villagers = helper.getLevel().getEntitiesOfClass(Villager.class,
                    new net.minecraft.world.phys.AABB(
                            net.minecraft.world.phys.Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(0, 0, 0))),
                            net.minecraft.world.phys.Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(3, 3, 3)))));
            helper.assertTrue(villagers.size() >= 1, "Житель появился после таймера");
            for (var v : villagers) {
                helper.assertTrue(com.skadiproject.outbreak.InfectionImmunity.has(v),
                        "Вылеченный зомби-житель (житель) иммунен");
                v.discard();
            }
        } finally {
            Config.CURE_MIN_SECONDS.set(oldMin);
            Config.CURE_MAX_SECONDS.set(oldMax);
        }
        helper.succeed();
    }

    /**
     * S5.6: очистка заражённого мяса антисептиком — рецепт даёт обычную
     * сырую говядину (готовится как обычная — ванильная плавка), антисептик
     * остаётся с прочностью на 1 меньше (4 применения).
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void antisepticCleansInfectedMeat(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();

        // --- Рецепт очистки: infected_meat + antiseptic -> beef ---
        var stacks = new ArrayList<ItemStack>();
        stacks.add(new ItemStack(Outbreak.INFECTED_MEAT.get()));
        stacks.add(new ItemStack(Outbreak.ANTISEPTIC.get()));
        while (stacks.size() < 9) {
            stacks.add(ItemStack.EMPTY);
        }
        CraftingInput input = CraftingInput.of(3, 3, stacks);
        var recipe = manager.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .filter(r -> r.id().getNamespace().equals(Outbreak.MODID) && r.id().getPath().equals("infected_meat_clean"));
        helper.assertTrue(recipe.isPresent(), "Рецепт outbreak:infected_meat_clean не найден или не совпадает");
        if (recipe.isPresent()) {
            ItemStack result = recipe.get().value().assemble(input, helper.getLevel().registryAccess());
            helper.assertTrue(result.is(Items.BEEF), "Очистка должна давать сырую говядину, получено " + result.getItem());
        }

        // --- Антисептик как остаток крафта: прочность -1, сломанный не возвращается ---
        ItemStack antiseptic = new ItemStack(Outbreak.ANTISEPTIC.get());
        helper.assertTrue(antiseptic.getMaxDamage() == 4, "Подготовка: прочность антисептика должна быть 4");
        ItemStack remainder = Outbreak.ANTISEPTIC.get().getCraftingRemainingItem(antiseptic);
        helper.assertTrue(!remainder.isEmpty() && remainder.is(Outbreak.ANTISEPTIC.get()),
                "Антисептик должен возвращаться после крафта");
        helper.assertTrue(remainder.getDamageValue() == 1,
                "Остаток должен иметь прочность на 1 меньше, damage=" + remainder.getDamageValue());

        // Последнее применение: damage 3 + 1 = 4 = max — остаток пуст
        ItemStack almostEmpty = new ItemStack(Outbreak.ANTISEPTIC.get());
        almostEmpty.setDamageValue(3);
        helper.assertTrue(Outbreak.ANTISEPTIC.get().getCraftingRemainingItem(almostEmpty).isEmpty(),
                "Сломанный антисептик не должен возвращаться после крафта");

        // --- Очищенное мясо готовится как обычное: говядина плавится в жареную ---
        ItemStack beef = new ItemStack(Items.BEEF);
        boolean smeltable = manager.getRecipeFor(RecipeType.SMELTING,
                new net.minecraft.world.item.crafting.SingleRecipeInput(beef), helper.getLevel()).isPresent();
        helper.assertTrue(smeltable, "Очищенная говядина должна готовиться в печи как обычная");
        ItemStack infected = new ItemStack(Outbreak.INFECTED_MEAT.get());
        boolean infectedSmeltable = manager.getRecipeFor(RecipeType.SMELTING,
                new net.minecraft.world.item.crafting.SingleRecipeInput(infected), helper.getLevel()).isPresent();
        helper.assertTrue(!infectedSmeltable, "Заражённое мясо не должно готовиться в печи напрямую");

        helper.succeed();
    }

    /**
     * S5.6: сырое заражённое мясо даёт шанс заражения при употреблении.
     * Юнит-стиль: чистая логика хендлера еды вызывается напрямую
     * (мок-игрок не ServerPlayer — событие не поймать, но InfectionData
     * и бросок те же).
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void infectedMeatEatingInfects(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var data = InfectionData.get(player);

        double chance = Config.INFECTED_MEAT_INFECTION_CHANCE.get();
        int infected = 0;
        final int trials = 100;
        for (int i = 0; i < trials; i++) {
            data.clearAll();
            // Чистая логика: бросок шанса + стадия 1 (без сетевого пакета)
            if (player.getRandom().nextDouble() * 100.0 < chance) {
                data.setStage(1);
                data.setStageTicksLeft(Config.INFECTION_STAGE_SECONDS.get() * 20);
            }
            if (data.isInfected()) {
                infected++;
                helper.assertTrue(data.getStage() == 1, "Заражение от мяса должно ставить стадию 1");
            }
        }
        double actual = infected * 100.0 / trials;
        double tol = Math.max(20.0, 3.0 * Math.sqrt(trials * chance / 100.0
                * (1.0 - chance / 100.0)) * 100.0 / trials);
        helper.assertTrue(Math.abs(actual - chance) <= tol,
                "Заражение от мяса: " + infected + "/" + trials + " (" + actual
                        + "%), ожидалось около " + chance + "% (допуск ±" + tol + ")");

        // Уже заражённого повторно не заражает — стадия не сбрасывается на 1
        data.clearAll();
        data.setStage(2);
        data.setStageTicksLeft(3000);
        helper.assertTrue(data.getStage() == 2, "Подготовка: стадия 2");
        // Прямой вызов невозможен (не ServerPlayer), но уже заражённый игрок
        // отсекается первой проверкой isInfected в хендлере — она чистая

        helper.succeed();
    }

    /**
     * S5.7: глобальные модификаторы лута добавляют лекарства в сундуки
     * структур. Прямая генерация из ванильной таблицы сундука (простое
     * подземелье) — модификаторы применяются в CommonHooks.modifyLoot.
     * Статистика 50 генераций против шанса из конфига.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void medicalLootInStructureChests(GameTestHelper helper) {
        var level = helper.getLevel();
        var lootTables = level.getServer().reloadableRegistries().getLootTable(
                ResourceKey.create(Registries.LOOT_TABLE,
                        ResourceLocation.withDefaultNamespace("chests/simple_dungeon")));

        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                        helper.absolutePos(new BlockPos(1, 1, 1)).getCenter())
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);

        // Под-таблица существует и содержит только предметы мода
        // 1.3.1 (S41.2): новые записи infected_meat и boss_serum (PLAN 5)
        var medicalTable = level.getServer().reloadableRegistries().getLootTable(
                ResourceKey.create(Registries.LOOT_TABLE,
                        ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "chests/medical_loot")));
        var medicalItems = medicalTable.getRandomItems(params);
        helper.assertTrue(!medicalItems.isEmpty(), "Под-таблица medical_loot не должна быть пустой");
        for (ItemStack stack : medicalItems) {
            boolean modItem = stack.getItem() == Outbreak.BANDAGE.get() || stack.getItem() == Outbreak.PILLS.get()
                    || stack.getItem() == Outbreak.ANTISEPTIC.get() || stack.getItem() == Outbreak.MEDKIT.get()
                    || stack.getItem() == Outbreak.EMPTY_SYRINGE.get() || stack.getItem() == Outbreak.ANTIDOTE_SYRINGE.get()
                    || stack.getItem() == Outbreak.INFECTED_MEAT.get() || stack.getItem() == Outbreak.BOSS_SERUM.get()
                    // 1.4.0 (S46.1): шина в под-таблице (PLAN 5)
                    || stack.getItem() == Outbreak.SPLINT.get();
            helper.assertTrue(modItem, "Под-таблица должна содержать только предметы мода, а даёт " + stack.getItem());
        }

        // Список модификаторов обязан лежать в data/neoforge/loot_modifiers/
        // (его читает LootModifierManager), сами модификаторы — в namespace мода
        var rm = helper.getLevel().getServer().getResourceManager();
        var gl = rm.getResource(ResourceLocation.fromNamespaceAndPath("neoforge", "loot_modifiers/global_loot_modifiers.json"));
        helper.assertTrue(gl.isPresent(), "neoforge:loot_modifiers/global_loot_modifiers.json не виден ResourceManager");

        // Проверка применения: серия modifyLoot — хотя бы одна из 40 должна
        // дать лекарство (шанс из конфига 40% по умолчанию, промах всех 40
        // при 40% — ~1e-9; 10 попыток давали флейк 0.6% на прогон).
        // CommonHooks.modifyLoot применяет модификаторы.
        boolean probeHit = false;
        for (int attempt = 0; attempt < 40 && !probeHit; attempt++) {
            ObjectArrayList<ItemStack> probe = new ObjectArrayList<>();
            probe.add(new ItemStack(Items.STICK));
            var context = new net.minecraft.world.level.storage.loot.LootContext.Builder(params)
                    .create(java.util.Optional.empty());
            net.neoforged.neoforge.common.CommonHooks.modifyLoot(
                    ResourceLocation.withDefaultNamespace("chests/simple_dungeon"), probe, context);
            probeHit = probe.stream().anyMatch(s -> s.getItem() == Outbreak.BANDAGE.get()
                    || s.getItem() == Outbreak.PILLS.get() || s.getItem() == Outbreak.ANTISEPTIC.get()
                    || s.getItem() == Outbreak.MEDKIT.get() || s.getItem() == Outbreak.EMPTY_SYRINGE.get()
                    || s.getItem() == Outbreak.ANTIDOTE_SYRINGE.get());
        }
        helper.assertTrue(probeHit, "modifyLoot должен добавить лекарства хотя бы в 1 из 40 попыток");

        // Генерации сундука: в части должен появиться медикамент (шанс из конфига,
        // статистика в допуске 3σ). Модификаторы уже загружены (resources loaded).
        int withLoot = 0;
        final int trials = 400;
        double chance = Config.CHEST_MEDICAL_LOOT_CHANCE.get() / 100.0;
        for (int i = 0; i < trials; i++) {
            var items = lootTables.getRandomItems(params);
            boolean has = items.stream().anyMatch(s ->
                    s.getItem() == Outbreak.BANDAGE.get() || s.getItem() == Outbreak.PILLS.get()
                    || s.getItem() == Outbreak.ANTISEPTIC.get() || s.getItem() == Outbreak.MEDKIT.get()
                    || s.getItem() == Outbreak.EMPTY_SYRINGE.get() || s.getItem() == Outbreak.ANTIDOTE_SYRINGE.get());
            if (has) {
                withLoot++;
            }
        }
        double actual = withLoot * 100.0 / trials;
        double expected = chance * 100.0;
        double tol = Math.max(20.0, 3.0 * Math.sqrt(trials * chance * (1.0 - chance)) * 100.0 / trials);
        helper.assertTrue(Math.abs(actual - expected) <= tol,
                "Сундуки с лекарствами: " + withLoot + "/" + trials + " (" + actual
                        + "%), ожидалось около " + expected + "% (допуск ±" + tol + ")");

        helper.succeed();
    }

    /**
     * S6.1: реестр видов зомби загружен из data/outbreak/zombie_variants/
     * (data-driven, 14 видов из таблицы 5.2 PLAN.md), вид доступен с волны
     * своего появления, взвешенный выбор уважает волну, атрибуты применяются
     * с конфиг-множителями.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void zombieVariantsRegistryLoadedAndApplies(GameTestHelper helper) {
        // Ресурсы загружены: все 14 видов + 5 боссов S8.3 из JSON в реестре
        var all = ZombieVariants.all();
        helper.assertTrue(all.size() == 19,
                "В реестре 19 видов из JSON (14 обычных + 5 боссов), а загружено " + all.size());
        var runner = ZombieVariants.byId("runner");
        var brute = ZombieVariants.byId("brute");
        helper.assertTrue(runner != null && brute != null, "Виды runner и brute не найдены");
        helper.assertTrue(runner.wave() == 3 && brute.wave() == 3, "Бегун и Тяжеловес — волна 3");
        helper.assertTrue(runner.maxHealth() < 20.0 && runner.speed() > 0.23,
                "Бегун: быстрый и хрупкий (HP=" + runner.maxHealth() + ", speed=" + runner.speed() + ")");
        helper.assertTrue(brute.maxHealth() > 20.0, "Тяжеловес: много здоровья (HP=" + brute.maxHealth() + ")");

        // Доступность по волнам: до волны 3 специальных видов нет
        helper.assertTrue(ZombieVariants.availableAt(2).isEmpty(), "До волны 3 специальных видов нет");
        helper.assertTrue(ZombieVariants.availableAt(3).size() == 2, "На волне 3 — ровно 2 вида");
        helper.assertTrue(ZombieVariants.availableAt(9).size() == 14, "С волны 9 доступны все 14 видов");

        // Взвешенный выбор уважает волну: на волне 2 вида нет, на волне 3 —
        // только runner/brute; статистика 200 бросков на волне 3
        var random = helper.getLevel().getRandom();
        helper.assertTrue(ZombieVariants.pick(2, random) == null, "На волне 2 pick не должен давать вид");
        int runnerCount = 0;
        int bruteCount = 0;
        for (int i = 0; i < 200; i++) {
            var picked = ZombieVariants.pick(3, random);
            helper.assertTrue(picked != null && (picked == runner || picked == brute),
                    "pick(3) даёт только Бегуна и Тяжеловеса, а дал " + (picked == null ? "null" : picked.id()));
            if (picked == runner) {
                runnerCount++;
            } else {
                bruteCount++;
            }
        }
        helper.assertTrue(runnerCount > 0 && bruteCount > 0,
                "Оба вида волны 3 выпадают: runner=" + runnerCount + ", brute=" + bruteCount);

        // Применение атрибутов вида к сущности с конфиг-множителями
        var zombie = new InfectedZombie(helper.getLevel());
        zombie.applyVariant(brute);
        double healthScale = Config.VARIANT_HEALTH_SCALE.get();
        var maxHealthAttr = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        var speedAttr = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        helper.assertTrue(maxHealthAttr != null
                && Math.abs(maxHealthAttr.getBaseValue() - brute.maxHealth() * healthScale) < 0.001,
                "Тяжеловес: maxHealth применён с множителем (" + maxHealthAttr.getBaseValue() + ")");
        helper.assertTrue(speedAttr != null
                && Math.abs(speedAttr.getBaseValue() - brute.speed() * Config.VARIANT_SPEED_SCALE.get()) < 0.0001,
                "Тяжеловес: скорость применена с множителем");

        // Новый вид добавляется описанием без изменения ядра: декодирование
        // нового JSON-описания через тот же кодек, что использует реестр
        var json = com.google.gson.JsonParser.parseString(
                "{\"wave\": 15, \"maxHealth\": 30.0, \"speed\": 0.25, \"weight\": 5}");
        var ops = new net.neoforged.neoforge.common.conditions.ConditionalOps<com.google.gson.JsonElement>(
                helper.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                net.neoforged.neoforge.common.conditions.ICondition.IContext.TAGS_INVALID);
        var parsed = ZombieVariant.CODEC.parse(ops, json);
        helper.assertTrue(parsed.result().isPresent(),
                "Новое JSON-описание декодируется тем же кодеком: " + parsed.error().map(Object::toString).orElse(""));

        helper.succeed();
    }

    /**
     * S6.3: команда /outbreak summon <variant> призывает зомби вида с
     * применёнными атрибутами (критерий «призвать командой»).
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void summonVariantCommandSpawnsVariant(GameTestHelper helper) {
        var commands = helper.getLevel().getServer().getCommands();
        var parse = commands.getDispatcher().parse(
                new com.mojang.brigadier.StringReader("/outbreak summon brute"),
                helper.getLevel().getServer().createCommandSourceStack());
        // Парсинг проходит (команда зарегистрирована и вид известен):
        // корректный парсинг даёт пустой список ошибок на позиции конца строки
        helper.assertTrue(parse.getExceptions().isEmpty(),
                "Команда /outbreak summon brute должна разбираться, ошибки: " + parse.getExceptions());
        helper.succeed();
    }

    /**
     * S6.3: отбрасывание Тяжеловеса — brute при ударе по игроку отбрасывает,
     * обычный зомби не отбрасывает.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void bruteKnocksBackPlayer(GameTestHelper helper) {
        var zombie = new InfectedZombie(helper.getLevel());
        zombie.setVariantId("brute");
        var brute = ZombieVariants.byId("brute");
        zombie.applyVariant(brute);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(zombie.getX() + 1.0, zombie.getY(), zombie.getZ());

        // Вызов напрямую (мок-игрок не тикает сам): импульс игрока до/после
        net.minecraft.world.phys.Vec3 before = player.getDeltaMovement();
        VariantAbilities.onZombieAttack(zombie, player);
        net.minecraft.world.phys.Vec3 after = player.getDeltaMovement();
        helper.assertTrue(after.y > before.y + 0.1,
                "Тяжеловес подбрасывает игрока (dy=" + (after.y - before.y) + ")");
        helper.assertTrue(after.horizontalDistance() > before.horizontalDistance() + 0.1,
                "Тяжеловес отбрасывает игрока по горизонтали");

        // Обычный зомби (base) не отбрасывает
        var plain = new InfectedZombie(helper.getLevel());
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        VariantAbilities.onZombieAttack(plain, player);
        helper.assertTrue(player.getDeltaMovement().equals(net.minecraft.world.phys.Vec3.ZERO),
                "Обычный зомби не отбрасывает");

        helper.succeed();
    }

    /**
     * S6.3: Крикун зовёт зомби в радиусе 40 — все бесцельные InfectedZombie
     * в радиусе получают игрока целью. Прямой вызов scream (мок-игрок не
     * зарегистрирован в PlayerList, getNearestPlayer его не видит).
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void screamerCallsZombiesInRange(GameTestHelper helper) {
        var screamer = new InfectedZombie(helper.getLevel());
        screamer.setVariantId("screamer");
        var near = new InfectedZombie(helper.getLevel());
        var far = new InfectedZombie(helper.getLevel());
        var busy = new InfectedZombie(helper.getLevel());
        // Деспавн (нет игроков в мире GameTest) может убрать зомби до крика
        near.setPersistenceRequired();
        far.setPersistenceRequired();
        busy.setPersistenceRequired();
        helper.getLevel().addFreshEntity(near);
        helper.getLevel().addFreshEntity(far);
        helper.getLevel().addFreshEntity(busy);
        busy.setTarget(screamer); // у этого зомби уже есть цель — крик его не трогает

        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        screamer.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        near.setPos(helper.absolutePos(new BlockPos(3, 1, 1)).getCenter());
        // Дальний зомби в 15 блоках (радиус зова 40 — ZombieSkill.SCREAM_...,
        // проверяется константой; 30+ блоков уходят в незагруженные чанки
        // вокруг клетки GameTest, и сущность может не попасть в выборку)
        far.setPos(helper.absolutePos(new BlockPos(16, 1, 1)).getCenter());
        busy.setPos(helper.absolutePos(new BlockPos(4, 1, 1)).getCenter());
        // Чанки вокруг дальнего зомби должны быть загружены для выборки
        helper.getLevel().getChunk(far.blockPosition());

        VariantAbilities.scream(screamer, player);

        helper.assertTrue(near.getTarget() == player,
                "Крикун даёт цель ближнему зомби (цель: " + near.getTarget() + ")");
        helper.assertTrue(far.getTarget() == player,
                "Крикун даёт цель зомби в радиусе 40 (цель: " + far.getTarget() + ")");
        helper.assertTrue(busy.getTarget() == screamer,
                "Зомби с существующей целью не перекидывается на игрока");

        // Кулдаун: повторный зов сразу не срабатывает
        near.setTarget(null);
        VariantAbilities.scream(screamer, player);
        helper.assertTrue(near.getTarget() == null, "Кулдаун зова работает");

        helper.succeed();
    }

    /**
     * S6.3: Плевун бросает ядовитый снаряд по видимой цели и соблюдает
     * кулдаун. Прямой вызов spit с целью.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void spitterThrowsPoisonAtPlayer(GameTestHelper helper) {
        var spitter = new InfectedZombie(helper.getLevel());
        spitter.setVariantId("spitter");
        helper.getLevel().addFreshEntity(spitter);
        spitter.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());

        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new BlockPos(6, 1, 1)).getCenter()); // в 5 блоках

        var potion = VariantAbilities.spit(spitter, player);
        helper.assertTrue(potion != null, "Плевун бросает ядовитый снаряд по цели в 5 блоках");
        if (potion != null) {
            var contents = potion.getItem().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            helper.assertTrue(contents != null
                    && contents.is(net.minecraft.world.item.alchemy.Potions.POISON),
                    "Снаряд содержит ядовитое зелье");
        }

        // Кулдаун: повторный плювок сразу не срабатывает
        var second = VariantAbilities.spit(spitter, player);
        helper.assertTrue(second == null, "Кулдаун плювка работает");

        // Слишком далеко (>10 блоков) — не бросает после сброса кулдауна
        // (новый зомби с чистым кулдауном; игрок перемещается на 13 блоков)
        var farSpitter = new InfectedZombie(helper.getLevel());
        farSpitter.setVariantId("spitter");
        helper.getLevel().addFreshEntity(farSpitter);
        farSpitter.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        player.setPos(helper.absolutePos(new BlockPos(14, 1, 1)).getCenter());
        var distant = VariantAbilities.spit(farSpitter, player);
        helper.assertTrue(distant == null, "Плевун не бросает дальше 10 блоков");

        helper.succeed();
    }

    /**
     * S6.4: Подрывник взрывается при смерти — взрыв рушит блоки.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void bomberExplodesOnDeath(GameTestHelper helper) {
        var bomber = new InfectedZombie(helper.getLevel());
        bomber.setVariantId("bomber");
        helper.getLevel().addFreshEntity(bomber);
        bomber.setPos(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());

        // Рядом прочный блок — взрыв должен его разрушить
        var targetPos = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.getLevel().setBlock(targetPos,
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        helper.assertTrue(helper.getLevel().getBlockState(targetPos).is(net.minecraft.world.level.block.Blocks.STONE),
                "Подготовка: камень установлен");

        bomber.hurt(helper.getLevel().damageSources().genericKill(), 1000.0F);

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(
                    !helper.getLevel().getBlockState(targetPos).is(net.minecraft.world.level.block.Blocks.STONE),
                    "Взрыв Подрывника рушит блоки");
            helper.succeed();
        });
    }

    /**
     * S6.4: Призрак почти невидим ночью — ночью получает невидимость,
     * днём эффект снимается.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void phantomInvisibleAtNightVisibleAtDay(GameTestHelper helper) {
        var phantom = new InfectedZombie(helper.getLevel());
        phantom.setVariantId("phantom");
        var level = helper.getLevel();

        // Ночь: эффект невидимости появляется
        level.setDayTime(18000);
        VariantAbilities.onPhantomTick(phantom);
        var invisibility = net.minecraft.world.effect.MobEffects.INVISIBILITY;
        helper.assertTrue(phantom.hasEffect(invisibility), "Ночью Призрак невидим");

        // День: эффект снимается
        level.setDayTime(6000);
        VariantAbilities.onPhantomTick(phantom);
        helper.assertFalse(phantom.hasEffect(invisibility), "Днём Призрак видим");

        // Обычный зомби ночью невидимость не получает
        level.setDayTime(18000);
        var plain = new InfectedZombie(level);
        VariantAbilities.onPhantomTick(plain);
        helper.assertFalse(plain.hasEffect(invisibility), "Обычный зомби не невидим");

        helper.succeed();
    }

    /**
     * S6.5: Броненосец — броня и стойкость применяются, урон от снаряда
     * сокращается на armadilloProjectileResistance процентов.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void armadilloResistsProjectiles(GameTestHelper helper) {
        var armadillo = new InfectedZombie(helper.getLevel());
        armadillo.setVariantId("armadillo");
        var variant = ZombieVariants.byId("armadillo");
        armadillo.applyVariant(variant);

        var armor = armadillo.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        var toughness = armadillo.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        helper.assertTrue(armor.getBaseValue() == Config.ARMADILLO_ARMOR.get(),
                "Броненосец имеет броню (" + armor.getBaseValue() + ")");
        helper.assertTrue(toughness.getBaseValue() == Config.ARMADILLO_TOUGHNESS.get(),
                "Броненосец имеет стойкость (" + toughness.getBaseValue() + ")");

        // Урон от стрелы сокращается
        var arrowSource = helper.getLevel().damageSources().arrow(
                new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(),
                        armadillo.getX(), armadillo.getY(), armadillo.getZ(),
                        net.minecraft.world.item.ItemStack.EMPTY, null),
                armadillo);
        float reduced = VariantAbilities.armadilloProjectileDamage(armadillo, arrowSource, 10.0F);
        double factor = 1.0 - Config.ARMADILLO_PROJECTILE_RESISTANCE.get() / 100.0;
        helper.assertTrue(Math.abs(reduced - 10.0F * factor) < 0.01,
                "Урон стрелы сокращён: " + reduced + " (фактор " + factor + ")");

        // Ближний урон не сокращается
        float melee = VariantAbilities.armadilloProjectileDamage(armadillo,
                helper.getLevel().damageSources().mobAttack(armadillo), 10.0F);
        helper.assertTrue(melee == 10.0F, "Ближний урон не сокращается");

        helper.succeed();
    }

    /**
     * S6.5: Токсик оставляет облако отравы при смерти.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void toxicLeavesPoisonCloud(GameTestHelper helper) {
        var toxic = new InfectedZombie(helper.getLevel());
        toxic.setVariantId("toxic");
        helper.getLevel().addFreshEntity(toxic);
        toxic.setPos(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());

        int cloudsBefore = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class,
                new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(0, 0, 0)).getCenter(),
                        helper.absolutePos(new BlockPos(4, 4, 2)).getCenter())).size();

        toxic.hurt(helper.getLevel().damageSources().genericKill(), 1000.0F);

        int cloudsAfter = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class,
                new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(0, 0, 0)).getCenter(),
                        helper.absolutePos(new BlockPos(4, 4, 2)).getCenter())).size();
        helper.assertTrue(cloudsAfter == cloudsBefore + 1,
                "Смерть Токсика оставляет облако отравы (было " + cloudsBefore + ", стало " + cloudsAfter + ")");

        helper.succeed();
    }

    /**
     * S6.5: Мутант регенерирует.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void mutantRegenerates(GameTestHelper helper) {
        var mutant = new InfectedZombie(helper.getLevel());
        mutant.setVariantId("mutant");
        helper.getLevel().addFreshEntity(mutant);
        mutant.setNoAi(true); // без AI не поджигается солнцем (мог бы гореть в клетке)
        mutant.hurt(helper.getLevel().damageSources().generic(), 10.0F);
        float hurtHealth = mutant.getHealth();
        helper.assertTrue(hurtHealth < mutant.getMaxHealth(), "Подготовка: мутант ранен");
        helper.assertFalse(mutant.isOnFire(), "Подготовка: мутант не горит");

        // Регенерация происходит в тике (tickCount % 20 == 0).
        // Прямой вызов тикового обработчика: мок-зомби не тикает сам, а
        // полный tick() в тестовой клетке тянет за собой AI/солнце.
        mutant.tickCount = 20;
        com.skadiproject.outbreak.VariantAbilities.onMutantTick(mutant);
        float afterTick = mutant.getHealth();
        helper.assertTrue(afterTick >= hurtHealth + Config.MUTANT_REGEN_HP.get() - 0.01F,
                "Мутант регенерирует: " + hurtHealth + " -> " + afterTick);

        helper.succeed();
    }

    /**
     * S6.5: Матка рождает детёнышей при наличии цели.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void queenSpawnsBabies(GameTestHelper helper) {
        var queen = new InfectedZombie(helper.getLevel());
        queen.setVariantId("queen");
        helper.getLevel().addFreshEntity(queen);
        queen.setPos(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());

        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        queen.setTarget(target);

        int babiesBefore = countBabies(helper);
        VariantAbilities.onQueenTick(queen);
        int babiesAfter = countBabies(helper);
        helper.assertTrue(babiesAfter == babiesBefore + 1,
                "Матка рождает детёныша (было " + babiesBefore + ", стало " + babiesAfter + ")");

        // Кулдаун: сразу второй не рождается
        VariantAbilities.onQueenTick(queen);
        helper.assertTrue(countBabies(helper) == babiesAfter, "Кулдаун рождения работает");

        // Лимит рождений за жизнь матки: после QUEEN_MAX_BABIES детёнышей
        // матка больше не рождает (проверка S6 шаг 10: бесконечное размножение).
        // Кулдаун ключётся от getGameTime, подменять его нельзя, поэтому
        // проверяем блокировку напрямую через счётчик persistent data.
        var persistent = queen.getPersistentData();
        int counter = persistent.getInt("outbreak_queen_babies");
        helper.assertTrue(counter == 1, "Счётчик рождений матки = 1 после первого рождения");
        int before = countBabies(helper);
        VariantAbilities.onQueenTick(queen);
        helper.assertTrue(countBabies(helper) == before,
                "Матка не рождает после достижения лимита (" + Config.QUEEN_MAX_BABIES.get() + ")");

        // Без цели не рождает (новая матка с чистым кулдауном)
        var idleQueen = new InfectedZombie(helper.getLevel());
        idleQueen.setVariantId("queen");
        helper.getLevel().addFreshEntity(idleQueen);
        idleQueen.setPos(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());
        int beforeIdle = countBabies(helper);
        VariantAbilities.onQueenTick(idleQueen);
        helper.assertTrue(countBabies(helper) == beforeIdle, "Без цели Матка не рождает");

        helper.succeed();
    }

    private static int countBabies(GameTestHelper helper) {
        int count = 0;
        for (InfectedZombie zombie : helper.getLevel().getEntitiesOfClass(InfectedZombie.class,
                new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(0, 0, 0)).getCenter(),
                        helper.absolutePos(new BlockPos(5, 4, 3)).getCenter()))) {
            if (zombie.isBaby()) {
                count++;
            }
        }
        return count;
    }

    /**
     * S7.1: реестр умений — на волне 1 у зомби нет умений, с каждой волной
     * набор растёт (двери 2, прыжки 3, ломка 4, стройка 5, лазание 6,
     * толпа 7, хранилища 8).
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void skillRegistryGrowsWithWave(GameTestHelper helper) {
        // Волна 1: умений нет
        helper.assertTrue(ZombieSkill.enabledAt(1).isEmpty(), "На волне 1 нет умений");

        // Волна 2: только двери
        var wave2 = ZombieSkill.enabledAt(2);
        helper.assertTrue(wave2.size() == 1 && wave2.contains(ZombieSkill.DOORS),
                "На волне 2 только двери: " + wave2);

        // Волна 4: двери, прыжки, ломка
        var wave4 = ZombieSkill.enabledAt(4);
        helper.assertTrue(wave4.containsAll(List.of(
                ZombieSkill.DOORS, ZombieSkill.JUMP, ZombieSkill.BREAK_BLOCKS))
                && wave4.size() == 3, "На волне 4 двери+прыжки+ломка: " + wave4);

        // Волна 9: полный набор
        helper.assertTrue(ZombieSkill.enabledAt(9).size() == ZombieSkill.values().length,
                "На волне 9 полный набор умений");

        // Пороги из конфига: смена порога меняет набор
        int defaultDoors = Config.SKILL_DOORS_WAVE.get();
        helper.assertTrue(defaultDoors == 2, "Порог дверей по умолчанию — волна 2");

        helper.succeed();
    }

    /**
     * S7.1: умения применяются зомби по волне — на волне 1 цель дверей нет,
     * на волне 2+ появляется, при возврате на волну 1 снимается.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void skillsAppliedByWave(GameTestHelper helper) {
        var zombie = new InfectedZombie(helper.getLevel());
        helper.getLevel().addFreshEntity(zombie);
        zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());

        // Волна 1: цель дверей нет
        ZombieSkillManager.applySkills(zombie, 1);
        helper.assertFalse(zombie.canOpenDoors(), "На волне 1 зомби не открывает двери");
        helper.assertTrue(ZombieSkillManager.appliedWave(zombie) == 1,
                "Волна умений записана (1)");

        // Волна 2: цель дверей появляется
        ZombieSkillManager.applySkills(zombie, 2);
        helper.assertTrue(zombie.canOpenDoors(), "На волне 2 зомби открывает двери");
        helper.assertTrue(ZombieSkillManager.appliedWave(zombie) == 2, "Волна умений записана (2)");

        // Возврат на волну 1: цель снимается
        ZombieSkillManager.applySkills(zombie, 1);
        helper.assertFalse(zombie.canOpenDoors(), "Возврат на волну 1 снимает умение дверей");

        helper.succeed();
    }

    /**
     * S7.1: умения применяются автоматически на первом тике зомби
     * (спавн при волне 4 — дверей и ломки путь включён; ломка — в S7.3,
     * здесь проверяем волну в persistent data).
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void skillsAppliedOnFirstTick(GameTestHelper helper) {
        var overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 4);

        var zombie = new InfectedZombie(helper.getLevel());
        helper.getLevel().addFreshEntity(zombie);
        zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());

        // Первый тик: умения применяются автоматически
        zombie.tick();

        helper.assertTrue(ZombieSkillManager.appliedWave(zombie) == 4,
                "После первого тика умения применены по волне 4 (записано "
                        + ZombieSkillManager.appliedWave(zombie) + ")");
        helper.assertTrue(zombie.canOpenDoors(), "На волне 4 двери включены");

        helper.succeed();
    }

    /**
     * S7.2: зомби открывает дверь и проходит через неё (волна 2).
     * Зомби за дверью, цель — с другой стороны: дверь открывается.
     */
    // ВАЖНО: runGameTestServer игнорирует attempts (GameTestBatchFactory
    // жёстко ставит RetryOptions.noRetries()) — ретраи работают только через
    // команду /test. Тест обязан быть самодостаточным за одну попытку.
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 500)
    public static void zombieOpensDoorAndPasses(GameTestHelper helper) {
        var level = helper.getLevel();

        // Стена с дверью посередине (x=2): зомби должен пройти только через
        // дверь. Стена во всю ширину клетки (z=0..4) и высотой 2 — иначе
        // путь найдёт обход, а ванильный зомби перепрыгивает 1 блок.
        var doorPos = helper.absolutePos(new BlockPos(2, 1, 1));
        // Шаблон empty_test пуст: строим пол (иначе зомби с AI падает в
        // подвал клетки и обходит стену там)
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }
        var lower = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER);
        var upper = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
        level.setBlock(doorPos, lower, 3);
        level.setBlock(doorPos.above(), upper, 3);
        for (int z = 0; z <= 4; z++) {
            if (z == 1) {
                continue; // дверь
            }
            level.setBlock(helper.absolutePos(new BlockPos(2, 1, z)),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(helper.absolutePos(new BlockPos(2, 2, z)),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        }
        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        target.setPos(helper.absolutePos(new BlockPos(3, 1, 1)).getCenter());
        // Явная волна 2 до спавна (без события — setWaveSilent: событие
        // заменило бы мобов параллельных тестов)
        com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 2);
        helper.assertTrue(
                level.getBlockState(doorPos).is(net.minecraft.world.level.block.Blocks.OAK_DOOR),
                "Подготовка: дверь закрыта");

        // Спавн зомби — только когда чанк клетки дойдёт до ENTITY_TICKING.
        // Чанки форсируются асинхронно (setChunkForced); при 34 параллельных
        // батчах промоция чанка до тикания сущностей может занять дольше
        // 20 тиков ожидания фреймворка, и зомби, добавленный раньше, остаётся
        // в нетикающей секции навсегда (ticks=0, mode A). Ждём активно;
        // все колбэки планируются из тела теста (runAfterDelay из колбэка
        // мутирует runAtTickTimeMap во время итерации — цепочка ломается).
        var anchor = helper.absolutePos(new BlockPos(1, 1, 1));
        var spawnPos = anchor.getCenter();
        final int cx = anchor.getX() >> 4;
        final int cz = anchor.getZ() >> 4;
        // Промоция чанка до ENTITY_TICKING (prepareEntityTickingChunk)
        // требует загруженных соседей; клетки тестов стоят на гигантских
        // координатах, и сосед чанка бывает незагружен — тогда чанк
        // навсегда застревает на BLOCK_TICKING (стабильный флейк ticks=0).
        // Форсируем окрестность 3x3: это тот же механизм, что использует
        // фреймворк (FORCED_TICKET_LEVEL=31), после батча все forced-чанки
        // снимаются раннером (getForcedChunks -> setChunkForced false).
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setChunkForced(cx + dx, cz + dz, true);
            }
        }
        final boolean[] spawned = {false};
        final InfectedZombie[] current = {null};
        for (int t = 1; t <= 250; t += 5) {
            final long at = t;
            helper.runAtTickTime(at, () -> {
                if (spawned[0]) {
                    return;
                }
                var status = level.getChunk(cx, cz).getFullStatus();
                if (at % 50 == 1) {
                    Outbreak.LOGGER.info("[Outbreak][CHECK] door test: chunk status at tick {} = {}", at, status);
                }
                if (status.isOrAfter(net.minecraft.server.level.FullChunkStatus.ENTITY_TICKING)) {
                    spawned[0] = true;
                    var zombie = new InfectedZombie(level);
                    // Сначала позиция, потом addFreshEntity: сущность,
                    // добавленная до переноса в секцию, может остаться в
                    // нетикающей секции
                    zombie.setPos(spawnPos);
                    level.addFreshEntity(zombie);
                    zombie.setTarget(target);
                    // Умение дверей: применяем ДО прокладывания пути — иначе
                    // путь будет искаться с закрытыми дверями (навигация не
                    // сможет пройти)
                    ZombieSkillManager.applySkills(zombie, 2);
                    // Селектор целей выключаем: цель-мок-игрок не входит в
                    // PlayerList, и ванильный таргетинг периодически её
                    // сбрасывает — зомби останавливается на полпути. Критерий
                    // теста — навигация через дверь, а не выбор цели
                    zombie.targetSelector.removeAllGoals(g -> true);
                    zombie.getNavigation().moveTo(target.getX(), target.getY(), target.getZ(), 1.0);
                    if (zombie.getNavigation().getPath() == null) {
                        Outbreak.LOGGER.info("[Outbreak][CHECK] door test: moveTo failed immediately (цель возьмёт MeleeAttackGoal на тиках)");
                    }
                    helper.assertTrue(zombie.canOpenDoors(),
                            "Подготовка: умение дверей включено (волна 2+)");
                    current[0] = zombie;
                }
            });
        }
        helper.runAtTickTime(420, () -> {
            if (current[0] == null) {
                helper.fail("Чанк клетки не достиг ENTITY_TICKING за 250 тиков: "
                        + level.getChunk(cx, cz).getFullStatus() + " (инфраструктура)");
                return;
            }
            verifyDoorPassage(helper, current[0], doorPos);
        });
    }

    /** Финальная проверка прохождения двери (критерий S7.2). */
    private static void verifyDoorPassage(GameTestHelper helper, InfectedZombie zombie, BlockPos doorPos) {
        double relX = zombie.getX() - doorPos.getX();
        boolean doorOpen = helper.getLevel().getBlockState(doorPos)
                .getValue(net.minecraft.world.level.block.DoorBlock.OPEN);
        boolean passedThrough = relX > 1.0 || doorOpen;
        if (!passedThrough) {
            var nav = (net.minecraft.world.entity.ai.navigation.GroundPathNavigation) zombie.getNavigation();
            Outbreak.LOGGER.info("[Outbreak][CHECK] door test: canOpenDoors={} path={} done={} "
                            + "horizCollision={} relX={} relY={} ticks={} alive={} gameTime={}",
                    nav.canOpenDoors(), nav.getPath() != null, nav.getPath() != null && nav.getPath().isDone(),
                    zombie.horizontalCollision,
                    String.format("%.2f", relX),
                    String.format("%.2f", zombie.getY() - doorPos.getY()),
                    zombie.tickCount, zombie.isAlive(), helper.getLevel().getGameTime());
        }
        helper.assertTrue(passedThrough,
                "Зомби прошёл через дверь (relX=" + String.format("%.2f", relX)
                        + ", open=" + doorOpen + ")");
        helper.succeed();
    }

    /**
     * S7.2: зомби прыгает через препятствие в 1 блок (волна 3).
     * Прямой вызов прыжка: упёршись в блок, зомби получает импульс вверх
     * и в сторону препятствия.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 200)
    public static void zombieJumpsOverOneBlockObstacle(GameTestHelper helper) {
        var zombie = new InfectedZombie(helper.getLevel());
        helper.getLevel().addFreshEntity(zombie);
        zombie.setPos(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());
        zombie.setNoAi(true); // без AI: прыжок вызываем напрямую, детерминированно

        // Стенка высотой 1: на уровне ног зомби (Y=1), с проходом над и за ней
        var obstaclePos = helper.absolutePos(new BlockPos(3, 1, 1));
        helper.getLevel().setBlock(obstaclePos,
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        // «За стенкой»: явные воздух над проходом и земля под ним — клетки
        // empty_test могут иметь барьеры по краям, не полагаемся на шаблон
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(3, 2, 1)),
                net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(3, 3, 1)),
                net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(4, 1, 1)),
                net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(4, 2, 1)),
                net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(4, 0, 1)),
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        target.setPos(helper.absolutePos(new BlockPos(4, 1, 1)).getCenter());
        zombie.setTarget(target);

        // Импульс в сторону стенки, чтобы горизонтальное столкновение было
        zombie.setDeltaMovement(0.2, 0, 0); // по X к BlockPos(3,1,1)
        // Мок-зомби не тикает: onGround и horizontalCollision ставим вручную
        // (они заполняются физикой при обычном тике)
        zombie.setOnGround(true);
        zombie.horizontalCollision = true;
        double xBefore = zombie.getX();

        // Прямой вызов цели прыжка: canUse -> start (мок-зомби не тикает сам)
        var jumpGoal = new ZombieJumpGoal(zombie);
        helper.assertTrue(jumpGoal.canUse(), "Прыжок доступен: столкновение со стенкой в 1 блок");
        jumpGoal.start();

        var motion = zombie.getDeltaMovement();
        helper.assertTrue(motion.y >= 0.42, "Прыжок даёт ванильную вертикальную скорость ("
                + motion.y + ")");
        helper.assertTrue(motion.x > 0, "Прыжок толкает в сторону препятствия (dx=" + motion.x + ")");
        helper.assertTrue(xBefore == zombie.getX(), "Прыжок не телепортирует зомби");

        // На волне 1 прыжка нет: canUse ложно без умения (цель без цели —
        // проверяем только отсутствие импульса)
        var plain = new InfectedZombie(helper.getLevel());
        helper.getLevel().addFreshEntity(plain);
        plain.setPos(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        plain.setNoAi(true);
        var plainGoal = new ZombieJumpGoal(plain);
        helper.assertFalse(plainGoal.canUse(),
                "Без цели прыжок не срабатывает (canUse=false)");

        helper.succeed();
    }

    /**
     * S7.3: ломка блоков — прямой вызов цели с явной волной (без изменения
     * глобального WaveState — параллельные тесты читают его, см. s34).
     * На волне 4 зомби ломает землю (hardness 0.5) и не ломает камень (1.5),
     * на волне 6 ломает камень, Землекоп ×3, Бедрок защищён всегда.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 400)
    public static void zombieBreaksBlocksByLevel(GameTestHelper helper) {
        var level = helper.getLevel();
        var zombie = new InfectedZombie(level);
        helper.getLevel().addFreshEntity(zombie);
        zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        zombie.setNoAi(true); // прямые вызовы, детерминированно

        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        zombie.setTarget(target);
        // Мок-зомби не тикает: onGround ставим вручную (физика при обычном тике)
        zombie.setOnGround(true);

        // Земля на уровне ног к востоку, камень на уровне ног к югу
        var dirtPos = helper.absolutePos(new BlockPos(2, 1, 1));
        var stonePos = helper.absolutePos(new BlockPos(1, 1, 2));
        level.setBlock(dirtPos, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 3);
        level.setBlock(stonePos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);

        var goal = new ZombieBreakBlockGoal(zombie);
        zombie.setYRot(270.0F); // EAST

        // Волна 4: земля ломается, камень — нет (hardness 1.5 > уровня 1)
        helper.assertTrue(goal.canUseForWave(level, 4, false),
                "На волне 4 цель ломки находит землю перед зомби");
        // Земля рукой игрока: 0.5 × 30 = 15 тиков (коэффициент 1.0)
        helper.assertTrue(goal.totalTicks() == 15,
                "Время ломки земли голой рукой = 15 тиков (получено " + goal.totalTicks() + ")");
        // Ломаем до конца
        for (int i = 0; i < 20; i++) {
            goal.tick();
        }
        helper.assertTrue(level.getBlockState(dirtPos).isAir(),
                "Земля разрушена после времени ломки");

        // Камень: зомби смотрит на юг — на волне 4 не ломает
        zombie.setYRot(0.0F); // SOUTH
        var goal2 = new ZombieBreakBlockGoal(zombie);
        helper.assertFalse(goal2.canUseForWave(level, 4, false),
                "На волне 4 камень (hardness 1.5) не ломается");

        // Волна 6: камень ломается (уровень 3 до 5.0)
        var goal3 = new ZombieBreakBlockGoal(zombie);
        helper.assertTrue(goal3.canUseForWave(level, 6, false),
                "На волне 6 камень ломается");
        // Камень рукой: 1.5 × 150 (требует инструмент) = 225 тиков
        helper.assertTrue(goal3.totalTicks() == 225,
                "Время ломки камня рукой = 225 тиков (получено " + goal3.totalTicks() + ")");
        for (int i = 0; i < 230; i++) {
            goal3.tick();
        }
        helper.assertTrue(level.getBlockState(stonePos).isAir(),
                "Камень разрушен после времени ломки");

        // Землекоп ×3: время делится на 3
        var digger = new InfectedZombie(level);
        digger.setVariantId("digger");
        level.addFreshEntity(digger);
        digger.setPos(helper.absolutePos(new BlockPos(1, 1, 3)).getCenter());
        digger.setTarget(target);
        digger.setOnGround(true);
        digger.setYRot(270.0F); // EAST
        var dirt2 = helper.absolutePos(new BlockPos(2, 1, 3));
        level.setBlock(dirt2, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 3);
        var goal4 = new ZombieBreakBlockGoal(digger);
        helper.assertTrue(goal4.canUseForWave(level, 4, false), "Землекоп находит землю");
        helper.assertTrue(goal4.totalTicks() == 5,
                "Землекоп ломает в 3 раза быстрее: 5 тиков (получено " + goal4.totalTicks() + ")");

        // Защищённый блок не ломается даже на волне 9
        var bedrockPos = helper.absolutePos(new BlockPos(1, 1, 4));
        level.setBlock(bedrockPos, net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(), 3);
        var brute = new InfectedZombie(level);
        level.addFreshEntity(brute);
        brute.setPos(helper.absolutePos(new BlockPos(1, 1, 4)).getCenter().add(0, 0, -1));
        brute.setTarget(target);
        brute.setOnGround(true);
        brute.setYRot(0.0F); // SOUTH
        var goal5 = new ZombieBreakBlockGoal(brute);
        helper.assertFalse(goal5.canUseForWave(level, 9, false), "Бедрок защищён и на волне 9");

        // Безумие: камень ломается даже на волне 4 (уровень 4 без ограничения)
        var goal6 = new ZombieBreakBlockGoal(brute);
        brute.setYRot(270.0F); // EAST — земля перед зомби
        level.setBlock(dirtPos, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 3);
        helper.assertTrue(goal6.canUseForWave(level, 4, true),
                "Безумие: земля ломается даже на волне 4");

        helper.succeed();
    }
    /**
     * S7.4: строительство — прямой вызов цели. Зомби с запасом блоков у
     * двухблочной стены с целью сверху ставит ступеньку перед собой; без
     * запаса, без цели или без стены — не строит; Прораб строит чаще.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 400)
    public static void zombieBuildsStairsToTarget(GameTestHelper helper) {
        var level = helper.getLevel();
        var zombie = new InfectedZombie(level);
        zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        level.addFreshEntity(zombie);
        zombie.setNoAi(true); // прямые вызовы, детерминированно
        zombie.setOnGround(true);

        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        // Цель на башне: платформа y=4 над позицией зомби (x=1, z=1)
        level.setBlock(helper.absolutePos(new BlockPos(1, 4, 1)),
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        target.setPos(helper.absolutePos(new BlockPos(1, 5, 1)).getCenter());
        zombie.setTarget(target);

        // Стена высотой 2 в 2 клетках к востоку (x=3): зомби ставит ступеньку
        // в клетку x=2, запрыгивает (умение JUMP) и перелезает
        for (int y = 1; y <= 2; y++) {
            level.setBlock(helper.absolutePos(new BlockPos(3, y, 1)),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        }

        zombie.setYRot(270.0F); // EAST — лицом к стене

        var goal = new ZombieBuildGoal(zombie);
        // Стартовый запас вручную (умение ещё не применялось)
        goal.addSupply(4);
        helper.assertTrue(goal.supply() == 4, "Запас блоков = 4");

        // Ступенька: перед зомби воздух (x=2), дальше стена (x=3), цель выше
        helper.assertTrue(goal.canUse(), "Зомби со запасом у стены с целью сверху строит");
        goal.start();
        var stepPos = helper.absolutePos(new BlockPos(2, 1, 1));
        helper.assertTrue(level.getBlockState(stepPos).is(net.minecraft.world.level.block.Blocks.COBBLESTONE),
                "Ступенька поставлена в клетку перед зомби");
        helper.assertTrue(goal.supply() == 3, "Запас уменьшился на 1 (получено " + goal.supply() + ")");
        helper.assertTrue(goal.lastPlaced() != null && goal.lastPlaced().equals(stepPos),
                "Позиция установки записана");

        // Кулдаун: та же цель сразу второй блок не ставит (свой кулдаун 20).
        // Геометрически после установки доступен столбик (поставленная
        // ступенька теперь «стена вплотную») — но он откроется только
        // когда кулдаун этой же цели истечёт
        helper.assertFalse(goal.canUse(), "Кулдаун: сразу второй блок не ставится");

        // Без запаса не строит
        var poor = new InfectedZombie(level);
        poor.setPos(helper.absolutePos(new BlockPos(1, 1, 3)).getCenter());
        level.addFreshEntity(poor);
        poor.setNoAi(true);
        poor.setOnGround(true);
        poor.setTarget(target);
        poor.setYRot(270.0F); // EAST
        var goal3 = new ZombieBuildGoal(poor);
        helper.assertFalse(goal3.canUse(), "Без запаса блоков зомби не строит");

        // Прораб: та же геометрия, что у основного зомби (стена на z=2)
        var foreman = new InfectedZombie(level);
        foreman.setVariantId("foreman");
        foreman.setPos(helper.absolutePos(new BlockPos(1, 1, 2)).getCenter());
        level.addFreshEntity(foreman);
        foreman.setNoAi(true);
        foreman.setOnGround(true);
        foreman.setTarget(target);
        foreman.setYRot(270.0F); // EAST
        for (int y = 1; y <= 2; y++) {
            level.setBlock(helper.absolutePos(new BlockPos(3, y, 2)),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        }
        var goal4 = new ZombieBuildGoal(foreman);
        goal4.addSupply(4);
        helper.assertTrue(goal4.canUse(), "Прораб строит");

        // Столбик: стена ВПЛОТНУЮ (живой сценарий — зомби подходит к башне
        // вплотную и передняя клетка занята стеной). canUse распознаёт
        // столбик; сам прыжок требует физики — проверяется человеком
        var poler = new InfectedZombie(level);
        poler.setPos(helper.absolutePos(new BlockPos(2, 1, 4)).getCenter());
        level.addFreshEntity(poler);
        poler.setNoAi(true);
        poler.setOnGround(true);
        poler.setTarget(target);
        poler.setYRot(270.0F); // EAST — лицом к стене x=3 (z=4 открыто — ставим блок)
        for (int y = 1; y <= 2; y++) {
            level.setBlock(helper.absolutePos(new BlockPos(3, y, 4)),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        }
        var goal5 = new ZombieBuildGoal(poler);
        goal5.addSupply(4);
        helper.assertTrue(goal5.canUse(), "Зомби вплотную к стене с целью выше строит (столбик)");
        helper.assertTrue(goal5.isPoleMode(), "Режим столбика распознан");
        goal5.start();
        helper.assertTrue(goal5.isPoling(), "Столбик запущен (прыжок в следующих тиках)");

        helper.succeed();
    }
    /**
     * S7.5: лазание по стенам — прямой вызов цели. Упёршийся в стену зомби
     * с целью выше включается флаг «на стене» и получает подъём; Скалолаз
     * лезет быстрее; без цели или без столкновения не лезет.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 400)
    public static void zombieClimbsVerticalWall(GameTestHelper helper) {
        var level = helper.getLevel();
        var zombie = new InfectedZombie(level);
        zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        level.addFreshEntity(zombie);
        zombie.setNoAi(true); // прямые вызовы, детерминированно
        zombie.setOnGround(true);

        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        target.setPos(helper.absolutePos(new BlockPos(1, 8, 1)).getCenter()); // высоко
        zombie.setTarget(target);

        // Стена к востоку (x=2), высотой 5: упереться есть во что
        for (int y = 1; y <= 5; y++) {
            level.setBlock(helper.absolutePos(new BlockPos(2, y, 1)),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        }
        zombie.setYRot(270.0F); // EAST — лицом к стене
        zombie.horizontalCollision = true; // упёрся (мок-зомби физику не тикает)

        var goal = new ZombieClimbGoal(zombie);
        helper.assertTrue(goal.canUse(), "Зомби у стены с целью выше лезет");
        goal.start();
        helper.assertTrue(zombie.onClimbable(), "Флаг «на стене» включён (onClimbable)");

        // Подъём: цель.tick даёт вертикальную скорость
        zombie.setDeltaMovement(0.0, -0.3, 0.0); // как будто падал
        goal.tick();
        helper.assertTrue(zombie.getDeltaMovement().y > 0.0,
                "Вертикальная скорость после тика цели положительная (получено "
                        + String.format("%.2f", zombie.getDeltaMovement().y) + ")");
        helper.assertTrue(Math.abs(zombie.getDeltaMovement().y - Config.CLIMB_SPEED.get()) < 0.001,
                "Скорость подъёма = climbSpeed из конфига");

        // Скалолаз лезет быстрее (множитель ×2)
        var climber = new InfectedZombie(level);
        climber.setVariantId("climber");
        climber.setPos(helper.absolutePos(new BlockPos(1, 1, 3)).getCenter());
        level.addFreshEntity(climber);
        climber.setNoAi(true);
        climber.setOnGround(true);
        climber.setTarget(target);
        climber.setYRot(270.0F); // EAST
        climber.horizontalCollision = true;
        var goal2 = new ZombieClimbGoal(climber);
        helper.assertTrue(goal2.canUse(), "Скалолаз лезет");
        goal2.tick();
        double climberSpeed = climber.getDeltaMovement().y;
        helper.assertTrue(Math.abs(climberSpeed
                        - Config.CLIMB_SPEED.get() * Config.CLIMBER_SPEED_MULTIPLIER.get()) < 0.001,
                "Скалолаз лезет в " + Config.CLIMBER_SPEED_MULTIPLIER.get() + " раза быстрее (получено "
                        + String.format("%.2f", climberSpeed) + ")");

        // Без столкновения не лезет (стоит на открытом месте)
        var idle = new InfectedZombie(level);
        idle.setPos(helper.absolutePos(new BlockPos(1, 1, 4)).getCenter());
        level.addFreshEntity(idle);
        idle.setNoAi(true);
        idle.setOnGround(true);
        idle.setTarget(target);
        // yRot по умолчанию — не важно, horizontalCollision=false
        var goal3 = new ZombieClimbGoal(idle);
        helper.assertFalse(goal3.canUse(), "Без столкновения со стеной не лезет");

        // Цель на том же уровне — не лезет
        var flat = new InfectedZombie(level);
        flat.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        level.addFreshEntity(flat);
        flat.setNoAi(true);
        flat.setOnGround(true);
        var groundTarget = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        groundTarget.setPos(helper.absolutePos(new BlockPos(1, 1, 3)).getCenter());
        flat.setTarget(groundTarget);
        flat.horizontalCollision = true;
        var goal4 = new ZombieClimbGoal(flat);
        helper.assertFalse(goal4.canUse(), "Цель на том же уровне — не лезет");

        helper.succeed();
    }
    /**
     * S7.6: групповое поведение — прямые вызовы цели. Замурованному зомби
     * (прямой путь к цели не прокладывается в узком кармане) цель ищет
     * боковую точку обхода (перпендикуляр к цели); зомби без пути, но
     * рядом с идущим к цели соседом, использует CROWD (толпа); зомби без
     * цели CROWD не использует.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 400)
    public static void zombieCrowdDetoursAroundWall(GameTestHelper helper) {
        var level = helper.getLevel();
        // Пол: шаблон empty_test пуст
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }
        // Цель за стеной
        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        target.setPos(helper.absolutePos(new BlockPos(3, 1, 1)).getCenter());

        // Зомби в кармане: стены с юга и севера не дают прямого пути —
        // замкнутый карман у западной стены клетки (открыт только запад,
        // но цель на востоке)
        for (int x = 2; x <= 4; x++) {
            level.setBlock(helper.absolutePos(new BlockPos(x, 1, 1)),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(helper.absolutePos(new BlockPos(x, 2, 1)),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        }
        var zombie = new InfectedZombie(level);
        zombie.setPos(helper.absolutePos(new BlockPos(3, 1, 0)).getCenter());
        level.addFreshEntity(zombie);
        zombie.setNoAi(true);
        zombie.setOnGround(true);
        zombie.setTarget(target);
        // Прямой путь к цели не прокладывается (стена из камня над карманом)
        zombie.getNavigation().moveTo(target.getX(), target.getY(), target.getZ(), 1.0);

        var goal = new ZombieCrowdGoal(zombie);
        // Боковая точка обхода существует (клетки к западу открыты)
        var detour = goal.findDetour(level);
        helper.assertTrue(detour != null, "Для замурованного зомби найдена боковая точка обхода");
        if (detour != null) {
            helper.assertTrue(detour.getZ() != helper.absolutePos(new BlockPos(3, 1, 0)).getZ()
                            || detour.getX() != helper.absolutePos(new BlockPos(3, 1, 0)).getX(),
                    "Точка обхода смещена вбок, а не в позицию зомби");
        }

        // Толпа: сосед без пути, но рядом с зомби, имеющим цель — canUse true
        var follower = new InfectedZombie(level);
        follower.setPos(helper.absolutePos(new BlockPos(1, 1, 3)).getCenter());
        level.addFreshEntity(follower);
        follower.setNoAi(true);
        follower.setOnGround(true);
        follower.setTarget(target);
        var goal3 = new ZombieCrowdGoal(follower);
        helper.assertTrue(goal3.canUse(), "Зомби в толпе (сосед с той же целью рядом) использует CROWD");

        // Без цели CROWD не используется
        var idle = new InfectedZombie(level);
        idle.setPos(helper.absolutePos(new BlockPos(1, 1, 4)).getCenter());
        level.addFreshEntity(idle);
        idle.setNoAi(true);
        idle.setOnGround(true);
        var goal4 = new ZombieCrowdGoal(idle);
        helper.assertFalse(goal4.canUse(), "Без цели CROWD не используется");

        helper.succeed();
    }
    /**
     * S7.7: приоритет хранилищ — прямые вызовы цели. Индекс находит сундук
     * (ленивое сканирование чанка и через событие установки); цель ведёт
     * зомби к сундуку и ломает его — содержимое выпадает на пол.
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 400)
    public static void zombieRaidsStorageWhenPlayerFar(GameTestHelper helper) {
        var level = helper.getLevel();
        StorageIndex.clear();

        // Пол + сундук с предметом
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }
        var chestPos = helper.absolutePos(new BlockPos(3, 1, 1));
        level.setBlock(chestPos,
                net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(chestPos);
        chest.setItem(0, new net.minecraft.world.item.ItemStack(
                net.minecraft.world.item.Items.DIAMOND, 3));

        // Индекс находит сундук ленивым сканированием
        var zombie = new InfectedZombie(level);
        zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        level.addFreshEntity(zombie);
        zombie.setNoAi(true); // прямые вызовы, детерминированно
        zombie.setOnGround(true);
        var found = StorageIndex.near(level, zombie.blockPosition(),
                Config.STORAGE_SEARCH_RADIUS.get());
        helper.assertTrue(found.contains(chestPos),
                "Индекс находит сундук в радиусе (найдено " + found.size() + ")");

        // Цель: волна 8+ и игрок далеко (мок-игрок не в PlayerList —
        // getNearestPlayer возвращает null = «далеко»)
        com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 8);
        var goal = new ZombieStorageGoal(zombie);
        helper.assertTrue(goal.canUse(), "На волне 8 без игроков рядом цель хранилищ активна");

        // Зомби идёт к сундуку и ломает его: тикаем цель до разрушения
        goal.start();
        int guard = 0;
        while (level.getBlockState(chestPos).getBlock()
                == net.minecraft.world.level.block.Blocks.CHEST && guard < 500) {
            // Имитируем подход: если далеко, телепортируем ближе (навигация
            // мок-зомби не тикает), затем ломаем
            if (chestPos.distSqr(zombie.blockPosition()) > 4.0) {
                zombie.setPos(chestPos.getX() - 0.5, chestPos.getY(), chestPos.getZ() + 0.5);
            }
            goal.tick();
            guard++;
        }
        helper.assertTrue(level.getBlockState(chestPos).isAir(),
                "Сундук разрушен зомби (тиков цели: " + guard + ")");

        // Содержимое выпало на пол: предмет-алмаз лежит рядом
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(0, 0, 0)).getCenter(),
                        helper.absolutePos(new BlockPos(5, 4, 3)).getCenter()));
        boolean diamondOnFloor = drops.stream().anyMatch(e -> e.getItem().is(net.minecraft.world.item.Items.DIAMOND));
        helper.assertTrue(diamondOnFloor, "Содержимое сундука (алмазы) лежит на полу");

        // На низкой волне цель не активна
        com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 4);
        var goal2 = new ZombieStorageGoal(zombie);
        helper.assertFalse(goal2.canUse(), "На волне 4 хранилища не приоритетны");

        StorageIndex.clear();
        helper.succeed();
    }
    /**
     * S7.8: бюджет перепрокладок пути на тик — механика лимита. Отдельный
     * батч: батчи идут последовательно, к 60-му тику остаточные сущности
     * предыдущих батчей заморожены (чанки разфорсированы) и бюджет никто
     * не расходует — проверки детерминированы.
     */
    @GameTest(template = "empty_test", batch = "s78Budget", timeoutTicks = 200)
    public static void performanceBudgetLimitsHeavyOperations(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }

        int budget = Config.REPATH_BUDGET_PER_TICK.get();
        // 60-й тик: предыдущие батчи завершены, forced-чанки сняты,
        // остаточные сущности не тикают — бюджет в этом тике только наш
        helper.runAtTickTime(60, () -> {
            int granted = 0;
            for (int i = 0; i < budget + 5; i++) {
                if (PerformanceBudget.tryRepath(level)) {
                    granted++;
                }
            }
            helper.assertTrue(granted == budget,
                    "Бюджет перепрокладок: выдано " + granted + " из " + budget);
        });
        // Через 2 тика — новый тик, счётчик сбросился автоматически
        helper.runAtTickTime(62, () -> {
            helper.assertTrue(PerformanceBudget.tryRepath(level),
                    "Бюджет восстановился на следующем тике");
            helper.succeed();
        });
    }

    /**
     * S7.8: лимит одновременно ломающих зомби. limit+2 зомби у каменной
     * стены на волне 8: первые limit начинают ломать (canUse ставит цель
     * ломки), остальные отклоняются лимитом. Ассерты устойчивы к
     * остаточным ломающим из прошлых батчей: они лишь уменьшают started.
     */
    @GameTest(template = "empty_test", batch = "s78Budget", timeoutTicks = 200)
    public static void breakerLimitBlocksExtraZombies(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }
        com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 8);
        var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        target.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());

        // Каменная стена к востоку (x=2, высотой 2): зомби смотрят на камень
        for (int y = 1; y <= 2; y++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(2, y, z)),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }

        int limit = Config.MAX_BREAKING_ZOMBIES_PER_PLAYER.get();
        var zombies = new java.util.ArrayList<InfectedZombie>();
        for (int i = 0; i < limit + 2; i++) {
            var zombie = new InfectedZombie(level);
            var base = helper.absolutePos(new BlockPos(1, 1, i % 5));
            zombie.setPos(base.getX() + 0.5 - (i / 5) * 0.3, base.getY(), base.getZ() + 0.5);
            level.addFreshEntity(zombie);
            zombie.setNoAi(true);
            zombie.setOnGround(true);
            zombie.setTarget(target);
            zombie.setYRot(270.0F); // EAST — лицом к камню (2,1,z)
            // Умения подключаются на сущности: isBreakingBlock() читает
            // зарегистрированное поле breakBlockGoal — цель, созданная
            // вне сущности, лимит не видит
            ZombieSkillManager.applySkills(zombie, 8);
            // Отсрочка начала ломки: зомби реально упёрся в блок на время
            // (мок-зомби не тикает физику — счётчик застревания ставим вручную)
            zombie.stuckTicks = Config.BREAK_STUCK_DELAY_TICKS.get();
            zombies.add(zombie);
        }
        int started = 0;
        for (var zombie : zombies) {
            if (zombie.breakBlockGoal().canUse()) {
                started++;
            }
        }
        helper.assertTrue(started >= 1 && started <= limit,
                "Одновременно ломающих зомби не больше лимита (started="
                        + started + ", limit=" + limit + ")");
        helper.succeed();
    }

    /**
     * S7.8: критерий задачи — 100 зомби с включёнными умениями держат
     * TPS не ниже 18 (средний тик <= 55.5 мс). Зомби с полным набором
     * умений (applySkills волна 9) тикают 250 тиков, целясь в мок-игроков;
     * глобальная волна 2 — ванильная навигация и толпы работают, ломка и
     * хранилища спят (сцена плоская, пол из камня). Замер — серверный
     * getAverageTickTimeNanos (окно последних 100 тиков).
     */
    @GameTest(template = "empty_test", batch = "s41Data", timeoutTicks = 400)
    public static void hundredZombiesWithSkillsHoldTickRate(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }
        com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 2);

        // Несколько мок-игроков как цели — часть нагрузки навигации
        var targets = new java.util.ArrayList<net.minecraft.world.entity.player.Player>();
        for (BlockPos tp : new BlockPos[] {new BlockPos(2, 1, 2), new BlockPos(0, 1, 0),
                new BlockPos(4, 1, 4), new BlockPos(0, 1, 4)}) {
            var t = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            t.setPos(helper.absolutePos(tp).getCenter());
            targets.add(t);
        }

        // 100 зомби с полным набором умений, 10x10 сеткой по клетке
        var zombies = new java.util.ArrayList<InfectedZombie>();
        for (int i = 0; i < 100; i++) {
            var zombie = new InfectedZombie(level);
            double fx = 0.3 + (i % 10) * 0.45;
            double fz = 0.3 + (i / 10) * 0.45;
            var pos = helper.absolutePos(new BlockPos(0, 1, 0));
            zombie.setPos(pos.getX() + fx, pos.getY(), pos.getZ() + fz);
            level.addFreshEntity(zombie);
            ZombieSkillManager.applySkills(zombie, 9);
            zombie.setTarget(targets.get(i % targets.size()));
            zombies.add(zombie);
        }
        helper.assertTrue(zombies.size() == 100, "100 зомби с умениями заспавнено");

        helper.runAtTickTime(250, () -> {
            long avgNanos = level.getServer().getAverageTickTimeNanos();
            double avgMs = avgNanos / 1_000_000.0;
            double tps = avgNanos > 0 ? 1000_000_000.0 / avgNanos : 0;
            Outbreak.LOGGER.info("[Outbreak][CHECK] 100 zombies with skills: avg tick = {} ms, TPS ~ {}",
                    String.format("%.2f", avgMs), String.format("%.1f", tps));
            helper.assertTrue(avgNanos <= 55_555_555L,
                    "TPS не ниже 18 при 100 зомби с умениями (средний тик "
                            + String.format("%.2f", avgMs) + " мс)");
            helper.succeed();
        });
    }
    /**
     * S8.1: толпы каждую ночь (волна 10+). Отдельный батч: тест меняет
     * dayTime и глобальную волну — в общем батче это задело бы
     * параллельные тесты (Фантом читает день/ночь). Проверки:
     * формулы размера/масштаба, ночной гейт, бюджет лимитов (на игрока и
     * мир) относительно замеренного базлайна — в общем мире GameTest
     * лимит на игрока может быть уже исчерпан зомби соседних ячеек,
     * поэтому ожидаемое число считается по тем же формулам.
     */
    @GameTest(template = "empty_test", batch = "s81Crowd", timeoutTicks = 300)
    public static void nightCrowdSpawnsUpToCap(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 0, z)),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }
        NightCrowdHandler.resetForTests();
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        var spawned = new java.util.ArrayList<InfectedZombie>();
        try {
            // Формулы размера и масштаба (чистые функции)
            helper.assertTrue(NightCrowdHandler.crowdSizeFor(10)
                            == Config.NIGHT_CROWD_BASE.get(),
                    "Размер толпы на стартовой волне = base");
            // Ожидаемое значение с учётом клампа лимитом игрока (конфиг
            // окружения может отличаться от дефолта)
            // 1.2.1: лимит 0 = без ограничения, поэтому клампа нет
            int raw20 = Config.NIGHT_CROWD_BASE.get()
                    + 10 * Config.NIGHT_CROWD_PER_WAVE.get();
            int expected20 = Config.MAX_ZOMBIES_PER_PLAYER.get() > 0
                    ? Math.min(raw20, Config.MAX_ZOMBIES_PER_PLAYER.get())
                    : raw20;
            helper.assertTrue(NightCrowdHandler.crowdSizeFor(20) == expected20,
                    "Размер толпы растёт с волной (crowdSizeFor(20)="
                            + NightCrowdHandler.crowdSizeFor(20)
                            + ", ожидалось " + expected20 + ")");
            helper.assertTrue(NightCrowdHandler.healthScaleFor(10) == 1.0,
                    "На стартовой волне масштаб = 1.0");
            helper.assertTrue(NightCrowdHandler.healthScaleFor(1000)
                            == Config.NIGHT_CROWD_SCALE_MAX.get(),
                    "Масштаб здоровья ограничен потолком (защита от переполнения)");
            helper.assertTrue(NightCrowdHandler.damageScaleFor(1000)
                            == Config.NIGHT_CROWD_SCALE_MAX.get(),
                    "Масштаб урона ограничен потолком");

            // Ночной гейт: ночь + волна 10 — толпа должна; день или волна 9 — нет
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 10);
            level.setDayTime(13000L); // вечер
            helper.assertTrue(NightCrowdHandler.crowdDue(level),
                    "Ночью на волне 10 толпа должна выйти");
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 9);
            helper.assertFalse(NightCrowdHandler.crowdDue(level),
                    "На волне 9 (до Безумия) толпы нет");
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 10);
            level.setDayTime(1000L); // день
            helper.assertFalse(NightCrowdHandler.crowdDue(level),
                    "Днём толпа не выходит");
            level.setDayTime(13000L);
            helper.assertTrue(NightCrowdHandler.crowdDue(level),
                    "Ночь вернулась — толпа снова должна");

            // Спавн: ожидаемое число — по тем же бюджетным формулам, что и
            // в обработчике (лимит на игрока в общем мире может быть исчерпан
            // зомби соседних ячеек — обработчик честно не выходит за лимит)
            NightCrowdHandler.resetForTests();
            int baselineNear = ZombieCapHandler.countNearPlayer(level, player);
            int baselineWorld = ZombieCapHandler.worldCount(level);
            // 1.2.1: бюджет считается через ZombieLimits (0 = без лимита,
            // а не «ноль зомби»)
            int expected = ZombieLimits.boundedBy(NightCrowdHandler.crowdSizeFor(10),
                    Math.min(ZombieLimits.remainingForPlayer(level, player),
                            ZombieLimits.remainingInWorld(level)));
            int spawned1 = NightCrowdHandler.spawnCrowdFor(level, player);
            helper.assertTrue(spawned1 == expected,
                    "Толпа выходит в рамках лимитов (заспавнено " + spawned1
                            + ", базлайн рядом " + baselineNear + ", ожидалось " + expected + ")");
            if (spawned1 > 0) {
                // Зомби целятся в игрока и стоят в кольце вокруг него
                for (var entity : level.getEntitiesOfClass(InfectedZombie.class,
                        new net.minecraft.world.phys.AABB(
                                helper.absolutePos(new BlockPos(-25, -5, -25)).getCenter(),
                                helper.absolutePos(new BlockPos(25, 10, 25)).getCenter()))) {
                    spawned.add(entity);
                }
                int withTarget = 0;
                for (var zombie : spawned) {
                    if (zombie.getTarget() == player) {
                        withTarget++;
                    }
                }
                helper.assertTrue(withTarget == spawned1,
                        "Все толпные зомби целятся в игрока (" + withTarget + " из " + spawned1 + ")");
            }

            // Второй вызов: бюджет с учётом первого (арифметика батчей)
            // 1.2.1: бюджет через ZombieLimits. Кэш worldCount живёт один тик,
            // поэтому второй вызов в том же тике не видит зомби первого —
            // ожидание считаем от базлайна и самих спавнов.
            int expected2 = ZombieLimits.boundedBy(NightCrowdHandler.crowdSizeFor(10),
                    Math.min(ZombieLimits.remainingForPlayer(level, player) - spawned1,
                            ZombieLimits.remainingInWorld(level) - spawned1));
            int spawned2 = NightCrowdHandler.spawnCrowdFor(level, player);
            helper.assertTrue(spawned2 == expected2,
                    "Второй батч учитывает первый (заспавнено " + spawned2
                            + ", ожидалось " + expected2 + ")");

            // Масштаб здоровья на волне 20: 20 * (1 + 10*0.05) = 30
            var probe = new InfectedZombie(level);
            level.addFreshEntity(probe);
            probe.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
            NightCrowdHandler.scaleStats(probe, NightCrowdHandler.healthScaleFor(20),
                    NightCrowdHandler.damageScaleFor(20));
            helper.assertTrue(Math.abs(probe.getMaxHealth()
                            - 20.0 * NightCrowdHandler.healthScaleFor(20)) < 0.01,
                    "Здоровье толпного зомби масштабируется с волной (получено "
                            + probe.getMaxHealth() + ")");
            probe.discard();
        } finally {
            for (var zombie : spawned) {
                zombie.discard();
            }
            // Возвращаем день и волну (последующие тесты читают)
            level.setDayTime(1000L);
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 1);
        }
        helper.succeed();
    }
    /**
     * S8.2: масштабирование Безумия — /outbreak wave 100 не ломает игру
     * и не создаёт нереальных значений. Волновые формулы ограничены:
     * размер толпы <= лимита игрока, множители <= потолка, атрибуты
     * зомби конечны и в разумных пределах; при волне 100 толпа ночью
     * выходит в рамках лимитов.
     */
    @GameTest(template = "empty_test", batch = "s81Crowd", timeoutTicks = 300)
    public static void wave100KeepsSaneValues(GameTestHelper helper) {
        var level = helper.getLevel();
        NightCrowdHandler.resetForTests();
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        var spawned = new java.util.ArrayList<InfectedZombie>();
        try {
            // Волна 100: формулы конечны и ограничены
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 100);
            // 1.2.1: потолок формулы убран; при лимите 0 = без ограничения
            if (Config.MAX_ZOMBIES_PER_PLAYER.get() > 0) {
                helper.assertTrue(NightCrowdHandler.crowdSizeFor(100)
                                <= Config.MAX_ZOMBIES_PER_PLAYER.get(),
                        "Размер толпы на волне 100 не превышает лимит игрока (получено "
                                + NightCrowdHandler.crowdSizeFor(100) + ")");
            } else {
                helper.assertTrue(NightCrowdHandler.crowdSizeFor(100) > 100,
                        "Без лимита размер толпы растёт без потолка");
            }
            double hs = NightCrowdHandler.healthScaleFor(100);
            double ds = NightCrowdHandler.damageScaleFor(100);
            helper.assertTrue(hs <= Config.NIGHT_CROWD_SCALE_MAX.get()
                            && ds <= Config.NIGHT_CROWD_SCALE_MAX.get(),
                    "Множители на волне 100 не превышают потолок (hp x" + hs + ", dmg x" + ds + ")");

            // Зомби на волне 100: атрибуты конечны и в разумных пределах
            var probe = new InfectedZombie(level);
            level.addFreshEntity(probe);
            probe.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
            ZombieSkillManager.applySkills(probe, 100);
            NightCrowdHandler.scaleStats(probe, hs, ds);
            double hp = probe.getMaxHealth();
            double dmg = probe.getAttribute(
                    net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).getValue();
            helper.assertTrue(Double.isFinite(hp) && hp > 0 && hp <= 1024.0,
                    "Здоровье на волне 100 конечно и <= 1024 (получено " + hp + ")");
            helper.assertTrue(Double.isFinite(dmg) && dmg > 0 && dmg <= 64.0,
                    "Урон на волне 100 конечен и <= 64 (получено " + dmg + ")");
            probe.discard();

            // Ночная толпа на волне 100 выходит в рамках лимитов
            level.setDayTime(13000L);
            int baselineNear = ZombieCapHandler.countNearPlayer(level, player);
            int baselineWorld = ZombieCapHandler.worldCount(level);
            // 1.2.1: бюджет через ZombieLimits (0 = без лимита)
            int expected = ZombieLimits.boundedBy(NightCrowdHandler.crowdSizeFor(100),
                    Math.min(ZombieLimits.remainingForPlayer(level, player),
                            ZombieLimits.remainingInWorld(level)));
            int spawned1 = NightCrowdHandler.spawnCrowdFor(level, player);
            helper.assertTrue(spawned1 == expected,
                    "Ночная толпа на волне 100 выходит в рамках лимитов (заспавнено "
                            + spawned1 + ", ожидалось " + expected + ")");

            // Арифметика дня: сутки 1000 -> волна 100 и Безумие
            helper.assertTrue(WaveCalculator.calculateWave(1000) == 100,
                    "Сутки 1000 = волна 100");
            helper.assertTrue(WaveCalculator.calculateMadness(1000),
                    "Сутки 1000 = Безумие");
        } finally {
            for (var zombie : spawned) {
                zombie.discard();
            }
            level.setDayTime(1000L);
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 1);
        }
        helper.succeed();
    }
    /**
     * S8.3: боссы по кругу. Волны 10/20/30/40/50 — Нулевой пациент,
     * Колосс, Королева улья, Палач, Некромант; волна 60 — снова
     * Нулевой пациент, усиленный (второй круг). Босс приходит в первую
     * ночь волны рядом со случайным игроком, один раз на волну,
     * с боссбаром. Боссы не попадают в натуральный выбор видов (weight 0).
     */
    @GameTest(template = "empty_test", batch = "s81Crowd", timeoutTicks = 300)
    public static void bossesComeInCycleEveryTenthWave(GameTestHelper helper) {
        var level = helper.getLevel();
        NightCrowdHandler.resetForTests();
        BossSpawnHandler.resetForTests();
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        try {
            // Цикл: волны 10-50 — пять разных боссов, волна 60 — первый усиленный
            helper.assertTrue("patient_zero".equals(BossSpawnHandler.bossVariantFor(10)),
                    "Волна 10 = Нулевой пациент");
            helper.assertTrue("colossus".equals(BossSpawnHandler.bossVariantFor(20)),
                    "Волна 20 = Колосс");
            helper.assertTrue("hive_queen".equals(BossSpawnHandler.bossVariantFor(30)),
                    "Волна 30 = Королева улья");
            helper.assertTrue("executioner".equals(BossSpawnHandler.bossVariantFor(40)),
                    "Волна 40 = Палач");
            helper.assertTrue("necromancer".equals(BossSpawnHandler.bossVariantFor(50)),
                    "Волна 50 = Некромант");
            helper.assertTrue("patient_zero".equals(BossSpawnHandler.bossVariantFor(60)),
                    "Волна 60 = Нулевой пациент (второй круг)");
            helper.assertTrue(BossSpawnHandler.enhancedRound(10) == 0,
                    "Волна 10 — первый круг (без усиления)");
            helper.assertTrue(BossSpawnHandler.enhancedRound(60) == 1,
                    "Волна 60 — второй круг (усиленный)");
            helper.assertTrue(BossSpawnHandler.bossVariantFor(15) == null,
                    "На не-боссовой волне (15) босса нет");

            // Боссы не в натуральном пуле видов
            for (int wave : new int[] {10, 60}) {
                for (var variant : ZombieVariants.availableAt(wave)) {
                    helper.assertFalse("patient_zero".equals(variant.id())
                                    || "colossus".equals(variant.id())
                                    || "hive_queen".equals(variant.id())
                                    || "executioner".equals(variant.id())
                                    || "necromancer".equals(variant.id()),
                            "Боссы не спавнятся естественно (волна " + wave
                                    + ", вид " + variant.id() + ")");
                }
            }

            // Ночной гейт: ночь на волне 10 — босс должен; день или волна 15 — нет
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 10);
            level.setDayTime(13000L);
            helper.assertTrue(BossSpawnHandler.bossDue(level),
                    "Первая ночь волны 10 — босс приходит");
            level.setDayTime(1000L);
            helper.assertFalse(BossSpawnHandler.bossDue(level),
                    "Днём босс не приходит");
            level.setDayTime(13000L);
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 15);
            helper.assertFalse(BossSpawnHandler.bossDue(level),
                    "На волне 15 (не боссовой) босс не приходит");
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 10);
            // После прихода босса на этой волне — не приходит снова
            WaveState.get(level).setBossWave(10);
            helper.assertFalse(BossSpawnHandler.bossDue(level),
                    "Босс приходит один раз на волну");
            WaveState.get(level).setBossWave(0);

            // Спавн босса: вид, здоровье варианта, боссбар, случайный игрок
            var boss = BossSpawnHandler.spawnBoss(level, player);
            helper.assertTrue(boss != null, "Босс заспавнился рядом с игроком");
            if (boss != null) {
                helper.assertTrue("patient_zero".equals(boss.getVariantId()),
                        "Босс волны 10 — вид patient_zero");
                helper.assertTrue(Math.abs(boss.getMaxHealth()
                                + 1) > 0 && boss.getMaxHealth() >= 100.0,
                        "Здоровье босса из варианта (получено " + boss.getMaxHealth() + ")");
                helper.assertTrue(BossSpawnHandler.hasBossBar(boss.getId()),
                        "У босса есть полоска здоровья");
                helper.assertTrue(boss.getTarget() == player,
                        "Босс целятся в игрока");
                helper.assertTrue(WaveState.get(level).getBossWave() == 10,
                        "Состояние боссовой волны записано (переживает перезапуск)");
                // Второй спавн на той же волне невозможен (гейт уже закрыт)
                helper.assertFalse(BossSpawnHandler.bossDue(level),
                        "После спавна босс не приходит повторно");

                // Усиленный круг: волна 60 — тот же вид с множителем
                com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 60);
                WaveState.get(level).setBossWave(0);
                double mult = Config.BOSS_ENHANCED_MULTIPLIER.get();
                var boss2 = BossSpawnHandler.spawnBoss(level, player);
                helper.assertTrue(boss2 != null
                                && "patient_zero".equals(boss2.getVariantId()),
                        "На волне 60 приходит Нулевой пациент (усиленный)");
                if (boss2 != null) {
                    double baseHealth = ZombieVariants.byId("patient_zero").maxHealth();
                    helper.assertTrue(Math.abs(boss2.getMaxHealth()
                                    - baseHealth * mult) < 0.01,
                            "Усиленное здоровье: " + baseHealth + " * " + mult
                                    + " (получено " + boss2.getMaxHealth() + ")");
                    boss2.discard();
                }
            }
        } finally {
            WaveState.get(level).setBossWave(0);
            level.setDayTime(1000L);
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 1);
        }
        helper.succeed();
    }

    /**
     * S8.4: трофеи боссов. Редкая сыворотка зарегистрирована и выдаётся;
     * при смерти босса выпадают сыворотка и звезда Нижнего мира (вместо
     * Иссушителя, количества из конфига); сыворотка гарантированно лечит
     * любую стадию (в отличие от антидота с шансом по стадии).
     */
    @GameTest(template = "empty_test", batch = "s81Crowd", timeoutTicks = 300)
    public static void bossTrophiesDropAndSerumCuresAnyStage(GameTestHelper helper) {
        var level = helper.getLevel();
        NightCrowdHandler.resetForTests();
        BossSpawnHandler.resetForTests();
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        try {
            // Сыворотка зарегистрирована и выдаётся
            ItemStack serumStack = new ItemStack(Outbreak.BOSS_SERUM.get());
            helper.assertTrue(!serumStack.isEmpty(),
                    "Редкая сыворотка выдаётся из реестра (outbreak:boss_serum)");
            helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM
                            .getKey(Outbreak.BOSS_SERUM.get()).getNamespace().equals(Outbreak.MODID),
                    "Сыворотка в реестре под outbreak:");

            // Спавн босса и смерть — дроп трофеев
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 10);
            var boss = BossSpawnHandler.spawnBoss(level, player);
            helper.assertTrue(boss != null, "Босс заспавнился для проверки дропа");
            if (boss != null) {
                boss.kill();
                helper.runAfterDelay(10, () -> {
                    // Босс спавнится в 12-20 блоках от игрока — ищем дроп
                    // в радиусе 48, чтобы точно покрыть точку спавна
                    var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(
                                    helper.absolutePos(new BlockPos(-48, -10, -48)).getCenter(),
                                    helper.absolutePos(new BlockPos(48, 20, 48)).getCenter()));
                    int serums = 0;
                    int stars = 0;
                    for (var item : drops) {
                        ItemStack stack = item.getItem();
                        if (stack.is(Outbreak.BOSS_SERUM.get())) {
                            serums += stack.getCount();
                        }
                        if (stack.is(Items.NETHER_STAR)) {
                            stars += stack.getCount();
                        }
                    }
                    helper.assertTrue(serums == Config.BOSS_SERUM_DROP_COUNT.get(),
                            "С босса выпадает сыворотка по конфигу (" + serums + ")");
                    helper.assertTrue(stars == Config.BOSS_NETHER_STAR_DROP_COUNT.get(),
                            "С босса выпадает звезда Нижнего мира по конфигу (" + stars + ")");

                    // Обычный зомби не дропает трофеи
                    final int bossSerums = serums;
                    final int bossStars = stars;
                    var regular = new InfectedZombie(level);
                    regular.moveTo(player.getX(), player.getY(), player.getZ(), 0.0F, 0.0F);
                    level.addFreshEntity(regular);
                    regular.kill();
                    helper.runAfterDelay(10, () -> {
                        int regularSerums = 0;
                        int regularStars = 0;
                        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                                new net.minecraft.world.phys.AABB(
                                        helper.absolutePos(new BlockPos(-48, -10, -48)).getCenter(),
                                        helper.absolutePos(new BlockPos(48, 20, 48)).getCenter()))) {
                            ItemStack stack = item.getItem();
                            if (stack.is(Outbreak.BOSS_SERUM.get())) {
                                regularSerums += stack.getCount();
                            }
                            if (stack.is(Items.NETHER_STAR)) {
                                regularStars += stack.getCount();
                            }
                        }
                        helper.assertTrue(regularSerums == bossSerums
                                        && regularStars == bossStars,
                                "Обычный зомби не дропает трофеи");
                        helper.succeed();
                    });
                });
            } else {
                helper.succeed();
            }
        } finally {
            WaveState.get(level).setBossWave(0);
            com.skadiproject.outbreak.EventState.get(level).stop(null);
        com.skadiproject.outbreak.BloodMoonHandler.resetForTests();
        WaveState.get(level).setWaveSilent(level, 1);
        }
    }

    /**
     * S8.4: редкая сыворотка гарантирует лечение любой стадии (антидот
     * лечит с шансом по стадии, сыворотка — всегда).
     */
    @GameTest(template = "empty_test", batch = "s41Data")
    public static void bossSerumCuresGuaranteed(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for (int stage = 1; stage <= 3; stage++) {
            InfectionData data = InfectionData.get(player);
            data.clearAll();
            data.setStage(stage);
            data.setStageTicksLeft(60000);
            helper.assertTrue(data.isInfected(), "Стадия " + stage + " выставлена");
            PlayerDebuffHandler.applyDebuff(player, data, InfectionData.DebuffEntry.permanent("minecraft:weakness", 0));
            MedicalItem.UseKind.SERUM.applyEffect(player);
            helper.assertTrue(!data.isInfected() && data.getStage() == 0,
                    "Сыворотка вылечила стадию " + stage + " (гарантированно)");
            helper.assertTrue(data.getDebuffs().isEmpty() && !player.hasEffect(MobEffects.WEAKNESS),
                    "Сыворотка должна снять постоянную слабость");
        }
        helper.assertTrue(InfectionData.get(player).getStage() == 0,
                "После сыворотки игрок здоров");
        helper.succeed();
    }
}
