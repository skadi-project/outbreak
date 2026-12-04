---
title: Пакет world
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/SunRuleHandler.java, src/main/java/com/skadiproject/outbreak/SleepRestrictionHandler.java, src/main/java/com/skadiproject/outbreak/VillageRaidHandler.java, src/main/java/com/skadiproject/outbreak/EndBlockHandler.java, src/main/java/com/skadiproject/outbreak/StorageEvents.java, src/main/java/com/skadiproject/outbreak/StorageIndex.java, src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java]
updated: 2026-12-05
commit: 4521d12
---

# Пакет world

Правила мира: солнце, сон, деревни, измерения, индекс хранилищ.

## Назначение

Общие правила, меняющие ванильное поведение мира при эпидемии.

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `SunRuleHandler` | Солнце не сжигает заражённых зомби | `onEntityTickPre` (`EntityTickEvent.Pre`) |
| `SleepRestrictionHandler` | Ограничение сна | `onCanPlayerSleep` |
| `VillageRaidHandler` | Ночные рейды на деревни: спавн зомби у POI деревни, если игрок рядом | `onServerTick` |
| `RemoteVillageInfection` | Заражение деревень в загруженных чанках без игроков | `onChunkLoad`, `onServerTick` |
| `EndBlockHandler` | Блокировка Энда: портал и телепорт по измерению | `onTravelToDimension`, `onRightClickBlock` |
| `NetherSpawnHandler` | Спавн заражённых в Нижнем мире | `onFinalizeSpawn` |
| `StorageEvents` / `StorageIndex` | Индекс позиций хранилищ (чанк → позиции) для цели `ZombieStorageGoal` | `onBlockPlace`, `onBlockDrops` |

## Как это работает

Рейды: игрок в радиусе `villageRaidPlayerRadius` от POI деревни ночью → спавн `villageRaidBase + villageRaidPerWave * волна` зомби; жители в радиусе `villageRaidProtectRadius` от игрока защищены от заражения. Энд: `endBlocked` блокирует `EntityTravelToDimensionEvent` и клик по Энд-порталу. Стержни ифрита — только из сундуков крепостей (`NetherLootModifier`), ванильный дроп блейзов сохраняется.

## Данные

`StorageIndex` — кэш в памяти, восстанавливается при сканировании чанков; в NBT не пишется.

## Конфиг

`villageRaidsEnabled`, `villageRaidStartWave`, `villageRaidPlayerRadius`, `villageRaidProtectRadius`, `villageRaidBase`, `villageRaidPerWave`, `endBlocked`, `endermanPearlCount`, `endermanPearlChance`, `netherBlazeRodCount`, `netherInfectionThresholdMinutes` (счётчик ведёт `InfectionData`).

## Как расширять

Новое правило мира — новый `@EventBusSubscriber`-класс с обработчиками нужных событий; конфиг-ключи — по [how-to-add-config-option](../extending/how-to-add-config-option.md).

## Подводные камни

- Индекс хранилищ живёт до выгрузки чанка; цель ИИ проверяет актуальность перед использованием.
- Защита жителей работает только при рядом стоящем игроке — это поведение из PLAN.md (раздел 9).

## Тесты

`VillageRaidGameTest`, `VillagerProtectionGameTest`, `RemoteVillageGameTest`, `EndBlockGameTest`, `NetherGameTest`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/SunRuleHandler.java`, `SleepRestrictionHandler.java`
- `src/main/java/com/skadiproject/outbreak/VillageRaidHandler.java`, `RemoteVillageInfection.java`
- `src/main/java/com/skadiproject/outbreak/EndBlockHandler.java`, `NetherSpawnHandler.java`
- `src/main/java/com/skadiproject/outbreak/StorageEvents.java`, `StorageIndex.java`
