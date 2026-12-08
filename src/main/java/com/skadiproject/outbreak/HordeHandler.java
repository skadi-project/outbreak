package com.skadiproject.outbreak;

import com.skadiproject.outbreak.MobOrigins;
import com.skadiproject.outbreak.entity.InfectedZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Random;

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

    private HordeHandler() {
    }

    /** Исполненные орды (ключ суток: чтобы утренний бросок не повторял). */
    private static long executedDay = -1;

    /** Число зомби последней орды (для сообщений и тестов). */
    private static int lastTotal = 0;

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
        int wave = WaveState.get(level).getWave();
        // S30.3: 0 = без лимита, budget = Integer.MAX_VALUE не режет пачку
        int worldBudget = ZombieLimits.remainingInWorld(level);
        if (worldBudget <= 0) return 0;

        Random random = new Random();
        int total = 0;
        for (ServerPlayer player : level.players()) {
            // S30.7: орда уважает и лимит игрока из /outbreak cap
            int size = ZombieLimits.boundedBy(hordeSizeFor(wave),
                    Math.min(worldBudget - total, ZombieLimits.remainingForPlayer(level, player)));
            if (size <= 0) break;
            total += spawnRing(level, player.blockPosition(), size, wave, player, random);
        }

        long dayKey = level.getDayTime() / 24000L;
        executedDay = dayKey;
        lastTotal = total;

        for (ServerPlayer p : level.players()) {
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
        Outbreak.LOGGER.info("[Outbreak] Horde executed: {} zombies for {} players",
                total, level.players().size());
        return total;
    }

    private static boolean isNight(ServerLevel level) {
        long time = level.getDayTime() % 24000L;
        return time >= 13000L && time < 22500L;
    }

    /**
     * Кольцо зомби вокруг точки на поверхности (образец — NightCrowdHandler).
     */
    private static int spawnRing(ServerLevel level, BlockPos center, int count, int wave,
            ServerPlayer target, Random random) {
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / Math.max(1, count) + random.nextDouble() * 0.3;
            double radius = Config.HORDE_INNER_RADIUS.get() + random.nextDouble() * 12.0;
            double x = center.getX() + 0.5 + Math.cos(angle) * radius;
            double z = center.getZ() + 0.5 + Math.sin(angle) * radius;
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
        execute(level);
        return lastTotal;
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
