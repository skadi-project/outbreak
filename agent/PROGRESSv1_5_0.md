# PROGRESS.md: журнал выполнения проекта Outbreak, релиз 1.5.0 (порядок в файлах, ревизия кода, ревизия документации)

Этот файл ведёт **ИИ-агент**. Человек читает его, чтобы понять, что сделано, что не работает и где нужна помощь. Требования: `PLANv1_5_0.md`. Порядок и критерии задач: `AGENT_PLANv1_5_0.md`. Сводный чек-лист для человека: `ROADMAPv1_5_0.md`.

> База — 1.4.4 (коммит `49b2821`, артефакт `build/libs/outbreak-1.4.4.jar`, ветка `dev-1.5.0`). Релиз 1.4.4 принят владельцем (S76.2); передача/публикация 1.4.4 (S76.3) не выполнялась, публикация 1.5.0 без явного разрешения не выполняется (правило 10 `AGENTS.md`).

---

## Протокол возобновления (читать в начале КАЖДОЙ сессии)

Контекст агента может сброситься в любой момент. Единственный источник правды о состоянии проекта: **таблицы задач в этом файле**, а не память агента.

1. Запусти `progress150 status` и `progress150 check` (функция из раздела 0.0 `AGENT_PLANv1_5_0.md`; корневые `PROGRESS.md`/`ROADMAP.md` не создаются).
2. Один раз выполни `./gradlew build` как проверку «проект не сломан». Падение — регрессия: чини отдельным коммитом `fix:`, задачи заново не выполняются.
3. Работай **только** с задачей из `status`:
   - **СЛЕДУЮЩАЯ ЗАДАЧА** → `start`, затем цикл: реализация → build/test/проверка → коммит → `done`.
   - **В РАБОТЕ** → сессия прервана: `git status`, `git log`, осмотр файлов, доделай недостающее.
   - **ДОДЕЛАТЬ ПРОВЕРКУ** (🟨) → выполни только недостающую проверку.
   - **ЗАБЛОКИРОВАНО** (🟥) → смотри «Блокеры и вопросы к человеку», не продолжай без ответа.
4. **Задачи ✅ не выполняются и не перепроверяются повторно** (кроме падения сборки).
5. **Проверка человеком (8а `AGENTS.md`):** видимое в игре, мультиплеер, «Проверка этапа» и финальная приёмка — человек. Сначала авто-проверки, затем `request-check` с заполненным `checks/CHECK-*.md`; после ответа — `check-result` → `done`.
6. Ограничение попыток: `attempt`; после 3 неудач по одной метке — `report-bug` + `report-pack`, остановиться.
7. Переносы/удаления файлов — только через `git mv`/проверку ссылок; `scripts/progress.py` не менять; `docs/wiki` пути и `src/` в S78 не менять.

## Цикл одной задачи

```
progress150 start S78.1
# ... реализация/проверка ...
./gradlew build
git add -A && git commit -m "S78.1: краткое описание"
progress150 done S78.1 --build-ok --note "что запускал и что увидел"
git add agent/PROGRESSv1_5_0.md agent/ROADMAPv1_5_0.md && git commit -m "docs: progress S78.1"
progress150 check
```

- `done` ставит ✅ (или 🟨 при `--unverified`), пишет коммит/заметку, дополняет «Журнал выполненных задач», пересчитывает сводки и ROADMAP.
- Блокер: `progress150 block S?.? --reason "…" --need "…"`; после ответа — `unblock`.
- `stage-done S77 --note "итог этапа"` — после «Проверки этапа».

## Отладка с участием человека

Агент проверяет сам: сборку, JUnit, GameTest (`./gradlew runGameTestServer`), запуск выделенного сервера и лог, команды в консоли сервера, скрипты, ссылки.

Проверяет человек: видимое поведение мода в игре (HUD, звуки, модели, поведение зомби, события, рейды), мультиплеер, приёмку документации/структуры и «Проверку этапа» — по чек-листам `checks/CHECK-*.md`.

Порядок: сначала все авто-проверки, затем `request-check`; инструкцию пиши для человека (подготовка, шаги с ожидаемым результатом, что приложить, шаблон ответа). При «НЕ ОК» — `check-result --result fail --error "метка"`, исправить и запросить новую проверку.

## Правила ведения файла (для агента)

1. Статусы, сводки, прогресс и ROADMAP меняет только `scripts/progress.py`.
2. Пиши только факты; заметка минимум 15 символов — какие команды и что увидел.
3. «Журнал выполненных задач», «Журнал сессий», «Решения и допущения» только дополняются.
4. Допущения и отклонения — в «Решения и допущения» с причиной (раздел 15 `PLANv1_5_0.md`).
5. Блокеры — сразу `block` и остановка.
6. Один коммит на задачу + один `docs: progress ...`; сообщение кода начинается с номера задачи `S7x.y: ...`.

**Статусы:** ⬜ не начато · 🟦 в работе · 🟨 частично · ✅ готово и проверено · 🟥 заблокировано

---

## Текущее состояние

| Параметр            | Значение         |
| ------------------- | ---------------- |
| Обновлено | 2026-12-20 20:32 |
| Текущий этап | все этапы выполнены |
| Текущая задача | нет |
| Выполнено задач | 14 из 14 |
| Базовая версия мода | 1.4.4            |
| Открытых блокеров | 0 |

**Следующий шаг:** все задачи выполнены.

## Окружение

Заполнено на S77.1 (2026-12-20).

| Параметр | Значение |
| --- | --- |
| ОС | Linux 7.3.9-1-cachyos (Arch-based) |
| Java | OpenJDK 21.0.13.1 (2026-11-17) |
| Gradle | 9.2.1 (wrapper) |
| Python | 3.14.10 |
| Minecraft / NeoForge | 1.21.1 / 21.1.268 |
| Ветка / база | `dev-1.5.0`; база 1.4.4 — коммит `49b2821`, тег `v1.4.4` существует; `mod_version=1.5.0-dev` |
| `./gradlew clean build` | `BUILD SUCCESSFUL` за 1m 58s; предупреждения компилятора: `Config.java:20` `EventBusSubscriber.Bus.MOD` deprecated for removal (2 warning), `LimbEffectGameTest.java` unchecked, `compileTestJava` warning `unknown enum constant Bus.MOD` |
| Юнит-тесты | 36 тестов, 0 падений, 15 пропущено (рефлексивные тесты конфига без NeoForge в classpath — как в прошлых релизах) |
| GameTest (`runGameTestServer`) | 460 тестов за 14.01 мин: 459 прошло, **1 упал**: `daytimehordestartswithonebudgetedbatch` (батч `s573DaytimeHorde`), «Horde test arena must be ticking entities: [326769, -434836]»; в журнале 1.4.4 ожидалось 459/459; это известный флейк/дефект `HordeFogGameTest` (см. журнал S57.3 «horde-test-chunk-visibility»), подтвердить/исправить в S79 |
| `docs_check.py status/check` | 73 обязательных страницы созданы, 5 reviewed, 65 draft; 63 устаревших; `check`: 0 ошибок, 11 предупреждений (10 строк + «ещё 53») |
| `test_compat.py` | **FAIL** (базовое расхождение): `LimbHUDState.java` импортирует `net.minecraft.client.Minecraft`, но не распознан клиентским правилом `CLIENT_BY_NAME` (`HUDState.java` не матчится `HUD\.java$`) — учесть/исправить в S79 |
| `test_zombie_textures.py` | 46 тестов, OK |
| `creative_inventory.py check` | **FAIL** (базовое расхождение): предметов/блоков в коде 11, в каталоге 10; в каталоге нет `outbreak:splint` и 8 носителей (bee, dolphin, fox, goat, llama, panda, polar_bear, wolf); обновить каталог в S80 |
| `git status --ignored` | рабочее дерево до правок S77.1: `M gradle.properties`, `?? TODO.md`; игнорируются `.eclipse/`, `.gradle/`, `.vscode/`, `bin/`, `build/`, `checks/*`, `run/`, `run-gametest/`, `reports/*`, `scripts/__pycache__/`, `debug.txt` (исторические `agent/`, `checks/`, `reports/` не трогаем) |
| S81.1: версия и сборка | `gradle.properties: mod_version=1.5.0`; `./gradlew clean build` — BUILD SUCCESSFUL; `build/libs/outbreak-1.5.0.jar` — 506 765 байт, md5 `115f012c11a8273e4b8c955953aaacd6`; `neoforge.mods.toml` в jar: version="1.5.0", LICENSE на месте |
| S81.1: юнит-тесты | `./gradlew test` (в составе clean build): 36 тестов, 0 падений, 15 пропущено (рефлексивные OutbreakTest без NeoForge в classpath) |
| S81.1: GameTest | `./gradlew runGameTestServer`: All 468 required tests passed :) (18m03s; тесты ~15с, долгое сохранение тестового мира); с полным прогоном S79.3 (468/468) — два полных зелёных прогона |
| S81.1: smoke сервера (чистый мир) | Временный каталог вне репозитория (`/tmp/opencode/smoke-clean`), `runServer` с init-script: `Outbreak 1.5.0 (outbreak)`, `Done (3.836s)!`; консольные `/outbreak cap`, `cap 100`, `cap` — `Max zombies per world 100`, `∞` до; `Stopping server`, 0 ERROR/исключений |
| S81.1: smoke копии мира 1.4.4 | Копия `run/saves/Новый мир (17)` (level.dat 1.4.4) в `/tmp/opencode/smoke-copy144`: `Done (0.709s)!`, 0 ERROR; NBT до/после: wave state `day=1, wave=3, madness=0, bossWave=0` и event `active=[supply_drop:1]` сохранены, playerdata `limb_data` (Hp/MaxHp) и `infection_data` (Stage 0) без изменений |
| S81.1: smoke старого мира (1.4.2) | Доп. копия `run/saves/Новый мир (8)` в `/tmp/opencode/smoke-old142`: `Done (0.780s)!`, 0 ERROR; сохранены `wave=5`, `blue_moon:3`, травмы частей `Hp=[17,12,8,5,4,9]` и стадия заражения 1 (`StageTicksLeft=5580`) |
| S81.2: доработки по замечаниям владельца | F09 — формула весов лута (`N = supplyMedItems + supplyFoodItems`, лекарств = `clamp(floor(N*medW/(medW+foodW)),1,N-1)`, бонус = `clamp(round(chance*bonusW/2),0,100)`, дефолт 3/3/2 = 3 лекарства/4 еды/50%); F15 — `ModelGallery` знает 8 носителей 27–34 (`carriers` = 24, `all` = 44). Обновлены тесты (`randomModeWeightFormula`, `ModelGalleryGameTest`), документация/CHANGELOG/README/TODO/AUDIT_CODE |
| S81.2: проверки после доработок | `./gradlew clean build` BUILD SUCCESSFUL; `./gradlew test` 36 (0 падений, 15 skipped); `./gradlew runGameTestServer` All 469 required tests passed (10m23s); `build/libs/outbreak-1.5.0.jar` 507 569 Б, md5 `3c995c57f5f1f3e9a212eac3d3f15eff`; smoke чистого мира `Done (3.639s)`, 0 ERROR; `test_compat` 4/4, `test_zombie_textures` 46/46, `creative_inventory` OK 11/11, `model_catalog` OK 46, локальные ссылки 0 битых |
| S81.1: скрипты | `test_compat.py` 4/4 OK; `test_zombie_textures.py` 46/46 OK; `creative_inventory.py check` OK (11/11); `model_catalog.py check` OK (46 записей); локальные ссылки README/docs/audit — 0 битых; `docs_check.py check` — см. финальную сверку |
| Примечание по сети | во время S77.1 `maven.neoforged.net` через DNS отдавал недоступные CDN-IP (.44/.45); зависимости разрешены через временный локальный CONNECT-прокси на рабочий IP `37.19.202.47` (вне репозитория, в коммит не входит); после загрузки кэш Gradle заполнен |

## Сводка по этапам

| Этап | Название                                       | Выполнено  | Статус | Релиз |
|:----:| ---------------------------------------------- |:----------:|:------:|:-----:|
| S77 | Подготовка: база 1.4.4, инвентаризация, реестры ревизии | 2 / 2 | ✅ | 1.5.0 |
| S78 | Порядок в файлах проекта | 3 / 3 | ✅ | 1.5.0 |
| S79 | Ревизия кода | 3 / 3 | ✅ | 1.5.0 |
| S80 | Ревизия документации | 3 / 3 | ✅ | 1.5.0 |
| S81 | Регрессия, приёмка, релиз 1.5.0 | 3 / 3 | ✅ | 1.5.0 |
|  | **Итого** | **14 / 14** |  |  |

## Задачи по этапам

### S77. Подготовка: база 1.4.4, инвентаризация, реестры ревизии

**Статус этапа:** ✅ · **Начат:** 2026-12-20 · **Закончен:** 2026-12-20

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| --- |:------:|:------:| --- |
| S77.1 | Проверка базы 1.4.4: ветка/коммит/версия 1.5.0-dev, clean build, test, runGameTestServer, docs_check, скрипты, окружение | ✅ | fead243 | База 1.4.4 подтверждена (49b2821, тег v1.4.4, dev-1.5.0), mod_version=1.5.0-dev; ./gradlew clean build BUILD SUCCESSFUL (2 warning deprecated EventBusSubscriber.Bus.MOD, unchecked LimbEffectGameTest); ./gradlew test 36 тестов 0 падений 15 skipped; ./gradlew runGameTestServer 460 тестов, 459 прошло, 1 упал daytimehordestartswithonebudgetedbatch (HordeFogGameTest, известный флейк Horde test arena must be ticking entities [326769,-434836]); docs_check 0 ошибок, 63 stale, 11 предупреждений; test_compat FAIL LimbHUDState.java; test_zombie_textures 46 OK; creative_inventory check FAIL каталог без splint и 8 носителей. Все факты в Окружение; расхождения назначены в S79/S80. |
| S77.2 | Инвентаризация файлов (`FILE_INVENTORY.md`) и реестры ревизии (`AUDIT_CODE.md`, `AUDIT_DOCS.md`) | ✅ | 1036fea | Созданы audit/FILE_INVENTORY.md (полный список 205 отслеживаемых файлов вне src/wiki-images, сводка каталогов, запретные/пропускаемые зоны), AUDIT_CODE.md (область src/ 177 Java-файлов, чек-лист, тяжесть P0-P3/S, исходные факты S77.1, подозрения H-01..H-09, полный перечень классов), AUDIT_DOCS.md (92 страницы/служебных файла, 73 обязательных, 63 stale, 5 reviewed, известные дефекты). Игровые файлы не изменялись. |

> S77 завершён: база 1.4.4 подтверждена, 36 юнит-тестов и сборка зелёные, 460 GameTest с 1 базовым флейком зафиксированы, созданы FILE_INVENTORY.md, AUDIT_CODE.md, AUDIT_DOCS.md; игровые файлы не менялись.

**Проверка этапа:** база 1.4.4 подтверждена, инвентаризация и реестры созданы, игровые файлы не изменены.

---

### S78. Порядок в рабочих файлах проекта

**Статус этапа:** ✅ · **Начат:** 2026-12-20 · **Закончен:** 2026-12-20

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| --- |:------:|:------:| --- |
| S78.1 | Целевая структура и переносы: `ENV.md`/`PERF.md` → `docs/_meta/`, `TODO.md` → `audit/TODO.md`, `docs/_meta/fixes`/`release-page.md` → `docs/_meta/archive/`, `DOCS_AGENT.md` в корне; обновить ссылки и `source`; `agent/` (кроме активного v1.5.0), `checks/`, `reports/`, `src/`, `docs/wiki` не трогать | ✅ | b149e88 | Выполнены переносы: ENV.md/PERF.md -> docs/_meta/, TODO.md -> audit/TODO.md (tracked), docs/_meta/fixes и release-page -> docs/_meta/archive/, отчёты ревизии -> audit/; DOCS_AGENT.md оставлен в корне (docs_check не пропускает его маркеры в docs/). Обновлены ссылки README, wiki (Dev-Getting-Started source, Dev-Project-Structure, Dev-Build-And-Release), docs/_meta/LOG/REVIEW/screenshots/style-guide, PLAN/AGENT_PLAN/PROGRESS/ROADMAP/audit. Исторические agent/ (кроме v1.5.0), checks/, reports/, run*/bin/.eclipse/build/.gradle/debug.txt, src/, docs/wiki images не тронуты. docs_check check: 0 ошибок (warnings stale до S80). |
| S78.2 | Удалить из git/диска `scripts/__pycache__/*.pyc`, согласовать `.gitignore`; пропустить `run/`, `run-gametest/`, `bin/`, `.eclipse/`, `build/`, `.gradle/`, `debug.txt`; исторические `agent/`/`checks/`/`reports/` не трогать; неиспользуемые картинки только зафиксировать для S80 | ✅ | d2562a6 | Удалены из git и с диска scripts/__pycache__ (7 отслеживаемых .pyc + 4 локальных кэша); .gitignore: scripts/__pycache__/ заменён на __pycache__/ и *.pyc. Исторические agent/, checks/, reports/ и папки/файлы запуска/сборки (run/, run-gametest/, bin/, .eclipse/, build/, .gradle/, debug.txt) не тронуты; src/, docs/wiki images не менялись; неиспользуемые картинки зафиксированы в AUDIT_DOCS для S80. |
| S78.3 | Проверка инструментов и ссылок после переезда: `progress150 check`, `docs_check` (без ошибок структуры/ссылок/source), `test_zombie_textures`, `./gradlew build`, локальные ссылки; базовые расхождения `test_compat`/`creative_inventory` из S77.1 зафиксированы и назначены в S79.2/S80.2; исторические папки не изменены | ✅ | 7ee8dbb | Проверки после переносов: progress150 check — Документы согласованы; docs_check check — 0 ошибок (только warnings stale до S80); test_zombie_textures 46 OK; ./gradlew build BUILD SUCCESSFUL; локальный проверщик Markdown-ссылок (README, docs вне wiki/archive, audit, активные agent v1.5.0) — 0 битых (исправлены README ссылки AGENT_PLANv1_4_3.md и ROADMAPv1_4_3.md); test_compat базово FAIL LimbHUDState.java и creative_inventory базово FAIL (splint+8 носителей) — без изменений, назначены в S79.2/S80.2; git diff 49b2821 -- checks/ reports/ пуст, agent/ изменены только активные v1_5_0 файлы. |

> S78 завершён: рабочая структура приведена в порядок (docs/_meta/ENV, PERF; audit/; docs/_meta/archive), scripts/__pycache__ удалён, .gitignore обновлён, ссылки исправлены; исторические agent/ (кроме v1.5.0), checks/, reports/ и папки запуска/сборки не затронуты; docs_check 0 ошибок, test_zombie_textures 46 OK, build зелёный; базовые расхождения test_compat/creative_inventory зафиксированы для S79.2/S80.2.

**Проверка этапа:** рабочие файлы приведены в порядок, разрешённый мусор удалён, исторические `agent/`/`checks/`/`reports/` и папки запуска/сборки не тронуты, переносы не добавили ошибок, ссылки и инструменты работают, базовые расхождения зафиксированы, поведение мода не менялось.

---

### S79. Ревизия `src/`: логика, синтаксис, баги, упрощения

**Статус этапа:** ✅ · **Начат:** 2026-12-20 · **Закончен:** 2026-12-20

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| --- |:------:|:------:| --- |
| S79.1 | Статическая ревизия `src/` (все классы, ресурсы, тесты): синтаксис/компиляция, логика, возможные баги, безопасность, персистентность, производительность, кандидаты на упрощение; заполнить `AUDIT_CODE.md` с тяжестью P0–P3/S и подтверждением | ✅ | 84805a7 | Проведена статическая ревизия src/ (177 Java-файлов: 172 main + 5 test, 162 ресурса, build.gradle, вспомогательные скрипты; сборка/предупреждения компилятора, логика, безопасность, персистентность, производительность, архитектура). В audit/AUDIT_CODE.md занесены F01–F12 (P2: неверный дефолт minecraft:seeds; общий mutable ItemStack шлема; строгий ResourceLocation.parse битого id дебаффа; null TagKey в StorageIndex; regex test_compat LimbHUDState; флейк/утечка forced-чанков HordeFogGameTest; неиспользуемые interruptUseOnMovement и variantWeightScale; неиспользуемые веса лута (отложено); общий ItemStack в дропе боссов; P3: очистка статических кэшей, мёртвый код/импорты/комментарии), H-01..H-09 проверены; кандидаты S01–S06. Код не менялся, ./gradlew build зелёный. |
| S79.2 | Исправление подтверждённых P0–P2 в `src/` с регрессионными тестами; P3 в TODO/журнал; обновить `AUDIT_CODE.md`; build/test/GameTest | ✅ | 3489cb6 | ./gradlew build BUILD SUCCESSFUL; ./gradlew runGameTestServer: All 467 required tests passed (5.64 мин тесты, общий 18m39s, сохранение мира ~13m); python3 scripts/test_compat.py OK (4 tests). Исправлены F01 дефолт wheat_seeds (тест getDefault), F02 копия стека шлема, F03 tryParse id дебаффа, F04 guard #тега StorageIndex, F05 regex test_compat HUDState, F06 HordeFogGameTest 7x7 соседи/cleanup/timeout 900, F07 interruptUseOnMovement в PlayerTickEvent.Post, F08 variantWeightScale в pick, F10 stack.copy в dropTrophy, F13 убран bus=Bus.MOD (предупреждения ушли), F14 EventState legacy только START_UNKNOWN (-1); F09 (веса лута) отложено записью в audit/TODO.md и Решения; новый батч AuditFixesGameTest s79Audit (7 тестов). Первый прогон 467 с 5 падениями выявил F14 и соседей F06 — повторный 467/467. |
| S79.3 | Безопасные упрощения кода (отдельные `refactor`-коммиты) без вреда поведению/производительности; производительность, персистентность, старые миры, сервер/мультиплеер, GameTest дважды; отчёт и окружение | ✅ | bc4d75c | ./gradlew build BUILD SUCCESSFUL; python3 scripts/test_compat.py 4/4 OK; test_zombie_textures 46/46 OK; ./gradlew runGameTestServer: All 468 required tests passed (тесты 15.00s, общий BUILD SUCCESSFUL 17m07s — сохранение тестового мира). S79.3: F11 очистка PENDING/LAST_SENT/PerformanceBudget в OutbreakStateReset (+тест resetAllClearsStaticQueues), S01 удалено мёртвое поле cumulativeWeights/импорты ZombieVariants, S02 дубль импорта/формат/неиспользуемые импорты Outbreak, S03 комментарии LimbHUD, S04 гейт NightCrowdHandler раз в секунду, S05 применено; S06 отклонён без изменения поведения; HordeFogGameTest(F06) перенесён на чанк тестовой структуры с кольцом 8/1 и восстановлением конфига (безforced-чанков, флейк устранён). Старые миры/NBT/персистентность покрыты GameTest; GameTestServer — серверная проверка; мультиплеер человеком в S81.2. Всего в S79: 467/467 затем 468/468. |

> S79 завершён: ревизия src/ (177 классов, 162 ресурса) дала F01–F14; исправлены F01–F08, F10, F13, F14 с тестами, F09 отложено по решению владельца; P3 F11–F13 и S01–S05 применены в S79.3, S06 отклонён; build/test_compat/test_zombie_textures зелёные, полный GameTest 468/468 (и 467/467 после S79.2); поведение/идентификаторы не менялись, старые миры совместимы.

**Проверка этапа:** ревизия `src/` завершена, подтверждённые P0–P2 исправлены и покрыты тестами, безопасные упрощения применены без регрессий поведения/производительности, сборка/тесты/сервер/старые миры проверены.

---

### S80. Ревизия документации: документатор + независимая проверка

**Статус этапа:** ✅ · **Начат:** 2026-12-20 · **Закончен:** 2026-12-20

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| --- |:------:|:------:| --- |
| S80.1 | Инвентаризация документации и структурная сверка: `AUDIT_DOCS.md`, front matter/source/ссылки/маркеры, 0 ошибок `docs_check` | ✅ | ed83a82 | Обновлён audit/AUDIT_DOCS.md: полная таблица 94 файлов (77 wiki + 17 meta), 73 обязательных страницы созданы, 74 stale, 5 reviewed, 15 без статуса; docs_check.py check: 0 ошибок, 11 предупреждений (все stale), source-файлы существуют, битых ссылок/сирот/маркеров нет; docs/ содержит только wiki/ и _meta/. Зафиксированы новые известные расхождения (удалённые densityBase/densityPerWave в 6 страницах, Dev-Getting-Started 313 GameTest/1.4.1, Ref-Config 140 некорректных строк/неверный maxZombiesPerPlayer, устаревшие INVENTORY/Ref-Model-Catalog, README/CHANGELOG). Структурные ошибки отсутствуют. |
| S80.2 | Прогон докуменатора по `DOCS_AGENT.md`: сверка всех страниц wiki с кодом 1.5.0, генерация справочников, исправление расхождений, `stamp`, `docs_check` чистый, `stale` пуст | ✅ | 5170486 | Сверены все 77 страниц wiki и 4 _meta с кодом 1.5.0; исправлены Ref-Config (222 ключа=204+18, корректные дефолты/диапазоны, отдельные строки infectAnimalChance/maxHpArm/maxHpLeg, maxZombiesPerPlayer=0, F09 в supply*Weight), команды (cap/player/world, /outbreakstate), плотность (100+100x(волна-1+дни/10)), 43 яйца, 47+17+5=69 PNG, 112 ключей lang, 46 id каталога, 468 GameTest в 63 классах; Ref-Events переписан по @SubscribeEvent; event NBT тип:старт:тики; wave/event/persistence/network/config-страницы; перегенерированы INVENTORY.md (11/11) и Ref-Model-Catalog.md (46), скрипты дополнены 8 носителями 27-34; найдено F15 ModelGallery 8 новых носителей не в галерее — audit/TODO.md; ./gradlew build BUILD SUCCESSFUL; creative_inventory check OK; model_catalog check OK; docs_check check: Документация согласована, stale пуст. |
| S80.3 | Независимая проверка основным агентом всех страниц/служебных документов на устаревшие и несуществующие данные 1.5.0 + README, CHANGELOG [1.5.0], перенесённые ENV/PERF/DOCS_AGENT/TODO, docs/_meta, локальные ссылки, `docs_check` чистый | ✅ | 2e0646a | Независимо проверены все 77 страниц wiki, _meta, README, CHANGELOG, DOCS_AGENT/ENV/PERF/inventory/TAB_SPEC/audit. Исправлены: README (1.5.0, ссылки на v1_5_0, дерево, 43 яйца/23 носителя, 47+17+5=69 PNG, шина в вкладке, команды/лимиты/дефолты, Releases, удалены ссылки на docs/textures/*), CHANGELOG [1.5.0] (F01-F08/F10/F13/F14, S01-S05, уборка, документация, F09/F15), DOCS_AGENT (структура), ENV (версии/ссылки), PERF (раздел 1.5.0: 11 item/69 zombie PNG), inventory переписана (110 classes, 178 Java, 204/18 keys, 5 packets, 112 lang), TAB_SPEC (43 яйца), audit/TODO (F09/F15), About-Overview/Dev-Project-Structure/Dev-HowTo-Config, удалены ссылки на удалённый MAPPING.md; Config-Overview/Config-Datapacks возвращены в draft после stale/правок. Проверки: локальные ссылки README/docs/audit — 0 битых; docs_check check — Документация согласована, stale пуст; creative_inventory check OK; model_catalog check OK (46); test_compat 4/4; test_zombie_textures 46/46; ./gradlew build BUILD SUCCESSFUL; ./gradlew test — 36 тестов. F15: ModelGallery не знает 8 носителей 27-34 — записано в audit/TODO.md, CHANGELOG, Dev-Known-Issues; код не менялся. |

> Wiki и служебные документы обновлены документатором (S80.2) и независимо проверены основным агентом (S80.3): 77 страниц + _meta + README/CHANGELOG/ENV/PERF/DOCS_AGENT/inventory/TAB_SPEC/audit; docs_check check — Документация согласована, stale пуст; creative_inventory OK 11/11; model_catalog OK 46; локальные ссылки 0 битых; README и CHANGELOG описывают 1.5.0; F09/F15 задокументированы.

**Проверка этапа:** все страницы wiki обновлены документатором и независимо проверены основным агентом, `docs_check.py check` без ошибок и предупреждений, README/CHANGELOG описывают фактическую версию.

---

### S81. Регрессия, приёмка, релиз 1.5.0

**Статус этапа:** ✅ · **Начат:** 2026-12-20 · **Закончен:** 2026-12-20

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| --- |:------:|:------:| --- |
| S81.1 | Версия 1.5.0, clean build, test, GameTest (2 прогона), сервер на чистом мире и копии 1.4.4, все скрипты, JAR + md5, окружение | ✅ | f17527f | mod_version=1.5.0; ./gradlew clean build BUILD SUCCESSFUL; build/libs/outbreak-1.5.0.jar 506765 Б, md5 115f012c11a8273e4b8c955953aaacd6; neoforge.mods.toml version=1.5.0, LICENSE в jar; ./gradlew test 36 тестов 0 падений 15 skipped; ./gradlew runGameTestServer All 468 required tests passed (18m03s; второй полный зелёный прогон после S79.3); smoke runServer во временных каталогах: чистый мир Done 3.836s + консольные cap/cap 100/cap, копия мира 1.4.4 (Новый мир (17)) Done 0.709s — NBT wave day=1 wave=3 сохранены, event supply_drop:1 сохранён, limb_data/infection_data без изменений, 0 ERROR; доп. копия мира 1.4.2 (Новый мир (8)) Done 0.780s — wave=5, blue_moon:3, травмы частей и Stage 1 сохранены; test_compat 4/4, test_zombie_textures 46/46, creative_inventory check OK 11/11, model_catalog check OK 46, docs_check check Документация согласована, stale пуст, локальные ссылки 0 битых. Окружение/журнал обновлены. |
| S81.2 | Приёмка человеком по матрице (структура/документы, исправленные дефекты, регрессия 1.4.4, мультиплеер), request-check → check-result → done | ✅ | 0c37c4a | Владелец подтвердил приёмку 1.5.0 («всё ок») по checks/CHECK-S81.2-02.md после доработок F09/F15. Авто-проверки: ./gradlew clean build BUILD SUCCESSFUL; 36 юнит-тестов; runGameTestServer All 469 required tests passed (10m23s); JAR build/libs/outbreak-1.5.0.jar 507569 Б md5 3c995c57f5f1f3e9a212eac3d3f15eff; smoke чистого мира 0 ERROR; docs_check — Документация согласована, stale пуст; creative_inventory/model_catalog/test_compat/test_zombie_textures OK. |
| S81.3 | Передача локального JAR 1.5.0, md5 и заметок; публикация не выполняется без разрешения | ✅ | 227421b | Локальный артефакт передан: build/libs/outbreak-1.5.0.jar, 507569 байт, md5 3c995c57f5f1f3e9a212eac3d3f15eff; заметки к релизу — README.md, CHANGELOG.md [1.5.0], отчёты audit/ (FILE_INVENTORY.md, AUDIT_CODE.md, AUDIT_DOCS.md, TODO.md), чек-листы checks/CHECK-S81.2-01.md/02.md. Публикация (Modrinth/CurseForge/GitHub Release) не выполнялась — нужно отдельное разрешение владельца (правило 10). |

> S81.1: clean build, 36 юнит-тестов, GameTest 469/469, smoke чистого мира и копий 1.4.4/1.4.2 без ERROR; S81.2: приёмка владельцем подтверждена («всё ок») после доработок F09 (формула весов лута) и F15 (8 носителей в галерее/моделях); S81.3: JAR build/libs/outbreak-1.5.0.jar (507569 Б, md5 3c995c57f5f1f3e9a212eac3d3f15eff) и заметки переданы локально, публикация не выполнялась.

**Проверка этапа:** все проверки и пункты матрицы подтверждены, docs_check.py check чистый, артефакт 1.5.0 передан локально.

## Журнал выполненных задач

| №   | Дата             | Задача | Коммит  | Что сделано и как проверено |
|:---:| ---------------- |:------:|:-------:| --- |
| 1 | 2026-12-20 15:27 | S77.1 | fead243 | База 1.4.4 подтверждена (49b2821, тег v1.4.4, dev-1.5.0), mod_version=1.5.0-dev; ./gradlew clean build BUILD SUCCESSFUL (2 warning deprecated EventBusSubscriber.Bus.MOD, unchecked LimbEffectGameTest); ./gradlew test 36 тестов 0 падений 15 skipped; ./gradlew runGameTestServer 460 тестов, 459 прошло, 1 упал daytimehordestartswithonebudgetedbatch (HordeFogGameTest, известный флейк Horde test arena must be ticking entities [326769,-434836]); docs_check 0 ошибок, 63 stale, 11 предупреждений; test_compat FAIL LimbHUDState.java; test_zombie_textures 46 OK; creative_inventory check FAIL каталог без splint и 8 носителей. Все факты в Окружение; расхождения назначены в S79/S80. |
| 2 | 2026-12-20 15:29 | S77.2 | 1036fea | Созданы audit/FILE_INVENTORY.md (полный список 205 отслеживаемых файлов вне src/wiki-images, сводка каталогов, запретные/пропускаемые зоны), AUDIT_CODE.md (область src/ 177 Java-файлов, чек-лист, тяжесть P0-P3/S, исходные факты S77.1, подозрения H-01..H-09, полный перечень классов), AUDIT_DOCS.md (92 страницы/служебных файла, 73 обязательных, 63 stale, 5 reviewed, известные дефекты). Игровые файлы не изменялись. |
| 3 | 2026-12-20 15:31 | S78.1 | b149e88 | Выполнены переносы: ENV.md/PERF.md -> docs/_meta/, TODO.md -> audit/TODO.md (tracked), docs/_meta/fixes и release-page -> docs/_meta/archive/, отчёты ревизии -> audit/; DOCS_AGENT.md оставлен в корне (docs_check не пропускает его маркеры в docs/). Обновлены ссылки README, wiki (Dev-Getting-Started source, Dev-Project-Structure, Dev-Build-And-Release), docs/_meta/LOG/REVIEW/screenshots/style-guide, PLAN/AGENT_PLAN/PROGRESS/ROADMAP/audit. Исторические agent/ (кроме v1.5.0), checks/, reports/, run*/bin/.eclipse/build/.gradle/debug.txt, src/, docs/wiki images не тронуты. docs_check check: 0 ошибок (warnings stale до S80). |
| 4 | 2026-12-20 15:31 | S78.2 | d2562a6 | Удалены из git и с диска scripts/__pycache__ (7 отслеживаемых .pyc + 4 локальных кэша); .gitignore: scripts/__pycache__/ заменён на __pycache__/ и *.pyc. Исторические agent/, checks/, reports/ и папки/файлы запуска/сборки (run/, run-gametest/, bin/, .eclipse/, build/, .gradle/, debug.txt) не тронуты; src/, docs/wiki images не менялись; неиспользуемые картинки зафиксированы в AUDIT_DOCS для S80. |
| 5 | 2026-12-20 15:32 | S78.3 | 7ee8dbb | Проверки после переносов: progress150 check — Документы согласованы; docs_check check — 0 ошибок (только warnings stale до S80); test_zombie_textures 46 OK; ./gradlew build BUILD SUCCESSFUL; локальный проверщик Markdown-ссылок (README, docs вне wiki/archive, audit, активные agent v1.5.0) — 0 битых (исправлены README ссылки AGENT_PLANv1_4_3.md и ROADMAPv1_4_3.md); test_compat базово FAIL LimbHUDState.java и creative_inventory базово FAIL (splint+8 носителей) — без изменений, назначены в S79.2/S80.2; git diff 49b2821 -- checks/ reports/ пуст, agent/ изменены только активные v1_5_0 файлы. |
| 6 | 2026-12-20 15:39 | S79.1 | 84805a7 | Проведена статическая ревизия src/ (177 Java-файлов: 172 main + 5 test, 162 ресурса, build.gradle, вспомогательные скрипты; сборка/предупреждения компилятора, логика, безопасность, персистентность, производительность, архитектура). В audit/AUDIT_CODE.md занесены F01–F12 (P2: неверный дефолт minecraft:seeds; общий mutable ItemStack шлема; строгий ResourceLocation.parse битого id дебаффа; null TagKey в StorageIndex; regex test_compat LimbHUDState; флейк/утечка forced-чанков HordeFogGameTest; неиспользуемые interruptUseOnMovement и variantWeightScale; неиспользуемые веса лута (отложено); общий ItemStack в дропе боссов; P3: очистка статических кэшей, мёртвый код/импорты/комментарии), H-01..H-09 проверены; кандидаты S01–S06. Код не менялся, ./gradlew build зелёный. |
| 7 | 2026-12-20 16:27 | S79.2 | 3489cb6 | ./gradlew build BUILD SUCCESSFUL; ./gradlew runGameTestServer: All 467 required tests passed (5.64 мин тесты, общий 18m39s, сохранение мира ~13m); python3 scripts/test_compat.py OK (4 tests). Исправлены F01 дефолт wheat_seeds (тест getDefault), F02 копия стека шлема, F03 tryParse id дебаффа, F04 guard #тега StorageIndex, F05 regex test_compat HUDState, F06 HordeFogGameTest 7x7 соседи/cleanup/timeout 900, F07 interruptUseOnMovement в PlayerTickEvent.Post, F08 variantWeightScale в pick, F10 stack.copy в dropTrophy, F13 убран bus=Bus.MOD (предупреждения ушли), F14 EventState legacy только START_UNKNOWN (-1); F09 (веса лута) отложено записью в audit/TODO.md и Решения; новый батч AuditFixesGameTest s79Audit (7 тестов). Первый прогон 467 с 5 падениями выявил F14 и соседей F06 — повторный 467/467. |
| 8 | 2026-12-20 17:28 | S79.3 | bc4d75c | ./gradlew build BUILD SUCCESSFUL; python3 scripts/test_compat.py 4/4 OK; test_zombie_textures 46/46 OK; ./gradlew runGameTestServer: All 468 required tests passed (тесты 15.00s, общий BUILD SUCCESSFUL 17m07s — сохранение тестового мира). S79.3: F11 очистка PENDING/LAST_SENT/PerformanceBudget в OutbreakStateReset (+тест resetAllClearsStaticQueues), S01 удалено мёртвое поле cumulativeWeights/импорты ZombieVariants, S02 дубль импорта/формат/неиспользуемые импорты Outbreak, S03 комментарии LimbHUD, S04 гейт NightCrowdHandler раз в секунду, S05 применено; S06 отклонён без изменения поведения; HordeFogGameTest(F06) перенесён на чанк тестовой структуры с кольцом 8/1 и восстановлением конфига (безforced-чанков, флейк устранён). Старые миры/NBT/персистентность покрыты GameTest; GameTestServer — серверная проверка; мультиплеер человеком в S81.2. Всего в S79: 467/467 затем 468/468. |
| 9 | 2026-12-20 17:28 | S80.1 | ed83a82 | Обновлён audit/AUDIT_DOCS.md: полная таблица 94 файлов (77 wiki + 17 meta), 73 обязательных страницы созданы, 74 stale, 5 reviewed, 15 без статуса; docs_check.py check: 0 ошибок, 11 предупреждений (все stale), source-файлы существуют, битых ссылок/сирот/маркеров нет; docs/ содержит только wiki/ и _meta/. Зафиксированы новые известные расхождения (удалённые densityBase/densityPerWave в 6 страницах, Dev-Getting-Started 313 GameTest/1.4.1, Ref-Config 140 некорректных строк/неверный maxZombiesPerPlayer, устаревшие INVENTORY/Ref-Model-Catalog, README/CHANGELOG). Структурные ошибки отсутствуют. |
| 10 | 2026-12-20 17:43 | S80.2 | 5170486 | Сверены все 77 страниц wiki и 4 _meta с кодом 1.5.0; исправлены Ref-Config (222 ключа=204+18, корректные дефолты/диапазоны, отдельные строки infectAnimalChance/maxHpArm/maxHpLeg, maxZombiesPerPlayer=0, F09 в supply*Weight), команды (cap/player/world, /outbreakstate), плотность (100+100x(волна-1+дни/10)), 43 яйца, 47+17+5=69 PNG, 112 ключей lang, 46 id каталога, 468 GameTest в 63 классах; Ref-Events переписан по @SubscribeEvent; event NBT тип:старт:тики; wave/event/persistence/network/config-страницы; перегенерированы INVENTORY.md (11/11) и Ref-Model-Catalog.md (46), скрипты дополнены 8 носителями 27-34; найдено F15 ModelGallery 8 новых носителей не в галерее — audit/TODO.md; ./gradlew build BUILD SUCCESSFUL; creative_inventory check OK; model_catalog check OK; docs_check check: Документация согласована, stale пуст. |
| 11 | 2026-12-20 17:49 | S80.3 | 2e0646a | Независимо проверены все 77 страниц wiki, _meta, README, CHANGELOG, DOCS_AGENT/ENV/PERF/inventory/TAB_SPEC/audit. Исправлены: README (1.5.0, ссылки на v1_5_0, дерево, 43 яйца/23 носителя, 47+17+5=69 PNG, шина в вкладке, команды/лимиты/дефолты, Releases, удалены ссылки на docs/textures/*), CHANGELOG [1.5.0] (F01-F08/F10/F13/F14, S01-S05, уборка, документация, F09/F15), DOCS_AGENT (структура), ENV (версии/ссылки), PERF (раздел 1.5.0: 11 item/69 zombie PNG), inventory переписана (110 classes, 178 Java, 204/18 keys, 5 packets, 112 lang), TAB_SPEC (43 яйца), audit/TODO (F09/F15), About-Overview/Dev-Project-Structure/Dev-HowTo-Config, удалены ссылки на удалённый MAPPING.md; Config-Overview/Config-Datapacks возвращены в draft после stale/правок. Проверки: локальные ссылки README/docs/audit — 0 битых; docs_check check — Документация согласована, stale пуст; creative_inventory check OK; model_catalog check OK (46); test_compat 4/4; test_zombie_textures 46/46; ./gradlew build BUILD SUCCESSFUL; ./gradlew test — 36 тестов. F15: ModelGallery не знает 8 носителей 27-34 — записано в audit/TODO.md, CHANGELOG, Dev-Known-Issues; код не менялся. |
| 12 | 2026-12-20 18:11 | S81.1 | f17527f | mod_version=1.5.0; ./gradlew clean build BUILD SUCCESSFUL; build/libs/outbreak-1.5.0.jar 506765 Б, md5 115f012c11a8273e4b8c955953aaacd6; neoforge.mods.toml version=1.5.0, LICENSE в jar; ./gradlew test 36 тестов 0 падений 15 skipped; ./gradlew runGameTestServer All 468 required tests passed (18m03s; второй полный зелёный прогон после S79.3); smoke runServer во временных каталогах: чистый мир Done 3.836s + консольные cap/cap 100/cap, копия мира 1.4.4 (Новый мир (17)) Done 0.709s — NBT wave day=1 wave=3 сохранены, event supply_drop:1 сохранён, limb_data/infection_data без изменений, 0 ERROR; доп. копия мира 1.4.2 (Новый мир (8)) Done 0.780s — wave=5, blue_moon:3, травмы частей и Stage 1 сохранены; test_compat 4/4, test_zombie_textures 46/46, creative_inventory check OK 11/11, model_catalog check OK 46, docs_check check Документация согласована, stale пуст, локальные ссылки 0 битых. Окружение/журнал обновлены. |
| 13 | 2026-12-20 20:32 | S81.2 | 0c37c4a | Владелец подтвердил приёмку 1.5.0 («всё ок») по checks/CHECK-S81.2-02.md после доработок F09/F15. Авто-проверки: ./gradlew clean build BUILD SUCCESSFUL; 36 юнит-тестов; runGameTestServer All 469 required tests passed (10m23s); JAR build/libs/outbreak-1.5.0.jar 507569 Б md5 3c995c57f5f1f3e9a212eac3d3f15eff; smoke чистого мира 0 ERROR; docs_check — Документация согласована, stale пуст; creative_inventory/model_catalog/test_compat/test_zombie_textures OK. |
| 14 | 2026-12-20 20:32 | S81.3 | 227421b | Локальный артефакт передан: build/libs/outbreak-1.5.0.jar, 507569 байт, md5 3c995c57f5f1f3e9a212eac3d3f15eff; заметки к релизу — README.md, CHANGELOG.md [1.5.0], отчёты audit/ (FILE_INVENTORY.md, AUDIT_CODE.md, AUDIT_DOCS.md, TODO.md), чек-листы checks/CHECK-S81.2-01.md/02.md. Публикация (Modrinth/CurseForge/GitHub Release) не выполнялась — нужно отдельное разрешение владельца (правило 10). |

## Журнал сессий

| Дата       | Что сделано | Проверка | Следующий шаг |
| ---------- | --- | --- | --- |
| 2026-12-20 | Подготовлен и уточнён по замечаниям владельца комплект документов 1.5.0 (PLAN/AGENT_PLAN/PROGRESS/ROADMAP в `agent/`): порядок в рабочих файлах (исторические `agent/`/`checks/`/`reports/` не трогать, папки запуска/сборки `run-gametest/`/`run/`/`bin/`/`.eclipse/` пропускать; переносы только корневых служебных документов и `docs/_meta`); отдельный этап S79 — ревизия `src/` (логика, синтаксис, возможные баги, безопасные упрощения для разработчиков без вреда производительности); S80 — wiki обновляет документатор по `DOCS_AGENT.md`, затем основной агент независимо проверяет актуальность и отсутствие несуществующих данных. Задачи S77–S81 (14 задач), база 1.4.4 (`49b2821`), ветка `dev-1.5.0`; изучены фактические файлы, `docs_check.py status/check/stale` (73 обязательных страницы, 63 устаревших, 0 ошибок, 11 предупреждений), известные дефекты README/Ref-Config/wiki зафиксированы в PLAN раздел 4.3. Правки кода/файлов не выполнялись; комплект утверждён владельцем. | `progress150 check` после создания/уточнения комплекта; `python3 scripts/docs_check.py status/check/stale` (только чтение). | S77.1: подтвердить базу 1.4.4, поставить `1.5.0-dev`, прогнать clean build/test/GameTest и зафиксировать окружение. |
| 2026-12-20 | S77.1: подтверждена база 1.4.4 (`49b2821`, тег `v1.4.4`, ветка `dev-1.5.0`), установлена версия `1.5.0-dev`; выполнены `./gradlew clean build` (успех, 2 предупреждения `EventBusSubscriber.Bus.MOD` deprecated + unchecked), `./gradlew test` (36 тестов, 0 падений, 15 skipped), `./gradlew runGameTestServer` (460 тестов, 459 прошло, 1 упал: `daytimehordestartswithonebudgetedbatch`, флейк `HordeFogGameTest`), `docs_check.py` (0 ошибок, 63 stale, 11 предупреждений), `test_compat.py` (FAIL: `LimbHUDState.java`), `test_zombie_textures.py` (46 OK), `creative_inventory.py check` (FAIL: каталог без `splint` и 8 носителей). Факты зафиксированы в «Окружение»; базовые расхождения не маскируются, назначены в S79/S80. | `./gradlew clean build` BUILD SUCCESSFUL; `./gradlew test` 36/0/15; `./gradlew runGameTestServer` 460, 1 failed (флейк); `docs_check` 0 ошибок/63 stale; `test_compat` 1 fail; `test_zombie_textures` 46 OK; `creative_inventory check` fail. | S77.2: инвентаризация файлов и реестры `FILE_INVENTORY.md`, `AUDIT_CODE.md`, `AUDIT_DOCS.md`. |
| 2026-12-20 | Сессия релиза 1.5.0 (S77.1–S81.2): S77 база 1.4.4/инвентаризация; S78 уборка и переносы (`docs/_meta`, `audit/`, `.gitignore`, удалены `__pycache__`); S79 ревизия `src/` (исправлены F01–F08, F10, F13, F14 + `AuditFixesGameTest`; упрощения S01–S05, отклонён S06; F09 отложен; 468/468 GameTest); S80 прогон докуменатора и независимая сверка всех 77 страниц, README/CHANGELOG/[1.5.0], ENV/PERF/DOCS_AGENT/inventory/TAB_SPEC, генераторы `INVENTORY.md`/`Ref-Model-Catalog.md`, локальные ссылки; S81.1 `mod_version=1.5.0`, clean build, 36 юнит-тестов, 468/468 GameTest, smoke чистого мира и копий 1.4.4/1.4.2 (0 ERROR, NBT сохранён), JAR 506765 Б md5 `115f012c11a8273e4b8c955953aaacd6`; S81.2 создан чек-лист `checks/CHECK-S81.2-01.md`; владелец потребовал доработки F09/F15 — формула весов лута и 8 носителей 27–34 в галерее/моделях реализованы и проверены (GameTest 469/469, JAR 507 569 Б md5 `3c995c57f5f1f3e9a212eac3d3f15eff`); повторный чек-лист `CHECK-S81.2-02.md` подтверждён владельцем «всё ок». S81.3: локальный JAR, размер, md5 и заметки переданы владельцу; публикация не выполнялась (правило 10). | `./gradlew clean build` BUILD SUCCESSFUL; `runGameTestServer` All 468 required tests passed; `test_compat` 4/4; `test_zombie_textures` 46/46; `creative_inventory` OK; `model_catalog` OK; `docs_check` чисто/`stale` пуст; smoke server 0 ERROR; `progress150 check` — Документы согласованы. | Ждать ответа владельца по `checks/CHECK-S81.2-01.md`; при ОК — `check-result S81.2 --result ok` → `done S81.2` → S81.3 (передача JAR без публикации). При замечаниях — `check-result --result fail --error ...`, исправить и повторить проверку. |

## Решения и допущения

| Тема | Решение / допущение | Задача |
| --- | --- |:--:|
| «Мусор» | Удаляются из git/диска только `scripts/__pycache__/*.pyc` и подобный кэш служебных каталогов; исторические `agent/` (кроме активного комплекта 1.5.0), `checks/`, `reports/` не удаляются и не переносятся; папки/файлы запуска и сборки (`run/`, `run-gametest/`, `bin/`, `.eclipse/`, `build/`, `.gradle/`, `debug.txt`) пропускаются и не трогаются. | S78.2 |
| «Убрать лишние файлы по папкам» | `ENV.md`/`PERF.md` → `docs/_meta/`, `TODO.md` → `audit/TODO.md`, старые материалы `docs/_meta/fixes/`, `release-page.md` → `docs/_meta/archive/`, отчёты ревизий → `audit/`; `DOCS_AGENT.md` остаётся в корне рядом с `AGENTS.md` (docs_check сканирует docs/ как вики и ругается на маркеры инструкции); `docs/` содержит только wiki/ и _meta/; `docs/wiki/` пути и `src/` не меняются. | S78.1 |
| Объём ревизии `src/` | Отдельный этап S79: весь `src/main/java`, `src/main/resources`, `src/test`, `build.gradle` и вспомогательные скрипты; `scripts/progress.py` не меняется; проверяются логика, синтаксис/сборка, возможные баги, безопасность, персистентность, производительность. | S79.1 |
| Упрощения кода | Только безопасные для поведения, форматов, публичных идентификаторов и производительности; применяются в S79.3 отдельными `refactor`-коммитами; рискованные/спорные отклоняются с причиной; проверка сборкой/тестами/повторным GameTest/сравнением нагрузки. | S79.3 |
| F09: веса лута | `supplyMedWeight`/`supplyFoodWeight`/`supplyBonusWeight` в `SupplyDropHandler.buildCrateLoot()` фактически не влияют на случайный лут (ключи объявлены и описаны, но алгоритм PLAN 1.4.4 не задан). В 1.5.0 баланс не менять; отложено до решения владельца, запись в `audit/TODO.md`; документация в S80 не должна утверждать работу весов. | S79.2 |
| Приоритет исправлений | P0/P1/P2 исправляются в S79.2 с регрессионными тестами; P3/упрощения откладываются в `TODO.md`/журнал или S79.3; исправление, меняющее баланс без явного бага, требует `block` и вопроса владельцу. | S79.2 |
| Дефектов не найдено | Если ревизия не подтверждает P0–P2, это фиксируется в `AUDIT_CODE.md` с перечнем проверенных областей и командами; выдуманные правки/баги запрещены. | S79.2 |
| Документация | Описывает фактический код 1.5.0; wiki обновляет документатор по `DOCS_AGENT.md` (S80.2), затем основной агент независимо проверяет все страницы на устаревшие/несуществующие данные (S80.3); исторические планы в `agent/` не переписываются; `reviewed`-страницы не трогаются без `stale`/ошибки; статус `reviewed` ставит только человек. | S80.2–S80.3 |
| Критерий документации | `python3 scripts/docs_check.py check` печатает «Документация согласована.» (0 ошибок, 0 предупреждений); `stale` пуст. | S80.2 |
| Базовая линия тестов | Фиксируется на S77.1 по факту (ожидается 459/459 GameTest и 36 юнит-тестов); расхождение записывается в «Окружение» и «Журнал сессий». | S77.1 |
| Публикация | Не выполняется; S81.3 — остановка и передача локального JAR 1.5.0. | S81.3 |
| F15: галерея носителей | Найдено в S80.3: `ModelGallery.CARRIER_IDS`/`originFor` не знают 8 носителей 27–34 (`/outbreak gallery carriers` показывает 16, `/outbreak model origin_bee` даёт origin 0). В 1.5.0 код не менялся (документация и `audit/TODO.md` это фиксируют); исправление — после решения владельца в 1.5.x. | S80.3 |

## Сценарии воспроизведения на 1.4.4

База — 1.4.4. Для проверок структуры/документации игра не нужна; для регрессии и исправлений — отдельный мир с командами или копия мира 1.4.4, сложность не ниже лёгкой. Сохранять seed (`/seed`), координаты (F3), `outbreak-common.toml`, время суток, вывод `/outbreak info`, `/outbreak state`, `run/logs/latest.log`, скриншоты. Причины, выведенные из кода, не считаются подтверждёнными игровым запуском.

| №   | Что проверить | Ожидание 1.5.0 и точка проверки | Задача |
|:---:| --- | --- |:--:|
| 1 | Чистая сборка и запуск из репозитория после S78: `./gradlew clean build`, `./gradlew runClient`, `./gradlew runServer`; открыть README/wiki. | Проект собирается, клиент и сервер стартуют, мод загружается как в 1.4.4; ссылки README/wiki ведут на существующие файлы; в корне нет перенесённых служебных документов; исторические `agent/`/`checks/`/`reports/` на месте. | S78.3, S81.2 |
| 2 | Регрессия 1.4.4 в чистом мире и на копии мира 1.4.4: волны/заражение/лечение, части тела и HUD, дебаффы, события (кровавая/голубая луна, туман, ящик), ночной рейд деревни, ванильные рейды запрещены, вариации 8 видов и иммунитет, яйца. | Поведение совпадает с 1.4.4 (кроме явно исправленных дефектов из `AUDIT_CODE.md`), старые данные не сбрасываются (волна, события, части, иммунитет), ошибок мода в логе нет. | S81.2 |
| 3 | Мультиплеер/сеть: второй игрок входит/выходит, переподключение, `/outbreakstate` от не-оператора, `/outbreak ...` от не-оператора. | Команды оператора недоступны без прав, `/outbreakstate` показывает только себя и ничего не меняет; пакеты не спамят (DEBUG/лог), у второго игрока корректные HUD/состояние после входа. | S79.2, S81.2 |
| 4 | Каждый подтверждённый P0–P2 дефект из `AUDIT_CODE.md` | Сценарий воспроизведения из отчёта больше не воспроизводится; регрессионный тест проходит. | S79.2, S81.2 |
| 5 | Документация: README, `CHANGELOG.md`, несколько ключевых страниц wiki (`Home`, `About-*`, `Config-*`, `Dev-*`, `Ref-*`), `docs_check.py check/stale`; упрощения S79.3 не сломали поведение. | Текст соответствует коду 1.5.0, нет устаревших/несуществующих данных (проверено документатором и основным агентом), `docs_check.py check` — «Документация согласована.», `stale` пуст, битых ссылок нет. | S80.3, S81.2 |

## Запросы на проверку человеком

| №   | Дата       | Цель  | Файл | Запрос | Статус | Результат |
|:---:| ---------- | ----- | --- | --- | -------- | --- |
| 1 | 2026-12-20 | S81.2 | checks/CHECK-S81.2-01.md | Приёмка релиза Outbreak 1.5.0: уборка, ревизия src и документации, регрессия 1.4.4, сервер | не пройдена | Владелец не принял известные ограничения 1.5.0: F09 — задать формулу весов лута; F15 — добавить новых носителей 27-34 в галерею/модели везде. |
| 2 | 2026-12-20 | S81.2 | checks/CHECK-S81.2-02.md | Приёмка релиза Outbreak 1.5.0 (после доработок F09/F15): уборка, ревизия src и документации, регрессия 1.4.4, сервер | пройдена | Владелец подтвердил: всё ок по чек-листу CHECK-S81.2-02 (F09 формула весов лута, F15 8 носителей в галерее/моделях, регрессия 1.4.4, сервер, документация). |

## Попытки исправления ошибок

| №   | Дата | Задача | Ошибка | Что изменили и что получилось | Результат | Отчёт |
|:---:| ---- |:------:| ------ | ----------------------------- | --------- | ----- |
| 1 | 2026-12-20 | S81.2 | known-limitations | проверка человеком: Владелец не принял известные ограничения 1.5.0: F09 — задать формулу весов лута; F15 — добавить новых носителей 27-34 в галерею/модели везде. | fail | решено |
| 2 | 2026-12-20 | S81.2 | known-limitations | F09 — задана формула весов лута и покрыта тестом randomModeWeightFormula; F15 — 8 новых носителей 27-34 добавлены в ModelGallery.CARRIER_IDS/originFor (carriers=24, all=44), ModelGalleryGameTest обновлён; ./gradlew clean build BUILD SUCCESSFUL; GameTest 469/469; smoke чистого мира 0 ERROR; документация/CHANGELOG/README обновлены. | ok | — |

## Блокеры и вопросы к человеку

| №   | Дата       | Задача | Причина | Что нужно | Статус |
|:---:| ---------- |:------:| --- | --- | ------ |
| — | — | — | _пока нет_ | — | — |
