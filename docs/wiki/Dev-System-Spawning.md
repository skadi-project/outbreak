---
title: Спавн и замена мобов
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/MobReplacementHandler.java, src/main/java/com/skadiproject/outbreak/ZombieCapHandler.java, src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java, src/main/java/com/skadiproject/outbreak/NightCrowdHandler.java, src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java, src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java]
updated: 2026-12-08
commit: dd85e20
---

# Спавн и замена мобов

Кто и как появляется: замена ванильных мобов, лимиты, ночные толпы, боссы.

## Замена при спавне

`MobReplacementHandler.onEntityJoin` (`EntityJoinLevelEvent`), с волны 1 (`replaceHostileMobs`): враждебный моб Верхнего мира заменяется `outbreak:infected_zombie`. С 1-й волны жители → зомби-жители (`infectVillagers`, интеракция — `onEntityInteract`), со 2-й — животные → зомби-версии (`infectAnimals`, кроме приручённых). `ExistingMobReplacer` (слушатель `onWaveStart`) заменяет уже живущих мобов при старте волны.

## Лимиты (переписано в 1.2.1)

`ZombieLimits` — единая точка семантики: **`0` означает «без лимита»** на всём пути (цель плотности, бюджет игрока, бюджет мира). Раньше `0` путалось с «нулевым бюджетом», и формулы толпы давали одного зомби вместо отсутствия предела.

`ZombieCapHandler` проверяет лимиты **до** спавна: `FinalizeSpawnEvent` отменяет появление ванильного монстра при переполнении (`setSpawnCancelled`). Это и есть работа `/outbreak cap`: замена моба на зомби лимит не проверяет, потому что население при замене не растёт; в путях замены животных и жителей при переполнении моб уходит из мира, а не остаётся ванильным.

Значения по умолчанию: `maxZombiesPerPlayer` = 100, `maxZombiesPerWorld` = 0 (без лимита). Верхних границ нет — только тип `int`; вместо предела работает предупреждение (`limitsWarnThreshold`, одно сообщение на ключ в журнале и строка в `/outbreak cap`).

Пакет `zombie_sync` передаёт лимит на HUD; `0` рисуется как `∞`.

### Зомби мода вне ванильного лимита

`InfectedZombie.getClassification(forSpawnCount)` возвращает `MobCategory.MISC` при `forSpawnCount = true`. `NaturalSpawner.SpawnState.createState` пропускает `MISC` целиком (`NaturalSpawner.java:74`), поэтому зомби не занимают ни лимит области (70 на 289 чанков), ни локальный лимит на игрока (`LocalMobCapCalculator`). При этом `EntityType.getCategory()` остаётся `MONSTER`: спавн, проверки позиции и удаление в 128 блоках не меняются.

### Контроллер плотности

`ZombieDensityController` раз в секунду считает зомби вокруг каждого игрока и добирает до цели `densityBase + densityPerWave × (волна − 1)`, не больше `spawnBatchMaxPerTick` за тик. Спавн — только в прогруженных чанках, в кольце 12–40 блоков, тип спавна `MOB_SUMMONED`. Пауза: ниже `throttleMinTps` рост встаёт, выше `throttleResumeTps` возобновляется; существующие зомби не удаляются. Все исключения ловятся и логируются один раз на тип через `WarnOnce` — сбой не роняет сервер.

## Ночные толпы (Безумие)

`NightCrowdHandler`: ночью с волны `nightCrowdStartWave` (10) спавнит `nightCrowdBase + nightCrowdPerWave * (волна − старт)` зомби на игрока, с ростом здоровья `nightCrowdScalePerWave` и урона `nightCrowdDamagePerWave`, потолок `nightCrowdScaleMax` (×10). Ограничено лимитами. Кровавая луна умножает размер толпы на `bloodMoonCrowdMult`.

## Боссы

`BossSpawnHandler`: ночью на волнах кратных 10 (`NIGHT_CROWD_START_WAVE`) рядом со случайным игроком спавнится босс из круга `BOSS_CYCLE`: `patient_zero` → `colossus` → `hive_queen` → `executioner` → `necromancer`. Защита от повтора: `WaveState.bossWave` (босс одной волны приходит один раз; `/outbreak wave` сбрасывает). После 50-й волны — второй круг с множителем `bossEnhancedMultiplier` (2.0) и слоем усиленного облика `ZombieEmpoweredLayer`. Боссбар в радиусе `bossBarRange` (48), звук `boss_appear`. Трофеи: `bossSerumDropCount` сывороток и `bossNetherStarDropCount` звёзд Нижнего мира. Круг босса хранится в сущности (`setBossRound`) и синхронизируется клиенту для рендера.

Зомби, поставленные галереей (`ModelGallery.TAG`), не считаются в лимитах `ZombieCapHandler`.

## Спавн яйцом призыва (1.2)

Яйцо призыва (`outbreak:infected_zombie_egg`, [Креатив и вкладка мода](About-Creative-Tab)) спавнит зомби напрямую (`InfectedZombieEggItem.spawnZombie`, `addFreshEntity`), минуя `FinalizeSpawnEvent` — как команда:

| Свойство | Значение |
|---|---|
| Тип спавна | `SPAWN_EGG` — лимиты `ZombieCapHandler` не применяются (`isCappedSpawnType` их не видит) |
| Логика | Общая с `/outbreak summon`: вид через `setVariantId` + `applyVariant`, носитель — origin-код из `MobOrigins` |
| Волна и события | Не меняются (правило 19); умения босса берутся с текущей волны |
| Босс из яйца | Боссбар (`BossSpawnHandler.attachBossBar`), звук `boss_appear`, без записи в `WaveState.bossWave` |
| Раздатчик | Регистрируется в `commonSetup` (`DispenserBlock.registerBehavior`), расходует яйцо |

## Нижний мир

`NetherSpawnHandler`: враждебные мобы не спавнятся в Нижнем мире вообще (командные спавны и яйца призыва работают) — Нижний мир источник заражения, а не поле боя.

## Удалённые боссы

`removedBosses` (по умолчанию дракон и Иссушитель) — удаляются и блокируются на любой волне; их роли: звезда Нижнего мира приходит с боссов, Энд заблокирован (`endBlocked`).

## Поток

```mermaid
flowchart TD
    E[EntityJoinLevelEvent / FinalizeSpawnEvent] --> R{замена?}
    R -->|да| Z[InfectedZombie с видом по волне]
    R -->|нет| C[лимит пройден?]
    C -->|да| Spawn[спавн как есть]
    C -->|нет| Block[отмена спавна]
    N[NightCrowdHandler: ночь, Безумие] --> Spawn2[спавн толпы вокруг игроков]
    B[BossSpawnHandler: ночь, волна 10k] --> Boss[босс + боссбар]
```

## Исходники

- `src/main/java/com/skadiproject/outbreak/MobReplacementHandler.java` (360 строк)
- `src/main/java/com/skadiproject/outbreak/ZombieCapHandler.java`
- `src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java`
- `src/main/java/com/skadiproject/outbreak/NightCrowdHandler.java`, `BossSpawnHandler.java`
- `src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java`, `MobOrigins.java`

## См. также

- [Пакет mob](Dev-Package-Mob)
- [Креатив и вкладка мода](About-Creative-Tab) — спавн яйцом для игроков
- [ИИ зомби](Dev-System-Zombie-AI) — умения после спавна
- [Производительность внешнего вида](Dev-Model-Performance) — замер на 100 зомби
