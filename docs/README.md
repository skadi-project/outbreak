---
title: Outbreak — документация
audience: all
status: draft
source: [README.md, PLAN.md]
updated: 2026-12-05
commit: 78b583c
---

# Outbreak — документация

Wiki-документация мода «Outbreak» (NeoForge 1.21.1, Java 21). Outbreak — зомби-мод с волнами: каждые 10 игровых суток начинается новая волна эпидемии, зомби умнеют и мутируют, а после 100 суток наступает бесконечное Безумие.

## О моде (для игроков и всех)

- [О моде](01-about/overview.md) — концепция, особенности, требования
- [Волны и расписание](01-about/waves.md)
- [Заражённые зомби и виды](01-about/zombies.md)
- [Заражение игрока](01-about/infection.md)
- [Предметы лечения и рецепты](01-about/items-and-recipes.md)
- [События мира](01-about/events.md)
- [Правила мира](01-about/world-rules.md)
- [Глоссарий](01-about/glossary.md)
- [Частые вопросы](01-about/faq.md)

## Руководство игрока

- [Установка](02-player-guide/installation.md)
- [Первые дни](02-player-guide/first-days.md)
- [Как лечиться](02-player-guide/healing-guide.md)
- [Как действовать при событиях](02-player-guide/events-guide.md)
- [Одиночная игра и мультиплеер](02-player-guide/singleplayer-vs-multiplayer.md)
- [Проблемы игрока](02-player-guide/troubleshooting.md)

## Настройка (игроки и администраторы серверов)

- [Настройка мода](03-configuration/overview.md)
- [Клиентский конфиг](03-configuration/client-config.md)
- [Серверный конфиг по разделам](03-configuration/server-config.md)
- [Готовые пресеты](03-configuration/presets.md)
- [Рецепты настроек](03-configuration/recipes-cookbook.md)
- [Админ-команды](03-configuration/commands.md)
- [Датапаки](03-configuration/datapacks.md)
- [Администрирование сервера](03-configuration/server-admin.md)
- [Проблемы настройки](03-configuration/troubleshooting.md)

## Для программистов

- [Раздел для разработчиков](05-developer/overview.md)
- [Начало работы](05-developer/getting-started.md)
- [Архитектура](05-developer/architecture.md)
- [Структура проекта](05-developer/project-structure.md)
- [Карта кода](05-developer/code-map.md)

Пакеты кода: [core](05-developer/packages/core.md) · [config](05-developer/packages/config.md) · [mob](05-developer/packages/mob.md) · [infection](05-developer/packages/infection.md) · [item](05-developer/packages/item.md) · [event](05-developer/packages/event.md) · [world](05-developer/packages/world.md) · [client](05-developer/packages/client.md)

Системы: [волны](05-developer/systems/wave-system.md) · [заражение](05-developer/systems/infection-system.md) · [ИИ зомби](05-developer/systems/zombie-ai.md) · [спавн и замена мобов](05-developer/systems/spawning-and-conversion.md) · [события](05-developer/systems/event-system.md) · [сеть](05-developer/systems/networking.md) · [данные](05-developer/systems/data-and-persistence.md) · [производительность](05-developer/systems/performance.md)

Расширение: [точки расширения](05-developer/extending/extension-points.md) · [новый вид зомби](05-developer/extending/how-to-add-zombie-variant.md) · [новое умение ИИ](05-developer/extending/how-to-add-ai-skill.md) · [новое событие](05-developer/extending/how-to-add-event.md) · [новый предмет и рецепт](05-developer/extending/how-to-add-item-and-recipe.md) · [новый ключ конфига](05-developer/extending/how-to-add-config-option.md) · [звук и перевод](05-developer/extending/how-to-add-sound-and-lang.md) · [мод-дополнение](05-developer/extending/writing-an-addon.md)

Прочее: [тестирование](05-developer/testing.md) · [отладка](05-developer/debugging.md) · [стиль кода](05-developer/code-style.md) · [сборка и публикация](05-developer/build-and-release.md) · [известные проблемы](05-developer/known-issues.md)

## Справочники

- [Конфиг: все ключи](06-reference/config-reference.md)
- [Команды](06-reference/commands-reference.md)
- [Реестр идентификаторов](06-reference/registry-reference.md)
- [События NeoForge](06-reference/events-reference.md)
- [Сетевые пакеты](06-reference/network-reference.md)
- [Файлы данных](06-reference/data-files-reference.md)
- [Ключи локализации](06-reference/lang-keys-reference.md)

## Ключевые факты

| Параметр | Значение |
|---|---|
| Minecraft | 1.21.1 |
| Загрузчик | NeoForge 21.1.268 |
| Java | 21 |
| Версия мода | 1.0.0 |
| ModID | `outbreak` |
| Команда мода | `/outbreak` (уровень оператора) |
