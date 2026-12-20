---
title: Производительность
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/PerformanceBudget.java, src/main/java/com/skadiproject/outbreak/Config.java, AGENTS.md, src/main/java/com/skadiproject/outbreak/TextureFallback.java, src/main/java/com/skadiproject/outbreak/PerfVerdict.java, src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java]
updated: 2026-12-20
commit: d12bc7c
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
| Зомби на игрока | `maxZombiesPerPlayer` | 0 (без лимита) |
| Зомби в мире | `maxZombiesPerWorld` | 0 (без лимита) |
| Цель плотности (ночь) | `densityWaveStart` + `densityWaveIncrement` × (волна − 1 + дни/10) | 100 + 100 × … на игрока |
| Пачка спавна за тик | `spawnBatchMaxPerTick` | 2 |
| Мягкая пауза TPS | `throttleMinTps` / `throttleResumeTps` | 16 / 18 |
| Ломающих зомби рядом с игроком | `maxBreakingZombiesPerPlayer` | 8 (радиус 128) |
| Строящих зомби рядом с игроком | `maxBuildingZombiesPerPlayer` | 8 |
| Размер ночной толпы | `nightCrowdBase` + `nightCrowdPerWave` | 10 + 2 |

## Кэши

- `StorageIndex` — позиции хранилищ по чанкам, обновляется событиями `BlockEvent.EntityPlaceEvent`/`BlockDropsEvent`, не сканирует чанки каждые тики.
- `BossSpawnHandler.lastCheckTick` — одна проверка боссов на тик на сервер.
- Боссбары в `ConcurrentHashMap` по entityId.
- `TextureFallback` — id → готовая или запасная текстура, проверка файла один раз на вид, сброс на перезагрузке ресурсов (см. [производительность внешнего вида](Dev-Model-Performance)).

## Бюджет TPS

Ориентиры: ночные толпы на поздних волнах — главный источник нагрузки. При деградации: уменьшать `densityWaveStart`/`densityWaveIncrement`, `maxZombiesPerPlayer`/`nightCrowdBase`, затем `repathBudgetPerTick`. Стресс-проверка — `/outbreak stress 100`. Серверные тесты производительности в GameTest: `MobReplacementGameTest`, `EventSchedulerGameTest`.

## Клиентский бюджет: внешний вид зомби

Новые текстуры добавляют нагрузку на клиент, а не на сервер. Бюджет и замер
описаны отдельно: [производительность внешнего вида](Dev-Model-Performance).

| Что | Значение |
|---|---|
| Собственных кубов | 0 (геометрия ванильная) |
| Стоимость на вид | один проход рендера той же модели (7 кубов) |
| Слои | + проход `renderToBuffer` только у видов со слоем |
| Бюджет потери FPS | ≤ 15% (`maxFpsDropPercent`) |
| Факт (RTX 5060, 100 зомби) | 8,9% |

Главная ловушка, найденная замером: проверка существования файла текстуры в
`getTextureLocation` открывала PNG на каждый кадр для каждого зомби — потеря
39% FPS. Лечение — кэш решения в `TextureFallback` (проверка один раз на id,
сброс при перезагрузке ресурсов). GameTest `cacheAvoidsRepeatedFileChecks`
проверяет, что 1000 вызовов стоят ноль файловых операций.

Замер с клиента: `/outbreak perf measure <сек>` при включённых и выключенных
моделях (`/outbreak perf models on|off`), вердикт — `PerfVerdict`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/PerformanceBudget.java`
- `src/main/java/com/skadiproject/outbreak/StorageIndex.java` — кэш хранилищ
- `src/main/java/com/skadiproject/outbreak/Config.java` — все лимиты

## См. также

- [Рецепты настроек](Config-Cookbook) — «уменьшить нагрузку»
- [ИИ зомби](Dev-System-Zombie-AI) — где применяются бюджеты
- [Производительность внешнего вида](Dev-Model-Performance) — замеры FPS и бюджет текстур
