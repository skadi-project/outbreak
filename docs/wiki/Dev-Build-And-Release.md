---
title: Сборка и публикация
audience: developer
status: draft
source: [build.gradle, gradle.properties, CHANGELOG.md, agent/PROGRESSv1_4_1.md, src/main/java/com/skadiproject/outbreak/TextureRegistry.java]
updated: 2026-12-20
commit: a932512
---

# Сборка и публикация

Сборка jar, версии, changelog, публикация.

## Сборка

```bash
./gradlew build
```

Результат: `build/libs/outbreak-<mod_version>.jar` (в 1.5.0 — `build/libs/outbreak-1.5.0.jar`; имя = `mod_id` + `mod_version` из `gradle.properties`). В jar включается `LICENSE` (S12.2); файлы `.bbmodel` и кэш datagen исключены.
Релиз 1.1.0: jar 496 КБ, 297 файлов, 39+17+5 текстур внутри, исходники генератора не входят (S20.2). Релиз 1.2.0: jar 531 КБ, 318 файлов (плюс вкладка, текстура мяса, пара текстур яйца и переводы яиц).
Релиз 1.2.1: jar 399 КБ, 119 классов — GameTest-классы и структуры тестов исключены из релизной сборки (`jar { exclude '**/*GameTest*.class' }`), тег `v1.2.1`. Релиз 1.3.0: jar 391 КБ, 297 файлов — текстуры 8 предметов и слоёв яйца призыва заменены на авторские (10 PNG 16×16, без анимаций), генераторы `scripts/textures/` в сборку не входили и удалены из репозитория; игровые правила не менялись, вес текстур +885 байт (замер в `docs/_meta/PERF.md`). Релиз 1.3.1: jar 408 КБ, 305 файлов, 123 класса — контентный релиз (дроп носителей, лечение мобов, кожа, лут данжей); идентификаторы не менялись, вложение иммунитета сериализуемо, старые миры 1.0.0–1.3.0 открываются без конвертации. Релиз 1.4.0: jar 454 КБ, 322 файла, 134 класса — система частей тела (урон по шести частям, эффекты, шина, HUD-силуэт); идентификаторы прежних предметов не менялись, `limb_data` сериализуемо, старые миры 1.0.0–1.3.1 открываются без конвертации (нет данных = здоров); 381/381 GameTest.

Сборка 1.4.2: 477 354 байта, md5 `91c20ee494f2d41a22afface4c193788`. В регрессии прошли 426 из 426 обязательных GameTest (`./gradlew runGameTestServer`); выделенный сервер загрузил копию сохранения 1.4.1 (`run/world-copy-1.4.1-bak`) без сброса `outbreak_wave_state.dat`/`outbreak_event_state.dat` (md5 до/после совпали), оригинальный `run/world` восстановлен (S62.1).

Сборка 1.4.3 (по итогам игры, S63–S70): `build/libs/outbreak-1.4.3.jar` — 482 982 байта, md5 `fd19b38ccda830cf7e63084158e7727f`; `./gradlew clean build` и `./gradlew runGameTestServer` — 433 из 433. Версия мода `mod_version = 1.4.3` в `gradle.properties` (jar и `neoforge.mods.toml`, S12.1). Публикация в Modrinth/CurseForge/GitHub Release не выполнялась — отдельное явное разрешение владельца (правило 10, S71.3).

Сборка 1.4.4 (правки владельца по итогам игры, S76.2v7; события честные тики, 5 яиц «Заражённая», козий рог 10%, ванильный рейд знамения запрещён): `build/libs/outbreak-1.4.4.jar` — 500 770 байт; `./gradlew clean build` и `./gradlew runGameTestServer` — 459 из 459. Версия мода `mod_version = 1.4.4` в `gradle.properties` (jar и `neoforge.mods.toml`). Публикация не выполнялась — отдельное явное разрешение владельца (правило 10).

Сборка 1.5.0 (служебный релиз: порядок в файлах, ревизия `src/`, ревизия документации): `build/libs/outbreak-1.5.0.jar` — 507 569 байт, md5 `3c995c57f5f1f3e9a212eac3d3f15eff`; `./gradlew clean build` — BUILD SUCCESSFUL (36 юнит-тестов: 21 выполнен, 15 пропущено рефлексивных без NeoForge в classpath); `./gradlew runGameTestServer` — All 469 required tests passed (S79.3: 468/468; S81.1: 468/468, 18m03s; S81.2 после F09/F15: 469/469, 10m23s); `python3 scripts/test_compat.py` — 4/4 OK; `test_zombie_textures.py` — 46/46 OK; smoke выделенного сервера: чистый мир — `Done (3.836s)`, повторно после F09/F15 — `Done` без ERROR, копия мира 1.4.4 — `Done (0.709s)` без сброса волн/событий/частей/заражения, 0 ERROR/исключений; `python3 scripts/docs_check.py check` — «Документация согласована.». Публикация не выполнялась (правило 10).

## Версии

- `gradle.properties: mod_version = 1.5.0` — единый источник версии (jar и `neoforge.mods.toml`, S12.1); история 1.4.4/1.4.3 сохранена выше.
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
