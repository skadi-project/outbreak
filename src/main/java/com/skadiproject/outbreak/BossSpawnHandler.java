package com.skadiproject.outbreak;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Боссы по кругу (S8.3, PLAN.md: волны 10, 20, 30... — Нулевой пациент,
 * Колосс, Королева улья, Палач, Некромант; после 50-й волны круг идёт
 * второй раз с усиленными здоровьем и уроном).
 *
 * <p>Босс приходит в первую ночь своей волны рядом со случайным игроком
 * (по одному боссу на боссовую волну, состояние — {@code WaveState.bossWave},
 * переживает перезапуск). Появление — звуковой сигнал (ванильный рог рейда)
 * и полоска здоровья босса (ванильный боссбар, видна игрокам в радиусе
 * {@code bossBarRange}).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class BossSpawnHandler {

    private BossSpawnHandler() {
    }

    /** Варианты боссов по порядку круга (индекс = (волна/10 - 1) % 5). */
    private static final String[] BOSS_CYCLE = {
            "patient_zero", "colossus", "hive_queen", "executioner", "necromancer"
    };

    /**
     * 1.3.1 (S39.2/S40.2, SPEC 3.2): босс ли зомби — вариант из цикла боссов,
     * усиленный круг (BossRound >= 1) или живой боссбар. Боссбар не
     * персистится, поэтому набор признаков, а не один.
     */
    public static boolean isBoss(InfectedZombie zombie) {
        if (zombie.getBossRound() >= 1 || hasBossBar(zombie.getId())) {
            return true;
        }
        String variantId = zombie.getVariantId();
        if (variantId == null) {
            return false;
        }
        for (String boss : BOSS_CYCLE) {
            if (boss.equals(variantId)) {
                return true;
            }
        }
        return false;
    }

    private static final net.minecraft.core.Holder.Reference<SoundEvent> HORN = SoundEvents.RAID_HORN;

    /** Проверка ночи не каждый тик (правило 6). */
    private static long lastCheckTick = -1;

    /** Боссбары живых боссов: entityId -> бар. */
    private static final Map<Integer, net.minecraft.server.level.ServerBossEvent> BOSS_BARS =
            new ConcurrentHashMap<>();

    /**
     * Идентификатор вида босса для волны (null — на этой волне босса нет).
     * Волны 10, 20, 30... — боссовые; круг из 5 боссов, после 50-й волны
     * начинается второй круг (усиленный, см. {@link #enhancedRound}).
     */
    public static String bossVariantFor(int wave) {
        if (wave < Config.NIGHT_CROWD_START_WAVE.get() || wave % 10 != 0) {
            return null;
        }
        int index = (wave / 10 - 1) % BOSS_CYCLE.length;
        return BOSS_CYCLE[index];
    }

    /**
     * Круг боссов для волны: 0 — первый проход (волны 10-50),
     * 1 — второй (волны 60-100, усиленные) и т. д.
     */
    public static int enhancedRound(int wave) {
        if (wave < Config.NIGHT_CROWD_START_WAVE.get() || wave % 10 != 0) {
            return -1;
        }
        return (wave / 10 - 1) / BOSS_CYCLE.length;
    }

    /**
     * Должен ли босс прийти сейчас: ночь, боссовая волна, на этой волне
     * босса ещё не было. Тестируемый гейт.
     */
    public static boolean bossDue(ServerLevel level) {
        if (!NightCrowdHandler.isNight(level)) {
            return false;
        }
        int wave = WaveState.get(level).getWave();
        if (bossVariantFor(wave) == null) {
            return false; // не боссовая волна
        }
        return WaveState.get(level).getBossWave() < wave;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) {
            return;
        }
        long tick = level.getGameTime();
        if (tick == lastCheckTick) {
            return;
        }
        lastCheckTick = tick;
        if (!bossDue(level)) {
            return;
        }
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return;
        }
        // Случайный игрок (PLAN: «рядом со случайным игроком»)
        Player target = players.get(new Random().nextInt(players.size()));
        spawnBoss(level, target);
    }

    /**
     * Спавн босса рядом с игроком: кольцо 12-20 блоков, поверхность,
     * усиление второго круга, боссбар и рог.
     *
     * @return созданный босс или null (нет варианта/места)
     */
    public static InfectedZombie spawnBoss(ServerLevel level, Player nearPlayer) {
        int wave = WaveState.get(level).getWave();
        String variantId = bossVariantFor(wave);
        if (variantId == null) {
            return null;
        }
        var variant = ZombieVariants.byId(variantId);
        if (variant == null) {
            return null;
        }

        double angle = Math.random() * Math.PI * 2;
        double radius = 12.0 + Math.random() * 8.0;
        double x = nearPlayer.getX() + Math.cos(angle) * radius;
        double z = nearPlayer.getZ() + Math.sin(angle) * radius;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (int) Math.floor(x), (int) Math.floor(z));

        var boss = new InfectedZombie(level);
        boss.moveTo(x, y, z, 0.0F, 0.0F);
        boss.setOrigin(MobOrigins.ZOMBIE);
        boss.setVariantId(variantId);
        boss.applyVariant(variant);
        ZombieSkillManager.applySkills(boss, wave);

        // Усиленный круг (волны после 50): здоровье и урон выше
        int round = enhancedRound(wave);
        boss.setBossRound(round);
        if (round >= 1) {
            double mult = Config.BOSS_ENHANCED_MULTIPLIER.get();
            var health = boss.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(Math.min(health.getBaseValue() * mult, 1024.0));
            }
            var damage = boss.getAttribute(Attributes.ATTACK_DAMAGE);
            if (damage != null) {
                damage.setBaseValue(Math.min(damage.getBaseValue() * mult, 64.0));
            }
        }
        boss.setHealth((float) boss.getMaxHealth());
        boss.setTarget(nearPlayer);
        level.addFreshEntity(boss);

        WaveState.get(level).setBossWave(wave);

        // Полоска здоровья босса + звуковой сигнал
        attachBossBar(level, boss, variantId, round);
        level.playSound(null, BlockPos.containing(nearPlayer.position()),
                OutbreakSounds.BOSS_APPEAR.value(), SoundSource.HOSTILE, 2.0F, 0.6F);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Boss {} spawned for wave {} (round {})",
                    variantId, wave, round);
        }
        return boss;
    }

    /**
     * Боссбар босса: имя вида, прогресс по здоровью, видят игроки в
     * радиусе bossBarRange.
     */
    static void attachBossBar(ServerLevel level, InfectedZombie boss,
            String variantId, int round) {
        var bar = new net.minecraft.server.level.ServerBossEvent(
                Component.literal(bossTitle(variantId, round)),
                BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setProgress(boss.getHealth() / boss.getMaxHealth());
        BOSS_BARS.put(boss.getId(), bar);
    }

    /**
     * Заголовок боссбара: русское имя + усиление второго круга.
     */
    private static String bossTitle(String variantId, int round) {
        String name = switch (variantId) {
            case "patient_zero" -> "Нулевой пациент";
            case "colossus" -> "Колосс";
            case "hive_queen" -> "Королева улья";
            case "executioner" -> "Палач";
            case "necromancer" -> "Некромант";
            default -> variantId;
        };
        return round >= 1 ? name + " (усиленный)" : name;
    }

    /**
     * Обновление боссбаров: раз в 10 тиков (правило 6) — прогресс по
     * здоровью, видимость игрокам в радиусе.
     */
    @SubscribeEvent
    public static void onServerTickBars(ServerTickEvent.Post event) {
        if (BOSS_BARS.isEmpty()) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        if (level == null || level.getGameTime() % 10L != 0L) {
            return;
        }
        double range = Config.BOSS_BAR_RANGE.get();
        double range2 = range * range;
        var iterator = BOSS_BARS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var boss = level.getEntity(entry.getKey());
            if (!(boss instanceof InfectedZombie zombie) || !zombie.isAlive()) {
                ((net.minecraft.server.level.ServerBossEvent) entry.getValue()).removeAllPlayers();
                iterator.remove();
                continue;
            }
            float progress = zombie.getMaxHealth() > 0
                    ? zombie.getHealth() / zombie.getMaxHealth() : 0.0F;
            entry.getValue().setProgress(Math.max(0.0F, Math.min(1.0F, progress)));
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(zombie) <= range2) {
                    entry.getValue().addPlayer(player);
                } else {
                    entry.getValue().removePlayer(player);
                }
            }
        }
    }

    /**
     * Трофеи боссов (S8.4, PLAN.md): при смерти босса выпадают
     * редкая сыворотка (гарантированное лечение) и звезда Нижнего мира
     * (замена Иссушителя как источник маяка; маяк крафтится по ванили).
     * Количества — в конфиге.
     */
    @SubscribeEvent
    public static void onBossDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()
                || !(event.getEntity() instanceof InfectedZombie zombie)
                || !hasBossBar(zombie.getId())) {
            return;
        }
        ServerLevel level = (ServerLevel) zombie.level();
        dropTrophy(level, zombie, new ItemStack(Outbreak.BOSS_SERUM.get()),
                Config.BOSS_SERUM_DROP_COUNT.get());
        dropTrophy(level, zombie, new ItemStack(Items.NETHER_STAR),
                Config.BOSS_NETHER_STAR_DROP_COUNT.get());
    }

    private static void dropTrophy(ServerLevel level, InfectedZombie boss, ItemStack stack, int count) {
        for (int i = 0; i < count; i++) {
            boss.spawnAtLocation(stack);
        }
    }

    /**
     * Боссбар убирается при уходе сущности из мира (смерть, дискорд).
     */
    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {        if (event.getLevel().isClientSide()) {
            return;
        }
        var bar = BOSS_BARS.remove(event.getEntity().getId());
        if (bar != null) {
            bar.removeAllPlayers();
        }
    }

    /** Живой ли боссбар у сущности (для тестов). */
    public static boolean hasBossBar(int entityId) {
        return BOSS_BARS.containsKey(entityId);
    }

    /** Сброс состояния (для тестов). */
    public static void resetForTests() {
        lastCheckTick = -1;
        for (var bar : BOSS_BARS.values()) {
            bar.removeAllPlayers();
        }
        BOSS_BARS.clear();
    }
}
