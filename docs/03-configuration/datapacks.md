---
title: Датапаки
audience: admin
status: reviewed
source: [src/main/resources/data/outbreak, src/main/java/com/skadiproject/outbreak/ZombieVariants.java]
updated: 2026-12-05
commit: 4873d83
---

# Датапаки

Часть контента мода — обычные файлы данных, их можно переопределить датапаком: рецепты, лут-таблицы, описания видов зомби.

## Что переопределяется

| Путь в датапаке | Что делает |
|---|---|
| `data/outbreak/recipe/*.json` | Рецепты: `bandage`, `pills`, `medkit`, `empty_syringe`, `antidote_syringe`, `antiseptic`, `infected_meat_clean` |
| `data/outbreak/loot_table/entities/*.json` | Дроп `infected_zombie`, `infected_zombie_animal` |
| `data/outbreak/loot_table/chests/medical_loot.json` | Подтабличка лекарств для сундуков структур |
| `data/outbreak/zombie_variants/*.json` | Описания видов зомби (см. ниже) |

## Структура датапака (1.21.1)

```
мой_датапак/
├── pack.mcmeta
└── data/
    └── outbreak/
        ├── recipe/
        │   └── medkit.json          # переопределяет рецепт аптечки
        └── loot_table/
            └── entities/
                └── infected_zombie.json
```

`pack.mcmeta`:

```json
{
  "pack": {
    "description": "Настройка Outbreak",
    "pack_format": 48
  }
}
```

> **Важно.** Номер `pack_format` для версии 1.21.1 уточните в официальной документации Minecraft (для данных 1.21.1 используется формат 48); при несовпадении датапак помечается как устаревший, но с флагом работает.

## Пример: изменить рецепт аптечки

`data/outbreak/recipe/medkit.json`:

```json
{
  "type": "minecraft:crafting_shapeless",
  "category": "misc",
  "ingredients": [
    { "item": "outbreak:bandage" },
    { "item": "outbreak:bandage" },
    { "item": "outbreak:bandage" },
    { "item": "minecraft:honey_bottle" },
    { "item": "minecraft:iron_ingot" },
    { "item": "minecraft:red_dye" }
  ],
  "result": { "count": 1, "id": "outbreak:medkit" }
}
```

Это копия текущего рецепта из мода — измените ингредиенты под себя.

## Пример: изменить вид зомби

Виды загружаются reload-листенером (`ZombieVariants.register`, событие `AddReloadListenerEvent`) из `data/outbreak/zombie_variants/`. Файл в датапаке с тем же именем переопределит вид:

```json
{
  "wave": 3,
  "maxHealth": 30.0,
  "speed": 0.35,
  "weight": 10,
  "texture": "textures/entity/infected_zombie/runner"
}
```

Обязательное поле — только `wave` (1–999); остальные наследуют ванильного зомби.

## Как проверить, что датапак применился

1. Положите папку датапака в `<мир>/datapacks/`.
2. В игре: `/datapack list` — датапак должен быть в списке `[enabled]`.
3. `/reload` — перечитает данные без перезапуска.

## См. также

- [06-reference/data-files-reference.md](../06-reference/data-files-reference.md) — полный список файлов мода
- [06-reference/registry-reference.md](../06-reference/registry-reference.md) — ID видов
