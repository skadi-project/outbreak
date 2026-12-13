---
title: Заражённые зомби и виды
audience: all
status: draft
source: [src/main/resources/data/outbreak/zombie_variants, src/main/java/com/skadiproject/outbreak/ZombieSkill.java, src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/ZombieDimensions.java, src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java, src/main/java/com/skadiproject/outbreak/MobOrigins.java, src/main/java/com/skadiproject/outbreak/ZombieEggCatalog.java, src/main/resources/assets/outbreak/lang]
updated: 2026-12-13
commit: ab31e21
---

# Заражённые зомби и виды

Кто заражается, какие бывают виды и что зомби умеют на разных волнах.

## Кто заражается

- **Враждебные мобы** — с 1-й волны заменяются заражёнными зомби (`replaceHostileMobs`)
- **Жители** — с 1-й волны становятся зомби-жителями (`infectVillagers`); игрок в радиусе 24 блоков защищает деревню; с 1.3.1 зомби-житель лечится антидотом (2–5 мин, [заражение](About-Infection))
- **Животные** — со 2-й волны становятся зомби-версиями (`infectAnimals`), кроме приручённых питомцев; дроп — заражённое мясо, с 1.3.1 также гнилая плоть и материалы оригинала ([предметы и рецепты](About-Items-And-Recipes)); лечатся антидотом
- **Эндермены** — зомби-версия дропает жемчуг (`endermanPearlCount`)

Уже существующие мобы заменяются при старте волны (`ExistingMobReplacer`); вылеченные антидотом мобы иммунны к повторному заражению (все пути).

## Имя в Jade и сообщении о смерти

С 1.4.1 заражённый, у которого есть имя с бирки, показывается под этим именем. Иначе показывается исходный моб, если это не обычный зомби: например, «Заражённый крипер» или «Заражённая ведьма», даже если носителю выпал вид «Бегун». Для обычного зомби показывается имя известного вида или босса, а без такого вида остаётся общее имя «Заражённый зомби».

Имена переведены на русский и английский. Jade показывает имя при наведении; для имени убийцы в сообщении о смерти Jade не нужен. Тексты имён см. в [справочнике локализации](Ref-Lang-Keys).

## Обычные виды

| Вид | ID | Волна | Здоровье | Особенность |
|---|---|---|---|---|
| Бегун | `runner` | 3 | 10 | Скорость 0.4 (быстрее ванильного зомби) |
| Тяжеловес | `brute` | 3 | 60 | Отбрасывает игрока |
| Копатель | `digger` | 4 | 20 | Ломает блоки ×3 быстрее |
| Плевун | `spitter` | 4 | 16 | Дальняя атака |
| Крикун | `screamer` | 5 | 14 | Кричит и зовёт зомби |
| Бригадир | `foreman` | 5 | 24 | Строит ×3 быстрее |
| Лазатель | `climber` | 6 | 16 | Лазает по стенам ×3 быстрее |
| Следопыт | `tracker` | 6 | 20 | Долго преследует игрока |
| Подрывник | `bomber` | 7 | 16 | Взрывается при смерти (мощность 3.0) |
| Фантом | `phantom` | 7 | 14 | Быстрый и неуловимый |
| Токсик | `toxic` | 8 | 18 | Облако яда при смерти |
| Броненосец | `armadillo` | 8 | 40 | Броня 12, стойкость к стрелам 50% |
| Мутант | `mutant` | 9 | 50 | Регенерация 1 HP/с |
| Королева | `queen` | 9 | 40 | Спавнит детёнышей, заражение ×3 |

## Как они выглядят

Начиная с версии 1.1 у **каждого** зомби своя текстура: 39 PNG в
`assets/outbreak/textures/entity/infected_zombie/`, геометрия при этом
ванильная. Силуэт не меняется — вид узнаётся по лицу, цвету и узору.

<details>
<summary><b>Показать все виды</b></summary>

### Зомби мода

#### Бегун

![Бегун](images/zombies/runner.png)

#### Тяжеловес

![Тяжеловес](images/zombies/brute.png)

#### Копатель

![Копатель](images/zombies/digger.png)

#### Плевун

![Плевун](images/zombies/spitter.png)

#### Крикун

![Крикун](images/zombies/screamer.png)

#### Бригадир

![Бригадир](images/zombies/foreman.png)

#### Лазатель

![Лазатель](images/zombies/climber.png)

#### Следопыт

![Следопыт](images/zombies/tracker.png)

#### Подрывник

![Подрывник](images/zombies/bomber.png)

#### Фантом

*Днём*:
![Фантом](images/zombies/phantom.png)

*Ночью*:
![Фантом](images/zombies/phantom-night.png)

#### Токсик

![Токсик](images/zombies/toxic.png)

#### Броненосец

![Броненосец](images/zombies/armadillo.png)

#### Мутант

![Мутант](images/zombies/mutant.png)

#### Королева

![Королева](images/zombies/queen.png)

### Зараженные аналоги мобов

#### Корова

![Корова](images/zombies/infected-cow.png)

#### Курица

![Курица](images/zombies/infected-chicken.png)

#### Овца

![Овца](images/zombies/infected-sheep.png)

#### Свинья

![Свинья](images/zombies/infected-pig.png)

#### Кролик

![Кролик](images/zombies/infected-rabbit.png)

#### Лошадь

![Лошадь](images/zombies/infected-horse.png)

#### Крипер

![Крипер](images/zombies/infected-creeper.png)

#### Скелет

![Скелет](images/zombies/infected-skeleton.png)

#### Паук

![Паук](images/zombies/infected-spider.png)

#### Пещерный паук

![Пещерный паук](images/zombies/infected-cave-spider.png)

#### Эндермен

![Эндермен](images/zombies/infected-enderman.png)

#### Утопленник

![Утопленник](images/zombies/infected-drowned.png)

#### Кадавр

![Кадавр](images/zombies/infected-husk.png)

#### Зиморог

![Зиморог](images/zombies/infected-stray.png)

#### Ведьма

![Ведьма](images/zombies/infected-witch.png)

</details></br>

| Правило | Значение |
|---|---|
| Текстур всего | 39 (по одной на вид, носителя, босса, базу и двойника) |
| Размер | 64×64 RGBA, гуманоидная раскладка |
| Слои свечения | 17 файлов `*_glow.png` (глаза и вены) |
| Слои усиления | 5 файлов `*_empowered.png` (боссы второго круга) |
| Гниль двойника | `textures/entity/zombie/double_rot.png` поверх скина игрока |
| Цветов в текстуре | 8–20 (лимит 32) |
| Бюджет видеопамяти | ≈ 624 КБ на все виды сразу |

Свечение есть у видов `digger`, `spitter`, `screamer`, `bomber`, `phantom`,
`toxic`, `mutant`, `queen`, у всех пяти боссов и у носителей
`origin_enderman`, `origin_spider`, `origin_cave_spider`, `origin_stray`
(`GLOW_IDS` в `TextureRegistry`). Усиленный облик второго круга (после
50-й волны) добавляет багровый слой поверх основной текстуры у боссов.

Посмотреть всё сразу можно в игре: `/outbreak gallery all` ставит стенд
перед игроком, `/outbreak model <id>` — одну модель, `/outbreak model
<id> <круг>` — босса в усиленном облике. См. [команды](Config-Commands).

Если файл текстуры пропал (битый ресурспак), клиент не показывает
фиолетовый шаблон, а откатывается на текстуру 1.0 и пишет одно
предупреждение в лог (`TextureFallback`). Отключить новые текстуры
целиком можно клиентским ключом `customModels = false`.

## Боссы (Безумие, волны кратные 10)

| Босс | ID | Здоровье | Урон |
|---|---|---|---|
| Нулевой пациент | `patient_zero` | 200 | 12 |
| Колосс | `colossus` | 400 | 20 |
| Матка улья | `hive_queen` | 300 | 15 |
| Палач | `executioner` | 350 | 25 |
| Некромант | `necromancer` | 280 | 18 |

<details>
<summary><b>Показать все виды боссов</b></summary>

### Нулевой пациент

![Нулевой пациент](images/zombies/patient-zero.png)

### Колосс

![Колосс](images/zombies/colossus.png)

### Матка улья

![Матка улья](images/zombies/hive-queen.png)

### Палач

![Палач](images/zombies/executioner.png)

### Некромант

![Некромант](images/zombies/necromancer.png)

</details></br>

Боссы приходят ночью на волнах 10, 20, 30… по кругу: `patient_zero → colossus → hive_queen → executioner → necromancer`. После 50-й волны круг повторяется усиленным (×`bossEnhancedMultiplier`). У босса боссбар (радиус 48 блоков), звук `boss_appear`. Трофеи: **Редкая сыворотка** (гарантированное лечение) и **звезда Нижнего мира** (замена Иссушителя для маяка).

Любого зомби этой страницы — базового, вид, босса или носителя — можно призвать яйцом призыва из вкладки «Outbreak» (35 яиц, только Креатив): яйцо босса создаёт босса с боссбаром и умениями текущей волны, но не меняет расписание волн. См. [Креатив и вкладка мода](About-Creative-Tab).

## Умения по волнам

| Волна | Умение | Что делает |
|---|---|---|
| 2 | Двери | Открывают двери |
| 3 | Прыжки | Перепрыгивают 1-блочные препятствия |
| 4 | Ломка | Ломают мягкие блоки (земля, песок, листья; ≤ прочности 1.0) |
| 5 | Стройка | Ставят булыжник: ступеньки и мосты |
| 6 | Лазание | Лазают по стенам как пауки |
| 7 | Толпы | Собираются группами и обходят укрепления |
| 8 | Хранилища | Идут к вашим сундукам, когда вы далеко |

Уровни ломки растут: волна 5 — дерево и двери (≤2.5), волна 6 — камень (≤5.0), волна 8 — всё кроме защищённых блоков (`protectedBlocks`: бедрок, обсидиан, порталы и др.).

## См. также

- [Волны](About-Waves) — расписание
- [Креатив и вкладка мода](About-Creative-Tab) — яйца призыва всех зомби
- [Dev-System-Zombie-AI](Dev-System-Zombie-AI) — детали ИИ
- [архетипы и модели-владельцы](Dev-Model-Archetypes) — какая ванильная модель рисует каждый вид
- [каталог моделей и текстур](Ref-Model-Catalog) — все 38 id и их PNG
- [команды](Config-Commands) — галерея, `/outbreak model`, замер FPS
- [Серверный конфиг](Config-Server) — множители видов
