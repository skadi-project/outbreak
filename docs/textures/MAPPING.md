# MAPPING.md: сопоставление файлов текстур и целей замены (релиз 1.3.0)

Сгенерировано командой `python3 scripts/texture_swap.py sheet` (S34.3).
Статус: **утверждено (S34.3, 2026-12-08) человеком** (S34.3). После подтверждения
статусы меняются на «утверждено», при замене сюда дописываются хэши
назначения и правки моделей (формат — TEXTURE_SPEC.md, раздел 7).

Картинки сравнения (слева старая, справа новая, увеличение 8x):
`docs/textures/preview/compare/<предмет>_<слот>.png`

| № | Цель | Предмет | Слот | Файл из `checks/var-1` | Уверенность | Сравнение | Статус |
| - | ---- | ------- | ---- | ---------------------- | ----------- | --------- | ------ |
| 1 | `outbreak:item/antidote_syringe` | antidote_syringe | layer0 | antidote_syringe.png | точное совпадение | [сравнение](preview/compare/antidote_syringe_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 2 | `outbreak:item/antiseptic` | antiseptic | layer0 | antiseptic.png | точное совпадение | [сравнение](preview/compare/antiseptic_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 3 | `outbreak:item/bandage` | bandage | layer0 | bandage.png | точное совпадение | [сравнение](preview/compare/bandage_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 4 | `outbreak:item/boss_serum` | boss_serum | layer0 | boss_serum.png | точное совпадение | [сравнение](preview/compare/boss_serum_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 5 | `outbreak:item/empty_syringe` | empty_syringe | layer0 | empty_syringe.png | точное совпадение | [сравнение](preview/compare/empty_syringe_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 6 | `outbreak:item/infected_meat` | infected_meat | layer0 | infected_meat.png | точное совпадение | [сравнение](preview/compare/infected_meat_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 7 | `outbreak:item/egg_base` | infected_zombie_egg | layer0 | egg_base.png | псевдоним (имя текущей текстуры слоя) | [сравнение](preview/compare/infected_zombie_egg_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 8 | `outbreak:item/egg_spots` | infected_zombie_egg | layer1 | egg_spots.png | псевдоним (имя текущей текстуры слоя) | [сравнение](preview/compare/infected_zombie_egg_layer1.png) | утверждено (S34.3, 2026-12-08) |
| 9 | `outbreak:item/medkit` | medkit | layer0 | medkit.png | точное совпадение | [сравнение](preview/compare/medkit_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 10 | `outbreak:item/pills` | pills | layer0 | pills.png | точное совпадение | [сравнение](preview/compare/pills_layer0.png) | утверждено (S34.3, 2026-12-08) |
| 11 | `minecraft:block/barrel_side` | supply_crate | all | — | нет файла | — | утверждено (S34.3, 2026-12-08) |

## План замены

| Цель | Слой | Правки модели | Группа (задача) |
| ---- | ---- | -------------- | --------------- |
| `outbreak:item/antidote_syringe` | layer0 | нет | S35.1 Лекарства |
| `outbreak:item/antiseptic` | layer0 | нет | S35.1 Лекарства |
| `outbreak:item/bandage` | layer0 | нет | S35.1 Лекарства |
| `outbreak:item/boss_serum` | layer0 | нет | S35.2 Мясо и сыворотка |
| `outbreak:item/empty_syringe` | layer0 | нет | S35.1 Лекарства |
| `outbreak:item/infected_meat` | layer0 | нет | S35.2 Мясо и сыворотка |
| `outbreak:item/egg_base` | layer0 | нет: файл копируется под именем текущей текстуры слоя | S35.4 Яйца призыва |
| `outbreak:item/egg_spots` | layer1 | нет: файл копируется под именем текущей текстуры слоя | S35.4 Яйца призыва |
| `outbreak:item/medkit` | layer0 | нет | S35.1 Лекарства |
| `outbreak:item/pills` | layer0 | нет | S35.1 Лекарства |
| `minecraft:block/barrel_side` | all | без изменений (файла нет) | S35.3 Ящик с припасами |

Иконка вкладки: `antidote_syringe` — обновляется вместе с текстурой предмета, отдельной замены нет.

## Журнал замены (заполняется на S35)

| Источник | Назначение | Размер | sha256 источника | sha256 назначения | Правки модели | Задача | Дата |
| -------- | ---------- | ------ | ---------------- | ----------------- | ------------- | ------ | ------ |
| | | | | | | | |
