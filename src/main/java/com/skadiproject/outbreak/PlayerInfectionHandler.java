package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import com.skadiproject.outbreak.entity.InfectedZombie;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * S4.2: заражение игрока при ударе InfectedZombie.
 *
 * <p>Каждый успешный удар заражённого зомби по незаражённому игроку — бросок
 * шанса по таблице волн (PLAN.md раздел 6, таблица 0.3): 3% на волне 1,
 * линейно до 20% на волне 9 (дальше не растёт), 30% в Безумии.
 * Успех — стадия 1 заражения ({@link InfectionData}).
 *
 * <p>При debug: true каждый бросок пишется в лог с результатом.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class PlayerInfectionHandler {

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

        InfectionData data = InfectionData.get(player);
        if (data.isInfected()) {
            return;
        }

        ServerLevel level = player.serverLevel();
        WaveState waveState = WaveState.get(level);
        int wave = waveState.getWave();
        boolean madness = waveState.isMadness() || Config.FORCED_MADNESS.get();

        double chance = infectionChance(wave, madness);
        double roll = player.getRandom().nextDouble() * 100.0;
        boolean infected = roll < chance;

        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Infection roll: player={}, wave={}, madness={}, chance={}%, roll={} -> {}",
                    player.getName().getString(), wave, madness, String.format("%.1f", chance),
                    String.format("%.1f", roll),
                    infected ? "INFECTED (stage 1)" : "resisted");
        }

        if (infected) {
            data.setStage(1);
            data.setStageTicksLeft(Config.INFECTION_STAGE_MINUTES.get() * 60 * 20);
        }
    }

    /**
     * Шанс заражения при ударе, проценты: линейно от волны 1 к волне 9,
     * дальше ограничен сверху значением волны 9; в Безумии — своё значение.
     */
    public static double infectionChance(int wave, boolean madness) {
        if (madness) {
            return Config.INFECTION_HIT_CHANCE_MADNESS.get();
        }
        double wave1 = Config.INFECTION_HIT_CHANCE_WAVE1.get();
        double wave9 = Config.INFECTION_HIT_CHANCE_WAVE9.get();
        if (wave <= 1) {
            return wave1;
        }
        double t = Math.min(wave, 9);
        return wave1 + (wave9 - wave1) * (t - 1.0) / 8.0;
    }
}
