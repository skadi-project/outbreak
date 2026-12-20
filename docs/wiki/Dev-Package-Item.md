---
title: Пакет item
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/MedicalItem.java, src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java, src/main/java/com/skadiproject/outbreak/AntisepticItem.java, src/main/java/com/skadiproject/outbreak/MedicalInterruptHandler.java, src/main/java/com/skadiproject/outbreak/MedicalLootModifier.java, src/main/java/com/skadiproject/outbreak/NetherLootModifier.java, src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java, src/main/java/com/skadiproject/outbreak/Outbreak.java]
updated: 2026-12-20
commit: 6e5d211
---

# Пакет item

Предметы лечения, эффекты применения, прерывание и модификаторы лута.

## Назначение

9 предметов (`infected_meat`, `bandage`, `pills`, `medkit`, `empty_syringe`, `antidote_syringe`, `antiseptic`, `boss_serum`, `splint`) и их поведение.

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `MedicalItem` | Базовый предмет: `UseKind` (BANDAGE, PILLS, MEDKIT, SYRINGE, SERUM, SPLINT — 1.4), описание в тултипе | `appendHoverText`, `use`, `interactLivingEntity` |
| `MedicalItemEffects` | Чистая логика эффектов | `applyBandage`, `applyPills`, `applyMedkit`; record `Result(debuffsRemoved, witherRemoved, healed)` |
| `LimbsMedicalEffects` | Эффекты на части тела | `applySplint`, `bandageStopBleeding`, `medkitHealLimbs` (в классе корневого пакета, см. [систему частей](Dev-System-Limbs)) |
| `AntisepticItem` | 4 применения (durability вместо стака, `setNoRepair`) | крафт очистки возвращает себя с прочностью −1 |
| `MedicalInterruptHandler` | Прерывание при уроне (`interruptUseOnDamage`) и движении (`interruptUseOnMovement`) | `onLivingIncomingDamage`, `onPlayerTickPost` |
| `MedicalLootModifier` | Вставка `outbreak:chests/medical_loot` в сундуки структур | `CODEC` |
| `NetherLootModifier` | Стержни ифрита в крепостях Нижнего мира | `CODEC` |

## Как это работает

Применение — `Item.getUseAnimation`/`getUseDuration` с длительностью из конфига (`useTime*Seconds`). По завершении вызывается `MedicalItemEffects.apply*`:

- Бинт: снимает один лёгкий дебафф и Иссушение; с 1.4 останавливает кровотечение (`LimbsMedicalEffects.bandageStopBleeding`).
- Таблетки: снимают Тошноту, Голод, Слепоту (`PILLS_SET`).
- Аптечка: снимает все дебаффы и лечит `medkitHealAmount` полусердец; с 1.4 восстанавливает все части на `limb.medkitHeal` максимума.
- Антидот: шанс по стадии (`cureChanceStage1/2/3`), можно применить к другому игроку.
- Сыворотка (SERUM): гарантированное лечение любой стадии.
- Шина (SPLINT, 1.4): первая сломанная рука/нога до `limb.splintRestore`; расход только если перелом есть (проверка в `MedicalItem.use`/`interactLivingEntity`, сообщение `outbreak.limb.splint_not_needed`).

Прерывание: `MedicalInterruptHandler` слушает `LivingIncomingDamageEvent` (если `interruptUseOnDamage`) и `PlayerTickEvent.Post` (горизонтальное движение при `interruptUseOnMovement`, по умолчанию `false`) — работает и для шины автоматически.

## Вкладка Креатива

Все предметы группы лежат только во вкладке «Outbreak». Классификация по коду (`CreativeTabContent.groupOf`): `MedicalItem` → «Лечение», а `UseKind.SERUM` → «Трофеи»; еда (`infected_meat`) → «Еда и материалы». Антисептик попадает во вкладку стеком с полной прочностью (`getDefaultInstance`). См. [Креатив и вкладка мода](About-Creative-Tab).

## Данные

Рецепты — `data/outbreak/recipe/*.json` (9 шт., 1.4 — `splint.json`: кожа/палка/кожа столбцом); лут-модификаторы — `data/outbreak/loot_modifiers/` + `data/neoforge/loot_modifiers/global_loot_modifiers.json`. Шина в луте: `medical_loot` вес 12 (сумма весов 125).

## Конфиг

`useTimeBandageSeconds`, `useTimePillsSeconds`, `useTimeMedkitSeconds`, `useTimeAntidoteSeconds`, `interruptUseOnDamage`, `interruptUseOnMovement`, `medkitHealAmount`, `chestMedicalLootChance`, `netherBlazeRodCount`, секция `[limb]` (`limb.splintRestore`, `limb.splintUseSeconds`, `limb.medkitHeal` и др.).

## Как расширять

[how-to-add-item-and-recipe](Dev-HowTo-Item-And-Recipe).

## Подводные камни

- `MedicalItemEffects` — статическая логика без обращения к предметам; новое `UseKind` требует ветки и там, и в предмете.
- `LimbsMedicalEffects.applySplint` вызывает `LimbEffectHandler.recalc` и отправку пакета сразу — без тика, иначе HUD и замедление висели бы до следующего пересчёта.
- Новый лут-модификатор нужно и зарегистрировать (сериализатор), и добавить в `global_loot_modifiers.json`.

## Тесты

`InfectionDataGameTest` (эффекты антидота), `SupplyDropGameTest`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/MedicalItem.java`
- `src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java`
- `src/main/java/com/skadiproject/outbreak/AntisepticItem.java`
- `src/main/java/com/skadiproject/outbreak/MedicalInterruptHandler.java`
- `src/main/java/com/skadiproject/outbreak/MedicalLootModifier.java`
- `src/main/java/com/skadiproject/outbreak/NetherLootModifier.java`
