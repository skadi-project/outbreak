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
| `checks/var-1/antidote_syringe.png` | `src/main/resources/assets/outbreak/textures/item/antidote_syringe.png` | 16×16 | `f0255bba4c2800e51e023a430ee9cffe6a938f3f7632981da1940b174ede3abe` | `f0255bba4c2800e51e023a430ee9cffe6a938f3f7632981da1940b174ede3abe` | нет (совпадает с прежней) | S35.1 | 2026-12-08 |
| `checks/var-1/antiseptic.png` | `src/main/resources/assets/outbreak/textures/item/antiseptic.png` | 16×16 | `3fb0cd70c224a9a81c788d870a684a86f045929e5fa1d84f3aecf1b830ee53a6` | `3fb0cd70c224a9a81c788d870a684a86f045929e5fa1d84f3aecf1b830ee53a6` | нет (совпадает с прежней) | S35.1 | 2026-12-08 |
| `checks/var-1/bandage.png` | `src/main/resources/assets/outbreak/textures/item/bandage.png` | 16×16 | `b6cda059e0a07ac329148b37095aa41ea9609caf21382b09702e385dc311cf98` | `b6cda059e0a07ac329148b37095aa41ea9609caf21382b09702e385dc311cf98` | нет (совпадает с прежней) | S35.1 | 2026-12-08 |
| `checks/var-1/empty_syringe.png` | `src/main/resources/assets/outbreak/textures/item/empty_syringe.png` | 16×16 | `ed70eacd374f1610795e01a40663fb7fa6b1d3141ccb6f40233d5d66ec59d71c` | `ed70eacd374f1610795e01a40663fb7fa6b1d3141ccb6f40233d5d66ec59d71c` | нет (совпадает с прежней) | S35.1 | 2026-12-08 |
| `checks/var-1/medkit.png` | `src/main/resources/assets/outbreak/textures/item/medkit.png` | 16×16 | `58c45347a50193c4fc41cc38770c2482299ad2c6e9d6383aea1b165dafebd797` | `58c45347a50193c4fc41cc38770c2482299ad2c6e9d6383aea1b165dafebd797` | нет (совпадает с прежней) | S35.1 | 2026-12-08 |
| `checks/var-1/pills.png` | `src/main/resources/assets/outbreak/textures/item/pills.png` | 16×16 | `ecd47c355cf2b43db837ffe53841b11a0c11e251115db53c0ad17dcc75ffeeb3` | `ecd47c355cf2b43db837ffe53841b11a0c11e251115db53c0ad17dcc75ffeeb3` | нет (совпадает с прежней) | S35.1 | 2026-12-08 |
| `checks/var-1/boss_serum.png` | `src/main/resources/assets/outbreak/textures/item/boss_serum.png` | 16×16 | `b19c7e76e9c54607630cb99d64f5b1974f7a6a0ba909a9133694375a48ef2d1a` | `b19c7e76e9c54607630cb99d64f5b1974f7a6a0ba909a9133694375a48ef2d1a` | нет (совпадает с прежней) | S35.2 | 2026-12-08 |
| `checks/var-1/infected_meat.png` | `src/main/resources/assets/outbreak/textures/item/infected_meat.png` | 16×16 | `2f49ce957193a856e350e0618c0e7c8c1b161358301d4389130965c43a0d1597` | `2f49ce957193a856e350e0618c0e7c8c1b161358301d4389130965c43a0d1597` | нет (совпадает с прежней) | S35.2 | 2026-12-08 |
| — | — | — | — | — | без изменений: файла для supply_crate в checks/var-1 нет (утверждено S34.3), модель блока и предмета проверены verify, blockstates не менялись | S35.3 | 2026-12-08 |
| — | — | — | — | — | без изменений: прочих целей в утверждённом сопоставлении нет (все 10 файлов распределены в S35.1–S35.4); иконка вкладки — antidote_syringe, использует текстуру, обновлённую в S35.1; целей со статусом «ожидает» в MAPPING.md нет | S35.5 | 2026-12-08 |
| `checks/var-1/egg_base.png` | `src/main/resources/assets/outbreak/textures/item/egg_base.png` | 16×16 | `8ab2568429f95609a61b765414a40ec72fc6b2d1ca7eb6850e9979fdd973b530` | `8ab2568429f95609a61b765414a40ec72fc6b2d1ca7eb6850e9979fdd973b530` | нет | S35.4 | 2026-12-08 |
| `checks/var-1/egg_spots.png` | `src/main/resources/assets/outbreak/textures/item/egg_spots.png` | 16×16 | `b71f4d666fab9e6c6b52221bdf0127293ecc44df8a14003a26b8973982138f83` | `b71f4d666fab9e6c6b52221bdf0127293ecc44df8a14003a26b8973982138f83` | нет | S35.4 | 2026-12-08 |
