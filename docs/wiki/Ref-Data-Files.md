---
title: Файлы данных
audience: developer
status: draft
source: [src/main/resources]
updated: 2026-12-20
commit: d12bc7c
---

# Файлы данных

Собрано из содержимого `src/main/resources`. Формат — стандартные датапак/ресурспак Minecraft 1.21.1.

## Данные (`data/outbreak/`)

| Путь | Назначение | Формат |
|---|---|---|
| `zombie_variants/*.json` | 19 видов зомби (14 обычных + 5 боссов). Загружаются reload-листенером `ZombieVariants` | Кодек `ZombieVariant`: `wave` (обяз.), `maxHealth`, `speed`, `attackDamage`, `weight`, `texture` (опц.) |
| `recipe/bandage.json` | Бинт: 2×бумага + нить → 2 шт. | `crafting_shapeless` |
| `recipe/pills.json` | Таблетки: 2×сахар + костная мука + тыквенные семечки → 4 шт. | `crafting_shapeless` |
| `recipe/medkit.json` | Аптечка: 3×бинт + бутылка мёда + железный слиток + красный краситель | `crafting_shapeless` |
| `recipe/empty_syringe.json` | Пустой шприц: железный самородок, стекло, палка (колонка) | `crafting_shaped` |
| `recipe/antidote_syringe.json` | Антидот: пустой шприц + золотое яблоко + ферментированный паучий глаз | `crafting_shapeless` |
| `recipe/antiseptic.json` | Антисептик: бутылка + сахар + уголь | `crafting_shapeless` |
| `recipe/infected_meat_clean.json` | Очистка: заражённое мясо + антисептик → говядина (антисептик теряет прочность) | `crafting_shapeless` |
| `recipe/leather_from_rotten_flesh.json` | Кожа: 4 гнилая плоть + 1 антисептик → 4 кожи (shapeless, 5 ингредиентов; 3 плоти — нет результата; 8 плоти одним крафтом не сходятся — 2 антисептика на два крафта, с одним остаётся 4 плоти; антисептик возвращается с прочностью −1) | `crafting_shapeless` |
| `recipe/splint.json` | Шина: кожа, палка, кожа столбцом → 1 шт. | `crafting_shaped` (1×3, шаблон `L/S/L`) |
| `loot_table/entities/infected_zombie.json` | Дроп заражённого зомби | ванильный loot table |
| `loot_table/entities/infected_zombie_animal.json` | Дроп зомби-версий животных | ванильный loot table |
| `loot_table/chests/medical_loot.json` | Подтабличка лекарств (бинт 30, таблетки 30, антисептик 20, шприц 10, антидот 8, аптечка 2, заражённое мясо 12, сыворотка 1, шина 12 — сумма 125), вставляется модификаторами в сундуки структур | ванильный loot table |
| `loot_modifiers/medical_*.json` (16 файлов) | Вставка `outbreak:medical_loot` в сундуки (44 таблицы): dungeon, mineshaft, desert_pyramid, jungle_temple, igloo, strongholds, shipwrecks, ruined_portal, pillager_outpost, ancient_city (2), buried_treasure, woodland_mansion, trial_chambers (5), village (15), underwater_ruins (2), bastion (4) | NeoForge global loot modifier: `{"type": "outbreak:medical_loot", "conditions": [...], "table": "outbreak:chests/medical_loot"}` |
| `loot_modifiers/nether_blaze_rods.json` | Стержни ифрита в сундуках крепостей Нижнего мира (`outbreak:nether_loot`) | NeoForge global loot modifier |
| `data/neoforge/loot_modifiers/global_loot_modifiers.json` | Список всех модификаторов (17 записей) | `{"replace": false, "entries": [...]}` |
| `advancement/recipes/misc/*.json` | 9 advancements-триггеров открытия рецептов (включая `leather_from_rotten_flesh` 1.3.1 и `splint` 1.4) | ванильный advancement |
| `structure/empty_test.nbt` | Пустой шаблон для GameTest | NBT structure |

## Ресурсы (`assets/outbreak/`)

| Путь | Назначение | Формат |
|---|---|---|
| `lang/ru_ru.json`, `lang/en_us.json` | По 112 ключей: имена видов/носителей, статус и названия событий, таймеры заражения/Нижнего мира (`hud.outbreak.infection_timer`, `hud.outbreak.nether_exposure_timer`), подсказки лекарств и частей тела. См. [ключи локализации](Ref-Lang-Keys) | JSON |
| `sounds.json` | 11 звуковых событий; все ссылаются на ванильные звуки, собственных .ogg нет | JSON |
| `textures/item/*.png` | Текстуры 9 предметов (`splint.png`) + пара текстур яйца (`egg_base.png`, `egg_spots.png` 16×16 для тонирования; 11 PNG; с релиза 1.3.0 — авторские файлы человека из `checks/var-1`; журнал `docs/textures/MAPPING.md` удалён в Clear `e7e700f`) | PNG |
| `textures/entity/infected_zombie/*.png` | 47 основных текстур зомби (14 видов, 5 боссов, 24 носителя, база, двойник, зомби-житель) + 17 свечения + 5 усиления = 69 PNG | PNG 64×64 RGBA |
| `textures/entity/infected_zombie/*_glow.png` | 17 слоёв свечения (глаза и вены, `RenderType.eyes`) | PNG |
| `textures/entity/infected_zombie/*_empowered.png` | 5 слоёв усиленного облика боссов второго круга | PNG |
| `textures/entity/zombie/double_rot.png` | Слой «гниль» двойника игрока поверх скина | PNG |
| `models/item/*.json`, `models/block/supply_crate.json` | Модели предметов и блока (геометрия зомби ванильная, своих моделей нет) | JSON |
| `blockstates/supply_crate.json` | Blockstate ящика | JSON |

## Файлы данных

| Путь | Назначение |
|---|---|
| `data/outbreak/damage_type/infection.json` | Тип урона `outbreak:infection`: `message_id` = `outbreak.infection`, `scaling` = `always`, `exhaustion` = 0 |
| `data/outbreak/damage_type/head_trauma.json` | Тип урона `outbreak:head_trauma` — мгновенная смерть при обнулении головы (`limb.headBreakFatal`) |
| `data/outbreak/damage_type/bleeding.json` | Тип урона `outbreak:bleeding` — тик кровотечения сломанного торса |
| `data/minecraft/tags/damage_type/bypasses_armor.json` | Дополняет ванильный тег: `outbreak:infection` обходит броню, но **не** неуязвимость |

## Ресурсы

| Путь | Назначение |
|---|---|
| `assets/outbreak/textures/item/*.png` (11 файлов) | 9 предметов (8 авторских из `checks/var-1` + `splint.png`) и слои яйца (`egg_base`, `egg_spots`); все 16×16, `.mcmeta` нет. Рабочие журналы `docs/textures/MAPPING.md`/`PROVENANCE.md` удалены в Clear `e7e700f`; соответствие текстур реестру проверяет `ResourceTextureTest` |

Модели (`models/item/*.json`, `models/block/supply_crate.json`), blockstate ящика и его текстура в 1.3.0 не менялись: файл замены для `minecraft:block/barrel_side` не передавался. Проверка ресурсов — юнит-тест `ResourceTextureTest`, замена — `scripts/texture_swap.py`.

## См. также

- [Ключи локализации](Ref-Lang-Keys) — полный список ключей перевода
- [Датапаки](Config-Datapacks) — как переопределить рецепты и лут
