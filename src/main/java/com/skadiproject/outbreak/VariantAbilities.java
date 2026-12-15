package com.skadiproject.outbreak;

import java.util.HashMap;
import java.util.Map;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;

/**
 * Особенности видов зомби (S6.3–S6.5): Тяжеловес отбрасывает игрока,
 * Плевун плюётся ядом, Крикун зовёт зомби, Подрывник взрывается при
 * смерти, Призрак невидим ночью, Броненосец держит стрелы, Токсик
 * оставляет облако отравы, Мутант регенерирует, Матка плодит детёнышей.
 * Землекоп (ломка ×3) и Прораб (стройка) подключаются к ломке блоков в S7;
 * Скалолаз и Следопыт — к ИИ в S7.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = Outbreak.MODID)
public final class VariantAbilities {

    /** Дальность плюшка Плевуна (PLAN.md: «на 10 блоков»). */
    private static final double SPIT_RANGE = 10.0;

    /**
     * Событие урона: Броненосец сокращает урон от снарядов (S6.5).
     */
    @net.neoforged.bus.api.SubscribeEvent
    public static void onIncomingDamage(
            net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof InfectedZombie zombie && !zombie.level().isClientSide()) {
            float reduced = armadilloProjectileDamage(zombie, event.getSource(), event.getAmount());
            if (reduced != event.getAmount()) {
                event.setAmount(reduced);
            }
        }
    }
    /** Радиус зова Крикуна (PLAN.md: «в радиусе 40 блоков»). */
    private static final double SCREAM_RADIUS = 40.0;
    /** Радиус, в котором Крикун замечает игрока (обычная дистанция зрения). */
    private static final double SCREAM_NOTICE_RADIUS = 16.0;
    /** Пауза между плюшками/зовом (не каждый тик). */
    private static final int COOLDOWN_TICKS = 60;

    private static final Map<String, Long> LAST_ACTION = new HashMap<>();

    private VariantAbilities() {
    }

    /**
     * Подрывник: взрыв при смерти, рушит блоки (S6.4, PLAN.md 5.2).
     * Мощность — как у крипера без заряда.
     */
    public static void onBomberDeath(InfectedZombie zombie, DamageSource source) {
        if (!"bomber".equals(zombie.getVariantId()) || zombie.level().isClientSide()
                || !(zombie.level() instanceof ServerLevel level)) {
            return;
        }
        float power = Config.BOMBER_EXPLOSION_POWER.get().floatValue();
        var damageSource = level.damageSources().explosion(zombie, zombie);
        level.explode(zombie, damageSource, null,
                zombie.getX(), zombie.getY(), zombie.getZ(), power, false,
                Level.ExplosionInteraction.MOB);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Bomber {} exploded on death at ({}, {}, {})",
                    zombie.getId(), zombie.getX(), zombie.getY(), zombie.getZ());
        }
    }

    /**
     * Призрак: почти невидим ночью (S6.4, PLAN.md 5.2). Ночью даёт эффект
     * невидимости — видимы только лёгкие очертания. Днём эффект снимается.
     */
    public static void onPhantomTick(InfectedZombie zombie) {
        if (!"phantom".equals(zombie.getVariantId()) || zombie.level().isClientSide()
                || !(zombie.level() instanceof ServerLevel level)) {
            return;
        }
        var invisibility = MobEffects.INVISIBILITY;
        // Время суток напрямую: кэш skyDarken (isDay()) обновляется только
        // в тике мира и в тестах отстаёт от setDayTime
        long dayTime = level.getDayTime() % 24000;
        boolean night = dayTime >= 13000 || dayTime < 1000;
        if (night && !zombie.hasEffect(invisibility)) {
            zombie.addEffect(new MobEffectInstance(invisibility, MobEffectInstance.INFINITE_DURATION,
                    0, false, false));
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Phantom {} turned invisible (night)", zombie.getId());
            }
        } else if (!night && zombie.hasEffect(invisibility)) {
            zombie.removeEffect(invisibility);
        }
    }

    /**
     * Броненосец (S6.5, PLAN.md 5.2): броня и щит, устойчив к стрелам.
     * Броня и стойкость — атрибутами; урон от снарядов режется в событии
     * урона (отдельного атрибута сопротивления снарядам в 1.21.1 нет).
     */
    public static void applyArmadilloAttributes(InfectedZombie zombie) {
        var armor = zombie.getAttribute(Attributes.ARMOR);
        var toughness = zombie.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (armor != null) {
            armor.setBaseValue(Config.ARMADILLO_ARMOR.get());
        }
        if (toughness != null) {
            toughness.setBaseValue(Config.ARMADILLO_TOUGHNESS.get());
        }
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.debug("[Outbreak] Armadillo {}: armor={}, toughness={}",
                    zombie.getId(), Config.ARMADILLO_ARMOR.get(), Config.ARMADILLO_TOUGHNESS.get());
        }
    }

    /**
     * Броненосец: урон от снарядов сокращается на
     * armadilloProjectileResistance процентов.
     *
     * @return сокращённый урон
     */
    public static float armadilloProjectileDamage(InfectedZombie zombie, DamageSource source, float amount) {
        if (!"armadillo".equals(zombie.getVariantId())) {
            return amount;
        }
        if (!(source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile)) {
            return amount;
        }
        float factor = (float) (100.0 - Config.ARMADILLO_PROJECTILE_RESISTANCE.get()) / 100.0F;
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.debug("[Outbreak] Armadillo {} resisted projectile: {} -> {}",
                    zombie.getId(), amount, amount * factor);
        }
        return amount * factor;
    }

    /**
     * Токсик (S6.5, PLAN.md 5.2): облако отравы при смерти.
     */
    public static void onToxicDeath(InfectedZombie zombie) {
        if (!"toxic".equals(zombie.getVariantId()) || zombie.level().isClientSide()
                || !(zombie.level() instanceof ServerLevel level)) {
            return;
        }
        var poison = MobEffects.POISON;
        var cloud = new AreaEffectCloud(level, zombie.getX(), zombie.getY(), zombie.getZ());
        cloud.setRadius(Config.TOXIC_CLOUD_RADIUS.get().floatValue());
        cloud.setDuration(Config.TOXIC_CLOUD_DURATION_TICKS.get());
        cloud.setWaitTime(0);
        cloud.setRadiusPerTick(-cloud.getRadius() / cloud.getDuration());
        cloud.addEffect(new MobEffectInstance(poison, 100, 0));
        level.addFreshEntity(cloud);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Toxic {} left a poison cloud at ({}, {}, {})",
                    zombie.getId(), zombie.getX(), zombie.getY(), zombie.getZ());
        }
    }

    /**
     * Мутант (S6.5, PLAN.md 5.2): регенерация и сильный урон. Урон — из
     * JSON (attackDamage), здесь только тик регенерации.
     */
    public static void onMutantTick(InfectedZombie zombie) {
        if (!"mutant".equals(zombie.getVariantId()) || zombie.level().isClientSide()) {
            return;
        }
        // Регенерация раз в секунду на 1 HP
        if (zombie.tickCount % 20 == 0 && zombie.getHealth() < zombie.getMaxHealth()) {
            zombie.heal(Config.MUTANT_REGEN_HP.get().floatValue());
        }
    }

    /**
     * Матка (S6.5, PLAN.md 5.2): повышенный шанс заражения и рождение
     * мелких зомби.
     *
     * @return множитель шанса заражения от её удара
     */
    public static double queenInfectionMultiplier() {
        return Config.QUEEN_INFECTION_MULTIPLIER.get();
    }

    /**
     * Матка рождает мелкого (детёныша) зомби с паузой и лимитом численности:
     * без лимита матка при живой цели рождает бесконечно (проверка S6, шаг 10).
     */
    public static void onQueenTick(InfectedZombie queen) {
        if (!"queen".equals(queen.getVariantId()) || queen.level().isClientSide()
                || !(queen.level() instanceof ServerLevel level)) {
            return;
        }
        // Детёныши матки не размножаются: в противном случае цепочка
        // «матка -> детёныш-матка -> ...» растёт экспоненциально и за минуты
        // затапливает мир (неоднократно воспроизведено в GameTest: 78k рождений
        // за прогон). Детёныш — просто мелкий зомби; повзрослев, он получает
        // рождения на общих основаниях.
        if (queen.isBaby()) {
            return;
        }
        // Рождение только при наличии цели (боевое поведение, не туча)
        if (queen.getTarget() == null) {
            return;
        }
        if (!cooldownReady(queen, Config.QUEEN_SPAWN_INTERVAL_TICKS.get())
                || ZombieDensityController.ordinaryTargetReached(level)
                || ZombieCapHandler.capExceeded(level, queen)) {
            return;
        }
        // Лимит рождений за жизнь матки (счётчик в persistent data, переживает
        // перезапуск) — детёныши остаются в мире навсегда, без лимита их
        // становится неограниченно много
        var data = queen.getPersistentData();
        String key = "outbreak_queen_babies";
        int spawned = data.getInt(key);
        if (spawned >= Config.QUEEN_MAX_BABIES.get()) {
            return;
        }
        var baby = new InfectedZombie(level);
        baby.setBaby(true);
        baby.setVariantId(queen.getVariantId());
        baby.setPos(queen.getX(), queen.getY(), queen.getZ());
        baby.setTarget(queen.getTarget());
        if (!level.addFreshEntity(baby)) {
            return;
        }
        data.putInt(key, spawned + 1);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Queen {} spawned baby {}/{}",
                    queen.getId(), spawned + 1, Config.QUEEN_MAX_BABIES.get());
        }
    }

    /**
     * Вызывается из тикера зомби: тиковые особенности вида по variantId.
     * Цель ищется поиском ближайшего игрока.
     */
    public static void onZombieTick(InfectedZombie zombie) {
        if (zombie.level().isClientSide() || !(zombie.level() instanceof ServerLevel)) {
            return;
        }
        String variantId = zombie.getVariantId();
        switch (variantId) {
            case "spitter" -> trySpit(zombie);
            case "screamer" -> tryScream(zombie);
            case "phantom" -> onPhantomTick(zombie);
            case "mutant" -> onMutantTick(zombie);
            case "queen" -> onQueenTick(zombie);
            default -> {
                // runner — только атрибуты; brute — отбрасывание при ударе;
                // digger/foreman — в S7; climber/tracker — ИИ в S7
            }
        }
    }

    /**
     * Плевун: ядовитый снаряд на 10 блоков при видимости цели.
     * Отдельный метод с целью — для прямого вызова из тестов.
     *
     * @return брошенный снаряд или null (нет цели/кулаудн)
     */
    public static ThrownPotion spit(InfectedZombie zombie, Player target) {
        // S69.1: при нейтральной голубой луне плевок (и любой бросок зелья по
        // игроку) не происходит вовсе — не только урон отменяется. Цель не-игрок
        // (житель/голем) и спровоцированный зомби не затрагиваются.
        if (target instanceof net.minecraft.world.entity.player.Player
                && zombie.level() instanceof net.minecraft.server.level.ServerLevel sl
                && BlueMoonHandler.isBlueMoon(sl)
                && !zombie.getPersistentData().getBoolean(BlueMoonHandler.PROVOKED_KEY)) {
            return null;
        }
        if (target == null || zombie.distanceToSqr(target) > SPIT_RANGE * SPIT_RANGE
                || !zombie.hasLineOfSight(target)) {
            return null;
        }
        if (!cooldownReady(zombie)) {
            return null;
        }
        ServerLevel level = (ServerLevel) zombie.level();
        ThrownPotion potion = new ThrownPotion(level, zombie);
        potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON));
        double dx = target.getX() - zombie.getX();
        double dy = target.getY(0.5) - zombie.getEyeY();
        double dz = target.getZ() - zombie.getZ();
        potion.shoot(dx, dy + 0.2, dz, 1.0F, 4.0F);
        level.addFreshEntity(potion);
        // S14.4: поза плевка (челюсть и мешок)
        zombie.setAbilityState(AbilityState.SPIT);
        zombie.playSound(SoundEvents.WITCH_THROW, 1.0F, 1.0F);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.debug("[Outbreak] Spitter {} threw poison at {}",
                    zombie.getId(), target.getName().getString());
        }
        return potion;
    }

    /**
     * Крикун: зовёт всех бесцельных зомби в радиусе 40 — они получают
     * игрока целью. Отдельный метод с целью — для прямого вызова из тестов.
     *
     * @return число привлечённых зомби
     */
    public static int scream(InfectedZombie zombie, Player target) {
        if (target == null) {
            return 0;
        }
        if (!cooldownReady(zombie)) {
            return 0;
        }
        // S14.4: поза крика (голова назад, пасть открыта)
        zombie.setAbilityState(AbilityState.SCREAM);
        int called = 0;
        for (var entity : zombie.level().getEntitiesOfClass(InfectedZombie.class,
                zombie.getBoundingBox().inflate(SCREAM_RADIUS))) {
            if (entity != zombie && entity.getTarget() == null) {
                entity.setTarget(target);
                called++;
            }
        }
        // S11.1: крик криуна — прямой пакет, громкость 64 (слышно издалека),
        // звук NOTE_BLOCK_IMITATE_ZOMBIE через Holder.Reference (надёжный путь)
        for (var p : zombie.level().players()) {
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) {
                OutbreakSounds.playForPlayer(OutbreakSounds.SCREAMER_SHOUT, sp,
                        SoundSource.HOSTILE, 64.0F, 0.7F);
            }
        }
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Screamer {} called {} zombies to {}",
                    zombie.getId(), called, target.getName().getString());
        }
        return called;
    }

    private static void trySpit(InfectedZombie zombie) {
        spit(zombie, zombie.level().getNearestPlayer(zombie, SPIT_RANGE));
    }

    private static void tryScream(InfectedZombie zombie) {
        Player noticed = zombie.level().getNearestPlayer(zombie, SCREAM_NOTICE_RADIUS);
        if (noticed != null) {
            scream(zombie, zombie.level().getNearestPlayer(zombie, SCREAM_RADIUS));
        }
    }

    /**
     * Тяжеловес отбрасывает игрока при ударе.
     */
    public static void onZombieAttack(InfectedZombie zombie, Player target) {
        if (!"brute".equals(zombie.getVariantId()) || zombie.level().isClientSide()) {
            return;
        }
        // Отбрасывание: горизонтальный импульс от зомби к игроку + вверх
        double dx = target.getX() - zombie.getX();
        double dz = target.getZ() - zombie.getZ();
        double dist = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
        double knock = Config.BRUTE_KNOCKBACK_STRENGTH.get();
        target.push(dx / dist * knock, Config.BRUTE_KNOCKBACK_UP.get(), dz / dist * knock);
        target.hurtMarked = true;
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.debug("[Outbreak] Brute {} knocked back {}",
                    zombie.getId(), target.getName().getString());
        }
    }

    /**
     * Индивидуальный кулдаун особенности по UUID зомби.
     */
    private static boolean cooldownReady(InfectedZombie zombie, int cooldownTicks) {
        long now = zombie.level().getGameTime();
        Long last = LAST_ACTION.get(zombie.getStringUUID());
        if (last != null && now - last < cooldownTicks) {
            return false;
        }
        LAST_ACTION.put(zombie.getStringUUID(), now);
        // Чистка: ключей не больше числа живых зомби с особенностями
        if (LAST_ACTION.size() > 1024) {
            LAST_ACTION.clear();
        }
        return true;
    }

    private static boolean cooldownReady(InfectedZombie zombie) {
        return cooldownReady(zombie, COOLDOWN_TICKS);
    }

    /** S28.2: сброс кулдаунов особенностей при старте и остановке сервера. */
    public static void resetForTests() {
        LAST_ACTION.clear();
    }
}
