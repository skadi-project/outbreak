package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Ящик с припасами (S9.2, PLAN.md раздел 10/11): при старте события
 * {@code supply_drop} в радиусе до {@code supplyDropMaxRadius} блоков
 * от случайного игрока выбирается безопасная точка на поверхности, там
 * ставится ящик с гарантированными лекарствами и едой, координаты
 * приходят всем игрокам в чат. Через {@code supplyCrowdTimerMinutes}
 * после первого открытия ящика игроком к нему стягиваются зомби
 * ({@code supplyCrowdCount} шт., спавн по кольцу вокруг ящика с целью —
 * ближайший игрок).
 *
 * <p>Состояние (позиции открытых ящиков и таймер) переживает перезапуск:
 * время первого открытия хранится в NBT ящика
 * ({@link SupplyCrateBlockEntity#openedAtGameTime()}).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class SupplyDropHandler {

    private SupplyDropHandler() {
    }

    /** Открытые ящики: позиция (строка) -> true; проверяются на тик сервера. */
    private static final java.util.Map<String, Boolean> PENDING_CROWD = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * S60.2: установка ящика (StorageEvents.onBlockPlace) сбрасывает
     * возможный «хвост» очереди от ранее разрушенного ящика на той же
     * позиции — повторная установка сама по себе толпу не запускает.
     */
    public static void forgetCrate(BlockPos pos) {
        PENDING_CROWD.remove(pendingKey(pos));
    }

    /** S60.2: есть ли открытая очередь стягивания по позиции (тесты и StorageEvents). */
    public static boolean hasPendingCrate(BlockPos pos) {
        return PENDING_CROWD.containsKey(pendingKey(pos));
    }

    /** Проверка таймера не каждый тик (раз в секунду; правило 6). */
    private static final long CHECK_INTERVAL_TICKS = 20L;
    private static long lastCheckGameTime = -1;

    // ------------------------------------------------------------------
    // Спавн ящика при старте события
    // ------------------------------------------------------------------

    /**
     * Поставить ящик с припасами для события supply_drop: случайный игрок
     * Верхнего мира, точка на поверхности в радиусе [min, max] блоков,
     * безопасное место (не вода/лава — по heightmap MOTION_BLOCKING).
     * Всем игрокам в чат приходят координаты.
     *
     * <p>Точка ищется только в загруженных чанках (правило 6): чанки вне
     * зоны прогрузки пропускаются, поэтому высота берётся из реального
     * heightmap. Если за {@code supplyDropAttempts} попыток чанк не
     * загружен или точка небезопасна — ящик не ставится (в лог).
     *
     * @return позиция ящика или null, если игроков нет / точка не нашлась
     */
    public static BlockPos spawnCrate(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return null;
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return null;

        ServerPlayer anchor = players.get(new java.util.Random().nextInt(players.size()));
        BlockPos pos = findSafeSpot(level, anchor.blockPosition());
        if (pos == null) {
            Outbreak.LOGGER.warn("[Outbreak] Supply crate: no safe spot found in loaded chunks around {}",
                    anchor.blockPosition().toShortString());
            return null;
        }

        level.setBlock(pos, Outbreak.SUPPLY_CRATE.get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity crate) {
            crate.fillWithLoot();
        }

        final int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (ServerPlayer p : players) {
            p.sendSystemMessage(Component.literal(
                    "§6[Outbreak]§f Ящик с припасами сброшен: §e" + x + ", " + y + ", " + z
                            + "§f (радиус поиска до " + Config.SUPPLY_DROP_MAX_RADIUS.get() + " блоков)"));
        }
        Outbreak.LOGGER.info("[Outbreak] Supply crate spawned at {}", pos.toShortString());
        return pos;
    }

    /**
     * Безопасная точка на поверхности: до {@code supplyDropAttempts} попыток
     * случайного угла и радиуса из [min, max]; точка берётся только в
     * загруженном чанке (иначе getHeight вернул бы минимум мира и ящик
     * ушёл бы в бездну). Годится столб, где по heightmap стоит твёрдый
     * блок, а над ним 2 блока воздуха (не вода).
     */
    static BlockPos findSafeSpot(ServerLevel level, BlockPos anchor) {
        java.util.Random random = new java.util.Random();
        int min = Config.SUPPLY_DROP_MIN_RADIUS.get();
        int max = Config.SUPPLY_DROP_MAX_RADIUS.get();
        int attempts = Config.SUPPLY_DROP_ATTEMPTS.get();
        // Основной диапазон [min, max]: только загруженные чанки (правило 6)
        for (int i = 0; i < attempts; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = min + random.nextDouble() * (max - min);
            int x = anchor.getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = anchor.getZ() + (int) Math.round(Math.sin(angle) * radius);
            // Незагруженный чанк: getHeight вернул бы минимум мира — пропускаем
            if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (isSafeSpot(level, pos)) return pos;
        }
        // Фолбэк: ближний радиус внутри прогрузки (16..120 блоков), чтобы
        // ящик появлялся всегда («до 1000 блоков» — не строго минимум 200)
        for (int i = 0; i < attempts; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = 16.0 + random.nextDouble() * 104.0;
            int x = anchor.getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = anchor.getZ() + (int) Math.round(Math.sin(angle) * radius);
            if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (isSafeSpot(level, pos)) return pos;
        }
        return null;
    }

    /**
     * Безопасное место: блок под ящиком твёрдый (не жидкость), два блока
     * над ним — воздух (не жидкость).
     */
    static boolean isSafeSpot(ServerLevel level, BlockPos pos) {
        return !level.getFluidState(pos.below()).isSource()
                && !level.getBlockState(pos.below()).isAir()
                && level.getFluidState(pos).isEmpty()
                && level.getFluidState(pos.above()).isEmpty()
                && level.getBlockState(pos).isAir()
                && level.getBlockState(pos.above()).isAir();
    }

    // ------------------------------------------------------------------
    // Лут: гарантированные лекарства и еда
    // ------------------------------------------------------------------

    /**
     * S74.1 / F09 (S81.2): чистая формула F09 для random-режима.
     *
     * <p>N = supplyMedItems + supplyFoodItems (по умолчанию 3 + 4 = 7). Доля лекарств =
     * floor(N * supplyMedWeight / (supplyMedWeight + supplyFoodWeight)), но не меньше 1 и
     * не больше N - 1; остальное — еда. Поэтому веса задают относительное распределение
     * стаков между пулами, а сумма supplyMedItems + supplyFoodItems — общее число стаков.
     * При дефолтных весах 3/3 и N = 7 получается 3 лекарства и 4 еды (как в 1.4.4).
     */
    static int randomMedicineStacks(int medItems, int foodItems, int medWeight, int foodWeight) {
        int total = Math.max(2, medItems + foodItems);
        int wm = Math.max(1, medWeight);
        int wf = Math.max(1, foodWeight);
        int med = (int) ((long) total * wm / (wm + wf));
        return Math.max(1, Math.min(total - 1, med));
    }

    /** F09: число стаков еды = N − randomMedicineStacks (минимум 1). */
    static int randomFoodStacks(int medItems, int foodItems, int medWeight, int foodWeight) {
        int total = Math.max(2, medItems + foodItems);
        return total - randomMedicineStacks(medItems, foodItems, medWeight, foodWeight);
    }

    /**
     * F09: эффективный шанс бонуса (%) = clamp(round(supplyBonusChance * supplyBonusWeight / 2), 0, 100).
     * Дефолтный вес бонуса 2 сохраняет supplyBonusChance как есть (50 → 50 %); вес 1 — половина
     * шанса, вес 4 и выше — двойной шанс с потолком 100 %.
     */
    static int effectiveBonusChance(int bonusChance, int bonusWeight) {
        long value = Math.round(Math.max(0, bonusChance) * Math.max(0, bonusWeight) / 2.0);
        return (int) Math.max(0, Math.min(100, value));
    }

    /**
     * S74.1 / F09: случайный лут ящика (supplyLootMode=random по умолчанию).
     * N = supplyMedItems + supplyFoodItems стаков лекарств/еды делятся по весам
     * supplyMedWeight : supplyFoodWeight (формула F09 выше); в каждом пуле предмет выбирается
     * равновероятно. Отдельно остаются антидот (supplyAntidoteChance %) и антисептик (50 %),
     * а также один «полезный ванильный предмет» из supplyBonusItems с эффективным шансом
     * effectiveBonusChance(supplyBonusChance, supplyBonusWeight). supplyLootMode=guaranteed —
     * прежний фиксированный набор 1.4.3 (регрессия).
     */
    public static java.util.List<ItemStack> buildCrateLoot() {
        java.util.List<ItemStack> loot = new java.util.ArrayList<>();
        if ("guaranteed".equalsIgnoreCase(Config.SUPPLY_LOOT_MODE.get())) {
            return buildGuaranteedCrateLoot();
        }

        java.util.Random random = new java.util.Random();
        int medItems = Config.SUPPLY_MED_ITEMS.get();
        int foodItems = Config.SUPPLY_FOOD_ITEMS.get();
        int medWeight = Config.SUPPLY_MED_WEIGHT.get();
        int foodWeight = Config.SUPPLY_FOOD_WEIGHT.get();
        int meds = randomMedicineStacks(medItems, foodItems, medWeight, foodWeight);
        int food = randomFoodStacks(medItems, foodItems, medWeight, foodWeight);
        // Лекарства (модовые): равновероятный выбор из пула, число стаков — по формуле F09
        java.util.List<java.util.function.Supplier<ItemStack>> medPool = List.of(
                () -> stack(Outbreak.BANDAGE.get(), 1 + random.nextInt(2)),
                () -> stack(Outbreak.PILLS.get(), 1 + random.nextInt(3)),
                () -> stack(Outbreak.MEDKIT.get(), 1),
                () -> stack(Outbreak.ANTIDOTE_SYRINGE.get(), 1),
                () -> stack(Outbreak.ANTISEPTIC.get(), 1));
        for (int i = 0; i < meds; i++) {
            loot.add(medPool.get(random.nextInt(medPool.size())).get());
        }
        // Антидот/антисептик: отдельные шансы (35% / 50%) как в фиксированном наборе
        if (random.nextInt(100) < Config.SUPPLY_ANTIDOTE_CHANCE.get()) {
            loot.add(stack(Outbreak.ANTIDOTE_SYRINGE.get(), 1));
        }
        if (random.nextInt(100) < 50) {
            loot.add(stack(Outbreak.ANTISEPTIC.get(), 1));
        }

        // Еда: ванильная, равновероятный выбор из пула, число стаков — по формуле F09
        java.util.List<java.util.function.Supplier<ItemStack>> foodPool = List.of(
                () -> stack(net.minecraft.world.item.Items.BREAD, 2 + random.nextInt(3)),
                () -> stack(net.minecraft.world.item.Items.COOKED_BEEF, 2 + random.nextInt(3)),
                () -> stack(net.minecraft.world.item.Items.CARROT, 3 + random.nextInt(3)),
                () -> stack(net.minecraft.world.item.Items.APPLE, 2 + random.nextInt(2)));
        for (int i = 0; i < food; i++) {
            loot.add(foodPool.get(random.nextInt(foodPool.size())).get());
        }

        // Полезное ванильное: один предмет с эффективным шансом F09 (неизвестный id пропускается)
        int bonusChance = effectiveBonusChance(Config.SUPPLY_BONUS_CHANCE.get(), Config.SUPPLY_BONUS_WEIGHT.get());
        if (random.nextInt(100) < bonusChance && !Config.SUPPLY_BONUS_ITEMS.get().isEmpty()) {
            java.util.List<String> bonusIds = new java.util.ArrayList<>();
            for (Object candidate : Config.SUPPLY_BONUS_ITEMS.get()) {
                if (candidate instanceof String id) {
                    net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM
                            .get(net.minecraft.resources.ResourceLocation.tryParse(id));
                    if (item != null && item != net.minecraft.world.item.Items.AIR) {
                        bonusIds.add(id);
                    }
                }
            }
            if (!bonusIds.isEmpty()) {
                String id = bonusIds.get(random.nextInt(bonusIds.size()));
                net.minecraft.world.item.Item bonus = net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .get(net.minecraft.resources.ResourceLocation.tryParse(id));
                if (bonus != null && bonus != net.minecraft.world.item.Items.AIR) {
                    loot.add(new ItemStack(bonus));
                }
            }
        }
        return loot;
    }

    /** S74.1: режим guaranteed — прежний фиксированный набор 1.4.3 (регрессия; ванильного бонуса нет). */
    public static java.util.List<ItemStack> buildGuaranteedCrateLoot() {
        java.util.Random random = new java.util.Random();
        java.util.List<ItemStack> loot = new java.util.ArrayList<>();
        int meds = Config.SUPPLY_MED_ITEMS.get();
        loot.add(stack(Outbreak.BANDAGE.get(), 1 + random.nextInt(2)));
        if (meds >= 2) loot.add(stack(Outbreak.PILLS.get(), 1 + random.nextInt(3)));
        if (meds >= 3) loot.add(stack(Outbreak.MEDKIT.get(), 1));
        if (random.nextInt(100) < Config.SUPPLY_ANTIDOTE_CHANCE.get()) {
            loot.add(stack(Outbreak.ANTIDOTE_SYRINGE.get(), 1));
        }
        if (random.nextInt(100) < 50) {
            loot.add(stack(Outbreak.ANTISEPTIC.get(), 1));
        }
        int food = Config.SUPPLY_FOOD_ITEMS.get();
        java.util.List<ItemStack> foods = List.of(
                stack(net.minecraft.world.item.Items.BREAD, 2 + random.nextInt(3)),
                stack(net.minecraft.world.item.Items.COOKED_BEEF, 2 + random.nextInt(3)),
                stack(net.minecraft.world.item.Items.CARROT, 3 + random.nextInt(3)),
                stack(net.minecraft.world.item.Items.APPLE, 2 + random.nextInt(2)));
        for (int i = 0; i < Math.min(food, foods.size()); i++) {
            loot.add(foods.get(i));
        }
        return loot;
    }

    /**
     * Разложить лут по инвентарю ящика. Инвентарь BlockEntity —
     * NonNullList фиксированного размера (withSize): add() бросает
     * UnsupportedOperationException, поэтому раскладка через set по
     * свободным слотам.
     */
    public static void fillCrateLoot(java.util.List<ItemStack> inventory) {
        java.util.List<ItemStack> loot = buildCrateLoot();
        int slot = 0;
        for (ItemStack stack : loot) {
            if (slot >= inventory.size()) break;
            inventory.set(slot, stack);
            slot++;
        }
    }

    private static ItemStack stack(net.minecraft.world.item.Item item, int count) {
        return new ItemStack(item, count);
    }

    // ------------------------------------------------------------------
    // Открытие ящика -> таймер стягивания
    // ------------------------------------------------------------------

    /**
     * Первое открытие ящика игроком: анонс в чат и постановка в очередь
     * стягивания (S60.2: ровно одна запись на ящик — putIfAbsent;
     * повторное открытие, переустановка на ту же позицию или перезагрузка
     * чанка очередь не дублируют). Позиция хранится по строке координат.
     */
    public static void onCrateOpened(ServerLevel level, BlockPos pos, SupplyCrateBlockEntity crate) {
        if (crate == null || !crate.wasOpened()) return;
        if (PENDING_CROWD.putIfAbsent(pendingKey(pos), true) != null) return;
        int minutes = Config.SUPPLY_CROWD_TIMER_MINUTES.get();
        // S11.1: событие мода outbreak:crate_alert — все игроки слышат сигнал
        OutbreakSounds.play(OutbreakSounds.CRATE_ALERT, level, pos, SoundSource.HOSTILE, 64.0F, 1.1F);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.literal(
                    "§6[Outbreak]§c Ящик с припасами открыт! Зомби почуют добычу через §e"
                            + minutes + " мин.§c — они идут к ящику!"));
        }
        Outbreak.LOGGER.info("[Outbreak] Supply crate opened at {}, crowd in {} min",
                pos.toShortString(), minutes);
    }

    private static String pendingKey(BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    /**
     * Тик сервера: проверять открытые ящики раз в секунду. Если с открытия
     * прошло достаточно времени — выпустить толпу к ящику и убрать из
     * очереди (S60.2: разрушенный ящик снимает очередь; ящик, у которого
     * толпа уже выпущена (NBT-флаг), не стреляет повторно — перезагрузка
     * чанка/рестарт «вспоминают» открытие, но не дублируют толпу).
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) return;
        if (PENDING_CROWD.isEmpty()) return;
        long now = level.getGameTime();
        if (lastCheckGameTime > 0 && now - lastCheckGameTime < CHECK_INTERVAL_TICKS) return;
        lastCheckGameTime = now;

        long openTicks = minutesToTicks(Config.SUPPLY_CROWD_TIMER_MINUTES.get());
        for (String key : PENDING_CROWD.keySet()) {
            BlockPos pos = parseKey(key);
            if (pos == null) {
                PENDING_CROWD.remove(key);
                continue;
            }
            if (!(level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity crate)) {
                PENDING_CROWD.remove(key); // ящик разрушен — стягивать некуда
                continue;
            }
            if (!crate.wasOpened() || crate.hasFiredCrowd()) {
                PENDING_CROWD.remove(key);
                continue;
            }
            if (now - crate.openedAtGameTime() >= openTicks) {
                crate.setCrowdFired(true); // NBT: повторный тик/загрузка не дублируют
                PENDING_CROWD.remove(key);
                spawnCrowdAt(level, pos);
            }
        }
    }

    private static BlockPos parseKey(String key) {
        String[] parts = key.split(",");
        try {
            return new BlockPos(Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static long minutesToTicks(int minutes) {
        return minutes * 60L * 20L;
    }

    // ------------------------------------------------------------------
    // Стягивание зомби к ящику
    // ------------------------------------------------------------------

    /**
     * Зомби идут к открытому ящику: спавн по кольцу радиусом 16–28 блоков
     * вокруг ящика на поверхности, цель — ближайший к ящику игрок
     * (зомби идут на игрока, а ящик служит точкой сбора). Лимиты:
     * {@code supplyCrowdCount} и бюджеты мира/игрока (правило 6).
     */
    public static int spawnCrowdAt(ServerLevel level, BlockPos cratePos) {
        int wave = WaveState.get(level).getWave();
        int wanted = Config.SUPPLY_CROWD_COUNT.get();

        ServerPlayer target = nearestPlayer(level, cratePos);
        if (target == null) return 0;

        // S30.7: толпа у ящика уважает и лимит игрока из /outbreak cap
        int budget = ZombieLimits.boundedBy(wanted, Math.min(
                ZombieLimits.remainingInWorld(level),
                ZombieLimits.remainingForPlayer(level, target)));
        if (budget <= 0) return 0;

        java.util.Random random = new java.util.Random();
        int spawned = 0;
        for (int i = 0; i < budget; i++) {
            double angle = Math.PI * 2 * i / Math.max(1, budget) + random.nextDouble() * 0.3;
            double radius = 16.0 + random.nextDouble() * 12.0;
            double x = cratePos.getX() + 0.5 + Math.cos(angle) * radius;
            double z = cratePos.getZ() + 0.5 + Math.sin(angle) * radius;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(x), (int) Math.floor(z));
            var zombie = new InfectedZombie(level);
            zombie.moveTo(x, y, z, 0.0F, 0.0F);
            zombie.setOrigin(MobOrigins.ZOMBIE);
            zombie.setVariantId(ZombieVariants.BASE_ID);
            ZombieSkillManager.applySkills(zombie, wave);
            zombie.setTarget(target);
            level.addFreshEntity(zombie);
            spawned++;
        }
        // S60.2: пометить ящик «толпа выпущена» (NBT) — повторный тик,
        // перезагрузка чанка или повторная установка на ту же позицию
        // не выпускают толпу второй раз
        if (spawned > 0 && level.getBlockEntity(cratePos) instanceof SupplyCrateBlockEntity crate) {
            crate.setCrowdFired(true);
        }
        Outbreak.LOGGER.info("[Outbreak] Supply crate crowd: {} zombies at {}",
                spawned, cratePos.toShortString());
        return spawned;
    }

    private static ServerPlayer nearestPlayer(ServerLevel level, BlockPos pos) {
        ServerPlayer best = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayer p : level.players()) {
            double d = p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------
    // Для тестов
    // ------------------------------------------------------------------

    /** Очистить очередь стягивания (GameTest). */
    public static void resetForTests() {
        PENDING_CROWD.clear();
        lastCheckGameTime = -1;
    }

    /** Число ящиков в очереди стягивания (GameTest). */
    public static int pendingCount() {
        return PENDING_CROWD.size();
    }

    /** Минуты -> тики (GameTest: проверка формулы таймера). */
    public static long minutesToTicksForTests(int minutes) {
        return minutesToTicks(minutes);
    }
}
