# CAPS.md: инвентаризация ограничений числа зомби в 1.2.0

Документ этапа S30.1 (план: `PLAN.md` 1.2.1, раздел 5.1; порядок: `AGENT_PLAN.md` S30.1). Составлен по фактическому коду `dev-1.2.1` (база — 1.2.0). По каждому ограничению: где живёт, что делает, вердикт — **убрать**, **оставить** или **заменить**.

Обозначения вердиктов:
- **убрать** — верхний предел, который мешает росту числа зомби по плану 1.2.1;
- **оставить** — не предел числа, а защита от зависаний или ванильное поведение;
- **заменить** — предел остаётся как понятие, но реализация меняется (например, потолок формулы → целевая плотность).

---

## 1. Ключи конфига, влияющие на число зомби

| Ключ | Значение по умолчанию | Границы (`defineInRange`) | Где читается | Вердикт |
| --- | --- | --- | --- | --- |
| `maxZombiesPerPlayer` (`MAX_ZOMBIES_PER_PLAYER`) | 100 | **1 … 1000** | `ZombieCapHandler.capReached`, `NightCrowdHandler`, `HordeHandler`, `CommandHandler.info`, `Outbreak` (пакеты), `ZombieSyncPacket` | **убрать верхнюю границу**, нижняя 0; `0` = без лимита |
| `maxZombiesPerWorld` (`MAX_ZOMBIES_PER_WORLD`) | **0** (было 300) | 0 … `Integer.MAX_VALUE` | `ZombieCapHandler.capReached`, `NightCrowdHandler`, `HordeHandler`, `VillageRaidHandler`, `SupplyDropHandler`, `ZombieDensityController` | **умолчание изменено на 0** (без лимита): при 300 даже `cap 0` упирался в 300, и человек видел «не больше ~100 зомби». Лимит остался настраиваемым |
| `nightCrowdBase` | 10 | 1 … 100 | `NightCrowdHandler.crowdSizeFor` | оставить (размер толпы, не предел мира) |
| `nightCrowdPerWave` | 2 | 0 … 50 | `NightCrowdHandler.crowdSizeFor` | оставить (в комментарии есть отсылка на потолок — поправить текст) |
| `nightCrowdScaleMax` | 10.0 | 1 … 100 | `NightCrowdHandler.healthScaleFor/damageScaleFor` | оставить (это множитель здоровья, не число зомби) |
| `hordeBaseSize`, `hordePerWave` | 8 / 2 | 1 … 64, 0 … 16 | `HordeHandler.hordeSizeFor` | оставить, но убрать потолок по `maxZombiesPerPlayer` |
| `villageRaidBase`, `villageRaidPerWave` | 6 / 2 | 1 … 64, 0 … 16 | `VillageRaidHandler.raidSizeFor` | оставить, убрать потолок по `maxZombiesPerWorld` |
| `supplyCrowdCount` | 8 | 1 … 64 | `SupplyDropHandler` | оставить, убрать потолок по `maxZombiesPerWorld` |
| `spawnChance` | 5 | 0 … 100 | `MobReplacementHandler` | оставить (вероятность, не число) |

Новых ключей по плану добавляется пять: `limits.warnThreshold` (150), `spawn.batch.maxPerTick` (2), `throttle.enabled` (true), `throttle.minTps` (16), `throttle.resumeTps` (18).

---

## 2. Зажимы в коде (потолки формул)

| Место | Строка | Зажим | Что ограничивает | Вердикт |
| --- | --- | --- | --- | --- |
| `ZombieCapHandler.capReached` | 140 | `worldCount(level) >= MAX_ZOMBIES_PER_WORLD` | спавн при достижении лимита мира | **заменить**: при `0` проверка не выполняется |
| `ZombieCapHandler.capReached` | 143 | `Math.min(MAX_ZOMBIES_PER_PLAYER, perPlayerCap)` | двойной лимит: конфиг ∩ `/outbreak cap` | **заменить**: при `0` проверка не выполняется, `perPlayerCap` не дублирует конфиг |
| `ZombieCapHandler.setPerPlayerCap` | 40 | `Math.max(1, cap)` | `/outbreak cap` не может задать 0 | **заменить**: `Math.max(0, cap)` |
| `ZombieCapHandler.countNearPlayer` | 89 | радиус `128²` | подсчёт зомби «вокруг игрока» | оставить (совпадает с дистанцией тика мобов) |
| `NightCrowdHandler.crowdSizeFor` | 106 | `Math.min(size, MAX_ZOMBIES_PER_PLAYER)` | размер ночной толпы | **убрать** потолок (это предел формулы) |
| `NightCrowdHandler` бюджет | 148–152 | `Math.min(perPlayerBudget, worldBudget)` | сколько толпе можно заспавнить | **заменить**: при `0` бюджет бесконечен |
| `HordeHandler.hordeSizeFor` | 55 | `Math.min(size, MAX_ZOMBIES_PER_PLAYER)` | размер орды | **убрать** потолок |
| `HordeHandler` бюджет | 82–89 | `worldBudget - total` | сколько орде можно заспавнить | **заменить**: при `0` без ограничения |
| `VillageRaidHandler.raidSizeFor` | 75 | `Math.min(size, MAX_ZOMBIES_PER_WORLD)` | размер рейда | **убрать** потолок |
| `VillageRaidHandler` бюджет | 169–180 | `worldBudget` | сколько рейду можно заспавнить | **заменить** |
| `SupplyDropHandler` | 297 | `worldBudget` | сколько толпе у ящика можно заспавнить | **заменить** |
| `CommandHandler.cap` | 514–519 | `value < 1 \|\| value > 100` → отказ | **скрытый предел**, не из конфига | **убрать**: принимать значения ≥ 0 без верхней границы |
| `CommandHandler.capRange` | 346–352 | строит `1..100` для подсказок | список примеров `/outbreak cap` | **заменить**: примеры больше 100 |

Отдельно: `CommandHandler.cap` сейчас отклоняет всё вне 1–100 **до** записи в конфиг, поэтому даже значение 500, вписанное в TOML руками, не применяется через команду. Это и есть «второй предел», который план требует снять.

---

## 3. Ванильный лимит спавна

| Что | Значение в 1.21.1 | Механизм |
| --- | --- | --- |
| `MobCategory.MONSTER.getMaxInstancesPerChunk()` | 70 | `MobCategory.java:8` |
| Формула лимита на область | `maxInstancesPerChunk * spawnableChunkCount / 289` | `NaturalSpawner.SpawnState.canSpawnForCategory` (`NaturalSpawner.java:519–522`), `MAGIC_NUMBER = 17² = 289` |
| Подсчёт | `mobCategoryCounts` пополняется при каждом спавне | `SpawnState.afterSpawn`, строка 508 |
| Категория `InfectedZombie` | **`MobCategory.MONSTER`** | `Outbreak.java:113`: `EntityType.Builder.<InfectedZombie>of(InfectedZombie::new, MobCategory.MONSTER)` |

То есть при 289 прогружаемых чанках в области лимит 70 монстров; зомби мода входят в него наравне с ванильными. Это и есть упор, описанный в `PLAN.md` 5.3. Вердикт — **заменить** категорию или обойти контроллером плотности (решение S30.2).

---

## 4. Пути спавна зомби мода и где каждый ограничен

| Путь | Файл | Лимит мода | Ванильный лимит `MONSTER` | Удаление вдали (`checkDespawn`) | Условия спавна |
| --- | --- | --- | --- | --- | --- |
| Замена ванильных монстров | `MobReplacementHandler` | да: `capReached` (104, 127, 163, 310) | да: спавнится вместо ванильного моба | да (ванильное) | ванильные (свет, поверхность) |
| Заражение жителей и животных | `MobReplacementHandler`, `AntidoteHandler` | да: `capReached` | нет (превращение существующего) | да | рядом с игроком |
| Ночная толпа | `NightCrowdHandler` | да: бюджет на игрока и мир | **нет**: `addFreshEntity` напрямую | да | своя: кольцо вокруг игрока, ночь, волна 10+ |
| Орда (событие) | `HordeHandler` | да: `worldBudget` | **нет**: `addFreshEntity` напрямую | да | своя: кольцо 12–24 блока |
| Рейд на деревню | `VillageRaidHandler` | да: `worldBudget` | **нет**: `addFreshEntity` | да | своя: у деревни, ночь |
| Толпа у ящика | `SupplyDropHandler` | да: `worldBudget` | **нет**: `addFreshEntity` | да | своя: у ящика, таймер |
| Босс | `BossSpawnHandler` | нет | **нет**: прямой спавн | да | волна кратна 10 |
| `/outbreak summon`, яйцо, `/outbreak stress`, галерея | `CommandHandler`, `InfectedZombieEggItem`, `ModelGallery` | **нет** (`isCappedSpawnType` исключает `COMMAND`, `SPAWN_EGG`) | нет | у `summon`/`stress` — `setPersistenceRequired`, галерея — `setPersistenceRequired` | по команде |

Важно: пути мода, которые добавляют сущность через `addFreshEntity` (толпа, орда, рейд, ящик, босс), **не проходят** через `NaturalSpawner` и потому ванильным лимитом не ограничены — их ограничивает только `capReached` в собственных бюджетах. Проблема 5 относится не к ним, а к путям, которые идут через ванильный спавн: замена монстров и заражение в `FinalizeSpawnEvent`.

---

## 5. Удаление зомби вдали от игроков

| Что | Где | Вердикт |
| --- | --- | --- |
| `Mob.checkDespawn` | ваниль (`Mob.java:745`) | **оставить**: дистанция удаления берётся из категории (`getDespawnDistance`), для `MONSTER` — 128 блоков; это не лимит числа, а разгрузка памяти |
| `isPersistenceRequired` | `ModelGallery`, `/outbreak summon`, `/outbreak stress` | оставить (стенд и тестовые зомби не исчезают) |
| Собственное удаление по лимиту | — | **отсутствует**: мод нигде не удаляет зомби из-за числа |

Вывод для `PLAN.md` 5.1 («проверяем: зомби рядом с игроками не исчезают по лимиту»): мод не удаляет зомби по лимиту вообще; исчезновение возможно только по ванильному `checkDespawn` при удалении дальше 128 блоков, и это поведение менять не нужно.

---

## 6. HUD, команды и пакеты

| Место | Что показывает/передаёт | Вердикт |
| --- | --- | --- |
| `CommandHandler.info` (строка 483) | `Max zombies per player: <число>` | **заменить**: при `0` вывести `∞` |
| `CommandHandler.cap` | устанавливает лимит, отказывает вне 1–100 | **заменить**: ≥ 0 без верхней границы, при `0` сообщение «без лимита» |
| `ZombieSyncPacket` (`maxZombiesPerPlayer`) | передаёт лимит клиенту для HUD | **заменить**: передавать 0 как «без лимита», HUD рисует `∞` |
| `Outbreak.onPlayerLoggedIn`, `Outbreak.onLevelLoad` | отправляют `Config.MAX_ZOMBIES_PER_PLAYER` | заменить вместе с пакетом |
| HUD (`WaveHUDRenderer`, `ClientConfig.HUD_SHOW_CAP`) | показывает лимит | **заменить**: `∞` при 0 |

---

## 7. Тесты, использующие предельные значения

| Тест | Что проверяет | Влияние правки |
| --- | --- | --- |
| `InfectionDataGameTest` (несколько мест) | лимиты через `ZombieCapHandler`, `EventState.stop` | проверки чисел 100/300 должны остаться валидными (значения по умолчанию не меняются) |
| `Config`‑тесты | границы `defineInRange` | появятся новые тесты S30.3 на значения больше прежнего максимума |
| `CreativeTabGameTest`, `ZombieEggGameTest` | вкладка, яйца | не зависят от лимитов |

Ни один существующий тест не проверяет, что значение **свыше** 1000 отвергается, — значит расширение границ не ломает тесты. Это проверено поиском по `MAX_ZOMBIES` в тестах.

---

## 8. Итог: что убираем, что оставляем

**Убрать (верхние пределы):**
1. `maxZombiesPerPlayer` — верхняя граница 1000 (нижняя 0).
2. `maxZombiesPerWorld` — верхняя граница 1000 (нижняя 0).
3. Потолки формул `Math.min(..., MAX_ZOMBIES_PER_PLAYER/PER_WORLD)` в `NightCrowdHandler`, `HordeHandler`, `VillageRaidHandler`, `SupplyDropHandler`.
4. Скрытый предел 1–100 в `CommandHandler.cap` и список примеров `capRange`.

**Оставить (не пределы числа):**
1. `nightCrowdScaleMax`, `bossEnhancedMultiplier`, потолки здоровья/урона (защита от переполнения).
2. Радиус подсчёта 128 блоков.
3. `setPersistenceRequired` у стенда, `/outbreak summon`, `/outbreak stress`.
4. Ванильный `checkDespawn` (разгрузка памяти, не лимит числа).
5. `isCappedSpawnType` для командных спавнов.

**Заменить:**
1. Семантику `0` = «без лимита» во всех проверках и в HUD (`∞`).
2. Потолки бюджетов спавна: при `0` — без ограничения.
3. Категорию спавна `InfectedZombie` (решение S30.2) либо обход контроллером плотности.

Следующий шаг — S30.2: `docs/_meta/fixes/SPAWN_CAP.md` о механизме `NaturalSpawner`, расширении `MobCategory` в NeoForge 21.1.x и выборе варианта.
