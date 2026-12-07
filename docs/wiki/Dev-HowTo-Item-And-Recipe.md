---
title: Как добавить предмет и рецепт
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/java/com/skadiproject/outbreak/MedicalItem.java, src/main/resources/data/outbreak/recipe]
updated: 2026-12-07
commit: 1fa6519
---

# Как добавить предмет и рецепт

Цель: новый лечебный предмет (или обычный) с рецептом, переводом и вкладкой в творчестве. Время: ~30 минут.

## Шаг 1. Регистрация предмета

`src/main/java/com/skadiproject/outbreak/Outbreak.java` (рядом с `BANDAGE`):

```java
public static final DeferredItem<Item> SPLINT = ITEMS.registerItem("splint",
        props -> new MedicalItem(props, "item.outbreak.splint.desc", MedicalItem.UseKind.BANDAGE),
        new Item.Properties().stacksTo(16));
```

Обычный предмет: `ITEMS.registerSimpleItem("splint", new Item.Properties())`.

## Шаг 2. Эффект применения

Для `MedicalItem` — добавьте ветку в `MedicalItemEffects` (в соответствии с `UseKind`) или создайте свой класс по образцу `AntisepticItem`.

## Шаг 3. Творческая вкладка

С 1.2.0 содержимое вкладки строится из реестров (`CreativeTabContent.groupOf`): новый предмет попадает во вкладку «Outbreak» **автоматически** — по классификации `BlockItem` → Блоки, `MedicalItem` → Лечение (SERUM → Трофеи), еда (`DataComponents.FOOD`) → Еда и материалы. Обработчик `Outbreak.addCreative` удалён: ничего дописывать не нужно; неклассифицированный предмет пропускается с предупреждением в лог.

## Шаг 4. Рецепт

`src/main/resources/data/outbreak/recipe/splint.json`:

```json
{
  "type": "minecraft:crafting_shapeless",
  "category": "misc",
  "ingredients": [
    { "item": "minecraft:stick" },
    { "item": "minecraft:white_wool" }
  ],
  "result": { "count": 1, "id": "outbreak:splint" }
}
```

## Шаг 5. Ресурсы

- Модель: `src/main/resources/assets/outbreak/models/item/splint.json` (по образцу `models/item/bandage.json`)
- Текстура: `textures/item/splint.png`
- Переводы: `item.outbreak.splint` и `item.outbreak.splint.desc` в `lang/ru_ru.json` и `lang/en_us.json`

## Проверка

```bash
./gradlew build && ./gradlew runClient
```

В игре: предмет во вкладке «Инструменты», крафт по рецепту, применение даёт ожидаемый эффект. Рецепт в книге крафта (advancement генерируется вручную при необходимости — по образцу `data/outbreak/advancement/recipes/misc/`).

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| Предмет с фиолетово-чёрной текстурой | Нет модели или текстуры | Шаг 5 |
| Крафт не работает | Ошибка JSON рецепта | Проверьте `/reload` и лог |
| `Unregistered item in creative tab` | Не добавлен в `addCreative` | Шаг 3 |

## См. также

- [Файлы данных](Ref-Data-Files) — файлы рецептов
- [how-to-add-sound-and-lang](Dev-HowTo-Sound-And-Lang)
