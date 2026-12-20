---
title: Архетипы и модели-владельцы
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java, scripts/zombie_textures.py]
updated: 2026-12-20
commit: 6e5d211
---

# Архетипы и модели-владельцы

Этот файл — единственный источник сведений о том, **какая ванильная модель рисует каждую запись каталога** и **какой размер PNG она ожидает**. Текстуры генерируются по раскладке UV этой модели; геометрия не строится.

Все сведения сверены с исходниками Minecraft 1.21.1 (`net.minecraft.client.model.*`) и картой слоёв `net.minecraft.client.model.geom.LayerDefinitions.createRoots()`. Файл создан на задаче S13.2.

> **Обновление ветки `dev-1.1-fix` (решение 18).** В игре все зомби, включая
> носителей, рисуются одним рендерером (`InfectedZombieRenderer extends
> ZombieRenderer`), то есть ванильной **гуманоидной моделью 64×64**. Поэтому
> архетипы `SKELETON`, `SPIDER`, `COW`, `WITCH` и прочие в реестре текстур теперь
> только справка: **все текстуры 64×64 с гуманоидной раскладкой**. Узнаваемость
> оригинала задаётся раскраской зон (`ORIGIN_MARKS` в генераторе).
> Раздел 4 ниже сохранён как справка по ванильным моделям на случай возврата к
> собственным моделям (см. «Отложено» в ROADMAP).

## 1. Как это работает

- Модель состоит из частей (`ModelPart`) с именами: `head`, `body`, `right_arm`, `left_arm`, `right_leg`, `left_leg` у гуманоида; `head`, `body`, `leg0`..`leg3` у четвероногого; `head`, `body`, `leg0`..`leg7` у паука и т. д.
- Каждая часть рисуется по прямоугольной зоне текстуры, заданной `texOffs(x, y)` в `createBodyLayer()`/`createMesh()`. Зона определяется автоматически: для куба `w×h×d` при `texOffs(u,v)` фронтальная грань лежит в `(u, v)` шириной `w` и высотой `h`, остальные грани — вокруг (Box UV).
- Размер полотна задаёт `LayerDefinition.create(mesh, ширина, высота)`. PNG другого размера не загрузится как текстура модели.
- Поэтому для каждой записи каталога нужно знать только: **архетип → класс модели → слой `ModelLayers.X` → размер PNG**.

## 2. Сводная таблица архетипов

| Архетип | Класс модели | Слой `ModelLayers` | PNG | Где задаётся размер |
| --- | --- | --- | --- | --- |
| Гуманоид (зомби) | `HumanoidModel` / `AbstractZombieModel` | `ZOMBIE`, `ZOMBIE_INNER_ARMOR`, `ZOMBIE_OUTER_ARMOR` | 64×64 | `LayerDefinitions`: `HumanoidModel.createMesh(NONE, 0.0F), 64, 64` |
| Гуманоид (скелет) | `SkeletonModel` | `SKELETON` | 64×32 | `SkeletonModel.createBodyLayer()` |
| Гуманоид (зимогор, утопленник) | `HumanoidModel` (через `HumanoidModel.createMesh`) | `STRAY`, `DROWNED` | 64×64 / 64×32 | `LayerDefinitions` |
| Гуманоид (житель) | `VillagerModel` | `VILLAGER` | 64×64 | `VillagerModel.createBodyModel(), 64, 64` |
| Гуманоид (зомби-житель) | `ZombieVillagerModel` | `ZOMBIE_VILLAGER` | 64×64 | `ZombieVillagerModel.createBodyLayer()` |
| Гуманоид (ведьма) | `WitchModel` | `WITCH` | 64×128 | `WitchModel.createBodyLayer()` |
| Гуманоид (эндермен) | `EndermanModel` | `ENDERMAN` | 64×32 | `EndermanModel.createBodyLayer()` |
| Четвероногое (корова) | `CowModel` | `COW` | 64×32 | `CowModel.createBodyLayer()` |
| Четвероногое (свинья) | `PigModel` | `PIG` | 64×32 | `PigModel.createBodyLayer()` |
| Четвероногое (овца) | `SheepModel` | `SHEEP`, `SHEEP_FUR` | 64×32 | `SheepModel.createBodyLayer()` |
| Четвероногое (лошадь) | `HorseModel` | `HORSE`, `HORSE_ARMOR` | 64×64 | `HorseModel.createBodyMesh()` |
| Паукообразное (паук) | `SpiderModel` | `SPIDER` | 64×32 | `SpiderModel.createSpiderBodyLayer()` |
| Паукообразное (пещерный паук) | `SpiderModel` | `CAVE_SPIDER` (тот же `layerdefinition18`) | 64×32 | `CaveSpiderRenderer` масштаб 0.7 |
| Особое (крипер) | `CreeperModel` | `CREEPER` | 64×32 | `CreeperModel.createBodyLayer()` |
| Птица (курица) | `ChickenModel` | `CHICKEN` | 64×32 | `ChickenModel.createBodyLayer()` |
| Мелкое (кролик) | `RabbitModel` | `RABBIT` | 64×32 | `RabbitModel.createBodyLayer()` |

## 3. Таблица записей каталога

Группа — по `PLAN.md` 2. Origin — код из `MobOrigins` (только для носителей). Все текстуры — 64×64, кроме указанных.

### A. Базовый зомби

| id | Группа | Модель | PNG | Заметка |
| --- | :---: | --- | :---: | --- |
| `infected_zombie` | A | `HumanoidModel` (`ModelLayers.ZOMBIE`) | 64×64 | база, без вида и origin |

### B. Двойник игрока

| id | Группа | Модель | PNG | Заметка |
| --- | :---: | --- | :---: | --- |
| `player_double` | B | `HumanoidModel` (`ModelLayers.ZOMBIE`), текстура — скин игрока | 64×64 | поверх скина слой `double_rot.png` |

### C. Носители: враждебные

| id | Группа | Origin | Модель | PNG | Заметка |
| --- | :---: | :---: | --- | :---: | --- |
| `origin_zombie` | C | 1 | `HumanoidModel` (`ZOMBIE`) | 64×64 | |
| `origin_skeleton` | C | 2 | `SkeletonModel` | 64×32 | |
| `origin_creeper` | C | 3 | `CreeperModel` | 64×32 | |
| `origin_spider` | C | 4 | `SpiderModel` | 64×32 | |
| `origin_enderman` | C | 5 | `EndermanModel` | 64×32 | |
| `origin_witch` | C | 6 | `WitchModel` | 64×128 | |
| `origin_drowned` | C | 7 | `DrownedModel` | 64×64 | |
| `origin_husk` | C | 8 | `HumanoidModel` (`HUSK`) | 64×64 | |
| `origin_stray` | C | 9 | `SkeletonModel` (`STRAY`) | 64×32 | |
| `origin_cave_spider` | C | 10 | `SpiderModel` (`CAVE_SPIDER`) | 64×32 | мелкий, масштаб рендера |

### D. Носители: животные (14)

| id | Группа | Origin | Модель | PNG | Заметка |
| --- | :---: | :---: | --- | :---: | --- |
| `origin_cow` | D | 21 | `CowModel` | 64×32 | |
| `origin_pig` | D | 22 | `PigModel` | 64×32 | |
| `origin_sheep` | D | 23 | `SheepModel` | 64×32 | |
| `origin_chicken` | D | 24 | `ChickenModel` | 64×32 | |
| `origin_horse` | D | 25 | `HorseModel` | 64×64 | |
| `origin_rabbit` | D | 26 | `RabbitModel` | 64×32 | мелкий, масштаб рендера |
| `origin_bee` | D | 27 | `HumanoidModel` | 64×64 | 1.4.4 |
| `origin_dolphin` | D | 28 | `HumanoidModel` | 64×64 | 1.4.4 |
| `origin_fox` | D | 29 | `HumanoidModel` | 64×64 | 1.4.4 |
| `origin_goat` | D | 30 | `HumanoidModel` | 64×64 | 1.4.4 |
| `origin_llama` | D | 31 | `HumanoidModel` | 64×64 | 1.4.4 |
| `origin_panda` | D | 32 | `HumanoidModel` | 64×64 | 1.4.4 |
| `origin_polar_bear` | D | 33 | `HumanoidModel` | 64×64 | 1.4.4 |
| `origin_wolf` | D | 34 | `HumanoidModel` | 64×64 | 1.4.4 |

### E. Виды (14)

Все виды — гуманоид на `HumanoidModel` (`ModelLayers.ZOMBIE`), PNG 64×64. Отличаются текстурой, палитрой и хуками поз.

| id | Группа | Волна | Модель | PNG |
| --- | :---: | :---: | --- | :---: |
| `runner` | E | 3 | `HumanoidModel` | 64×64 |
| `brute` | E | 3 | `HumanoidModel` | 64×64 |
| `digger` | E | 4 | `HumanoidModel` | 64×64 |
| `spitter` | E | 4 | `HumanoidModel` | 64×64 |
| `screamer` | E | 5 | `HumanoidModel` | 64×64 |
| `foreman` | E | 5 | `HumanoidModel` | 64×64 |
| `climber` | E | 6 | `HumanoidModel` | 64×64 |
| `tracker` | E | 6 | `HumanoidModel` | 64×64 |
| `bomber` | E | 7 | `HumanoidModel` | 64×64 |
| `phantom` | E | 7 | `HumanoidModel` | 64×64 |
| `toxic` | E | 8 | `HumanoidModel` | 64×64 |
| `armadillo` | E | 8 | `HumanoidModel` | 64×64 |
| `mutant` | E | 9 | `HumanoidModel` | 64×64 |
| `queen` | E | 9 | `HumanoidModel` | 64×64 |

### F. Боссы (5)

Боссы — гуманоид на `HumanoidModel`, но с масштабом рендера (до +10% в границах габарита) вплоть до решения человека. PNG по PLAN 4.2: 128×128 для боссов.

| id | Группа | Волна | Модель | PNG |
| --- | :---: | :---: | --- | :---: |
| `patient_zero` | F | 10 | `HumanoidModel` | 64×64 |
| `colossus` | F | 20 | `HumanoidModel` | 64×64 |
| `hive_queen` | F | 30 | `HumanoidModel` | 64×64 |
| `executioner` | F | 40 | `HumanoidModel` | 64×64 |
| `necromancer` | F | 50 | `HumanoidModel` | 64×64 |

> Боссы оставлены на `HumanoidModel` 64×64, чтобы все виды и боссы делили один пресет палитры. Решение об отдельном 128×128 полотне (PLAN 4.2) отложено до S18 и будет записано в «Решения и допущения».

### G. Зомби-житель

| id | Группа | Модель | PNG | Заметка |
| --- | :---: | --- | :---: | --- |
| `zombie_villager` | G | `ZombieVillagerModel` | 64×64 | слои профессии и уровня рисуются поверх |

## 4. Что это значит для генератора текстур

1. Генератор принимает на вход `id`, берёт из этой таблицы модель-владельца и размер.
2. Для гуманоида 64×64 зоны таковы (из `HumanoidModel.createMesh`):
   - голова `head` — `texOffs(0,0)`, 8×8×8;
   - накидка/шляпа `hat` — `texOffs(32,0)`, 8×8×8;
   - тело `body` — `texOffs(16,16)`, 8×12×4;
   - правая рука `right_arm` — `texOffs(40,16)`, 4×12×4 (зеркальная для левой);
   - правая нога `right_leg` — `texOffs(0,16)`, 4×12×4.
3. Остальные архетипы имеют собственные `texOffs`; они переносятся в [спецификацию текстур](Dev-Model-Spec) (S13.4) по мере работы.
4. Записи с PNG 64×32 (скелет, паук, животные, курица, кролик) не должны получать 64×64 файл: часть полотна просто не используется, а это нарушает бюджет и путает проверку.

## 5. Ограничения подхода (фиксируются осознанно)

- Силуэт всех гуманоидов одинаков. Виды и боссы различаются **цветом, контрастом, узором и слоями свечения**, а не формой.
- Особенности, которые в плане описаны геометрией (фонарь Землекопа, рюкзак Прораба, мешки Матки), на этой ветке передаются текстурными накладками и позами. Это ограничение записано в «Решения и допущения» (решение 12).
- Броня, предметы в руках и ванильные анимации работают без доработок, потому что модель ванильная.

## См. также

- [Каталог моделей и текстур](Ref-Model-Catalog) — все id и их PNG
- [Спецификация текстур](Dev-Model-Spec) — раскладка UV по архетипам
- [Стиль-гайд текстур](Dev-Model-Style) — палитра и приёмы
- [Производительность внешнего вида](Dev-Model-Performance) — бюджеты
