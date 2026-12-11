---
title: Готовые пресеты
audience: admin
status: reviewed
source: [src/main/java/com/skadiproject/outbreak/Config.java]
updated: 2026-12-11
commit: a9f2644
---

# Готовые пресеты

Готовые блоки значений для `config/outbreak-common.toml`. Каждый ключ существует в коде (`Config.java`), значения в допустимых диапазонах. Вставляйте строки в файл вместо существующих. Большинство ключей лежит в одной таблице верхнего уровня, но ключи `cure.*`, `drops.*` и секция `[limb]` (1.4) — в своих секциях TOML: в примерах это показано.

## Как вернуть значения по умолчанию

Удалите `config/outbreak-common.toml` и перезапустите игру/сервер — мод создаст файл со значениями по умолчанию из кода. Либо просто удалите добавленные строки.

## Лёгкий

Длинные волны (каждые 20 суток через `/outbreak day` не настроить — расписание фиксировано 10 сутками в `WaveCalculator`; смягчаем через шансы и силу зомби).

```toml
spawnChance = 2
maxZombiesPerPlayer = 50
maxZombiesPerWorld = 150
infectionHitChanceWave1 = 1.0
infectionHitChanceWave9 = 8.0
infectionHitChanceMadness = 12.0
debuffHitChanceWave1 = 2.0
debuffHitChanceWave9 = 25.0
debuffHitChanceMadness = 30.0
variantHealthScale = 0.7
variantDamageScale = 0.7
nightCrowdBase = 5
nightCrowdPerWave = 1
eventBloodMoonBase = 2
eventHordeBase = 2
```

## Обычный

Значения по умолчанию — файл, созданный модом, уже им равен. Ничего менять не нужно.

## Хардкор

```toml
spawnChance = 15
maxZombiesPerPlayer = 150
maxZombiesPerWorld = 500
infectionHitChanceWave1 = 6.0
infectionHitChanceWave9 = 30.0
infectionHitChanceMadness = 45.0
debuffHitChanceWave1 = 10.0
debuffHitChanceWave9 = 60.0
debuffHitChanceMadness = 75.0
variantHealthScale = 1.5
variantDamageScale = 1.5
nightCrowdBase = 15
nightCrowdPerWave = 3
eventChancePerWave = 3
eventChanceMax = 60
bloodMoonHealthMult = 2.0
bloodMoonDamageMult = 2.0
villageRaidsEnabled = true

[limb]
transferFactor = 1.5
maxHpHead = 40
bleedDamage = 2.0
```

## Тестовый

Быстрая проверка механик: боссы и Безумие доступны сразу через команды, лимиты малы.

```toml
spawnChance = 100
maxZombiesPerPlayer = 30
maxZombiesPerWorld = 100
infectionStageSeconds = 60
nightCrowdStartWave = 2
debug = true
```

С командами: `/outbreak day 100` (Безумие), `/outbreak wave 10` (босс), `/outbreak stress 50`.

## См. также

- [Справочник конфига](Ref-Config)
- [Рецепты настроек](Config-Cookbook)
