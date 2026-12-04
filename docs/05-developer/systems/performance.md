---
title: Производительность
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/PerformanceBudget.java, src/main/java/com/skadiproject/outbreak/Config.java, AGENTS.md]
updated: 2026-12-05
commit: 301053e
---

# Производительность

Бюджеты, кэши и лимиты — правило 6 AGENTS.md: тяжёлые операции ограничиваются по радиусу и частоте, результаты кэшируются.

## Бюджет перепланирования путей

`PerformanceBudget`: не более `repathBudgetPerTick` (10) вызовов `navigation.moveTo` в тик на сервер. Излишки переносятся на следующий тик — всплесков TPS нет. Все цели ИИ проверяют бюджет перед перепланированием.

## Частотные ограничения (тикеры)

| Операция | Ключ | По умолчанию |
|---|---|---|
| Перепланирование толп/обхода | `crowdRepathTicks` | 20 тиков |
| Поиск хранилищ | `storageRepathTicks` | 60 тиков |
| Задержка перед ломкой | `breakStuckDelayTicks` | 20 тиков |
| Кулдаун стройки | `buildCooldownTicks` | 10 тиков |
| Спавн детёнышей Королевы | `queenSpawnIntervalTicks` | 200 тиков |
| Попытки поиска точки ящика | `supplyDropAttempts` | 20 |

## Лимиты количества

| Лимит | Ключ | По умолчанию |
|---|---|---|
| Зомби на игрока | `maxZombiesPerPlayer` | 100 |
| Зомби в мире | `maxZombiesPerWorld` | 300 |
| Ломающих зомби рядом с игроком | `maxBreakingZombiesPerPlayer` | 8 (радиус 128) |
| Строящих зомби рядом с игроком | `maxBuildingZombiesPerPlayer` | 8 |
| Размер ночной толпы | `nightCrowdBase` + `nightCrowdPerWave` | 10 + 2 |

## Кэши

- `StorageIndex` — позиции хранилищ по чанкам, обновляется событиями `BlockEvent.EntityPlaceEvent`/`BlockDropsEvent`, не сканирует чанки каждые тики.
- `BossSpawnHandler.lastCheckTick` — одна проверка боссов на тик на сервер.
- Боссбары в `ConcurrentHashMap` по entityId.

## Бюджет TPS

Ориентиры: ночные толпы на поздних волнах — главный источник нагрузки. При деградации: уменьшать `maxZombiesPerPlayer`/`nightCrowdBase`, затем `repathBudgetPerTick`. Стресс-проверка — `/outbreak stress 100`. Серверные тесты производительности в GameTest: `MobReplacementGameTest`, `EventSchedulerGameTest`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/PerformanceBudget.java` (100 строк)
- `src/main/java/com/skadiproject/outbreak/StorageIndex.java` — кэш хранилищ
- `src/main/java/com/skadiproject/outbreak/Config.java` — все лимиты

## См. также

- [03-configuration/recipes-cookbook.md](../../03-configuration/recipes-cookbook.md) — «уменьшить нагрузку»
- [zombie-ai.md](zombie-ai.md) — где применяются бюджеты
