---
title: Раздел для разработчиков
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, build.gradle, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/Limb.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java]
updated: 2026-12-20
commit: a932512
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
- Тесты: 469 методов `@GameTest` в 63 классах `*GameTest`, 36 юнит-тестов JUnit в `src/test` плюс модульные тесты скриптов в `scripts/test_*.py`.
- Версия 1.1.0: у каждого зомби своя текстура (39 PNG), геометрия ванильная.
- Версия 1.2.0: вкладка Креатива «Outbreak» и яйца призыва (`CreativeTabContent`, `ZombieEggCatalog`, `ZombieSpawn`); в 1.5.0 каталог — 43 яйца.
- Версия 1.2.1: защита Креатива и Наблюдателя (`PlayerProtection`, тип `outbreak:infection`), сброс статики по мирам (`OutbreakStateReset`), лимиты без границ и контроллер плотности (`ZombieLimits`, `ZombieDensityController`), перелив сыворотки, род названий яиц (`CarrierGrammar`).
- Версия 1.3.0: авторские текстуры предметов — 8 предметов, слои яйца призыва и иконка вкладки (замена через `scripts/texture_swap.py`, проверка `ResourceTextureTest`).
- Версия 1.4.0: система частей тела — `Limb`, `LimbData` (attachment `limb_data`), `LimbDamageHandler`, `LimbEffectHandler`, `LimbsMedicalEffects`, `LimbSyncPacket`, `LimbHUD`; шина `outbreak:splint`, типы урона `head_trauma`/`bleeding` (см. [систему частей](Dev-System-Limbs)).
- Версия 1.4.1–1.4.4: имена носителей в Jade, дроп кости/паучьего глаза, лечение мобов антидотом и иммунитет, кожа из гнилой плоти, таймеры заражения в HUD, `/outbreakstate`, честный срок событий в тиках, запрет ванильного рейда знамения, шлемы путей заражённой деревни, случайный лут ящика, 8 новых носителей (коды 27–34).
- Версия 1.5.0: служебный релиз — уборка файлов, ревизия `src/` (F01–F08, F10, F13, F14 с регрессионными тестами, безопасные упрощения S01–S05), ревизия документации; по решению владельца в S81.2 задана формула весов лута (F09) и в галерею/модели добавлены 8 носителей 27–34 (F15).
- Логический исходник: `src/main/java/com/skadiproject/outbreak/` — все классы в одной папке, страницам пакетов соответствуют тематические группы классов, а не физические папки.

## См. также

- [Справочник конфига](Ref-Config) — справочники для быстрого поиска
- [Тестирование](Dev-Testing) — как запускать тесты
