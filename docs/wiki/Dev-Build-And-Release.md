---
title: Сборка и публикация
audience: developer
status: draft
source: [build.gradle, gradle.properties, CHANGELOG.md, PROGRESS.md]
updated: 2026-12-05
commit: 4521d12
---

# Сборка и публикация

Сборка jar, версии, changelog, публикация.

## Сборка

```bash
./gradlew build
```

Результат: `build/libs/outbreak-1.0.0.jar` (имя = `mod_id` + `mod_version` из `gradle.properties`). В jar включается `LICENSE` (S12.2); файлы `.bbmodel` и кэш datagen исключены.

## Версии

- `gradle.properties: mod_version = 1.0.0` — единый источник версии (jar и `neoforge.mods.toml`, S12.1).
- Обновление версии — один ключ; `neoforge.mods.toml` подставляет из шаблона `src/main/templates/`.

## CHANGELOG.md

По Keep a Changelog: `[Добавлено]`, `[Изменено]`, `[Исправлено]` на версию. Заполняется при каждой фичей/фиксной задаче; при публикации — дата версии.

## Проверка перед релизом

1. `./gradlew build` — зелёный, юнит-тесты пройдены.
2. `./gradlew runGameTestServer` — все GameTest OK.
3. `./gradlew runServer` — сервер стартует без ошибок в логе.
4. `./gradlew runClient` — мод загружается, HUD виден.
5. Jar открывается: `neoforge.mods.toml`, `LICENSE`, ресурсы на месте.

## Публикация

Внешние публикации (Modrinth, CurseForge, GitHub Release) — **только по явному подтверждению человека** (правило 10 AGENTS.md). Технически: jar из `build/libs/` загружается на платформу с описанием из `README.md` и `CHANGELOG.md`; зависимости: NeoForge 21.1.x, Minecraft 1.21.1.

## См. также

- [getting-started.md](Dev-Getting-Started) — окружение
- [testing.md](Dev-Testing) — прогон тестов
