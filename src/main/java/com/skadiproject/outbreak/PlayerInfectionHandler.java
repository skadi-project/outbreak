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

    /**
     * S27.2: игроки, которым уже выведено сообщение о защите режимом.
     * Ключ — UUID; очищается при снятии заражения, чтобы сообщение не
     * повторялось каждый тик и не спамило журнал.
     */
    private static final java.util.Set<java.util.UUID> PROTECTED_NOTIFIED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static boolean lastStageProtected(ServerPlayer player) {
        return !PROTECTED_NOTIFIED.add(player.getUUID());
    }

    /** Сброс уведомлений (выход из игры, снятие заражения, тесты). */
    public static void clearProtectedNotices() {
        PROTECTED_NOTIFIED.clear();
    }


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
        // S6.5: Матка заражает чаще — множитель шанса от её удара
        InfectedZombie attacker = (InfectedZombie) source.getEntity();
        if (attacker.getVariantId().equals("queen")) {
            chance = Math.min(100.0, chance * VariantAbilities.queenInfectionMultiplier());
        }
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
            data.setStageTicksLeft(Config.INFECTION_STAGE_SECONDS.get() * 20);
            InfectionSyncPacket.sendStage(player, 1);
        }
    }

    /**
     * Длительность одной стадии в тиках реального серверного времени.
     */
    public static int stageDurationTicks() {
        return Config.INFECTION_STAGE_SECONDS.get() * 20;
    }

    /**
     * S5.6: сырое заражённое мясо при употреблении даёт шанс заражения
     * (PLAN.md раздел 8). Бросок по завершении поедания; уже заражённого
     * не заражает повторно. Обработчик на Finish — эффект после съедания.
     */
    @SubscribeEvent
    public static void onEatInfectedMeat(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity().level().isClientSide()
                || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!event.getItem().is(Outbreak.INFECTED_MEAT.get())) {
            return;
        }
        InfectionData data = InfectionData.get(player);
        if (data.isInfected()) {
            return;
        }
        double chance = Config.INFECTED_MEAT_INFECTION_CHANCE.get();
        if (player.getRandom().nextDouble() * 100.0 < chance) {
            data.setStage(1);
            data.setStageTicksLeft(stageDurationTicks());
            InfectionSyncPacket.sendStage(player, 1);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Infected meat eaten: {} got infected (chance {}%)",
                        player.getName().getString(), chance);
            }
        } else if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Infected meat eaten: {} resisted (chance {}%)",
                    player.getName().getString(), chance);
        }
    }

    /**
     * S4.7: продвижение счётчика Нижнего мира на decrementTicks реального
     * времени. В Нижнем мире счётчик растёт, в Верхнем — убывает (1:1).
     * Возвращает true, когда порог накоплен и нужно начать заражение
     * (игрок ещё не заражён).
     */
    public static boolean advanceNether(InfectionData data, boolean inNether, int decrementTicks, int thresholdTicks) {
        if (inNether) {
            data.addNetherTicks(decrementTicks);
        } else {
            data.decayNetherTicks(decrementTicks);
        }
        return !data.isInfected() && thresholdTicks > 0 && data.getNetherTicks() >= thresholdTicks;
    }

    /**
     * S4.4: продвигает заражение на decrementTicks реального времени.
     * Возвращает true, когда кончилась 3-я стадия — игрок умирает.
     */
    public static boolean advanceStage(InfectionData data, int decrementTicks, int stageDurationTicks) {
        int left = data.getStageTicksLeft() - decrementTicks;
        if (left > 0) {
            data.setStageTicksLeft(left);
            return false;
        }
        if (data.getStage() < InfectionData.MAX_STAGE) {
            data.setStage(data.getStage() + 1);
            data.setStageTicksLeft(stageDurationTicks);
            return false;
        }
        // Кончилась 3-я стадия
        return true;
    }

    /**
     * S4.4: тикер стадий — раз в 20 тиков (1 реальная секунда) двигает
     * таймер заражения у всех игроков. По окончании 3-й стадии игрок умирает
     * (превращение в зомби подключается в S4.5).
     */
    @SubscribeEvent
    public static void onServerTickPost(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            // Мёртвый игрок (экран смерти) не тикает ни счётчик Нижнего мира,
            // ни таймер стадий
            if (!player.isAlive() || player.isDeadOrDying()) {
                continue;
            }
            InfectionData data = InfectionData.get(player);

            // S63.1: таймер Nether exposure до первого заражения — клиент
            // раз в секунду видит актуальный счётчик Нижнего мира
            // (HUD обновляет «Nether exposure: Ns»).
            if (player.level().dimension() == net.minecraft.world.level.Level.NETHER
                    && !data.isInfected()) {
                InfectionSyncPacket.sendCurrent(player);
            }
            // S63.1: таймер стадии (до следующего перехода) на клиенте должен
            // обновляться каждую секунду, пока заражение идёт, а не только
            // при смене стадии — иначе отсчёт на HUD «замирает».
            if (data.isInfected()) {
                InfectionSyncPacket.sendCurrent(player);
            }

            // S4.7: счётчик Нижнего мира — растёт там, убывает в Верхнем (1:1).
            // Порог (по умолчанию 20 накопленных минут) — заражение 1-й стадии.
            boolean netherTrigger = advanceNether(data,
                    player.level().dimension() == net.minecraft.world.level.Level.NETHER,
                    20, Config.NETHER_INFECTION_THRESHOLD_MINUTES.get() * 60 * 20);
            if (netherTrigger) {
                data.setStage(1);
                data.setStageTicksLeft(stageDurationTicks());
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "§5Заражение: стадия 1 §7(Нижний мир)"));
                InfectionSyncPacket.sendStage(player, 1);
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.info("[Outbreak] Nether exposure threshold reached: player={} infected (stage 1)",
                            player.getName().getString());
                }
            }

            if (!data.isInfected()) {
                continue;
            }
            StageEnd end = resolveStageEnd(data, PlayerProtection.canModHurt(player));
            if (end == StageEnd.PROTECTED) {
                if (!lastStageProtected(player)) {
                    PlayerProtection.sendProtectedMessage(player);
                    if (Config.DEBUG.get()) {
                        Outbreak.LOGGER.info("[Outbreak] Infection death prevented for {} (game mode)",
                                player.getName().getString());
                    }
                }
                continue;
            }
            if (end == StageEnd.DIED) {
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.info("[Outbreak] Infection stage 3 ended: player={} dies",
                            player.getName().getString());
                }
                player.hurt(PlayerProtection.infectionSource(player.level()), Float.MAX_VALUE);
            } else if (data.getStageTicksLeft() == stageDurationTicks()) {
                // Таймер только что перезапущен — стадия сменилась
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "§cЗаражение: стадия " + data.getStage()));
                InfectionSyncPacket.sendStage(player, data.getStage());
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.info("[Outbreak] Infection stage advanced to {} for {}",
                            data.getStage(), player.getName().getString());
                }
            }
        }
    }

    /**
     * S27.2: один шаг стадий. Возвращает исход шага, не зависящий от
     * {@code ServerPlayer}: так же, как {@link #advanceStage}, чистый для тестов.
     *
     * <p>Последняя стадия разбирается отдельно от {@link #advanceStage}:
     * если игрок защищён режимом ({@code canHurt == false}), состояние не
     * теряется ({@code PLAN.md} 2.3). Таймер прижимается к нулю, стадия
     * остаётся третьей. При смене режима на Выживание заражение продолжается
     * с этой точки и убивает.
     */
    public static StageEnd resolveStageEnd(InfectionData data, boolean canHurt) {
        // Последняя стадия уже пройдена и игрок защищён: ничего не делаем,
        // не трогая данные (иначе world save помечался бы каждый тик)
        if (!canHurt && data.getStage() >= InfectionData.MAX_STAGE && data.getStageTicksLeft() <= 0) {
            return StageEnd.PROTECTED;
        }
        boolean fatal = advanceStage(data, 20, stageDurationTicks());
        if (!fatal) {
            return StageEnd.NONE;
        }
        if (!canHurt) {
            data.setStage(InfectionData.MAX_STAGE);
            data.setStageTicksLeft(0);
            return StageEnd.PROTECTED;
        }
        return StageEnd.DIED;
    }

    /** Исход шага стадий заражения. */
    public enum StageEnd {
        /** Стадия продолжается или сменилась. */
        NONE,
        /** Кончилась третья стадия, игрок должен умереть. */
        DIED,
        /** Третья стадия кончилась, но режим игры защищает игрока. */
        PROTECTED
    }

    /**
     * S4.5: смерть от заражения (кончилась 3-я стадия). Вместо игрока
     * появляется InfectedZombie-двойник со скином и всеми предметами игрока
     * (PLAN.md раздел 6). Инвентарь игрока очищается, поэтому ваниль ничего
     * не выпадает — вещи несёт зомби.
     *
     * <p>S27.2: причина смерти определяется собственным типом урона
     * {@code outbreak:infection} (раньше — {@code generic_kill}).
     */
    @SubscribeEvent
    public static void onLivingDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // 1.4.0 (S44.5): сброс частей при любой смерти (limb.resetOnDeath,
        // PLAN 1.4.0 раздел 4.5) — до ветки заражения, возрождение здоровым
        if (Config.LIMB_ENABLED.get() && Config.LIMB_RESET_ON_DEATH.get()) {
            LimbData.get(player).restoreFull();
            // Правило 14: замедление обязано сняться при смерти, не «залипнуть»
            LimbEffectHandler.clearModifiers(player);
            // S47.1: HUD сбрасывается сразу (мёртвый игрок не тикается)
            LimbSyncPacket.sendIfChanged(player);
        }
        InfectionData data = InfectionData.get(player);
        if (!data.isInfected()) {
            return;
        }
        if (!PlayerProtection.isInfectionDamage(event.getSource())) {
            // Смерть от другой причины (моб, лава и т.д.): двойник не появляется,
            // но заражение обязано сброситься — игрок возрождается здоровым
            data.clearAll();
            InfectionSyncPacket.sendStage(player, 0);
            return;
        }

        ServerLevel level = player.serverLevel();
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(level);
        zombie.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        zombie.setPlayerOwner(player.getUUID(), player.getName().getString());
        zombie.takePlayerItems(player);

        // Двойник не должен сгорать на солнце до того, как его найдут
        // (правило волны применяем как обычному InfectedZombie)

        level.addFreshEntity(zombie);
        data.clearAll();
        // Клиент должен убрать симптомы (HUD, звуки, затемнение)
        InfectionSyncPacket.sendStage(player, 0);

        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Player {} died of infection: zombie double spawned at ({}, {}, {})",
                    player.getName().getString(), player.getX(), player.getY(), player.getZ());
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
