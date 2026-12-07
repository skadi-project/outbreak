---
title: Пакет mob
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java, src/main/java/com/skadiproject/outbreak/ZombieVariant.java, src/main/java/com/skadiproject/outbreak/ZombieVariants.java, src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java, src/main/java/com/skadiproject/outbreak/MobOrigins.java, src/main/java/com/skadiproject/outbreak/ZombieDimensions.java, src/main/java/com/skadiproject/outbreak/AbilityState.java]
updated: 2026-12-07
commit: 93098e4
---

# Пакет mob

Сущность заражённого зомби, data-driven виды и замена мобов.

## Назначение

Одна сущность `outbreak:infected_zombie` обслуживает все виды: вид — это данные (JSON) + текстура + способности, а не отдельный класс сущности.

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `entity/InfectedZombie` | Сущность (атрибуты как у ванильного зомби), выбор целей, цели из группы ИИ | цели добавляются в `registerGoals` |
| `ZombieVariant` | record: id, wave, maxHealth, speed, attackDamage, weight, texture; `CODEC` для JSON | `location()`, `textureLocation()` |
| `ZombieVariants` | Реестр видов из `data/outbreak/zombie_variants/`, reload-листенер | `all()`, `BASE_ID`, `register(AddReloadListenerEvent)` |
| `ExistingMobReplacer` | При старте волны заменяет уже существующих враждебных мобов | `onWaveStart` |
| `MobOrigins` | Кто был исходным мобом (зомби, житель, животное, эндермен) | — |
| `ZombieDimensions` | Габариты и высота глаз по виду (`getDefaultDimensions`); лимиты не-босса 0,9×1,95 | `dimensionsFor` |
| `AbilityState` | enum состояния умения (SPIT/SCREAM/BREAK/BUILD/CLIMB) для поз рендера | — |

## Как это работает

```mermaid
flowchart LR
    J[data/outbreak/zombie_variants/*.json] --> R[ZombieVariants реестр]
    R --> S[Спавн: вес вида, фильтр по волне]
    S --> Z[InfectedZombie]
    Z -- textureLocation --> T[InfectedZombieRenderer: текстура вида]
    Z -- ZombieSkillManager --> G[Цели ИИ по волнам]
```

Атрибуты сущности регистрируются в `EntityAttributeCreationEvent` (`Zombie.createAttributes()`); JSON-описание вида переопределяет здоровье/скорость/урон при спавне. `weight = 0` исключает вид из естественного спавна (так помечены боссы). Габариты и высота глаз берутся из `ZombieDimensions` по id вида: у всех, кроме боссов, ширина ≤ 0,9 и высота ≤ 1,95, поэтому зомби проходит дверь 1×2 и умения прыжка/ломки работают без изменений.

## Спавн яйцом призыва (1.2)

`InfectedZombieEggItem.spawnZombie` создаёт `InfectedZombie` той же логикой, что `/outbreak summon` и замена мобов: носителю ставится origin-код из `MobOrigins` (`setOrigin`), виду — `setVariantId` + `applyVariant`. Тип спавна `SPAWN_EGG`: лимит зомби не применяется; состояние волны не меняется. См. [Креатив и вкладка мода](About-Creative-Tab).

## События

Участвует в `EntityJoinLevelEvent` (замена при спавне — `MobReplacementHandler`), `AddReloadListenerEvent` (реестр видов).

## Данные

Виды — в мире не хранятся: каждый тик-спавн читает реестр. Синхронизация текстуры — по ID вида.

## Конфиг

Множители поверх JSON: `variantHealthScale`, `variantSpeedScale`, `variantDamageScale`, `variantWeightScale`; параметры способностей видов (`bruteKnockback*`, `bomberExplosionPower` и др.).

## Как расширять

[how-to-add-zombie-variant](Dev-HowTo-Zombie-Variant) — новый вид одним JSON-файлом.

## Подводные камни

- Вид с `wave` выше текущей волны не попадает в пул спавна.
- Поля JSON опциональны; незаданные наследуют ванильного зомби (20 HP, 0.23 скорости).
- `weight: 0` не «отключает» вид — его всё ещё можно призвать `/outbreak summon` и яйцом призыва.
- `InfectedZombie.getVariantId()` возвращает `"base"` по умолчанию (`ZombieVariants.BASE_ID`), а не null — сравнивайте с `BASE_ID` (в том числе для носителей).

## Тесты

`MobReplacementGameTest` (замена мобов, 602 строки), `SoundEventsGameTest`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java`: сущность
- `src/main/java/com/skadiproject/outbreak/ZombieVariant.java`: record и кодек
- `src/main/java/com/skadiproject/outbreak/ZombieVariants.java`: реестр
- `src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java`: замена на волне
- `src/main/java/com/skadiproject/outbreak/MobOrigins.java`: происхождение
- `src/main/java/com/skadiproject/outbreak/ZombieDimensions.java`: габариты по виду
- `src/main/java/com/skadiproject/outbreak/AbilityState.java`: состояние умения для поз
