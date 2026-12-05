---
title: Карта кода
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, docs/_meta/inventory.md]
updated: 2026-12-05
commit: 4521d12
---

# Карта кода

Таблица всех публичных классов: пакет (логическая группа) → класс → роль. Источник: `docs/_meta/inventory.md` (инвентаризация).

## Регистрация и конфигурация

| Класс | Роль | Страница пакета |
|---|---|---|
| `Outbreak` | Главный класс: реестры, конфиги, пакеты, слушатели шин | [core](Dev-Package-Core) |
| `Config` | Общий конфиг (134 ключа) | [config](Dev-Package-Config) |
| `ClientConfig` | Клиентский конфиг HUD/симптомов (11 ключей) | [config](Dev-Package-Config) |
| `PerformanceBudget` | Бюджет тяжёлых операций в тик | [core](Dev-Package-Core) |
| `DebugLogListener` | Расширенный лог волн | [core](Dev-Package-Core) |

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
| `ZombieCapHandler` | Лимиты зомби | [spawning-and-conversion](Dev-System-Spawning) |
| `NightCrowdHandler` | Ночные толпы | [spawning-and-conversion](Dev-System-Spawning) |
| `BossSpawnHandler` | Боссы, боссбар, трофеи | [spawning-and-conversion](Dev-System-Spawning) |
| `NetherSpawnHandler` | Блокировка спавна враждебных мобов в Нижнем мире | [world](Dev-Package-World) |

## Заражение игроков

| Класс | Роль | Страница |
|---|---|---|
| `PlayerInfectionHandler` | Заражение, прогресс стадий | [infection](Dev-Package-Infection) |
| `InfectionData` | Attachment: стадия, таймеры, дебаффы, счётчик Нижнего мира | [infection](Dev-Package-Infection) |
| `PlayerDebuffHandler` | Дебаффы по волнам | [infection](Dev-Package-Infection) |
| `AntidoteHandler` | Шансы антидота | [infection](Dev-Package-Infection) |
| `InfectionSymptomsHandler` | Клиентские симптомы (клиент) | [client](Dev-Package-Client) |
| `RemoteVillageInfection` | Заражение деревень в чанках | [world](Dev-Package-World) |

## Предметы

| Класс | Роль | Страница |
|---|---|---|
| `MedicalItem` | Базовый предмет лечения | [item](Dev-Package-Item) |
| `MedicalItemEffects` | Эффекты применения | [item](Dev-Package-Item) |
| `AntisepticItem` | Антисептик (4 применения) | [item](Dev-Package-Item) |
| `MedicalInterruptHandler` | Прерывание применения | [item](Dev-Package-Item) |
| `MedicalLootModifier` / `NetherLootModifier` | Глобальные модификаторы лута | [item](Dev-Package-Item) |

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
| `WaveSyncPacket` / `ZombieSyncPacket` / `InfectionSyncPacket` / `EventSyncPacket` | Пакеты сервер→клиент | [networking](Dev-System-Networking) |
| `WaveHUD` / `WaveHUDRenderer` / `WaveHUDPacketHandler` | HUD волны (клиент) | [client](Dev-Package-Client) |
| `EventClientHandler` / `EventClientState` | Эффекты событий (клиент) | [client](Dev-Package-Client) |
| `InfectedZombieClient` / `InfectedZombieRenderer` | Рендер зомби (клиент) | [client](Dev-Package-Client) |

## Прочее

| Класс | Роль | Страница |
|---|---|---|
| `CommandHandler` | Команда `/outbreak` | [core](Dev-Package-Core) |
| `OutbreakSounds` | Звуковые события | [core](Dev-Package-Core) |
| 15 классов `*GameTest` | Тесты (127 методов) | [testing](Dev-Testing) |

## См. также

- [architecture.md](Dev-Architecture)
- `../_meta/inventory.md` — исходник карты
