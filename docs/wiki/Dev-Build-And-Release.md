---
title: Сборка и публикация
audience: developer
status: draft
source: [build.gradle, gradle.properties, CHANGELOG.md, PROGRESS.md, src/main/java/com/skadiproject/outbreak/TextureRegistry.java]
updated: 2026-12-10
commit: 11f2fbe
---

# Сборка и публикация

Сборка jar, версии, changelog, публикация.

## Сборка

```bash
./gradlew build
```

Результат: `build/libs/outbreak-1.3.1.jar` (имя = `mod_id` + `mod_version` из `gradle.properties`). В jar включается `LICENSE` (S12.2); файлы `.bbmodel` и кэш datagen исключены.
Релиз 1.1.0: jar 496 КБ, 297 файлов, 39+17+5 текстур внутри, исходники генератора не входят (S20.2). Релиз 1.2.0: jar 531 КБ, 318 файлов (плюс вкладка, текстура мяса, пара текстур яйца и переводы яиц).
Релиз 1.2.1: jar 399 КБ, 119 классов — GameTest-классы и структуры тестов исключены из релизной сборки (`jar { exclude '**/*GameTest*.class' }`), тег `v1.2.1`. Релиз 1.3.0: jar 391 КБ, 297 файлов — текстуры 8 предметов и слоёв яйца призыва заменены на авторские (10 PNG 16×16, без анимаций), генераторы `scripts/textures/` в сборку не входили и удалены из репозитория; игровые правила не менялись, вес текстур +885 байт (замер в `PERF.md`). Релиз 1.3.1: jar 408 КБ, 305 файлов, 123 класса — контентный релиз (дроп носителей, лечение мобов, кожа, лут данжей); идентификаторы не менялись, вложение иммунитета сериализуемо, старые миры 1.0.0–1.3.0 открываются без конвертации.

## Версии

- `gradle.properties: mod_version = 1.3.0` — единый источник версии (jar и `neoforge.mods.toml`, S12.1).
- Обновление версии — один ключ; `neoforge.mods.toml` подставляет из шаблона `src/main/templates/`.

## CHANGELOG.md

По Keep a Changelog: `[Добавлено]`, `[Изменено]`, `[Исправлено]` на версию. Заполняется при каждой фичей/фиксной задаче; при публикации — дата версии.

## Проверка перед релизом

1. `./gradlew build` — зелёный, юнит-тесты пройдены.
2. `./gradlew runGameTestServer` — все GameTest OK.
3. `./gradlew runServer` — сервер стартует без ошибок в логе.
4. `./gradlew runClient` — мод загружается, HUD виден; `/outbreak gallery all` показывает все модели.
5. `/outbreak perf measure 20` с моделями и без — потеря в пределах `maxFpsDropPercent`.
6. Jar открывается: `neoforge.mods.toml`, `LICENSE`, ресурсы на месте.

## Публикация

Внешние публикации (Modrinth, CurseForge, GitHub Release) — **только по явному подтверждению человека** (правило 10 AGENTS.md). Технически: jar из `build/libs/` загружается на платформу с описанием из `README.md` и `CHANGELOG.md`; зависимости: NeoForge 21.1.x, Minecraft 1.21.1.

## См. также

- [Начало работы](Dev-Getting-Started) — окружение
- [Тестирование](Dev-Testing) — прогон тестов
