package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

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
            // 1.3.1 (S40.6, д8): иммунитет и вылеченному зомби-жителю —
            // единая награда за оба пути лечения (гейт cure.immunity)
            if (Config.CURE_IMMUNITY.get()) {
                InfectionImmunity.grant(villager);
            }
            serverLevel.playSound(null, villager.getX(), villager.getY(), villager.getZ(),
                    SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return villager;
    }

    /**
     * 1.3.1 (S40.2, SPEC 3.2): лечение заражённого моба антидотом — возвращает
     * оригинального моба. Условия (PLAN 3.1, д5): известный тип носителя
     * ({@link MobOrigins#typeFor}), не босс, не двойник игрока. Успех 100 %,
     * без броска шанса (д6). Снаряжение и «карман» выпадают рядом (д7),
     * выдаётся иммунитет (д8, гейт {@code cure.immunity}), звук и частицы
     * как у лечения зомби-жителя.
     *
     * @return новый моб или null, если лечение не применимо (предмет не расходуется)
     */
    public static LivingEntity cureInfectedZombie(com.skadiproject.outbreak.entity.InfectedZombie zombie) {
        if (!(zombie.level() instanceof ServerLevel serverLevel) || zombie.isRemoved()) {
            return null;
        }
        net.minecraft.world.entity.EntityType<?> type = MobOrigins.typeFor(zombie.getOrigin());
        if (type == null || BossSpawnHandler.isBoss(zombie) || zombie.getPlayerUuid() != null) {
            return null;
        }
        Entity created = type.create(serverLevel);
        if (!(created instanceof LivingEntity mob)) {
            return null;
        }
        mob.moveTo(zombie.getX(), zombie.getY(), zombie.getZ(), zombie.getYRot(), 0.0F);
        // 1.3.1 (S40.3, SPEC 3.4): доля максимума зомби (cure.healthFraction),
        // но не больше максимума моба (д7/PLAN 3.1)
        var zombieMaxAttr = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        var mobMaxAttr = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (zombieMaxAttr != null && mobMaxAttr != null) {
            float health = (float) Math.min(
                    zombieMaxAttr.getValue() * Config.CURE_HEALTH_FRACTION.get(),
                    mobMaxAttr.getValue());
            mob.setHealth(Math.max(1.0F, health));
        }
        // Снаряжение и «карман» выпадают рядом (д7) — правило смерти двойника
        zombie.dropCarriedItems();
        // 1.3.1 (S40.6, fix cured-mob-vanishes): иммунитет выдаётся ДО
        // addFreshEntity — иначе onEntityJoin съедает cured-моба как обычное
        // животное (волна >= 2) до выдачи признака. Добавление в мир — до
        // discard зомби, как в ванильном convertTo (add -> discard).
        if (Config.CURE_IMMUNITY.get()) {
            InfectionImmunity.grant(mob);
        }
        serverLevel.addFreshEntity(mob);
        zombie.discard();
        serverLevel.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 1.0F, 1.0F);
        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                mob.getX(), mob.getY() + 1.0, mob.getZ(), 8, 0.3, 0.5, 0.3, 1.0);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Cured infected zombie (origin {}) into {} at ({}, {}, {})",
                    zombie.getOrigin(), type.toShortString(), mob.getX(), mob.getY(), mob.getZ());
        }
        return mob;
    }

    /**
     * 1.3.1 (S40.2, решение 26): применение шприца по заражённому мобу из
     * {@link MedicalItem#interactLivingEntity} (и GameTest: мок-игрок не
     * ServerPlayer, поэтому ветка выделена). Гейт — {@code cure.infectedMobs}.
     * Лечение не мгновенное: запускает конвертацию на случайные
     * {@code cure.minSeconds..cure.maxSeconds} (по умолчанию 2-5 минут);
     * шприц расходуется сразу при успешном запуске; повторное применение
     * по уже лечимому зомби ничего не делает и не расходует предмет.
     *
     * @return true, если конвертация запущена (шприц расходуется)
     */
    public static boolean tryCureMob(Player player, ItemStack stack, LivingEntity target) {
        if (target instanceof com.skadiproject.outbreak.entity.InfectedZombie infected
                && Config.CURE_INFECTED_MOBS.get()) {
            // Отказ на старте (правило 13, д5): предмет не расходуется
            if (MobOrigins.typeFor(infected.getOrigin()) == null
                    || BossSpawnHandler.isBoss(infected)
                    || infected.getPlayerUuid() != null) {
                return false;
            }
            if (infected.startCure()) {
                stack.consume(1, player);
                return true;
            }
        }
        return false;
    }

}
