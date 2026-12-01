package com.skadiproject.outbreak;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Правило солнца (S3.7): пока wave &lt; 3 зомби горят на солнце
 * (ванильное поведение), с волны 3 — не горят.
 *
 * <p>Механика: горение зажигается в {@link Zombie#aiStep} при
 * {@code isSunSensitive() && isSunBurnTick()} (затем igniteForSeconds(8)).
 * Для InfectedZombie переопределяется isSunSensitive(); для остальных зомби
 * (включая ванильных зомби-жителей, которые остаются в мире для антидота,
 * и ванильных зомби) гасим возгорание на EntityTickEvent.Pre до того,
 * как урон будет нанесён.
 *
 * <p>Утопленники в ванили не горят (наследуют isSunSensitive() == true, но
 * aiStep не зажигает их в воде; фактически в 1.21.1 Drowned горят — в
 * отличие от Husk, который переопределяет isSunSensitive() == false).
 * Здесь правило применяется единообразно к семейству зомби: с волны 3
 * никто из семейства не горит.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class SunRuleHandler {

    /** С этой волны зомби перестают гореть на солнце (таблица 0.3). */
    private static final int SUN_IMMUNE_WAVE = 3;

    @SubscribeEvent
    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        // Всё семейство зомби (ванильные, зомби-жители, утопленники, хаски,
        // зомбифицированные пиглины и наш InfectedZombie)
        if (!(entity instanceof Zombie) || !(entity instanceof LivingEntity living)) {
            return;
        }
        if (entity.isOnFire() && isSunShielded(living)) {
            // Гасим только если огонь именно от солнца (день + небо над головой):
            // огонь от других источников сохраняется.
            ServerLevel level = (ServerLevel) entity.level();
            if (level.isDay() && level.canSeeSky(BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ()))) {
                entity.clearFire();
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.debug("[Outbreak] Sun rule: extinguished {} (wave {})",
                            entity.getType(), WaveState.get(level).getWave());
                }
            }
        }
    }

    /**
     * true, когда с текущей волной солнце не должно поджигать зомби.
     */
    public static boolean isSunShielded(LivingEntity entity) {
        ServerLevel level = (ServerLevel) entity.level();
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        return WaveState.get(level).getWave() >= SUN_IMMUNE_WAVE;
    }
}
