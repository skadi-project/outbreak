---
title: Система заражения
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java, src/main/java/com/skadiproject/outbreak/InfectionData.java, src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java, src/main/java/com/skadiproject/outbreak/AntidoteHandler.java, src/main/java/com/skadiproject/outbreak/InfectionImmunity.java, src/main/java/com/skadiproject/outbreak/ZombieVillagerCure.java, src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java]
updated: 2026-12-11
commit: 8c8e1a0
---

# Система заражения

Сквозное описание: источники → стадии → симптомы → лечение → превращение.

## Источники

| Источник | Шанс | Код |
|---|---|---|
| Удар `InfectedZombie` | линейно `infectionHitChanceWave1` (3%) → `Wave9` (20%); в Безумии `infectionHitChanceMadness` (30%) | `PlayerInfectionHandler.onLivingDamage` (`LivingDamageEvent.Pre`) |
| Сырое заражённое мясо | `infectedMeatInfectionChance` (50%) | `onEatInfectedMeat` (`LivingEntityUseItemEvent.Finish`) |
| Нижний мир | накопление `netherInfectionThresholdMinutes` реальных минут → стадия 1; счётчик убывает в Верхнем мире | тикер `PlayerInfectionHandler` |
| Смерть рядом с заражённым (виральная передача) | `viralChance` в радиусе `viralRadius` | `onLivingDeath` |
| `playerImmunity = true` | отключает заражение игроков | переключатель |

## Стадии

3 стадии (`InfectionData.MAX_STAGE = 3`). Длительность одной — `infectionStageSeconds` (по умолчанию 300 с), тикер `onServerTickPost` уменьшает `stageTicksLeft`; при нуле — стадия +1, сообщение игроку и `InfectionSyncPacket.send`.

## Дебаффы (от ударов, отдельный трек)

Шанс по волнам: `debuffHitChanceWave1` (5%) → `Wave9` (50%) → Безумие (60%). Пулы растут с волнами (`PlayerDebuffHandler`):

| Волны | Пул |
|---|---|
| 1+ | Слабость, Медлительность |
| середина | + Тошнота, Усталость |
| поздние | + Голод, Слепота |
| Безумие | + Иссушение |

Ограничение `maxDebuffs` (5); Слепота/Тошнота — длительность из конфига, остальное — до лечения. `DebuffEntry(effectId, amplifier, durationTicks)` хранится в `InfectionData`.

> **Заметка (1.4).** Дебаффы частей тела — **не** этот трек: `LimbEffectHandler` применяет их напрямую (`MobEffectInstance`/атрибут-модификаторы), ничего не пишет в `InfectionData` и не занимает `maxDebuffs`. Система частей описана отдельно: [Система частей тела](Dev-System-Limbs).

## Лечение

| Предмет | Эффект |
|---|---|
| Шприц с антидотом | шанс `cureChanceStage1/2/3` (100/75/50%); можно на другого игрока |
| Бинт | снимает один лёгкий дебафф + Иссушение; с 1.4 останавливает кровотечение торса (`LimbsMedicalEffects.bandageStopBleeding`) |
| Таблетки | снимают Тошноту, Голод, Слепоту |
| Аптечка | все дебаффы + `medkitHealAmount` (6.0 = 3 сердца); с 1.4 восстанавливает части тела (`LimbsMedicalEffects.medkitHealLimbs`) |
| Редкая сыворотка | гарантированная очистка любой стадии |

### Лечение мобов антидотом (1.3.1)

Вход — `MedicalItem.interactLivingEntity` → `AntidoteHandler.tryCureMob` (гейт `cure.infectedMobs`):

1. **Запуск** (`InfectedZombie.startCure` / `ZombieVillagerCure.start`): случайная длительность `cure.minSeconds..maxSeconds` (×20 в тиках), моб получает Силу и `setPersistenceRequired`, шприц расходуется. Повторный шприц по лечимому — без расхода.
2. **Таймер**: `InfectedZombie` тикает сам (`CureTicks` в NBT), зомби-житель — в `ZombieVillagerCure.onEntityTickPost` (`EntityTickEvent.Post`, attachment `outbreak:zombie_villager_cure`). Оба переживают перезапуск мира.
3. **Завершение** (`AntidoteHandler.cureInfectedZombie` / `cureZombieVillager`): создаётся моб оригинального типа (`MobOrigins.typeFor`), переносится позиция/здоровье (`cure.healthFraction`, кап максимумом моба), снаряжение выпадает (`dropCarriedItems`), **иммунитет выдаётся до `addFreshEntity`** (иначе `onEntityJoin` съедает вылеченного на волне ≥ 2), затем звук `ZOMBIE_VILLAGER_CURE` и частицы `HAPPY_VILLAGER`.
4. Отказ: боссы, зомби-двойники и неизвестные origin — предмет не расходуется.

Иммунитет (`InfectionImmunity`, attachment `outbreak:infection_immunity`) проверяется во всех путях заражения: `MobReplacementHandler.onEntityJoin` (спавн/загрузка), `ExistingMobReplacer` (старт волны), `MobReplacementHandler.forceInfect` (рейды). Снимается смертью (attachment живёт с сущностью) или `/outbreak immunity clear`.

## Превращение и смерть

После 3-й стадии игрок погибает (`onLivingDeath` — виртуальная передача заражения окружающим). Данные без `copyOnDeath`: возрождение — здоровым (PLAN.md раздел 6). С 1.4 `onLivingDeath` дополнительно сбрасывает части тела (`limb.resetOnDeath`, до ветки заражения) и снимает их модификаторы (`LimbEffectHandler.clearModifiers`).

## Шины и потоки

Всё на серверной шине; на клиент — только `infection_sync` (номер стадии), который двигает `InfectionSymptomsHandler` (сердцебиение, затемнение). `infectionDisplay`, `infectionDecay`, `maxInfection` — базовые ключи ранних этапов. Удары зомби с 1.4 обрабатываются в двух независимых подписках на урон: `LivingDamageEvent.Pre` (заражение, эта система) и `LivingDamageEvent.Post` (`LimbDamageHandler` — части тела, порядок не важен, слои не пересекаются).

## Исходники

- `src/main/java/com/skadiproject/outbreak/InfectionData.java`
- `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java`
- `src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java`
- `src/main/java/com/skadiproject/outbreak/AntidoteHandler.java`
- `src/main/java/com/skadiproject/outbreak/InfectionImmunity.java`
- `src/main/java/com/skadiproject/outbreak/ZombieVillagerCure.java`
- `src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java`

## См. также

- [Пакет infection](Dev-Package-Infection) — для игроков
- [Система частей тела](Dev-System-Limbs) — параллельный слой урона 1.4
- [Лечение](Player-Healing-Guide)
