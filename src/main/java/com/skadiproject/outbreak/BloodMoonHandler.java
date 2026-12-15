package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Кровавая луна (S9.3, PLAN.md раздел 11): одна ночь — красное небо
 * (клиентский оттенок через {@link EventClientState}), зомби больше
 * (спавн-шанс усилен) и сильнее (множители здоровья/урона из конфига).
 *
 * <p>Событие стартует утренним броском или командой; при старте — один
 * звуковой сигнал и сообщение всем игрокам (S60.1: ровно один анонс на
 * старт, повторов при смене суток и повторном запуске нет — анонс делает
 * только {@link #announceOnStart}). Усиление новых зомби — в
 * {@link #enhanceAtSpawn}; уже живые зомби усиливаются один раз при
 * наступлении ночи события (флаг в NBT зомби).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class BloodMoonHandler {

    private BloodMoonHandler() {
    }

    /** NBT-флаг «усилен кровавой луной» (чтобы не усиливать дважды). */
    public static final String ENHANCED_KEY = "outbreak_blood_moon_enhanced";

    /** Проверка ночи не каждый тик (правило 6). */
    private static long lastCheckTick = -1;

    /** Счётчик анонсов (только для проверок: ровно один анонс на старт). */
    private static int announceCount = 0;

    // ------------------------------------------------------------------
    // Множители (тестируемые гейты)
    // ------------------------------------------------------------------

    /** Множитель здоровья зомби в ночь кровавой луны. */
    public static double healthMultiplier() {
        return Config.BLOOD_MOON_HEALTH_MULT.get();
    }

    /** Множитель урона зомби в ночь кровавой луны. */
    public static double damageMultiplier() {
        return Config.BLOOD_MOON_DAMAGE_MULT.get();
    }

    /** Усиление шанса спавна: множитель к проценту спавна мода. */
    public static double spawnChanceMultiplier() {
        return Config.BLOOD_MOON_SPAWN_MULT.get();
    }

    /**
     * Активна кровавая луна на этом уровне (только Верхний мир).
     */
    public static boolean isBloodMoon(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD
                && EventState.get(level).isActive(EventState.BLOOD_MOON);
    }

    /**
     * Ночь ли сейчас (тот же гейт, что у ночной толпы).
     */
    public static boolean isNight(ServerLevel level) {
        long time = level.getDayTime() % 24000L;
        return time >= 13000L && time < 22500L;
    }

    /**
     * Ночная толпа ночью кровавой луны больше: множитель к размеру толпы.
     */
    public static int crowdBoost(int normalSize) {
        double mult = Config.BLOOD_MOON_CROWD_MULT.get();
        return Math.max(1, (int) Math.round(normalSize * mult));
    }

    // ------------------------------------------------------------------
    // Усиление зомби
    // ------------------------------------------------------------------

    /**
     * Усилить зомби при спавне в ночь кровавой луны (вызывается из
     * спавн-путей мода). Одноразово по NBT-флагу.
     */
    public static void enhanceAtSpawn(InfectedZombie zombie, ServerLevel level) {
        if (!isBloodMoon(level)) return;
        if (zombie.getPersistentData().getBoolean(ENHANCED_KEY)) return;
        zombie.getPersistentData().putBoolean(ENHANCED_KEY, true);
        scale(zombie, healthMultiplier(), damageMultiplier());
    }

    /**
     * Усилить уже живого зомби (при наступлении ночи события).
     * Одноразово по NBT-флагу.
     */
    public static void enhanceExisting(InfectedZombie zombie) {
        if (zombie.getPersistentData().getBoolean(ENHANCED_KEY)) return;
        zombie.getPersistentData().putBoolean(ENHANCED_KEY, true);
        scale(zombie, healthMultiplier(), damageMultiplier());
    }

    private static void scale(InfectedZombie zombie, double healthMult, double damageMult) {
        var health = zombie.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && healthMult > 1.0) {
            health.setBaseValue(Math.min(health.getBaseValue() * healthMult, 1024.0));
            zombie.setHealth((float) zombie.getMaxHealth());
        }
        var damage = zombie.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && damageMult > 1.0) {
            damage.setBaseValue(Math.min(damage.getBaseValue() * damageMult, 64.0));
        }
    }

    // ------------------------------------------------------------------
    // Ночной тик: усиление живых зомби (анонс делает только announceOnStart)
    // ------------------------------------------------------------------

    /**
     * Тик сервера: раз в секунду проверяем ночь кровавой луны; анонс при
     * старте (S60.1) — повторов на смене суток и повторных запусках нет.
     * Затем усиление живых зомби (по одному разу на зомби, флаг в NBT).
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) return;
        long now = level.getGameTime();
        if (lastCheckTick > 0 && now - lastCheckTick < 20L) return;
        lastCheckTick = now;

        if (!isBloodMoon(level) || !isNight(level)) return;
        // Усиление живых зомби (первые ночные тики события)
        for (var zombie : level.getEntitiesOfClass(InfectedZombie.class,
                net.minecraft.world.phys.AABB.INFINITE)) {
            enhanceExisting(zombie);
        }
    }

    /**
     * Усиление всех новых InfectedZombie в ночь кровавой луны (спавн,
     * замена, двойник — любой путь появления). Одноразово по NBT-флагу.
     */
    @SubscribeEvent
    public static void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()
                || !(event.getLevel() instanceof ServerLevel level)) return;
        if (event.loadedFromDisk()) return; // уже существующие — усиливает тик
        if (event.getEntity() instanceof InfectedZombie zombie) {
            enhanceAtSpawn(zombie, level);
        }
    }

    /**
     * Анонс: титул + звук + сообщение всем игрокам. Ровно один вызов на
     * старт события — счётчик только для проверок (S60.1).
     */
    private static void announce(ServerLevel level) {
        announceCount++;
        for (ServerPlayer p : level.players()) {
            // Крупная надпись + громкий звук прямым пакетом (volume 64):
            // событие мода outbreak:blood_moon_bell
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(
                    10, 70, 20));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                    Component.translatable("event.outbreak.blood_moon.title")));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                    Component.translatable("event.outbreak.blood_moon.subtitle")));
            OutbreakSounds.playForPlayer(OutbreakSounds.BLOOD_MOON_BELL, p,
                    SoundSource.HOSTILE, 64.0F, 0.6F);
            p.sendSystemMessage(Component.literal(
                    "§4[Outbreak]§c КРОВАВАЯ ЛУНА! Зомби этой ночи сильнее и их больше — продержись до рассвета!"));
        }
        Outbreak.LOGGER.info("[Outbreak] Blood moon announced");
    }

    /**
     * Немедленный анонс при старте события (команда или утренний бросок):
     * игрок, запустивший кровавую луну, сразу видит титул и слышит звон.
     * Единственный путь анонса — повторов на смене суток нет (S60.1).
     */
    public static void announceOnStart(ServerLevel level) {
        announce(level);
    }

    /**
     * Восстановление после рестарта сервера: активного ре-анонса нет
     * (S60.1 — один анонс на старт; при переподключении титул не дублируется).
     */
    static void resumeAnnouncements(ServerLevel level) {
    }

    /** Счётчик анонсов (только для проверок S60.1). */
    public static int announceCount() {
        return announceCount;
    }

    // ------------------------------------------------------------------
    // Тесты
    // ------------------------------------------------------------------

    /** Сброс состояния (GameTest). */
    public static void resetForTests() {
        lastCheckTick = -1;
        announceCount = 0;
    }
}
