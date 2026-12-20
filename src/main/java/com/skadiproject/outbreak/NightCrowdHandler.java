package com.skadiproject.outbreak;

import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Толпы каждую ночь (S8.1, PLAN.md раздел 3/10: волна 10+, сутки 100+).
 *
 * <p>Каждую ночь, начиная с волны {@code nightCrowdStartWave} (по умолчанию
 * 10 — начало Безумия), на каждого игрока идёт толпа зомби. Размер толпы
 * растёт с волной ({@code nightCrowdBase + рост * (волна - стартовая)}),
 * но не превышает лимиты: {@code maxZombiesPerPlayer} (100) на игрока и
 * {@code maxZombiesPerWorld} (300) на мир. Здоровье и урон толпных зомби
 * растут с волной (проценты за волну в конфиге, с потолком — S8.2
 * продолжает работу с масштабированием).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class NightCrowdHandler {

    private NightCrowdHandler() {
    }

    /** Ночь, на которую толпа уже вышла (dayTime / 24000), — один спавн за ночь. */
    private static long lastCrowdNight = -1;

    /** Проверка ночи не каждый тик (правило 6). */
    private static long lastCheckTick = -1;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) {
            return;
        }
        long tick = level.getGameTime();
        // F12/S04: проверка раз в секунду (как у остальных ночных обработчиков, правило 6)
        if (lastCheckTick > 0 && tick - lastCheckTick < 20L) {
            return;
        }
        lastCheckTick = tick;
        if (!crowdDue(level)) {
            return;
        }
        lastCrowdNight = nightKey(level);
        int total = 0;
        for (Player player : level.players()) {
            total += spawnCrowdFor(level, player);
        }
        if (total > 0 && Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Night crowd: {} zombies spawned for {} players (night {})",
                    total, level.players().size(), nightKey(level));
        }
    }

    /**
     * Должна ли сейчас выйти ночная толпа: ночь, волна от пороговой,
     * на эту ночь ещё не выходила. Тестируемый гейт.
     */
    public static boolean crowdDue(ServerLevel level) {
        if (!isNight(level)) {
            return false;
        }
        if (nightKey(level) == lastCrowdNight) {
            return false; // на эту ночь толпа уже вышла
        }
        return WaveState.get(level).getWave() >= Config.NIGHT_CROWD_START_WAVE.get();
    }

    /**
     * Ночь ли сейчас (вечер 13000 — до рассвета 22500; после 22500 зомби
     * скоро горят — толпа бессмысленна).
     */
    public static boolean isNight(ServerLevel level) {
        long time = level.getDayTime() % 24000L;
        return time >= 13000L && time < 22500L;
    }

    /**
     * Ключ ночи: день, чьей ночью идёт толпа (nightfall дня N после N*24000).
     */
    public static long nightKey(ServerLevel level) {
        return level.getDayTime() / 24000L;
    }

    /**
     * Размер толпы для волны: base + рост * (волна - стартовая), не меньше 1
     * и не больше лимита на игрока (волны выше 50 не дают бессмысленных
     * чисел — рост продолжается, но по формуле числа зомби ограничены
     * лимитом, выше которого толпа всё равно не выйдет).
     */
    public static int crowdSizeFor(int wave) {
        int extra = Math.max(0, wave - Config.NIGHT_CROWD_START_WAVE.get());
        int size = Config.NIGHT_CROWD_BASE.get()
                + extra * Config.NIGHT_CROWD_PER_WAVE.get();
        // S30.3: предел формулы убран; 0 в конфиге = без ограничения
        return Math.max(1, ZombieLimits.boundedBy(size, ZombieLimits.perPlayerBudget()));
    }

    /**
     * Множитель здоровья толпных зомби для волны (с потолком).
     */
    public static double healthScaleFor(int wave) {
        int extra = Math.max(0, wave - Config.NIGHT_CROWD_START_WAVE.get());
        double mult = 1.0 + extra * Config.NIGHT_CROWD_SCALE_PER_WAVE.get();
        return Math.min(mult, Config.NIGHT_CROWD_SCALE_MAX.get());
    }

    /**
     * Множитель урона толпных зомби для волны (с потолком).
     */
    public static double damageScaleFor(int wave) {
        int extra = Math.max(0, wave - Config.NIGHT_CROWD_START_WAVE.get());
        double mult = 1.0 + extra * Config.NIGHT_CROWD_DAMAGE_PER_WAVE.get();
        return Math.min(mult, Config.NIGHT_CROWD_SCALE_MAX.get());
    }

    /**
     * Выпустить толпу на игрока: кольцо 12–20 блоков, поверхность, зомби
     * с умениями текущей волны и целью-игроком. Лимиты: на игрока
     * (maxZombiesPerPlayer, радиус 128) и на мир (maxZombiesPerWorld);
     * свои счётчики на время батча — кэш числа зомби в мире обновляется
     * раз в тик и не видит спавн этого тика.
     *
     * @return число заспавненных зомби
     */
    public static int spawnCrowdFor(ServerLevel level, Player player) {
        if (level.dimension() != Level.OVERWORLD) {
            return 0; // PLAN: в Нижнем мире враждебных мобов нет
        }
        int wave = WaveState.get(level).getWave();
        // S9.3: ночью кровавой луны толпа больше
        boolean bloodMoon = BloodMoonHandler.isBloodMoon(level) && BloodMoonHandler.isNight(level);
        int size = bloodMoon ? BloodMoonHandler.crowdBoost(crowdSizeFor(wave)) : crowdSizeFor(wave);

        // Бюджеты с учётом уже существующих зомби (правило 6: подсчёт один
        // раз на батч, дальше вычитаем сами). S30.3: 0 = без лимита.
        int perPlayerBudget = ZombieLimits.remainingForPlayer(level, player);
        int worldBudget = ZombieLimits.remainingInWorld(level);
        int budget = ZombieLimits.boundedBy(size, Math.min(perPlayerBudget, worldBudget));
        if (budget <= 0) {
            return 0;
        }

        double healthMult = healthScaleFor(wave);
        double damageMult = damageScaleFor(wave);
        // S9.3: ночью кровавой луны зомби толпы дополнительно усилены
        if (bloodMoon) {
            healthMult = Math.min(healthMult * BloodMoonHandler.healthMultiplier(), 20.0);
            damageMult = Math.min(damageMult * BloodMoonHandler.damageMultiplier(), 20.0);
        }
        int spawned = 0;
        for (int i = 0; i < budget; i++) {
            double angle = Math.PI * 2 * i / Math.max(1, size);
            double radius = 12.0 + (i % 4) * 2.5;
            double x = player.getX() + Math.cos(angle) * radius;
            double z = player.getZ() + Math.sin(angle) * radius;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(x), (int) Math.floor(z));
            var zombie = new InfectedZombie(level);
            zombie.moveTo(x, y, z, 0.0F, 0.0F);
            zombie.setOrigin(MobOrigins.ZOMBIE);
            zombie.setVariantId(ZombieVariants.BASE_ID);
            ZombieSkillManager.applySkills(zombie, wave);
            scaleStats(zombie, healthMult, damageMult);
            zombie.setTarget(player);
            level.addFreshEntity(zombie);
            spawned++;
        }
        return spawned;
    }

    /**
     * Масштаб здоровья и урона с волной (PLAN: «масштаб урона и здоровья
     * растёт с волной»). Множитель с потолком из конфига.
     */
    static void scaleStats(InfectedZombie zombie, double healthMult, double damageMult) {
        var health = zombie.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && healthMult > 1.0) {
            health.setBaseValue(Math.min(health.getBaseValue() * healthMult, 1024.0));
            zombie.setHealth((float) zombie.getMaxHealth());
        }
        var damage = zombie.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && damageMult > 1.0) {
            damage.setBaseValue(Math.min(damage.getBaseValue() * damageMult, 64.0));
        }
    }

    /** Сброс состояния ночи (для тестов и после смены мира). */
    public static void resetForTests() {
        lastCrowdNight = -1;
    }
}
