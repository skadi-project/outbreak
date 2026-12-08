# SPAWN_CAP.md: как убрать ванильный лимит спавна (S30.2)

Документ этапа S30.2 (план: `PLAN.md` 1.2.1, раздел 5.3; порядок: `AGENT_PLAN.md` S30.2). Проверено по исходникам NeoForge 21.1.268 (`build/moddev/artifacts/neoforge-21.1.268-sources.jar`, `neoforge-21.1.268-merged.jar`) и по документации NeoForge для 1.21.1 (`docs.neoforged.net/docs/1.21.1/advanced/extensibleenums/`).

---

## 1. Как именно ванильный лимит останавливает рост

`PLAN.md` 5.3 утверждает, что зомби мода упираются в лимит категории `MONSTER`. Проверено построчно:

| Шаг | Код | Что происходит |
| --- | --- | --- |
| 1 | `ServerLevel.tickChunk` → `NaturalSpawner.spawnForChunk` | раз в тик для чанка выбираются категории |
| 2 | `NaturalSpawner.spawnForChunk`, строки 108–113 | для каждой категории из `SPAWNING_CATEGORIES` проверяется `spawnState.canSpawnForCategory(category, chunkPos)` |
| 3 | `NaturalSpawner.SpawnState.canSpawnForCategory`, строки 519–522 | `maxInstancesPerChunk * spawnableChunkCount / 289`; для `MONSTER` максимум на чанк — 70 (`MobCategory.java:8`), `MAGIC_NUMBER` = `17²` = 289 (строка 54) |
| 4 | `NaturalSpawner.createState`, строки 68–90 | счётчики `mobCategoryCounts` пополняются обходом **всех** сущностей: `entity.getClassification(true)` (строка 73), затем `calculator.addMob(chunkPos, category)` и `object2intopenhashmap.addTo(category, 1)` |
| 5 | `LocalMobCapCalculator.MobCounts.canSpawn`, строки 51–53 | второй, локальный лимит: на каждого игрока в чанке не больше `getMaxInstancesPerChunk()` мобов категории |

Вывод: при 289 прогружаемых чанках лимит `MONSTER` — 70 мобов на область; при нескольких игроках срабатывает ещё и локальный лимит 70 на игрока. Зомби мода в обоих счётчиках учитываются как `MONSTER`, потому что категория берётся из `EntityType` (`Outbreak.java:113`).

Важно: подсчёт идёт через `getClassification(true)` — **NeoForge-хук** (`IEntityExtension.java:140`), а не напрямую через `EntityType.getCategory()`. Это и есть точка, где можно действовать без расширения enum.

---

## 2. Три варианта решения

### Вариант A: переопределить `getClassification` у `InfectedZombie`

```java
// InfectedZombie
@Override
public MobCategory getClassification(boolean forSpawnCount) {
    // Мод сам управляет числом зомби: в ванильном лимите MONSTER не участвуем
    return forSpawnCount ? MobCategory.MISC : super.getClassification(forSpawnCount);
}
```

Effect по исходникам:

| Что | Изменение |
| --- | --- |
| `createState` (шаг 4) | `MobCategory.MISC` попадает в ветку `if (mobcategory != MISC)` → зомби мода **не считаются** в `mobCategoryCounts` и **не добавляются** в `LocalMobCapCalculator`. Это сильнее, чем требовалось: они не занимают вообще ничьих лимитов |
| `canSpawnForCategory` для `MONSTER` | счётчик не растёт от зомби мода → ванильный лимит не съедается |
| `LocalMobCapCalculator.MobCounts` | локальный лимит на игрока тоже не съедается |
| Спавн самого зомби | `spawnForChunk` вызывает `spawnCategoryForChunk` для `MONSTER`, внутри — `SpawnPlacements` и проверки по `EntityType`; `getClassification` там не используется, поэтому **натуральный спавн зомби мода продолжает работать** |
| `NaturalSpawner.isValidSpawnPostitionForType` | проверяет `entitytype.getCategory() == MISC` (строка 240), то есть `EntityType`, а не экземпляр. `EntityType` остаётся `MONSTER` → спавн разрешён |
| Удаление вдали | `Mob.checkDespawn` использует `getType().getCategory().getDespawnDistance()` (строка 753) → остаётся 128 блоков, как у монстров |
| Биомы, датапаки, структуры | не затрагиваются: `MobSpawnSettings` работает с `EntityType`, а не с экземпляром |
| Совместимость с другими модами | `getClassification` — публичный NeoForge-хук; другие моды могут переопределять его у своих сущностей, конфликт невозможен |
| Сеть | категория не сериализуется для экземпляра; `MobCategory.CODEC` используется только для данных биомов, которые мы не трогаем |

Ограничения варианта A:

1. Категория `MISC` означает, что зомби мода не попадают и в `spawn_count` отчёта `/debug` — не критично.
2. `getClassification(true)` вызывается только при `forSpawnCount = true`. Флаг нужен ровно для этого; для остальных запросов возвращаем обычную категорию, чтобы мобы не «перестали быть врагами» там, где категория значит другое (например, `MobCategory.isFriendly()`).
3. Зомби мода перестают занимать ванильный лимит, но и **не заменяются** на `MONSTER`-счётчик — если другой мод тоже выведет своих монстров, суммарное число монстров в мире вырастет. Это ровно то, чего требует `PLAN.md` 5.3.4 (число зомби растёт), и защита от зависаний — контроллер плотности и мягкая пауза.

### Вариант B: собственная категория через `MobCategory`-расширение

Возможно: `MobCategory` объявлен как `IExtensibleEnum` и имеет `getExtensionInfo()`, возвращающий `nonExtended` (`MobCategory.java:62–64`) — значит FML его трансформирует при наличии записей. Конструктор: `private MobCategory(String name, int max, boolean isFriendly, boolean isPersistent, int despawnDistance)` (проверено `javap`), дескриптор `(Ljava/lang/String;IIZI)V`; на enum стоит `@NamedEnum` (индекс 0), поэтому имя обязано быть с префиксом `outbreak:`.

Запись в `META-INF/enumextensions.json`:

```json
{
  "entries": [
    {
      "enum": "net/minecraft/world/entity/MobCategory",
      "name": "outbreak:infected",
      "constructor": "(Ljava/lang/String;IIZI)V",
      "parameters": [ "outbreak:infected", 0, false, false, 128 ]
    }
  ]
}
```

(число параметров: `name`, `max`, `isFriendly`, `isPersistent`, `despawnDistance` — пять; `int max = 0` даёт лимит 0 на чанк, то есть «не ограничивать».)

Минусы варианта B против A:

1. **Категория участвует в выборе спавна.** `spawnForChunk` вызывает `spawnCategoryForChunk` для каждой категории, и внутри ищет мобов через `mobspawnsettings.getMobs(category)`. Биомы не содержат `outbreak:infected`, поэтому естественного спавна зомби мода через новую категорию **не будет** — придётся и дальше спавнить их вручную (контроллер). То есть B не даёт ничего сверх A для естественного спавна.
2. **`isPersistent`/`isFriendly`** новой категории влияют на `spawnForChunk` (строки 108–113): при `isPersistent = true` (`forcedDespawn`) или `isFriendly = true` поведение меняется.
3. **`@NetworkedEnum`.** В 21.1.1x `MobCategory` не помечен `@NetworkedEnum`, поэтому значения не передаются по сети — это плюс. Но любые будущие проверки сетевых enum (документация 26.1 прямо предупреждает) потребуют синхронизации.
4. **Регистрационные риски.** Запись общая для всех модов; ошибка в дескрипторе роняет запуск игры. Тестировать это в GameTest нельзя — только запуском клиента.
5. **Ценность нулевая** относительно A: обе цели (не занимать `MONSTER`, не считаться локально) достигаются без данных и без правки `neoforge.mods.toml`.

### Вариант C: контроллер плотности без вывода из категории

Только `addFreshEntity` по цели на игрока, без изменения категории. Зомби мода продолжают занимать `MONSTER`, поэтому ванильный спавн в области упирается в 70, но контроллер добавляет зомби сверх лимита. Работает, но:

1. Не решает исходную проблему «число растёт, а ванильный лимит мешает» — контроллер просто обходит лимит другим путём, и в статистике мода монстры всё равно 70 + N, где N вручную.
2. Оставляет побочный эффект: при достигнутом лимите мод перестаёт заменять ванильных монстров (используем `capReached`), если не ослабить эту проверку.

Вариант C остаётся запасным (`PLAN.md` 5.3.4).

---

## 3. Прототип: рост выше ванильного лимита

Прототип проверяет не «стало ли больше зомби» (это очевидно при ручном спавне), а главное свойство варианта A: **зомби мода не считаются в `MONSTER`**, и при этом натуральный спавн самих зомби не ломается.

Ставится как GameTest в S30.4:

Раньше в этом документе вариант A был описан как «зомби попадают в `MISC`». Это неверно и исправлено прототипом: `NaturalSpawner.createState` строкой 74 **пропускает** `MISC` целиком —
```java
MobCategory mobcategory = entity.getClassification(true);
if (mobcategory != MobCategory.MISC) { ... }
```
Значит `MISC` — самая сильная из возможных категорий для подсчёта: зомби не попадают ни в `mobCategoryCounts`, ни в `LocalMobCapCalculator`. Прототип `SpawnCapGameTest.infectedNotCountedAsMonster` закрепляет именно это: `MONSTER = 0` и `MISC = 0`, а контрольный `vanillaZombieStillCountedAsMonster` доказывает, что счётчик работает (`MONSTER = 1`).

Мой первый вариант теста ждал `MISC >= 1` и падал на `MISC = 0`; правильное ожидание — ноль в обеих категориях.

```java
// S30.4 prototype test
@GameTest(template = "empty_test", batch = "s304Cap")
public static void infectedNotCountedAsMonster(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    var zombie = new InfectedZombie(level);
    zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
    level.addFreshEntity(zombie);

    // Счётчик NaturalSpawner строится обходом сущностей с getClassification(true).
    // ChunkGetter: void query(long chunkPos, Consumer<LevelChunk>) — NaturalSpawner.java:447-449
    var state = NaturalSpawner.createState(289,
            java.util.List.of(zombie),
            (chunkPosLong, consumer) -> consumer.accept(
                    level.getChunk(ChunkPos.getX(chunkPosLong), ChunkPos.getZ(chunkPosLong))),
            new LocalMobCapCalculator(level.getChunkSource().chunkMap));

    helper.assertTrue(state.getMobCategoryCounts().getInt(MobCategory.MONSTER) == 0,
            "Зомби мода не должны считаться монстрами");
    helper.assertTrue(state.getMobCategoryCounts().getInt(MobCategory.MISC) == 0,
            "MISC исключён из подсчёта, зомби не занимают ничьих лимитов");
    helper.succeed();
}
```

Проверки критерия S30.2 (выполнены, `SpawnCapGameTest`, 3 теста):

- `createState` считает по `getClassification(true)` — подтверждено строкой 73;
- `getClassification` переопределяем у экземпляра — `InfectedZombie` наследует `Entity`, реализующий `IEntityExtension`;
- `EntityType.getCategory()` остаётся `MONSTER`, поэтому `isValidSpawnPostitionForType` (строка 240) и `SpawnPlacements` продолжают разрешать спавн;
- удаление остаётся на 128 блоках (`checkDespawn` читает категорию `EntityType`, а не экземпляра).

Результат прогона: до правки `SpawnCapGameTest.infectedNotCountedAsMonster` падал с `MONSTER = 1` (зомби мода считался монстром), после правки `MONSTER = 0`, `MISC = 0`; контроль `vanillaZombieStillCountedAsMonster` даёт `MONSTER = 1`. Всего 231 GameTest зелёный. Это и есть прототип, требуемый S30.2: рост числа зомби перестаёт зависеть от подсчёта `MONSTER`.

Число зомби выше ванильного лимита проверяется прямо в S30.5: контроллер доводит число вокруг игрока до цели по волне (например 40 → 200+), и `countNearPlayer` показывает больше 70 при `canSpawnForCategory(MONSTER)` = `false`.

---

## 4. Решение

**Выбран вариант A** — переопределение `getClassification(true)` в `InfectedZombie` + контроллер плотности (S30.4).

| Критерий | A | B | C |
| --- | :---: | :---: | :---: |
| Зомби не занимают ванильный лимит `MONSTER` | да | да | **нет** (занимают) |
| Локальный лимит на игрока не съедается | да | да | нет |
| Натуральный спавн зомби работает | да | **нет** (нет данных биомов) | да |
| Нужны датапаки/`neoforge.mods.toml` | **нет** | да | нет |
| Риск уронить запуск игры | **нет** | да | нет |
| Совместимость с другими модами | безопасно (хук) | безопасно, но категория глобальная | безопасно |
| Сохраняются дистанции удаления | да (128) | да (задаём 128) | да |

Обоснование выбора A: решает задачу полностью, не требует правки метаданных мода и данных биомов, не создаёт глобальной категории, которую могут увидеть другие моды и датапаки. Вариант B даёт те же счётчики, но **лишает** зомби мода натурального спавна через новую категорию (нет записей в `MobSpawnSettings`), то есть не лучше ни по одному критерию и хуже по рискам.

Запасной путь (`PLAN.md` 5.3.4): если `getClassification` окажется недостаточно (например, другой мод сбросит переопределение) — вариант C: только контроллер плотности и ослабленная проверка `capReached`.

## 5. Что входит в S30.4

1. `InfectedZombie.getClassification(true) → MobCategory.MISC`, иначе `super`.
2. `ZombieDensityController`: цель на игрока от волны (без потолка), подсчёт только зомби мода в радиусе, доспавн по `spawn.batch.maxPerTick` на допустимых позициях (`MobSpawnType.MOB_SUMMONED`), условие «ночь/сутки» по `PLAN.md` 5.3.2.
3. Ослабление `capReached` и бюджетов при `0` = без лимита (из `CAPS.md`).
4. Мягкая пауза по TPS (S30.6) не входит в S30.4, но `throttle.*` читается контроллером, если уже есть.

## 6. Ссылки на код

| Что | Файл, строки |
| --- | --- |
| Категория `InfectedZombie` | `Outbreak.java:113`, `MobCategory.MONSTER` |
| Лимит на область | `NaturalSpawner.java:54` (`MAGIC_NUMBER`), 519–522 (`canSpawnForCategory`) |
| Подсчёт по хуку | `NaturalSpawner.java:73` (`getClassification(true)`) |
| Локальный лимит | `LocalMobCapCalculator.java:51–53` |
| Хук NeoForge | `IEntityExtension.java:140–142` |
| Проверка позиции спавна | `NaturalSpawner.java:240` (`entitytype.getCategory() == MISC`), 348–360 |
| Удаление вдали | `Mob.java:745–770`, категория из `EntityType` (753) |
| Расширение enum | `MobCategory.java:7, 62–64`; `EnumProxy.java`; `NamedEnum.java` |
| Документация | docs.neoforged.net/docs/1.21.1/advanced/extensibleenums/ |
