package com.skadiproject.outbreak;

import com.mojang.authlib.GameProfile;
import com.skadiproject.outbreak.entity.InfectedZombie;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * GameTest-проверки орды и тумана (S9.5).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class HordeFogGameTest {

    private static EventState events(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        return EventState.get(overworld);
    }

    @GameTest(template = "empty_test", batch = "s573DaytimeHorde", timeoutTicks = 900)
    public static void daytimeHordeStartsWithOneBudgetedBatch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        double outerRadius = Config.HORDE_INNER_RADIUS.get() + Config.HORDE_RING_WIDTH.get();
        BlockPos center = helper.absolutePos(new BlockPos(2, 1, 2)).offset(0, 0, 512);
        int chunkRadius = (int) Math.ceil(outerRadius / 16);
        var chunks = new ArrayList<ChunkPos>();
        var arenaChunks = new ArrayList<ChunkPos>();
        ChunkPos centerChunk = new ChunkPos(center);
        // F06: чанк становится ENTITY_TICKING, только когда загружены его соседи;
        // форсируем окрестность на 1 чанк шире, а ждём/проверяем только арену (5x5).
        int loadRadius = chunkRadius + 1;
        for (int dx = -loadRadius; dx <= loadRadius; dx++) {
            for (int dz = -loadRadius; dz <= loadRadius; dz++) {
                var pos = new ChunkPos(centerChunk.x + dx, centerChunk.z + dz);
                level.setChunkForced(pos.x, pos.z, true);
                chunks.add(pos);
                if (Math.abs(dx) <= chunkRadius && Math.abs(dz) <= chunkRadius) {
                    arenaChunks.add(pos);
                }
            }
        }
        // Если условие не выполнится до таймаута, тест не дойдёт до thenExecute —
        // освобождаем forced-чанки заранее (за 20 тиков до таймаута), чтобы не копить их.
        helper.runAfterDelay(880, () -> releaseForcedChunks(level, chunks));
        helper.startSequence().thenWaitUntil(() -> {
            for (ChunkPos pos : arenaChunks) {
                helper.assertTrue(level.areEntitiesLoaded(pos.toLong())
                                && level.isPositionEntityTicking(pos.getWorldPosition()),
                        "Horde test arena must be ticking entities: " + pos);
            }
        }).thenExecute(() -> {
            try {
                checkDaytimeBatch(helper, center, outerRadius);
            } finally {
                releaseForcedChunks(level, chunks);
            }
        }).thenSucceed();
    }

    private static void releaseForcedChunks(ServerLevel level, List<ChunkPos> chunks) {
        for (ChunkPos pos : chunks) {
            level.setChunkForced(pos.x, pos.z, false);
        }
    }

    private static void checkDaytimeBatch(GameTestHelper helper, BlockPos center, double outerRadius) {
        ServerLevel level = helper.getLevel();
        var events = events(helper);
        var waves = WaveState.get(level);
        int oldWave = waves.getWave();
        long oldTime = level.getDayTime();
        int oldWorldCap = Config.MAX_ZOMBIES_PER_WORLD.get();
        int oldPlayerCap = Config.MAX_ZOMBIES_PER_PLAYER.get();
        int oldCommandCap = ZombieCapHandler.getPerPlayerCap();
        double oldDayMultiplier = Config.DENSITY_DAY_MULTIPLIER.get();
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "HordeTest"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player, cookie) {
            @Override
            public void send(Packet<?> packet, PacketSendListener listener) {
            }
        };
        player.setPos(center.getX() + 0.5, surface, center.getZ() + 0.5);
        var known = zombieIds(level);
        try {
            helper.assertTrue(!BlueMoonHandler.isBlueMoon(level),
                    "The normal daytime horde scenario requires no blue moon");
            waves.setWaveSilent(level, 3);
            level.setDayTime(6000);
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            ZombieCapHandler.setPerPlayerCap(0);
            Config.MAX_ZOMBIES_PER_WORLD.set(100);
            Config.DENSITY_DAY_MULTIPLIER.set(0.0);
            ZombieCapHandler.invalidateWorldCount();
            level.players().add(player);
            helper.assertTrue(ZombieDensityController.ordinaryTargetReached(level),
                    "The horde must have its own budget even with zero ordinary daytime slots");
            int before = ZombieCapHandler.countInWorld(level);
            int batch = HordeHandler.hordeSizeFor(3);
            helper.assertTrue(before + batch <= 100, "The scenario needs room for the whole horde");

            events.stop(EventState.HORDE);
            helper.assertTrue(events.start(level, EventState.HORDE), "The daytime horde must start immediately");
            var spawned = freshZombies(level, known);
            for (var zombie : spawned) {
                Outbreak.LOGGER.info("[S57.3 diag] {} pos={} target={} samePlayer={} alive={} removed={}",
                        zombie.getUUID(), zombie.blockPosition(), zombie.getTarget(),
                        zombie.getTarget() == player, zombie.isAlive(), zombie.isRemoved());
            }
            helper.assertTrue(spawned.size() == batch && ZombieCapHandler.countInWorld(level) == before + batch,
                    "The start must spawn the full horde in one batch, got " + spawned.size()
                            + " members and " + (ZombieCapHandler.countInWorld(level) - before) + " added worldwide");
            helper.assertTrue(spawned.stream().allMatch(zombie -> zombie.getTarget() == player),
                    "Every horde zombie must target the player");
            helper.assertTrue(spawned.stream().allMatch(zombie ->
                            zombie.getPersistentData().getBoolean(HordeHandler.HORDE_KEY)),
                    "Every member of the starting batch must be marked as a horde zombie");
            double innerRadius = Config.HORDE_INNER_RADIUS.get();
            helper.assertTrue(spawned.stream().allMatch(zombie -> {
                        double radius = Math.hypot(zombie.getX() - player.getX(), zombie.getZ() - player.getZ());
                        return radius >= innerRadius - 0.001 && radius <= outerRadius + 0.001;
                    }),
                    "The whole batch must be within the spawn ring on the flat arena");
            var tick = new ServerTickEvent.Post(() -> true, server);
            HordeHandler.onServerTick(tick);
            helper.assertTrue(ZombieCapHandler.countInWorld(level) == before + batch,
                    "The next tick must not repeat the starting batch");

            Config.MAX_ZOMBIES_PER_WORLD.set(before + batch + 2);
            events.stop(EventState.HORDE);
            helper.assertTrue(events.start(level, EventState.HORDE), "The horde must start with only two free slots");
            helper.assertTrue(ZombieCapHandler.countInWorld(level) == before + batch + 2,
                    "The second start must fill exactly the two remaining slots");
            helper.assertTrue(freshZombies(level, known).stream()
                            .filter(zombie -> zombie.getPersistentData().getBoolean(HordeHandler.HORDE_KEY))
                            .count() == batch + 2,
                    "The two extra zombies must also be members of the horde");
            events.stop(EventState.HORDE);
            helper.assertTrue(events.start(level, EventState.HORDE), "The horde start must handle a full world");
            helper.assertTrue(ZombieCapHandler.countInWorld(level) == before + batch + 2,
                    "A full world must not admit any horde zombies");
        } finally {
            events.stop(EventState.HORDE);
            freshZombies(level, known).forEach(InfectedZombie::discard);
            level.players().remove(player);
            level.setDayTime(oldTime);
            waves.setWaveSilent(level, oldWave);
            Config.MAX_ZOMBIES_PER_WORLD.set(oldWorldCap);
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayerCap);
            Config.DENSITY_DAY_MULTIPLIER.set(oldDayMultiplier);
            ZombieCapHandler.setPerPlayerCap(oldCommandCap);
            ZombieCapHandler.invalidateWorldCount();
            HordeHandler.resetForTests();
        }
    }

    private static Set<UUID> zombieIds(ServerLevel level) {
        var ids = new HashSet<UUID>();
        for (var entity : level.getAllEntities()) {
            if (entity instanceof InfectedZombie zombie) {
                ids.add(zombie.getUUID());
            }
        }
        return ids;
    }

    private static List<InfectedZombie> freshZombies(ServerLevel level, Set<UUID> known) {
        var members = new ArrayList<InfectedZombie>();
        for (var entity : level.getAllEntities()) {
            if (entity instanceof InfectedZombie zombie && !known.contains(zombie.getUUID())) {
                members.add(zombie);
            }
        }
        return members;
    }

    /**
     * Размер орды растёт с волной и зажат лимитом на игрока.
     */
    @GameTest(template = "empty_test", batch = "s95HordeFog")
    public static void hordeSizeScales(GameTestHelper helper) {
        int wave1 = HordeHandler.hordeSizeFor(1);
        int wave10 = HordeHandler.hordeSizeFor(10);
        int wave1000 = HordeHandler.hordeSizeFor(1000);

        helper.assertTrue(wave1 >= 1, "Размер орды на волне 1 >= 1");
        helper.assertTrue(wave10 > wave1, "Размер орды растёт с волной: " + wave10 + " > " + wave1);
        // 1.2.1: потолок формулы убран (PLAN.md 5.1); при лимите 0 = без лимита
        if (Config.MAX_ZOMBIES_PER_PLAYER.get() > 0) {
            helper.assertTrue(wave1000 <= Config.MAX_ZOMBIES_PER_PLAYER.get(),
                    "Размер орды зажат лимитом на игрока: " + wave1000);
        } else {
            helper.assertTrue(wave1000 > 100,
                    "Без лимита размер орды растёт без потолка: " + wave1000);
        }
        helper.succeed();
    }

    /**
     * Орда исполняется при старте события командой: спавн зомби вокруг
     * игрока в Верхнем мире (в тестовом мире GameTest игроки есть не
     * всегда — тогда засчитываем 0 без падения, но флаг дня ставится).
     */
    @GameTest(template = "empty_test", batch = "s95HordeFog")
    public static void hordeExecutesOnEventStart(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);
        HordeHandler.resetForTests();

        helper.assertTrue(events.start(overworld, EventState.HORDE), "horde должен запуститься");
        int spawned = HordeHandler.execute(overworld);

        long dayKey = overworld.getDayTime() / 24000L;
        helper.assertTrue(HordeHandler.executedDayForTests() == dayKey,
                "Флаг исполненной орды установлен на текущий день");
        helper.assertTrue(spawned >= 0, "execute() вернул неотрицательное число: " + spawned);
        // Если игроки были — зомби заспавнены в мире
        if (spawned > 0) {
            int zombies = overworld.getEntitiesOfClass(InfectedZombie.class,
                    net.minecraft.world.phys.AABB.INFINITE).size();
            helper.assertTrue(zombies >= spawned, "Зомби орды присутствуют в мире");
            for (var zombie : overworld.getEntitiesOfClass(InfectedZombie.class, net.minecraft.world.phys.AABB.INFINITE)) {
                zombie.discard();
            }
        }

        events.stop(null);
        HordeHandler.resetForTests();
        helper.succeed();
    }

    /**
     * Одноразовость: тикер исполняет орду раз в сутки (утренний бросок).
     * Явный старт события исполняет орду сразу (executeOnStart), тикер в
     * те же сутки ничего не делает (флаг executedDay).
     */
    @GameTest(template = "empty_test", batch = "s95HordeFog")
    public static void hordeOncePerDay(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        HordeHandler.resetForTests();
        long dayKey = overworld.getDayTime() / 24000L;

        HordeHandler.execute(overworld);
        long afterFirst = HordeHandler.executedDayForTests();
        helper.assertTrue(afterFirst == dayKey, "После первого исполнения флаг равен текущему дню");

        // executeOnStart (явный старт) тоже помечает день: тикер пропустит
        HordeHandler.executeOnStart(overworld);
        helper.assertTrue(HordeHandler.executedDayForTests() == dayKey,
                "После явного старта флаг остаётся на текущем дне — тикер не повторит орду");

        HordeHandler.resetForTests();
        helper.succeed();
    }

    /**
     * Туман: событие запускается, пакет синхронизации отдаёт fog=true.
     */
    @GameTest(template = "empty_test", batch = "s95HordeFog")
    public static void fogEventSync(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);

        helper.assertTrue(events.start(overworld, EventState.FOG), "fog должен запуститься");
        var packet = EventSyncPacket.current(overworld);
        helper.assertTrue(packet.fog(), "fog=true в пакете синхронизации");
        helper.assertTrue(!packet.bloodMoon() && !packet.blueMoon(),
                "Луны не активны при тумане");

        events.stop(null);
        helper.succeed();
    }
}
