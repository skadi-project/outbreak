package com.skadiproject.outbreak;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Замена враждебных мобов на InfectedZombie (волна 1+) и удаление боссов (S3.2).
 *
 * <p>Механика: на {@link EntityJoinLevelEvent} (срабатывает и при спавне,
 * и при загрузке сущности из чанка) враждебный моб Верхнего мира отменяется
 * и ставится в очередь замены. Очередь обрабатывается в конце тика сервера:
 * во время загрузки чанка событие может прийти до статуса FULL, и трогать
 * мир в этот момент нельзя (риск дедлока загрузки чанков).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class MobReplacementHandler {

    /**
     * Отложенная замена: снимок исходного моба для спавна InfectedZombie в конце тика.
     */
    private record Replacement(
            ResourceKey<Level> dimension,
            double x, double y, double z,
            float yRot,
            int origin,
            double maxHealth, double health,
            double speed,
            double attackDamage) {
    }

    private static final Queue<Replacement> PENDING = new ConcurrentLinkedQueue<>();

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Entity entity = event.getEntity();

        // Боссы из конфига удаляются и не спавнятся на любой волне
        if (isRemovedBoss(entity)) {
            event.setCanceled(true);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Removed boss {} (loadedFromDisk={})",
                        entity.getType(), event.loadedFromDisk());
            }
            return;
        }

        if (!Config.REPLACE_HOSTILE_MOBS.get()) {
            return;
        }
        // Только Верхний мир
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        // Наши зомби и невраждебные мобы не заменяются
        if (entity instanceof InfectedZombie || !(entity instanceof Enemy)) {
            return;
        }
        // Только с волны 1 (в Безумии волна заведомо >= 10)
        WaveState waveState = WaveState.get(level.getServer().overworld());
        if (waveState.getWave() < 1) {
            return;
        }

        if (!(entity instanceof LivingEntity living)) {
            return;
        }

        event.setCanceled(true);
        PENDING.add(snapshot(living, level));
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Queued replacement of {} at ({}, {}, {})",
                    entity.getType(), entity.getX(), entity.getY(), entity.getZ());
        }
    }

    /**
     * Обработка очереди замен в конце тика сервера.
     */
    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        Replacement r;
        while ((r = PENDING.poll()) != null) {
            ServerLevel level = server.getLevel(r.dimension());
            if (level == null) {
                continue;
            }
            InfectedZombie zombie = new InfectedZombie(level);
            zombie.moveTo(r.x(), r.y(), r.z(), r.yRot(), 0.0F);
            zombie.setOrigin(r.origin());

            copyAttribute(zombie.getAttribute(Attributes.MAX_HEALTH), r.maxHealth());
            zombie.setHealth((float) Math.min(r.maxHealth(), r.health()));
            copyAttribute(zombie.getAttribute(Attributes.MOVEMENT_SPEED), r.speed());
            if (r.attackDamage() > 0.0) {
                copyAttribute(zombie.getAttribute(Attributes.ATTACK_DAMAGE), r.attackDamage());
            }

            level.addFreshEntity(zombie);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Spawned InfectedZombie (origin={}) replacing mob at ({}, {}, {})",
                        r.origin(), r.x(), r.y(), r.z());
            }
        }
    }

    private static Replacement snapshot(LivingEntity original, ServerLevel level) {
        double maxHealth = valueOf(original.getAttribute(Attributes.MAX_HEALTH));
        return new Replacement(
                level.dimension(),
                original.getX(), original.getY(), original.getZ(),
                original.getYRot(),
                MobOrigins.codeFor(original.getType()),
                maxHealth,
                Math.min(original.getHealth(), maxHealth),
                valueOf(original.getAttribute(Attributes.MOVEMENT_SPEED)),
                valueOf(original.getAttribute(Attributes.ATTACK_DAMAGE)));
    }

    /**
     * Замена уже существующего моба в загруженном чанке (S3.3, старт волны):
     * снимок характеристик, постановка в очередь, удаление оригинала.
     */
    static void queueExisting(LivingEntity original, ServerLevel level) {
        PENDING.add(snapshot(original, level));
        original.discard();
    }

    private static double valueOf(AttributeInstance attribute) {
        return attribute == null ? 0.0 : attribute.getValue();
    }

    private static void copyAttribute(AttributeInstance target, double value) {
        if (target != null && value > 0.0) {
            target.setBaseValue(value);
        }
    }

    private static boolean isRemovedBoss(Entity entity) {
        ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (key == null) {
            return false;
        }
        String id = key.toString();
        List<? extends String> bosses = Config.REMOVED_BOSSES.get();
        return bosses != null && bosses.contains(id);
    }
}
