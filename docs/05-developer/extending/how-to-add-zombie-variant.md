---
title: Как добавить вид зомби
audience: developer
status: reviewed
source: [src/main/java/com/skadiproject/outbreak/ZombieVariant.java, src/main/java/com/skadiproject/outbreak/ZombieVariants.java]
updated: 2026-12-05
commit: 4873d83
---

# Как добавить вид зомби

Цель: новый data-driven вид заражённого зомби без изменения ядра. Время: ~15 минут. Предполагает знание [пакета mob](../packages/mob.md).

## Шаг 1. Описать вид

Создайте `src/main/resources/data/outbreak/zombie_variants/my_zombie.json` (или в датапаке — тогда без пересборки):

```json
{
  "wave": 3,
  "maxHealth": 30.0,
  "speed": 0.3,
  "attackDamage": 4.0,
  "weight": 8,
  "texture": "textures/entity/infected_zombie/my_zombie"
}
```

Обязательно только `wave` (1–999). Остальные поля опциональны: незаданные наследуют ванильного зомби (20 HP, скорость 0.23, ванильный урон, вес 10). Диапазоны кодека: `maxHealth` 1–1024, `speed` 0.05–2.0, `attackDamage` 0–100, `weight` 0–1000.

## Шаг 2. Текстура (опционально)

Положите PNG в `src/main/resources/assets/outbreak/textures/entity/infected_zombie/my_zombie.png` (тот же риг, что `infected_zombie.png`). Без поля `texture` или файла будет стандартная текстура заражённого зомби.

## Шаг 3. Способность (опционально)

Особые способности (отбрасывание, взрыв и т. п.) — в `VariantAbilities`; они привязаны к конкретным ID. Для нового вида без правки кода работайте атрибутами JSON; для новой способности см. [how-to-add-ai-skill](how-to-add-ai-skill.md).

## Проверка

```bash
./gradlew build
```

В игре (оператор):

1. `/outbreak summon my_zombie` — зомби появился с нужными атрибутами.
2. `/outbreak wave 3` затем ночь — вид появляется в спавне (вес > 0).
3. `/outbreak wave 2` — вид ещё не спавнится (волна ниже порога).

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| JSON не загружается, вид отсутствует | Ошибка синтаксиса или `wave` вне 1–999 | Проверьте `/reload` и лог |
| Вид не спавнится | `weight: 0` или волна не достигнута | Поставьте вес 1–1000, поднимите волну |
| Чёрный зомби | Путь `texture` не совпадает с файлом | Путь без `assets/outbreak/` и без `.png` |
| Изменение не применилось | Реестр перечитывается на `/reload` | Выполните `/reload` |

## См. также

- [06-reference/registry-reference.md](../../06-reference/registry-reference.md) — существующие виды
- [how-to-add-config-option](how-to-add-config-option.md) — множители поверх JSON
