---
title: Раздел для разработчиков
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, build.gradle]
updated: 2026-12-05
commit: e14cffc
---

# Раздел для разработчиков

Раздел для программистов, которые хотят понять код мода, собрать проект или сделать дополнение.

## Как читать раздел

1. [Начало работы](getting-started.md) — окружение, сборка, запуск.
2. [Архитектура](architecture.md) — слои и потоки данных.
3. [Структура проекта](project-structure.md) и [карта кода](code-map.md) — что где лежит.
4. Пакеты (`packages/`) — по странице на логическую группу классов.
5. Системы (`systems/`) — сквозные описания «как работает X».
6. Расширение (`extending/`) — пошаговые руководства и точки расширения.

## Быстрые факты

- Пакет кода один: `com.skadiproject.outbreak` (+ `entity`).
- Minecraft 1.21.1, NeoForge 21.1.268, Java 21.
- Тесты: 127 методов `@GameTest` в 15 классах `*GameTest`.
- Логический исходник: `src/main/java/com/skadiproject/outbreak/` — все классы в одной папке, страницам пакетов соответствуют тематические группы классов, а не физические папки.

## См. также

- [06-reference/](../06-reference/config-reference.md) — справочники для быстрого поиска
- [testing.md](testing.md) — как запускать тесты
