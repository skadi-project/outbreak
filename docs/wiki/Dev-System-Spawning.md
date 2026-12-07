---
title: Спавн и замена мобов
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/MobReplacementHandler.java, src/main/java/com/skadiproject/outbreak/ZombieCapHandler.java, src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java, src/main/java/com/skadiproject/outbreak/NightCrowdHandler.java, src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java, src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java]
updated: 2026-12-07
commit: 127993f
---

# Спавн и замена мобов

Кто и как появляется: замена ванильных мобов, лимиты, ночные толпы, боссы.

## Замена при спавне

`MobReplacementHandler.onEntityJoin` (`EntityJoinLevelEvent`), с волны 1 (`replaceHostileMobs`): враждебный моб Верхнего мира заменяется `outbreak:infected_zombie`. С 1-й волны жители → зомби-жители (`infectVillagers`, интеракция — `onEntityInteract`), со 2-й — животные → зомби-версии (`infectAnimals`, кроме приручённых). `ExistingMobReplacer` (слушатель `onWaveStart`) заменяет уже живущих мобов при старте волны.

## Лимиты

`ZombieCapHandler`: не более `maxZombiesPerPlayer` (100) на игрока и `maxZombiesPerWorld` (300) на мир; превышение блокируется в `FinalizeSpawnEvent` и тикере. Пакет `zombie_sync` передаёт лимит на HUD.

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
