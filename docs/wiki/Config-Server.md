---
title: Серверный конфиг по разделам
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/Limb.java, src/main/java/com/skadiproject/outbreak/LimbData.java, src/main/java/com/skadiproject/outbreak/ZombieDensityController.java, src/main/java/com/skadiproject/outbreak/InfectedDrops.java]
updated: 2026-12-20
commit: a932512
---

# Серверный конфиг по разделам

Практические пояснения к общему конфигу `config/outbreak-common.toml` (`Config.java`). Полные таблицы ключей — в [справочнике конфига](Ref-Config).

## Спавн и лимиты зомби

Ключи `spawnInfected`, `spawnChance`, `maxZombiesPerPlayer`, `maxZombiesPerWorld`, `replaceHostileMobs`, `infectVillagers`, `infectAnimals` (коды 21–34; 8 «остальных мирных» 27–34 со 2-й волны, OVERWORLD, не приручённые; шанс `infectAnimalChance` 0.5), `removedBosses` — управляют тем, кто и сколько появляется. `spawnChance` — вероятность естественного спавна заражённого в процентах; `replaceHostileMobs` заменяет ванильных враждебных мобов Верхнего мира заражёнными с 1-й волны. Список `removedBosses` удаляет из мира и блокирует спавн указанных сущностей (по умолчанию дракон и Иссушитель).

### Лимиты без верхних границ

В релизе 1.2.1 у лимитов **нет верхних границ**: значение можно ставить любым (технический предел — тип `int`). Вместо предела мод предупреждает.

| Ключ | По умолчанию | Смысл |
| --- | --- | --- |
| `maxZombiesPerPlayer` | `0` | Сколько зомби допускается вокруг игрока. **`0` = без лимита** |
| `maxZombiesPerWorld` | `0` | Лимит на мир. **По умолчанию без лимита** |
| `limitsWarnThreshold` | `150` | Порог предупреждения (не предел) |
| `spawnBatchMaxPerTick` | `2` | Сколько зомби контроллер плотности добавляет за тик |
| `throttleEnabled` | `true` | Мягкая пауза роста при низком TPS |
| `throttleMinTps` / `throttleResumeTps` | `16` / `18` | Пороги включения и снятия паузы |
| `densityWaveStart` / `densityWaveIncrement` / `densityDayMultiplier` | `100` / `100` / `0.5` | Ночная цель обычного спавна на волне 1, прирост за полную волну (размазан по дням) и дневная доля |

Предупреждение о рискованном значении выводится тремя способами: в комментарии к ключу в TOML, одной строкой в журнале сервера при загрузке и `/outbreak reload`, и строкой при выполнении `/outbreak cap`/`/outbreak cap player`.

### Контроллер плотности

Число зомби больше не упирается в ванильный лимит спавна: зомби мода не занимают лимит категории `MONSTER`. Вместо этого контроллер плотности добирает зомби вокруг каждого игрока до цели по волне: ночная цель = `densityWaveStart` + `densityWaveIncrement × (волна − 1 + прожитые дни волны / 10)`; днём — `ceil(ночная × densityDayMultiplier)`. Добавляется не больше `spawnBatchMaxPerTick` за тик.

Если сервер проседает ниже `throttleMinTps`, рост приостанавливается; при `throttleResumeTps` возобновляется. **Существующие зомби при этом не удаляются.** Отключить паузу: `throttleEnabled = false`.

`/outbreak cap player <value>` задаёт верхнюю границу на игрока (`maxZombiesPerPlayer`), `/outbreak cap <value>` — мировой лимит (`maxZombiesPerWorld`); это границы, а не цель контроллера. Например, при стандартных `densityWaveStart` = 100 и `densityWaveIncrement` = 100 ночная цель на волне 1 — 100 зомби на игрока (дневная — 50), на волне 6 — 600–690 (дневная — 300–345), поэтому `cap player 100` ограничит поголовье сотней. Чтобы изменить цель по волнам, настраивайте `densityWaveStart`, `densityWaveIncrement` и `densityDayMultiplier`. См. [спавн и замену мобов](Dev-System-Spawning).

## Безумие и виральность

`forcedMadness` принудительно включает Безумие независимо от суток. `viralPropagation`/`viralRadius`/`viralChance` — заражение окружающих при смерти носителя.

## Заражение игрока

`infectionHitChanceWave1/9/Madness` — шанс заразиться от удара зомби (линейно растёт от волны 1 к 9, в Безумии — своё значение); `infectionStageSeconds` — длительность одной из трёх стадий (по умолчанию 300 с = 15 минут до превращения); `cureChanceStage1/2/3` — шансы антидота; `infectedMeatInfectionChance` — риск сырого мяса; `netherInfectionThresholdMinutes` — накопленные минуты в Нижнем мире до заражения. `playerImmunity`, `infectionDisplay`, `infectionDecay`, `maxInfection` — базовые переключатели из ранних этапов разработки.

## Дебаффы

`debuffHitChanceWave1/9/Madness` — шанс получить дебафф от удара; `maxDebuffs` — максимум одновременно; `debuffBlindnessSeconds`/`debuffNauseaSeconds` — базовая длительность Слепоты и Тошноты; с 1.4.3 длительность любого боевого дебаффа ограничена потолком `debuffMaxSeconds` (по умолчанию 60 с), `debuffApplyChance` — множитель шанса наложения.

## Предметы лечения

`useTimeBandageSeconds`, `useTimePillsSeconds`, `useTimeMedkitSeconds`, `useTimeAntidoteSeconds` — время применения; `interruptUseOnDamage`/`interruptUseOnMovement` — прерывание применения; `medkitHealAmount` — лечение аптечки (в полусердцах); `chestMedicalLootChance` — шанс лекарств в сундуках структур; `infectedMeatInfectionChance` — риск мяса.

## Части тела

Секция `[limb]` — вся система локального урона по шести частям ([что это для игрока](About-Limbs), [устройство](Dev-System-Limbs)):

- `limb.enabled` — мастер-выключатель (при `false` эффекты и модификаторы снимаются);
- `limb.maxHpHead/Torso/Arm/Leg` (20/20/10/10 в 1.4.1) — прочность каждой части; `limb.injuredThreshold` (0.5) — порог «ранена»;
- `limb.transferFactor` (1.0) — доля входящего урона, уходящая в часть; `limb.fallMinDamage` (3.0) — порог урона падения для ног;
- `limb.headBreakFatal` (true) — мгновенная смерть при обнулении головы; `limb.resetOnDeath` (true) — сброс частей при смерти;
- кровотечение: `limb.bleedIntervalSeconds` (30) / `limb.bleedDamage` (1.0);
- лечение: `limb.splintRestore` (0.5) / `limb.splintUseSeconds` (5) — шина; `limb.medkitHeal` (0.5) — аптечка; `limb.naturalRegenPerMinute` (2.0) — естественная регенерация;
- голова: `limb.headNauseaSeconds` (10) / `limb.blindFlashSeconds` (3); `limb.tickInterval` (10) — частота серверного пересчёта.

Обновление не подменяет максимумы из существующего конфига. См. [как перейти на новые значения и сохранить травмы](About-Limbs).

Пример усиленного урона по частям: `limb.transferFactor = 1.5`, `limb.bleedDamage = 2.0`. Пример «мягкий режим»: `limb.headBreakFatal = false`, `limb.naturalRegenPerMinute = 6.0` (сама регенерация не лечит переломы).

## Лечение мобов и иммунитет

`cure.infectedMobs` — разрешить лечение заражённых мобов антидотом; `cure.immunity` — выдача иммунитета вылеченным (и вылеченным зомби-жителям); `cure.minSeconds`/`cure.maxSeconds` — границы случайной длительности конвертации (120–300 с, `max < min` прижимается к `min`); `cure.healthFraction` — доля максимума здоровья зомби, переносимая вылеченному мобу. Команда `/outbreak immunity` показывает и снимает признак.

## Дроп носителей и лут данжей

`drops.enabled` — общий выключатель дополнительного дропа носителей; `drops.extraChance` — один бросок на весь набор материалов исходного моба. С 1.4.1 `drops.boneCount` задаёт число костей со скелета, а `drops.spiderEyeCount` — число глаз с паука или пещерного паука; нити задаёт `drops.stringCount`. `drops.rottenFleshChance/Min/Max` — отдельный бросок и диапазон гнилой плоти с заражённых животных. Полная таблица материалов — в [предметах и рецептах](About-Items-And-Recipes). `loot.infectedMeatWeight`/`loot.bossSerumWeight` — эталонные веса записей в статичной JSON-таблице `medical_loot` (сверяются тестом; сама таблица меняется только датапаком).

## Виды зомби (множители)

`variantHealthScale`, `variantSpeedScale`, `variantDamageScale`, `variantWeightScale` — глобальные множители поверх JSON-описаний видов (`data/outbreak/zombie_variants/`). Значение 1.0 = без изменений.

## Способности видов

Ключи `bruteKnockbackStrength/Up`, `bomberExplosionPower`, `armadilloArmor/Toughness/ProjectileResistance`, `toxicCloudDurationTicks/Radius`, `mutantRegenHp`, `queenInfectionMultiplier/SpawnIntervalTicks/MaxBabies` — числовые параметры особых видов (Брут, Подрывник, Броненосец, Токсик, Мутант, Королева).

## Умения по волнам

Пороговые волны: `skillDoorsWave` (двери, по умолчанию 2), `skillJumpWave` (прыжки, 3), `skillBreakWave` (ломка, 4), `skillBuildWave` (стройка, 5), `skillClimbWave` (лазание, 6), `skillCrowdWave` (толпы, 7), `skillStorageWave` (хранилища, 8).

## Ломка и стройка

`breakLevel1–3MaxHardness` — максимальная прочность блоков для уровней ломки; `breakLevel4Wave` — волна, с которой зомби ломают всё кроме `protectedBlocks`; `breakSpeedMultiplier`, `diggerBreakSpeedMultiplier` — скорость; `breakStuckDelayTicks` — задержка перед ломкой (защита от ломки «шажков»); `protectedBlocks` — список ID блоков, которые нельзя ломать никогда (по умолчанию бедрок, обсидиан, порталы и т. д.).

Стройка: `buildCooldownTicks`, `foremanBuildSpeedMultiplier`, `buildStartSupply`, `buildMaxSupply`, `buildBlockId` (по умолчанию булыжник).

## Лазание и толпы

`climbSpeed` (0.2 = как паук), `climberSpeedMultiplier`; `crowdRadius`, `crowdRepathTicks`, `detourDistance` — групповое поведение и обход укреплений.

## Хранилища

`storageBlocks` — какие блоки считаются хранилищами (по умолчанию сундуки, бочки, шалкеры, печи и т. д.); `storageSearchRadius`, `storagePlayerFarDistance`, `storageRepathTicks` — поиск хранилищ, когда игрок далеко.

## Ночные толпы и боссы (Безумие)

`nightCrowdStartWave` (10), `nightCrowdBase`, `nightCrowdPerWave`, `nightCrowdScalePerWave`, `nightCrowdDamagePerWave`, `nightCrowdScaleMax` — размер и усиление ночных толп. Боссы: `bossEnhancedMultiplier` (усиление после 50-й волны), `bossBarRange`, `bossSerumDropCount`, `bossNetherStarDropCount`.

## События

Базовые шансы утром: `eventSupplyDropBase`, `eventBloodMoonBase`, `eventBlueMoonBase`, `eventHordeBase`, `eventFogBase`; рост с волной: `eventChancePerWave`, потолок `eventChanceMax`; длительности: `eventBloodMoonDays`, `eventBlueMoonDays` (сокращается с волнами), `eventFogDays`. Ящик: `supplyDropMinRadius/MaxRadius/Attempts`, `supplyMedItems`, `supplyFoodItems`, `supplyAntidoteChance`, `supplyCrowdTimerMinutes`, `supplyCrowdCount`. С 1.4.4: `supplyLootMode` (random|guaranteed — случайный набор или прежний фиксированный), `supplyBonusChance` (0–100), `supplyBonusItems` (6 id по умолчанию torch/coal/iron_ingot/wheat/wheat_seeds/stick). **Формула F09 (1.5.0):** в `random`-режиме `N = supplyMedItems + supplyFoodItems` (по умолчанию 7) стаков лекарств/еды: лекарств = `clamp(floor(N × supplyMedWeight / (supplyMedWeight + supplyFoodWeight)), 1, N−1)`, еды = `N − лекарств`; в каждом пуле предмет выбирается равновероятно. Отдельно остаются антидот (`supplyAntidoteChance` 35%) и антисептик (50%). Бонусный предмет из `supplyBonusItems` добавляется с эффективным шансом `clamp(round(supplyBonusChance × supplyBonusWeight / 2), 0, 100)`: дефолт `2` сохраняет `supplyBonusChance`, `1` — половина, `4+` — двойной с потолком 100%. Дефолтные веса 3/3/2 дают 3 стака лекарств, 4 еды и 50% бонуса. Кровавая луна: `bloodMoonHealthMult/DamageMult/SpawnMult/CrowdMult`. Орда: `hordeBaseSize`, `hordePerWave`, `hordeInnerRadius`.

## Мир

Рейды на деревни: `villageRaidsEnabled`, `villageRaidStartWave`, `villageRaidPlayerRadius`, `villageRaidProtectRadius`, `villageRaidBase`, `villageRaidPerWave`. Гейты 1.4.4: `villageRaidAnnounce` (титул+звук+координаты при старте), `villageRaidRequirePlayerNear` (игрок в `villageRaidPlayerRadius` от деревни), `villageRaidSkipDuringVanillaRaid` (модовый рейд не стартует при активном ванильном рейде). Шлемы заражённой деревни: `villageInfectedHelmetEnabled` (true), `villageInfectedHelmetChance` (1.0), `villageInfectedHelmetItem` (minecraft:leather_helmet) — зомби путей заражённой деревни не горят моментально на солнце. Нижний мир: `netherBlazeRodCount`. Энд: `endBlocked`, `endermanPearlCount`, `endermanPearlChance`.

## Производительность

`repathBudgetPerTick` — максимум пересчётов путей в тик; `maxBreakingZombiesPerPlayer`, `maxBuildingZombiesPerPlayer` — лимиты одновременно ломающих/строящих зомби рядом с игроком (1000+ = отключить лимит); `crowdRepathTicks`, `storageRepathTicks`, `supplyDropAttempts` — частоты и попытки.

## Отладка

`debug` — расширенный лог волн и событий (`DebugLogListener`, логи загрузки мира).

## См. также

- [Справочник конфига](Ref-Config) — все ключи таблицами
- [Пресеты](Config-Presets), [Рецепты настроек](Config-Cookbook)
