package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Орда (S9.5, PLAN.md раздел 11): разовая массовая атака, в том числе
 * днём. При старте события каждый игрок Верхнего мира получает свою
 * волну зомби (кольцо 20–32 блока, поверхность, умения текущей волны).
 * Событие одноразовое (durationDays = 1 в EventState) и помечается
 * исполненным, чтобы утренний бросок не тратил шанс впустую.
 *
 * <p>Туман (там же, S9.5): серверная часть — только синхронизация флага
 * ({@link EventSyncPacket}), клиентская — сокращение дальности
 * прорисовки ({@link EventClientHandler#onRenderFog}); длительность
 * несколько часов задаётся в EventState (eventFogDays, 1 день события).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class HordeHandler {

    public static final String HORDE_KEY = "outbreak_horde";

    private HordeHandler() {
    }

    /** Исполненные орды (ключ суток: чтобы утренний бросок не повторял). */
    private static long executedDay = -1;

    // ------------------------------------------------------------------
    // Гейты (тестируемые)
    // ------------------------------------------------------------------

    /** Размер орды на игрока: base + perWave * (волна - 1), не меньше 1. */
    public static int hordeSizeFor(int wave) {
        int size = Config.HORDE_BASE_SIZE.get()
                + Math.max(0, wave - 1) * Config.HORDE_PER_WAVE.get();
        // S30.3: предел формулы убран; 0 в конфиге = без ограничения
        return Math.max(1, ZombieLimits.boundedBy(size, ZombieLimits.perPlayerBudget()));
    }

    /** Радиус кольца спавна орды (внутренний, из конфига). */
    public static double hordeInnerRadius() {
        return Config.HORDE_INNER_RADIUS.get();
    }

    /** Активна орда (только Верхний мир). */
    public static boolean isHorde(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD
                && EventState.get(level).isActive(EventState.HORDE);
    }

    // ------------------------------------------------------------------
    // Исполнение орды
    // ------------------------------------------------------------------

    /**
     * Исполнить орду: каждому игроку — зомби по кольцу с полным набором
     * умений текущей волны, цель — сам игрок. Работает и днём.
     *
     * @return общее число заспавненных зомби
     */
    public static int execute(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return 0;
        executedDay = level.getDayTime() / 24000L;
        int wave = WaveState.get(level).getWave();
        // S30.3: 0 = без лимита, budget = Integer.MAX_VALUE не режет пачку
        int worldBudget = ZombieLimits.remainingInWorld(level);
        int total = 0;
        int batchBudget = 0;
        var players = ZombieDensityController.participants(level);
        for (ServerPlayer player : players) {
            if (total >= worldBudget) break;
            int size = ZombieLimits.boundedBy(hordeSizeFor(wave),
                    Math.min(worldBudget - total, ZombieLimits.remainingForPlayer(level, player)));
            if (size <= 0) continue;
            batchBudget += size;
            total += spawnRing(level, player, size, wave);
        }

        for (ServerPlayer p : players) {
            // Крупная надпись + громкий звук прямым пакетом (volume 64):
            // событие мода outbreak:horde_horn
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(
                    10, 70, 20));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                    Component.translatable("event.outbreak.horde.title")));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                    Component.translatable("event.outbreak.horde.subtitle", total)));
            OutbreakSounds.playForPlayer(OutbreakSounds.HORDE_HORN, p,
                    SoundSource.HOSTILE, 64.0F, 0.8F);
            p.sendSystemMessage(Component.literal(
                    "§4[Outbreak]§c ОРДА! Зомби идут со всех сторон" + (isNight(level) ? "" : " — и днём тоже!")
                            + " Всего: §e" + total + "§c."));
        }
        Outbreak.LOGGER.info("[Outbreak] Horde executed: {} zombies for {} players (batch budget {}, world slots {})",
                total, players.size(), batchBudget, worldBudget == Integer.MAX_VALUE ? "∞" : worldBudget);
        return total;
    }

    private static boolean isNight(ServerLevel level) {
        long time = level.getDayTime() % 24000L;
        return time >= 13000L && time < 22500L;
    }

    /**
     * Кольцо зомби вокруг точки на поверхности (образец — NightCrowdHandler).
     */
    private static int spawnRing(ServerLevel level, ServerPlayer target, int count, int wave) {
        var type = Outbreak.INFECTED_ZOMBIE.get();
        var random = level.getRandom();
        double innerRadius = hordeInnerRadius();
        double width = Config.HORDE_RING_WIDTH.get();
        int attempts = Config.HORDE_PLACEMENT_ATTEMPTS.get();
        int spawned = 0;
        for (int member = 0; member < count; member++) {
            for (int attempt = 0; attempt < attempts; attempt++) {
                double angle = Math.PI * 2 * (attempt == 0 ? (member + random.nextDouble()) / count : random.nextDouble());
                double radius = innerRadius + random.nextDouble() * width;
                double x = target.getX() + Math.cos(angle) * radius;
                double z = target.getZ() + Math.sin(angle) * radius;
                int blockX = Mth.floor(x);
                int blockZ = Mth.floor(z);
                var chunk = level.getChunkSource().getChunkNow(blockX >> 4, blockZ >> 4);
                if (chunk == null || !level.areEntitiesLoaded(chunk.getPos().toLong())) continue;
                int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ) + 1;
                var pos = new BlockPos(blockX, y, blockZ);
                if (level.isOutsideBuildHeight(y) || !level.isPositionEntityTicking(pos)
                        || !SpawnPlacementTypes.ON_GROUND.isSpawnPositionOk(level, pos, type)
                        || (ZombieLimits.perPlayer() > 0 && ZombieCapHandler.capReached(level, x, y, z))) {
                    continue;
                }
                var zombie = new InfectedZombie(level);
                zombie.moveTo(x, y, z, 0.0F, 0.0F);
                if (!level.noCollision(zombie)) continue;
                zombie.setOrigin(MobOrigins.ZOMBIE);
                zombie.setVariantId(ZombieVariants.BASE_ID);
                ZombieSkillManager.applySkills(zombie, wave);
                zombie.getPersistentData().putBoolean(HORDE_KEY, true);
                zombie.setTarget(target);
                if (level.addFreshEntity(zombie)) {
                    spawned++;
                    break;
                }
            }
        }
        return spawned;
    }

    /**
     * Тик сервера: орда исполняется на первом тике активности события
     * (стартует и командой, и утренним броском). Одноразовость —
     * исполнение на старте, событие живёт 1 день.
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) return;
        if (!isHorde(level)) return;
        long dayKey = level.getDayTime() / 24000L;
        // Тикер исполняет орду раз в сутки (утренний бросок шанса).
        // Явный старт события (команда) исполняет орду сразу в EventState.start,
        // поэтому тикер в те же сутки ничего не делает — помечаем день.
        if (executedDay == dayKey) return;
        execute(level);
    }

    /**
     * Исполнить орду по явному запросу (старт события командой или
     * утренним броском через EventState.start) — без проверки суток.
     * Вызывается из EventState.start для HORDE.
     */
    public static int executeOnStart(ServerLevel level) {
        return execute(level);
    }

    // ------------------------------------------------------------------
    // Тесты
    // ------------------------------------------------------------------

    /** Сброс (GameTest). */
    public static void resetForTests() {
        executedDay = -1;
    }

    /** Число исполненных дней (GameTest). */
    public static long executedDayForTests() {
        return executedDay;
    }

    /** Внутренний радиус орды (GameTest). */
    public static double innerRadiusForTests() {
        return Config.HORDE_INNER_RADIUS.get();
    }
}
