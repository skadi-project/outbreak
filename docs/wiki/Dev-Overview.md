---
title: Раздел для разработчиков
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, build.gradle, src/main/java/com/skadiproject/outbreak/TextureRegistry.java]
updated: 2026-12-08
commit: dd85e20
---

# Раздел для разработчиков

Раздел для программистов, которые хотят понять код мода, собрать проект или сделать дополнение.

## Как читать раздел

1. [Начало работы](Dev-Getting-Started) — окружение, сборка, запуск.
2. [Архитектура](Dev-Architecture) — слои и потоки данных.
3. [Структура проекта](Dev-Project-Structure) и [карта кода](Dev-Code-Map) — что где лежит.
4. Пакеты (страницы `Dev-Package-*`) — по странице на логическую группу классов.
5. Системы (страницы `Dev-System-*`) — сквозные описания «как работает X».
6. Внешний вид зомби (страницы `Dev-Model-*`) — текстуры, архетипы, бюджеты, замер FPS.
7. Расширение (страницы `Dev-HowTo-*`) — пошаговые руководства и точки расширения.

## Быстрые факты

- Пакет кода один: `com.skadiproject.outbreak` (+ `entity`).
- Minecraft 1.21.1, NeoForge 21.1.268, Java 21.
- Тесты: 206 методов `@GameTest` в 27 классах `*GameTest` плюс 50 модульных тестов в `scripts/test_*.py`.
- Версия 1.1.0: у каждого зомби своя текстура (39 PNG), геометрия ванильная.
- Версия 1.2.0: вкладка Креатива «Outbreak» и 35 яиц призыва (`CreativeTabContent`, `ZombieEggCatalog`, `ZombieSpawn`).
- Версия 1.2.1: защита Креатива и Наблюдателя (`PlayerProtection`, тип `outbreak:infection`), сброс статики по мирам (`OutbreakStateReset`), лимиты без границ и контроллер плотности (`ZombieLimits`, `ZombieDensityController`), перелив сыворотки, род названий яиц (`CarrierGrammar`).
- Логический исходник: `src/main/java/com/skadiproject/outbreak/` — все классы в одной папке, страницам пакетов соответствуют тематические группы классов, а не физические папки.

## См. также

- [Справочник конфига](Ref-Config) — справочники для быстрого поиска
- [Тестирование](Dev-Testing) — как запускать тесты
