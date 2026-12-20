# Инвентаризация кода мода Outbreak

Страница ведётся агентом-документатором. Это основа для справочников `Ref-*` и проверки полноты. Обновлено в S80.2 по фактическому коду и ресурсам `src/main` (версия 1.5.0). Полный перечень всех 177 Java-файлов по областям с размерами — в `audit/AUDIT_CODE.md` (приложение A); актуальные группы классов — в `docs/wiki/Dev-Code-Map.md`, конфиг — в `docs/wiki/Ref-Config.md` (204 общих + 18 клиентских ключей).

- ModID: `outbreak`, пакет: `com.skadiproject.outbreak` (плоский + `entity/`, `mixin/`, `mixin/client/`)
- Minecraft 1.21.1, NeoForge 21.1.268, Java 21, версия мода 1.5.0

## 1. Пакеты и классы

Пакет один: `com.skadiproject.outbreak` (плюс подпакеты `entity`). Все классы — в таблице ниже.

| Класс | Роль |
|---|---|
| `Outbreak` | Главный класс мода: регистрация реестров, конфигов, пакетов, обработчиков шины |
| `Config` | Серверный/общий конфиг (`ModConfigSpec`, COMMON), все игровые значения |
| `ClientConfig` | Клиентский конфиг (CLIENT): HUD, симптомы заражения, внешний вид зомби (`customModels`, `modelGlow`, `customZombieVillager`, `maxFpsDropPercent`) |
| `PerformanceBudget` | Бюджет тяжёлых операций в тик (перепланирование путей) |
| `DebugLogListener` | Слушатель `WaveEvents`, расширенный лог волн/суток |
| `MobOrigins` | Происхождение моба (из кого получен заражённый зомби) |
| `MedicalInterruptHandler` | Прерывание применения лекарства при уроне/движении |
| `MedicalItem` | Предметы лечения (бинт, таблетки, аптечка, шприцы, сыворотка) |
| `MedicalItemEffects` | Эффекты применения: снятие дебаффов, лечение, антидот |
| `AntisepticItem` | Антисептик: 4 применения, прочность вместо стака |
| `MedicalLootModifier` | Глобальный модификатор лута: лекарства в сундуках структур |
| `NetherLootModifier` | Глобальный модификатор лута: стержни ифрита в крепостях Нижнего мира |
| `SupplyCrateBlock` | Блок «ящик с припасами» (событие supply_drop) |
| `SupplyCrateBlockEntity` | Блочная сущность ящика: содержимое, толпа зомби после вскрытия |
| `OutbreakSounds` | DeferredRegister звуковых событий (11 звуков) |
| `WaveState` | SavedData мира: волна, сутки, безумие, боссовая волна; события волн |
| `WaveCalculator` | Формулы: волна = сутки/10 (с 10-х суток), Безумие с 100-х суток |
| `WaveEvents` | Список слушателей событий волн (pub/sub без NeoForge-шины) |
| `WaveEventListener` | Интерфейс слушателя: `onWaveStart`, `onDayStart` |
| `WaveEventState` | SavedData: время суток, зафиксированное при смене дня (для тестов) |
| `WaveEventSubscriber` | Тикер сервера: смена суток, запуск волн, утренний бросок событий |
| `WaveStartAnnouncer` | Анонс волны: title + звук `wave_siren` |
| `ExistingMobReplacer` | Замена уже существующих враждебных мобов при старте волны |
| `MobReplacementHandler` | Замена спавнящихся мобов, заражение жителей/животных |
| `ZombieCapHandler` | Лимиты зомби на игрока и мир, спавн ночных толп (с NightCrowdHandler) |
| `NightCrowdHandler` | Ночные толпы зомби с 10-й волны (Безумие) |
| `BossSpawnHandler` | Боссы на волнах 10, 20, 30…; боссбар, трофеи, усиленные круги |
| `HordeHandler` | Событие «орда»: кольцо спавна вокруг игрока |
| `BloodMoonHandler` | Кровавая луна: множители здоровья/урона/спавна |
| `BlueMoonHandler` | Голубая луна: мирные зомби, реакция на провокацию |
| `EventState` | SavedData: активные события, длительность, утренний бросок шанса |
| `EventSchedulerGameTest` | GameTest планировщика |
| `SupplyDropHandler` | Событие «ящик с припасами»: поиск точки, спавн, толпа |
| `SunRuleHandler` | Солнце не сжигает заражённых зомби (правило мира) |
| `SleepRestrictionHandler` | Запрет сна при активной угрозе (правило мира) |
| `VillageRaidHandler` | Ночные рейды на деревни |
| `RemoteVillageInfection` | Заражение деревень в далёких чанках |
| `EndBlockHandler` | Блокировка Нижнего портала-в-Энд и телепортов (конфиг `endBlocked`) |
| `NetherSpawnHandler` | Спавн заражённых в Нижнем мире |
| `StorageEvents` | Индекс хранилищ: события установки блоков и дропа |
| `StorageIndex` | Кэш позиций хранилищ по чанкам |
| `ZombieSkill` | Enum умений зомби (двери, прыжок, ломка, стройка, лазание, толпа, хранилища) |
| `ZombieSkillManager` | Включение умений по волнам (пороговые волны из конфига) |
| `VariantAbilities` | Особые способности видов: Брут, Подрывник, Токсик, Мутант, Королева и др. |
| `ZombieBreakBlockGoal` | Ломка блоков по уровням прочности и волнам |
| `ZombieBuildGoal` | Постройка ступенек и мостов из блоков |
| `ZombieClimbGoal` | Лазание по стенам |
| `ZombieCrowdGoal` | Толпа и обход укреплений |
| `ZombieJumpGoal` | Прыжки через 1-блочные препятствия |
| `ZombieStorageGoal` | Приоритет хранилищ, когда игрок далеко |
| `ZombieVariant` | record описания вида зомби (JSON-кодек) |
| `ZombieVariants` | Data-driven реестр видов из `data/outbreak/zombie_variants/` |
| `PlayerInfectionHandler` | Заражение игрока: удары зомби, сырое мясо, прогресс стадий, смерть |
| `PlayerDebuffHandler` | Дебаффы по волнам (Слабость, Медлительность, Тошнота и др.) |
| `InfectionData` | Данные заражения игрока (attachment): стадия, таймеры, дебаффы, счётчик Нижнего мира |
| `AntidoteHandler` | Шанс излечения антидотом по стадии |
| `InfectionSymptomsHandler` | Клиентские симптомы: пульс сердца, затемнение экрана, бейдж стадии |
| `CommandHandler` | Команда `/outbreak ...` (все подкоманды) |
| `WaveSyncPacket` | Пакет `outbreak:wave_sync` (сервер → клиент) |
| `ZombieSyncPacket` | Пакет `outbreak:zombie_sync` (сервер → клиент) |
| `InfectionSyncPacket` | Пакет `outbreak:infection_sync` (сервер → клиент) |
| `EventSyncPacket` | Пакет `outbreak:event_sync` (сервер → клиент) |
| `WaveHUD` | Клиентский HUD волны (рисование) |
| `WaveHUDRenderer` | Рендер HUD волны |
| `WaveHUDPacketHandler` | Обработка пакетов волны на клиенте |
| `EventClientHandler` | Клиентские эффекты событий: туман, цвет неба |
| `EventClientState` | Клиентское состояние событий |
| `InfectedZombieClient` | Регистрация рендерера сущности (клиент) |
| `InfectedZombieRenderer` | Рендерер заражённого зомби: ванильная модель + текстура из `TextureRegistry`, слои, масштаб босса |
| `InfectedZombieVillagerRenderer` | Собственная текстура зомби-жителя, слои профессии сохраняются |
| `ZombieGlowLayer` | Слой свечения (`RenderType.eyes`) у 17 видов |
| `ZombieEmpoweredLayer` | Слой усиленного облика боссов второго круга |
| `ZombieRotLayer` | Слой «гниль» двойника игрока |
| `ClientPerfHandler` | Клиентские команды `/outbreak perf measure|models`, замер времени кадра |
| `TextureRegistry` | Реестр внешнего вида: id → архетип, текстура; `GLOW_IDS`, `DOUBLE_ROT_TEXTURE` (без клиентских зависимостей) |
| `TextureFallback` | Проверка наличия текстуры и откат к 1.0; кэш по id, сброс на reload ресурсов |
| `ModelGallery` | Стенд моделей: группы `variants`/`bosses`/`carriers`/`all`, метка `TAG` |
| `ZombieDimensions` | Габариты и высота глаз по виду, лимиты не-босса |
| `PerfVerdict` | Вердикт по двум замерам кадра (порог `maxFpsDropPercent`) |
| `AbilityState` | Enum состояния умения (SPIT/SCREAM/BREAK/BUILD/CLIMB) для позы |
| `entity/InfectedZombie` | Сущность заражённого зомби: цели, цели-хранилища, происхождение |

GameTest-классы (тесты, не геймплей): `BloodMoonGameTest`, `BlueMoonGameTest`, `DimensionConfigGameTest`, `EndBlockGameTest`, `ErrorHandlingGameTest`, `EventSchedulerGameTest`, `HordeFogGameTest`, `InfectionDataGameTest`, `MobReplacementGameTest`, `NetherGameTest`, `RemoteVillageGameTest`, `SoundEventsGameTest`, `SupplyDropGameTest`, `VillageRaidGameTest`, `VillagerProtectionGameTest`, `TextureRegistryGameTest`, `TexturePipelineGameTest`, `TextureFallbackGameTest`, `ModelGalleryGameTest`, `ZombieDimensionsGameTest`, `AbilityStateGameTest`, `PerfVerdictGameTest`, `WorldCompatGameTest` — всего 205 методов `@GameTest` в 23 классах.

## 2. Ключи конфига

Общий конфиг (`ModConfig.Type.COMMON`, `Config.java`) — 138 ключей. Клиентский (`ModConfig.Type.CLIENT`, `ClientConfig.java`) — 12 ключей (в т. ч. 4 ключа внешнего вида 1.1). Полные таблицы: [Ref-Config](../wiki/Ref-Config.md).

## 3. Регистрации (`DeferredRegister`)

| ID | Тип | Где |
|---|---|---|
| `outbreak:infected_zombie` | сущность | `Outbreak.java` |
| `outbreak:supply_crate` | блок + BlockItem + блочная сущность | `Outbreak.java` |
| `outbreak:infected_meat`, `bandage`, `pills`, `medkit`, `empty_syringe`, `antidote_syringe`, `antiseptic`, `boss_serum` | предметы | `Outbreak.java` |
| `outbreak:example_block`, `example_item`, `example_tab` | шаблонные записи MDK | `Outbreak.java` |
| `outbreak:infection_data` | attachment (данные игрока) | `Outbreak.java` |
| `outbreak:medical_loot`, `outbreak:nether_loot` | сериализаторы глобальных модификаторов лута | `Outbreak.java` |
| `outbreak:wave_siren`, `heartbeat`, `screamer_shout`, `infected_growl`, `boss_appear`, `blood_moon_bell`, `blue_moon_chime`, `horde_horn`, `village_raid`, `denied`, `crate_alert` | звуковые события | `OutbreakSounds.java` |

## 4. Команды

Корень `/outbreak`, право: уровень 2 (оператор). Подкоманды: `wave <N>`, `wave next`, `day <N>`, `info`, `reload`, `cap <N>`, `madness on|off`, `infect <player> [stage]`, `cure <player>`, `summon <variant>`, `stress <1–300>`, `gallery [variants|bosses|carriers|all]`, `gallery clear`, `model <id> [круг 0–5]`, `event start <тип>`, `event stop [тип]`, `event list`. Клиентские (только в клиенте): `perf measure <сек 1–120>`, `perf models on|off`. Типы событий: `supply_drop`, `blood_moon`, `blue_moon`, `horde`, `fog`.

## 5. Сетевые пакеты (все сервер → клиент)

| ID | Поля |
|---|---|
| `outbreak:wave_sync` | wave, day, timeToNextWave, madness |
| `outbreak:zombie_sync` | cap (лимит зомби) |
| `outbreak:infection_sync` | stage |
| `outbreak:event_sync` | bloodMoon, blueMoon, fog (boolean) |

Регистрация: `PayloadRegistrar` версии «1» в `RegisterPayloadHandlersEvent` внутри каждого класса пакета.

Дополнительно synched entity data `InfectedZombie` (без отдельного пакета): `Variant`, `VariantId`, `Origin`, `Ability` (AbilityState), `BossRound`, `PlayerUuid`/`PlayerName`.

## 6. Файлы данных (`data/outbreak/`)

- `zombie_variants/*.json` — 19 видов (14 обычных + 5 боссов): runner, brute, digger, spitter, screamer, foreman, climber, tracker, toxic, armadillo, bomber, phantom, mutant, queen; боссы: patient_zero, colossus, hive_queen, executioner, necromancer
- `recipe/*.json` — 7 рецептов: bandage, pills, medkit, empty_syringe, antidote_syringe, antiseptic, infected_meat_clean
- `loot_table/entities/` — infected_zombie, infected_zombie_animal; `loot_table/chests/medical_loot.json`
- `loot_modifiers/*.json` — 15 модификаторов (medical_* для структур, nether_blaze_rods) + `data/neoforge/loot_modifiers/global_loot_modifiers.json`
- `advancement/recipes/misc/` — 7 файлов оповещения о рецептах
- `structure/empty_test.nbt` — шаблон GameTest

Ресурсы (`assets/outbreak/`): `lang/ru_ru.json` (42 ключа), `lang/en_us.json` (42 ключа), `sounds.json` (11 звуков, все ссылаются на ванильные файлы), текстуры предметов (7) и зомби: 39 основных + 17 `_glow` + 5 `_empowered` + `entity/zombie/double_rot.png`, модели предметов/блока, blockstates.

## 7. События NeoForge, которые слушает мод

Серверная шина (`@EventBusSubscriber(modid = "outbreak")`), точные импорты из кода: `ServerTickEvent.Post` (BloodMoonHandler, BlueMoonHandler, BossSpawnHandler, HordeHandler, MobReplacementHandler, NightCrowdHandler, PlayerInfectionHandler, RemoteVillageInfection, SupplyDropHandler, VillageRaidHandler, WaveEventSubscriber, ZombieCapHandler), `EntityJoinLevelEvent` (BloodMoonHandler, BlueMoonHandler, MobReplacementHandler, ZombieCapHandler), `EntityLeaveLevelEvent` (BossSpawnHandler), `LivingIncomingDamageEvent` (BlueMoonHandler, MedicalInterruptHandler), `LivingDamageEvent.Pre` (PlayerDebuffHandler, PlayerInfectionHandler), `LivingDeathEvent` (PlayerInfectionHandler, BossSpawnHandler), `LivingEntityUseItemEvent.Finish` (PlayerInfectionHandler: сырое мясо), `FinalizeSpawnEvent` (NetherSpawnHandler, ZombieCapHandler), `EntityTravelToDimensionEvent` и `PlayerInteractEvent.RightClickBlock` (EndBlockHandler, SupplyCrateBlockEntity), `CanPlayerSleepEvent` (SleepRestrictionHandler), `EntityTickEvent.Pre` (SunRuleHandler), `BlockDropsEvent` и `BlockEvent.EntityPlaceEvent` (StorageEvents), `ChunkEvent.Load` (RemoteVillageInfection), а также в `Outbreak.java`: `RegisterCommandsEvent`, `AddReloadListenerEvent`, `LevelEvent.Load`, `PlayerEvent.PlayerLoggedInEvent`, `ServerStoppedEvent`, `EntityAttributeCreationEvent`, `BuildCreativeModeTabContentsEvent`.

Клиентская шина (`value = Dist.CLIENT`): `RegisterRenderers` (InfectedZombieClient), `RegisterClientReloadListenersEvent` (сброс кэша текстур), `RegisterClientCommandsEvent` и `ClientTickEvent.Post` (ClientPerfHandler), `RenderGuiEvent.Post` (WaveHUD, InfectionSymptomsHandler), `ClientTickEvent.Post` (InfectionSymptomsHandler, EventClientHandler), эффекты тумана/цвета неба (`ViewportEvent.ComputeFogColor` и рендер уровня) в EventClientHandler.

Собственный канал событий волн: интерфейс `WaveEventListener` + список в `WaveEvents` (не NeoForge-событие).

## 8. Сохраняемые данные мира

| SavedData | NBT-имя | Содержимое |
|---|---|---|
| `WaveState` | `outbreak_wave_state` | day, wave, madness, bossWave |
| `EventState` | `outbreak_event_state` | активные события и оставшиеся дни |
| `WaveEventState` | (для тестов) | зафиксированное время смены дня |

Данные игрока: attachment `outbreak:infection_data` (стадия, тики до следующей стадии, счётчик Нижнего мира, список дебаффов) — сериализуется, переживает перезапуск; без `copyOnDeath` (после смерти игрок здоров).

## 9. Заглушки MDK

`outbreak:example_block`, `outbreak:example_item`, вкладка `example_tab`, ключи `outbreak.configuration.*` в lang — оставшиеся от шаблона NeoForge MDK, не геймплей.
