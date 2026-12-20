---
title: Как добавить предмет и рецепт
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/java/com/skadiproject/outbreak/MedicalItem.java, src/main/resources/data/outbreak/recipe]
updated: 2026-12-20
commit: a932512
---

# Как добавить предмет и рецепт

Цель: новый лечебный предмет (или обычный) с рецептом, переводом и вкладкой в творчестве. Время: ~30 минут.

> **Не проверено сборкой.** Шаги руководства не проверялись отдельной сборкой в 1.5.0 (пример использует условный id `salve`, не зарегистрированный в моде).

## Шаг 1. Регистрация предмета

`src/main/java/com/skadiproject/outbreak/Outbreak.java` (рядом с `BANDAGE` и `SPLINT`):

```java
public static final DeferredItem<Item> SALVE = ITEMS.registerItem("salve",
        props -> new MedicalItem(props, "item.outbreak.salve.desc", MedicalItem.UseKind.BANDAGE),
        new Item.Properties().stacksTo(16));
```

Обычный предмет: `ITEMS.registerSimpleItem("salve", new Item.Properties())`. Если предмет должен лечить заражение, добавляйте свой `UseKind` и ветки в `MedicalItemEffects`, а не переиспользуйте `BANDAGE` без проверки эффекта.

## Шаг 2. Эффект применения

Для `MedicalItem` — добавьте ветку в `MedicalItemEffects` (в соответствии с `UseKind`) или создайте свой класс по образцу `AntisepticItem`.

## Шаг 3. Творческая вкладка

С 1.2.0 содержимое вкладки строится из реестров (`CreativeTabContent.groupOf`): новый предмет попадает во вкладку «Outbreak» **автоматически** — по классификации `BlockItem` → Блоки, `MedicalItem` → Лечение (SERUM → Трофеи), еда (`DataComponents.FOOD`) → Еда и материалы. Обработчик `BuildCreativeModeTabContentsEvent` удалён: ничего дописывать не нужно; неклассифицированный предмет пропускается с предупреждением в лог.

## Шаг 4. Рецепт

Пример бесформенного рецепта `src/main/resources/data/outbreak/recipe/salve.json`:

```json
{
  "type": "minecraft:crafting_shapeless",
  "category": "misc",
  "ingredients": [
    { "item": "minecraft:stick" },
    { "item": "minecraft:white_wool" }
  ],
  "result": { "count": 1, "id": "outbreak:salve" }
}
```

## Шаг 5. Ресурсы

- Модель: `src/main/resources/assets/outbreak/models/item/salve.json` (по образцу `models/item/bandage.json`)
- Текстура: `textures/item/salve.png` (16×16 PNG)
- Переводы: `item.outbreak.salve`, `item.outbreak.salve.desc`, `item.outbreak.salve.details` в `lang/ru_ru.json` и `lang/en_us.json`

## Проверка

```bash
./gradlew build && ./gradlew runClient
```

В игре: предмет во вкладке «Outbreak» (группа «Лечение»), крафт по рецепту, применение даёт ожидаемый эффект. Рецепт в книге крафта (advancement генерируется вручную при необходимости — по образцу `data/outbreak/advancement/recipes/misc/`).

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| Предмет с фиолетово-чёрной текстурой | Нет модели или текстуры | Шаг 5 |
| Крафт не работает | Ошибка JSON рецепта | Проверьте `/reload` и лог |
| Предмет не появился во вкладке «Outbreak» | Предмет не классифицируется `CreativeTabContent.groupOf` | Сделайте его `MedicalItem`/`BlockItem`/едой или добавьте классификацию в код; проверьте предупреждение в логе |

## См. также

- [Файлы данных](Ref-Data-Files) — файлы рецептов
- [Звук и перевод](Dev-HowTo-Sound-And-Lang)
