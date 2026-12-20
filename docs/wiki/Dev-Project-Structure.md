---
title: Структура проекта
audience: developer
status: draft
source: [build.gradle, gradle.properties, src/main/resources, README.md, docs/_meta/ENV.md, scripts/progress.py, scripts/docs_check.py]
updated: 2026-12-20
commit: 6e5d211
---

# Структура проекта

Дерево репозитория верхнего уровня (версия 1.5.0). Источник: `git ls-files` и фактическая раскладка файлов.

```
outbreak/
├── README.md               витрина проекта
├── AGENTS.md               инструкция агенту-разработчику
├── DOCS_AGENT.md           инструкция агенту-документатору (остаётся в корне рядом с AGENTS.md)
├── CHANGELOG.md            изменения по версиям
├── LICENSE                 MIT
├── build.gradle            сборка (ModDevGradle 2.0.149), run-конфигурации
├── settings.gradle
├── gradle.properties       версии: minecraft 1.21.1, neo 21.1.268, mod_version
├── gradlew, gradlew.bat, gradle/   Gradle wrapper
├── src/
│   ├── main/
│   │   ├── java/com/skadiproject/outbreak/   110 production-классов + 63 GameTest класса,
│   │   │   ├── entity/InfectedZombie.java    сущность зомби
│   │   │   └── mixin/ (MobEffectInstanceAccessor/Mixin, client/BloodMoonSkyMixin)
│   │   ├── resources/      assets/ и data/ (см. Ref-Data-Files)
│   │   └── templates/META-INF/neoforge.mods.toml   метаданные с подстановками
│   └── test/java/          юнит-тесты JUnit 5 (5 классов, 36 тестов)
├── docs/
│   ├── wiki/               публикуемая GitHub Wiki (77 .md + images/)
│   ├── _meta/              служебное: ENV.md, PERF.md, LOG.md, REVIEW.md, style-guide.md,
│   │   ├── inventory.md, screenshots-needed.md, creative/ (INVENTORY.md, TAB_SPEC.md)
│   │   └── archive/        исторические fixes/ (1.2.1) и release-page.md
├── audit/                  рабочие документы ревизии 1.5.0:
│   ├── FILE_INVENTORY.md   инвентаризация файлов
│   ├── AUDIT_CODE.md       реестр ревизии src/ (F01–F14, S01–S06)
│   ├── AUDIT_DOCS.md       реестр ревизии документации
│   └── audit/ — отложенные задачи и решения владельца
├── agent/                  активный комплект 1.5.0 (PLAN/AGENT_PLAN/PROGRESS/ROADMAPv1_5_0.md)
│                           + исторические комплекты 1.0.0–1.4.4 (не трогаются)
├── checks/                 исторические чек-листы ручных проверок (не трогаются)
├── reports/                исторические отчёты BUG-* (не трогаются)
├── scripts/                progress.py (не менять), docs_check.py, creative_inventory.py,
│                           model_catalog.py, texture_swap.py, zombie_textures.py, test_*.py
├── models/tests/           фикстуры scripts/test_zombie_textures.py
├── client-mods/            README.md и локальные jar для проверки совместимости (jar игнорируются)
└── run/, run-gametest/, build/, .gradle/, bin/, .eclipse/, .vscode/, debug.txt
                            локальные каталоги запуска/сборки (игнорируются git)
```

## `src/main/java/com/skadiproject/outbreak/`

Все production-классы лежат в одном плоском пакете `com.skadiproject.outbreak` (плюс `entity/InfectedZombie.java`, `mixin/` и `mixin/client/`), тестовые GameTest-классы — там же (`*GameTest.java`). Тематические группы (им соответствуют страницы `Dev-Package-*`):

- **ядро и конфиг:** `Outbreak`, `Config` (204 ключа), `ClientConfig` (18 ключей), `CommandHandler`, `OutbreakStateReset`, `PerformanceBudget`, `PlayerProtection`, `HealthHazard`;
- **волны, день, события:** `WaveState`, `WaveCalculator`, `WaveEvents`, `WaveEventSubscriber`, `EventState`, `EventScheduler*`, `BloodMoonHandler`, `BlueMoonHandler`, `SupplyDropHandler`, `SupplyCrateBlock(Entity)`, `HordeHandler`, `StorageIndex/Events`;
- **заражение, части тела, лечение:** `PlayerInfectionHandler`, `InfectionData`, `PlayerDebuffHandler`, `Limb*`, `LimbsMedicalEffects`, `Medical*`, `AntidoteHandler`, `ZombieVillagerCure`, `InfectionImmunity`, `ImmunityInheritanceHandler`, `WaveDebuffEffects`;
- **зомби, спавн, ИИ, рейды:** `entity/InfectedZombie`, `MobOrigins`, `ZombieVariants/Variant`, `ZombieSkill(Manager)`, `VariantAbilities`, `Zombie*Goal`, `ZombieCapHandler`, `ZombieLimits`, `ZombieDensityController`, `ExistingMobReplacer`, `MobReplacementHandler`, `NightCrowdHandler`, `BossSpawnHandler`, `VillageRaidHandler`, `RemoteVillageInfection`, `VanillaRaidSuppression`, `SunRuleHandler`, `NetherSpawnHandler`, `EndBlockHandler`, `SleepRestrictionHandler`;
- **внешний вид, сеть, клиент:** `TextureRegistry`, `TextureFallback`, `ModelGallery`, `Egg*`, `ZombieEggCatalog`, `*SyncPacket`, `WaveHUD*`, `LimbHUD(State)`, `InfectionSymptomsHandler`, `EventClient*`, `*Layer`, `*Renderer`, `ClientPerfHandler`.

Полный перечень Java-файлов с областями — в `audit/AUDIT_CODE.md` (приложение A: на S79.1 было 177 файлов, в S79.2 добавлен `AuditFixesGameTest`, итого 178 = 173 `src/main` + 5 `src/test`; 63 из них — GameTest-классы). Классификация всех 110 production-классов — в `docs/_meta/inventory.md`.

## Служебные каталоги и исторические материалы

- `agent/` — активный комплект 1.5.0 ведётся в `agent/*v1_5_0.md`; файлы прошлых версий остаются историческими и не изменяются.
- `checks/` и `reports/` — исторические материалы, не чистятся и не изменяются; `scripts/progress.py` использует их как рабочие каталоги для новых `CHECK-*.md`/`BUG-*`.
- `docs/wiki/` — публикуемая вики, имена файлов = адреса страниц; `docs/_meta/` — служебные документы документатора; `docs/_meta/archive/` — старые материалы 1.2.1.
- `audit/` — отчёты ревизий 1.5.0; лежит вне `docs/`, потому что `docs_check.py` считает `.md` внутри `docs/` страницами вики/меты.
- `run/`, `run-gametest/`, `build/`, `.gradle/`, `bin/`, `.eclipse/`, `debug.txt` — локальные файлы запуска/сборки, в git не входят и при уборке S78 не трогались.

## См. также

- [Карта кода](Dev-Code-Map) — класс → роль
- [Начало работы](Dev-Getting-Started) — сборка и запуск
- [Сборка и публикация](Dev-Build-And-Release) — релизный процесс
