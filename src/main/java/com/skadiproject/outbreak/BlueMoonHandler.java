package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.level.Level;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Голубая луна (S9.4, PLAN.md раздел 11): на 1–3 суток зомби становятся
 * нейтральными (не нападают на игроков), пока игрок не нападёт первым.
 * Длительность зависит от волны (EventState.effectiveDurationDays: чем
 * выше волна, тем короче). Клиентский синий оттенок неба —
 * {@link EventClientHandler} (данные через {@link EventSyncPacket}).
 *
 * <p>Механика нейтральности: в активный период событие сбрасывает цель
 * зомби-игроков раз в секунду; удар игрока по зомби помечает того
 * NBT-флагом «спровоцирован» — провоцированные зомби снова агрессивны.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class BlueMoonHandler {

    private BlueMoonHandler() {
    }

    /** NBT-флаг «зомби спровоцирован игроком» (агрессия восстановлена). */
    public static final String PROVOKED_KEY = "outbreak_blue_moon_provoked";

    /** Проверка не каждый тик (правило 6). Нейтральный сброс — каждый тик в луну,
     *  чтобы ванильные Zombie (без setTarget-переопределения) не успевали
     *  «поймать» цель-игрока между сбросами (преследование/замах). */
    private static long lastCheckTick = -1;

    /** Ключ суток, на которые уже был анонс. */
    private static long announcedDay = -1;

    // ------------------------------------------------------------------
    // Гейты
    // ------------------------------------------------------------------

    /** Активна голубая луна (только Верхний мир). */
    public static boolean isBlueMoon(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD
                && EventState.get(level).isActive(EventState.BLUE_MOON);
    }

    /** Зомби должен быть нейтрален к игрокам (голубая луна, не спровоцирован). */
    public static boolean isNeutral(InfectedZombie zombie, ServerLevel level) {
        if (!isBlueMoon(level)) return false;
        return !zombie.getPersistentData().getBoolean(PROVOKED_KEY);
    }

    /**
     * S69.1 (продолжение): нейтральна ли ЛЮБАЯ Zombie (InfectedZombie и ваниль)
     * к игрокам при голубой луне — для гейтов спавна/цели/броска зелий
     * (преследование и «кидание зелий» разновидностью-зомби при луне).
     */
    public static boolean isNeutralToPlayers(Zombie zombie, ServerLevel level) {
        return isBlueMoon(level) && !zombie.getPersistentData().getBoolean(PROVOKED_KEY);
    }

    // ------------------------------------------------------------------
    // Нейтральность: сброс цели + провокация
    // ------------------------------------------------------------------

    /**
     * Тик сервера: раз в секунду сбрасываем цели зомби-игроков в голубую
     * луну (не спровоцированных). Цель на жителей/големов сохраняется:
     * нейтральность — только к игрокам (PLAN: «зомби становятся
     * нейтральными» в контексте опасности для игрока).
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) return;
        if (!isBlueMoon(level)) return;
        announceIfNeeded(level);

        // S69.1/FU2: сброс цели-игрока у ВСЕХ Zombie (ванильных и InfectedZombie)
        // каждый тик, а не раз в секунду — иначе между сбросами ванильный
        // Zombie успевает заново выбрать цель (NearestAttackableTargetGoal) и
        // физически «идти/замахиваться» на игрока. clearPlayerTarget ещё и
        // гасит навигацию, что убирает преследование полностью.
        for (var zombie : level.getEntitiesOfClass(Zombie.class,
                net.minecraft.world.phys.AABB.INFINITE)) {
            clearPlayerTarget(zombie, level);
        }
    }

    /**
     * S69.1: сброс цели-игрока у одного зомби (любого Zombie, не только
     * InfectedZombie) при нейтральной голубой луне; не-спровоцированного.
     * Используется и 1-Гц тикером, и напрямую (тест ниже игрового мира).
     */
    public static void clearPlayerTarget(Zombie zombie, ServerLevel level) {
        if (!isBlueMoon(level)) return;
        if (zombie.getPersistentData().getBoolean(PROVOKED_KEY)) return;
        if (zombie.getTarget() instanceof net.minecraft.world.entity.player.Player) {
            zombie.setTarget(null);
            // S69.1 (FU2): полностью гасим преследование — путь к цели-игроку не
            // продолжается до следующего выбора цели (иначе ванильный Zombie
            // добирает ход в тике и «преследует/замахивается»).
            zombie.getNavigation().stop();
        }
    }

    /**
     * S69.1: единая точка нейтральности голубой луны на входящем уроне:
     * 1) зомби НЕ может нанести первый урон игроку при активной голубой луне
     *    (событие отменяется, пока зомби не спровоцирован); так блокируется
     *    урон из всех путей, включая те, что не проходят canAttack цели
     *    (ванильный Zombie и способности);
     * 2) удар игрока по зомби в голубую луну СПРОВОЦИРУЕТ его: NBT-флаг
     *    (общий для InfectedZombie и ванильного Zombie), цель-игрок
     *    восстанавливается, гасящий тик его больше не сбрасывает.
     */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity hurt = event.getEntity();
        if (hurt.level().isClientSide() || !(hurt.level() instanceof ServerLevel level)) return;
        if (!isBlueMoon(level)) return;
        var sourceEntity = event.getSource().getEntity();
        if (hurt instanceof ServerPlayer && sourceEntity instanceof Zombie zombie) {
            if (zombie.getPersistentData().getBoolean(PROVOKED_KEY)) return;
            event.setCanceled(true);
            return;
        }
        if (sourceEntity instanceof ServerPlayer && hurt instanceof Zombie zombie) {
            zombie.getPersistentData().putBoolean(PROVOKED_KEY, true);
            zombie.setTarget((ServerPlayer) sourceEntity);
        }
    }

    private static void announceIfNeeded(ServerLevel level) {
        long dayKey = level.getDayTime() / 24000L;
        if (announcedDay == dayKey) return;
        announce(level);
    }

    /**
     * Немедленный анонс при старте события (команда или утренний бросок):
     * игрок, запустивший голубую луну днём, сразу видит титул и слышит
     * колокольчик. Вызывается из EventState.start и тикера.
     */
    public static void announceOnStart(ServerLevel level) {
        announce(level);
    }

    static void resumeAnnouncements(ServerLevel level) {
        if (isBlueMoon(level)) announcedDay = level.getDayTime() / 24000L;
    }

    private static void announce(ServerLevel level) {
        long dayKey = level.getDayTime() / 24000L;
        announcedDay = dayKey;
        for (ServerPlayer p : level.players()) {
            // Крупная надпись + громкий звук прямым пакетом (volume 64)
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(
                    10, 70, 20));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                    Component.translatable("event.outbreak.blue_moon.title")));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                    Component.translatable("event.outbreak.blue_moon.subtitle")));
            OutbreakSounds.playForPlayer(OutbreakSounds.BLUE_MOON_CHIME, p,
                    SoundSource.NEUTRAL, 64.0F, 1.4F);
            p.sendSystemMessage(Component.literal(
                    "§9[Outbreak]§b ГОЛУБАЯ ЛУНА: зомби сегодня спокойны и не нападают первыми. Не провоцируй их!"));
        }
        Outbreak.LOGGER.info("[Outbreak] Blue moon announced (day {})", dayKey);
    }

    // ------------------------------------------------------------------
    // Тесты
    // ------------------------------------------------------------------

    /** Сброс (GameTest). */
    public static void resetForTests() {
        lastCheckTick = -1;
        announcedDay = -1;
    }
}
