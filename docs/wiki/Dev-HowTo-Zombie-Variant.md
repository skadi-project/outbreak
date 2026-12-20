---
title: Как добавить вид зомби
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/ZombieVariant.java, src/main/java/com/skadiproject/outbreak/ZombieVariants.java, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/TextureFallback.java]
updated: 2026-12-20
commit: 6e5d211
---

# Как добавить вид зомби

Цель: новый data-driven вид заражённого зомби без изменения ядра. Время: ~15 минут. Предполагает знание [пакета mob](Dev-Package-Mob).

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

## Шаг 2. Текстура

Положите PNG в `src/main/resources/assets/outbreak/textures/entity/infected_zombie/my_zombie.png` — **64×64 RGBA, гуманоидная раскладка UV** (та же, что у остальных: геометрия ванильная, `ZombieModel`). Без файла клиент откатится к текстуре 1.0 через `TextureFallback` и напишет одно предупреждение в лог.

Текстуру не нужно нигде регистрировать: `TextureRegistry.pick` строит путь из id вида (`DIR + id`, где `DIR = "textures/entity/infected_zombie/"`). Поле `texture` в JSON вида — исторический пережиток 1.0; в 1.1 путь определяется id.

Чтобы вид светился в темноте, положите рядом `my_zombie_glow.png` и добавьте id в `GLOW_IDS` (`TextureRegistry.java`) — без этой записи слой не включится.

Правила рисования и проверки текстуры — [стиль-гайд](Dev-Model-Style) и [спецификация текстур](Dev-Model-Spec); размер и раскладка — [архетипы](Dev-Model-Archetypes).

## Шаг 3. Способность (опционально)

Особые способности (отбрасывание, взрыв и т. п.) — в `VariantAbilities`; они привязаны к конкретным ID. Для нового вида без правки кода работайте атрибутами JSON; для новой способности см. [how-to-add-ai-skill](Dev-HowTo-AI-Skill).

> **Не проверено сборкой.** Шаги руководства не проверялись отдельной сборкой в 1.5.0.

## Проверка

```bash
./gradlew build
```

В игре (оператор):

1. `/outbreak summon my_zombie` — зомби появился с нужными атрибутами.
2. `/outbreak model my_zombie` — модель стоит перед игроком, можно осмотреть текстуру (работает после `/reload`).
3. `/outbreak wave 3` затем ночь — вид появляется в спавне (вес > 0).
4. `/outbreak wave 2` — вид ещё не спавнится (волна ниже порога).

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| JSON не загружается, вид отсутствует | Ошибка синтаксиса или `wave` вне 1–999 | Проверьте `/reload` и лог |
| Вид не спавнится | `weight: 0` или волна не достигнута | Поставьте вес 1–1000, поднимите волну |
| Чёрный/фиолетовый зомби | Файл текстуры отсутствует или битый | Проверьте `<id>.png` 64×64; смотрите предупреждение `TextureFallback` в логе |
| Изменение не применилось | Реестр перечитывается на `/reload` | Выполните `/reload` |

## См. также

- [Реестр идентификаторов](Ref-Registry) — существующие виды
- [Каталог моделей и текстур](Ref-Model-Catalog) — все зарегистрированные id и их PNG
- [Как добавить ключ конфига](Dev-HowTo-Config-Option) — множители поверх JSON
- [Стиль-гайд текстур](Dev-Model-Style) — как рисовать новую текстуру
