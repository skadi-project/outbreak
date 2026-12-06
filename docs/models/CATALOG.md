# Каталог моделей и текстур (сгенерирован `scripts/model_catalog.py`)

Источник — код: `MobOrigins`, `data/outbreak/zombie_variants/*.json`, `BossSpawnHandler`, ванильный `ZombieVillager`. Модель-владелец и размер PNG — из `ARCHETYPES.md`. Статус: ✅ PNG нужного размера, ⬜ нет файла или заглушка, 🟥 неверный размер.

| id | Гр. | Архетип | Модель | PNG | Статус | Источник | Идея текстуры |
| --- | :---: | --- | --- | :---: | :---: | --- | --- |
| `infected_zombie` | A | гуманоид | HumanoidModel | 64×64 | ✅ | рендерер по умолчанию | базовый заражённый без вида и origin |
| `player_double` | B | гуманоид | HumanoidModel (скин игрока) | 64×64 | ⬜ | S4.5 | скин игрока плюс слой double_rot.png |
| `origin_zombie` | C | гуманоид | HumanoidModel | 64×64 | ⬜ | MobOrigins zombie = 1 | базовый заражённый, зелёная кожа |
| `origin_skeleton` | C | гуманоид | SkeletonModel | 64×32 | ⬜ | MobOrigins skeleton = 2 | обтянутый кожей скелет, гнилые лоскуты |
| `origin_creeper` | C | особое | CreeperModel | 64×32 | ⬜ | MobOrigins creeper = 3 | осевшее тело, лопнувшие швы, зелёная слизь в трещинах |
| `origin_spider` | C | паукообразное | SpiderModel | 64×32 | ⬜ | MobOrigins spider = 4 | вздутое брюшко в пятнах, часть лап темнее |
| `origin_enderman` | C | гуманоид | EndermanModel | 64×32 | ⬜ | MobOrigins enderman = 5 | почти чёрный, светящиеся пурпурные вены |
| `origin_witch` | C | гуманоид | WitchModel | 64×128 | ⬜ | MobOrigins witch = 6 | ряса в пятнах, зелёная кожа, тёмный капюшон |
| `origin_drowned` | C | гуманоид | DrownedModel | 64×64 | ⬜ | MobOrigins drowned = 7 | разбухший, водоросли и сине-зелёные пятна |
| `origin_husk` | C | гуманоид | HumanoidModel (HUSK) | 64×64 | ⬜ | MobOrigins husk = 8 | песочная сухая кожа, трещины |
| `origin_stray` | C | гуманоид | SkeletonModel (STRAY) | 64×32 | ⬜ | MobOrigins stray = 9 | морозный синеватый скелет, иней на рёбрах |
| `origin_cave_spider` | C | паукообразное | SpiderModel (CAVE_SPIDER) | 64×32 | ⬜ | MobOrigins cave_spider = 10 | мелкий, сине-серый, багровые пятна |
| `origin_cow` | D | четвероногое | CowModel | 64×32 | ⬜ | MobOrigins cow = 21 | облезлая шкура, проступающие рёбра |
| `origin_pig` | D | четвероногое | PigModel | 64×32 | ⬜ | MobOrigins pig = 22 | грязно-розовая кожа, тёмные пятна |
| `origin_sheep` | D | четвероногое | SheepModel | 64×32 | ⬜ | MobOrigins sheep = 23 | свалявшаяся шерсть клоками, серые разводы |
| `origin_chicken` | D | птица | ChickenModel | 64×32 | ⬜ | MobOrigins chicken = 24 | облезлые перья, красный гребень тускнеет |
| `origin_horse` | D | четвероногое | HorseModel | 64×64 | ⬜ | MobOrigins horse = 25 | впалые бока, тёмная грива, копыта с гнилью |
| `origin_rabbit` | D | мелкое | RabbitModel | 64×32 | ⬜ | MobOrigins rabbit = 26 | свалявшийся мех, красные глаза |
| `armadillo` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/armadillo.json волна 8 | глиняные пластины |
| `bomber` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/bomber.json волна 7 | красно-оранжевый фитиль |
| `brute` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/brute.json волна 3 | охра, тёмная броня |
| `climber` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/climber.json волна 6 | холодный голубой, крюки |
| `colossus` | F | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/colossus.json (босс) | каменно-серая кожа, оранжевые трещины |
| `digger` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/digger.json волна 4 | янтарный фонарь на лбу |
| `executioner` | F | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/executioner.json (босс) | чёрная броня, оранжевые глаза |
| `foreman` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/foreman.json волна 5 | оранжевая каска на hat |
| `hive_queen` | F | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/hive_queen.json (босс) | брюшко-улей, розовые мешки |
| `mutant` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/mutant.json волна 9 | пурпур, асимметрия рук |
| `necromancer` | F | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/necromancer.json (босс) | рваная фиолетовая мантия, бирюзовые глаза |
| `patient_zero` | F | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/patient_zero.json (босс) | светящиеся вены и глаза, больничные лохмотья |
| `phantom` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/phantom.json волна 7 | белый голубой, почти прозрачный |
| `queen` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/queen.json волна 9 | розово-багровые мешки |
| `runner` | E | гуманоид | HumanoidModel | 64×64 | ✅ | zombie_variants/runner.json волна 3 | жёлто-зелёные глаза, светлая кожа |
| `screamer` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/screamer.json волна 5 | тёплый жёлтый, огромный рот |
| `spitter` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/spitter.json волна 4 | кислотный лайм, раздутая шея |
| `toxic` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/toxic.json волна 8 | неоновый зелёный, баки и вены |
| `tracker` | E | гуманоид | HumanoidModel | 64×64 | ⬜ | zombie_variants/tracker.json волна 6 | песочный, вытянутое лицо |
| `zombie_villager` | G | гуманоид | ZombieVillagerModel | 64×64 | ⬜ | AntidoteHandler / Vanilla ZombieVillager | слои профессии и уровня поверх текстуры |

## Итоги

| Группа | Записей |
| --- | :---: |
| A. Базовый зомби | 1 |
| B. Двойник игрока | 1 |
| C. Носители: враждебные | 10 |
| D. Носители: животные | 6 |
| E. Виды | 14 |
| F. Боссы | 5 |
| G. Зомби-житель | 1 |
| **Всего** | **38** |
