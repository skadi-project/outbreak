---
title: Пакет item
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/MedicalItem.java, src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java, src/main/java/com/skadiproject/outbreak/AntisepticItem.java, src/main/java/com/skadiproject/outbreak/MedicalInterruptHandler.java, src/main/java/com/skadiproject/outbreak/MedicalLootModifier.java, src/main/java/com/skadiproject/outbreak/NetherLootModifier.java]
updated: 2026-12-07
commit: 1c27e67
---

# Пакет item

Предметы лечения, эффекты применения, прерывание и модификаторы лута.

## Назначение

8 предметов (`infected_meat`, `bandage`, `pills`, `medkit`, `empty_syringe`, `antidote_syringe`, `antiseptic`, `boss_serum`) и их поведение.

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `MedicalItem` | Базовый предмет: `UseKind` (BANDAGE, PILLS, MEDKIT, SYRINGE, SERUM), описание в тултипе | `appendHoverText` |
| `MedicalItemEffects` | Чистая логика эффектов | `applyBandage`, `applyPills`, `applyMedkit`; record `Result(debuffsRemoved, witherRemoved, healed)` |
| `AntisepticItem` | 4 применения (durability вместо стака, `setNoRepair`) | крафт очистки возвращает себя с прочностью −1 |
| `MedicalInterruptHandler` | Прерывание при уроне/движении | `onLivingIncomingDamage` |
| `MedicalLootModifier` | Вставка `outbreak:chests/medical_loot` в сундуки структур | `CODEC` |
| `NetherLootModifier` | Стержни ифрита в крепостях Нижнего мира | `CODEC` |

## Как это работает

Применение — `Item.getUseAnimation`/`getUseDuration` с длительностью из конфига (`useTime*Seconds`). По завершении вызывается `MedicalItemEffects.apply*`:

- Бинт: снимает один лёгкий дебафф и Иссушение.
- Таблетки: снимают Тошноту, Голод, Слепоту (`PILLS_SET`).
- Аптечка: снимает все дебаффы и лечит `medkitHealAmount` полусердец.
- Антидот: шанс по стадии (`cureChanceStage1/2/3`), можно применить к другому игроку.
- Сыворотка (SERUM): гарантированное лечение любой стадии.

Прерывание: `MedicalInterruptHandler` слушает `LivingIncomingDamageEvent` (если `interruptUseOnDamage`).

## Вкладка Креатива (1.2)

Все предметы группы лежат только во вкладке «Outbreak». Классификация по коду (`CreativeTabContent.groupOf`): `MedicalItem` → «Лечение», а `UseKind.SERUM` → «Трофеи»; еда (`infected_meat`) → «Еда и материалы». Антисептик попадает во вкладку стеком с полной прочностью (`getDefaultInstance`). См. [Креатив и вкладка мода](About-Creative-Tab).

## Данные

Рецепты — `data/outbreak/recipe/*.json` (7 шт.); лут-модификаторы — `data/outbreak/loot_modifiers/` + `data/neoforge/loot_modifiers/global_loot_modifiers.json`.

## Конфиг

`useTimeBandageSeconds`, `useTimePillsSeconds`, `useTimeMedkitSeconds`, `useTimeAntidoteSeconds`, `interruptUseOnDamage`, `interruptUseOnMovement`, `medkitHealAmount`, `chestMedicalLootChance`, `netherBlazeRodCount`.

## Как расширять

[how-to-add-item-and-recipe](Dev-HowTo-Item-And-Recipe).

## Подводные камни

- `MedicalItemEffects` — статическая логика без обращения к предметам; новое `UseKind` требует ветки и там, и в предмете.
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
