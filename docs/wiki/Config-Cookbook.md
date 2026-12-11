---
title: Рецепты настроек
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java]
updated: 2026-12-11
commit: a9f2644
---

# Рецепты настроек

Типовые задачи: какой ключ изменить в `config/outbreak-common.toml` и на что. Все ключи существуют в коде; значения по умолчанию смотрите в [справочнике конфига](Ref-Config).

## Волны каждые 5 суток

Расписание волны зашито в `WaveCalculator`: волна = сутки / 10, изменить интервал конфигом нельзя. Обходные пути:

- Команда `/outbreak wave next` — переключить волну вручную.
- `/outbreak day <N>` — перескочить сутки (волна пересчитается).

## Отключить Кровавую луну

```toml
eventBloodMoonBase = 0
```

Событие не будет запускаться случайно; вручную его всё ещё можно вызвать командой `/outbreak event start blood_moon`. Аналогично для остальных событий (`eventBlueMoonBase`, `eventHordeBase`, `eventFogBase`, `eventSupplyDropBase`).

## Уменьшить нагрузку на слабом сервере

```toml
repathBudgetPerTick = 5
maxBreakingZombiesPerPlayer = 4
maxBuildingZombiesPerPlayer = 4
maxZombiesPerPlayer = 50
maxZombiesPerWorld = 150
crowdRepathTickticks
```

Последняя строка — ошибка, правильный ключ:

```toml
crowdRepathTicks = 40
storageRepathTicks = 120
```

Также снижают нагрузку меньшие `spawnChance` и `nightCrowdBase`.

## Сделать заражение реже

```toml
infectionHitChanceWave1 = 1.0
infectionHitChanceWave9 = 10.0
infectedMeatInfectionChance = 20.0
netherInfectionThresholdMinutes = 40
```

Побочный эффект: антидоты и шприцы станут менее востребованными.

## Отключить систему частей тела (1.4)

```toml
[limb]
enabled = false
```

Урон не распределяется по частям, эффекты и модификаторы снимаются, HUD-силуэт перестаёт обновляться (скрыть его можно клиентским `limbHudEnabled = false`). Мягче варианты: `headBreakFatal = false` (голова не убивает), `naturalRegenPerMinute = 6.0` (быстрая регенерация раненых частей), `bleedDamage = 0` (кровотечение без урона). Пресеты — [Пресеты](Config-Presets).

## Запретить зомби ломать обсидиан

Обсидиан уже в `protectedBlocks`. Чтобы запретить ломать больше блоков, добавьте ID в список:

```toml
protectedBlocks = ["minecraft:bedrock", "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:end_portal_frame", "minecraft:end_portal", "minecraft:nether_portal", "minecraft:reinforced_deepslate", "minecraft:command_block", "minecraft:barrier", "minecraft:portal", "minecraft:iron_block", "minecraft:iron_door"]
```

Побочный эффект: защита не снимается даже в Безумии (см. комментарий в конфиге).

## Выключить рейды на деревни

```toml
villageRaidsEnabled = false
```

## Протестировать волну без ожидания

Команды оператора: `/outbreak wave 10` (боссовая волна), `/outbreak day 100` (Безумие), `/outbreak stress 50` (стресс-тест), `/outbreak event start horde`. Подробно: [команды](Config-Commands). Для ещё более быстрых проверок:

```toml
infectionStageSeconds = 60
debug = true
```

## См. также

- [Пресеты](Config-Presets) — готовые наборы
- [Справочник конфига](Ref-Config)
