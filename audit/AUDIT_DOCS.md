# Реестр ревизии документации Outbreak 1.5.0 (S77.2, обновляется в S80)

Дата создания: 2026-12-20 · База: 1.4.4 (`49b2821`) · Инструмент: `python3 scripts/docs_check.py`

> **Обновление S80.1 (структурная сверка, 2026-12-20):** 73 обязательных страницы созданы, всего `docs/wiki` 77 `.md` + 17 файлов `_meta` (включая `ENV.md`, `PERF.md` после S78.1 и `archive/`); `docs_check.py check`: **0 ошибок**, 11 предупреждений (все — stale), stale-страниц **74**, `reviewed` — 5, без статуса — 15 (служебные). Все `source:` существуют, битых ссылок/сирот/маркеров нет. `docs/` содержит только `wiki/` и `_meta/` (требование docs_check).

## 1. Исходное состояние (S77.1, 2026-12-20)

- Обязательных страниц: 73; создано: 73; отсутствует: 0.
- Всего файлов в `docs/wiki`: 77 `.md` (включая `_Sidebar.md`, `_Footer.md` и дополнительные `About-Limbs.md`, `Dev-System-Limbs.md`, `Ref-Model-Catalog.md`), 67 картинок (47 МБ).
- Статусы: `draft` — 74, `reviewed` — 5, без статуса — 13 (служебные `_meta`/`_Sidebar`/`_Footer`).
- Устаревших страниц по `docs_check.py stale`: 63 (из них 4 служебных `_meta`).
- `docs_check.py check`: 0 ошибок, 11 предупреждений (10 строк об устаревших страницах + «ещё 53»).
- `reviewed`-страницы (не переписывать без `stale`/подтверждённой ошибки): «Волны и расписание» (`About-Waves.md`), «Готовые пресеты» (`Config-Presets.md`), «Датапаки» (`Config-Datapacks.md`), «Настройка мода» (`Config-Overview.md`), «Первые дни» (`Player-First-Days.md`).
- Генератор `creative_inventory.py check` на S77.1: **FAIL** — в `docs/_meta/creative/INVENTORY.md` нет `outbreak:splint` и 8 носителей (bee, dolphin, fox, goat, llama, panda, polar_bear, wolf); пересобрать в S80.2.
- `Ref-Config.md` формально покрывает все ключи (204/204 по regex `docs_check`), но содержит артефакты значений (см. раздел 3).

## 2. Порядок ревизии

1. **S80.1** — структурная сверка: front matter, `source:` после переносов S78, ссылки, сироты, маркеры; исправить структурные ошибки.
2. **S80.2** — прогон докуменатора по `DOCS_AGENT.md`: сверить все страницы с кодом 1.5.0, обновить факты, перегенерировать `Ref-Model-Catalog.md` и `docs/_meta/creative/INVENTORY.md`, проставить `docs_check.py stamp`; добиться `check` = «Документация согласована.» и `stale` пуст.
3. **S80.3** — независимая проверка основным агентом каждой страницы на устаревшие/несуществующие данные 1.5.0, исправление остатка, README/CHANGELOG/служебные документы, локальные ссылки, повторный `check`/`stale`.

## 3. Известные дефекты, найденные при изучении (проверить/исправить в S80)

| Место | Дефект | Действие |
|---|---|---|
| `README.md` | Битые ссылки `agent/AGENT_PLANv_1_4_3.md`, `agent/ROADMAPv1_4_3..md`; раздел «Разработка с помощью ИИ» про 1.4.3; устаревшее дерево пакетов (`core/`, `mob/`, `infection/` и др. отсутствуют — пакет плоский + `entity`, `mixin`); неточная строка Roadmap 1.4.4; проверить счётчики | Исправить в S80.3 (исторические `agent/` не трогать; ссылки — на существующие/активный комплект 1.5.0) |
| `docs/wiki/Ref-Config.md` | Артефакты генерации: `debuffApplyChance` показывает умолчание `0.5, 0.0, 1.0`, `spawnChance` — `5, 0, 100`, `protectedBlocks`/`removedBosses` содержат куски лямбд; у `removedBosses` чужие комментарии в описании | Сверить с `Config.java`/`ClientConfig.java` и исправить в S80.2–S80.3 |
| `docs/wiki/Dev-Known-Issues.md` | Устаревшие факты 1.2.1/1.4.0, неполная картина 1.4.4/1.5.0 | Перепроверить и обновить в S80.2 |
| `docs/wiki/Dev-Build-And-Release.md` | Устаревшие размеры/числа классов/релизы; нет 1.4.4/1.5.0 | Обновить в S80.2 |
| `docs/wiki/Dev-Project-Structure.md`, `Dev-Getting-Started.md`, `Dev-Code-Map.md`, `docs/_meta/inventory.md` | Устаревшая структура после S78 и фактический состав пакетов/классов | Обновить в S80.2–S80.3 |
| `docs/wiki/images/**` | 5 картинок не используются в wiki: `zombies/infected-zombie.png`, `ui/hud-infection.png`, `logo.png` (нужен README), `items/egg_base.png`, `items/egg_spots.png` (проверить скрипты/ресурсы) | Проверить использование README/скриптами/ресурсами в S80.3, не удалять нужные |
| `docs/_meta/creative/INVENTORY.md` | Устарел (нет `splint` и 8 носителей) | Пересобрать генератором в S80.2 |
| 74 страницы | `stale` по `docs_check.py` (после S78–S79) | Сверить и проштамповать в S80.2; проверить в S80.3 |
| `Config-Server.md`, `Config-Commands.md`, `Config-Overview.md`, `Dev-Package-Config.md`, `Player-Troubleshooting.md`, `About-Glossary.md` | Ссылаются на удалённые ключи `densityBase`/`densityPerWave`; в коде сейчас `densityWaveStart`/`densityWaveIncrement` (см. Config.java) | Заменить на актуальные ключи и смысл в S80.2–S80.3 |
| `Dev-Getting-Started.md` | Указаны `313 GameTest`, `outbreak-1.4.1.jar`; устаревшая структура/команды | Обновить в S80.2 (актуально 468 GameTest/1.5.0) |
| `Ref-Config.md` | 140 строк с артефактами генерации (в умолчании попал весь `defineInRange`), неверный дефолт `maxZombiesPerPlayer` (`100` вместо `0`), нет `infectAnimalChance` отдельной строкой, `limb.maxHpArm`/`limb.maxHpLeg` объединены, лишние `densityBase`/`densityPerWave` | Перестроить таблицу по коду (Config.java/ClientConfig.java), сохранив описания; сверить 222 ключа |
| `docs/_meta/creative/INVENTORY.md` | Устарел (нет `splint` и 8 носителей) | `python3 scripts/creative_inventory.py generate` в S80.2 |
| `Ref-Model-Catalog.md` | stale (2 коммита) | `python3 scripts/model_catalog.py generate` + проверка в S80.2 |
| `docs/_meta/fixes`/`release-page.md` | Перенесены в `docs/_meta/archive/` в S78.1; исторические, не переписывать | Проверить только ссылки, не трогать содержимое |
| README/CHANGELOG/служебные | README ссылается на 1.4.3/старые пути, дерево устарело; CHANGELOG без [1.5.0]; `docs/_meta/ENV.md`/`PERF.md`/`DOCS_AGENT.md` требуют актуализации структуры | S80.3 |


## 4. Полная таблица страниц и служебных документов (94 файла, S80.1)

В колонке Stale — число коммитов в источниках после последней сверки по `docs_check.py stale`; `—` в статусе означает служебный файл без front matter. Таблица обновляется по мере проверки в S80.2–S80.3.

| Страница | Раздел | Статус | Stale, коммитов | Источники (source) | План S80.2–S80.3 |
|---|---|---|---:|---|---|
| `docs/_meta/ENV.md` | _meta | — (без FM) | 0 | — | служебный; обновить в S80 |
| `docs/_meta/LOG.md` | _meta | draft | 2 | `DOCS_AGENT.md` | служебный; обновить в S80 |
| `docs/_meta/PERF.md` | _meta | — (без FM) | 0 | — | служебный; обновить в S80 |
| `docs/_meta/REVIEW.md` | _meta | draft | 2 | `DOCS_AGENT.md` | служебный; обновить в S80 |
| `docs/_meta/archive/fixes/CAPS.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/archive/fixes/FIXES_1_2_1.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/archive/fixes/FIX_SPEC.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/archive/fixes/LICENSE_CHECK_1_2_1.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/archive/fixes/PERF.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/archive/fixes/REGRESSION_1_2_1.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/archive/fixes/SPAWN_CAP.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/archive/release-page.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/creative/INVENTORY.md` | _meta | — (без FM) | 0 | — | служебный; обновить в S80 |
| `docs/_meta/creative/TAB_SPEC.md` | _meta | — (без FM) | 0 | — | служебный; обновить в S80 |
| `docs/_meta/inventory.md` | _meta | — (без FM) | 0 | — | проверить/обновить при ревизии; архив не переписывать |
| `docs/_meta/screenshots-needed.md` | _meta | draft | 2 | `DOCS_AGENT.md` | служебный; обновить в S80 |
| `docs/_meta/style-guide.md` | _meta | draft | 2 | `DOCS_AGENT.md` | служебный; обновить в S80 |
| `docs/wiki/About-Creative-Tab.md` | wiki | draft | 3 | `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/CreativeTabContent.java`, `src/main/java/com/skadiproject/outbreak/InfectedZombieEggItem.java`, `src/main/java/com/skadiproject/outbreak/ZombieEggCatalog.java`, `src/main/java/com/skadiproject/outbreak/ZombieSpawn.java`, `src/main/java/com/skadiproject/outbreak/EggColors.java`, `docs/_meta/creative/TAB_SPEC.md`, `docs/_meta/creative/INVENTORY.md` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/About-Events.md` | wiki | draft | 2 | `src/main/java/com/skadiproject/outbreak/EventState.java`, `src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java`, `src/main/java/com/skadiproject/outbreak/BloodMoonHandler.java`, `src/main/java/com/skadiproject/outbreak/WaveEventSubscriber.java`, `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/mixin/client/BloodMoonSkyMixin.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/About-FAQ.md` | wiki | draft | 45 | `src/main/java/com/skadiproject/outbreak`, `src/main/java/com/skadiproject/outbreak/ClientConfig.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/About-Glossary.md` | wiki | draft | 56 | `src/main/java/com/skadiproject/outbreak`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/Limb.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/About-Infection.md` | wiki | draft | 1 | `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java`, `src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java`, `src/main/java/com/skadiproject/outbreak/AntidoteHandler.java`, `src/main/java/com/skadiproject/outbreak/InfectionImmunity.java`, `src/main/java/com/skadiproject/outbreak/ZombieVillagerCure.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java`, `src/main/java/com/skadiproject/outbreak/WaveDebuffEffects.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/About-Items-And-Recipes.md` | wiki | draft | 2 | `src/main/resources/data/outbreak/recipe`, `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java`, `src/main/java/com/skadiproject/outbreak/InfectedDrops.java`, `src/main/java/com/skadiproject/outbreak/AntisepticItem.java`, `src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java`, `src/main/resources/data/outbreak/loot_modifiers`, `src/main/resources/data/outbreak/loot_table/chests/medical_loot.json` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/About-Limbs.md` | wiki | draft | 12 | `src/main/java/com/skadiproject/outbreak/Limb.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java`, `src/main/java/com/skadiproject/outbreak/LimbHUD.java`, `src/main/java/com/skadiproject/outbreak/Config.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/About-Overview.md` | wiki | draft | 6 | `README.md`, `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `gradle.properties`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/Limb.java`, `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/ClientConfig.java`, `CHANGELOG.md`, `agent/PROGRESSv1_4_1.md` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/About-Waves.md` | wiki | reviewed | 3 | `src/main/java/com/skadiproject/outbreak/WaveCalculator.java`, `src/main/java/com/skadiproject/outbreak/WaveState.java`, `src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java` | reviewed: не трогать без stale/ошибки; проверить факты |
| `docs/wiki/About-World-Rules.md` | wiki | draft | 0 | `src/main/java/com/skadiproject/outbreak/VillageRaidHandler.java`, `src/main/java/com/skadiproject/outbreak/EndBlockHandler.java`, `src/main/java/com/skadiproject/outbreak/SunRuleHandler.java`, `src/main/java/com/skadiproject/outbreak/SleepRestrictionHandler.java` | сверить и stamp в S80.2 |
| `docs/wiki/About-Zombies.md` | wiki | draft | 1 | `src/main/resources/data/outbreak/zombie_variants`, `src/main/java/com/skadiproject/outbreak/ZombieSkill.java`, `src/main/java/com/skadiproject/outbreak/ZombieSkillManager.java`, `src/main/java/com/skadiproject/outbreak/VariantAbilities.java`, `src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java`, `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/ZombieDimensions.java`, `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java`, `src/main/java/com/skadiproject/outbreak/MobOrigins.java`, `src/main/java/com/skadiproject/outbreak/ZombieEggCatalog.java`, `src/main/resources/assets/outbreak/lang`, `agent/PLANv1_0_0.md` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Config-Client.md` | wiki | draft | 2 | `src/main/java/com/skadiproject/outbreak/ClientConfig.java`, `src/main/java/com/skadiproject/outbreak/PerfVerdict.java`, `src/main/java/com/skadiproject/outbreak/LimbHUD.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Config-Commands.md` | wiki | draft | 4 | `src/main/java/com/skadiproject/outbreak/CommandHandler.java`, `src/main/java/com/skadiproject/outbreak/ModelGallery.java`, `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java`, `src/main/java/com/skadiproject/outbreak/Limb.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Config-Cookbook.md` | wiki | draft | 14 | `src/main/java/com/skadiproject/outbreak/Config.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Config-Datapacks.md` | wiki | reviewed | 11 | `src/main/resources/data/outbreak`, `src/main/java/com/skadiproject/outbreak/ZombieVariants.java` | reviewed: не трогать без stale/ошибки; проверить факты |
| `docs/wiki/Config-Overview.md` | wiki | reviewed | 19 | `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/Config.java`, `run/config/outbreak-common.toml` | reviewed: не трогать без stale/ошибки; проверить факты |
| `docs/wiki/Config-Presets.md` | wiki | reviewed | 14 | `src/main/java/com/skadiproject/outbreak/Config.java` | reviewed: не трогать без stale/ошибки; проверить факты |
| `docs/wiki/Config-Server-Admin.md` | wiki | draft | 57 | `src/main/java/com/skadiproject/outbreak`, `gradle.properties`, `README.md`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Config-Server.md` | wiki | draft | 1 | `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/Limb.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java`, `src/main/java/com/skadiproject/outbreak/ZombieDensityController.java`, `src/main/java/com/skadiproject/outbreak/InfectedDrops.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Config-Troubleshooting.md` | wiki | draft | 37 | `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/CommandHandler.java`, `src/main/java/com/skadiproject/outbreak/ClientConfig.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Architecture.md` | wiki | draft | 56 | `src/main/java/com/skadiproject/outbreak`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/InfectedZombieRenderer.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Build-And-Release.md` | wiki | draft | 2 | `build.gradle`, `gradle.properties`, `CHANGELOG.md`, `agent/PROGRESSv1_4_1.md`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Code-Map.md` | wiki | draft | 56 | `src/main/java/com/skadiproject/outbreak`, `docs/_meta/inventory.md`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/PerfVerdict.java`, `src/main/java/com/skadiproject/outbreak/Limb.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/LimbHUD.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Code-Style.md` | wiki | draft | 117 | `AGENTS.md`, `src/main/java/com/skadiproject/outbreak`, `src/main/java/com/skadiproject/outbreak/TextureFallback.java`, `scripts/test_compat.py` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Debugging.md` | wiki | draft | 35 | `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/DebugLogListener.java`, `src/main/java/com/skadiproject/outbreak/CommandHandler.java`, `src/main/java/com/skadiproject/outbreak/TextureFallback.java`, `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Extension-Points.md` | wiki | draft | 56 | `src/main/java/com/skadiproject/outbreak`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Getting-Started.md` | wiki | draft | 5 | `docs/_meta/ENV.md`, `build.gradle`, `gradle.properties` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-HowTo-AI-Skill.md` | wiki | draft | 0 | `src/main/java/com/skadiproject/outbreak/ZombieSkill.java`, `src/main/java/com/skadiproject/outbreak/ZombieSkillManager.java`, `src/main/java/com/skadiproject/outbreak/ZombieJumpGoal.java` | сверить и stamp в S80.2 |
| `docs/wiki/Dev-HowTo-Config-Option.md` | wiki | draft | 28 | `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/ClientConfig.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-HowTo-Event.md` | wiki | draft | 10 | `src/main/java/com/skadiproject/outbreak/EventState.java`, `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/HordeHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-HowTo-Item-And-Recipe.md` | wiki | draft | 18 | `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/MedicalItem.java`, `src/main/resources/data/outbreak/recipe` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-HowTo-Sound-And-Lang.md` | wiki | draft | 12 | `src/main/java/com/skadiproject/outbreak/OutbreakSounds.java`, `src/main/resources/assets/outbreak/sounds.json`, `src/main/resources/assets/outbreak/lang/ru_ru.json` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-HowTo-Zombie-Variant.md` | wiki | draft | 4 | `src/main/java/com/skadiproject/outbreak/ZombieVariant.java`, `src/main/java/com/skadiproject/outbreak/ZombieVariants.java`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/TextureFallback.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Known-Issues.md` | wiki | draft | 1 | `CHANGELOG.md`, `agent/PROGRESSv1_4_4.md`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/TextureFallback.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Model-Archetypes.md` | wiki | draft | 1 | `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/ModelGallery.java`, `scripts/zombie_textures.py` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Model-Performance.md` | wiki | draft | 3 | `src/main/java/com/skadiproject/outbreak/PerfVerdict.java`, `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java`, `src/main/java/com/skadiproject/outbreak/ClientConfig.java`, `scripts/zombie_textures.py` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Model-Spec.md` | wiki | draft | 1 | `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `scripts/zombie_textures.py` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Model-Style.md` | wiki | draft | 0 | `scripts/zombie_textures.py` | сверить и stamp в S80.2 |
| `docs/wiki/Dev-Model-Textures-V1.md` | wiki | draft | 1 | `src/main/resources/assets/outbreak/textures/entity/infected_zombie`, `scripts/zombie_textures.py` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Overview.md` | wiki | draft | 56 | `src/main/java/com/skadiproject/outbreak`, `build.gradle`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/Limb.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Package-Client.md` | wiki | draft | 6 | `src/main/java/com/skadiproject/outbreak/WaveHUD.java`, `src/main/java/com/skadiproject/outbreak/WaveHUDRenderer.java`, `src/main/java/com/skadiproject/outbreak/EventClientHandler.java`, `src/main/java/com/skadiproject/outbreak/InfectionSymptomsHandler.java`, `src/main/java/com/skadiproject/outbreak/InfectedZombieRenderer.java`, `src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java`, `src/main/java/com/skadiproject/outbreak/InfectedZombieVillagerRenderer.java`, `src/main/java/com/skadiproject/outbreak/ZombieGlowLayer.java`, `src/main/java/com/skadiproject/outbreak/ZombieEmpoweredLayer.java`, `src/main/java/com/skadiproject/outbreak/ZombieRotLayer.java`, `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbHUD.java`, `src/main/java/com/skadiproject/outbreak/LimbHUDState.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Package-Config.md` | wiki | draft | 15 | `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/ClientConfig.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Package-Core.md` | wiki | draft | 12 | `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/CommandHandler.java`, `src/main/java/com/skadiproject/outbreak/OutbreakSounds.java`, `src/main/java/com/skadiproject/outbreak/PerformanceBudget.java`, `src/main/java/com/skadiproject/outbreak/ModelGallery.java`, `src/main/java/com/skadiproject/outbreak/Limb.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Package-Event.md` | wiki | draft | 14 | `src/main/java/com/skadiproject/outbreak/EventState.java`, `src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java`, `src/main/java/com/skadiproject/outbreak/BloodMoonHandler.java`, `src/main/java/com/skadiproject/outbreak/BlueMoonHandler.java`, `src/main/java/com/skadiproject/outbreak/HordeHandler.java`, `src/main/java/com/skadiproject/outbreak/WaveStartAnnouncer.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Package-Infection.md` | wiki | draft | 9 | `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java`, `src/main/java/com/skadiproject/outbreak/InfectionData.java`, `src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java`, `src/main/java/com/skadiproject/outbreak/AntidoteHandler.java`, `src/main/java/com/skadiproject/outbreak/RemoteVillageInfection.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Package-Item.md` | wiki | draft | 8 | `src/main/java/com/skadiproject/outbreak/MedicalItem.java`, `src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java`, `src/main/java/com/skadiproject/outbreak/AntisepticItem.java`, `src/main/java/com/skadiproject/outbreak/MedicalInterruptHandler.java`, `src/main/java/com/skadiproject/outbreak/MedicalLootModifier.java`, `src/main/java/com/skadiproject/outbreak/NetherLootModifier.java`, `src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java`, `src/main/java/com/skadiproject/outbreak/Outbreak.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Package-Mob.md` | wiki | draft | 14 | `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java`, `src/main/java/com/skadiproject/outbreak/ZombieVariant.java`, `src/main/java/com/skadiproject/outbreak/ZombieVariants.java`, `src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java`, `src/main/java/com/skadiproject/outbreak/MobOrigins.java`, `src/main/java/com/skadiproject/outbreak/ZombieDimensions.java`, `src/main/java/com/skadiproject/outbreak/AbilityState.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Package-World.md` | wiki | draft | 11 | `src/main/java/com/skadiproject/outbreak/SunRuleHandler.java`, `src/main/java/com/skadiproject/outbreak/SleepRestrictionHandler.java`, `src/main/java/com/skadiproject/outbreak/VillageRaidHandler.java`, `src/main/java/com/skadiproject/outbreak/EndBlockHandler.java`, `src/main/java/com/skadiproject/outbreak/StorageEvents.java`, `src/main/java/com/skadiproject/outbreak/StorageIndex.java`, `src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Project-Structure.md` | wiki | draft | 43 | `build.gradle`, `gradle.properties`, `src/main/resources`, `README.md`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Events.md` | wiki | draft | 2 | `src/main/java/com/skadiproject/outbreak/EventState.java`, `src/main/java/com/skadiproject/outbreak/WaveEventSubscriber.java`, `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/OutbreakStateReset.java`, `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/EventClientHandler.java`, `src/main/java/com/skadiproject/outbreak/EventClientState.java`, `src/main/java/com/skadiproject/outbreak/mixin/client/BloodMoonSkyMixin.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Infection.md` | wiki | draft | 1 | `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java`, `src/main/java/com/skadiproject/outbreak/InfectionData.java`, `src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java`, `src/main/java/com/skadiproject/outbreak/AntidoteHandler.java`, `src/main/java/com/skadiproject/outbreak/InfectionImmunity.java`, `src/main/java/com/skadiproject/outbreak/ZombieVillagerCure.java`, `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java`, `src/main/java/com/skadiproject/outbreak/WaveDebuffEffects.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Limbs.md` | wiki | draft | 8 | `src/main/java/com/skadiproject/outbreak/Limb.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java`, `src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/LimbHUD.java`, `src/main/java/com/skadiproject/outbreak/LimbHUDState.java`, `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java`, `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/CommandHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Networking.md` | wiki | draft | 5 | `src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Performance.md` | wiki | draft | 28 | `src/main/java/com/skadiproject/outbreak/PerformanceBudget.java`, `src/main/java/com/skadiproject/outbreak/Config.java`, `AGENTS.md`, `src/main/java/com/skadiproject/outbreak/TextureFallback.java`, `src/main/java/com/skadiproject/outbreak/PerfVerdict.java`, `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Persistence.md` | wiki | draft | 5 | `src/main/java/com/skadiproject/outbreak/WaveState.java`, `src/main/java/com/skadiproject/outbreak/EventState.java`, `src/main/java/com/skadiproject/outbreak/InfectionData.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java`, `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Spawning.md` | wiki | draft | 2 | `src/main/java/com/skadiproject/outbreak/MobReplacementHandler.java`, `src/main/java/com/skadiproject/outbreak/ZombieCapHandler.java`, `src/main/java/com/skadiproject/outbreak/ZombieLimits.java`, `src/main/java/com/skadiproject/outbreak/ZombieDensityController.java`, `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java`, `src/main/java/com/skadiproject/outbreak/NightCrowdHandler.java`, `src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java`, `src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java`, `src/main/java/com/skadiproject/outbreak/ModelGallery.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Wave.md` | wiki | draft | 5 | `src/main/java/com/skadiproject/outbreak/WaveState.java`, `src/main/java/com/skadiproject/outbreak/WaveCalculator.java`, `src/main/java/com/skadiproject/outbreak/WaveEventSubscriber.java`, `src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-System-Zombie-AI.md` | wiki | draft | 28 | `src/main/java/com/skadiproject/outbreak/ZombieSkillManager.java`, `src/main/java/com/skadiproject/outbreak/ZombieSkill.java`, `src/main/java/com/skadiproject/outbreak/VariantAbilities.java`, `src/main/java/com/skadiproject/outbreak/ZombieBreakBlockGoal.java`, `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/AbilityState.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Testing.md` | wiki | draft | 2 | `build.gradle`, `src/main/java/com/skadiproject/outbreak`, `src/test/java/com/skadiproject/outbreak`, `agent/PROGRESSv1_4_4.md`, `src/main/java/com/skadiproject/outbreak/TextureRegistryGameTest.java`, `src/main/java/com/skadiproject/outbreak/ModelGalleryGameTest.java`, `src/main/java/com/skadiproject/outbreak/PerfVerdictGameTest.java`, `src/main/java/com/skadiproject/outbreak/LimbDataGameTest.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageGameTest.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectGameTest.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Dev-Writing-An-Addon.md` | wiki | draft | 6 | `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/templates/META-INF/neoforge.mods.toml`, `build.gradle`, `gradle.properties` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Home.md` | wiki | draft | 4 | `gradle.properties`, `CHANGELOG.md`, `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/WaveCalculator.java`, `src/main/java/com/skadiproject/outbreak/Config.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Player-Events-Guide.md` | wiki | draft | 4 | `src/main/java/com/skadiproject/outbreak/EventState.java`, `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/mixin/client/BloodMoonSkyMixin.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Player-First-Days.md` | wiki | reviewed | 0 | `src/main/java/com/skadiproject/outbreak/WaveCalculator.java`, `src/main/java/com/skadiproject/outbreak/ZombieSkill.java` | reviewed: не трогать без stale/ошибки; проверить факты |
| `docs/wiki/Player-Healing-Guide.md` | wiki | draft | 1 | `src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java`, `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java`, `src/main/java/com/skadiproject/outbreak/LimbData.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Player-Installation.md` | wiki | draft | 14 | `README.md`, `gradle.properties` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Player-Singleplayer-Vs-Multiplayer.md` | wiki | draft | 12 | `src/main/java/com/skadiproject/outbreak/Outbreak.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Player-Troubleshooting.md` | wiki | draft | 17 | `README.md`, `CHANGELOG.md`, `src/main/java/com/skadiproject/outbreak/ClientConfig.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Ref-Commands.md` | wiki | draft | 5 | `src/main/java/com/skadiproject/outbreak/CommandHandler.java`, `src/main/java/com/skadiproject/outbreak/ModelGallery.java`, `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java`, `src/main/java/com/skadiproject/outbreak/Limb.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Ref-Config.md` | wiki | draft | 1 | `src/main/java/com/skadiproject/outbreak/Config.java`, `src/main/java/com/skadiproject/outbreak/ClientConfig.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Ref-Data-Files.md` | wiki | draft | 2 | `src/main/resources` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Ref-Events.md` | wiki | draft | 56 | `src/main/java/com/skadiproject/outbreak`, `src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java`, `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java`, `src/main/java/com/skadiproject/outbreak/LimbHUD.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Ref-Lang-Keys.md` | wiki | draft | 0 | `src/main/resources/assets/outbreak/lang/ru_ru.json`, `src/main/resources/assets/outbreak/lang/en_us.json` | сверить и stamp в S80.2 |
| `docs/wiki/Ref-Model-Catalog.md` | wiki | draft | 4 | `src/main/java/com/skadiproject/outbreak/MobOrigins.java`, `src/main/java/com/skadiproject/outbreak/ModelGallery.java`, `src/main/java/com/skadiproject/outbreak/ZombieVariants.java`, `scripts/model_catalog.py` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Ref-Network.md` | wiki | draft | 3 | `src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java`, `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/Ref-Registry.md` | wiki | draft | 8 | `src/main/java/com/skadiproject/outbreak/Outbreak.java`, `src/main/java/com/skadiproject/outbreak/OutbreakSounds.java`, `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java`, `src/main/resources/data/outbreak` | перепроверить и обновить в S80.2; stamp |
| `docs/wiki/_Footer.md` | wiki | — (без FM) | 0 | — | сверить и stamp в S80.2 |
| `docs/wiki/_Sidebar.md` | wiki | — (без FM) | 0 | — | сверить и stamp в S80.2 |

## 5. Журнал проверки (заполняется в S80)

| Страница | Кто проверил | Что проверено | Что исправлено | Итог |
|---|---|---|---|---|
| — | — | — | — | — |

## 6. Итог S80.2 (прогон документатора, 2026-12-20)

- Сверены все 77 файлов `docs/wiki` и 4 служебных файла `_meta` с front matter; исправлены реальные расхождения с кодом 1.5.0 (см. `docs/_meta/LOG.md`, запись S80.2):
  - `Ref-Config.md` перегенерирован из `Config.java`/`ClientConfig.java`: 222 ключа (204 + 18), корректные типы, значения по умолчанию и диапазоны; отдельные строки `infectAnimalChance`, `limb.maxHpArm`, `limb.maxHpLeg`; `maxZombiesPerPlayer` = `0`; убраны `densityBase`/`densityPerWave`; описания `supply*Weight` отражают F09.
  - Команды: `/outbreak cap` — показать, `/outbreak cap <value>` — мировой лимит (`maxZombiesPerWorld`), `/outbreak cap player <value>` — лимит на игрока (`maxZombiesPerPlayer`); добавлена `/outbreakstate`; уточнены границы `wave`/`day` и описание `zombie_sync`.
  - Конфиг/плотность: `densityWaveStart` 100 + `densityWaveIncrement` 100 × (волна − 1 + дни/10), дневная доля 0.5; дефолтные лимиты 0/0; обновлены `Config-Server`, `Config-Overview`, `Config-Server-Admin`, `Config-Client` (таймеры), `Config-Cookbook`, `Config-Presets` проверен, `About-FAQ`, `About-Glossary`, `About-World-Rules`, `Player-Troubleshooting`, `Player-Singleplayer-Vs-Multiplayer`.
  - Контент: 43 яйца призыва (23 носителя: 9 враждебных + 14 животных 21–34), 47 основных + 17 свечения + 5 усиления = 69 PNG, 112 ключей локализации (добавлены таймеры и все 19 видов/43 origin-ключа), 46 id в каталоге моделей, 16 медицинских модификаторов + 1 nether = 17 записей, 44 таблицы сундуков, 9 рецептов, 9 ачивок, 468 GameTest в 63 классах, 36 юнит-тестов.
  - Перегенерированы `docs/_meta/creative/INVENTORY.md` (`creative_inventory.py`: 11/11 OK) и `docs/wiki/Ref-Model-Catalog.md` (`model_catalog.py`: 46 записей OK); оба скрипта дополнены 8 носителями 27–34.
  - События/сеть/хранение: `Ref-Events` переписан по фактическим `@SubscribeEvent`; `LivingDamageEvent.Post` вместо `.Pre`; `event_sync` — три boolean-флага; `infection_sync` — `stage/ticksLeft/netherTicks`; `EventState` — `тип:старт:тики`, `WaveEventState` — не SavedData; `InfectedZombie` NBT включает `CureTicks`.
  - `Dev-Overview`, `Dev-Testing`, `Dev-Code-Map`, `Dev-Architecture`, `Dev-Package-*`, `Dev-System-*`, `Dev-Debugging`, `Dev-Model-*`, `Dev-Build-And-Release`, `Dev-Writing-An-Addon`, `Dev-HowTo-*` (пометки «Не проверено сборкой»), `Ref-Registry`, `Ref-Data-Files`, `Ref-Network`, `Ref-Commands`, `Ref-Lang-Keys`, `Player-*`, `About-*`.
- Найдено при сверке (код в S80 не менялся): `ModelGallery.CARRIER_IDS`/`originFor` не знают 8 носителей 27–34 — занесено в `audit/TODO.md` (F15) и отражено в `docs/_meta/screenshots-needed.md`/`Dev-Known-Issues` (через `audit/TODO.md`).
- Проверки: `creative_inventory.py check` — OK; `model_catalog.py check` — OK; `docs_check.py check` — 0 ошибок, 0 предупреждений, «Документация согласована.»; `docs_check.py stale` — пуст; локальные Markdown-ссылки и `git diff --check` — проверяются в S80.3.
- Статусы `reviewed` не менялись; `stamp` обновил `updated`/`commit` после сверки.

## 7. Независимая проверка S80.3 (основной агент, 2026-12-20)

| Страница / документ | Проверено | Найдено | Исправлено |
|---|---|---|---|
| `About-Creative-Tab.md` | вкладка, яйца, цвета, тесты | 35 яиц/15 носителей, «креативный умирает от заражения», 16 носителей | 43 яйца/23 носителя, защита 1.2.1, цитаты |
| `About-Events.md` | 5 событий, ящик, луны, хранение | старый фиксированный лут ящика | описан random/guaranteed |
| `About-FAQ.md` | частые вопросы | 35 яиц, лимит на игрока 100, цель волны 6 = 50 | 43 яйца, лимиты 0, формула плотности |
| `About-Glossary.md` | термины | лимиты 100/300, 35 яиц | 0=без лимита, 43 яйца |
| `About-Infection.md` | стадии, источники, лечение | «остальные дебаффы до лечения» | потолок debuffMaxSeconds 60 с |
| `About-Items-And-Recipes.md` | предметы, рецепты, лут, дроп | обрывок абзаца про козу/яйца, 45 таблиц, сумма 113, старый лут ящика, MAPPING.md, «8 лечебных» | исправлены дроп/лут/шина/ящик/ссылки |
| `About-Limbs.md` | прочности, части, лечение, переход | опечатка «кровотечии» | исправлено |
| `About-Overview.md` | обзор, счётчики, требования | 8 предметов вместо 9, старые максимумы как «новые» | актуализировано |
| `About-Waves.md` | сверено с кодом/ресурсами 1.5.0 | устаревших/несуществующих данных не найдено | — |
| `About-World-Rules.md` | рейды, Нижний мир, Энд, лимиты, блуждание | плотность 100→250, «стержни не падают с блейзов» | формула плотности; стержни дополнительно в сундуках |
| `About-Zombies.md` | виды, боссы, текстуры, дроп | дубль абзаца 1.4.4, 39/35, 38 id, «в 1.4.1 не реализованы» | дубль удалён, 47/43/46, «на 1.5.0» |
| `Config-Client.md` | 18 клиентских ключей | нет infectionTimerEnabled/NetherOnly | добавлены ключи и пример |
| `Config-Commands.md` | примеры команд | нет cap/player/outbreakstate; cap назван лимитом игрока | исправлены примеры и раздел cap |
| `Config-Cookbook.md` | рецепты настроек | битая строка crowdRepathTickticks | удалён битый пример, пояснение protectedBlocks |
| `Config-Datapacks.md` | датапаки, 9 рецептов, loot_modifiers | нет splint/кожи/модификаторов/типов урона; reviewed→draft | дополнено, статус draft |
| `Config-Overview.md` | файлы конфигов, reload, изменения версий | устаревшие densityBase; reviewed→draft после правок | исправлено, статус draft |
| `Config-Presets.md` | пресеты TOML | все ключи/значения проверены парсером | — |
| `Config-Server-Admin.md` | установка, нагрузка, бэкапы, обновления | jar 1.4.1, дефолты 100/300, event state «дни» | 1.5.0, 0/0, формат тип:старт:тики |
| `Config-Server.md` | секции конфига, плотность, лут, рейды | densityBase/PerWave, пример cap=50, 1.4.2 вместо 1.4.3, веса 3/3/2 | актуальные ключи/формула/описание |
| `Config-Troubleshooting.md` | частые проблемы настроек | ключи и команды сверены | — |
| `Dev-Architecture.md` | слои, шины, потоки | 35 записей яиц | 43, уточнены классы/события |
| `Dev-Build-And-Release.md` | сборка, версии, релизы | нет 1.5.0, 1.4.4/1.4.3 | добавлен блок 1.5.0; полный JAR подтверждается в S81.1 |
| `Dev-Code-Map.md` | все классы и тесты | 55/381, 35 яиц, MAPPING.md, не было 6 классов | 63/468, 43, 46, классы добавлены, ссылки убраны |
| `Dev-Code-Style.md` | соглашения | проверено, актуально | — |
| `Dev-Debugging.md` | debug, команды, ошибки | нет cap/outbreakstate | добавлены |
| `Dev-Extension-Points.md` | точки расширения | опечатка id `outbreak:summon` | `/outbreak summon` |
| `Dev-Getting-Started.md` | сборка/запуск | 313 GameTest, jar 1.4.1 | 468 GameTest, jar 1.5.0 |
| `Dev-HowTo-AI-Skill.md` | руководство | не проверялось сборкой | пометка «Не проверено сборкой» |
| `Dev-HowTo-Config-Option.md` | руководство | defineEnum отсутствует, AGENT_PLAN.md путь | убрано, путь v1_5_0, пометка |
| `Dev-HowTo-Event.md` | руководство | event_sync как список | boolean-флаги, пометка |
| `Dev-HowTo-Item-And-Recipe.md` | руководство | пример splint конфликтовал/неверная вкладка/addCreative | новый пример salve, вкладка Outbreak, пометка |
| `Dev-HowTo-Sound-And-Lang.md` | руководство | 61 ключ | 112 ключей, пометка |
| `Dev-HowTo-Zombie-Variant.md` | руководство | не проверялось сборкой | пометка |
| `Dev-Known-Issues.md` | известные проблемы | нет F09/F15, ссылка на отложенные задачи, PROGRESS.md | добавлены F09/F15 и актуальные ссылки |
| `Dev-Model-Archetypes.md` | архетипы | 8 носителей | добавлены |
| `Dev-Model-Performance.md` | бюджеты, замер | 39 текстур/624 КБ/29 КБ, 38 id, PROGRESS.md | 47/69, ≈1,1 МБ/37 КБ, 46 id |
| `Dev-Model-Spec.md` | UV-раскладка | проверено, справочные архетипы помечены решением 18 | — |
| `Dev-Model-Style.md` | стиль текстур | проверено, актуально | — |
| `Dev-Model-Textures-V1.md` | история 1.0 | итоговые 39 текстур | 47 основных/69 PNG |
| `Dev-Overview.md` | раздел разработчика | 381/55, 35 яиц, нет 1.4.1–1.5.0 | 468/63, 43, история и 1.5.0 |
| `Dev-Package-Client.md` | клиент | нет timer-ключей/limb_sync | добавлены |
| `Dev-Package-Config.md` | config | 181/16 ключей, «без секций», Bus.MOD | 204/18, секции, актуальная шина |
| `Dev-Package-Core.md` | core | 35 яиц, неполный список событий/reset | 43, исправлено |
| `Dev-Package-Event.md` | event | формат «оставшиеся дни», нет новых ключей/флагов | тип:старт:тики, ключи, поведение |
| `Dev-Package-Infection.md` | infection | дебаффы до лечения, нет debuffMaxSeconds/ApplyChance | добавлены, потолок |
| `Dev-Package-Item.md` | item | interruptUseOnMovement не описан | onPlayerTickPost добавлен |
| `Dev-Package-Mob.md` | mob | проверено по InfectedZombie/ZombieVariants/ZombieDimensions | — |
| `Dev-Package-World.md` | world | NetherSpawnHandler «спавн заражённых», стержни «только из сундуков», нет VanillaRaidSuppression/гейтов | исправлено, дополнено |
| `Dev-Project-Structure.md` | структура/дерево | 177/~168 классов, нет ENV/PERF в дереве | 178, 110+63, дерево обновлено |
| `Dev-System-Events.md` | планировщик событий | дубль supply_drop, старый NBT, «формат не менялся» | исправлено, формат тип:старт:тики |
| `Dev-System-Infection.md` | заражение | LivingDamageEvent.Pre, дебаффы до лечения, нет ImmunityInheritanceHandler | Post, потолок, наследование |
| `Dev-System-Limbs.md` | части тела | итог 65 тестов | 66 + 8 AuditFixes |
| `Dev-System-Networking.md` | сеть | неверные поля infection/event, cap, «четырёх классов» | исправлено, 5 классов |
| `Dev-System-Performance.md` | производительность | лимиты 100/300 | 0/0, добавлены density/throttle |
| `Dev-System-Persistence.md` | хранение | EventState «дни», WaveEventState SavedData, нет CureTicks | исправлено |
| `Dev-System-Spawning.md` | спавн/лимиты | дубль 1.4.4, maxZombiesPerPlayer 100, cap как на игрока | исправлено, формула плотности |
| `Dev-System-Wave.md` | волны | WaveEventState как SavedData | исправлено |
| `Dev-System-Zombie-AI.md` | ИИ | AbilityState через zombie_sync | synched entity data, variantWeightScale |
| `Dev-Testing.md` | тесты | 381/55, старая таблица, MAPPING.md, PROGRESS.md | 468/63, добавлены классы/исправления, ссылки |
| `Dev-Writing-An-Addon.md` | аддон | jar/version 1.4.1, versionRange 1.2.0 | 1.5.0 |
| `Home.md` | оглавление, версии | блок 1.4.3/1.4.4 без 1.5.0; код козы 31 | добавлен блок 1.5.0, код 30 |
| `Player-Events-Guide.md` | тактика событий | проверено, актуально | — |
| `Player-First-Days.md` | советы новичку | reviewed, механики не менялись | — |
| `Player-Healing-Guide.md` | лечение, дебаффы, части | проверено, актуально | — |
| `Player-Installation.md` | установка, версия | jar 1.4.1 | 1.5.0 |
| `Player-Singleplayer-Vs-Multiplayer.md` | режимы, лимиты | проверено, формулировки лимитов | — |
| `Player-Troubleshooting.md` | симптомы игрока | «житель не лечится», cap только на игрока | лечение 1.3.1, cap player/world |
| `Ref-Commands.md` | команды и синтаксис по CommandHandler | cap менял не тот лимит, нет /outbreakstate, неверные границы wave/day | исправлены cap/cap player/world, добавлен /outbreakstate |
| `Ref-Config.md` | 222 ключа (204+18), дефолты/диапазоны, F09 | были артефакты, неверный maxZombiesPerPlayer, лишние density*, нет infectAnimalChance/отдельных limb.maxHp* | перегенерирована таблица; supplyLootMode уточнён |
| `Ref-Data-Files.md` | файлы ресурсов, 112 lang, 44 таблицы, 9 рецептов | 102 ключа, 39 текстур, ссылки на удалённый MAPPING.md, 10 файлов item | 112 ключей, 47/69 PNG, 11 item PNG, ссылки убраны |
| `Ref-Events.md` | все @SubscribeEvent и шины | сломанная таблица, LivingDamageEvent.Pre, пропущены VanillaRaidSuppression/Config/OutbreakStateReset/PlayerTickEvent.Post и др. | переписан по коду |
| `Ref-Lang-Keys.md` | 112 ключей | неполный список, дубли | все ключи |
| `Ref-Model-Catalog.md` | MobOrigins/ModelGallery/варианты/PNG | 38 записей, нет 8 носителей 27–34 | перегенерирован: 46 записей |
| `Ref-Network.md` | 5 пакетов и поля | zombie_sync неверный запрос; не отмечены поля infection_sync/event_sync | уточнены поля и триггеры |
| `Ref-Registry.md` | реестры, виды, звуки, текстуры | 35 стеков яиц, 39 текстур, неполный счёт слоёв | 43 яйца, 47+17+5=69 PNG |
| `_Footer.md` | версия | 1.4.4 | 1.5.0 |
| `_Sidebar.md` | сверено с кодом/ресурсами 1.5.0 | устаревших/несуществующих данных не найдено | — |
| `README.md` | версия 1.5.0, ссылки, дерево, счётчики, roadmap | badge 1.4.4, битая ссылка Releases, ссылки на 1.4.3, 35/39/16, устаревшее дерево/конфиг/команды, код 31 | актуализирован |
| `CHANGELOG.md` | история релизов 1.5.0 | не было [1.5.0], коза code 31, стержни «только из сундуков» | добавлен [1.5.0], исправлены 1.4.4/1.0 |
| `DOCS_AGENT.md` | структура/пути инструкции | нет ENV/PERF/creative/archive и audit в дереве; PROGRESS.md | обновлено |
| `docs/_meta/ENV.md` | инструкция окружения | Gradle 8.8+, runData как используемый, AGENT_PLAN.md | актуализировано под 1.5.0 |
| `docs/_meta/PERF.md` | производительность | только 1.3.0 (10 текстур) | добавлен раздел 1.5.0 (11 item, 69 zombie PNG) и история |
| `docs/_meta/inventory.md` | инвентаризация | 138/12 ключей, 177 файлов, 7 рецептов, 205 GameTest, старые регистрации/пакеты/события | переписана под 1.5.0 (110 классов, 204/18, 5 пакетов, 17 модификаторов и т.д.) |
| `docs/_meta/LOG.md` | журнал документатора | не было записи S80.2 | добавлена запись S80.2 |
| `docs/_meta/REVIEW.md` | чек-лист ревью | 39 текстур | 47/69; статусы reviewed не менялись |
| `docs/_meta/screenshots-needed.md` | нужные скриншоты | 16 носителей без пояснения F15 | уточнено с F15; файл hud-infection оставлен как ожидаемый |
| `docs/_meta/style-guide.md` | правила оформления | проверено, актуально | — |
| `docs/_meta/creative/INVENTORY.md` | каталог вкладки | перегенерирован: 11/11 предметов, 43 яйца | обновлён генератором |
| `docs/_meta/creative/TAB_SPEC.md` | спецификация вкладки | 35 яиц/6 животных, нет шины в составе, старые цвета | актуализировано |
| `audit/TODO.md` | отложенные задачи | F09 без пометки о S80, нет F15 | добавлено, заголовок |
| `audit/AUDIT_DOCS.md` | отчёт ревизии документации | итог S80.2 без независимой проверки | добавлены разделы 6–7 |

### Неиспользуемые картинки (S80.3)

Проверены все ссылки README/wiki/скриптов/ресурсов: `images/logo.png` используется в README; `images/ui/hud-infection.png` числится в `REVIEW.md`/`screenshots-needed.md` (оставлен до проверки/вставки); `images/items/egg_base.png`, `images/items/egg_spots.png` (копии слоёв яйца) и `images/zombies/infected-zombie.png` нигде не упоминаются — оставлены как материал вики, удаление не требуется (не влияют на сборку/проверки). Исторический `docs/_meta/archive/` не переписывался.
