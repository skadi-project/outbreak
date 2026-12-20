# Инвентаризация файлов проекта Outbreak для релиза 1.5.0 (S77.2)

Дата: 2026-12-20 · База: 1.4.4 (`49b2821`, ветка `dev-1.5.0`) · Статус: черновик S77.2

Правила этого релиза (см. `PLANv1_5_0.md`): **не трогаем** исторические `agent/` (кроме активного комплекта 1.5.0), `checks/`, `reports/`; **пропускаем** файлы и папки запуска/сборки: `run/`, `run-gametest/`, `bin/`, `.eclipse/`, `build/`, `.gradle/`, `debug.txt`. В S78 меняются только корневые служебные документы, `docs/_meta/archive/`, `scripts/__pycache__` и `.gitignore`/ссылки; `src/` и `docs/wiki/` в S78 не меняются.

## 1. Сводка каталогов (локально, на 2026-12-20)

| Каталог/файл | Размер | Отслеживается git | Решение |
|---|---:|---|---|
| `agent/` | 2,2 МБ | 48 файлов (вкл. активные 4 файла 1.5.0) | исторические файлы 1.0–1.4.4 **не трогать**; активный комплект 1.5.0 ведётся |
| `checks/` | 868 КБ | 19 файлов (остальные игнорируются) | **не трогать** (историческая папка, в т.ч. исходники `infected_zombie/`, `var-1/`) |
| `reports/` | 1,6 МБ | 2 файла (`BUG-S57.3-01/ADVICE.md`, `REPORT.md`) | **не трогать** (историческая папка, включая zip/attachments) |
| `docs/wiki/` | 48 МБ | 77 `.md` + 67 картинок | пути и имена не менять; содержание обновляет документатор в S80 |
| `docs/_meta/` | 288 КБ | 15 файлов | `fixes/**`, `release-page.md` → `docs/_meta/archive/` (S78.1); `ENV.md`, `PERF.md` перенесены сюда; остальные обновить в S80 |
| `scripts/` | 888 КБ (с `__pycache__`) | 15 файлов, из них 7 `.pyc` в `__pycache__` | `.pyc` убрать из git и удалить (S78.2); остальные проверить в S78.3/S79; `progress.py` не менять |
| `models/` | 56 КБ | 11 файлов (`tests/README.md` + 10 PNG) | оставить (фикстуры `test_zombie_textures.py`) |
| `client-mods/` | 12 МБ (локально) | 1 файл (`README.md`), jar игнорируются | оставить локально; README проверить при необходимости |
| `TODO.md` | 4 КБ | **не отслеживается** | перенести в `audit/TODO.md` и взять под git (S78.1); не в `docs/_meta`, т.к. маркер «TODO» даёт ошибку `docs_check.py` |
| `audit/` | 3 отчёта + TODO | да (после S77.2/S78.1) | `FILE_INVENTORY.md`, `AUDIT_CODE.md`, `AUDIT_DOCS.md`, `TODO.md`; вне `docs/`, чтобы `docs_check.py` не сканировал рабочие отчёты как вики |
| `run/` | 454 МБ | игнорируется | **пропустить, не трогать** |
| `run-gametest/` | 3,2 ГБ | игнорируется | **пропустить, не трогать** |
| `bin/`, `.eclipse/`, `build/`, `.gradle/`, `.vscode/` | локальные | игнорируются (`.vscode` не отслеживается) | **пропустить/не трогать** |
| `debug.txt` | 372 КБ | игнорируется | **пропустить, не трогать** (файл запуска/отладки) |
| `scripts/__pycache__/` | локально | 7 `.pyc` отслеживаются, несмотря на `.gitignore` | удалить из git и с диска (S78.2) |
| `checks/`, `reports/` локальные неотслеживаемые | — | игнорируются | **не трогать** (исторические папки) |

## 2. Отслеживаемые файлы вне `src/` и `docs/wiki/images/` (снимок S77.2: 205 файлов)

Это полный список по `git ls-files` на момент S77.2; для каждого файла указано решение по S78–S80.

**Фактическое состояние после S78.1–S78.2:** 202 отслеживаемых файла вне `src/` и `docs/wiki/images/` (добавлены 3 отчёта `audit/` и `audit/TODO.md`, удалены 7 `.pyc`). Перенесены: `ENV.md` → `docs/_meta/ENV.md`, `PERF.md` → `docs/_meta/PERF.md`, `TODO.md` → `audit/TODO.md`, `docs/_meta/fixes/**` и `docs/_meta/release-page.md` → `docs/_meta/archive/`; `DOCS_AGENT.md` остался в корне; `docs/` содержит только `wiki/` и `_meta/`; отчёты — в `audit/`. Исторические `agent/`, `checks/`, `reports/` и папки/файлы запуска/сборки не изменялись, `scripts/__pycache__` удалён из git и с диска, `.gitignore` обновлён (`__pycache__/`, `*.pyc`).

| Файл | Размер, Б | Назначение / решение |
|---|---:|---|
| `.gitattributes` | 252 | оставить (файл проекта) |
| `.github/workflows/build.yml` | 717 | оставить (сборка/CI) |
| `.gitignore` | 680 | оставить (файл проекта) |
| `AGENTS.md` | 8326 | оставить (файл проекта) |
| `CHANGELOG.md` | 47849 | оставить (файл проекта) |
| `DOCS_AGENT.md` | 70589 | оставить в корне (рядом с `AGENTS.md`); в `docs/` его нельзя — docs_check ругается на маркеры инструкции (S78.1) |
| `ENV.md` | 23491 | перенесён в `docs/_meta/ENV.md` (S78.1) |
| `LICENSE` | 1070 | оставить (файл проекта) |
| `PERF.md` | 3409 | перенесён в `docs/_meta/PERF.md` (S78.1) |
| `README.md` | 46353 | оставить (файл проекта) |
| `agent/AGENT_PLANv1_0_0.md` | 71658 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_1_0.md` | 64941 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_2_0.md` | 48057 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_2_1.md` | 52713 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_3_0.md` | 45325 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_3_1.md` | 46413 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_4_0.md` | 55437 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_4_1.md` | 15549 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_4_2.md` | 15311 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_4_3.md` | 16546 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_4_4.md` | 23490 | не трогать (исторический файл) |
| `agent/AGENT_PLANv1_5_0.md` | 42561 | оставить (активный комплект 1.5.0) |
| `agent/PLANv1_0_0.md` | 28262 | не трогать (исторический файл) |
| `agent/PLANv1_1_0.md` | 36201 | не трогать (исторический файл) |
| `agent/PLANv1_2_0.md` | 22169 | не трогать (исторический файл) |
| `agent/PLANv1_2_1.md` | 30827 | не трогать (исторический файл) |
| `agent/PLANv1_3_0.md` | 20287 | не трогать (исторический файл) |
| `agent/PLANv1_3_1.md` | 31198 | не трогать (исторический файл) |
| `agent/PLANv1_4_0.md` | 40901 | не трогать (исторический файл) |
| `agent/PLANv1_4_1.md` | 11127 | не трогать (исторический файл) |
| `agent/PLANv1_4_2.md` | 12449 | не трогать (исторический файл) |
| `agent/PLANv1_4_3.md` | 16721 | не трогать (исторический файл) |
| `agent/PLANv1_4_4.md` | 28602 | не трогать (исторический файл) |
| `agent/PLANv1_5_0.md` | 47826 | оставить (активный комплект 1.5.0) |
| `agent/PROGRESSv1_0_0.md` | 256032 | не трогать (исторический файл) |
| `agent/PROGRESSv1_1_0.md` | 128832 | не трогать (исторический файл) |
| `agent/PROGRESSv1_2_0.md` | 85067 | не трогать (исторический файл) |
| `agent/PROGRESSv1_2_1.md` | 92778 | не трогать (исторический файл) |
| `agent/PROGRESSv1_3_0.md` | 69722 | не трогать (исторический файл) |
| `agent/PROGRESSv1_3_1.md` | 105712 | не трогать (исторический файл) |
| `agent/PROGRESSv1_4_0.md` | 105183 | не трогать (исторический файл) |
| `agent/PROGRESSv1_4_1.md` | 36775 | не трогать (исторический файл) |
| `agent/PROGRESSv1_4_2.md` | 89381 | не трогать (исторический файл) |
| `agent/PROGRESSv1_4_3.md` | 73439 | не трогать (исторический файл) |
| `agent/PROGRESSv1_4_4.md` | 54788 | не трогать (исторический файл) |
| `agent/PROGRESSv1_5_0.md` | 32096 | оставить (активный комплект 1.5.0) |
| `agent/ROADMAPv1_0_0.md` | 28387 | не трогать (исторический файл) |
| `agent/ROADMAPv1_1_0.md` | 17036 | не трогать (исторический файл) |
| `agent/ROADMAPv1_2_0.md` | 15553 | не трогать (исторический файл) |
| `agent/ROADMAPv1_2_1.md` | 17608 | не трогать (исторический файл) |
| `agent/ROADMAPv1_3_0.md` | 14238 | не трогать (исторический файл) |
| `agent/ROADMAPv1_3_1.md` | 15141 | не трогать (исторический файл) |
| `agent/ROADMAPv1_4_0.md` | 19463 | не трогать (исторический файл) |
| `agent/ROADMAPv1_4_1.md` | 9501 | не трогать (исторический файл) |
| `agent/ROADMAPv1_4_2.md` | 7683 | не трогать (исторический файл) |
| `agent/ROADMAPv1_4_3.md` | 9267 | не трогать (исторический файл) |
| `agent/ROADMAPv1_4_4.md` | 13823 | не трогать (исторический файл) |
| `agent/ROADMAPv1_5_0.md` | 14456 | оставить (активный комплект 1.5.0) |
| `build.gradle` | 9925 | оставить (файл проекта) |
| `checks/CHECK-S52.5-01.md` | 5197 | не трогать (историческая папка) |
| `checks/CHECK-S52.5-02.md` | 1024 | не трогать (историческая папка) |
| `checks/CHECK-S53.3-01.md` | 3117 | не трогать (историческая папка) |
| `checks/CHECK-S54.3-01.md` | 3324 | не трогать (историческая папка) |
| `checks/CHECK-S57.1-01.md` | 3864 | не трогать (историческая папка) |
| `checks/CHECK-S57.1-02.md` | 3652 | не трогать (историческая папка) |
| `checks/CHECK-S57.1-03.md` | 4213 | не трогать (историческая папка) |
| `checks/CHECK-S57.1-04.md` | 4045 | не трогать (историческая папка) |
| `checks/CHECK-S57.2-01.md` | 4553 | не трогать (историческая папка) |
| `checks/CHECK-S57.3-01.md` | 4119 | не трогать (историческая папка) |
| `checks/CHECK-S58.1-01.md` | 4105 | не трогать (историческая папка) |
| `checks/CHECK-S58.1-02.md` | 3466 | не трогать (историческая папка) |
| `checks/CHECK-S58.2-01.md` | 8269 | не трогать (историческая папка) |
| `checks/CHECK-S58.2-02.md` | 5157 | не трогать (историческая папка) |
| `checks/CHECK-S59.2-01.md` | 7059 | не трогать (историческая папка) |
| `checks/CHECK-S60.1-01.md` | 5836 | не трогать (историческая папка) |
| `checks/CHECK-S60.2-01.md` | 7417 | не трогать (историческая папка) |
| `checks/CHECK-S61.1-01.md` | 5947 | не трогать (историческая папка) |
| `checks/CHECK-S62.2-01.md` | 8916 | не трогать (историческая папка) |
| `client-mods/README.md` | 934 | оставить (README; jar игнорируются) |
| `docs/_meta/LOG.md` | 65533 | оставить (служебное документации; обновить S80) |
| `docs/_meta/REVIEW.md` | 7885 | оставить (служебное документации; обновить S80) |
| `docs/_meta/creative/INVENTORY.md` | 12035 | оставить (служебное документации; обновить S80) |
| `docs/_meta/creative/TAB_SPEC.md` | 9407 | оставить (служебное документации; обновить S80) |
| `docs/_meta/fixes/CAPS.md` | 15058 | перенести в docs/_meta/archive/ (S78.1) |
| `docs/_meta/fixes/FIXES_1_2_1.md` | 36077 | перенести в docs/_meta/archive/ (S78.1) |
| `docs/_meta/fixes/FIX_SPEC.md` | 40148 | перенести в docs/_meta/archive/ (S78.1) |
| `docs/_meta/fixes/LICENSE_CHECK_1_2_1.md` | 3982 | перенести в docs/_meta/archive/ (S78.1) |
| `docs/_meta/fixes/PERF.md` | 5442 | перенести в docs/_meta/archive/ (S78.1) |
| `docs/_meta/fixes/REGRESSION_1_2_1.md` | 6893 | перенести в docs/_meta/archive/ (S78.1) |
| `docs/_meta/fixes/SPAWN_CAP.md` | 18941 | перенести в docs/_meta/archive/ (S78.1) |
| `docs/_meta/inventory.md` | 17890 | оставить (служебное документации; обновить S80) |
| `docs/_meta/release-page.md` | 14573 | перенести в docs/_meta/archive/ (S78.1) |
| `docs/_meta/screenshots-needed.md` | 5268 | оставить (служебное документации; обновить S80) |
| `docs/_meta/style-guide.md` | 2605 | оставить (служебное документации; обновить S80) |
| `docs/wiki/About-Creative-Tab.md` | 15104 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-Events.md` | 10893 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-FAQ.md` | 15559 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-Glossary.md` | 8516 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-Infection.md` | 11180 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-Items-And-Recipes.md` | 14259 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-Limbs.md` | 10552 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-Overview.md` | 5341 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-Waves.md` | 4602 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-World-Rules.md` | 6801 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/About-Zombies.md` | 19935 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Client.md` | 5461 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Commands.md` | 5577 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Cookbook.md` | 4163 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Datapacks.md` | 3651 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Overview.md` | 6071 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Presets.md` | 3061 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Server-Admin.md` | 7312 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Server.md` | 15835 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Config-Troubleshooting.md` | 5085 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Architecture.md` | 8807 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Build-And-Release.md` | 5974 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Code-Map.md` | 15730 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Code-Style.md` | 3817 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Debugging.md` | 4610 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Extension-Points.md` | 4501 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Getting-Started.md` | 1802 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-HowTo-AI-Skill.md` | 3327 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-HowTo-Config-Option.md` | 3147 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-HowTo-Event.md` | 3553 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-HowTo-Item-And-Recipe.md` | 3629 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-HowTo-Sound-And-Lang.md` | 3348 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-HowTo-Zombie-Variant.md` | 4951 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Known-Issues.md` | 3923 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Model-Archetypes.md` | 12161 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Model-Performance.md` | 6523 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Model-Spec.md` | 12046 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Model-Style.md` | 10791 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Model-Textures-V1.md` | 4552 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Overview.md` | 3633 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Package-Client.md` | 7545 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Package-Config.md` | 4295 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Package-Core.md` | 9611 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Package-Event.md` | 4261 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Package-Infection.md` | 6549 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Package-Item.md` | 6149 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Package-Mob.md` | 5936 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Package-World.md` | 4196 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Project-Structure.md` | 4119 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Events.md` | 11885 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Infection.md` | 9550 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Limbs.md` | 15716 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Networking.md` | 4317 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Performance.md` | 5612 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Persistence.md` | 6688 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Spawning.md` | 15861 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Wave.md` | 4237 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-System-Zombie-AI.md` | 6191 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Testing.md` | 8825 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Dev-Writing-An-Addon.md` | 4827 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Home.md` | 10820 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Player-Events-Guide.md` | 3507 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Player-First-Days.md` | 3645 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Player-Healing-Guide.md` | 8514 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Player-Installation.md` | 1903 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Player-Singleplayer-Vs-Multiplayer.md` | 2860 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Player-Troubleshooting.md` | 5898 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Ref-Commands.md` | 9027 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Ref-Config.md` | 34447 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Ref-Data-Files.md` | 7893 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Ref-Events.md` | 8543 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Ref-Lang-Keys.md` | 15391 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Ref-Model-Catalog.md` | 8309 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Ref-Network.md` | 5106 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/Ref-Registry.md` | 10679 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/_Footer.md` | 221 | оставить (wiki, правки содержания в S80) |
| `docs/wiki/_Sidebar.md` | 1961 | оставить (wiki, правки содержания в S80) |
| `gradle.properties` | 2009 | оставить (файл проекта) |
| `gradle/wrapper/gradle-wrapper.jar` | 43764 | оставить (сборка/CI) |
| `gradle/wrapper/gradle-wrapper.properties` | 252 | оставить (сборка/CI) |
| `gradlew` | 8733 | оставить (файл проекта) |
| `gradlew.bat` | 2843 | оставить (файл проекта) |
| `models/tests/README.md` | 1894 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_alpha.png` | 614 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_colors.png` | 274 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_empty.png` | 96 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_empty_zone.png` | 541 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_flat.png` | 157 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_hat_painted.png` | 625 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_headonly.png` | 111 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_magenta.png` | 117 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_opaque_bg.png` | 157 | оставить (фикстуры тестов) |
| `models/tests/fixtures/bad_size.png` | 120 | оставить (фикстуры тестов) |
| `reports/BUG-S57.3-01/ADVICE.md` | 1306 | не трогать (историческая папка) |
| `reports/BUG-S57.3-01/REPORT.md` | 13813 | не трогать (историческая папка) |
| `scripts/__pycache__/make_models.cpython-314.pyc` | 56601 | удалить и убрать из git (S78.2) |
| `scripts/__pycache__/modelgen.cpython-314.pyc` | 43242 | удалить и убрать из git (S78.2) |
| `scripts/__pycache__/models.cpython-314.pyc` | 39799 | удалить и убрать из git (S78.2) |
| `scripts/__pycache__/preview_models.cpython-314.pyc` | 27134 | удалить и убрать из git (S78.2) |
| `scripts/__pycache__/test_models.cpython-314.pyc` | 32729 | удалить и убрать из git (S78.2) |
| `scripts/__pycache__/test_zombie_textures.cpython-314.pyc` | 59271 | удалить и убрать из git (S78.2) |
| `scripts/__pycache__/zombie_textures.cpython-314.pyc` | 102299 | удалить и убрать из git (S78.2) |
| `scripts/creative_inventory.py` | 29629 | оставить (проверка S78.3/S79) |
| `scripts/docs_check.py` | 22344 | оставить (проверка S78.3/S79) |
| `scripts/model_catalog.py` | 15759 | оставить (проверка S78.3/S79) |
| `scripts/progress.py` | 53340 | оставить (проверка S78.3/S79) |
| `scripts/test_compat.py` | 4615 | оставить (проверка S78.3/S79) |
| `scripts/test_zombie_textures.py` | 26611 | оставить (проверка S78.3/S79) |
| `scripts/texture_swap.py` | 63854 | оставить (проверка S78.3/S79) |
| `scripts/zombie_textures.py` | 76897 | оставить (проверка S78.3/S79) |
| `settings.gradle` | 162 | оставить (файл проекта) |

## 3. `src/` (не менять в S78; ревизия в S79)

| Часть | Состав | Объём |
|---|---|---:|
| `src/main/java` | 172 Java-файла: 168 в корневом пакете `com.skadiproject.outbreak`, `entity/InfectedZombie.java`, `mixin/MobEffectInstanceAccessor.java`, `mixin/MobEffectInstanceMixin.java`, `mixin/client/BloodMoonSkyMixin.java` | ~34 тыс. строк с тестами |
| `src/test/java` | 5 файлов юнит-тестов (`ItemTextureTest`, `OutbreakTest`, `ResourceTextureTest`, `SimpleTest`, `WaveCalculatorTest`) | 36 `@Test`, 0 падений, 15 skipped на S77.1 |
| `src/main/resources` | 162 файла: 69 текстур `infected_zombie`, 19 JSON видов зомби, 17 loot modifiers, 11 моделей/11 текстур предметов, 9 рецептов, 9 advancement-рецептов, 3 damage_type, 2 lang, 2 loot_table сущностей, blockstates/модели блока, звуки и др. | — |
| Тесты GameTest | 62 класса `*GameTest*.java` в `src/main/java` | 460 тестов в прогоне S77.1 (459 прошло, 1 флейк `daytimehordestartswithonebudgetedbatch`) |

## 4. Локальные/игнорируемые материалы и риски

- `scripts/__pycache__/*.pyc` (7 отслеживаемых файлов: `make_models`, `modelgen`, `models`, `preview_models`, `test_models`, `test_zombie_textures`, `zombie_textures`) — единственный отслеживаемый «мусор»; удалить в S78.2.
- `TODO.md` в корне не отслеживается и содержит пользовательский список идей; перенести в `audit/TODO.md`, не потерять содержимое.
- Корневые `ENV.md`, `PERF.md` перенесены в `docs/_meta/`, `TODO.md` — в `audit/TODO.md`; `DOCS_AGENT.md` остаётся в корне рядом с `AGENTS.md` (иначе `docs_check.py` видит его как страницу вики/меты с маркерами). Ссылки и `source:` обновлены в S78.1/S78.3.
- `docs/_meta/fixes/**` (7 файлов 1.2.1) и `docs/_meta/release-page.md` — исторические материалы; перенести в `docs/_meta/archive/`, не удалять.
- `docs/_meta/creative/INVENTORY.md` устарел: отсутствуют `outbreak:splint` и 8 носителей (bee, dolphin, fox, goat, llama, panda, polar_bear, wolf) — пересобрать генератором в S80.2.
- `checks/` и `reports/` намеренно остаются историческими и не чистятся; `progress.py` использует их как рабочие каталоги для новых `CHECK-*.md`/`BUG-*`.
- Запуск/сборка (`run/`, `run-gametest/`, `bin/`, `.eclipse/`, `build/`, `.gradle/`, `debug.txt`) пропускаются и в план уборки не входят.
- Исторические `agent/` (44 файла прошлых версий + 4 активных 1.5.0) не переносятся и не переписываются.
