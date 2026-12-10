package com.skadiproject.outbreak;

import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * 1.4.0 (S44.2): распределение любого урона по частям тела игрока.
 *
 * <p>Слушает {@link LivingDamageEvent.Post} (после расчёта урона, как
 * {@link PlayerDebuffHandler}) и делит источники на три класса
 * (SPEC 1.3):
 * <ul>
 *   <li><b>направленный</b> (мобы, игроки, снаряды с владельцем) — часть
 *       выбирается по направлению атакующего относительно взгляда игрока;</li>
 *   <li><b>рассеянный</b> (огонь, лава, утопление, магия, взрыв, кактус,
 *       молния) — часть по «площади» тела;</li>
 *   <li><b>падение</b> — по ногам.</li>
 * </ul>
 * Голод и {@code /kill} части не повреждают. Творческий/Наблюдатель
 * не участвуют ({@link PlayerProtection#canModHurt}).
 *
 * <p>Удар по сломанной части переливается в торс (кроме головы — её
 * обнуление смертельно). Смерть от сломанной головы ({@code limb.headBreakFatal})
 * выполняется здесь же: собственный тип урона {@code outbreak:head_trauma},
 * титр «Черепно-мозговая травма» и предупреждение при тяжёлом ранении
 * головы (PLAN.md 1.4.0 раздел 2.6).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class LimbDamageHandler {

    /** Собственный тип урона «смертельная травма головы» (по образцу PlayerProtection.INFECTION_DAMAGE). */
    public static final ResourceKey<DamageType> HEAD_TRAUMA = ResourceKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "head_trauma"));

    /** Радиус, в котором игроки видят титр чужой смерти от головы (допущение 27). */
    private static final double TITLE_RADIUS = 64.0;

    // --- Веса выбора части (SPEC 1.3; д5: не из указания человека, кодом, не конфигом) ---

    record Weight(Limb limb, int weight) {
    }

    /** Фронт: |угол| <= 60°. */
    static final List<Weight> FRONT = List.of(
            new Weight(Limb.TORSO, 40),
            new Weight(Limb.ARM_LEFT, 15), new Weight(Limb.ARM_RIGHT, 15),
            new Weight(Limb.HEAD, 15),
            new Weight(Limb.LEG_LEFT, 7), new Weight(Limb.LEG_RIGHT, 8));

    /** Тыл: |угол| > 120°. */
    static final List<Weight> BACK = List.of(
            new Weight(Limb.TORSO, 50),
            new Weight(Limb.LEG_LEFT, 25), new Weight(Limb.LEG_RIGHT, 25));

    /** Левый бок (60°..120° слева). */
    static final List<Weight> LEFT = List.of(
            new Weight(Limb.ARM_LEFT, 40),
            new Weight(Limb.TORSO, 30),
            new Weight(Limb.HEAD, 15),
            new Weight(Limb.LEG_LEFT, 15));

    /** Правый бок (зеркально). */
    static final List<Weight> RIGHT = List.of(
            new Weight(Limb.ARM_RIGHT, 40),
            new Weight(Limb.TORSO, 30),
            new Weight(Limb.HEAD, 15),
            new Weight(Limb.LEG_RIGHT, 15));

    /** Рассеянный урон (стихии без направления): по «площади» тела, голова почти не страдает. */
    static final List<Weight> SCATTERED = List.of(
            new Weight(Limb.TORSO, 45),
            new Weight(Limb.ARM_LEFT, 14), new Weight(Limb.ARM_RIGHT, 14),
            new Weight(Limb.LEG_LEFT, 12), new Weight(Limb.LEG_RIGHT, 12),
            new Weight(Limb.HEAD, 3));

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!Config.LIMB_ENABLED.get() || !PlayerProtection.canModHurt(player)) {
            return;
        }
        float damage = event.getNewDamage();
        if (damage <= 0.0F) {
            return;
        }
        DamageSource source = event.getSource();
        if (isIgnored(source)) {
            return;
        }

        LimbData data = LimbData.get(player);
        applyDamage(player, data, source, damage, player.getRandom());
    }

    /**
     * Классифицирует источник, выбирает части и применяет урон с переливом.
     * Публично для команды {@code /outbreak limbs hurt} (прямой вызов без события)
     * и тестов.
     */
    public static void applyDamage(ServerPlayer player, LimbData data, DamageSource source,
            float damage, net.minecraft.util.RandomSource random) {
        List<Weight> weights;
        if (source.is(DamageTypes.FALL)) {
            weights = null; // падение обрабатывается отдельно (S44.3)
        } else if (source.getEntity() != null) {
            weights = directionalWeights(player, source.getEntity(), source);
        } else if (source.getDirectEntity() != null) {
            weights = directionalWeights(player, source.getDirectEntity(), source);
        } else {
            weights = SCATTERED;
        }

        float transferred = damage * Config.LIMB_TRANSFER_FACTOR.get().floatValue();
        if (source.is(DamageTypes.FALL)) {
            // Падение по ногам: урон < fallMinDamage не повреждает части вовсе
            double min = Config.LIMB_FALL_MIN_DAMAGE.get();
            if (damage < min) {
                debug(player, "fall below threshold, no limb damage");
                return;
            }
            boolean severe = damage >= min * 2.0;
            if (severe) {
                int left = data.damage(Limb.LEG_LEFT, transferred / 2.0F);
                int right = data.damage(Limb.LEG_RIGHT, transferred / 2.0F);
                debug(player, "fall severe: legs " + left + "/" + right);
            } else {
                Limb leg = random.nextBoolean() ? Limb.LEG_LEFT : Limb.LEG_RIGHT;
                int applied = data.damage(leg, transferred);
                debug(player, "fall: " + leg.serialName() + " " + applied);
            }
        } else {
            Limb limb = pick(weights, random);
            applyToLimb(player, data, limb, transferred);
        }
        afterDamage(player, data);
    }

    /** Урон в одну часть с переливом сломанной части в торс (голова не переливается — там смерть). */
    private static void applyToLimb(ServerPlayer player, LimbData data, Limb limb, float amount) {
        int applied = data.damage(limb, amount);
        if (applied <= 0 && data.isBroken(limb) && limb != Limb.HEAD) {
            // Сломанная часть приняла удар за тело (д6): остаток в торс
            int overflow = data.damage(Limb.TORSO, amount);
            debug(player, "overflow " + limb.serialName() + " -> torso " + overflow);
        } else {
            debug(player, limb.serialName() + " " + applied);
        }
    }

    /**
     * После урона: смерть от сломанной головы и предупреждение о тяжёлом
     * ранении головы (PLAN 2.6). Вызывается и из команды {@code limbs hurt}.
     */
    public static void afterDamage(ServerPlayer player, LimbData data) {
        // Смерть от головы — сразу в момент обнуления
        if (data.isBroken(Limb.HEAD) && Config.LIMB_HEAD_BREAK_FATAL.get() && !player.isDeadOrDying()) {
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Limb death: head trauma for {}",
                        player.getName().getString());
            }
            showHeadTraumaTitle(player);
            player.hurt(player.serverLevel().damageSources().source(HEAD_TRAUMA), Float.MAX_VALUE);
            return;
        }
        // Предупреждение при тяжёлом ранении головы — однократно
        if (Config.LIMB_HEAD_BREAK_FATAL.get() && data.isCriticallyInjured(Limb.HEAD) && !data.isHeadWarned()) {
            data.setHeadWarned(true);
            player.sendSystemMessage(Component.translatable("outbreak.limb.head_warning"));
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.6F, 0.7F);
        }
    }

    /** Титр «Черепно-мозговая травма» — умершему и всем в радиусе 64 (д27, по образцу WaveStartAnnouncer). */
    private static void showHeadTraumaTitle(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Component title = Component.translatable("outbreak.limb.head_trauma.title");
        Component subtitle = Component.translatable("outbreak.limb.head_trauma.subtitle", player.getName());
        for (ServerPlayer viewer : level.players()) {
            if (viewer == player || viewer.distanceToSqr(player) <= TITLE_RADIUS * TITLE_RADIUS) {
                viewer.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 70, 20));
                viewer.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(subtitle));
                viewer.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(title));
            }
        }
    }

    /** Веса по направлению атакующего относительно взгляда игрока. */
    private static List<Weight> directionalWeights(ServerPlayer player, Entity attacker, DamageSource source) {
        // Крипероподобные (origin 3) и паукообразные (4, 10) заражённые бьют снизу:
        // ноги ×2, руки ×0.5 (д5, PLAN 2.2)
        double legMultiplier = 1.0;
        double armMultiplier = 1.0;
        if (attacker instanceof InfectedZombie zombie) {
            int origin = zombie.getOrigin();
            if (origin == MobOrigins.CREEPER || origin == MobOrigins.SPIDER
                    || origin == MobOrigins.CAVE_SPIDER) {
                legMultiplier = 2.0;
                armMultiplier = 0.5;
            }
        }
        List<Weight> base = weightsForAngle(horizontalAngleTo(player, attacker));
        if (legMultiplier == 1.0 && armMultiplier == 1.0) {
            return base;
        }
        java.util.ArrayList<Weight> scaled = new java.util.ArrayList<>(base.size());
        for (Weight w : base) {
            double m = w.limb() == Limb.LEG_LEFT || w.limb() == Limb.LEG_RIGHT ? legMultiplier : armMultiplier;
            scaled.add(new Weight(w.limb(), Math.max(1, (int) Math.round(w.weight() * m))));
        }
        return scaled;
    }

    /** Классификация по горизонтальному углу (−180..180; отрицательный — слева). */
    static List<Weight> weightsForAngle(double angle) {
        double abs = Math.abs(angle);
        if (abs <= 60.0) {
            return FRONT;
        }
        if (abs > 120.0) {
            return BACK;
        }
        return angle < 0 ? LEFT : RIGHT;
    }

    /**
     * Горизонтальный угол от взгляда игрока к атакующему, градусы
     * (−180..180; отрицательный — слева).
     */
    private static double horizontalAngleTo(ServerPlayer player, Entity attacker) {
        double dx = attacker.getX() - player.getX();
        double dz = attacker.getZ() - player.getZ();
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        return normalizeAngle(targetYaw - player.getYRot());
    }

    /** Нормализация угла в диапазон −180..180. Публично для тестов. */
    static double normalizeAngle(double delta) {
        while (delta > 180.0) {
            delta -= 360.0;
        }
        while (delta < -180.0) {
            delta += 360.0;
        }
        return delta;
    }

    /** Выбор части по весам. Публично для тестов и команды. */
    public static Limb pick(List<Weight> weights, net.minecraft.util.RandomSource random) {
        int total = 0;
        for (Weight w : weights) {
            total += w.weight();
        }
        int roll = random.nextInt(total);
        for (Weight w : weights) {
            roll -= w.weight();
            if (roll < 0) {
                return w.limb();
            }
        }
        return weights.get(weights.size() - 1).limb();
    }

    /** Голод и /kill (самоповреждение без источника) части не повреждают (д13). */
    static boolean isIgnored(DamageSource source) {
        return source.is(DamageTypes.STARVE) || source.is(DamageTypes.GENERIC_KILL);
    }

    private static void debug(ServerPlayer player, String message) {
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Limb damage: {} — {}", player.getName().getString(), message);
        }
    }
}
