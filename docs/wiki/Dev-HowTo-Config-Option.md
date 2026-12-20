---
title: Как добавить ключ конфига
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/ClientConfig.java]
updated: 2026-12-20
commit: d12bc7c
---

# Как добавить ключ конфига

Цель: новое число/флаг/список в конфиге вместо магического числа в коде (правило 4 AGENTS.md). Время: ~10 минут.

## Шаг 1. Поле в спецификации

Серверный конфиг — `Config.java`, клиентский — `ClientConfig.java`. Образец:

```java
// Комментарий с целью ключа и ссылкой на задачу
public static final ModConfigSpec.DoubleValue WALKER_ARMOR = BUILDER
        .comment("Extra armor of a walker zombie.")
        .defineInRange("walkerArmor", 2.0, 0.0, 30.0);
```

Виды: `define` (Boolean/String), `defineInRange` (Int/Double), `defineList`/`defineListAllowEmpty` (списки строк).

Правила:

- Имя ключа — camelCase, совпадает с читаемым из TOML.
- Значение по умолчанию — из таблицы 0.3 активного `agent/AGENT_PLANv1_5_0.md` (или обоснованное новое).
- Диапазон обязателен для чисел — NeoForge валидирует и подставляет дефолт вне диапазона.
- Комментарий `.comment(...)` попадает в TOML-файл.

## Шаг 2. Чтение

Всегда через `Config.WALKER_ARMOR.get()` в момент использования (не кэшируйте значение в статическом поле — тогда `/outbreak reload` не подхватит изменение). Общий конфиг читается только на сервере.

## Шаг 3. Документация

Добавьте ключ в [справочник конфига](Ref-Config) (таблица соответствующего конфига) и, по смыслу, в [серверный конфиг](Config-Server).

> **Не проверено сборкой.** Шаги руководства не проверялись отдельной сборкой в 1.5.0.

## Проверка

```bash
./gradlew build
```

Запуск: ключ появится в `config/outbreak-common.toml` со значением по умолчанию; измените значение, `/outbreak reload`, убедитесь, что поведение изменилось.

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| Значение «сбрасывается» | Вне диапазона `defineInRange` | Проверьте диапазон |
| reload не работает | Значение закэшировано в статике | Читайте через `.get()` |
| Ключ не появился в файле | Опечатка в регистрации или конфиг не пересоздан | Удалите TOML-файл, перезапустите |

## См. также

- [Справочник конфига](Ref-Config)
- [Обзор конфигов](Config-Overview)
