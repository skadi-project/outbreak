---
title: Пакет config
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/ClientConfig.java]
updated: 2026-12-11
commit: 8c8e1a0
---

# Пакет config

Модифицированный `ModConfigSpec`-конфиг мода: все игровые числа вынесены из кода (правило 4 AGENTS.md).

## Назначение

Два спецификации NeoForge: общий (COMMON, `Config`) и клиентский (CLIENT, `ClientConfig`).

## Ключевые классы

| Класс | Роль | Важные члены |
|---|---|---|
| `Config` | 181 ключ геймплея (1.4: +секция `[limb]`, 19 ключей) | `SPEC`, статические `*Value`-поля |
| `ClientConfig` | 16 ключей HUD, симптомов, внешнего вида и силуэта частей | `SPEC` |

## Как это работает

`BUILDER.comment(...).define...("ключ", дефолт[, диапазон])` — значения по умолчанию и диапазоны заданы в коде и проверяются NeoForge. Регистрация: `modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC)` и `CLIENT` в конструкторе `Outbreak`. Событие `ModConfigEvent` в `Config.onModConfigEvent` пока пустое — перечитывающие системы берут значения через `Config.KEY.get()` в момент использования, поэтому `/outbreak reload` работает без обработчиков.

## Данные

Файл `config/outbreak-common.toml` (один на запуск, без секций — все ключи в корне) и `config/outbreak-client.toml`.

Клиентские ключи внешнего вида (1.1): `customModels`, `modelGlow`, `customZombieVillager`, `maxFpsDropPercent`. `customModels` и `modelGlow` читаются рендерером на каждом кадре, поэтому `false` действует сразу после переключения. Полные таблицы — [справочник конфига](Ref-Config).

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

## Лимиты (1.2.1)

Девять ключей добавлены в `Config.java` (без верхних границ, `0` = без лимита):

- `limitsWarnThreshold` — порог предупреждения;
- `spawnBatchMaxPerTick` — размер пачки контроллера;
- `throttleEnabled`, `throttleMinTps`, `throttleResumeTps` — мягкая пауза роста;
- `densityBase`, `densityPerWave` — цель плотности вокруг игрока;
- `perfTpsTarget` — цель производительности для отчётов.

Предупреждения о больших значениях — `Config.warnLargeLimits()` на `ModConfigEvent.Loading` и `Reloading`. Класс `Config` подписан на шину как `MOD`; до 1.2.1 подписки не было, и обработчик конфига не вызывался никогда.

Семантика лимитов вынесена в `ZombieLimits`: `perPlayer`, `perWorld`, `remainingForPlayer`, `remainingInWorld`, `budgetOrUnlimited`, `effective`, `display`. Ключевое правило: `0` = «без лимита», а не «ноль зомби».
