---
title: Карта кода
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, docs/_meta/inventory.md, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/PerfVerdict.java, src/main/java/com/skadiproject/outbreak/Limb.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java, src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java, src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java, src/main/java/com/skadiproject/outbreak/LimbHUD.java]
updated: 2026-12-20
commit: a932512
---

# Карта кода

Таблица всех публичных классов: пакет (логическая группа) → класс → роль. Источник: `docs/_meta/inventory.md` (инвентаризация).

## Регистрация и конфигурация

| Класс | Роль | Страница пакета |
|---|---|---|
| `Outbreak` | Главный класс: реестры, конфиги, пакеты, слушатели шин | [core](Dev-Package-Core) |
| `Config` | Общий конфиг (204 ключа, включая секцию `[limb]`) | [config](Dev-Package-Config) |
| `ClientConfig` | Клиентский конфиг HUD, симптомов, внешнего вида, частей тела (18 ключей) | [config](Dev-Package-Config) |
| `OutbreakStateReset` | Сброс статических кэшей мира на `ServerStartedEvent`/`ServerStoppedEvent` | [core](Dev-Package-Core) |
| `ZombieLimits` | Лимиты зомби без верхних границ; `0` = без лимита | [config](Dev-Package-Config) |
| `PerformanceBudget` | Бюджет тяжёлых операций в тик | [core](Dev-Package-Core) |
| `DebugLogListener` | Расширенный лог волн | [core](Dev-Package-Core) |

## Внешний вид зомби

Сущности и данные внешнего вида не зависят от клиента, поэтому их же проверяет серверный GameTest. Подробности — [производительность внешнего вида](Dev-Model-Performance), [архетипы](Dev-Model-Archetypes), [каталог](Ref-Model-Catalog).

| Класс | Роль | Страница |
|---|---|---|
| `TextureRegistry` | Реестр: id → архетип, ванильная модель-владелец, текстура; `GLOW_IDS`, `DOUBLE_ROT_TEXTURE` | [client](Dev-Package-Client) |
| `TextureFallback` | Проверка наличия текстуры и запасная текстура 1.0; кэш решения по id | [client](Dev-Package-Client) |
| `ModelGallery` | Стенд моделей: `Group`, `spawn`, `clear`, `ids`, `TAG` | [core](Dev-Package-Core) |
| `ZombieDimensions` | Габариты и высота глаз по виду, лимиты не-босса | [mob](Dev-Package-Mob) |
| `PerfVerdict` | Вердикт по двум замерам кадра (баннер «упёрся в лимит», порог) | [производительность](Dev-Model-Performance) |
| `ClientPerfHandler` | Клиентская команда `/outbreak perf`, замер времени кадра | [client](Dev-Package-Client) |
| `InfectedZombieRenderer` | Ванильная модель + текстура по реестру, слои | [client](Dev-Package-Client) |
| `InfectedZombieVillagerRenderer` | Собственная текстура зомби-жителя, слои профессии сохраняются | [client](Dev-Package-Client) |
| `ZombieGlowLayer` | Слой свечения (`RenderType.eyes`) | [client](Dev-Package-Client) |
| `ZombieEmpoweredLayer` | Слой усиленного облика босса второго круга | [client](Dev-Package-Client) |
| `ZombieRotLayer` | Слой «гниль» у двойника игрока | [client](Dev-Package-Client) |
| `AbilityState` | Состояние умения (SPIT/SCREAM/BREAK/BUILD/CLIMB) для поз | [mob](Dev-Package-Mob) |

## Креатив и яйца призыв

| Класс | Роль | Страница |
|---|---|---|
| `CreativeTabContent` | Содержимое вкладки из реестров по группам, яйца из каталога | [core](Dev-Package-Core) |
| `InfectedZombieEggItem` | Яйцо призыва: ПКМ-спавн, раздатчик, названия, расход | [core](Dev-Package-Core) |
| `ZombieEggCatalog` | Каталог яиц: базовый, 14 видов, 5 боссов, 23 носителя (всего 43) | [core](Dev-Package-Core) |
| `ZombieSpawn` | Компонент данных яйца (вид или носитель), кодек и сетевой кодек | [core](Dev-Package-Core) |
| `EggColors` | Цвета яиц: виды — из id, носители — смесь ванильного яйца с зелёным | [core](Dev-Package-Core) |
| `EggClient` | Клиентское тонирование двух слоёв модели яйца | [client](Dev-Package-Client) |
| `WarnOnce` | Одно предупреждение в лог на идентификатор | [core](Dev-Package-Core) |

## Волны

| Класс | Роль | Страница |
|---|---|---|
| `WaveState` | SavedData: волна, сутки, безумие, боссовая волна | [wave-system](Dev-System-Wave) |
| `WaveCalculator` | волна = сутки/10, безумие с 100 суток | [wave-system](Dev-System-Wave) |
| `WaveEvents` / `WaveEventListener` | pub/sub событий волн | [wave-system](Dev-System-Wave) |
| `WaveEventState` | SavedData для тестов | [wave-system](Dev-System-Wave) |
| `WaveEventSubscriber` | Тикер суток и волн | [wave-system](Dev-System-Wave) |
| `WaveStartAnnouncer` | Анонс волны (title+звук) | [event](Dev-Package-Event) |
| `ExistingMobReplacer` | Замена существующих мобов при старте волны | [mob](Dev-Package-Mob) |

## Зомби и ИИ

| Класс | Роль | Страница |
|---|---|---|
| `entity/InfectedZombie` | Сущность заражённого зомби | [mob](Dev-Package-Mob) |
| `ZombieVariant` / `ZombieVariants` | record вида + data-driven реестр (JSON) | [mob](Dev-Package-Mob) |
| `ZombieSkill` / `ZombieSkillManager` | Умения по волнам | [zombie-ai](Dev-System-Zombie-AI) |
| `VariantAbilities` | Способности видов (Брут, Подрывник и др.) | [zombie-ai](Dev-System-Zombie-AI) |
| `ZombieBreakBlockGoal` / `ZombieBuildGoal` / `ZombieClimbGoal` / `ZombieCrowdGoal` / `ZombieJumpGoal` / `ZombieStorageGoal` | Цели ИИ | [zombie-ai](Dev-System-Zombie-AI) |
| `MobOrigins` | Происхождение моба | [mob](Dev-Package-Mob) |

## Спавн и замена

| Класс | Роль | Страница |
|---|---|---|
| `MobReplacementHandler` | Замена спавнящихся мобов, заражение жителей/животных | [spawning-and-conversion](Dev-System-Spawning) |
| `ZombieCapHandler` | Лимиты зомби, отмена ванильного спавна при переполнении | [spawning-and-conversion](Dev-System-Spawning) |
| `ZombieDensityController` | Контроллер плотности: цель по волне, доспавн, мягкая пауза по TPS | [spawning-and-conversion](Dev-System-Spawning) |
| `ZombieLimits` | Единая семантика `0` = без лимита для всех путей спавна | [spawning-and-conversion](Dev-System-Spawning) |
| `NightCrowdHandler` | Ночные толпы | [spawning-and-conversion](Dev-System-Spawning) |
| `BossSpawnHandler` | Боссы, боссбар, трофеи | [spawning-and-conversion](Dev-System-Spawning) |
| `NetherSpawnHandler` | Блокировка спавна враждебных мобов в Нижнем мире | [world](Dev-Package-World) |

## Защита игрока

| Класс | Роль | Страница пакета |
|---|---|---|
| `PlayerProtection` | Единая проверка «может ли мод повредить игроку»; тип урона `outbreak:infection` | [infection](Dev-Package-Infection) |
| `HealthHazard` | Какие дебаффы могут добить до смерти (только «кровотечение») | [infection](Dev-Package-Infection) |
| `CarrierGrammar` | Грамматический род названий яиц-носителей (`Заражённая корова`) | [item](Dev-Package-Item) |

## Заражение игроков

| Класс | Роль | Страница |
|---|---|---|
| `PlayerInfectionHandler` | Заражение, прогресс стадий | [infection](Dev-Package-Infection) |
| `InfectionData` | Attachment: стадия, таймеры, дебаффы, счётчик Нижнего мира | [infection](Dev-Package-Infection) |
| `PlayerDebuffHandler` | Дебаффы по волнам | [infection](Dev-Package-Infection) |
| `AntidoteHandler` | Шансы антидота; 1.3.1 — лечение заражённых мобов и зомби-жителей (`cureInfectedZombie`, `cureZombieVillager`, `tryCureMob`) | [infection](Dev-Package-Infection) |
| `InfectionImmunity` | 1.3.1 — признак иммунитета к заражению (attachment `outbreak:infection_immunity`) | [infection](Dev-Package-Infection) |
| `ImmunityInheritanceHandler` | Наследование иммунитета детёнышу при разведении двух иммунных родителей (`BabyEntitySpawnEvent`) | [infection](Dev-Package-Infection) |
| `WaveDebuffEffects` | Разделение волновых дебаффов и независимых источников одного эффекта (цепочки hidden effect) | [infection](Dev-Package-Infection) |
| `ZombieVillagerCure` | 1.3.1 — таймер лечения зомби-жителя (attachment `outbreak:zombie_villager_cure`, тик в `EntityTickEvent.Post`) | [infection](Dev-Package-Infection) |
| `InfectionSymptomsHandler` | Клиентские симптомы (клиент) | [client](Dev-Package-Client) |
| `RemoteVillageInfection` | Заражение деревень в чанках | [world](Dev-Package-World) |

## Части тела

| Класс | Роль | Страница |
|---|---|---|
| `Limb` | enum шести частей: `serialName()` (команды/NBT), `id()` (ID модификаторов `outbreak:limb_<part>`), `maxHp()` из конфига | [limbs](Dev-System-Limbs) |
| `LimbData` | Attachment `outbreak:limb_data`: прочности, кровотечение, `headWarned`, дробная регенерация | [limbs](Dev-System-Limbs) |
| `LimbDamageHandler` | `LivingDamageEvent.Post`: классификация источника (направление/стихия/падение), веса, перелив в торс, смерть от головы (`outbreak:head_trauma`, `outbreak:bleeding`) | [limbs](Dev-System-Limbs) |
| `LimbEffectHandler` | `EntityTickEvent.Post`: модификаторы скорости/прыжка, спринт, эффекты рук/головы/торса, кровотечение, естественная регенерация, `clearModifiers` | [limbs](Dev-System-Limbs) |
| `LimbsMedicalEffects` | Шина (`applySplint`), бинт (`bandageStopBleeding`), аптечка (`medkitHealLimbs`) | [limbs](Dev-System-Limbs) |
| `LimbSyncPacket` | Сервер→клиент, только при изменении (снапшот `WeakHashMap`), ручной `StreamCodec` | [limbs](Dev-System-Limbs) |
| `LimbHUDState` / `LimbHUD` | Клиентская копия данных и силуэт 4×8 (`RenderGuiEvent.Post`) | [limbs](Dev-System-Limbs) |

## Предметы

| Класс | Роль | Страница |
|---|---|---|
| `MedicalItem` | Базовый предмет лечения; `UseKind.SPLINT` (шина) | [item](Dev-Package-Item) |
| `MedicalItemEffects` | Эффекты применения | [item](Dev-Package-Item) |
| `LimbsMedicalEffects` | Эффекты лечения частей: шина, остановка кровотечения, аптечка | [limbs](Dev-System-Limbs) |
| `AntisepticItem` | Антисептик (4 применения; остаток в рецепте кожи с прочностью −1) | [item](Dev-Package-Item) |
| `MedicalInterruptHandler` | Прерывание применения | [item](Dev-Package-Item) |
| `MedicalLootModifier` / `NetherLootModifier` | Глобальные модификаторы лута | [item](Dev-Package-Item) |
| `InfectedDrops` | дроп материалов носителей и гнилой плоти с заражённых животных | [item](Dev-Package-Item) |

## События мира

| Класс | Роль | Страница |
|---|---|---|
| `EventState` | SavedData: активные события, бросок шанса | [event](Dev-Package-Event) |
| `SupplyDropHandler` / `SupplyCrateBlock` / `SupplyCrateBlockEntity` | Ящик с припасами | [event](Dev-Package-Event) |
| `BloodMoonHandler` / `BlueMoonHandler` | Луны | [event](Dev-Package-Event) |
| `HordeHandler` | Орда | [event](Dev-Package-Event) |

## Мир

| Класс | Роль | Страница |
|---|---|---|
| `SunRuleHandler` / `SleepRestrictionHandler` | Правила солнца и сна | [world](Dev-Package-World) |
| `VillageRaidHandler` | Рейды на деревни | [world](Dev-Package-World) |
| `EndBlockHandler` | Блокировка Энда | [world](Dev-Package-World) |
| `StorageEvents` / `StorageIndex` | Индекс хранилищ | [world](Dev-Package-World) |

## Сеть и клиент

| Класс | Роль | Страница |
|---|---|---|
| `WaveSyncPacket` / `ZombieSyncPacket` / `InfectionSyncPacket` / `EventSyncPacket` / `LimbSyncPacket` | Пакеты сервер→клиент | [networking](Dev-System-Networking) |
| `WaveHUD` / `WaveHUDRenderer` / `WaveHUDPacketHandler` | HUD волны (клиент) | [client](Dev-Package-Client) |
| `EventClientHandler` / `EventClientState` | Эффекты событий (клиент) | [client](Dev-Package-Client) |
| `InfectedZombieClient` / `InfectedZombieRenderer` | Рендер зомби (клиент) | [client](Dev-Package-Client) |

## Прочее

| Класс | Роль | Страница |
|---|---|---|
| `CommandHandler` | Команда `/outbreak` (галерея, модель, стресс-тест) | [core](Dev-Package-Core) |
| `OutbreakSounds` | Звуковые события | [core](Dev-Package-Core) |

## Тесты и инструменты

| Класс / скрипт | Роль | Страница |
|---|---|---|
| 63 класса `*GameTest` | 469 методов игровых тестов (включая `AuditFixesGameTest` и `randomModeWeightFormula`) | [testing](Dev-Testing) |
| `ResourceTextureTest` | Юнит-тест JUnit 5: ресурсы 1.3.0 — границы PNG, отсутствие заполнителя, `.mcmeta`, соответствие текстур реестру предметов (журнал `MAPPING.md` удалён) | [testing](Dev-Testing) |
| `scripts/texture_swap.py` | Замена текстур релиза 1.3.0: `inventory`, `check-files`, `preview`, `provenance`, `sheet`, `confirm`, `apply`, `verify` | [структура проекта](Dev-Project-Structure) |

Генераторы `scripts/textures/` (инфицированное мясо, слои яйца) удалены в 1.3.0 — остались в истории git; их роль взяли на себя авторские файлы и `texture_swap.py`.

## Рейды и миксины

| Класс | Роль | Страница |
|---|---|---|
| `VanillaRaidSuppression` | Запрет ванильных разбойников и рейда от дурного знамения (снятие BAD_OMEN, join-cancel, sweep, Raid.stop) | [world](Dev-Package-World) |
| `MobEffectInstanceAccessor` / `MobEffectInstanceMixin` | Доступ к скрытой цепочке эффектов для `WaveDebuffEffects` | [infection](Dev-Package-Infection) |
| `BloodMoonSkyMixin` | Клиентский оттенок неба во время Кровавой луны | [client](Dev-Package-Client) |

## См. также

- [Архитектура](Dev-Architecture)
- `../_meta/inventory.md` — исходник карты
