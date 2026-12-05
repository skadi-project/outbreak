---
title: Структура проекта
audience: developer
status: draft
source: [build.gradle, gradle.properties, src/main/resources, README.md]
updated: 2026-12-05
commit: d3cece3
---

# Структура проекта

Дерево репозитория верхнего уровня.

```
outbreak/
├── build.gradle            сборка (ModDevGradle), run-конфигурации
├── gradle.properties       версии: minecraft 1.21.1, neo 21.1.268, mod_version 1.0.0
├── settings.gradle
├── gradlew, gradle/        Gradle wrapper
├── src/main/               исходники мода
│   ├── java/com/skadiproject/outbreak/   весь код (+ entity/)
│   ├── resources/          assets/ и data/ (см. data-files-reference)
│   └── templates/          neoforge.mods.toml с подстановками
├── src/test/java/java/     юнит-тесты (JUnit 5)
├── run/                    рабочая папка запусков: миры, config/, logs/
├── docs/                   эта wiki-документация
├── scripts/                docs_check.py, progress.py — служебные скрипты
├── checks/                 чек-листы ручных проверок (CHECK-*.md)
├── reports/                отчёты о проблемах (BUG-*/)
├── PLAN.md                 требования к моду (источник замысла)
├── AGENT_PLAN.md           план работы ИИ-агента, этапы S0–S12
├── AGENTS.md               промт агенту-разработчику
├── DOCS_AGENT.md           инструкция агенту-документатору
├── PROGRESS.md             журнал разработки
├── ROADMAP.md              чек-лист этапов
├── README.md               витрина проекта
├── ENV.md                  настройка окружения разработки
├── CHANGELOG.md            изменения по версиям
└── LICENSE                 MIT
```

## src/main/java/com/skadiproject/outbreak/

Все классы в одной папке, кроме `entity/InfectedZombie.java`. Тематические группы (им соответствуют страницы `packages/`): регистрация и конфиг (`Outbreak`, `Config`, `ClientConfig`), волны (`Wave*`), заражение (`*Infection*`, `InfectionData`, `AntidoteHandler`, `PlayerDebuffHandler`), предметы (`Medical*`, `AntisepticItem`), события мира (`Event*`, `Supply*`, `*Moon*`, `Horde*`), ИИ зомби (`Zombie*Goal`, `ZombieSkill*`, `VariantAbilities`), спавн (`MobReplacement*`, `ZombieCap*`, `ExistingMobReplacer`, `MobOrigins`), мир (`SunRule*`, `SleepRestriction*`, `VillageRaid*`, `RemoteVillage*`, `EndBlock*`, `Nether*`, `Storage*`), сеть (`*Packet`), клиент (`WaveHUD*`, `EventClient*`, `InfectedZombie*Renderer`, `InfectionSymptoms*`), тесты (`*GameTest`).

## См. также

- [code-map.md](Dev-Code-Map) — класс → роль
- [getting-started.md](Dev-Getting-Started) — сборка
