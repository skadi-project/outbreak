---
title: Карта кода
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, docs/_meta/inventory.md]
updated: 2026-12-05
commit: 8f57bb0
---

# Карта кода

Таблица всех публичных классов: пакет (логическая группа) → класс → роль. Источник: `docs/_meta/inventory.md` (инвентаризация).

## Регистрация и конфигурация

| Класс | Роль | Страница пакета |
|---|---|---|
| `Outbreak` | Главный класс: реестры, конфиги, пакеты, слушатели шин | [core](packages/core.md) |
| `Config` | Общий конфиг (134 ключа) | [config](packages/config.md) |
| `ClientConfig` | Клиентский конфиг HUD/симптомов (11 ключей) | [config](packages/config.md) |
| `PerformanceBudget` | Бюджет тяжёлых операций в тик | [core](packages/core.md) |
| `DebugLogListener` | Расширенный лог волн | [core](packages/core.md) |

## Волны

| Класс | Роль | Страница |
|---|---|---|
| `WaveState` | SavedData: волна, сутки, безумие, боссовая волна | [wave-system](systems/wave-system.md) |
| `WaveCalculator` | волна = сутки/10, безумие с 100 суток | [wave-system](systems/wave-system.md) |
| `WaveEvents` / `WaveEventListener` | pub/sub событий волн | [wave-system](systems/wave-system.md) |
| `WaveEventState` | SavedData для тестов | [wave-system](systems/wave-system.md) |
| `WaveEventSubscriber` | Тикер суток и волн | [wave-system](systems/wave-system.md) |
| `WaveStartAnnouncer` | Анонс волны (title+звук) | [event](packages/event.md) |
| `ExistingMobReplacer` | Замена существующих мобов при старте волны | [mob](packages/mob.md) |

## Зомби и ИИ

| Класс | Роль | Страница |
|---|---|---|
| `entity/InfectedZombie` | Сущность заражённого зомби | [mob](packages/mob.md) |
| `ZombieVariant` / `ZombieVariants` | record вида + data-driven реестр (JSON) | [mob](packages/mob.md) |
| `ZombieSkill` / `ZombieSkillManager` | Умения по волнам | [zombie-ai](systems/zombie-ai.md) |
| `VariantAbilities` | Способности видов (Брут, Подрывник и др.) | [zombie-ai](systems/zombie-ai.md) |
| `ZombieBreakBlockGoal` / `ZombieBuildGoal` / `ZombieClimbGoal` / `ZombieCrowdGoal` / `ZombieJumpGoal` / `ZombieStorageGoal` | Цели ИИ | [zombie-ai](systems/zombie-ai.md) |
| `MobOrigins` | Происхождение моба | [mob](packages/mob.md) |

## Спавн и замена

| Класс | Роль | Страница |
|---|---|---|
| `MobReplacementHandler` | Замена спавнящихся мобов, заражение жителей/животных | [spawning-and-conversion](systems/spawning-and-conversion.md) |
| `ZombieCapHandler` | Лимиты зомби | [spawning-and-conversion](systems/spawning-and-conversion.md) |
| `NightCrowdHandler` | Ночные толпы | [spawning-and-conversion](systems/spawning-and-conversion.md) |
| `BossSpawnHandler` | Боссы, боссбар, трофеи | [spawning-and-conversion](systems/spawning-and-conversion.md) |
| `NetherSpawnHandler` | Блокировка спавна враждебных мобов в Нижнем мире | [world](packages/world.md) |

## Заражение игроков

| Класс | Роль | Страница |
|---|---|---|
| `PlayerInfectionHandler` | Заражение, прогресс стадий | [infection](packages/infection.md) |
| `InfectionData` | Attachment: стадия, таймеры, дебаффы, счётчик Нижнего мира | [infection](packages/infection.md) |
| `PlayerDebuffHandler` | Дебаффы по волнам | [infection](packages/infection.md) |
| `AntidoteHandler` | Шансы антидота | [infection](packages/infection.md) |
| `InfectionSymptomsHandler` | Клиентские симптомы (клиент) | [client](packages/client.md) |
| `RemoteVillageInfection` | Заражение деревень в чанках | [world](packages/world.md) |

## Предметы

| Класс | Роль | Страница |
|---|---|---|
| `MedicalItem` | Базовый предмет лечения | [item](packages/item.md) |
| `MedicalItemEffects` | Эффекты применения | [item](packages/item.md) |
| `AntisepticItem` | Антисептик (4 применения) | [item](packages/item.md) |
| `MedicalInterruptHandler` | Прерывание применения | [item](packages/item.md) |
| `MedicalLootModifier` / `NetherLootModifier` | Глобальные модификаторы лута | [item](packages/item.md) |

## События мира

| Класс | Роль | Страница |
|---|---|---|
| `EventState` | SavedData: активные события, бросок шанса | [event](packages/event.md) |
| `SupplyDropHandler` / `SupplyCrateBlock` / `SupplyCrateBlockEntity` | Ящик с припасами | [event](packages/event.md) |
| `BloodMoonHandler` / `BlueMoonHandler` | Луны | [event](packages/event.md) |
| `HordeHandler` | Орда | [event](packages/event.md) |

## Мир

| Класс | Роль | Страница |
|---|---|---|
| `SunRuleHandler` / `SleepRestrictionHandler` | Правила солнца и сна | [world](packages/world.md) |
| `VillageRaidHandler` | Рейды на деревни | [world](packages/world.md) |
| `EndBlockHandler` | Блокировка Энда | [world](packages/world.md) |
| `StorageEvents` / `StorageIndex` | Индекс хранилищ | [world](packages/world.md) |

## Сеть и клиент

| Класс | Роль | Страница |
|---|---|---|
| `WaveSyncPacket` / `ZombieSyncPacket` / `InfectionSyncPacket` / `EventSyncPacket` | Пакеты сервер→клиент | [networking](systems/networking.md) |
| `WaveHUD` / `WaveHUDRenderer` / `WaveHUDPacketHandler` | HUD волны (клиент) | [client](packages/client.md) |
| `EventClientHandler` / `EventClientState` | Эффекты событий (клиент) | [client](packages/client.md) |
| `InfectedZombieClient` / `InfectedZombieRenderer` | Рендер зомби (клиент) | [client](packages/client.md) |

## Прочее

| Класс | Роль | Страница |
|---|---|---|
| `CommandHandler` | Команда `/outbreak` | [core](packages/core.md) |
| `OutbreakSounds` | Звуковые события | [core](packages/core.md) |
| 15 классов `*GameTest` | Тесты (127 методов) | [testing](testing.md) |

## См. также

- [architecture.md](architecture.md)
- [../_meta/inventory.md](../_meta/inventory.md) — исходник карты
