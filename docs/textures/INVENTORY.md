# INVENTORY.md: инвентаризация `checks/var-1` и целей замены (релиз 1.3.0)

Сгенерировано командой `python3 scripts/texture_swap.py inventory`. Источник: `checks/var-1` (только чтение), ресурсы и код мода. Правила сопоставления: `PLAN.md` раздел 3.3. Файл перегенерируется командой `inventory`, вручную не правится.

## 1. Файлы папки `checks/var-1`

| Файл | Формат | Размер, px | Режим | Прозрачность | Полупрозрачные пиксели | Байт | sha256 | Кадры | Замечания |
| ----- | ------ | ---------- | ----- | ------------ | ---------------------- | ---- | ------ | ----- | --------- |
| antidote_syringe.png | PNG | 16×16 | RGBA | есть | нет | 255 | `f0255bba4c2800e5…` | — | — |
| antiseptic.png | PNG | 16×16 | RGBA | есть | нет | 296 | `3fb0cd70c224a9a8…` | — | — |
| bandage.png | PNG | 16×16 | RGBA | есть | нет | 320 | `b6cda059e0a07ac3…` | — | — |
| boss_serum.png | PNG | 16×16 | RGBA | есть | нет | 254 | `b19c7e76e9c54607…` | — | — |
| egg_base.png | PNG | 16×16 | RGBA | есть | нет | 247 | `8ab2568429f95609…` | — | — |
| egg_spots.png | PNG | 16×16 | RGBA | есть | нет | 153 | `b71f4d666fab9e6c…` | — | — |
| empty_syringe.png | PNG | 16×16 | RGBA | есть | нет | 255 | `ed70eacd374f1610…` | — | — |
| infected_meat.png | PNG | 16×16 | RGBA | есть | нет | 344 | `2f49ce957193a856…` | — | — |
| medkit.png | PNG | 16×16 | RGBA | есть | нет | 282 | `58c45347a50193c4…` | — | — |
| pills.png | PNG | 16×16 | RGBA | есть | нет | 230 | `ecd47c355cf2b43d…` | — | — |

## 2. Цели замены в моде

Цели — слои моделей предметов и текстуры блоков из `assets/outbreak`. Иконка вкладки Креатива — предмет-шприц с антидотом (`Outbreak.java`, `.icon`).

| Цель (слот) | Предмет/блок | Текущая текстура | Модель | Текущий размер | Файл в папке |
| ----------- | ------------ | ---------------- | ------ | -------------- | ------------ |
| `outbreak:item/antidote_syringe` (layer0) | antidote_syringe | `outbreak:item/antidote_syringe` | `src/main/resources/assets/outbreak/models/item/antidote_syringe.json` | 16×16 | точное совпадение |
| `outbreak:item/antiseptic` (layer0) | antiseptic | `outbreak:item/antiseptic` | `src/main/resources/assets/outbreak/models/item/antiseptic.json` | 16×16 | точное совпадение |
| `outbreak:item/bandage` (layer0) | bandage | `outbreak:item/bandage` | `src/main/resources/assets/outbreak/models/item/bandage.json` | 16×16 | точное совпадение |
| `outbreak:item/boss_serum` (layer0) | boss_serum | `outbreak:item/boss_serum` | `src/main/resources/assets/outbreak/models/item/boss_serum.json` | 16×16 | точное совпадение |
| `outbreak:item/empty_syringe` (layer0) | empty_syringe | `outbreak:item/empty_syringe` | `src/main/resources/assets/outbreak/models/item/empty_syringe.json` | 16×16 | точное совпадение |
| `outbreak:item/infected_meat` (layer0) | infected_meat | `outbreak:item/infected_meat` | `src/main/resources/assets/outbreak/models/item/infected_meat.json` | 16×16 | точное совпадение |
| `outbreak:item/egg_base` (layer0) | infected_zombie_egg | `outbreak:item/egg_base` | `src/main/resources/assets/outbreak/models/item/infected_zombie_egg.json` | 16×16 | псевдоним |
| `outbreak:item/egg_spots` (layer1) | infected_zombie_egg | `outbreak:item/egg_spots` | `src/main/resources/assets/outbreak/models/item/infected_zombie_egg.json` | 16×16 | псевдоним |
| `outbreak:item/medkit` (layer0) | medkit | `outbreak:item/medkit` | `src/main/resources/assets/outbreak/models/item/medkit.json` | 16×16 | точное совпадение |
| `outbreak:item/pills` (layer0) | pills | `outbreak:item/pills` | `src/main/resources/assets/outbreak/models/item/pills.json` | 16×16 | точное совпадение |
| `minecraft:block/barrel_side` (all) | supply_crate | `minecraft:block/barrel_side` | `src/main/resources/assets/outbreak/models/block/supply_crate.json` | 16×16 (ваниль) | нет файла |

## 3. Предложенное сопоставление

Правила: точное совпадение — имя файла совпадает с идентификатором предмета; псевдоним — имя совпадает с текущим файлом текстуры слоя (яйца призыва). Окончательное сопоставление подтверждает человек (S34.3).

| Файл | → Цель | Уверенность | Примечание |
| ---- | ------ | ----------- | ---------- |
| antidote_syringe.png | `outbreak:item/antidote_syringe` (antidote_syringe, layer0) | точное совпадение | файл и цель совпадают по имени |
| antiseptic.png | `outbreak:item/antiseptic` (antiseptic, layer0) | точное совпадение | файл и цель совпадают по имени |
| bandage.png | `outbreak:item/bandage` (bandage, layer0) | точное совпадение | файл и цель совпадают по имени |
| boss_serum.png | `outbreak:item/boss_serum` (boss_serum, layer0) | точное совпадение | файл и цель совпадают по имени |
| empty_syringe.png | `outbreak:item/empty_syringe` (empty_syringe, layer0) | точное совпадение | файл и цель совпадают по имени |
| infected_meat.png | `outbreak:item/infected_meat` (infected_meat, layer0) | точное совпадение | файл и цель совпадают по имени |
| egg_base.png | `outbreak:item/egg_base` (infected_zombie_egg, layer0) | псевдоним (имя текущей текстуры слоя) | файл и цель совпадают по имени |
| egg_spots.png | `outbreak:item/egg_spots` (infected_zombie_egg, layer1) | псевдоним (имя текущей текстуры слоя) | файл и цель совпадают по имени |
| medkit.png | `outbreak:item/medkit` (medkit, layer0) | точное совпадение | файл и цель совпадают по имени |
| pills.png | `outbreak:item/pills` (pills, layer0) | точное совпадение | файл и цель совпадают по имени |
| — | `minecraft:block/barrel_side` (supply_crate, all) | нет файла | цель сохраняет прежнюю текстуру (допущение 10.2.5) |

## Итоги

| Метрика | Значение |
| ------- | -------- |
| Файлов в папке | 10 |
| Из них PNG | 10 |
| Целей замены в моде | 11 |
| Сопоставлено файлов | 10 |
| Точное совпадение | 8 |
| Псевдоним | 2 |
| Неоднозначно | 0 |
| Целей без файла | 1 |
| Лишних файлов | 0 |
| Иконка вкладки | antidote_syringe (предмет; иконка переезжает вместе с текстурой) |
