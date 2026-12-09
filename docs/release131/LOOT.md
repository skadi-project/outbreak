# LOOT.md: лут данжей релиза 1.3.1

Обновлено: S41.2/S41.3. Требования: `PLAN.md` 1.3.1 раздел 5; спецификация: `SPEC.md` 5.

## 1. Под-таблица `outbreak:chests/medical_loot`

Вставляется глобальным модификатором лута в сундуки покрытых структур с общим шансом `chestMedicalLootChance` (40 % по умолчанию, существующий ключ). Сумма весов: 100 → **113** (частоты существующих предметов **не выросли** — их абсолютные веса не менялись, S41.2).

| Запись | Вес | Частота (вес/113) | Число |
| --- | :---: | :---: | --- |
| `outbreak:infected_meat` | **12** | 10,6 % | 1–2 |
| `outbreak:bandage` | 30 | 26,5 % | 1–2 |
| `outbreak:pills` | 30 | 26,5 % | 1–4 |
| `outbreak:antiseptic` | 20 | 17,7 % | 1 |
| `outbreak:empty_syringe` | 10 | 8,8 % | 1–2 |
| `outbreak:antidote_syringe` | 8 | 7,1 % | 1 |
| `outbreak:medkit` | 2 | 1,8 % | 1 |
| `outbreak:boss_serum` | **1** | 0,9 % | 1 |

- Веса `infected_meat` и `boss_serum` статичны в JSON; ключи конфига `loot.infectedMeatWeight` (12) и `loot.bossSerumWeight` (1) — эталонные значения, сверяются тестом S41.4 (рассинхрон = ошибка).
- **Редкая сыворотка** (вес 1 из 113): при шансе сундука 40 % итоговая частота ≈ 1 сыворотка на ~280 вскрытий сундуков данжей — редкая, но достижимая без фермы боссов (ответ на вопрос `PLAN.md` 10.3.1).
- В лут НЕ добавляются: яйца призыва (запрещены тестом `eggsAbsentFromSurvivalSources`), ящик с припасами (награда события).

## 2. Покрытие сундуков (17 модификаторов после 1.3.1)

Фактические списки таблиц — из JSON модификаторов (сверяет тест S41.4; всего покрыто 45 таблиц).

| Модификатор (`data/outbreak/loot_modifiers/`) | Целевые таблицы (`minecraft:chests/…`) |
| --- | --- |
| medical_village | 16 домов/профессий деревни (villages/village_*) |
| medical_dungeon | simple_dungeon |
| medical_mineshaft | abandoned_mineshaft |
| medical_desert_pyramid | desert_pyramid |
| medical_jungle_temple | jungle_temple |
| medical_igloo | igloo_chest |
| medical_strongholds | stronghold_corridor, stronghold_library, stronghold_crossing |
| medical_shipwrecks | shipwreck_map, shipwreck_supply, shipwreck_treasure |
| medical_ruined_portal | ruined_portal |
| medical_pillager_outpost | pillager_outpost |
| medical_ancient_city | ancient_city, ancient_city_ice_box |
| medical_buried_treasure | buried_treasure |
| medical_woodland_mansion | woodland_mansion |
| medical_trial_chambers | trial_chambers: corridor, entrance, intersection, intersection_barrel, supply |
| **medical_underwater_ruins** (новый, 1.3.1) | **underwater_ruin_big, underwater_ruin_small** |
| **medical_bastion** (новый, 1.3.1) | **bastion_treasure, bastion_other, bastion_bridge, bastion_hoglin_stable** |
| nether_blaze_rods | (вне объёма 1.3.1: стержни ифрита в крепостях Нижнего мира, без изменений) |

Формат модификатора — по образцу `medical_shipwrecks.json` (условие `minecraft:any_of` из `neoforge:loot_table_id`); оба новых модификатора регистрируются в `data/neoforge/loot_modifiers/global_loot_modifiers.json`.

## 3. Проверки (S41.4)

- Под-таблица не пуста, содержит `infected_meat` и `boss_serum`, все записи — предметы мода; существующие записи (бинт, таблетки, антисептик, шприц, аптечка) не пропали.
- Вес JSON == эталонному ключу конфига для meat/serum.
- Каждая таблица из раздела 2 покрыта условием ровно одного модификатора (нет дублей).
- `eggsAbsentFromSurvivalSources` остаётся зелёным (правило 15).
