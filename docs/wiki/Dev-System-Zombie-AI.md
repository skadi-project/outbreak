---
title: ИИ зомби
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/ZombieSkillManager.java, src/main/java/com/skadiproject/outbreak/ZombieSkill.java, src/main/java/com/skadiproject/outbreak/VariantAbilities.java, src/main/java/com/skadiproject/outbreak/ZombieBreakBlockGoal.java, src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/AbilityState.java]
updated: 2026-12-20
commit: 6e5d211
---

# ИИ зомби

Умения по волнам, ломка, стройка, лазание, толпы, хранилища, способности видов.

## Умения по волнам

Пороги — конфиг (`skillDoorsWave` и др.); включает их `ZombieSkillManager.onWaveStart` (слушатель канала волн, регистрируется в `Outbreak.commonSetup`). Умения `ZombieSkill`:

| Умение | Волна (по умолчанию) | Цель ИИ |
|---|---|---|
| Открытие дверей | `skillDoorsWave` = 2 | — |
| Прыжки через 1 блок | `skillJumpWave` = 3 | `ZombieJumpGoal` |
| Ломка (уровень 1) | `skillBreakWave` = 4 | `ZombieBreakBlockGoal` |
| Стройка | `skillBuildWave` = 5 | `ZombieBuildGoal` |
| Лазание | `skillClimbWave` = 6 | `ZombieClimbGoal` |
| Толпы и обход | `skillCrowdWave` = 7 | `ZombieCrowdGoal` |
| Приоритет хранилищ | `skillStorageWave` = 8 | `ZombieStorageGoal` |

## Ломка блоков

Уровни по прочности: L1 ≤ `breakLevel1MaxHardness` (1.0), L2 (с волны `skillBuildWave`) ≤ 2.5, L3 (с `skillClimbWave`) ≤ 5.0, L4 (с `breakLevel4Wave`) — всё кроме `protectedBlocks`. Скорость: `breakSpeedMultiplier`, Диггер ×3 быстрее. `breakStuckDelayTicks` (20) — зомби ломает только если толкается в блок достаточно долго (не ломает «шажки» и не ломает вместо атаки). Лимит `maxBreakingZombiesPerPlayer` (8) в радиусе 128 блоков. Вес вида умножается на `variantWeightScale` при выборе в пуле спавна.

## Состояние умения для рендера

`AbilityState` (enum `NONE`/`SPIT`/`SCREAM`/`BREAK`/`BUILD`/`CLIMB`, S14.4) — поле сущности, которое выставляют реальные способности (`VariantAbilities`, цели ломки/стройки/лазания). Клиент по нему выбирает позу модели: Плевун запрокидывает голову, Крикун открывает рот, зомби в ломке наклоняется. Состояние живёт секунды, синхронизируется через synched entity data (`DATA_ID_ABILITY` сущности) и сбрасывается в `NONE`; в NBT не сохраняется. Приступ (CALL), топот (STOMP) и воскрешение (RAISE) в коде 1.0 отсутствуют, поэтому таких состояний нет.

## Стройка

`ZombieBuildGoal`: зомби со стройкой ставит `buildBlockId` (булыжник) ступеньками/мостами. Запас: `buildStartSupply` (8) до `buildMaxSupply` (16), пополняется подбором BlockItem с земли. Кулдаун `buildCooldownTicks` (10); Бригадир (foreman) ×3 быстрее. Лимит `maxBuildingZombiesPerPlayer`.

## Лазание

`ZombieClimbGoal`: вертикальная скорость `climbSpeed` (0.2, как паук), Лазатель ×3 (`climberSpeedMultiplier`).

## Толпы

`ZombieCrowdGoal`: зомби в радиусе `crowdRadius` (16) идут на ту же цель; при препятствии пробуют обход в `detourDistance` (6) блоков. Перепланирование не чаще `crowdRepathTicks` (20 тиков) и в пределах `repathBudgetPerTick` на сервер.

## Хранилища

`ZombieStorageGoal` + `StorageIndex`: с волны `skillStorageWave`, когда игрок дальше `storagePlayerFarDistance` (32), зомби направляется к ближайшему блоку из `storageBlocks` в радиусе `storageSearchRadius` (24). Поиск не чаще `storageRepathTicks` (60 тиков).

## Способности видов

`VariantAbilities` (серверный тик и хуки событий):

| Вид | Способность | Ключи |
|---|---|---|
| Брут (brute) | Отбрасывание игрока | `bruteKnockbackStrength`, `bruteKnockbackUp` (0.5) |
| Подрывник (bomber) | Взрыв при смерти | `bomberExplosionPower` (3.0) |
| Броненосец (armadillo) | Броня и сопротивление стрелам | `armadilloArmor` (12), `armadilloToughness` (4), `armadilloProjectileResistance` (50%) |
| Токсик (toxic) | Облако яда при смерти | `toxicCloudDurationTicks` (200), `toxicCloudRadius` (3.0) |
| Мутант (mutant) | Регенерация | `mutantRegenHp` (1.0/с) |
| Королева (queen) | Спавн детёнышей, усиленное заражение | `queenSpawnIntervalTicks` (200), `queenMaxBabies` (4), `queenInfectionMultiplier` (3.0) |

Скример, Фантом, Трекер, Спиттер, Диггер, Бригадир — способности в целях ИИ (крик/притяжение/рытьё/стройка) без отдельных числовых ключей.

## Исходники

- `src/main/java/com/skadiproject/outbreak/ZombieSkill.java`, `ZombieSkillManager.java`
- `src/main/java/com/skadiproject/outbreak/VariantAbilities.java`
- `src/main/java/com/skadiproject/outbreak/ZombieBreakBlockGoal.java`, `ZombieBuildGoal.java`, `ZombieClimbGoal.java`, `ZombieCrowdGoal.java`, `ZombieJumpGoal.java`, `ZombieStorageGoal.java`
- `src/main/java/com/skadiproject/outbreak/PerformanceBudget.java`

## См. также

- [Зомби](About-Zombies) — виды для игроков
- [Производительность](Dev-System-Performance) — бюджеты
- [how-to-add-ai-skill](Dev-HowTo-AI-Skill)
