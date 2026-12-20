---
title: Структура проекта
audience: developer
status: draft
source: [build.gradle, gradle.properties, src/main/resources, README.md, src/main/java/com/skadiproject/outbreak/TextureRegistry.java]
updated: 2026-12-08
commit: 2874a98
---

# Структура проекта

Дерево репозитория верхнего уровня.

```
outbreak/
├── build.gradle            сборка (ModDevGradle), run-конфигурации
├── gradle.properties       версии: minecraft 1.21.1, neo 21.1.268, mod_version 1.3.0
├── scripts/creative_inventory.py  сверка кода, ресурсов и каталога вкладки
├── scripts/texture_swap.py        замена текстур 1.3.0 (inventory, check-files, preview, provenance, sheet, confirm, apply, verify)
├── settings.gradle
├── gradlew, gradle/        Gradle wrapper
├── src/main/               исходники мода
│   ├── java/com/skadiproject/outbreak/   весь код (+ entity/)
│   ├── resources/          assets/ и data/ (см. data-files-reference)
│   └── templates/          neoforge.mods.toml с подстановками
├── src/test/java/          юнит-тесты (JUnit 5, 36 тестов, включая ResourceTextureTest)
├── run/                    рабочая папка запусков: миры, config/, logs/
├── docs/                   документация: wiki/, _meta/ (служебное), textures/ (рабочие документы замены текстур 1.3.0)
├── scripts/                docs_check.py, progress.py — служебные скрипты; генераторы внешнего вида и их тесты (test_*.py)
├── checks/                 чек-листы ручных проверок (CHECK-*.md)
├── reports/                отчёты о проблемах (BUG-*/)
├── PLAN.md                 требования к моду (источник замысла)
├── AGENT_PLAN.md           план работы ИИ-агента, этапы S0–S12
├── AGENTS.md               промт агенту-разработчику
├── DOCS_AGENT.md      инструкция агенту-документатору
├── PROGRESS.md             журнал разработки
├── ROADMAP.md              чек-лист этапов
├── README.md               витрина проекта
├── docs/_meta/ENV.md             настройка окружения разработки
├── CHANGELOG.md            изменения по версиям
├── docs/_meta/PERF.md            замер производительности релиза 1.3.0 (вес текстур)
└── LICENSE                 MIT
```

## src/main/java/com/skadiproject/outbreak/

Все классы в одной папке, кроме `entity/InfectedZombie.java`. Тематические группы (им соответствуют страницы `Dev-Package-*`): регистрация и конфиг (`Outbreak`, `Config`, `ClientConfig`), волны (`Wave*`), заражение (`*Infection*`, `InfectionData`, `AntidoteHandler`, `PlayerDebuffHandler`), предметы (`Medical*`, `AntisepticItem`), события мира (`Event*`, `Supply*`, `*Moon*`, `Horde*`), ИИ зомби (`Zombie*Goal`, `ZombieSkill*`, `VariantAbilities`, `AbilityState`), спавн (`MobReplacement*`, `ZombieCap*`, `ExistingMobReplacer`, `MobOrigins`, `ZombieDimensions`), мир (`SunRule*`, `SleepRestriction*`, `VillageRaid*`, `RemoteVillage*`, `EndBlock*`, `Nether*`, `Storage*`), сеть (`*Packet`), клиент (`WaveHUD*`, `EventClient*`, `InfectedZombie*Renderer`, `InfectionSymptoms*`, `*Layer`, `ClientPerfHandler`), внешний вид (`TextureRegistry`, `TextureFallback`, `ModelGallery`), тесты (`*GameTest`).

## См. также

- [Карта кода](Dev-Code-Map) — класс → роль
- [Начало работы](Dev-Getting-Started) — сборка
