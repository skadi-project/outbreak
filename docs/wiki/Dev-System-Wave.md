---
title: Система волн
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveState.java, src/main/java/com/skadiproject/outbreak/WaveCalculator.java, src/main/java/com/skadiproject/outbreak/WaveEventSubscriber.java, src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java]
updated: 2026-12-20
commit: 6ec5598
---

# Система волн

Как считаются сутки, волны и Безумие, и что происходит при смене волны.

## Шаги

1. `WaveEventSubscriber` слушает `ServerTickEvent.Post` на сервере.
2. При смене игрового дня (утро) вызывается пересчёт: `WaveCalculator.calculateWave(day)` — `wave = day / 10` при `day >= 10`, иначе 0; `calculateMadness(day)` — `day >= 100`.
3. Если волна изменилась, `WaveState.setWave(world, wave)` сохраняет данные и уведомляет слушателей (`WaveEvents`).
4. Слушатели: `WaveStartAnnouncer` (title + `wave_siren`), `ExistingMobReplacer` (замена существующих мобов), анонимный слушатель в `Outbreak` (`ZombieSkillManager.onWaveStart` — обновление умений живых зомби), `DebugLogListener`.
5. Клиентам отправляется `WaveSyncPacket` (wave, day, timeToNextWave, madness).

## Расписание

| Сутки | Волна | Что происходит |
|---|---|---|
| 0–9 | 0 | Тихий период (спавн по `spawnChance`) |
| 10–19 | 1 | Замена враждебных мобов, заражение жителей (`infectVillagers`) |
| 20–29 | 2 | Животные (`infectAnimals`), умение дверей |
| … | … | Умения и виды по волнам (см. [zombie-ai](Dev-System-Zombie-AI)) |
| 100+ | 10+ | Безумие: ночные толпы, боссы, максимальные шансы |

`getTimeToNextWave()`: `10 − (day % 10)` дней до следующей волны. Пропустить ночь нельзя: `SleepRestrictionHandler` ограничивает сон, а волны считаются по игровым суткам, а не по реальному времени.

Яйцо призыва создаёт зомби с умениями текущей волны и босса с боссбаром, но номер волны, счётчики и состояние событий не меняет (правило 19): призыв читает `WaveState`, но не пишет в него.

## Безумие

С 100-х суток (`day >= 100`) — постоянный флаг. Действует поверх волны: шансы заражения/дебаффов берут `Madness`-значения, ночные толпы с `nightCrowdStartWave`, боссы на волнах кратных 10. `forcedMadness = true` включает Безумие принудительно с любого дня; `/outbreak madness on|off` — во время игры.

## Хранение

`WaveState` — `SavedData` с именем `outbreak_wave_state`: `day`, `wave`, `madness`, `bossWave`. Состояние общее для мира: всегда читается из Верхнего мира (`overworld`), чтобы загрузка Нижнего мира не сбросила HUD. `WaveEventState` — не SavedData, а статические поля `lastWorld`/`lastDay`/`lastWave` для отслеживания смены суток; сбрасываются в `OutbreakStateReset`.

## Тесты

`EventSchedulerGameTest`, `WaveEventState` (зафиксированное время смены дня для GameTest), `setWaveSilent` — смена волны без событий для тестов.

## Исходники

- `src/main/java/com/skadiproject/outbreak/WaveCalculator.java` — формулы
- `src/main/java/com/skadiproject/outbreak/WaveState.java` — данные и события
- `src/main/java/com/skadiproject/outbreak/WaveEventSubscriber.java` — тикер
- `src/main/java/com/skadiproject/outbreak/WaveEvents.java`, `WaveEventListener.java` — канал слушателей

## См. также

- [Волны](About-Waves) — для игроков
- [Система событий](Dev-System-Events) — события мира
