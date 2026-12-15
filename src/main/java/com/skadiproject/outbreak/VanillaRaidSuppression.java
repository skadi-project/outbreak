package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.raid.Raider;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * S76.2 (итерация 3, по просьбе владельца после «ванильные рейды начинаются как обычно»):
 * ванильные разбойники и их рейд (в т.ч. рейд от дурного знамения) полностью запрещены.
 *
 * <p>Механика (табельный тик overworld раз в секунду, не каждый тик — правило 6):
 * 1) «дурное знамение» у игрока снимается при применении (MobEffectEvent.Added-путь оказался
 *    ненадёжным на 1.21.1 — жалоба владельца; здесь дубль на ServerTick: hasEffect(BAD_OMEN) ->
 *    removeEffect: ServerPlayer.tick ванильного триггера рейда эффекта не найдёт -> рейд не стартует);
 * 2) ванильные рейдеры (Raider: pillager/равагер/vindicator/evoker/witch и патруль, лагерь, волна)
 *    не добавляются в мир (EntityJoin — setCanceled(true)) — спавн патруля/рейда/лагеря гасится в момент появления;
 * 3) уже заспавненные до тика ванильные рейдеры удаляются без дропа раз в секунду (discard, не kill —
 *    без звука/дропа; «сами разбойники» исчезают, дропа рейдового лута нет);
 *    модовый ночной рейд деревни НЕ трогается: он ставит InfectedZombie (не Raider) в VillageRaidHandler.spawnRaid —
 *    рейдеры мода под cancel/discard не попадают (проверка instanceof Raider).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class VanillaRaidSuppression {

    private VanillaRaidSuppression() {
    }

    /** Гейт раз в секунду (правило 6): sweep существующих рейдеров + BAD_OMEN у игроков. */
    private static long lastSweepGameTime = -1;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        if (lastSweepGameTime > 0 && now - lastSweepGameTime < 20L) {
            return;
        }
        lastSweepGameTime = now;

        // 1) дурное знамение не живёт у игрока: ванильный рейд от знамения не стартует (1.3a).
        for (ServerPlayer player : level.players()) {
            if (player.hasEffect(MobEffects.BAD_OMEN)) {
                player.removeEffect(MobEffects.BAD_OMEN);
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.info("[Outbreak] BAD_OMEN снят у {} (S76.2v3: ванильный рейд запрещён)",
                            player.getGameProfile().getName());
                }
            }
        }

        // 3) существующие ванильные рейдеры (Raider) — discard без дропа раз в секунду.
        // Модовый рейд ставит InfectedZombie (не Raider) — не задет.
        net.minecraft.world.phys.AABB sweepBox =
                net.minecraft.world.phys.AABB.ofSize(new net.minecraft.world.phys.Vec3(0, 0, 0), 1.0E6, 1.0E4, 1.0E6);
        for (Raider raider : level.getEntitiesOfClass(Raider.class, sweepBox)) {
            if (!raider.isRemoved()) {
                raider.discard();
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        // 2) ванильный рейдер (Raider — патруль, лагерь, волна рейда, наездник) не добавляется в мир.
        // Raider из модового рейда нет (InfectedZombie не Raider). Не отменяем не-рейдеров.
        if (entity instanceof Raider && !(entity.getType() == EntityType.PLAYER)) {
            event.setCanceled(true);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Отменено появление ванильного рейдера {} (S76.2v3)",
                        EntityType.getKey(entity.getType()));
            }
        }
    }
}