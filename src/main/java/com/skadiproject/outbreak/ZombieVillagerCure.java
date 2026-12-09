package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * 1.3.1 (S40.6, решение 26/27): таймер лечения зомби-жителя антидотом —
 * не мгновенное, случайно {@code cure.minSeconds..cure.maxSeconds}
 * (по умолчанию 2-5 минут), как у лечения заражённых мобов.
 *
 * <p>Зомби-житель — ванильный класс: состояние (оставшиеся тики) живёт во
 * вложении {@code outbreak:zombie_villager_cure} и переживает перезапуск
 * мира. Счёт ведётся в {@link EntityTickEvent.Post} по образцу
 * {@code SunRuleHandler}. Завершение — {@link AntidoteHandler#cureZombieVillager}.
 *
 * <p>Эффекты как у ванильной конвертации (золотое яблоко): снятие слабости,
 * сила на время лечения, лечимый моб не деспавнит; изредка «ворчит».
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class ZombieVillagerCure {

    private ZombieVillagerCure() {
    }

    /**
     * Начать лечение зомби-жителя: случайная длительность из конфига.
     * Шприц уже израсходован применяющим. Повторный вызов игнорируется.
     *
     * @return true, если лечение начато (первый вызов)
     */
    public static boolean start(ZombieVillager zombieVillager) {
        if (isCuring(zombieVillager) || zombieVillager.level().isClientSide()) {
            return false;
        }
        int min = Config.CURE_MIN_SECONDS.get() * 20;
        int max = Math.max(min, Config.CURE_MAX_SECONDS.get() * 20);
        // минимум 1 тик: нулевая длительность означает «завершится в следующем тике»
        int ticks = Math.max(1, min >= max ? min
                : min + zombieVillager.getRandom().nextInt(max - min + 1));
        zombieVillager.setData(Outbreak.ZOMBIE_VILLAGER_CURE.get(), ticks);
        // Как ванильная конвертация: лечимый моб не деспавнится
        zombieVillager.setPersistenceRequired();
        zombieVillager.removeEffect(MobEffects.WEAKNESS);
        zombieVillager.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0));
        if (!zombieVillager.isSilent() && zombieVillager.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, zombieVillager.getX(), zombieVillager.getEyeY(), zombieVillager.getZ(),
                    SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Cure started for zombie villager {}: {} ticks",
                    zombieVillager.getId(), ticks);
        }
        return true;
    }

    /** Идёт ли лечение (для повторного применения шприца и тестов). */
    public static boolean isCuring(ZombieVillager zombieVillager) {
        return ticks(zombieVillager) > 0;
    }

    /** Оставшиеся тики лечения (для тестов). */
    public static int ticks(ZombieVillager zombieVillager) {
        Integer value = zombieVillager.getExistingDataOrNull(Outbreak.ZOMBIE_VILLAGER_CURE.get());
        return value == null ? 0 : value;
    }

    /** Счёт таймера и завершение лечения (вызывается и из тестов напрямую). */
    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ZombieVillager zombieVillager)
                || zombieVillager.level().isClientSide()) {
            return;
        }
        int ticks = ticks(zombieVillager);
        if (ticks <= 0) {
            return;
        }
        if (ticks % 100 == 0 && !zombieVillager.isSilent()) {
            zombieVillager.playSound(SoundEvents.ZOMBIE_VILLAGER_AMBIENT,
                    1.0F, 0.6F + zombieVillager.getRandom().nextFloat() * 0.4F);
        }
        if (ticks <= 1) {
            zombieVillager.setData(Outbreak.ZOMBIE_VILLAGER_CURE.get(), 0);
            AntidoteHandler.cureZombieVillager(zombieVillager);
            return;
        }
        zombieVillager.setData(Outbreak.ZOMBIE_VILLAGER_CURE.get(), ticks - 1);
    }
}
