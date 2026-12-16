---
title: Справочник конфига
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/ClientConfig.java]
updated: 2026-12-16
commit: 4e372ca
---

# Справочник конфига

Страница собрана из кода автоматически: ключи, типы, значения по умолчанию и диапазоны взяты из `Config.java` (общий конфиг) и `ClientConfig.java` (клиентский). Комментарии — из кода (`.comment(...)`).

Файлы конфига:

- Общий (COMMON): `config/outbreak-common.toml` (в папке игры или сервера; применяется ко всему запуску)
- Клиентский (CLIENT): `config/outbreak-client.toml`

Практические пояснения: [Обзор конфигов](Config-Overview), [Серверный конфиг](Config-Server), [Клиентский конфиг](Config-Client).

## Общий конфиг (`Config.java`, `config/outbreak-common.toml`)

| Ключ | Тип | По умолчанию | Диапазон | Описание |
|---|---|---|---|---|
| `breakLevel1MaxHardness` | Double | `1.0` | 0.1–50.0 | Break level 1 (wave skillBreakWave): max block hardness (dirt, sand, gravel, leaves, wool, glass). |
| `breakLevel2MaxHardness` | Double | `2.5` | 0.1–50.0 | Break level 2 (wave skillBuildWave): max block hardness (wood, doors, cobblestone, bricks). |
| `breakLevel3MaxHardness` | Double | `5.0` | 0.1–50.0 | Break level 3 (wave skillClimbWave): max block hardness (stone, ores, iron blocks). |
| `breakLevel4Wave` | Int | `8` | 1–999 | Wave from which zombies break all blocks except protected ones (level 4). |
| `cureChanceStage1` | Double | `100.0` | 0.0–100.0 | Antidote cure chance at infection stage 1, percent. |
| `cureChanceStage2` | Double | `75.0` | 0.0–100.0 | Antidote cure chance at infection stage 2, percent. |
| `cureChanceStage3` | Double | `50.0` | 0.0–100.0 | Antidote cure chance at infection stage 3, percent. |
| `debuffBlindnessSeconds` | Int | `10` | 1–120 | Blindness duration in seconds (permanent effects are unplayable; Blindness is time-limited). |
| `debuffHitChanceWave1` | Double | `5.0` | 0.0–100.0 | Debuff chance on hit by InfectedZombie at wave 1, percent. |
| `debuffHitChanceWave9` | Double | `50.0` | 0.0–100.0 | Debuff chance on hit by InfectedZombie at wave 9 (linear between wave 1 and 9, capped after), percent. |
| `debuffNauseaSeconds` | Int | `10` | 1–120 | Nausea duration in seconds (permanent effects are unplayable; Nausea is time-limited). |
| `debuffMaxSeconds` | Int | `60` | 1–120 | S70.1: потолок длительности боевого дебаффа в секундах — любой источник (в т.ч. ранее «постоянные» записи PERMANENT и старые сохранения, INFINITE_DURATION больше не создаётся). |
| `debuffApplyChance` | Double | `0.5, 0.0, 1.0` | 0.0–1.0 | S70.1: множитель шанса наложения дебаффа при ударе (дебафф ниже 1.4.2: 5/50/60 % → 2.5/25/30 % по умолчанию). 1.0 — прежний шанс. |
| `spawnPreferPlayerHeight` | Boolean | `true` | — | S67.1: зомби спавнятся приоритетно на высоте целевого игрока (минимум |ΔY| среди валидных колонн кольца спавна); пещера под игроком — запасной вариант. `false` — прежнее поведение (первый валидный кандидат). |
| `infectionHitChanceWave1` | Double | `3.0` | 0.0–100.0 | Infection chance on hit by InfectedZombie at wave 1, percent. |
| `infectionHitChanceWave9` | Double | `20.0` | 0.0–100.0 | Infection chance on hit by InfectedZombie at wave 9 (linear between wave 1 and 9, capped after), percent. |
| `protectedBlocks` | List<String> | `java.util.List.of("minecraft:bedrock", "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:end_portal_frame", "minecraft:end_portal", "minecraft:nether_portal", "minecraft:reinforced_deepslate", "minecraft:command_block", "minecraft:barrier", "minecraft:portal"), o -> true` | — |  |
| `removedBosses` | List<String> | `List.of("minecraft:ender_dragon", "minecraft:wither"), o -> o instanceof String s && s.contains(":")` | — | Should weather affect infection spread? Should infection spread only at night? At wave 1+ replace vanilla hostile mobs in the Overworld with InfectedZombie. At wave 1+ villagers become zombie villagers (S3.4). At wave 2+ passive and neutral animals (except tamed pets) become infected zombies (S3.5). Entity type IDs that are removed from the world and blocked from spawning at any wave. |
| `spawnInfected` | Boolean | `true` | — | Should infected zombies spawn in the world? |
| `spawnChance` | Int | `5, 0, 100` | 0–100 | Chance (in percent) for infected to spawn naturally. Range: 0-100 |
| `maxZombiesPerPlayer` | Int | `100, 0, Integer.MAX_VALUE` | 0–`Integer.MAX_VALUE` | Максимум зомби на игрока. **0 = без лимита**; верхней границы нет (только тип `int`). Слишком большие значения могут вызвать зависания и лаги |
| `maxZombiesPerWorld` | Int | `0, 0, Integer.MAX_VALUE` | 0–`Integer.MAX_VALUE` | Максимум зомби в мире. **По умолчанию 0 = без лимита**; верхней границы нет |
| `limitsWarnThreshold` | Int | `150, 1, Integer.MAX_VALUE` | 1–`Integer.MAX_VALUE` | Порог предупреждения о большом лимите зомби на игрока. Не предел: значения выше применяются, но мод пишет предупреждение (один раз на ключ) |
| `spawnBatchMaxPerTick` | Int | `2, 1, 64` | 1–64 | Сколько зомби контроллер плотности может добавить за один тик |
| `throttleEnabled` | Boolean | `true` | — | Мягкая пауза роста при низком TPS. Существующие зомби не удаляются |
| `throttleMinTps` | Double | `16.0, 1.0, 20.0` | 1.0–20.0 | Ниже этого TPS рост приостанавливается |
| `throttleResumeTps` | Double | `18.0, 1.0, 20.0` | 1.0–20.0 | Выше этого TPS рост возобновляется |
| `densityBase` | Int | `20, 0, Integer.MAX_VALUE` | 0–`Integer.MAX_VALUE` | Цель плотности зомби вокруг игрока на волне 1 |
| `densityWaveStart` | Int | `100, 0, Integer.MAX_VALUE` | 0–`Integer.MAX_VALUE` | Ночная цель обычного спавна на одного игрока в первый день волны 1 (порог появления волн) |
| `densityWaveIncrement` | Int | `100, 0, Integer.MAX_VALUE` | 0–`Integer.MAX_VALUE` | Прирост ночной цели на одного игрока за полную волну, размазанный по её дням |
| `densityDayMultiplier` | Double | `0.5, 0.0, 1.0` | 0.0–1.0 | Дневная доля обычной ночной цели, округляется вверх; цель дня по умолчанию ≈ 70 зомби (половина ночных 100) |
| `densityPerWave` | Int | `6, 0, Integer.MAX_VALUE` | 0–`Integer.MAX_VALUE` | Прирост цели плотности за каждую волну выше первой |
| `perfTpsTarget` | Double | `18.0, 1.0, 20.0` | 1.0–20.0 | Целевой TPS при штатной плотности зомби (используется в отчётах о производительности) |
| `forcedMadness` | Boolean | `false` | — | Force madness mode (overrides natural progression). |
| `storageBlocks` | List<String> | `java.util.List.of("minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel", "minecraft:shulker_box", "minecraft:white_shulker_box", "minecraft:orange_shulker_box", "minecraft:magenta_shulker_box", "minecraft:light_blue_shulker_box", "minecraft:yellow_shulker_box", "minecraft:lime_shulker_box", "minecraft:pink_shulker_box", "minecraft:gray_shulker_box", "minecraft:light_gray_shulker_box", "minecraft:cyan_shulker_box", "minecraft:purple_shulker_box", "minecraft:blue_shulker_box", "minecraft:brown_shulker_box", "minecraft:green_shulker_box", "minecraft:red_shulker_box", "minecraft:black_shulker_box", "minecraft:hopper", "minecraft:dispenser", "minecraft:dropper", "minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker"), o -> true` | — |  |
| `viralPropagation` | Boolean | `true` | — | Should infected spread the virus on death? |
| `viralRadius` | Int | `3, 1, 64` | 1–64 | Radius (in blocks) for viral spread. Range: 1-64 |
| `viralChance` | Int | `50, 0, 100` | 0–100 | Chance (in percent) for non-infected to become infected. Range: 0-100 |
| `playerImmunity` | Boolean | `true` | — | Should players be immune to the virus? |
| `infectionDisplay` | Boolean | `true` | — | Should infection level be displayed on HUD? |
| `debug` | Boolean | `false` | — | Enable verbose debug logging |
| `infectionDecay` | Int | `600, 1, 1000` | 1–1000 | How many game ticks (1/20 second) it takes for infection to decrease by 1. Range: 1-1000 |
| `maxInfection` | Int | `100, 1, 100` | 1–100 | Maximum infection level. Range: 1-100 |
| `infectedDropItems` | Boolean | `true` | — | Should infected drop infected loot? |
| `infectedLootChance` | Int | `20, 0, 100` | 0–100 | Chance (in percent) for infected to drop loot. Range: 0-100 |
| `weatherAffected` | Boolean | `true` | — | Should weather affect infection spread? |
| `nightOnly` | Boolean | `false` | — | Should infection spread only at night? |
| `replaceHostileMobs` | Boolean | `true` | — | At wave 1+ replace vanilla hostile mobs in the Overworld with InfectedZombie. |
| `infectVillagers` | Boolean | `true` | — | At wave 1+ villagers become zombie villagers (S3.4). |
| `infectAnimals` | Boolean | `true` | — | At wave 2+ passive and neutral animals (except tamed pets) become infected zombies (S3.5). Codes 21-34 carriers (8 «остальных мирных» 27-34 добавлены в S75.1, шанс `infectAnimalChance`). |
| `infectionHitChanceMadness` | Double | `30.0, 0.0, 100.0` | 0.0–100.0 | Infection chance on hit by InfectedZombie in Madness, percent. |
| `infectionStageSeconds` | Int | `300, 5, 7200` | 5–7200 | Duration of one infection stage in real seconds (default 300 = 5 minutes, 3 stages total = 15 minutes). |
| `netherInfectionThresholdMinutes` | Int | `20, 1, 600` | 1–600 | Accumulated real minutes in the Nether before infection stage 1 starts. Counter decays in the Overworld at the same rate. |
| `debuffHitChanceMadness` | Double | `60.0, 0.0, 100.0` | 0.0–100.0 | Debuff chance on hit by InfectedZombie in Madness, percent. |
| `maxDebuffs` | Int | `5, 1, 10` | 1–10 | Maximum concurrent mod debuffs on one player. |
| `useTimeBandageSeconds` | Int | `2, 1, 60` | 1–60 | Bandage use duration in seconds. |
| `useTimePillsSeconds` | Int | `1, 1, 60` | 1–60 | Pills use duration in seconds. |
| `useTimeMedkitSeconds` | Int | `5, 1, 60` | 1–60 | Medkit use duration in seconds. |
| `useTimeAntidoteSeconds` | Int | `3, 1, 60` | 1–60 | Antidote syringe use duration in seconds. |
| `interruptUseOnDamage` | Boolean | `true` | — | Using a medical item is interrupted when the user takes damage. |
| `interruptUseOnMovement` | Boolean | `false` | — | Using a medical item is interrupted when the user moves (extra restriction, off by default). |
| `medkitHealAmount` | Double | `6.0, 0.0, 20.0` | 0.0–20.0 | Health restored by medkit, in half-hearts (2.0 = one heart). |
| `infectedMeatInfectionChance` | Double | `50.0, 0.0, 100.0` | 0.0–100.0 | Chance of infection when eating raw infected meat, percent. |
| `chestMedicalLootChance` | Double | `40.0, 0.0, 100.0` | 0.0–100.0 | Chance for a structure chest to contain medical loot, percent. |
| `drops.enabled` | Boolean | `true` | — | Enable extra drops from infected carriers (carrier materials and rotten flesh from infected animals). |
| `drops.extraChance` | Int | `35, 0, 100` | 0–100 | Общий шанс дополнительного дропа по происхождению; глаз и нити каждого паука используют один бросок. |
| `drops.rottenFleshChance` | Int | `75, 0, 100` | 0–100 | Chance (in percent) for rotten flesh from infected animals. |
| `drops.rottenFleshMin` | Int | `0, 0, 64` | 0–64 | Minimum rotten flesh count from infected animals. |
| `drops.rottenFleshMax` | Int | `2, 0, 64` | 0–64 | Maximum rotten flesh count from infected animals. |
| `drops.stringCount` | Int | `1, 0, 64` | 0–64 | String count from infected spider and cave spider carriers. |
| `drops.boneCount` | Int | `1` | 0–64 | Костей с заражённого скелета при успешном броске; `0` отключает выпадающие кости. |
| `drops.spiderEyeCount` | Int | `1` | 0–64 | Глаз с заражённого обычного или пещерного паука при успешном броске; `0` отключает глаза, но не нити. |
| `drops.woolCount` | Int | `1, 0, 64` | 0–64 | Base wool count from infected sheep (range: count..count+1, 1-2 by default). |
| `drops.leatherCount` | Int | `1, 0, 64` | 0–64 | Base leather count from infected cow and horse (range: count..count+1); rabbit is not affected (drops rabbit foot). |
| `drops.rabbitFootCount` | Int | `1, 0, 64` | 0–64 | Rabbit foot count from infected rabbit carriers. |
| `drops.featherCount` | Int | `1, 0, 64` | 0–64 | Feather count from infected chicken carriers. |
| `cure.infectedMobs` | Boolean | `true` | — | Allow curing infected mobs back to their original form with the antidote syringe. |
| `cure.immunity` | Boolean | `true` | — | Grant infection immunity to a mob cured with the antidote (cured mob and cured zombie villager). |
| `cure.healthFraction` | Double | `0.5, 0.0, 1.0` | 0.0–1.0 | Fraction of the infected zombie's max health transferred to the cured mob (capped by the mob's max health). |
| `cure.minSeconds` | Int | `120, 0, 3600` | 0–3600 | Minimum cure duration in seconds (antidote conversion, random). |
| `cure.maxSeconds` | Int | `300, 0, 3600` | 0–3600 | Maximum cure duration in seconds (random in min..max; max < min is clamped to min). |
| `loot.infectedMeatWeight` | Int | `12, 0, 1000` | 0–1000 | Reference weight of infected_meat in the medical_loot sub-table (the loot table itself is static JSON; this value is verified by a test to match). |
| `loot.bossSerumWeight` | Int | `1, 0, 1000` | 0–1000 | Reference weight of boss_serum in the medical_loot sub-table (rare, 1 by default; verified by a test to match). |
| `variantHealthScale` | Double | `1.0, 0.1, 10.0` | 0.1–10.0 | Multiplier applied to every zombie variant's maxHealth. |
| `variantSpeedScale` | Double | `1.0, 0.1, 10.0` | 0.1–10.0 | Multiplier applied to every zombie variant's speed. |
| `variantDamageScale` | Double | `1.0, 0.0, 10.0` | 0.0–10.0 | Multiplier applied to every zombie variant's attackDamage. |
| `variantWeightScale` | Double | `1.0, 0.0, 10.0` | 0.0–10.0 | Multiplier applied to every zombie variant's spawn weight. |
| `bruteKnockbackStrength` | Double | `1.2, 0.0, 5.0` | 0.0–5.0 | Horizontal knockback strength applied by Brute's attack. |
| `bruteKnockbackUp` | Double | `0.5, 0.0, 3.0` | 0.0–3.0 | Vertical knockback applied by Brute's attack. |
| `bomberExplosionPower` | Double | `3.0, 0.5, 10.0` | 0.5–10.0 | Explosion power of Bomber's death explosion (creeper is 3.0). |
| `armadilloArmor` | Double | `12.0, 0.0, 30.0` | 0.0–30.0 | Armadillo's armor value (vanilla zombie has 2). |
| `armadilloToughness` | Double | `4.0, 0.0, 20.0` | 0.0–20.0 | Armadillo's armor toughness value (vanilla zombie has 0). |
| `armadilloProjectileResistance` | Double | `50.0, 0.0, 100.0` | 0.0–100.0 | Armadillo's projectile resistance, percent of arrow damage reduced. |
| `toxicCloudDurationTicks` | Int | `200, 20, 12000` | 20–12000 | Duration of Toxic's death poison cloud in ticks. |
| `toxicCloudRadius` | Double | `3.0, 1.0, 10.0` | 1.0–10.0 | Radius of Toxic's death poison cloud in blocks. |
| `mutantRegenHp` | Double | `1.0, 0.0, 10.0` | 0.0–10.0 | Health restored by Mutant's regeneration per second. |
| `queenInfectionMultiplier` | Double | `3.0, 1.0, 10.0` | 1.0–10.0 | Multiplier of infection chance for Queen's attacks. |
| `queenSpawnIntervalTicks` | Int | `200, 20, 12000` | 20–12000 | Interval between baby zombie spawns by Queen, in ticks. |
| `queenMaxBabies` | Int | `4, 1, 64` | 1–64 | Maximum number of baby zombies a Queen can spawn in her lifetime. |
| `skillDoorsWave` | Int | `2, 1, 999` | 1–999 | Wave from which zombies can open doors. |
| `skillJumpWave` | Int | `3, 1, 999` | 1–999 | Wave from which zombies can jump over 1-block obstacles. |
| `skillBreakWave` | Int | `4, 1, 999` | 1–999 | Wave from which zombies can break blocks (break level 1). |
| `skillBuildWave` | Int | `5, 1, 999` | 1–999 | Wave from which zombies can place blocks (stairs, bridges). |
| `skillClimbWave` | Int | `6, 1, 999` | 1–999 | Wave from which zombies can climb walls (spider-like). |
| `skillCrowdWave` | Int | `7, 1, 999` | 1–999 | Wave from which zombies gather in crowds and flank fortifications. |
| `skillStorageWave` | Int | `8, 1, 999` | 1–999 | Wave from which zombies prioritize storage blocks when player is far. |
| `breakSpeedMultiplier` | Double | `1.0, 0.1, 20.0` | 0.1–20.0 | Base break time multiplier (1.0 = bare hand time of a player). Higher = slower breaking. |
| `diggerBreakSpeedMultiplier` | Double | `3.0, 1.0, 20.0` | 1.0–20.0 | Digger variant break speed multiplier (breaks 3x faster: time divided by this). |
| `buildCooldownTicks` | Int | `10, 1, 200` | 1–200 | Ticks between block placements by a building zombie (foreman divides this by his multiplier). |
| `foremanBuildSpeedMultiplier` | Double | `3.0, 1.0, 20.0` | 1.0–20.0 | Foreman variant builds this many times faster (cooldown divided by this). |
| `buildStartSupply` | Int | `8, 0, 64` | 0–64 | Starting block supply for zombies with the building skill (they also pick up BlockItems from the ground). |
| `buildMaxSupply` | Int | `16, 1, 128` | 1–128 | Maximum block supply a building zombie can carry. |
| `buildBlockId` | String | `"minecraft:cobblestone"` | — | Block id zombies place when building stairs and bridges. |
| `climbSpeed` | Double | `0.2, 0.05, 1.0` | 0.05–1.0 | Vertical climb speed (blocks per tick) when a zombie climbs a wall. Vanilla spider uses 0.2. |
| `climberSpeedMultiplier` | Double | `3.0, 1.0, 10.0` | 1.0–10.0 | Climber variant climbs this many times faster. |
| `crowdRadius` | Double | `16.0, 2.0, 64.0` | 2.0–64.0 | Radius (blocks) in which a zombie looks for fellow zombies moving to the same target. |
| `crowdRepathTicks` | Int | `20, 1, 200` | 1–200 | Ticks between crowd/detour path recalculations (performance budget, rule 6). |
| `detourDistance` | Int | `6, 1, 32` | 1–32 | Max sideways distance (blocks) a zombie probes when looking for a detour around fortifications. |
| `storageSearchRadius` | Int | `24, 2, 64` | 2–64 | Radius (blocks) in which zombies on wave 8+ look for storages when the player is far. |
| `storagePlayerFarDistance` | Int | `32, 1, 256` | 1–256 | The player must be farther than this (blocks) for zombies to prioritize storages. |
| `storageRepathTicks` | Int | `60, 1, 400` | 1–400 | Ticks between storage searches per zombie (performance budget, rule 6). |
| `repathBudgetPerTick` | Int | `10, 1, 1000` | 1–1000 |  |
| `maxBreakingZombiesPerPlayer` | Int | `8, 1, 1000` | 1–1000 |  |
| `maxBuildingZombiesPerPlayer` | Int | `8, 1, 1000` | 1–1000 |  |
| `breakStuckDelayTicks` | Int | `20, 1, 200` | 1–200 |  |
| `nightCrowdStartWave` | Int | `10, 1, 1000` | 1–1000 | First wave with nightly zombie crowds (madness starts here by default). |
| `nightCrowdBase` | Int | `10, 1, 100` | 1–100 | Crowd size at the start wave, per player. |
| `nightCrowdPerWave` | Int | `2, 0, 50` | 0–50 |  |
| `nightCrowdScalePerWave` | Double | `0.05, 0.0, 1.0` | 0.0–1.0 | Crowd zombie health growth per wave above the start wave (multiplier per wave). |
| `nightCrowdDamagePerWave` | Double | `0.05, 0.0, 1.0` | 0.0–1.0 | Crowd zombie attack damage growth per wave above the start wave (multiplier per wave). |
| `nightCrowdScaleMax` | Double | `10.0, 1.0, 100.0` | 1.0–100.0 | Maximum health/damage multiplier for crowd zombies (overflow protection). |
| `bossEnhancedMultiplier` | Double | `2.0, 1.0, 20.0` | 1.0–20.0 | Health/damage multiplier for bosses on their second+ cycle (waves after 50). |
| `bossBarRange` | Int | `48, 8, 256` | 8–256 | Players within this radius (blocks) see the boss health bar. |
| `bossSerumDropCount` | Int | `1, 0, 64` | 0–64 | Boss serum items dropped by each boss. |
| `bossNetherStarDropCount` | Int | `1, 0, 64` | 0–64 | Nether stars dropped by each boss (replaces the Wither as a beacon source). |
| `eventSupplyDropBase` | Int | `5, 0, 100` | 0–100 | Base chance (%) of supply crate event each morning at wave 1. |
| `eventBloodMoonBase` | Int | `5, 0, 100` | 0–100 | Base chance (%) of blood moon each morning at wave 1. |
| `eventBlueMoonBase` | Int | `5, 0, 100` | 0–100 | Base chance (%) of blue moon each morning at wave 1. |
| `eventHordeBase` | Int | `5, 0, 100` | 0–100 | Base chance (%) of horde event each morning at wave 1. |
| `eventFogBase` | Int | `5, 0, 100` | 0–100 | Base chance (%) of fog event each morning at wave 1. |
| `eventChancePerWave` | Int | `2, 0, 100` | 0–100 | Chance (%) added per wave above 1 for every event. |
| `eventChanceMax` | Int | `40, 1, 100` | 1–100 | Maximum chance (%) for any event. |
| `eventBloodMoonDays` | Int | `1, 1, 30` | 1–30 | Duration of the blood moon event in days. |
| `eventBlueMoonDays` | Int | `3, 1, 30` | 1–30 | Base duration of the blue moon event in days (shortens with waves: 3 early, 1 in madness). |
| `eventFogDays` | Int | `1, 1, 30` | 1–30 | Duration of the fog event in days. |
| `supplyDropMinRadius` | Int | `200, 0, 4000` | 0–4000 | Minimum distance (blocks) from the player to search for a supply crate spot. |
| `supplyDropMaxRadius` | Int | `1000, 16, 4000` | 16–4000 | Maximum distance (blocks) from the player to search for a supply crate spot. |
| `supplyLootMode` | String | `random` | random|guaranteed | S74.1: случайный лут ящика (random — веса 3/3/2, ванильное полезное с supplyBonusChance) или guaranteed — прежний фиксированный набор 1.4.3 (режим `guaranteed` — регрессия к набору 1.4.3; в 1.4.4 по умолчанию `random`). |
| `supplyBonusChance` | Int | `50` | 0–100 | Шанс (%) добавить ванильный полезный предмет (supplyBonusItems) к случайному луту ящика. |
| `supplyBonusItems` | String list | `minecraft:torch,minecraft:coal,minecraft:iron_ingot,minecraft:wheat,minecraft:wheat_seeds,minecraft:stick` | — | ID ванильных полезных предметов для случайного бонуса ящика; неизвестные id пропускаются, пустой пул — без бонуса. |
| `supplyBonusWeight` | Int | `2` | 1–10 | Вес пула «полезное ванильное» случайного лута. |
| `supplyMedWeight` | Int | `3` | 1–10 | Вес пула лекарств случайного лута (>=1 лекарство всегда). |
| `supplyFoodWeight` | Int | `3` | 1–10 | Вес пула еды случайного лута (>=1 еда всегда). |

| `supplyDropAttempts` | Int | `20, 1, 100` | 1–100 | Random spot attempts before giving up (performance guard, rule 6). |
| `supplyMedItems` | Int | `3, 1, 3` | 1–3 | Guaranteed medicine kinds in a supply crate (1 = bandage only). |
| `supplyFoodItems` | Int | `4, 1, 4` | 1–4 | Guaranteed food kinds in a supply crate (up to 4 vanilla foods). |
| `supplyAntidoteChance` | Int | `35, 0, 100` | 0–100 | Chance (%) of an antidote syringe in a supply crate. |
| `supplyCrowdTimerMinutes` | Int | `5, 1, 60` | 1–60 | Minutes after the first crate opening before zombies converge on it. |
| `supplyCrowdCount` | Int | `8, 1, 64` | 1–64 | Zombies that converge on an opened crate (capped by world budget). |
| `bloodMoonHealthMult` | Double | `1.5, 1.0, 10.0` | 1.0–10.0 | Zombie health multiplier during a blood moon night. |
| `bloodMoonDamageMult` | Double | `1.5, 1.0, 10.0` | 1.0–10.0 | Zombie damage multiplier during a blood moon night. |
| `bloodMoonSpawnMult` | Double | `2.0, 1.0, 10.0` | 1.0–10.0 | Spawn chance multiplier during a blood moon night. |
| `bloodMoonCrowdMult` | Double | `2.0, 1.0, 5.0` | 1.0–5.0 | Night crowd size multiplier during a blood moon night. |
| `hordeBaseSize` | Int | `8, 1, 64` | 1–64 | Horde size per player at wave 1. |
| `hordePerWave` | Int | `2, 0, 16` | 0–16 | Horde size added per wave above 1. |
| `hordeInnerRadius` | Double | `20.0, 8.0, 64.0` | 8.0–64.0 | Inner radius (blocks) of the horde spawn ring around a player. |
| `hordeRingWidth` | Double | `12.0, 1.0, 32.0` | 1.0–32.0 | Ширина кольца спавна Орды (блоков) вокруг игрока |
| `hordePlacementAttempts` | Int | `6, 1, 16` | 1–16 | Максимум попыток позиции на каждого зомби Орды в стартовой группе |
| `villageRaidsEnabled` | Boolean | `true` | — | Enable night village raids (wave 1+, player near a village). |
| `villageRaidAnnounce` | Boolean | `true` | — | Титул «Рейд на деревню!» + звук VILLAGE_RAID + координаты при старте (S72.1). |
| `villageRaidRequirePlayerNear` | Boolean | `true` | — | Рейд только при игроке в villageRaidPlayerRadius от деревни (S72.1). |
| `villageRaidSkipDuringVanillaRaid` | Boolean | `true` | — | Модовый рейд не стартует, пока активен ванильный рейд разбойников в радиусе рейда (S72.1). |

| `villageRaidStartWave` | Int | `1, 1, 100` | 1–100 | Wave number when village raids become possible. |
| `villageRaidPlayerRadius` | Int | `128, 16, 1024` | 16–1024 | Player must be within this radius (blocks) of village POIs for a raid. |
| `villageRaidVillagerRadius` | Int | `32, 1, 128` | 1–128 | POI-точка деревни считается целью рейда, только если в этом радиусе (блоков) от неё есть живой житель; зомби-житель не считается |
| `villageRaidMaxCandidates` | Int | `8, 1, 64` | 1–64 | Максимум кандидатов POI-точек деревни, просматриваемых при поиске цели рейда (по близости) |
| `villageRaidProtectRadius` | Int | `24, 4, 128` | 4–128 | Villagers within this radius of a player are protected from infection. |
| `villageRaidBase` | Int | `6, 1, 64` | 1–64 | Zombies per village raid at the starting wave. |
| `villageRaidPerWave` | Int | `2, 0, 16` | 0–16 | Extra zombies per wave above the starting wave. |
| `villageInfectedHelmetEnabled` | Boolean | `true` | — | S73.1: зомби путей заражённой деревни (удалённое заражение, ночной рейд) получают шлем (не горят моментально на солнце). |
| `villageInfectedHelmetChance` | Double | `1.0` | 0.0–1.0 | Шанс шлема у зомби заражённой деревни (0 = старое поведение). |
| `villageInfectedHelmetItem` | String | `minecraft:leather_helmet` | — | ID предмета шлема (unknown id — без шлема, разовый warn). |

| `netherBlazeRodCount` | Int | `2, 0, 16` | 0–16 | Blaze rods added to each nether fortress chest (0 = disable). |
| `endBlocked` | Boolean | `true` | — | Block the End dimension entirely (portal activation and travel). |
| `endermanPearlCount` | Int | `1, 0, 8` | 0–8 | Ender pearls dropped by an infected enderman zombie (origin=enderman). |
| `endermanPearlChance` | Int | `100, 0, 100` | 0–100 | Chance (%) of enderman-origin zombies dropping ender pearls. |

### Секция `[limb]`

| Ключ | Тип | По умолчанию | Диапазон | Описание |
|---|---|---|---|---|
| `limb.enabled` | Boolean | `true` | — | Мастер-выключатель системы частей тела |
| `limb.maxHpHead` | Int | `20` | 1–1000 | Прочность головы; при 0 и `headBreakFatal` — мгновенная смерть |
| `limb.maxHpTorso` | Int | `20` | 1–1000 | Прочность торса; перелом включает кровотечение |
| `limb.maxHpArm` / `limb.maxHpLeg` | Int | `10` | 1–1000 | Прочность каждой руки / ноги |
| `limb.injuredThreshold` | Double | `0.5` | 0.05–1.0 | Доля прочности, ниже которой часть «ранена» (дебаффы) |
| `limb.transferFactor` | Double | `1.0` | 0.0–10.0 | Множитель урона, передаваемого в часть |
| `limb.fallMinDamage` | Double | `3.0` | 0.0–100.0 | Минимальный урон падения, бьющий по ногам |
| `limb.headBreakFatal` | Boolean | `true` | — | Смерть при обнулении прочности головы |
| `limb.bleedIntervalSeconds` | Int | `30` | 1–600 | Интервал тика кровотечения, секунды |
| `limb.bleedDamage` | Double | `1.0` | 0.0–20.0 | Урон кровотечения за тик (HP) |
| `limb.headNauseaSeconds` | Int | `10` | 1–120 | Длительность эпизода тошноты при раненой голове |
| `limb.blindFlashSeconds` | Int | `3` | 1–60 | Длительность вспышки слепоты при сломанной голове |
| `limb.splintRestore` | Double | `0.5` | 0.05–1.0 | Доля прочности, до которой шина чинит сломанную руку/ногу |
| `limb.splintUseSeconds` | Int | `5` | 1–60 | Длительность применения шины |
| `limb.medkitHeal` | Double | `0.5` | 0.0–1.0 | Доля максимума части, восстанавливаемая аптечкой (0 = выкл) |
| `limb.naturalRegenPerMinute` | Double | `2.0` | 0.0–100.0 | Регенерация раненых частей в минуту (0 = выкл; нужно полное HP и сытость 18+) |
| `limb.resetOnDeath` | Boolean | `true` | — | Сброс частей при смерти (возрождение здоровым) |
| `limb.tickInterval` | Int | `10` | 2–100 | Интервал серверного пересчёта эффектов частей, тики |

Дефолты максимальных HP действуют для новых настроек. Существующие значения в `config/outbreak-common.toml` сохраняются; порядок перехода описан в разделе [Данные и старые миры](About-Limbs#данные-и-старые-миры).

## Клиентский конфиг (`ClientConfig.java`, `config/outbreak-client.toml`)

| Ключ | Тип | По умолчанию | Диапазон | Описание |
|---|---|---|---|---|
| `hudEnabled` | Boolean | `true` | — | Show the wave indicator HUD |
| `hudX` | Int | `4, 0, 4096` | 0–4096 | HUD X offset from the left screen edge (pixels) |
| `hudY` | Int | `4, 0, 4096` | 0–4096 | HUD Y offset from the top screen edge (pixels) |
| `hudScale` | Double | `1.0, 0.5, 4.0` | 0.5–4.0 | HUD text scale (1.0 = normal) |
| `hudShowCap` | Boolean | `false` | — | Show the zombie limit on the HUD |
| `limbHudEnabled` | Boolean | `true` | — | Show the limb silhouette HUD |
| `limbHudX` | Int | `8, 0, 4096` | 0–4096 | Limb HUD X offset from the left screen edge (pixels) |
| `limbHudY` | Int | `40, 0, 4096` | 0–4096 | Limb HUD Y offset (below the wave HUD and the infection stage badge) |
| `infectionTimerEnabled` | Boolean | `true` | — | S63.1: индикатор заражения в HUD (в Нижнем мире таймер Nether exposure до первого заражения, при заражении — таймер до перехода стадии). |
| `infectionTimerNetherOnly` | Boolean | `true` | — | S63.1: показывать exposure-таймер только в Нижнем мире (при stage<=0). Таймер стадии виден в любом измерении. |
| `limbHudScale` | Double | `1.0, 0.5, 4.0` | 0.5–4.0 | Limb HUD silhouette scale |
| `heartbeatEnabled` | Boolean | `true` | — | Play the infection heartbeat sound (faster and louder per stage) |
| `screenEffectsEnabled` | Boolean | `true` | — | Screen darkening pulse while infected (red overlay at stage 3) |
| `symptomsBadgeEnabled` | Boolean | `true` | — | Show the infection stage badge in the HUD |
| `customModels` | Boolean | `true` | — | Use the 1.1 zombie textures. `false` returns the 1.0 look |
| `modelGlow` | Boolean | `true` | — | Use glow layers (eyes, veins) on zombie textures |
| `customZombieVillager` | Boolean | `true` | — | Use the Outbreak zombie villager texture (profession layers stay) |
| `maxFpsDropPercent` | Int | `15, 0, 100` | 0–100 | Allowed FPS loss with custom models on, percent (S19.1) |

## См. также

- [Обзор конфигов](Config-Overview) — как менять конфиг
- [Пресеты](Config-Presets) — готовые наборы значений
- [Рецепты настроек](Config-Cookbook) — типовые задачи
