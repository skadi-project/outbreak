---
title: События NeoForge
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java, src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java, src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java, src/main/java/com/skadiproject/outbreak/LimbHUD.java]
updated: 2026-12-11
commit: 7c8855a
---

# События NeoForge

Страница собрана из кода: все `@SubscribeEvent`-обработчики и `@EventBusSubscriber`-классы в `src/main/java/com/skadiproject/outbreak/`. Мод не публикует собственных NeoForge-событий; для событий волн используется внутренний интерфейс `WaveEventListener` (см. ниже).

## Серверная шина (NeoForge.EVENT_BUS)

| Событие | Класс-обработчик | Что делает |
|---|---|---|
| `ServerTickEvent.Post` | `WaveEventSubscriber` | Тикер суток: смена дня, расчёт волны, утренний бросок событий |
| `ServerTickEvent.Post` | `BloodMoonHandler`, `BlueMoonHandler`, `HordeHandler`, `NightCrowdHandler`, `SupplyDropHandler`, `VillageRaidHandler`, `ZombieCapHandler` | Тикеры соответствующих систем |
| `ServerTickEvent.Post` | `BossSpawnHandler` | Проверка «босс должен прийти» (раз в тик, с защитой от дублирования) |
| `ServerTickEvent.Post` | `MobReplacementHandler` | Периодические задачи замены мобов |
| `ServerTickEvent.Post` | `PlayerInfectionHandler` | Прогресс стадий заражения игроков |
| `ServerTickEvent.Post` | `RemoteVillageInfection` | Заражение деревень в далёких чанках |
| `EntityJoinLevelEvent` | `MobReplacementHandler`, `ZombieCapHandler`, `BloodMoonHandler`, `BlueMoonHandler` | Замена спавнящихся мобов, лимиты, множители лун |
| `EntityLeaveLevelEvent` | `BossSpawnHandler` | Удаление боссбара при уходе босса |
| `LivingIncomingDamageEvent` | `MedicalInterruptHandler` | Прерывание применения лекарства при уроне |
| `LivingIncomingDamageEvent` | `BlueMoonHandler` | Реакция мирных зомби голубой луны на урон |
| `LivingDamageEvent.Pre` | `PlayerInfectionHandler`, `PlayerDebuffHandler` | Шанс заражения и дебаффов при ударе зомби |
| `LivingDamageEvent.Post` | `PlayerDebuffHandler`, `LimbDamageHandler` (1.4) | Дебаффы от удара; распределение урона по частям тела игрока (голова/торс/руки/ноги, смерть от головы) |
| `LivingDeathEvent` | `PlayerInfectionHandler` | Виральная передача при смерти заражённого; сброс частей тела (`limb.resetOnDeath`) — до ветки заражения |
| `LivingDeathEvent` | `BossSpawnHandler` | Трофеи босса, снятие боссбара |
| `LivingEntityUseItemEvent.Finish` | `PlayerInfectionHandler` | Шанс заражения при съедании сырого заражённого мяса |
| `FinalizeSpawnEvent` | `NetherSpawnHandler`, `ZombieCapHandler` | Спавн заражённых в Нижнем мире, лимиты спавна |
| `EntityTravelToDimensionEvent` | `EndBlockHandler` | Блокировка перехода в Энд |
| `PlayerInteractEvent.RightClickBlock` | `EndBlockHandler` | Блокировка активации Энд-портала |
| `CanPlayerSleepEvent` | `SleepRestrictionHandler` | Ограничение сна |
| `EntityTickEvent.Pre` | `SunRuleHandler` | Солнце не сжигает заражённых зомби |
| `EntityTickEvent.Post` | `LimbEffectHandler` (1.4) | Пересчёт эффектов частей тела раз в `limb.tickInterval` (только игроки с повреждениями); также `ZombieVillagerCure` — таймер лечения зомби-жителя |
| `BlockEvent.EntityPlaceEvent`, `BlockDropsEvent` | `StorageEvents` | Индексация хранилищ для `ZombieStorageGoal` |
| `ChunkEvent.Load` | `RemoteVillageInfection` | Поиск деревень в загруженных чанках |
| `RegisterCommandsEvent` | `Outbreak.onRegisterCommands` | Регистрация `/outbreak` |
| `AddReloadListenerEvent` | `Outbreak.onAddReloadListeners` | Регистрация reload-листенера `ZombieVariants` |
| `LevelEvent.Load` | `Outbreak.onLevelLoad` | Первичная синхронизация пакетов при загрузке мира |
| `PlayerEvent.PlayerLoggedInEvent` | `Outbreak.onPlayerLoggedIn` | Синхронизация волны, лимита, заражения и событий при входе |
| `ServerStoppedEvent` | `Outbreak`, `WaveEventSubscriber` | Логирование, очистка состояния |
| `EntityAttributeCreationEvent` (мод-шина) | `Outbreak` (конструктор) | Атрибуты `infected_zombie` как у ванильного зомби |
| `RegisterColorHandlersEvent.Item` (мод-шина, `EggClient`) | `onRegisterItemColors` | Тонирование слоёв яиц призыва (`EggColors`) |

`BuildCreativeModeTabContentsEvent` мод больше не слушает: с 1.2.0 содержимое вкладки строит `CreativeTabContent.displayItems` прямо в билдере вкладки (`displayItems`), а ванильные вкладки мод не трогает.
| `RegisterPayloadHandlersEvent` (мод-шина) | `WaveSyncPacket`, `ZombieSyncPacket`, `InfectionSyncPacket`, `EventSyncPacket`, `LimbSyncPacket` (1.4) | Регистрация сетевых пакетов (версия «1») |
| `FinalizeSpawnEvent` | `ZombieCapHandler` | Лимиты спавна; галерейные зомби (`ModelGallery.TAG`) в лимит не входят |

## Клиентская шина (Dist.CLIENT)

| Событие | Класс-обработчик | Что делает |
|---|---|---|
| `RegisterRenderers` | `InfectedZombieClient` | Регистрация рендереров `InfectedZombieRenderer` и `InfectedZombieVillagerRenderer` |
| `RegisterClientReloadListenersEvent` | `InfectedZombieClient.onRegisterReloadListeners` | Сброс кэша текстур `TextureFallback.invalidate()` при `F3+T`/смене ресурспака |
| `RegisterClientCommandsEvent` | `ClientPerfHandler.onRegisterCommands` | Клиентские команды `/outbreak perf measure|models` |
| `ClientTickEvent.Post` | `ClientPerfHandler.onClientTick` | Подсчёт времени кадра во время замера FPS |
| `RenderGuiEvent.Post` | `WaveHUD`, `InfectionSymptomsHandler`, `LimbHUD` (1.4) | HUD волны, бейдж стадии заражения, силуэт частей тела |
| `ClientTickEvent.Post` | `InfectionSymptomsHandler`, `EventClientHandler` | Звук сердцебиения, затемнение экрана, клиентские эффекты событий |
| `ViewportEvent.ComputeFogColor` и рендер уровня | `EventClientHandler` | Туман/цвет неба кровавой луны и тумана |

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
