package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * S76.2 (ответ владельца, версия 2): ванильный рейд разбойников от «Дурного
 * знамения» не должен запускаться вообще (запрет старта ванильного рейда при
 * вызове дурным знаком). Снятие эффекта у ServerPlayer в момент применения:
 * ServerPlayer.tick ванили (Raid trigger «bad_omen у деревни») эффекта не
 * найдёт — рейд не стартует, полоса/волны/«победа» ванильного рейда не
 * создаются, дурные знамения от капитана патруля/рейда гаснут сразу.
 *
 * <p>Модовый ночной рейд VillageRaidHandler (S72.1) НЕ трогается: тик рейда по
 * времени/волне/деревне/флагу не зависит от BAD_OMEN. Откат враждебности
 * разбойников к зомби мода (RaiderHostility*, S76.2-итерация 1) выполнен по
 * просьбе владельца — файлы удалены; наш рейд к зомби и подмена рейдеров на
 * join-пути (S76.2-фикс «полоса есть, разбойников нет») не связаны с этим
 * файлом и остаются.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class BadOmenRaidBlocker {

    private BadOmenRaidBlocker() {
    }

    @SubscribeEvent
    public static void onMobEffectAdded(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect =
                event.getEffectInstance().getEffect();
        if (effect == MobEffects.BAD_OMEN) {
            // Эффект уже применён — снять мгновенно (Holder-сравнение реестра): рейд от дурного знамения не стартует.
            player.removeEffect(MobEffects.BAD_OMEN);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] BAD_OMEN снят у {} (S76.2: ванильный рейд от знамения запрещён)",
                        player.getGameProfile().getName());
            }
        }
    }
}