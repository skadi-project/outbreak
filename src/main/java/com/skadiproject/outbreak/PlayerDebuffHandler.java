package com.skadiproject.outbreak;

import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * S4.3: дебаффы от ударов InfectedZombie.
 *
 * <p>Каждый удар — бросок шанса дебаффа по таблице волн (PLAN.md раздел 7):
 * 5% на волне 1, линейно до 50% на волне 9, 60% в Безумии. Набор эффектов
 * растёт с волнами:
 * <ul>
 *   <li>1–2: Слабость I, Замедление I;</li>
 *   <li>3–4: + Тошнота, Усталость;</li>
 *   <li>5–6: + Голод, Слепота;</li>
 *   <li>7–9: те же с уровнем II + Иссушение (Wither, «кровотечение»);</li>
 *   <li>Безумие: все эффекты с уровнем III.</li>
 * </ul>
 *
 * <p>Эффекты постоянные (бесконечная длительность, снимаются лечением),
 * кроме Слепоты и Тошноты — они ограничены по времени (конфиг).
 * Одновременно не больше maxDebuffs (конфиг); повторный удар тем же
 * эффектом повышает его уровень.
 *
 * <p>Активные дебаффы дублируются в {@link InfectionData}, чтобы лечение
 * (бинт/таблетки/аптечка, S5) знало, что снимать.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class PlayerDebuffHandler {

    private static final Holder<MobEffect> WEAKNESS = MobEffects.WEAKNESS;
    private static final Holder<MobEffect> SLOWNESS = MobEffects.MOVEMENT_SLOWDOWN;
    private static final Holder<MobEffect> NAUSEA = MobEffects.CONFUSION;
    private static final Holder<MobEffect> FATIGUE = MobEffects.DIG_SLOWDOWN;
    private static final Holder<MobEffect> HUNGER = MobEffects.HUNGER;
    private static final Holder<MobEffect> BLINDNESS = MobEffects.BLINDNESS;
    private static final Holder<MobEffect> WITHER = MobEffects.WITHER;

    /** Пул эффектов для волн 1–2. */
    private static final List<Holder<MobEffect>> POOL_BASE = List.of(WEAKNESS, SLOWNESS);
    /** Пул эффектов для волн 3–4. */
    private static final List<Holder<MobEffect>> POOL_MID = List.of(WEAKNESS, SLOWNESS, NAUSEA, FATIGUE);
    /** Пул эффектов для волн 5–6. */
    private static final List<Holder<MobEffect>> POOL_HIGH = List.of(WEAKNESS, SLOWNESS, NAUSEA, FATIGUE, HUNGER, BLINDNESS);
    /** Пул эффектов для волн 7–9 и Безумия (добавляется «кровотечение»). */
    private static final List<Holder<MobEffect>> POOL_FULL = List.of(WEAKNESS, SLOWNESS, NAUSEA, FATIGUE, HUNGER, BLINDNESS, WITHER);

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof InfectedZombie)) {
            return;
        }
        if (event.getNewDamage() <= 0.0F) {
            return;
        }

        ServerLevel level = player.serverLevel();
        WaveState waveState = WaveState.get(level);
        int wave = waveState.getWave();
        boolean madness = waveState.isMadness() || Config.FORCED_MADNESS.get();

        double chance = debuffChance(wave, madness);
        double roll = player.getRandom().nextDouble() * 100.0;
        boolean apply = roll < chance;

        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Debuff roll: player={}, wave={}, madness={}, chance={}%, roll={} -> {}",
                    player.getName().getString(), wave, madness, String.format("%.1f", chance),
                    String.format("%.1f", roll), apply ? "APPLY" : "no debuff");
        }
        if (!apply) {
            return;
        }

        InfectionData data = InfectionData.get(player);
        InfectionData.DebuffEntry entry = pickDebuff(wave, madness, player.getRandom(), data);
        if (entry == null) {
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Debuff skipped: max concurrent debuffs reached ({})",
                        Config.MAX_DEBUFFS.get());
            }
            return;
        }
        applyDebuff(player, data, entry);
    }

    /**
     * Шанс дебаффа при ударе, проценты: линейно от волны 1 к волне 9,
     * дальше не растёт; в Безумии — своё значение (таблица 0.3: debuff.hitChance).
     */
    public static double debuffChance(int wave, boolean madness) {
        double base;
        if (madness) {
            base = Config.DEBUFF_HIT_CHANCE_MADNESS.get();
        } else {
            double wave1 = Config.DEBUFF_HIT_CHANCE_WAVE1.get();
            double wave9 = Config.DEBUFF_HIT_CHANCE_WAVE9.get();
            if (wave <= 1) {
                base = wave1;
            } else {
                double t = Math.min(wave, 9);
                base = wave1 + (wave9 - wave1) * (t - 1.0) / 8.0;
            }
        }
        // S70.1: шанс наложения ниже 1.4.2 — множитель из конфига (debuffApplyChance).
        return Math.min(100.0, base * Config.DEBUFF_APPLY_CHANCE.get());
    }

    /**
     * Выбирает эффект и уровень по волне (таблица раздела 7).
     * Возвращает null, если достигнут максимум одновременных дебаффов
     * и эффект нельзя повысить.
     */
    public static InfectionData.DebuffEntry pickDebuff(int wave, boolean madness, net.minecraft.util.RandomSource random, InfectionData data) {
        List<Holder<MobEffect>> pool;
        if (madness) {
            pool = POOL_FULL;
        } else if (wave <= 2) {
            pool = POOL_BASE;
        } else if (wave <= 4) {
            pool = POOL_MID;
        } else if (wave <= 6) {
            pool = POOL_HIGH;
        } else {
            pool = POOL_FULL;
        }

        Holder<MobEffect> effect = pool.get(random.nextInt(pool.size()));
        String id = BuiltInRegistries.MOB_EFFECT.getKey(effect.value()).toString();
        boolean alreadyApplied = data.getDebuffs().stream().anyMatch(d -> d.effectId().equals(id));

        int maxDebuffs = Config.MAX_DEBUFFS.get();
        if (alreadyApplied) {
            // Повторное наложение повышает уровень существующего (в пределах
            // максимума для этой волны), слот «максимума» не тратится
            int current = data.getDebuffs().stream()
                    .filter(d -> d.effectId().equals(id))
                    .findFirst().map(InfectionData.DebuffEntry::amplifier).orElse(0);
            return new InfectionData.DebuffEntry(id, Math.min(current + 1, amplifierFor(wave, madness)), durationFor(effect));
        }
        if (data.getDebuffs().size() >= maxDebuffs) {
            return null;
        }
        return new InfectionData.DebuffEntry(id, amplifierFor(wave, madness), durationFor(effect));
    }

    /** Уровень эффекта: волны 1–6 — I, 7–9 — II, Безумие — III. */
    private static int amplifierFor(int wave, boolean madness) {
        if (madness) {
            return 2;
        }
        if (wave >= 7) {
            return 1;
        }
        return 0;
    }

    /** Слепота и Тошнота ограничены по времени, остальные — постоянные (до
     * лечения). S70.1: НИ ОДИН боевой дебафф не бесконечен — потолок
     * {@code debuffMaxSeconds} (по умолчанию 60 с) применяется к любому
     * источнику, включая ранее «постоянные» (WITHER/Слабость/Замедление…). */
    private static int durationFor(Holder<MobEffect> effect) {
        int maxTicks = Math.max(1, Config.DEBUFF_MAX_SECONDS.get() * 20);
        int base;
        if (effect == BLINDNESS) {
            base = Config.DEBUFF_BLINDNESS_SECONDS.get() * 20;
        } else if (effect == NAUSEA) {
            base = Config.DEBUFF_NAUSEA_SECONDS.get() * 20;
        } else {
            base = maxTicks;
        }
        return Math.min(base, maxTicks);
    }

    /** Накладывает эффект и запоминает его в данных игрока. */
    static void applyDebuff(Player player, InfectionData data, InfectionData.DebuffEntry entry) {
        ResourceLocation id = ResourceLocation.tryParse(entry.effectId());
        MobEffect effect = id == null ? null : BuiltInRegistries.MOB_EFFECT.get(id);
        if (effect == null) {
            if (WarnOnce.first("bad-debuff-id:" + entry.effectId())) {
                Outbreak.LOGGER.warn("[Outbreak] Unknown/invalid debuff effect id: {}", entry.effectId());
            }
            return;
        }
        // S27.2: «кровотечение» (WITHER) может добить до нуля. В Творческом и
        // Наблюдателе его не накладываем (PLAN.md 2.1, 2.3): остальные
        // дебаффы — симптомы и остаются.
        if (!PlayerProtection.canModHurt(player) && HealthHazard.isFatalDebuff(effect)) {
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Fatal debuff {} skipped for {} (game mode protects)",
                        entry.effectId(), player.getName().getString());
            }
            return;
        }
        // S70.1: потолок длительности и для «постоянных» записей из старых сохранений
        // (PERMANENT/-1) и для любого источника — эффект конечен по debuffMaxSeconds.
        int maxTicks = Math.max(1, Config.DEBUFF_MAX_SECONDS.get() * 20);
        int duration = entry.isPermanent() ? maxTicks : Math.min(entry.durationTicks(), maxTicks);
        var holder = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
        var instance = new MobEffectInstance(holder, duration, entry.amplifier());
        var active = player.getEffect(holder);
        if (active != null) {
            data.getDebuffs().stream().filter(previous -> previous.effectId().equals(entry.effectId()))
                    .findFirst().ifPresent(previous -> WaveDebuffEffects.tagLegacy(active, previous));
        }
        WaveDebuffEffects.mark(instance);
        player.addEffect(instance);
        data.addDebuff(new InfectionData.DebuffEntry(entry.effectId(), entry.amplifier(), entry.durationTicks(), true));

        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Debuff applied: {} x{} ({} ticks) to {}",
                    entry.effectId(), entry.amplifier() + 1, entry.durationTicks(),
                    player.getName().getString());
        }
    }
}
