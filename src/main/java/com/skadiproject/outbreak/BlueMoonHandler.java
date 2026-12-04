package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Zombie;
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

    /** Проверка не каждый тик (правило 6). */
    private static long lastCheckTick = -1;

    private static final SoundEvent CHIME = SoundEvents.NOTE_BLOCK_BELL.value();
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
        long now = level.getGameTime();
        if (lastCheckTick > 0 && now - lastCheckTick < 20L) return;
        lastCheckTick = now;

        if (!isBlueMoon(level)) return;
        announceIfNeeded(level);

        for (var zombie : level.getEntitiesOfClass(InfectedZombie.class,
                net.minecraft.world.phys.AABB.INFINITE)) {
            if (zombie.getPersistentData().getBoolean(PROVOKED_KEY)) continue;
            var target = zombie.getTarget();
            if (target instanceof ServerPlayer) {
                zombie.setTarget(null);
            }
        }
    }

    /**
     * Новый зомби при голубой луне не берёт цель-игрока: цель ставится
     * спавн-кодом после конструктора, поэтому сбрасываем при входе в мир.
     */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()
                || !(event.getLevel() instanceof ServerLevel level)) return;
        if (event.loadedFromDisk()) return;
        if (!(event.getEntity() instanceof InfectedZombie zombie)) return;
        if (zombie.getPersistentData().getBoolean(PROVOKED_KEY)) return;
        if (zombie.getTarget() instanceof ServerPlayer) {
            zombie.setTarget(null);
        }
    }

    /**
     * Удар игрока по зомби в голубую луну провоцирует его: зомби снова
     * агрессивен к этому игроку. Отмены урона нет — только флаг.
     */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof InfectedZombie zombie)) return;
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (!isBlueMoon(level)) return;
        if (event.getSource().getEntity() instanceof ServerPlayer) {
            zombie.getPersistentData().putBoolean(PROVOKED_KEY, true);
            zombie.setTarget((ServerPlayer) event.getSource().getEntity());
        }
    }

    private static void announceIfNeeded(ServerLevel level) {
        long dayKey = level.getDayTime() / 24000L;
        if (announcedDay == dayKey) return;
        announcedDay = dayKey;
        for (ServerPlayer p : level.players()) {
            // Крупная надпись + громкий звук прямым пакетом (volume 64)
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(
                    10, 70, 20));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                    Component.literal("§9ГОЛУБАЯ ЛУНА")));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                    Component.literal("§bЗомби спокойны... пока их не спровоцировать")));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    Holder.direct(CHIME), SoundSource.NEUTRAL,
                    p.getX(), p.getY(), p.getZ(), 64.0F, 1.4F, level.random.nextLong()));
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
