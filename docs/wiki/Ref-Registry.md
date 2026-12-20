---
title: Реестр идентификаторов
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/java/com/skadiproject/outbreak/OutbreakSounds.java, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java, src/main/resources/data/outbreak]
updated: 2026-12-20
commit: d12bc7c
---

# Реестр идентификаторов

Страница собрана из кода: все `DeferredRegister`-записи мода (`Outbreak.java`, `OutbreakSounds.java`) плюс data-driven реестр видов зомби из `data/outbreak/zombie_variants/`.

## Сущности

| ID | Тип | Название (ru) | Где используется |
|---|---|---|---|
| `outbreak:infected_zombie` | EntityType (MONSTER) | Заражённый зомби | Основная сущность мода, все виды — варианты этой сущности (`entity/InfectedZombie.java`) |

## Блоки и блочные сущности

| ID | Тип | Название (ru) | Где используется |
|---|---|---|---|
| `outbreak:supply_crate` | Block + BlockItem + BlockEntityType | Ящик с припасами | Событие `supply_drop` (`SupplyCrateBlock`, `SupplyCrateBlockEntity`) |

## Предметы

| ID | Тип | Название (ru) | Где используется |
|---|---|---|---|
| `outbreak:infected_meat` | Item (еда) | Заражённое мясо | Дроп зомби-животных; шанс заражения `infectedMeatInfectionChance` |
| `outbreak:bandage` | MedicalItem | Бинт | Снимает один лёгкий дебафф и Иссушение |
| `outbreak:pills` | MedicalItem | Таблетки | Снимают Тошноту, Голод и Слепоту |
| `outbreak:medkit` | MedicalItem | Аптечка | Снимает все дебаффы, лечит `medkitHealAmount` |
| `outbreak:empty_syringe` | MedicalItem | Пустой шприц | Ингредиент антидота |
| `outbreak:antidote_syringe` | MedicalItem | Шприц с антидотом | Лечение заражения с шансом по стадии; с 1.3.1 — запуск лечения заражённых мобов и зомби-жителей |
| `outbreak:antiseptic` | AntisepticItem | Антисептик | Очищает заражённое мясо, 4 применения |
| `outbreak:boss_serum` | MedicalItem (EPIC) | Редкая сыворотка | Трофей боссов, гарантированное лечение |
| `outbreak:splint` | MedicalItem (UseKind.SPLINT) | Шина | 1.4 — чинит сломанную руку/ногу до `limb.splintRestore`; без переломов не тратится |
| `outbreak:infected_zombie_egg` | InfectedZombieEggItem | Яйцо призыва (вкладке соответствует 43 стека) | Призыв зомби мода: вид или носитель в компоненте `outbreak:zombie_spawn`; только Креатив ([Креатив и вкладка мода](About-Creative-Tab)) |

## Прочие реестры

| ID | Тип реестра | Где используется |
|---|---|---|
| `outbreak:infection_data` | AttachmentType (данные игрока) | Стадия, таймеры, дебаффы, счётчик Нижнего мира (`InfectionData`) |
| `outbreak:infection_immunity` | AttachmentType (Boolean, сериализуемый) | Признак иммунитета к заражению: выдаётся лечением антидотом, блокирует все пути заражения; отсутствие признака = «не иммунен» (`InfectionImmunity`) |
| `outbreak:zombie_villager_cure` | AttachmentType (Integer, сериализуемый) | Оставшиеся тики лечения зомби-жителя антидотом; 0 — не лечится (`ZombieVillagerCure`) |
| `outbreak:limb_data` | AttachmentType (LimbData, сериализуемый) | 1.4 — прочности шести частей тела, кровотечение, флаг предупреждения (`LimbData`); отсутствие данных = все части здоровы |
| `outbreak:medical_loot` | сериализатор GlobalLootModifier | Лекарства в сундуках структур (`MedicalLootModifier`) |
| `outbreak:nether_loot` | сериализатор GlobalLootModifier | Стержни ифрита в крепостях (`NetherLootModifier`) |
| `outbreak:outbreak` | CreativeModeTab | Вкладка Креатива мода: все предметы и яйца призыва (`CreativeTabContent`) |
| `outbreak:zombie_spawn` | DataComponentType | Содержимое яйца призыва: вид или носитель (`ZombieSpawn`) |

## Звуковые события (`OutbreakSounds.java`)

| ID | Категория | Файл (sounds.json) | Где используется |
|---|---|---|---|
| `outbreak:wave_siren` | hostile | `minecraft:event/raid/raidhorn_01` | Анонс начала волны |
| `outbreak:heartbeat` | player | `minecraft:mob/warden/heartbeat_1` | Симптом заражения (клиент) |
| `outbreak:screamer_shout` | hostile | `minecraft:entity/witch/throw1` | Крикун (screamer) |
| `outbreak:infected_growl` | hostile | `minecraft:mob/zombie/say1` | Рычание заражённых |
| `outbreak:boss_appear` | hostile | `minecraft:event/raid/raidhorn_02` | Появление босса |
| `outbreak:blood_moon_bell` | hostile | `minecraft:block/bell/bell_use01` | Кровавая луна |
| `outbreak:blue_moon_chime` | neutral | `minecraft:note/bell` | Голубая луна |
| `outbreak:horde_horn` | hostile | `minecraft:event/raid/raidhorn_03` | Орда |
| `outbreak:village_raid` | hostile | `minecraft:event/raid/raidhorn_04` | Рейд на деревню |
| `outbreak:denied` | block | `minecraft:mob/villager/no1` | Отказ действия |
| `outbreak:crate_alert` | hostile | `minecraft:block/bell/bell_use02` | Ящик с припасами |

Мод не добавляет собственных .ogg-файлов: все звуки ссылаются на ванильные (`assets/outbreak/sounds.json`).

## Виды зомби (data-driven, `data/outbreak/zombie_variants/`)

Обычные виды (weight > 0, попадают в пул спавна с указанной волны):

| ID | Волна | Здоровье | Скорость | Урон | Вес |
|---|---|---|---|---|---|
| `runner` | 3 | 10.0 | 0.4 | — | 10 |
| `brute` | 3 | 60.0 | 0.17 | 6.0 | 8 |
| `digger` | 4 | 20.0 (по умолчанию) | — | — | 8 |
| `spitter` | 4 | 16.0 | — | — | 8 |
| `screamer` | 5 | 14.0 | 0.26 | — | 8 |
| `foreman` | 5 | 24.0 | — | — | 8 |
| `climber` | 6 | 16.0 | 0.26 | — | 8 |
| `tracker` | 6 | 20.0 | — | — | 8 |
| `bomber` | 7 | 16.0 | 0.3 | — | 8 |
| `phantom` | 7 | 14.0 | 0.28 | — | 6 |
| `toxic` | 8 | 18.0 | — | — | 8 |
| `armadillo` | 8 | 40.0 | 0.2 | — | 8 |
| `mutant` | 9 | 50.0 | — | 8.0 | 8 |
| `queen` | 9 | 40.0 | 0.18 | — | 6 |

Боссы (weight 0, спавнятся только `BossSpawnHandler` на волнах 10, 20, 30…):

| ID | Волна | Здоровье | Скорость | Урон |
|---|---|---|---|---|
| `patient_zero` | 10 | 200.0 | 0.25 | 12.0 |
| `colossus` | 10 | 400.0 | 0.2 | 20.0 |
| `hive_queen` | 10 | 300.0 | 0.25 | 15.0 |
| `executioner` | 10 | 350.0 | 0.25 | 25.0 |
| `necromancer` | 10 | 280.0 | 0.23 | 18.0 |

Порядок круга боссов: `patient_zero` → `colossus` → `hive_queen` → `executioner` → `necromancer` (`BossSpawnHandler.BOSS_CYCLE`). Поля без значения в JSON наследуют ванильного зомби (20 HP, скорость 0.23).

## Реестры

Новых предметов, блоков и сущностей в 1.2.1 нет. Добавлены только тип урона (`data/outbreak/damage_type/infection.json`) и тег обхода брони — они живут в реестре `minecraft:damage_type`, а не в `DeferredRegister`.

## Типы урона

Собственные `ResourceKey<DamageType>` в `LimbDamageHandler` + JSON в `data/outbreak/damage_type/` (реестр `minecraft:damage_type`, не `DeferredRegister`):

| ID | Сообщение о смерти | Где используется |
|---|---|---|
| `outbreak:infection` | «умер от заражения» | Смерть от 3-й стадии заражения (обходит броню, неуязвимость режима не трогает) |
| `outbreak:head_trauma` | «погиб от черепно-мозговой травмы» | Мгновенная смерть при обнулении прочности головы (`limb.headBreakFatal`) |
| `outbreak:bleeding` | «истёк кровью» | Тик кровотечения сломанного торса (`limb.bleedIntervalSeconds`) |

## См. также

- [Зомби](About-Zombies) — описание видов для игроков
- [Креатив и вкладка мода](About-Creative-Tab) — вкладка и яйца призыва
- [Новый вид зомби](Dev-HowTo-Zombie-Variant) — как добавить вид
- [Каталог моделей и текстур](Ref-Model-Catalog) — все id и их PNG
- [Файлы данных](Ref-Data-Files) — где лежат текстуры и JSON

## Текстуры зомби

Текстуры не регистрируются через `DeferredRegister`: путь строится из id
(`textures/entity/infected_zombie/<id>.png`), поэтому это данные ресурсов, а
не реестр. Полный список id — в [каталоге](Ref-Model-Catalog).

| Что | Путь | Сколько |
|---|---|---|
| Основные текстуры | `assets/outbreak/textures/entity/infected_zombie/<id>.png` | 47 |
| Слои свечения | `…/<id>_glow.png` | 17 |
| Слои усиления | `…/<id>_empowered.png` | 5 |
| Всего PNG | текстуры + слои (47 + 17 + 5) | 69 |
| Гниль двойника | `assets/outbreak/textures/entity/zombie/double_rot.png` | 1 |

Выбор текстуры по id (двойник → босс → вид → origin → база) выполняет
`TextureRegistry`, проверку существования файла и откат к 1.0 —
`TextureFallback`.
