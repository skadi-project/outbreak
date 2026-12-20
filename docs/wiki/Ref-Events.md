---
title: События NeoForge
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java, src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java, src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java, src/main/java/com/skadiproject/outbreak/LimbHUD.java]
updated: 2026-12-20
commit: 27d4674
---

# События NeoForge

Страница собрана из кода: все `@SubscribeEvent`-обработчики и `@EventBusSubscriber`-классы в `src/main/java/com/skadiproject/outbreak/`. Мод не публикует собственных NeoForge-событий; для событий волн используется внутренний интерфейс `WaveEventListener` (см. ниже).

## Серверная шина (NeoForge.EVENT_BUS)

| Событие | Класс-обработчик | Что делает |
|---|---|---|
| `ServerTickEvent.Post` | `WaveEventSubscriber` | Тикер суток: смена дня, расчёт волны, утренний бросок событий |
| `ServerTickEvent.Post` | `BloodMoonHandler`, `BlueMoonHandler`, `HordeHandler`, `NightCrowdHandler`, `SupplyDropHandler`, `VillageRaidHandler`, `ZombieCapHandler`, `ZombieDensityController` | Тикеры соответствующих систем (луны, орда, толпы, ящик, рейды, лимиты, плотность) |
| `ServerTickEvent.Post` | `BossSpawnHandler` | Проверка «босс должен прийти» и обновление боссбаров |
| `ServerTickEvent.Post` | `MobReplacementHandler` | Очередь замен мобов и перепроверка лимитов |
| `ServerTickEvent.Post` | `PlayerInfectionHandler` | Тикер стадий заражения и счётчика Нижнего мира |
| `ServerTickEvent.Post` | `RemoteVillageInfection` | Заражение деревень в далёких чанках |
| `ServerTickEvent.Pre` | `VanillaRaidSuppression` | Снятие `BAD_OMEN` до фазы сущностей — ванильный рейд не создаётся |
| `ServerTickEvent.Post` | `VanillaRaidSuppression` | Подавление/подметание рейдеров `Raider`, остановка активного рейда |
| `EntityJoinLevelEvent` | `MobReplacementHandler`, `ZombieCapHandler`, `BloodMoonHandler`, `VanillaRaidSuppression` | Замена спавнящихся мобов, лимиты, множители лун, запрет добавления `Raider` |
| `EntityLeaveLevelEvent` | `BossSpawnHandler` | Удаление боссбара при уходе босса |
| `LivingIncomingDamageEvent` | `MedicalInterruptHandler` | Прерывание применения лекарства при уроне (`interruptUseOnDamage`) |
| `PlayerTickEvent.Post` | `MedicalInterruptHandler` | Прерывание применения лекарства при движении (`interruptUseOnMovement`, по умолчанию выкл.) |
| `LivingIncomingDamageEvent` | `BlueMoonHandler` | Отмена первого урона зомби по игроку во время Голубой луны |
| `LivingDamageEvent.Post` | `PlayerInfectionHandler`, `PlayerDebuffHandler` | Шанс заражения и дебаффов при ударе зомби |
| `LivingDamageEvent.Post` | `LimbDamageHandler` | Распределение урона по частям тела игрока (голова/торс/руки/ноги, смерть от головы) |
| `LivingDeathEvent` | `PlayerInfectionHandler` | Виральная передача при смерти заражённого; сброс частей тела (`limb.resetOnDeath`) — до ветки заражения |
| `LivingDeathEvent` | `BossSpawnHandler` | Трофеи босса, снятие боссбара |
| `LivingEntityUseItemEvent.Finish` | `PlayerInfectionHandler` | Шанс заражения при съедании сырого заражённого мяса |
| `LivingEntityUseItemEvent.Finish` | `VanillaRaidSuppression` | Снятие `BAD_OMEN` после допивания зелья |
| `MobEffectEvent.Added` | `VanillaRaidSuppression` | Снятие `BAD_OMEN`, если эффект добавлен другим путём |
| `FinalizeSpawnEvent` | `NetherSpawnHandler`, `ZombieCapHandler` | Запрет враждебного спавна в Нижнем мире (пиглины/страйдеры сохраняются); лимиты спавна |
| `PlayerInteractEvent.EntityInteract` | `MobReplacementHandler` | Инфекционная передача жителям при контакте/торговле |
| `EntityTravelToDimensionEvent` | `EndBlockHandler` | Блокировка перехода в Энд |
| `PlayerInteractEvent.RightClickBlock` | `EndBlockHandler` | Блокировка активации Энд-портала |
| `CanPlayerSleepEvent` | `SleepRestrictionHandler` | Ограничение сна |
| `EntityTickEvent.Pre` | `SunRuleHandler` | Солнце не сжигает заражённых зомби (с учётом шлема/волны) |
| `EntityTickEvent.Post` | `LimbEffectHandler` | Пересчёт эффектов частей тела раз в `limb.tickInterval` (только игроки с повреждениями) |
| `EntityTickEvent.Post` | `ZombieVillagerCure` | Таймер лечения зомби-жителя антидотом |
| `BlockEvent.EntityPlaceEvent`, `BlockDropsEvent` | `StorageEvents` | Индексация хранилищ для `ZombieStorageGoal` |
| `ChunkEvent.Load` | `RemoteVillageInfection` | Поиск деревень в загруженных чанках |
| `RegisterCommandsEvent` | `Outbreak.onRegisterCommands` | Регистрация `/outbreak` и `/outbreakstate` |
| `AddReloadListenerEvent` | `Outbreak.onAddReloadListeners` | Регистрация reload-листенера `ZombieVariants` |
| `LevelEvent.Load` | `Outbreak.onLevelLoad` | Первичная синхронизация пакетов при загрузке мира |
| `PlayerEvent.PlayerLoggedInEvent` | `Outbreak.onPlayerLoggedIn` | Синхронизация волны, лимита, заражения, частей и событий при входе |
| `PlayerEvent.PlayerChangedDimensionEvent` | `Outbreak.onPlayerChangedDimension` | Пересинхронизация флагов событий при смене измерения |
| `ServerStartedEvent` / `ServerStoppedEvent` | `OutbreakStateReset` | Сброс статических кэшей (очереди, плотность, текстуры, лимиты) |
| `ServerStoppedEvent` | `WaveEventSubscriber` | Логирование и очистка состояния |
| `ModConfigEvent.Loading` / `Reloading` | `Config.onModConfigEvent` | `warnLargeLimits()`: предупреждения о больших лимитах |

Мод-шина:

| Событие | Класс-обработчик | Что делает |
|---|---|---|
| `EntityAttributeCreationEvent` | `Outbreak` (конструктор) | Атрибуты `infected_zombie` как у ванильного зомби |
| `RegisterPayloadHandlersEvent` | `WaveSyncPacket`, `ZombieSyncPacket`, `InfectionSyncPacket`, `EventSyncPacket`, `LimbSyncPacket` | Регистрация сетевых пакетов (версия `"1"`) |
| `FMLCommonSetupEvent` | `Outbreak.commonSetup` | Регистрация слушателей `WaveEvents`, поведения раздатчика яйца |

`BuildCreativeModeTabContentsEvent` мод не слушает: с 1.2.0 содержимое вкладки строит `CreativeTabContent.displayItems` прямо в билдере вкладки, ванильные вкладки мод не трогает.

## Клиентская шина (Dist.CLIENT)

| Событие | Класс-обработчик | Что делает |
|---|---|---|
| `EntityRenderersEvent.RegisterRenderers` | `InfectedZombieClient` | Регистрация рендереров `InfectedZombieRenderer` и `InfectedZombieVillagerRenderer` |
| `RegisterClientReloadListenersEvent` | `InfectedZombieClient.onRegisterReloadListeners` | Сброс кэша текстур `TextureFallback.invalidate()` при `F3+T`/смене ресурспака |
| `RegisterColorHandlersEvent.Item` | `EggClient` | Тонирование слоёв яиц призыва (`EggColors`) |
| `RegisterClientCommandsEvent` | `ClientPerfHandler.onRegisterCommands` | Клиентские команды `/outbreak perf measure|models` |
| `ClientTickEvent.Post` | `ClientPerfHandler.onClientTick` | Подсчёт времени кадра во время замера FPS |
| `RenderGuiEvent.Post` | `WaveHUD`, `InfectionSymptomsHandler`, `LimbHUD` | HUD волны, бейдж и таймеры заражения, силуэт частей тела |
| `ClientTickEvent.Post` | `InfectionSymptomsHandler`, `EventClientHandler` | Звук сердцебиения, затемнение экрана, клиентские эффекты событий |
| `ViewportEvent.ComputeFogColor`, `ViewportEvent.RenderFog` | `EventClientHandler` | Туман и оттенок неба Кровавой/Голубой луны и тумана |
| `ClientPlayerNetworkEvent.LoggingOut` / `LoggingIn` | `EventClientHandler` | Сброс клиентских эффектов событий при выходе/входе в мир |

## Собственный канал событий волн

Не NeoForge-событие: интерфейс `WaveEventListener` с методами `onWaveStart(world, wave)` и `onDayStart(world, day)`. Слушатели регистрируются в `WaveEvents.register(...)` в `Outbreak.commonSetup`:

- `DebugLogListener` — расширенный лог
- `WaveStartAnnouncer` — title и звук начала волны
- `ExistingMobReplacer` — замена существующих мобов
- анонимный слушатель в `Outbreak` — обновление умений (`ZombieSkillManager.onWaveStart`)

## См. также

- [Система событий](Dev-System-Events) — планировщик событий мира
- [Сетевые пакеты](Ref-Network) — пакеты
- [Производительность внешнего вида](Dev-Model-Performance) — замер FPS и слои
