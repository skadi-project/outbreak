---
title: Начало работы
audience: developer
status: draft
source: [docs/_meta/ENV.md, build.gradle, gradle.properties]
updated: 2026-12-20
commit: a932512
---

# Начало работы

Как собрать и запустить мод. Подробная инструкция по установке окружения — в `docs/_meta/ENV.md`.

## Требования

| Что | Версия |
|---|---|
| JDK | 21 (обязательно) |
| Gradle | через wrapper (`./gradlew`), 8.8+ |
| NeoForge | 21.1.268 (`gradle.properties: neo_version`) |
| IDE | VS Code или IntelliJ IDEA |

## Сборка

```bash
./gradlew build          # компиляция + jar в build/libs/
./gradlew test           # юнит-тесты (JUnit 5)
./gradlew runGameTestServer  # 469 GameTest, сервер без экрана
```

Готовый jar: `build/libs/outbreak-1.5.0.jar` (имя берётся из `gradle.properties: mod_version`).

## Запуск в игре

```bash
./gradlew runClient      # клиент с модом
./gradlew runServer      # выделенный сервер, папка run/
```

Рабочая папка запусков — `run/` (миры, `config/`, `logs/`).

## Ключевые файлы

- `gradle.properties` — версии (minecraft, neoforge, mod_version).
- `build.gradle` — плагин `net.neoforged.moddev` (ModDevGradle 2.0.149); run-конфигурации создаёт он.
- `src/main/templates/META-INF/neoforge.mods.toml` — метаданные мода (подставляются из gradle.properties).

## См. также

- [Архитектура](Dev-Architecture) — как устроен код
- [Тестирование](Dev-Testing) — тесты
- [Сборка и публикация](Dev-Build-And-Release) — публикация
