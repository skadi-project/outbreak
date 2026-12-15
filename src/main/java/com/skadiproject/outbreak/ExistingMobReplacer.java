package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.Level;

/**
 * S3.3: при начале волны >= 1 заменяет уже существующих враждебных мобов
 * в загруженных чанках Верхнего мира (первое срабатывание — переход к волне 1).
 *
 * <p>Мобы в ещё не загруженных чанках заменяются при их загрузке —
 * это делает {@link MobReplacementHandler} (S3.2) на EntityJoinLevelEvent,
 * который срабатывает и для сущностей, читаемых с диска.
 */
public class ExistingMobReplacer implements WaveEventListener {

    @Override
    public void onWaveStart(ServerLevel world, int wave) {
        if (wave < 1 || !Config.REPLACE_HOSTILE_MOBS.get()) {
            return;
        }
        // Замена — только Верхний мир
        if (world.dimension() != Level.OVERWORLD) {
            return;
        }

        // Сначала собираем цели: discard() во время итерации меняет набор сущностей
        List<LivingEntity> targets = new ArrayList<>();
        WaveState waveState = WaveState.get(world.getServer().overworld());
        boolean animals = waveState.getWave() >= 2 && Config.INFECT_ANIMALS.get();
        // S10.1: жители рядом с игроком защищены («жители, не защищённые
        // игроком, заражаются») — они остаются жителями до ночных рейдов
        int protectRadius = VillageRaidHandler.protectRadius();
        for (Entity entity : world.getEntities().getAll()) {
            // Наши зомби и ванильные зомби-жители не заменяются
            // (зомби-жители нужны для антидота в S5.5)
            if (entity instanceof InfectedZombie || entity instanceof ZombieVillager) {
                continue;
            }
            // 1.3.1 (S40.4, правило 14): иммунный моб не заменяется при старте волны
            if (entity instanceof LivingEntity living && InfectionImmunity.has(living)) {
                continue;
            }
            // Враждебные мобы и жители — с волны 1, животные кроме прирученных — с волны 2.
            // S72.1: участник активного ванильного рейда разбойников не подменяется (рейд не ломаем)
            if (entity instanceof Raider raider && raider.getCurrentRaid() != null) {
                continue;
            }
            // S72.1: житель с активным ванильным рейдом у своей позиции не подменяется
            if (entity instanceof Villager v && VillageRaidHandler.vanillaRaidActiveAt(world, v.blockPosition())) {
                continue;
            }
            boolean target = (entity instanceof Enemy || entity instanceof Villager
                    || (animals && entity instanceof Animal animal
                        && !MobReplacementHandler.isTamed(entity)
                        && MobReplacementHandler.hasCurableVariant(animal.getType())
                        && world.getRandom().nextDouble() < Config.INFECT_ANIMAL_CHANCE.get()))
                    && entity instanceof LivingEntity living;
            if (!target) {
                continue;
            }
            // S10.1: житель в радиусе защиты игрока — не превращается
            if (entity instanceof Villager villager
                    && VillageRaidHandler.villagerProtected(villager, world)) {
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.info("[Outbreak] Wave start {}: villager protected by player, skipped ({})",
                            wave, villager.blockPosition().toShortString());
                }
                continue;
            }
            targets.add((LivingEntity) entity);
        }
        for (LivingEntity living : targets) {
            if (living instanceof Animal animal) {
                MobReplacementHandler.queueAnimalConversion(animal, world);
            } else {
                MobReplacementHandler.queueExisting(living, world);
            }
        }
        if (!targets.isEmpty() && Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Wave start {}: queued replacement of {} existing hostile mobs",
                    wave, targets.size());
        }
    }

    @Override
    public void onDayStart(ServerLevel world, int day) {
    }
}
