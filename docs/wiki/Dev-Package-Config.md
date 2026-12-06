---
title: Пакет config
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/ClientConfig.java]
updated: 2026-12-07
commit: 13088df
---

# Пакет config

Модифицированный `ModConfigSpec`-конфиг мода: все игровые числа вынесены из кода (правило 4 AGENTS.md).

## Назначение

Два спецификации NeoForge: общий (COMMON, `Config`) и клиентский (CLIENT, `ClientConfig`).

## Ключевые классы

| Класс | Роль | Важные члены |
|---|---|---|
| `Config` | 138 ключей геймплея | `SPEC`, статические `*Value`-поля |
| `ClientConfig` | 12 ключей HUD, симптомов и внешнего вида | `SPEC` |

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
