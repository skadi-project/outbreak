---
title: ИИ зомби
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/ZombieSkillManager.java, src/main/java/com/skadiproject/outbreak/ZombieSkill.java, src/main/java/com/skadiproject/outbreak/VariantAbilities.java, src/main/java/com/skadiproject/outbreak/ZombieBreakBlockGoal.java, src/main/java/com/skadiproject/outbreak/Config.java]
updated: 2026-12-05
commit: 4521d12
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

Уровни по прочности: L1 ≤ `breakLevel1MaxHardness` (1.0), L2 (с волны `skillBuildWave`) ≤ 2.5, L3 (с `skillClimbWave`) ≤ 5.0, L4 (с `breakLevel4Wave`) — всё кроме `protectedBlocks`. Скорость: `breakSpeedMultiplier`, Диггер ×3 быстрее. `breakStuckDelayTicks` (20) — зомби ломает только если толкается в блок достаточно долго (не ломает «шажки» и не ломает вместо атаки). Лимит `maxBreakingZombiesPerPlayer` (8) в радиусе 128 блоков.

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
| Брут (brute) | Отбрасывание игрока | `bruteKnockbackStrength` (1.2), `bruteKnockbackUp` (0.5) |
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

- [01-about/zombies.md](../../01-about/zombies.md) — виды для игроков
- [performance.md](performance.md) — бюджеты
- [how-to-add-ai-skill](../extending/how-to-add-ai-skill.md)
