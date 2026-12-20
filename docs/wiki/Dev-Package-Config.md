---
title: Пакет config
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/ClientConfig.java]
updated: 2026-12-20
commit: d12bc7c
---

# Пакет config

Модифицированный `ModConfigSpec`-конфиг мода: все игровые числа вынесены из кода (правило 4 AGENTS.md).

## Назначение

Два спецификации NeoForge: общий (COMMON, `Config`) и клиентский (CLIENT, `ClientConfig`).

## Ключевые классы

| Класс | Роль | Важные члены |
|---|---|---|
| `Config` | 204 ключа геймплея (включая секции `[cure]`, `[drops]`, `[limb]` из 19 ключей и ключи внешнего вида/лимитов) | `SPEC`, статические `*Value`-поля |
| `ClientConfig` | 18 ключей HUD, таймеров заражения, симптомов, внешнего вида и силуэта частей | `SPEC` |

## Как это работает

`BUILDER.comment(...).define...("ключ", дефолт[, диапазон])` — значения по умолчанию и диапазоны заданы в коде и проверяются NeoForge. Регистрация: `modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC)` и `CLIENT` в конструкторе `Outbreak`. Событие `ModConfigEvent` в `Config.onModConfigEvent` пока пустое — перечитывающие системы берут значения через `Config.KEY.get()` в момент использования, поэтому `/outbreak reload` работает без обработчиков.

## Данные

Файлы `config/outbreak-common.toml` (один на запуск; ключи без точки лежат в корне, а `cure.*`, `drops.*`, `limb.*` — в секциях `[cure]`, `[drops]`, `[limb]`) и `config/outbreak-client.toml`.

Клиентские ключи таймеров: `infectionTimerEnabled`, `infectionTimerNetherOnly`; внешнего вида: `customModels`, `modelGlow`, `customZombieVillager`, `maxFpsDropPercent`. `customModels` и `modelGlow` читаются рендерером на каждом кадре, поэтому `false` действует сразу после переключения. Полные таблицы — [справочник конфига](Ref-Config).

## Как расширять

[how-to-add-config-option](Dev-HowTo-Config-Option): добавить поле в `Config` с комментарием и диапазоном.

## Подводные камни

- `ConfigValue.get()` нельзя вызывать на клиенте для COMMON-конфига при параллельной загрузке — обращайтесь только из серверного потока.
- Списки (`defineList`) и строки (`define`) без диапазона: валидация только по типу.

## Тесты

`DimensionConfigGameTest` — конфиг измерений; `ErrorHandlingGameTest` — устойчивость к некорректным значениям.

## Исходники

- `src/main/java/com/skadiproject/outbreak/Config.java`
- `src/main/java/com/skadiproject/outbreak/ClientConfig.java`

## Лимиты

Девять ключей добавлены в `Config.java` (без верхних границ, `0` = без лимита):

- `limitsWarnThreshold` — порог предупреждения;
- `spawnBatchMaxPerTick` — размер пачки контроллера;
- `throttleEnabled`, `throttleMinTps`, `throttleResumeTps` — мягкая пауза роста;
- `densityWaveStart`, `densityWaveIncrement`, `densityDayMultiplier` — ночная цель плотности вокруг игрока и дневная доля;
- `perfTpsTarget` — цель производительности для отчётов.

Предупреждения о больших значениях — `Config.warnLargeLimits()` на `ModConfigEvent.Loading` и `Reloading`. Класс `Config` подписан на шину `@EventBusSubscriber(modid = Outbreak.MODID)` и слушает `ModConfigEvent.Loading`/`Reloading`; событие само направляется на мод-шину по типу `IModBusEvent` (явный `bus = Bus.MOD` не нужен и удалён в 1.5.0).

Семантика лимитов вынесена в `ZombieLimits`: `perPlayer`, `perWorld`, `remainingForPlayer`, `remainingInWorld`, `budgetOrUnlimited`, `effective`, `display`. Ключевое правило: `0` = «без лимита», а не «ноль зомби».
