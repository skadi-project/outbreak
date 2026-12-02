package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;

/**
 * S5.5: логика антидота (PLAN.md раздел 6).
 *
 * <p>Лечит заражение игрока с шансом по стадии (конфиг, таблица 0.3:
 * infection.cureChance = 100% / 75% / 50%). При неудаче шприц расходуется,
 * стадия не меняется — попытку можно повторить. Также лечит зомби-жителя:
 * сущность становится жителем (единственный способ, ванильное лечение
 * золотым яблоком отключено в S3.4).
 */
public final class AntidoteHandler {

    private AntidoteHandler() {
    }

    /** Шанс лечения по стадии заражения (1..3), в процентах. */
    public static double cureChance(int stage) {
        return switch (stage) {
            case 1 -> Config.CURE_CHANCE_STAGE1.get();
            case 2 -> Config.CURE_CHANCE_STAGE2.get();
            case 3 -> Config.CURE_CHANCE_STAGE3.get();
            default -> 0.0;
        };
    }

    /**
     * Применение антидота к игроку. Вызывается по завершении анимации
     * ({@code finishUsingItem}). При успехе заражение снимается целиком
     * (стадия, таймеры, дебаффы и их ванильные эффекты — как /outbreak cure);
     * при неудаче ничего не меняется. В обоих случаях предмет расходует
     * вызывающий.
     *
     * @return true, если заражение снято
     */
    public static boolean tryCurePlayer(ServerPlayer target) {
        InfectionData data = InfectionData.get(target);
        if (!data.isInfected()) {
            return false;
        }
        boolean cured = tryCure(data, target.getRandom());
        if (cured) {
            MedicalItemEffects.removeAllDebuffEffects(target, data);
            InfectionSyncPacket.send(target, 0);
        }
        return cured;
    }

    /**
     * Чистая логика лечения: бросок шанса по стадии, при успехе — снятие
     * заражения целиком (стадия, таймеры, дебаффы в данных; ванильные
     * эффекты снимает {@link #tryCurePlayer}). Без сетевых пакетов —
     * используется также GameTest-ами (мок-игроки).
     *
     * @return true, если заражение снято
     */
    public static boolean tryCure(InfectionData data, net.minecraft.util.RandomSource random) {
        if (!data.isInfected()) {
            return false;
        }
        int stage = data.getStage();
        double chance = cureChance(stage);
        if (random.nextDouble() * 100.0 >= chance) {
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Antidote failed (stage {}, chance {}%)", stage, chance);
            }
            return false;
        }
        data.clearAll();
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Antidote cured (stage {}, chance {}%)", stage, chance);
        }
        return true;
    }

    /**
     * Лечение зомби-жителя антидотом: мгновенная конвертация в жителя
     * с переносом профессии, возраста, здоровья и сделок (как ванильный
     * {@code finishConversion}, без отсрочки и звука превращения).
     *
     * @return новый житель или null, если конвертация не удалась
     */
    public static Villager cureZombieVillager(ZombieVillager zombieVillager) {
        if (!(zombieVillager.level() instanceof ServerLevel serverLevel) || zombieVillager.isRemoved()) {
            return null;
        }
        Villager villager = zombieVillager.convertTo(net.minecraft.world.entity.EntityType.VILLAGER, false);
        if (villager != null) {
            villager.setVillagerData(zombieVillager.getVillagerData());
            if (zombieVillager.isBaby()) {
                villager.setBaby(true);
            }
            double maxHealth = villager.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getValue();
            villager.setHealth((float) Math.min(maxHealth, zombieVillager.getHealth()));
            serverLevel.playSound(null, villager.getX(), villager.getY(), villager.getZ(),
                    SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return villager;
    }

}
