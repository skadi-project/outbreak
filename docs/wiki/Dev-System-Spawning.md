---
title: Спавн и замена мобов
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/MobReplacementHandler.java, src/main/java/com/skadiproject/outbreak/ZombieCapHandler.java, src/main/java/com/skadiproject/outbreak/ZombieLimits.java, src/main/java/com/skadiproject/outbreak/ZombieDensityController.java, src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java, src/main/java/com/skadiproject/outbreak/NightCrowdHandler.java, src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java, src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java]
updated: 2026-12-16
commit: 4e372ca
---

# Спавн и замена мобов

Кто и как появляется: замена ванильных мобов, лимиты, ночные толпы, боссы.

## Замена при спавне

`MobReplacementHandler.onEntityJoin` (`EntityJoinLevelEvent`), с волны 1 (`replaceHostileMobs`): враждебный моб Верхнего мира заменяется `outbreak:infected_zombie`. С 1-й волны жители → зомби-жители (`infectVillagers`, интеракция — `onEntityInteract`), со 2-й — животные → зомби-версии (`infectAnimals`, кроме приручённых).

С 1.4.4 (S75.1): восемь «остальных мирных» кодов происхождения 27–34 (пчела `MobOrigins.BEE`, дельфин 28, лиса 29, коза 30, лама 31, панда 32, полярный медведь 33, волк 34; `CODES` + записи `TextureRegistry` `origin_bee`…`origin_wolf`). Подмена только `OVERWORLD` (гейт `animalConversionAllowed`) со 2-й волны (`infectAnimals`), **не приручённых** (`isTamed`: приручённый волк не заменяется и не удаляется), шанс `infectAnimalChance` (0.5 по умолчанию). Уже живущие при старте волны заменяются `ExistingMobReplacer` как прочие (S58.1). Вариация — зомби с `variantId` = `carrierIdForOrigin(origin)` (текстура `assets/.../infected_zombie/origin_<вид>.png`, 8 файлов). Код без записи в `CODES` не подменяется и не удаляется (`hasCurableVariant` false).

С 1.4.4 (S75.1): восемь «остальных мирных» кодов происхождения 27–34 (пчела `MobOrigins.BEE`, дельфин 28, лиса 29, коза 30, лама 31, панда 32, полярный медведь 33, волк 34; `CODES` + записи `TextureRegistry` `origin_bee`…`origin_wolf`). Подмена только `OVERWORLD` (гейт `animalConversionAllowed`) со 2-й волны (`infectAnimals`), **не приручённых** (`isTamed`: приручённый волк не заменяется и не удаляется), шанс `infectAnimalChance` (0.5 по умолчанию, бросок в `ExistingMobReplacer.onWaveStart` до гейта isTamed). Уже живущие при старте волны заменяются `ExistingMobReplacer` как прочие (S58.1). Вариация — зомби с `variantId` = `carrierIdForOrigin(origin)` (текстура `assets/.../infected_zombie/origin_<вид>.png`, 8 файлов из `checks/infected_zombie`). Код без записи в `CODES` не подменяется и не удаляется (`hasCurableVariant` false: `typeFor(codeFor(type)) != type`).
 `ExistingMobReplacer` (слушатель `onWaveStart`) заменяет уже живущих мобов при старте волны.

## Лимиты

`ZombieLimits` — единая точка семантики: **`0` означает «без лимита»** на всём пути (цель плотности, бюджет игрока, бюджет мира). Раньше `0` путалось с «нулевым бюджетом», и формулы толпы давали одного зомби вместо отсутствия предела.

`ZombieCapHandler` ограничивает спавн до добавления сущности. В 1.4.1 `MobReplacementHandler.onServerTickPost` также перепроверяет лимиты мира и игроков у каждой позиции в очереди замен. Если предел уже достигнут, запись пропускается: ванильный моб не возвращается, заражённый не появляется. После каждого успешного добавления сбрасывается кэш счётчика мира, чтобы оставшиеся записи в том же тике учитывали нового заражённого.

Значения по умолчанию: `maxZombiesPerPlayer` = 100, `maxZombiesPerWorld` = 0 (без лимита). Верхних границ нет — только тип `int`; вместо предела работает предупреждение (`limitsWarnThreshold`, одно сообщение на ключ в журнале и строка в `/outbreak cap`).

Пакет `zombie_sync` передаёт лимит на HUD; `0` рисуется как `∞`.

### Зомби мода вне ванильного лимита

`InfectedZombie.getClassification(forSpawnCount)` возвращает `MobCategory.MISC` при `forSpawnCount = true`. `NaturalSpawner.SpawnState.createState` пропускает `MISC` целиком (`NaturalSpawner.java:74`), поэтому зомби не занимают ни лимит области (70 на 289 чанков), ни локальный лимит на игрока (`LocalMobCapCalculator`). При этом `EntityType.getCategory()` остаётся `MONSTER`: спавн, проверки позиции и удаление в 128 блоках не меняются.

### Контроллер плотности

`ZombieDensityController` использует тот же счётчик, что и `ZombieCapHandler`: зомби в радиусе 128 блоков от игрока. Цель задаёт `targetForTime`: ночная цель `densityWaveStart` (100) в первый день волны 1, `+ densityWaveIncrement` (100) за полную волну, размазанные по её дням (`nighttimeTarget`); дневная цель — `ceil(ночная × densityDayMultiplier)` (0.5 → 50 зомби на волне 1, «≈70» набирается по мере роста волны и числа игроков). Цель — не лимит: `/outbreak cap` остаётся верхней границей (S57.2) и не обходится целью; фактическое добавление ограничено лимитами мира/игрока и бюджетом `spawnBatchMaxPerTick`, с мягкой паузой по TPS («лимит» обычный спавн; ночная толпа и боссы — собственные бюджеты, S57.3). При дефолтах на волне 6 ночная цель порядка 600 (100 + 100 × 5), дневная — половина; `/outbreak info` печатает текущую цель обычного спавна (S57.1).

Точки спавна лежат в **горизонтальном** кольце 12–40 блоков относительно целевого игрока. Контроллер проверяет загрузку чанка до чтения высоты, затем свободное место и лимиты по точным координатам. Зомби добавляются напрямую через `addFreshEntity`, в обход ванильного естественного спавна. Низкий TPS приостанавливает добавление, не удаляя существующих зомби.

## Ночные толпы (Безумие)

`NightCrowdHandler`: ночью с волны `nightCrowdStartWave` (10) спавнит `nightCrowdBase + nightCrowdPerWave * (волна − старт)` зомби на игрока, с ростом здоровья `nightCrowdScalePerWave` и урона `nightCrowdDamagePerWave`, потолок `nightCrowdScaleMax` (×10). Ограничено лимитами. Кровавая луна умножает размер толпы на `bloodMoonCrowdMult`.

## Боссы

`BossSpawnHandler`: ночью на волнах кратных 10 (`NIGHT_CROWD_START_WAVE`) рядом со случайным игроком спавнится босс из круга `BOSS_CYCLE`: `patient_zero` → `colossus` → `hive_queen` → `executioner` → `necromancer`. Защита от повтора: `WaveState.bossWave` (босс одной волны приходит один раз; `/outbreak wave` сбрасывает). После 50-й волны — второй круг с множителем `bossEnhancedMultiplier` (2.0) и слоем усиленного облика `ZombieEmpoweredLayer`. Боссбар в радиусе `bossBarRange` (48), звук `boss_appear`. Трофеи: `bossSerumDropCount` сывороток и `bossNetherStarDropCount` звёзд Нижнего мира. Круг босса хранится в сущности (`setBossRound`) и синхронизируется клиенту для рендера.

Зомби, поставленные галереей (`ModelGallery.TAG`), не считаются в лимитах `ZombieCapHandler`.

## Спавн яйцом призыва

Яйцо призыва (`outbreak:infected_zombie_egg`, [Креатив и вкладка мода](About-Creative-Tab)) спавнит зомби напрямую (`InfectedZombieEggItem.spawnZombie`, `addFreshEntity`), минуя `FinalizeSpawnEvent` — как команда:

| Свойство | Значение |
|---|---|
| Тип спавна | `SPAWN_EGG` — лимиты `ZombieCapHandler` не применяются (`isCappedSpawnType` их не видит) |
| Логика | Общая с `/outbreak summon`: вид через `setVariantId` + `applyVariant`, носитель — origin-код из `MobOrigins` |
| Волна и события | Не меняются (правило 19); умения босса берутся с текущей волны |
| Босс из яйца | Боссбар (`BossSpawnHandler.attachBossBar`), звук `boss_appear`, без записи в `WaveState.bossWave` |
| Раздатчик | Регистрируется в `commonSetup` (`DispenserBlock.registerBehavior`), расходует яйцо |

### Высота спавна — приоритет игрока

Валидные кандидаты (колонна загружена, поверхность `MOTION_BLOCKING_NO_LEAVES`+1, свободно сверху, лимиты и цель по точным координатам, чанк загружен до чтения высоты) собираются по всему кольцу 12–40; при `spawnPreferPlayerHeight` (по умолчанию включено, конфиг `spawnPreferPlayerHeight` в общем toml) выбирается кандидат с минимальным `|ΔY|` к высоте блока целевого игрока (`player.getBlockY()`) — колонна на высоте игрока (поверхность) приоритетна, пещера под игроком — запасной вариант (первый кандидат при равенстве). Без переключателя — прежнее поведение (первый валидный). Не обходит лимиты/правила позиции (правило 6): только выбор из уже валидных колонн; Орда и ночная толпа идут тем же путём (`spawnOne`).

## Нижний мир

`NetherSpawnHandler`: враждебные мобы не спавнятся в Нижнем мире вообще (командные спавны и яйца призыва работают) — Нижний мир источник заражения, а не поле боя.

### Пиглины и страйдеры в аду не пропадают

- Животные в Нижнем мире не превращаются и не удаляются: ветка превращения животных `MobReplacementHandler.onEntityJoin` (курица-маунт джокки — `Animal`, со 2-й волны при `infectAnimals`) разрешена только в `OVERWORLD` (`animalConversionAllowed` — гейт в начале животной ветки). Раньше ветка не была ограничена измерением, курица-маунт уходила в `queueAnimalConversion` → `original.discard()` уносил пассажира-пиглина (`little`/джокки на курице). `ExistingMobReplacer` (старт волны) и враждебная ветка уже overworld-only.
- `NetherSpawnHandler.onFinalizeSpawn` пропускает ванильных нейтральных мобов Нижнего мира до отбраковки `Enemy`: `instanceof Piglin` (детёныш/джокки) и `instanceof Strider` (джокки на страйдере) — не блокируются. Враждебные по-прежнему не спавнятся; курица-джокки держит и гейта превращения (1-я причина), и пиглин-джокки — не блокировки спавна (2-я причина).

## Удалённые боссы

`removedBosses` (по умолчанию дракон и Иссушитель) — удаляются и блокируются на любой волне; их роли: звезда Нижнего мира приходит с боссов, Энд заблокирован (`endBlocked`).

## Поток

```mermaid
flowchart TD
    E[EntityJoinLevelEvent / FinalizeSpawnEvent] --> R{замена?}
    R -->|да| Q[Очередь замен]
    Q --> L{Есть место в лимитах?}
    L -->|да| Z[InfectedZombie с видом по волне]
    L -->|нет| Drop[Пропуск записи]
    R -->|нет| C[лимит пройден?]
    C -->|да| Spawn[спавн как есть]
    C -->|нет| Block[отмена спавна]
    N[NightCrowdHandler: ночь, Безумие] --> Spawn2[спавн толпы вокруг игроков]
    B[BossSpawnHandler: ночь, волна 10k] --> Boss[босс + боссбар]
```

## Исходники

- `src/main/java/com/skadiproject/outbreak/MobReplacementHandler.java` — обработка очереди замен
- `src/main/java/com/skadiproject/outbreak/ZombieCapHandler.java`
- `src/main/java/com/skadiproject/outbreak/ZombieDensityController.java` — цель плотности и выбор точек спавна
- `src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java`
- `src/main/java/com/skadiproject/outbreak/NightCrowdHandler.java`, `BossSpawnHandler.java`
- `src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java`, `MobOrigins.java`

## См. также

- [Пакет mob](Dev-Package-Mob)
- [Креатив и вкладка мода](About-Creative-Tab) — спавн яйцом для игроков
- [ИИ зомби](Dev-System-Zombie-AI) — умения после спавна
- [Производительность внешнего вида](Dev-Model-Performance) — замер на 100 зомби
