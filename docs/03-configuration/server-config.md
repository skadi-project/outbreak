---
title: Серверный конфиг по разделам
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java]
updated: 2026-12-05
commit: bb37a1d
---

# Серверный конфиг по разделам

Практические пояснения к общему конфигу `config/outbreak-common.toml` (`Config.java`). Полные таблицы всех 134 ключей — [06-reference/config-reference.md](../06-reference/config-reference.md).

## Спавн и лимиты зомби

Ключи `spawnInfected`, `spawnChance`, `maxZombiesPerPlayer`, `maxZombiesPerWorld`, `replaceHostileMobs`, `infectVillagers`, `infectAnimals`, `removedBosses` — управляют тем, кто и сколько появляется. `spawnChance` — вероятность естественного спавна заражённого в процентах; `replaceHostileMobs` заменяет ванильных враждебных мобов Верхнего мира заражёнными с 1-й волны. Список `removedBosses` удаляет из мира и блокирует спавн указанных сущностей (по умолчанию дракон и Иссушитель).

## Безумие и виральность

`forcedMadness` принудительно включает Безумие независимо от суток. `viralPropagation`/`viralRadius`/`viralChance` — заражение окружающих при смерти носителя.

## Заражение игрока

`infectionHitChanceWave1/9/Madness` — шанс заразиться от удара зомби (линейно растёт от волны 1 к 9, в Безумии — своё значение); `infectionStageSeconds` — длительность одной из трёх стадий (по умолчанию 300 с = 15 минут до превращения); `cureChanceStage1/2/3` — шансы антидота; `infectedMeatInfectionChance` — риск сырого мяса; `netherInfectionThresholdMinutes` — накопленные минуты в Нижнем мире до заражения. `playerImmunity`, `infectionDisplay`, `infectionDecay`, `maxInfection` — базовые переключатели из ранних этапов разработки.

## Дебаффы

`debuffHitChanceWave1/9/Madness` — шанс получить дебафф от удара; `maxDebuffs` — максимум одновременно; `debuffBlindnessSeconds`/`debuffNauseaSeconds` — длительность Слепоты и Тошноты (остальные эффекты постоянные, пока не вылечены).

## Предметы лечения

`useTimeBandageSeconds`, `useTimePillsSeconds`, `useTimeMedkitSeconds`, `useTimeAntidoteSeconds` — время применения; `interruptUseOnDamage`/`interruptUseOnMovement` — прерывание применения; `medkitHealAmount` — лечение аптечки (в полусердцах); `chestMedicalLootChance` — шанс лекарств в сундуках структур; `infectedMeatInfectionChance` — риск мяса.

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

Базовые шансы утром: `eventSupplyDropBase`, `eventBloodMoonBase`, `eventBlueMoonBase`, `eventHordeBase`, `eventFogBase`; рост с волной: `eventChancePerWave`, потолок `eventChanceMax`; длительности: `eventBloodMoonDays`, `eventBlueMoonDays` (сокращается с волнами), `eventFogDays`. Ящик: `supplyDropMinRadius/MaxRadius/Attempts`, `supplyMedItems`, `supplyFoodItems`, `supplyAntidoteChance`, `supplyCrowdTimerMinutes`, `supplyCrowdCount`. Кровавая луна: `bloodMoonHealthMult/DamageMult/SpawnMult/CrowdMult`. Орда: `hordeBaseSize`, `hordePerWave`, `hordeInnerRadius`.

## Мир

Рейды на деревни: `villageRaidsEnabled`, `villageRaidStartWave`, `villageRaidPlayerRadius`, `villageRaidProtectRadius`, `villageRaidBase`, `villageRaidPerWave`. Нижний мир: `netherBlazeRodCount`. Энд: `endBlocked`, `endermanPearlCount`, `endermanPearlChance`.

## Производительность

`repathBudgetPerTick` — максимум пересчётов путей в тик; `maxBreakingZombiesPerPlayer`, `maxBuildingZombiesPerPlayer` — лимиты одновременно ломающих/строящих зомби рядом с игроком (1000+ = отключить лимит); `crowdRepathTicks`, `storageRepathTicks`, `supplyDropAttempts` — частоты и попытки.

## Отладка

`debug` — расширенный лог волн и событий (`DebugLogListener`, логи загрузки мира).

## См. также

- [06-reference/config-reference.md](../06-reference/config-reference.md) — все ключи таблицами
- [presets.md](presets.md), [recipes-cookbook.md](recipes-cookbook.md)
