package com.skadiproject.outbreak;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * S28.2: сброс статического состояния мода при старте и остановке сервера.
 *
 * <p>Все статические поля мода — это кэши, которые живут не дольше одного
 * сервера: «событие уже исполнено в эти сутки», «ночь уже объявлена»,
 * «сколько зомби в мире», индекс хранилищ, боссбары. Между разными
 * сохранениями ключи (сутки, ночи, UUID) совпадают, поэтому без сброса
 * состояние прошлого мира влияет на новый ({@code PLAN.md} 1.2.1, 3.1).
 *
 * <p>Сбрасывать раньше, чем в {@code ServerStartedEvent}, нельзя: обработчики
 * классов ещё могут не успеть инициализироваться. Останавливаемся на паре
 * «старт — стоп», как в {@code PLAN.md} 3.1.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class OutbreakStateReset {

    private OutbreakStateReset() {
    }

    /** Сброс на старте и на остановке сервера: оба раза одинаково. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        resetAll();
        var overworld = event.getServer().overworld();
        if (overworld != null) {
            BloodMoonHandler.resumeAnnouncements(overworld);
            BlueMoonHandler.resumeAnnouncements(overworld);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        resetAll();
    }

    /**
     * Сбрасывает все статические кэши, относящиеся к миру. Публичный —
     * чтобы тесты и будущие обработчики могли пользоваться одним списком.
     */
    public static void resetAll() {
        // Волны и события
        WaveEventSubscriber.resetForTests();
        HordeHandler.resetForTests();
        BloodMoonHandler.resetForTests();
        BlueMoonHandler.resetForTests();
        NightCrowdHandler.resetForTests();
        SupplyDropHandler.resetForTests();
        BossSpawnHandler.resetForTests();
        VillageRaidHandler.resetForTests();

        // Индексы и очереди
        StorageIndex.clear();
        RemoteVillageInfection.resetForTests();
        MobReplacementHandler.clearPendingForTests();
        PerformanceBudget.resetForTests();

        // Лимиты и особенности видов
        ZombieCapHandler.resetForTests();
        VariantAbilities.resetForTests();
        ZombieDensityController.resetForTests();

        // Прочие статические кэши мода
        TextureFallback.resetForTests();
        LimbSyncPacket.clearCacheForTests();
        PlayerInfectionHandler.clearProtectedNotices();

        Outbreak.LOGGER.debug("[Outbreak] Static world state reset");
    }
}
