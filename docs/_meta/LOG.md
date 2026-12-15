---
title: Журнал документатора
audience: all
status: draft
source: [DOCS_AGENT.md]
updated: 2026-12-13
commit: ab31e21
---

# Журнал документатора

### 2026-12-15 · документатор: синхронизация вики с патчем 1.4.2 (по указанию оркестратора)
- Протокол DOCS_AGENT: status (очередь: About-Events), check (0 ОШИБОК; 2 прежних предупреждения про source «PROGRESS.md» в Dev-Known-Issues/Dev-Testing — корневой файл удалён владельцем, вне рамок патча), сверка с кодом 1.4.2, только патч-места + метаданные сверенных страниц; коммит не делал (человек).
- Очередь: About-Events (2 коммита устарел) — «Ящик с припасами»: толпа только по первому открытию (interval `supplyCrowdTimerMinutes`, лимиты `supplyCrowdCount`/бюджетов, NBT-флаг выпуска, установка/разрушение/переустановка/перезагрузка чанка не спавнят); «Кровавая луна»: анонс ровно один на старт (announceOnStart), ночной тик/смена суток/вторая ночь/повторный запуск/рестарт/переподключение не дублируют, при входе в Верхнем мире — личное сообщение в чат без титула и звука. Орда: выбор позиции ограничен `hordePlacementAttempts`, в счёт лимита — удачные добавления (S57.3).
- About-Items-And-Recipes + Ref-Data-Files: рецепт кожи 4 гнилой плоти + 1 антисептик → 4 кожи (shapeless, 5 ингредиентов); 3 плоти — нет результата; 8 плоти одним крафтом не сходятся (2 антисептика на два крафта, с одним остаётся 4 плоти); назначение антисептика «4 плоти → 4 кожи»; Ref-Data-Files — строка recipe/leather_from_rotten_flesh.json. Лечебное применение не менялось.
- Player-Events-Guide: шаги 3 (ящик: толпа только по первому открытию; установка/разрушение/переустановка/перезагрузка чанка — нет толпы).
- Dev-System-Events: старт blood_moon/blue_moon → один анонс на старт (S60.1); supply_drop → толпа только первое открытие, putIfAbsent, интервал, лимиты, NBT-флаг, очередь в памяти сервера (S60.2).
- Dev-System-Spawning: цель обычного спавна `targetForTime` (ночная `densityWaveStart` 100 в первый день волны 1 + `densityWaveIncrement` 100 за волну по дням; дневная `ceil(ночная × densityDayMultiplier)` 0.5 → 50 на волне 1), `/outbreak info` печатает цель, cap — верхняя граница цели (S57.1/57.2); явление низкой цели 50 из старой формулы densityBase/perWave заменено.
- Релиз-версии: Home (блок «В 1.4.2» + таблица 1.4.2), _Footer (1.4.2), About-Overview (таблица 1.4.2 + регрессия 426/426), Dev-Build-And-Release (`outbreak-1.4.2.jar`, 477 354 байт, md5 91c20ee494f2d41a22afface4c193788, 426/426, smoke на копии 1.4.1 без сброса dat, mod_version 1.4.2).
- Ref-Config: 7 ключей 1.4.2 добавлены в прошлой документатор-сессии (densityWaveStart/densityWaveIncrement/densityDayMultiplier, hordeRingWidth/hordePlacementAttempts, villageRaidVillagerRadius/villageRaidMaxCandidates — с дефолтами из Config.java).
- Проштампованы: About-Events, About-Items-And-Recipes, Ref-Data-Files, Player-Events-Guide, Dev-System-Events, Dev-System-Spawning, Home, _Footer, About-Overview, Dev-Build-And-Release (10 страниц; 0 ОШИБОК check после правок).
- Не трогал: корневой файл задач, README, код, прогресс релиза, публикацию; очередь бэклога (About-FAQ следующая) не разворачивал — вне рамок патча.
### 2026-12-15 · документатор: About-Creative-Tab (S-релиз 1.4.2)
- Статус: 73/73 страниц, 0 ошибок check (Ref-Config: добавлены densityWaveStart/densityWaveIncrement/densityDayMultiplier, hordeRingWidth/hordePlacementAttempts, villageRaidVillagerRadius/villageRaidMaxCandidates), 64 устаревших в бэклоге.
- `docs_check.py status` назвал следующую страницу `docs/wiki/About-Creative-Tab.md` (устарела, 3 коммита с 2026-12-11). Сверено с Outbreak.java (регистрация вкладки `outbreak`, withTabsBefore(SPAWN_EGGS), withSearchBar), CreativeTabContent (группы по реестрам, без дублей), ZombieEggCatalog (35 яиц: базовый/14 видов/5 боссов/9 враждебных носителей/6 животных), InfectedZombieEggItem (ПКМ соседняя клетка, раздатчик, SPAWN_EGG вне лимита), WarnOnce.
- Фактов-правок не потребовалось (каталог и правила вкладки не менялись в 1.4.2: добавка рецепта кожи не меняет состав вкладки — он строится по namespace). Страница перештампована (updated/commit).
- README обновлён на 1.4.2 (бейдж, NOTE, путь JAR, чек-лист релиза) — отдельный коммит a71b53a.
- Предупреждения check про source «PROGRESS.md» (Dev-Known-Issues, Dev-Testing) — бэклог прежних сессий, не трогал.
### 2026-12-15 · релиз 1.4.2 + документатор

- README: версия 1.4.2 (бейдж, NOTE-блок: рейд по живым жителям, один анонс луны, толпа ящика по первому открытию, рецепт 4 плоти+1 антисептик→4 кожи), путь сборки build/libs/outbreak-1.4.2.jar, чек-лист релиза 1.4.2, требования к 1.4.2.
- Ref-Config: добавлены 7 ключей конфига, появившихся в коде 1.4.2 (плотность: densityWaveStart/densityWaveIncrement/densityDayMultiplier; Орда: hordeRingWidth/hordePlacementAttempts; рейд: villageRaidVillagerRadius/villageRaidMaxCandidates). docs_check.py check: ОШИБОК нет (были 7 — закрыты).
- Состояние: 73/73 страниц, устаревших осталось 65 (бэклог прежних сессий; следующая по очереди — по статусу скрипта, style-guide заново проштампована). Игровой приёмки 1.4.2: владелец «всё ОК» (S60.2, S61.1, S62.2).
### 2026-12-05 · сессия 1
- Страницы: созданы все 71 обязательных страниц. Наполнены полностью: `_meta/inventory.md` (инвентаризация кода), `docs/README.md` (оглавление), `06-reference` (7 справочников), `03-configuration` (9), `05-developer` (overview, getting-started, architecture, project-structure, code-map, 8 пакетов, 8 систем, 8 extending, testing, debugging, code-style, build-and-release, known-issues), `01-about` (9), `02-player-guide` (6), `_meta/REVIEW.md`, `_meta/screenshots-needed.md`, `_meta/style-guide.md`.
- Расхождения код/PLAN.md: в Нижнем мире мобы не спавнятся вовсе (PLAN описывал заражение по времени — счётчик есть, но поле боя там запрещено кодом); сон заблокирован полностью с начала эпидемии (PLAN: «ограничение»); `pack_format` для 1.21.1 взят со сноской «проверьте по документации». Все отражены в страницах с фактами кода.
- Не проверено: всё, что требует экрана (HUD, текстуры, звуки, поведение боссов) — список в `docs/_meta/REVIEW.md`; скриншоты — в `docs/_meta/screenshots-needed.md`.
- Проверено сборкой: `./gradlew build` OK; все TOML-примеры пресетов/кукбука валидированы скриптом (145 ключей, диапазоны); JSON-примеры видов прошли диапазоны кодека `ZombieVariant`.
- Проблемы: страницы с `source: docs/...` помечались устаревшими после каждого коммита документации — исправлено на файлы кода; ссылкам-сиротам исправлены относительные пути.
- Следующий шаг: ревью человеком по `docs/_meta/REVIEW.md`, скриншоты, затем статусы `reviewed`.

### 2026-12-05 · сессия 2 (миграция на GitHub Wiki)
- Страницы: все 67 страниц перенесены `git mv` из иерархии папок в плоскую `docs/wiki/` по таблице B.1 (`README.md` → `Home.md`); созданы `_Sidebar.md` и `_Footer.md`; `Home.md` переписан: оглавление на все 73 страницы; все внутренние ссылки переписаны в wiki-формат (текст в квадратных скобках, имя страницы в круглых, без .md и путей); картинки `logo.png`, `hud-wave.png`, `hud-infection.png`, `hud-madness.png` переехали в `docs/wiki/images/`.
- Расхождения код/PLAN.md: новых нет; README/PROGRESS изменились только статусом релиза и оформлением таблиц — страницы Dev-Build-And-Release, Dev-Known-Issues, Dev-Testing, Dev-Code-Map, Home сверены и проштампованы без изменения текста.
- Не проверено: новое для человека в `docs/_meta/REVIEW.md` (пункты 11–16): sidebar, footer, ссылки wiki, картинки, Mermaid в вики; прежние пункты 1–10 проверены ранее, статусы `reviewed` сохранены у 10 страниц.
- Проблемы: клон `outbreak.wiki/` оказался в индексе как вложенный репозиторий — удалён из индекса (`git rm --cached`), коммитить его нельзя (фаза 7); в `_meta` ссылки-шаблоны «Имя-Страница» в скобочном формате ловились как битые wiki-ссылки — переписаны текстом.
- Проверено: `./gradlew build` не требовался (код не менялся); `check` — «Документация согласована», `stale` пуст.
- Следующий шаг: проверка человеком пунктов 11–16 REVIEW.md; публикация в вики — только по разрешению человека (фаза 7).

### 2026-12-07 · сессия 3 (релиз 1.1.0)
- Задача: привести вики к релизу 1.1.0, `docs_check.py check` — ноль ошибок и предупреждений.
- Структура: 6 файлов перенесены `git mv` из `docs/models/` и `docs/PERF.md` в плоскую `docs/wiki/` по Приложению B: `ARCHETYPES.md` → `Dev-Model-Archetypes.md`, `CATALOG.md` → `Ref-Model-Catalog.md`, `MODEL_SPEC.md` → `Dev-Model-Spec.md`, `STYLE.md` → `Dev-Model-Style.md`, `TEXTURES_1.0.md` → `Dev-Model-Textures-V1.md`, `PERF.md` → `Dev-Model-Performance.md`. Папки `docs/models/` больше нет. Всем добавлен front matter, ссылки внутри переписаны на wiki-формат, у каждой появился блок «См. также». Сиротами не остались: ссылки добавлены в `Home.md` (раздел «Внешний вид зомби (1.1)») и `_Sidebar.md` (пункт «Внешний вид»).
- Скрипты: `scripts/model_catalog.py` писал `docs/models/CATALOG.md` и создал бы папку заново — пути переведены на `docs/wiki/Ref-Model-Catalog.md` и `docs/wiki/Dev-Model-Archetypes.md`; `generate` теперь сохраняет front matter существующей страницы (иначе каждый запуск сдвигал `commit` и страница вечно была бы устаревшей) и дописывает «См. также». В `scripts/zombie_textures.py` обновлены комментарии-ссылки. Логика самих скриптов не менялась; `docs_check.py` и `progress.py` не трогал.
- Конфиг: в `Ref-Config.md` добавлены 4 клиентских ключа 1.1.0 из `ClientConfig.java` — `customModels` (bool, true), `modelGlow` (bool, true), `customZombieVillager` (bool, true), `maxFpsDropPercent` (int, 15, 0–100).
- Обновлены под 1.1.0 (сверено с кодом, `stamp`-эквивалент): About-Zombies (новый раздел «Как они выглядят (1.1)»: 39 текстур, 17 glow, 5 empowered, слой гнили, бюджет 624 КБ, `GLOW_IDS`, галерея, откат `TextureFallback`), About-Overview (версия 1.1.0, 150 ключей, 205 GameTest + 50 юнит-тестов), About-FAQ (4 новых вопроса: внешний вид, галерея, усиленный облик, FPS, Sodium), About-Glossary (9 терминов: архетип, модель-владелец, слои, галерея, замер, `customModels`), Config-Client (раздел «Внешний вид зомби (1.1)», пример TOML), Config-Commands и Ref-Commands (`gallery`, `gallery clear`, `model <id> [round]`, `perf measure`, `perf models`; клиентская природа `/outbreak perf`), Config-Server-Admin (совместимость JEI/Jade/Sodium/Iris, Sodium на сервере не работает, миры 1.0 открываются), Config-Troubleshooting (5 новых симптомов: вид 1.0, нет свечения, зомби-житель, пропавшая текстура, `/outbreak perf`), Dev-Architecture (схема выбора текстуры и слоёв), Dev-Code-Map (12 новых классов), Dev-Package-Client (рендерер, слои, `ClientPerfHandler`, `PerfVerdict`, ключи), Dev-Package-Mob (`ZombieDimensions`, `AbilityState`), Dev-Package-Core (`ModelGallery`, `PerfVerdict`), Dev-Package-Config (клиентские ключи внешнего вида), Dev-System-Performance (клиентский бюджет и история с 39% FPS), Dev-System-Spawning (слой усиления, метка галереи), Dev-System-Persistence (NBT сущности: `Variant`, `VariantId`, `Origin`, `BossRound`, `SourcePlayer`, `CarriedItems`), Dev-System-Zombie-AI (`AbilityState`), Ref-Network (synched entity data зомби), Ref-Events (reload-листенер кэша, клиентские события), Ref-Registry (раздел текстур зомби), Ref-Data-Files (39+17+5 текстур), Dev-Testing (23 класса, 205 методы), Dev-Getting-Started / Dev-Build-And-Release / Player-Installation / _Footer / About-Overview (версия 1.1.0, jar 496 КБ, 297 файлов), Dev-Known-Issues и Player-Troubleshooting (Sodium, «вид 1.0» вместо «временных текстур»), Dev-Project-Structure (`mod_version 1.1.0`, новые группы классов), Dev-Overview, Dev-Extension-Points (текстуры как точка расширения), Dev-Code-Style (кэш текстур, сторож `test_compat.py`), Dev-HowTo-Zombie-Variant (текстура обязательна, `GLOW_IDS`, `/outbreak model`), Dev-HowTo-Config-Option.
- Заодно: во всех страницах вики подписи ссылок вида «06-reference/config-reference.md → Ref-Config» заменены на читаемые русские («Справочник конфига»); сами адреса ссылок менять не понадобилось, они уже были в формате wiki.
- Расхождения код/PLAN.md: новых нет. Отмечено на страницах: 1.1.0 добавила только клиентские ключи, серверный конфиг и формат сохранений не менялись — миры 1.0 совместимы.
- Не проверено (человек): как выглядят 39 текстур, слои свечения и усиления, галерея в игре, HUD — на страницах стоит пометка «Не проверено в игре»; замер FPS 8,9% — замер человека на RTX 5060 (взят из PROGRESS/CHANGELOG, не воспроизводился агентом).
- Проверено: `./gradlew build` — успешно; `python3 scripts/model_catalog.py check` — 38 записей согласованы; `python3 scripts/zombie_textures.py status` — 39/39; `python3 -m unittest discover -s scripts -p "test_*.py"` — 50 тестов OK; `python3 scripts/docs_check.py check` — «Документация согласована», `stale` пуст.
- Следующий шаг: ревью человеком новых страниц `Dev-Model-*`/`Ref-Model-Catalog` и раздела «Как они выглядят» в About-Zombies; публикация в вики — только по разрешению (фаза 7).

### 2026-12-07 · сессия 4 (релиз 1.2.0: вкладка Креатива и яйца призыва)
- Страницы: создана `About-Creative-Tab` — вкладка «Outbreak»: идентификатор `outbreak:outbreak`, иконка-шприц (лениво), положение после ванильных вкладок, 5 групп в порядке Лечение → Еда и материалы → Трофеи → Блоки → Яйца призыва; поведение в Креативе (лекарства без расхода, ящик, выбор блока средней кнопкой, сохранение стеков в панелях); раздел о яйцах: 35 штук = базовый 1 + виды 14 + боссы 5 + носители 15 (9 враждебных + 6 животных; носитель-зомби без яйца — дубль базового, решение 25; двойник и носитель-житель вне состава, допущение 9), компонент `outbreak:zombie_spawn`, ПКМ по блоку/раздатчик, покраска (виды — цвет из идентификатора, носители — смесь ванильного яйца оригинала с зелёным `0x4F9E4A`, непрозрачный тон), обработка ошибок (неизвестный вид/носитель/битый компонент — без спавна и без падения, одно предупреждение на id через `WarnOnce`), недоступность в выживании (охранный тест). Обновлены 33 устаревшие страницы: About-Overview (1.2.0, вкладка+яйца, 206 GameTest), About-FAQ (5 вопросов: вкладка, яйца, example-предметы, «невидимые яйца»), About-Zombies (яйца всех зомби, ссылка), About-Items-Recipes (раздел «Текстура заражённого мяса (1.2)»: `scripts/textures/infected_meat.py`, 10 цветов, без полупрозрачных пикселей, приёмка CHECK-S22.5-01), Config-Overview и About-Waves (reviewed — сверены, конфиг и расписание волн 1.2 не менял), Config-Server-Admin (jar 1.2.0, вкладка без жёстких ссылок, потеря example-стеков), Dev-Overview, Dev-Architecture (раздел «Вкладка Креатива и яйца», схема), Dev-Code-Map (7 классов 1.2, 27 тест-классов, 206 методов), Dev-Code-Style (WarnOnce, `isValidPath`), Dev-Project-Structure (1.2.0, `scripts/textures/`), Dev-Testing, Dev-HowTo-Item-And-Recipe (шаг 3: вкладка из реестров, `addCreative` удалён), Dev-HowTo-Sound-And-Lang (61 ключ), Dev-Writing-An-Addon (переписан: jar 1.2.0, mods.toml, таблица точек, минимальный аддон; был битым — незакрытый блок ```toml со склеенным «См. также»), Home (ссылка+версия), _Sidebar (ссылка), Ref-Registry (+: `infected_zombie_egg`, `zombie_spawn`, `outbreak:outbreak`; убраны строки удалённых `example_*`), Ref-Events (наполнение вкладки в билдере, `addCreative` больше нет; +`RegisterColorHandlersEvent.Item`), Ref-Data-Files (10 PNG предметов, 61 ключ), Ref-Lang-Keys (полная таблица 61 ключа: яйца, вкладка; example-ключи удалены), Ref-Model-Catalog (перегенерирован `model_catalog.py generate` — 38 записей, без изменений).
- Расхождения код/PLAN.md: новых нет. 1.2.0 не добавляет ключей конфига (подтверждено по `Config.java`/`ClientConfig.java`); известные проблемы 1.2.0 из CHANGELOG (потеря example-стеков, genericKill в Креативе, мерцание огня, Jungle) отражены в Dev-Known-Issues.
- Не проверено (человек): вид вкладки, иконки и текстур в игре — приёмка уже выполнена человеком в S22.5/S24.3 (CHECK-*); на страницах стоит пометка «Не проверено в игре» только у художественных оценок.
- Проблемы: `_Sidebar.md` и `_Footer.md` без front matter не принимаются `stamp` и не попадают в `stale` (штатно, NO_FM в docs_check.py) — версия «1.1.0» в колонтитуле `_Footer.md` не актуализирована (правка колонтитула вне задачи, отмечено человеку).

### 2026-12-08 · сессия 5 (релиз 1.2.1: исправления и снятие лимитов)

- Задача: привести вики к релизу 1.2.1. `docs_check.py check` — 0 ошибок до и после.
- Страницы, обновлённые по смыслу (stamp):
  - `About-Infection` — раздел «Режимы игры (1.2.1)»: Творческий и Наблюдатель не умирают, состояние третьей стадии сохраняется, `/kill` работает, тип урона `outbreak:infection`;
  - `Config-Server` — «Лимиты без верхних границ (1.2.1)» с таблицей девяти ключей и «Контроллер плотности» (цель по волне, пауза 16/18 TPS, зомби не удаляются);
  - `Config-Overview`, `Config-Commands`, `Ref-Commands` — `cap` без верхней границы, `0` = без лимита, предупреждения;
  - `About-Events` — «События принадлежат своему миру (1.2.1)»: сброс клиентских эффектов, состояние в данных мира, только Верхний мир;
  - `About-Items-And-Recipes` — «Перелив редкой сыворотки (1.2.1)»: `enchantment_glint_override`, стеки старых миров, отличие от шприца;
  - `About-Creative-Tab` — род названий яиц-носителей (5 животных женского рода, кролик мужского);
  - `About-FAQ` — 5 новых вопросов (лимиты и `0`, почему зомби не останавливаются на сотне, Креатив, перенос событий, перелив);
  - `About-World-Rules`, `About-Glossary` — краткие разделы про лимиты и термины;
  - `Player-Troubleshooting` — «Зомби слишком много и сервер тормозит»;
  - `Dev-System-Spawning` — переписан раздел «Лимиты»: `getClassification(true) = MISC`, `NaturalSpawner` пропускает `MISC`, `ZombieDensityController`, `ZombieLimits`;
  - `Dev-System-Events` — «Хранение и привязка к миру»: `OutbreakStateReset`, `EventClientState.clear`, загрузка повреждённых данных;
  - `Dev-Code-Map` — новые классы (`PlayerProtection`, `HealthHazard`, `CarrierGrammar`, `ZombieDensityController`, `ZombieLimits`, `OutbreakStateReset`), `Config` 146 ключей;
  - `Dev-Package-Core`, `Dev-Package-Config`, `Dev-Package-Infection` — разделы про сброс статики, новые ключи и защиту игрока;
  - `Dev-Testing` — 280 GameTest в 41 классе;
  - `Dev-Known-Issues` — три пункта помечены исправленными, обновлена совместимость (1.2.1: JEI/Jade/MezzConfig/Sodium/Iris);
  - `Dev-Build-And-Release` — релиз 1.2.1: jar 399 КБ, 119 классов, GameTest исключены;
  - `Ref-Lang-Keys`, `Ref-Data-Files`, `Ref-Registry` — ключи смерти и `carrier_f`, файл типа урона и тег обхода брони;
  - `About-Overview`, `Home`, `Player-Installation`, `Dev-Overview`, `Dev-Getting-Started`, `Dev-Project-Structure`, `Config-Server-Admin`, `Dev-Writing-An-Addon`, `_Footer` — версия 1.2.1.
- Остались в статусе `stale` страницы, которых 1.2.1 не касается по смыслу (клиентский рендер, модель каталог, звуки, сетевые пакеты без изменений). Их `updated`/`commit` не двигались намеренно: код в этих областях не менялся, а массовый `stamp` без сверки дал бы ложное «актуально».
- Проверено: `python3 scripts/docs_check.py check` — 0 ошибок, код выхода 0; `status` — 73/73 страницы, отсутствующих нет.
- Не проверено (человек): описание новых разделов в игре; страницы получили статус `draft`, не `reviewed`, — ревью человеком отдельно.

### 2026-12-08 14:22 · сессия 6 (релиз 1.3.0: авторские текстуры предметов)
- Задача: привести вики к релизу 1.3.0 (замена текстур предметов на авторские из `checks/var-1`; игровые правила не менялись).
- Страницы (8, всем `stamp`: updated 2026-12-08, commit 2874a98):
  - `Home` — версия мода 1.3.0; строка о релизе 1.3.0 со ссылкой на страницу About-Items-And-Recipes;
  - `About-Overview` — версия 1.3.0; пункт «Авторские текстуры предметов (1.3)»; тесты 280 GameTest + 36 юнит-тестов (было 206/50);
  - `Player-Installation` — jar `outbreak-1.3.0.jar` (таблица и шаг 3);
  - `About-Items-And-Recipes` — новый раздел «Текстуры предметов (1.3)»: 8 предметов, слои яйца (`egg_base`/`egg_spots`, тонирование как раньше), иконка вкладки = шприц с антидотом, ящик без изменений (`barrel_side`), перелив сыворотки сохранён (`enchantment_glint_override`), 16×16 без `.mcmeta`, инструмент `scripts/texture_swap.py`, тест `ResourceTextureTest`; строка «Происхождение» мяса от S35.6 согласована с `docs/textures/MAPPING.md`; примечание «Не проверено в игре» дополнено приёмкой S35 (CHECK-S35-01); в разделе сыворотки уточнено, что её текстура обновилась в 1.3.0;
  - `Ref-Data-Files` — раздел «Ресурсы 1.3.0»: 10 PNG из `checks/var-1`, модели/blockstate/текстура ящика не менялись; строка про `textures/item` от S35.6 согласована (10 файлов, 8 предметов + 2 слоя яйца);
  - `Dev-Project-Structure` — `mod_version 1.3.0`, `texture_swap.py` с 8 подкомандами, `docs/textures/`, `PERF.md` в корне, `src/test/java/` (исправлен путь `src/test/java/java/`), 36 юнит-тестов; строка «Происхождение»/дерево скриптов от S35.6 согласованы;
  - `Dev-Testing` — прогон релиза 1.3.0: 280 `@GameTest` в 41 классе + 36 юнит-тестов; новый раздел «Юнит-тесты» (таблица 5 классов с описаниями по коду); заголовок покрытия 41/280 вместо устаревших 27/206; в `source` добавлен `src/test`;
  - `Dev-Code-Map` — новый раздел «Тесты и инструменты (1.3)»: 41 класс/280 методов (было 27/206), `ResourceTextureTest`, `scripts/texture_swap.py` с подкомандами, пометка об удалении генераторов `scripts/textures/` (в истории git).
- Ref-Registry не менялся: новых предметов, блоков, сущностей и звуков 1.3.0 не добавляла (проверено по коду), страница корректна.
- Расхождения код/PLAN.md: новых нет — 1.3.0 меняет только ресурсы. Замечено вне задачи: `About-Overview` пишет «150 ключей конфига (138+12)», `Dev-Code-Map` — «146» (расхождение времён 1.2.x, не трогал — не входит в задачу).
- Не проверено (человек): вид новых текстур в игре — приёмки уже пройдены человеком (CHECK-S35-01, CHECK-S37.3-01, ответы «всё OK»); обновлённые страницы в статусе `draft`, ревью отдельно.
- Проблемы: `docs_check.py check` завершаетcя с 4 ошибками структуры на `docs/textures/*.md` (INVENTORY, MAPPING, PROVENANCE, TEXTURE_SPEC) — рабочие документы релиза вне `docs/wiki/`; исправить правкой страниц нельзя, скрипт по инструкции не правится (допущение 16); exit-код 1 обусловлен только ими. Предупреждения `stale` (34 страницы) оставлены по политике сессии 5: это страницы вне задачи 1.3.0, содержимое их областей не менялось.
- Следующий шаг: решение по `docs/textures/*.md` (перенос или исключение из проверки — на усмотрение человека/основного агента); ревью обновлённых страниц; публикация в вики — только по разрешению (фаза 7).

### 2026-12-08 14:26 · сессия 6, продолжение (S37.4: страницы вне списка и ключи конфига)
- Задача: довести вики до релиза 1.3.0 на страницах, не вошедших в первый список, и согласовать числа ключей конфига.
- Страницы (6, всем с фронтматтером — `stamp`: updated 2026-12-08, commit 2874a98):
  - `Dev-Getting-Started` — jar `outbreak-1.3.0.jar`; комментарий runGameTestServer «280 GameTest» (было 206);
  - `Config-Server-Admin` — jar `outbreak-1.3.0.jar` в шаге установки;
  - `Dev-Writing-An-Addon` — jar в примере зависимости и `implementation name: 'outbreak-1.3.0'` (было 1.2.1/1.2.0; `versionRange="[1.2.0,)"` оставлен — диапазон продолжает matching 1.3.0);
  - `Dev-Build-And-Release` — результат сборки `outbreak-1.3.0.jar`; добавлена строка «Релиз 1.3.0: jar 391 КБ, 297 файлов — авторские текстуры (10 PNG 16×16, без анимаций), +885 байт (PERF.md)»; `mod_version = 1.3.0` в примере (было 1.2.0);
  - `Dev-Overview` — тесты: 280 `@GameTest` в 41 классе + 36 юнит-тестов JUnit (было 206/27 + 50 скриптовых); добавлен факт «Версия 1.3.0: авторские текстуры предметов»;
  - `_Footer` — версия 1.3.0 (front matter нет, `stamp` неприменим — так же, как в сессии 4).
- Ключи конфига (согласовано по коду, тем же regex, что в `docs_check.py`): `Config.java` — 145 уникальных ключей, `ClientConfig.java` — 12, пересечений нет, всего **157 (145+12)**; все 157 покрыты `Ref-Config`. Исправлено: `About-Overview` «150 (138+12)» → «157 (145+12)», `Dev-Code-Map` «Config (146 ключей)» → «145 ключей».
- Проверено: `python3 scripts/docs_check.py check` — ошибок нет, код выхода 0; 4 ошибки `docs/textures/*.md` сняты правкой `scripts/docs_check.py` основным агентом (я скрипт не трогал).
- Не проверено (человек): содержимое обновлённых страниц в игре — не требуется, правки текстовые; статусы страниц `draft`, ревью отдельно.
- Следующий шаг: коммиты изменений основным агентом; ревью обновлённых страниц человеком; публикация в вики — только по разрешению (фаза 7).

### 2026-12-10 · сессия 7 (релиз 1.3.1: лечение мобов, дроп носителей, лут данжей)
- Задача: привести вики к релизу 1.3.1, проверить «wiki-минимум» основного агента (коммит 783910a) и доработать. `check` — 0 ошибок до и после.
- Проверка мест основного агента (783910a): About-Infection (раздел «Лечение мобов и иммунитет»), About-Items-And-Recipes (кожа, дроп, лут), Config-Commands (2 команды), Ref-Config (+19 ключей), Ref-Registry (+2 attachment) — факты сверены с кодом (`AntidoteHandler`, `InfectedDrops`, `InfectionImmunity`, `ZombieVillagerCure`, `AntisepticItem`, `MobReplacementHandler`, JSON-ресурсы); ошибок не найдено, страницы доработаны (уточнены пути блокировки иммунитета, `cure.healthFraction`, persist+несмертие лечимого, границы count..count+1, покрытие 44 таблицы/17 модификаторов, ачивка рецепта кожи, note об эталонных весах).
- Страницы, обновлённые по смыслу (stamp 2026-12-10, HEAD 11f2fbe):
  - `About-Overview` — версия 1.3.1; пункты «Лечение мобов» и «Дроп носителей»; 174 ключа конфига (162+12, пересчитано по коду); 361 GameTest + 36 юнит-тестов (48 классов);
  - `Home` — версия 1.3.1, строка релиза про 1.3.1;
  - `About-FAQ` — исправлен устаревший ответ «заражённый житель не лечится» (теперь лечится с 1.3.1); +4 вопроса: лечение животного, дроп носителей, иммунитет-команда, лут руин/бастионов;
  - `About-Glossary` — термины: Иммунитет, Конвертация, Дроп носителей; дополнены Антидот/Антисептик/Сыворотка;
  - `About-Infection` — фронтматтер (source + AntidoteHandler/InfectionImmunity/ZombieVillagerCure), статус reviewed → draft (раздел 1.3.1 не ревьюился человеком); в разделе: не деспавнит + persist, `cure.healthFraction`, все пути блокировки (спавн/загрузка/волна/принудительно), ссылка на команды;
  - `About-Items-And-Recipes` — фронтматтер (+InfectedDrops/AntisepticItem/loot_modifiers/medical_loot.json); шприц «к заражённому мобу», мясо «в сундуках данжей»; дроп: границы и ключи в таблице; лут: 16 покрытий/17 модификаторов/44+1 таблиц, веса под-таблицы с числами, note про эталонные ключи; ачивка рецепта кожи;
  - `About-Zombies` — кто заражается: лечение и иммунитет строками;
  - `Player-Healing-Guide` — новый раздел «Лечение мобов (1.3.1)»: шаги, предупреждение о смерти, двойная выгода;
  - `Config-Server` — новые разделы «Лечение мобов и иммунитет (1.3.1)» и «Дроп носителей и лут данжей (1.3.1)»;
  - `Config-Commands`, `Ref-Commands` — команды `/outbreak immunity`/`immunity clear` в таблицу справочника (Ref-Commands прежде не имел их вовсе);
  - `Ref-Config` — проверена полнота: 162+12=174 ключей, покрытие полное (проверено скриптом против кода);
  - `Ref-Registry` — attachment-строки уточнены (сериализуемые, дефолт «не иммунен»), шприц — лечение мобов;
  - `Ref-Data-Files` — recipe/leather_from_rotten_flesh.json, medical-модификаторы 16 файлов/44 таблицы, global_loot_modifiers 17 записей, advancements 8; веса под-таблицы;
  - `Ref-Lang-Keys` — 64 ключа (было «61»), note: 1.3.1 новых ключей не добавляла;
  - `Dev-Code-Map` — новые классы 1.3.1 (`InfectionImmunity`, `ZombieVillagerCure`, `InfectedDrops`; AntidoteHandler/AntisepticItem расширены), тесты 48/361;
  - `Dev-System-Infection` — раздел «Лечение мобов антидотом (1.3.1)»: вход, таймеры (NBT vs attachment), завершение, фикс cured-mob-vanishes (иммунитет до addFreshEntity), все точки проверки иммунитета;
  - `Dev-Testing` — прогон 1.3.1: 361/48 + 5 новых GameTest-классов в таблице покрытия;
  - `Dev-Known-Issues` — «Яйца недоступны в выживании» (намеренно) и flake `screamerCallsZombiesInRange` из CHANGELOG 1.3.1; миры 1.0.0–1.3.0 открываются в 1.3.1 без конвертации;
  - `Dev-Build-And-Release` — строка релиза 1.3.1: jar 408 КБ, 305 файлов, 123 класса (замерено по `build/libs/outbreak-1.3.1.jar`);
  - `Config-Server-Admin`, `Dev-Getting-Started`, `Dev-Writing-An-Addon`, `Player-Installation` — jar `outbreak-1.3.1.jar`;
  - `Dev-Overview` — тесты 361/48;
  - `_Footer` — версия 1.3.1 (front matter нет, stamp неприменим).
  - `_meta/screenshots-needed` — исправлен путь складирования скриншотов (`docs/assets/` → `docs/wiki/images/`, существующие подпапки-группы); новые скриншоты 1.3.1 (cure-mob, cure-drops, leather-recipe, dungeon-loot) перечислены только как «нужны», битых вставок в вики нет (проверено grep).
- Сверка чисел с кодом: ключи конфига 174 (162 Config.java + 12 ClientConfig.java, без пересечений); GameTest 48 классов/361 метод; юнит-тесты 36; лут 16 медицинских модификаторов + 1 nether = 17 записей, 44+1 таблиц; advancements 8; вес под-таблицы 113; jar 417881 байт (408 КБ) / 305 файлов / 123 класса.
- Расхождения код/PLAN.md: новых нет. Замечено: `Config.java` комментарий к `drops.extraChance` упоминает «cobweb» (устаревший материал из ранней редакции SPEC; фактический дроп — нити) — комментарий в коде, не правится документатором; в Ref-Config описание приведено по фактическому поведению.
- Не проверено (человек): вид лечения мобов, дропа и лута в игре; страницы 1.3.1 в статусе `draft`, ревью отдельно (см. `_meta/REVIEW.md`).
- Остались `stale` страницы вне зоны 1.3.1 (клиентский рендер, модели, звук, сеть, cookbook/presets и пр.) — код в их областях не менялся, массовый stamp без сверки не делался (политика сессии 5).
- Следующий шаг: ревью человеком обновлённых страниц + скриншоты из `_meta/screenshots-needed.md`; публикация в вики — только по разрешению (фаза 7).

### 2026-12-11 23:40 · сессия 8 (релиз 1.4.0: части тела)
- Задача: привести вики к релизу 1.4.0 (система частей тела), проверить «wiki-минимум» основного агента (коммит c8796b0) и доработать. Вход: 2 ошибки структуры + 1 битая картинка; выход: 2 ошибки только по docs/release140/, картинка на месте.
- Проверка мест основного агента (c8796b0): Ref-Config (секция `[limb]` 19 ключей + 4 клиентских limbHud*), About-Items (шина в таблице/рецепте, бинт/аптечка), Config-Commands (4 строки limbs) — сверено с кодом (`Config.java`, `Limb.java`, `LimbData`, `LimbDamageHandler`, `LimbEffectHandler`, `LimbsMedicalEffects`, `LimbSyncPacket`, `LimbHUD`, `CommandHandler`, JSON-ресурсы); ошибок не найдено; про изображения: шина в About-Items ссылалась на images/items/splint.png, которого не было — скопирован из `assets/outbreak/textures/item/splint.png` (авторская текстура релиза).
- Новые страницы (2): `About-Limbs` (игрокам: прочности, направления удара, смерть от головы, эффекты, лечение, HUD, команды, отключение) и `Dev-System-Limbs` (архитектура: attachment → LimbDamageHandler → тик LimbEffectHandler → LimbSyncPacket → LimbHUD; формулы, тесты).
- Страницы, обновлённые по смыслу (stamp 2026-12-11, HEAD 77e73de):
  - `Home`, `_Sidebar`, `_Footer` — версия 1.4.0, ссылки на About-Limbs и Dev-System-Limbs;
  - `About-Overview` — 1.4.0, пункт «Части тела», 197 ключей (181+16), 381 GameTest, 8→9 предметов (было «7», задвоение строк устранено);
  - `About-Infection` — раздел «Части тела — отдельный слой», бинт/аптечка в таблице лечения;
  - `About-FAQ` — +5 вопросов (медлительность, регенерация сломанных, перелив, отключение, опасная голова);
  - `About-Glossary` — термины: Часть тела, Перелом, Кровотечение, Шина, Естественная регенерация;
  - `Player-Healing-Guide` — раздел «Части тела (1.4)»: таблица действий по состоянию, советы;
  - `Player-Troubleshooting` — +4 симптома (медлительность, кровотечение, HUD, мгновенная смерть);
  - `Config-Overview` — что изменилось в 1.4.0 (секция [limb] + limbHud*), limb_sync в синхронизации;
  - `Config-Server` — раздел «Части тела (1.4)» с примерами хардкор/мягкий;
  - `Config-Client` — таблица limbHud* + пример TOML;
  - `Config-Presets` — хардкор дополнен [limb] (transferFactor 1.5, maxHpHead 40, bleedDamage 2.0), примечание о секциях TOML;
  - `Config-Cookbook` — рецепт «Отключить систему частей тела» с мягкими вариантами;
  - `Config-Commands` — заметка про limbs hurt head (тест headBreakFatal);
  - `Ref-Commands` — 4 команды limbs в таблицу + заметка;
  - `Ref-Registry` — `outbreak:limb_data`, шина, секция «Типы урона» (infection/head_trauma/bleeding);
  - `Ref-Network` — `outbreak:limb_sync` (5-й пакет), приёмы: ручной кодек, equals массивов;
  - `Ref-Events` — LimbDamageHandler (LivingDamageEvent.Post), LimbEffectHandler (EntityTickEvent.Post), LimbHUD (RenderGuiEvent.Post), limb-сброс в onLivingDeath, LimbSyncPacket в регистрации;
  - `Ref-Lang-Keys` — 74 ключа (было 64), секция «Ключи 1.4» (10 ключей);
  - `Ref-Data-Files` — splint.json (shaped 1×3 L/S/L), medical_loot вес шины 12 (сумма 113→125), 9 ачивок, damage_type head_trauma/bleeding, 11 PNG (9 предметов), 74 ключа;
  - `Ref-Config` — сверена полнота (197 ключей кода: 181 Config + 16 ClientConfig; объединённые строки учтены), stamp;
  - `Dev-Overview`, `Dev-Getting-Started`, `Dev-Build-And-Release`, `Dev-Writing-An-Addon`, `Config-Server-Admin`, `Player-Installation` — jar 1.4.0 (454 КБ, 322 файла, 134 класса), 381/48→55 классов;
  - `Dev-Architecture` — LimbData/LimbDamageHandler/LimbEffectHandler/LimbSyncPacket/LimbHUD в слоях и диаграммах, новый раздел «Части тела (1.4)» с mermaid;
  - `Dev-Code-Map` — секция «Части тела (1.4)» (7 классов), Config 181/16 ключей, 55/381 тестов;
  - `Dev-System-Infection` — изоляция слоёв, расширение бинта/аптечки, сброс частей при смерти, две подписки на урон;
  - `Dev-System-Networking` — limb_sync (5-й пакет), sendIfChanged, ручной кодек;
  - `Dev-System-Persistence` — limb_data (формат NBT: Hp −1 = здоров, Bleeding, HeadWarned), LAST_SENT не сохраняется, LimbDataGameTest;
  - `Dev-Package-Core` — 7 limb-классов в таблице, sendCurrent при входе;
  - `Dev-Package-Config` — 181/16 ключей;
  - `Dev-Package-Infection` — заметка о частях, тесты, сброс при смерти;
  - `Dev-Package-Item` — 9 предметов, UseKind.SPLINT, LimbsMedicalEffects, 9 рецептов, вес шины;
  - `Dev-Package-Client` — LimbHUDState/LimbHUD в таблице и диаграмме, limbHud* в конфиге;
  - `Dev-Testing` — 55 классов/381 метод, 6 limb-тестов в таблице покрытия;
  - `Dev-Known-Issues` — миры 1.0.0–1.3.1 в 1.4.0 без конвертации (проверено человеком S48.3), известные проблемы 1.4.0 из CHANGELOG;
  - `Dev-Extension-Points` — limb_data в NBT-совместимости;
  - `About-Creative-Tab` — шина в группе «Лечение».
- Сверка чисел с кодом: 197 ключей конфига (181 `Config.java` + 16 `ClientConfig.java`, пересечений нет; скрипт-регекс), 381 `@GameTest` в 55 классах (+65 в 6 limb-классах), 36 юнит-тестов, 74 ключа перевода, medical_loot сумма 125 (шина вес 12), 9 рецептов, 9 ачивок, jar 454302 байт/322 файла/134 класса, 11 PNG в textures/item.
- Расхождения код/PLAN.md: новых нет (реализация соответствует SPEC; специфично: кровотечение включается в `LimbData.damage` при переломе торса и НЕ переустанавливается тиком — фикс bandage-bleeding-ignored, отражено в Dev-System-Limbs).
- Проблема скрипта (для человека): `docs_check.py check` даёт 2 ошибки структуры на `docs/release140/FACTS.md` и `SPEC.md` — рабочие документы релиза 1.4.0 вне вики, но скрипт знает только исключения `textures/` и `release131/` (комментарий в `kind()`), release140 не добавлен. Скрипт по инструкции не правится. Аналогичная правка для release131 делалась основным агентом в 11f2fbe.
- Не проверено (человек): вид HUD-силуэта, титра смерти, предупреждения — прогоны S47.5/S48.3 человеком пройдены (CHECK-S47.5-01/03, «финальный прогон человеком ОК»), новых проверок не требуется; страницы в статусе `draft`, ревью отдельно.
- Остались `stale` 22 страницы вне зоны 1.4.0 (волны, спавн, ИИ, HowTo, Model-*, Datapacks, Events-Guide и пр.) — код в их областях не менялся, массовый stamp без сверки не делался (политика сессий 5–7).
- Следующий шаг: ревью человеком обновлённых страниц + скриншоты (HUD-силуэт в игре); публикация в вики — только по разрешению (фаза 7); решение по release140 в docs_check.py — за человеком/основным агентом.

## 2026-12-13: лечение и HP частей в 1.4.1

- Сверены README, страницы предметов, заражения и частей тела. Указано, какие лекарства снимают дебаффы волн, какие лечат заражение и какие действуют на травмы.
- В справочнике конфига описаны новые максимумы, ключи дропа кости и паучьего глаза и переход со старого конфига.
- Отображение подсказок в двух локалях и HUD проверяются по `checks/CHECK-S52.5-01.md`.

### 2026-12-13 04:26 · сессия 9 (сверка Outbreak 1.4.1)

- Страницы: релиз (`Home`, `_Footer`, `About-Overview`, `Player-Installation`, `Config-Server-Admin`, `Dev-Getting-Started`, `Dev-Writing-An-Addon`, `Dev-Build-And-Release`); события и имена (`About-Events`, `Player-Events-Guide`, `Dev-System-Events`, `About-Zombies`, `Ref-Network`, `Ref-Lang-Keys`, `Ref-Data-Files`); спавн и настройки (`Dev-System-Spawning`, `Config-Commands`, `Config-Server`, `Ref-Config`, `About-FAQ`); лечение, HP и дроп (`About-Infection`, `About-Items-And-Recipes`, `About-Limbs`, `Player-Healing-Guide`, `Dev-System-Infection`, `Dev-System-Limbs`, `Dev-System-Persistence`). `About-Events` возвращена в `draft` после правок по изменившемуся коду.
- Расхождения код/план (`agent/PLANv1_4_1.md`): новых расхождений по критериям релиза не найдено. Уточнено ограничение старого формата: если пользовательский максимум 1.4.0 уже совпадал с новым дефолтом, без сохранённого `MaxHp` загрузчик предполагает прежний стандартный максимум.
- Не проверено в этой сессии: игру и Gradle не перезапускали. Игровая приёмка S54.3 подтверждена человеком; ссылки на проверки внесены в `docs/_meta/REVIEW.md`. Сверены локали и метаданные уже собранного JAR.
- Проблемы: `docs_check.py check` и `git diff --check` без ошибок. Остались 42 записи `stale` вне текущей сверки и два предупреждения о ссылке на удалённый `PROGRESS.md` (`Dev-Known-Issues`, `Dev-Testing`). Массового обновления метаданных не было.
- Следующий шаг: ревью правок 1.4.1 человеком. Следующая запись очереди `docs_check.py status` — `docs/_meta/style-guide.md`.

### 2026-12-13 · умения боссов Безумия

- В `About-Zombies.md` и README описаны общие умения боссов и базовые характеристики. Усиленный круг использует один множитель для всех волн после 50-й.
- Сверены `BossSpawnHandler`, `ZombieSkillManager`, `VariantAbilities` и JSON-варианты. Персональные способности из плана 1.0 отмечены как нереализованные в 1.4.1. Потомство обычной Королевы (`queen`) уточнено отдельно от босса `hive_queen`.
