---
title: Система заражения
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java, src/main/java/com/skadiproject/outbreak/InfectionData.java, src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java, src/main/java/com/skadiproject/outbreak/AntidoteHandler.java]
updated: 2026-12-05
commit: 4521d12
---

# Система заражения

Сквозное описание: источники → стадии → симптомы → лечение → превращение.

## Источники

| Источник | Шанс | Код |
|---|---|---|
| Удар `InfectedZombie` | линейно `infectionHitChanceWave1` (3%) → `Wave9` (20%); в Безумии `infectionHitChanceMadness` (30%) | `PlayerInfectionHandler.onLivingDamage` (`LivingDamageEvent.Pre`) |
| Сырое заражённое мясо | `infectedMeatInfectionChance` (50%) | `onEatInfectedMeat` (`LivingEntityUseItemEvent.Finish`) |
| Нижний мир | накопление `netherInfectionThresholdMinutes` реальных минут → стадия 1; счётчик убывает в Верхнем мире | тикер `PlayerInfectionHandler` |
| Смерть рядом с заражённым (виральная передача) | `viralChance` в радиусе `viralRadius` | `onLivingDeath` |
| `playerImmunity = true` | отключает заражение игроков | переключатель |

## Стадии

3 стадии (`InfectionData.MAX_STAGE = 3`). Длительность одной — `infectionStageSeconds` (по умолчанию 300 с), тикер `onServerTickPost` уменьшает `stageTicksLeft`; при нуле — стадия +1, сообщение игроку и `InfectionSyncPacket.send`.

## Дебаффы (от ударов, отдельный трек)

Шанс по волнам: `debuffHitChanceWave1` (5%) → `Wave9` (50%) → Безумие (60%). Пулы растут с волнами (`PlayerDebuffHandler`):

| Волны | Пул |
|---|---|
| 1+ | Слабость, Медлительность |
| середина | + Тошнота, Усталость |
| поздние | + Голод, Слепота |
| Безумие | + Иссушение |

Ограничение `maxDebuffs` (5); Слепота/Тошнота — длительность из конфига, остальное — до лечения. `DebuffEntry(effectId, amplifier, durationTicks)` хранится в `InfectionData`.

## Лечение

| Предмет | Эффект |
|---|---|
| Шприц с антидотом | шанс `cureChanceStage1/2/3` (100/75/50%); можно на другого игрока |
| Бинт | снимает один лёгкий дебафф + Иссушение |
| Таблетки | снимают Тошноту, Голод, Слепоту |
| Аптечка | все дебаффы + `medkitHealAmount` (6.0 = 3 сердца) |
| Редкая сыворотка | гарантированная очистка любой стадии |

## Превращение и смерть

После 3-й стадии игрок погибает (`onLivingDeath` — виртуальная передача заражения окружающим). Данные без `copyOnDeath`: возрождение — здоровым (PLAN.md раздел 6).

## Шины и потоки

Всё на серверной шине; на клиент — только `infection_sync` (номер стадии), который двигает `InfectionSymptomsHandler` (сердцебиение, затемнение). `infectionDisplay`, `infectionDecay`, `maxInfection` — базовые ключи ранних этапов.

## Исходники

- `src/main/java/com/skadiproject/outbreak/InfectionData.java`
- `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java`
- `src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java`
- `src/main/java/com/skadiproject/outbreak/AntidoteHandler.java`
- `src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java`

## См. также

- [01-about/infection.md](../../01-about/infection.md) — для игроков
- [02-player-guide/healing-guide.md](../../02-player-guide/healing-guide.md)
