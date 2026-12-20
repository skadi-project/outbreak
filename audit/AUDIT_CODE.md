# Реестр ревизии кода Outbreak 1.5.0 (`src/`) — S77.2, обновляется в S79

Дата создания: 2026-12-20 · База: 1.4.4 (`49b2821`) · Область: `src/main/java`, `src/main/resources`, `src/test`, а также проверка `build.gradle`/`gradle.properties` и вспомогательных `scripts/*.py` (кроме неизменяемого `scripts/progress.py`).

## 1. Цель и правила

- Ревизия `src/` — отдельный этап S79: проверка **логики**, **синтаксиса/компиляции**, **возможных багов**, безопасности/валидации, персистентности/старых миров, производительности и поиск **безопасных упрощений** для разработчиков без вреда поведению и производительности.
- Сначала фиксируются факты и находки (S79.1), затем исправляются подтверждённые P0–P2 с регрессионными тестами (S79.2), затем применяются только безопасные S-упрощения и проверяется регрессия (S79.3).
- Не считать дефектом неподтверждённое подозрение. Каждая находка: ID, тяжесть/категория, `file:line`, суть, как подтверждена, решение, задача.
- Не менять баланс/контент/идентификаторы/форматы данных без подтверждённого дефекта; новые числа — в конфиг с безопасным умолчанием; старые миры 1.0.0–1.4.4 должны открываться.
- P3/отклонённые упрощения записываются в `TODO.md`/журнал; рискованные упрощения (горячие пути, сериализация, порядок событий) отклоняются с причиной.

## 2. Тяжесть и категории

| Код | Значение | Решение |
|---|---|---|
| P0 | вылет/зависание сервера/клиента, потеря данных, обход прав оператора, уязвимость в мультиплеере | исправить в S79.2, регрессионный тест |
| P1 | подтверждённая ошибка логики относительно PLAN/документации, неверная персистентность, утечка/крит. нагрузка | исправить в S79.2, регрессионный тест |
| P2 | локальная ошибка/крайний случай, неверная валидация, нестабильный тест, мелкое расхождение кода и комментария | исправить в S79.2 или обоснованно отложить |
| P3 | стиль, мёртвый код, дубли/устаревшие комментарии без влияния на поведение | кандидат в S79.3 или `TODO.md` |
| S | упрощение для разработчиков без изменения поведения и без ухудшения производительности | применить в S79.3, если безопасно; иначе отклонить с причиной |

## 3. Обязательный чек-лист S79.1 (покрыть все пункты)

1. **Синтаксис и сборка:** `./gradlew clean build`, `./gradlew test`, предупреждения компилятора/лога сборки, недостижимый/мёртвый код, неиспользуемые импорты/поля/методы (не удалять нужное для API/сериализации).
2. **Логика:** состояния и переходы (`WaveState`, `EventState`, `InfectionData`, `LimbData`, `VillageRaidHandler`/`Raid`, `SupplyCrateBlockEntity`), порядок событий и отмена (`EntityJoinLevelEvent`, `LivingDamageEvent`, `ServerTickEvent`), деление на ноль/переполнения/`clamp`, случайность/границы, `null` без мира/игрока/сущности, смерть/выключение/перезагрузка.
3. **Возможные баги и безопасность:** права команд (`/outbreak` — permission 2, `/outbreakstate` — только себя, без изменения мира), разбор id/списков конфига с пропуском неизвестных без падения, декодирование пакетов (длины/диапазоны, только сервер→клиент), недоверие клиентским данным, отсутствие утечки клиентских классов на сервере, кривой/старый NBT.
4. **Персистентность и совместимость:** NBT вложений и `SavedData`, миграции (события в тиках и `-1`, `limb_data`, старые `PERMANENT` дебаффы), перезапуск мира/сервера, второй игрок, смерть/телепорт/смена измерения; идентификаторы ресурсов не меняются.
5. **Производительность (правило 6):** радиус/частота/кэш сканов сущностей/блоков/POI, отсутствие полного перебора каждый тик без гейтов, пакеты только при изменении, статические коллекции/`WeakHashMap` не растут бесконечно и чистятся при остановке сервера, тик-обработчики не сканируют здоровых игроков/пустые миры.
6. **Архитектура:** серверная логика на сервере, клиентские классы только в клиентских путях (`test_compat.py` должен проходить после S79.2), API 1.21.1/NeoForge 21.1.268 только существующие (сверка по исходникам/`javap`), понятность разделения клиент/сервер/данные.
7. **Упрощения (S):** дубли/длинные методы/лишние обёртки/неочевидные имена/повторяющиеся регистрации; критерий — поведение и идентификаторы те же, нет новых аллокаций/сканов/тиков в горячих путях, читаемость/сопровождаемость лучше.
8. **Тесты:** регрессионный тест на каждый дефект; «падает без фикса — проходит с фиксом» где применимо; число тестов не уменьшается; нестабильные тесты укрепляются; упрощения подтверждаются тестами/двумя прогонами GameTest/сравнением нагрузки с базой S77.1.

## 4. Исходные факты S77.1 (2026-12-20)

| Что | Факт | Куда отнесено |
|---|---|---|
| Сборка | `./gradlew clean build` — BUILD SUCCESSFUL; `Config.java:20` — `@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD)` deprecated for removal (2 warning); `LimbEffectGameTest.java` unchecked/unsafe; `compileTestJava` warning `unknown enum constant Bus.MOD` | кандидат P2/P3 (проверить API NeoForge 21.1.268 и исправить аннотацию/место регистрации в S79.2, если безопасно) |
| Юнит-тесты | 36 тестов, 0 падений, 15 skipped (рефлексивные тесты конфига без NeoForge в classpath — историческое поведение) | проверить, можно ли восстановить/осознанно оставить skipped (P3) |
| GameTest | 460 тестов: 459 прошло, 1 упал: `HordeFogGameTest.daytimeHordeStartsWithOneBudgetedBatch` (`s573DaytimeHorde`, строка 61) — «Horde test arena must be ticking entities: [326769, -434836]» | P1/P2 (нестабильный/сломанный тест, повторение известной проблемы S57.3 «horde-test-chunk-visibility»; разобрать и укрепить в S79.2/S79.3) |
| `test_compat.py` | FAIL: `LimbHUDState.java` импортирует `net.minecraft.client.Minecraft`, но правило `CLIENT_BY_NAME` (`HUD\.java$`) не считает его клиентским (`HUDState.java`) | P2: либо уточнить правило/переименовать/явно пометить клиентский класс (не ломая сервер и API) в S79.2 |
| `creative_inventory.py check` | FAIL: в `docs/_meta/creative/INVENTORY.md` нет `outbreak:splint` и 8 носителей (bee…wolf); в коде 11 предметов/блоков, 14 видов, 5 боссов, 25 носителей | документация/генератор каталога — исправить в S80.2; код не менять без причины |
| `docs_check.py` | 0 ошибок, 63 stale, 11 предупреждений | S80 |

## 5. Начальные подозрения для проверки (подтвердить или опровергнуть в S79.1)

| ID-заготовка | Область | Что проверить | Статус |
|---|---|---|---|
| H-01 | Сеть | `LimbSyncPacket`, `WaveSyncPacket`, `ZombieSyncPacket`, `EventSyncPacket`, `InfectionSyncPacket`: валидация/границы декодирования, безопасность обработчиков на клиенте, отсутствие клиентских классов в общих пакетах | проверено (S79.1) |
| H-02 | Команды | `CommandHandler`: все ветки прав (permission 2), `/outbreakstate` только self, диапазоны/переполнения `wave/day/cap/limbs hurt|heal`, селекторы, консоль | проверено (S79.1) |
| H-03 | Память/потоки | `MobReplacementHandler.PENDING`, `ExistingMobReplacer` (`world.getEntities().getAll()`), `EventState`, `WeakHashMap` в пакетах: частота, очистка при остановке сервера, утечки, серверный поток | проверено (S79.1) |
| H-04 | Конфиг | `Config`/`ClientConfig`: списки id/enum, границы/умолчания, неизвестные значения; сверка с документацией | проверено (S79.1) |
| H-05 | Тяжёлые системы | `ZombieDensityController`, `BossSpawnHandler`, `NightCrowdHandler`, `SupplyDropHandler`, `RemoteVillageInfection`, `VillageRaidHandler`, `VanillaRaidSuppression`: лимиты, частоты, граничные условия | проверено (S79.1) |
| H-06 | Персистентность | `EventState` (`type:start:ticks`, миграция `-1`), `LimbData` пересчёт максимумов, `InfectionData` старые `PERMANENT`, `SupplyCrateBlockEntity` | проверено (S79.1) |
| H-07 | Ошибки/логи | `TextureFallback`, `EggColors`, `ZombieVariants`: битые JSON, отсутствующие файлы, спам в лог, устойчивость | проверено (S79.1) |
| H-08 | Клиент/сервер | `LimbHUDState`/`LimbHUD`/`LimbSyncPacket`, `test_compat.py`; клиентские классы не грузятся на сервере | FAIL test_compat зафиксирован; проверить в S79.2 |
| H-09 | Упрощения | Дубли/длинные методы/устаревшие комментарии/неиспользуемый код в `src/`; безопасность изменений для горячих путей | проверено (S79.1) |

## 6. Находки S79.1 (2026-12-20)

Проверены все 177 Java-файлов `src/` по областям из приложения A, 162 файла ресурсов, `build.gradle`, `gradle.properties` и вспомогательные `scripts/*.py`. Ниже подтверждённые находки; подозрения без подтверждения перечислены в разделе 5 и не считаются дефектами.

| ID | Тяжесть | Файл:строка | Суть | Подтверждение | Решение | Задача |
|---|---|---|---|---|---|---|
| F01 | P2 | `Config.java:683-684` | В `supplyBonusItems` по умолчанию указан несуществующий id `minecraft:seeds`; в 1.21.1 есть только `minecraft:wheat_seeds`, а код молча пропускает неизвестный id — в пуле по умолчанию 5 рабочих предметов вместо 6, документация (`Ref-Config`, `Config-Server`) уже обещает `wheat_seeds` | Сверка с `Items.java` (нет `SEEDS`), `SupplyDropHandler.java:235-247` фильтрует AIR/неизвестные; `SupplyDropGameTest.supplyLootConfigDefaults` проверяет только размер 6 | Исправлено (S79.2): дефолт `minecraft:wheat_seeds`, тест `AuditFixesGameTest.bonusDefaultsUseValidWheatSeeds` + `SupplyDropGameTest` | S79.2 |
| F02 | P2 | `Config.java:835-848` | `villageInfectedHelmetItem()` возвращает один и тот же кэшированный mutable `ItemStack`; `MobReplacementHandler.java:423` и `VillageRaidHandler.java:354` передают его в `setItemSlot` разным зомби — возможна общая мутация стека/экипировки; также нет явной проверки `ResourceLocation.tryParse(id) == null` | `Config.java:832,835-848`; `MobReplacementHandler.maybeEquipVillageHelmet`, `VillageRaidHandler.spawnRaid`; `Entity.spawnAtLocation`/экипировка используют переданный стек без копии | Исправлено (S79.2): `.copy()` + guard null; тест `AuditFixesGameTest.villageHelmetStacksAreIndependentCopies` | S79.2 |
| F03 | P2 | `MedicalItemEffects.java:144`, `PlayerDebuffHandler.java:196` | `ResourceLocation.parse(entry.effectId())` бросает исключение на повреждённом/несовместимом id дебаффа из старого NBT/сохранения — лечение бинтом/аптечкой или наложение дебаффа могут упасть | `ResourceLocation.parse` (строгий) vs `InfectionData.deserializeNBT` (хранит любую строку); код `removeDebuff`/`applyDebuff` | Исправлено (S79.2): `tryParse` + WarnOnce; тест `AuditFixesGameTest.malformedDebuffIdDoesNotCrash` | S79.2 |
| F04 | P2 | `StorageIndex.java:61-64` | Для записи `#тег` в `storageBlocks` `ResourceLocation.tryParse` может вернуть `null`, после чего `TagKey.create(..., null)` и `state.is(tag)` работают с некорректным ключом (риск NPE/неверного поиска) | `StorageIndex.isStorageId` строки 59-68; `TagKey.create` не проверяет null (`TagKey.java:35-37`) | Исправлено (S79.2): guard null для #тега; тест `AuditFixesGameTest.invalidStorageTagDoesNotCrash` | S79.2 |
| F05 | P2 | `scripts/test_compat.py:26-27` | Тест разделения клиента/сервера падает на `LimbHUDState.java`: класс клиентский (`import net.minecraft.client.Minecraft`, вызывается только из клиентской ветки/HUD), но regex `CLIENT_BY_NAME` не матчит `HUDState.java`; базовый FAIL S77.1 | `python3 scripts/test_compat.py` — FAIL; `LimbHUDState.java:3,17-20`; `LimbHUD.java` использует его только на клиенте | Исправлено (S79.2): regex `HUD(?:State)?`; `python3 scripts/test_compat.py` — OK (4 tests) | S79.2 |
| F06 | P2 | `HordeFogGameTest.java:39-62` | Базовый прогон S77.1: `daytimeHordestartswithonebudgetedbatch` упал по таймауту 300 тиков («Horde test arena must be ticking entities»); при таймауте `thenExecute` не выполняется и `setChunkForced(false)` не вызывается — 25 чанков остаютсяforced, что совпало с зависанием сохранения на остановке GameTest-сервера | Лог `/tmp/s771_gametest.log` (460 тестов, 1 fail); `HordeFogGameTest.java:39-62` — finally только внутри thenExecute; журнал S57.3 о таком же флейке | Исправлено (S79.2/S79.3): после двух флейков (7x7 на координатах +512 всё равно не успевал за таймаут) тест перенесён на чанк самой тестовой структуры (уже ENTITY_TICKING), кольцо орды задаётся минимальными значениями конфига 8/1 (8–9 блоков) с восстановлением в finally; forced-чанки и ожидание 49 чанков убраны | S79.2/S79.3 |
| F07 | P2 | `MedicalInterruptHandler.java:25-35`, `Config.java:307-309` | Ключ `interruptUseOnMovement` объявлен и документирован (`Ref-Config`, `Config-Server`), но нигде не читается — прерывание по движению не реализовано (PLAN S5.3: «при движении или уроне», по умолчанию только урон) | Grep по `src/main`: `USE_INTERRUPT_ON_MOVEMENT` только в `Config`; `MedicalInterruptHandler` слушает только урон | Исправлено (S79.2): `MedicalInterruptHandler.onPlayerTickPost`, ключ включается; тест `AuditFixesGameTest.movementInterruptsMedicalUseWhenEnabled` | S79.2 |
| F08 | P2 | `ZombieVariants.java:42,66-82`, `Config.java:406-408` | Ключ `variantWeightScale` объявлен и документирован, но не используется в `pick`/`availableAt`; изменение значения не влияет на выбор вида | Grep по `src/main`: `VARIANT_WEIGHT_SCALE` только в `Config`; `ZombieVariants.pick` использует `variant.weight()` напрямую | Исправлено (S79.2): `ZombieVariants.pick` учитывает `VARIANT_WEIGHT_SCALE`; тест `AuditFixesGameTest.variantWeightScaleAffectsPick` | S79.2 |
| F09 | P2 | `SupplyDropHandler.java:199-212` | Ключи `supplyMedWeight` (используется только как `>0`), `supplyFoodWeight` и `supplyBonusWeight` фактически не влияют на случайный лут, хотя объявлены и описаны как веса пулов; при этом `supplyBonusItems`/`supplyBonusWeight` в PLAN 1.4.4 заданы без точного алгоритма распределения (менять баланс без решения нельзя) | `SupplyDropHandler.buildCrateLoot`: `medWeight > 0` в `bandageBias`, `FOOD_WEIGHT`/`BONUS_WEIGHT` не читаются; `SupplyDropGameTest` проверяет только дефолты | Исправлено в S81.2 по решению владельца: формула F09 (N=medItems+foodItems; лекарств = clamp(floor(N*medW/(medW+foodW)),1,N-1); бонус = clamp(round(chance*bonusW/2),0,100)); тест `SupplyDropGameTest.randomModeWeightFormula`; документация обновлена | S81.2 |
| F10 | P2 | `BossSpawnHandler.java:291-294` | При `bossSerumDropCount`/`bossNetherStarDropCount` > 1 один и тот же `ItemStack` передаётся в `spawnAtLocation` несколько раз; ванильный `Entity.spawnAtLocation` кладёт переданный стек в `ItemEntity` без копии — две сущности делят один стек | `BossSpawnHandler.dropTrophy`; `Entity.java` (spawnAtLocation → `new ItemEntity(..., stack)`); диапазон конфига 0..64 | Исправлено (S79.2): `stack.copy()` в `dropTrophy`; тест `AuditFixesGameTest.bossTrophyDropsUseIndependentStacks` | S79.2 |
| F11 | P3 | `OutbreakStateReset.java:47-71` | `resetAll()` не очищает `MobReplacementHandler.PENDING`, кэш `LimbSyncPacket.LAST_SENT` и `PerformanceBudget.REPATH_USAGE`; возможны ссылки на старые сущности/данные между мирами в одном JVM | Grep: методы очистки есть у `MobReplacementHandler`/`LimbSyncPacket`, но не вызываются из `OutbreakStateReset` | Исправлено (S79.3): очистка добавлена в `resetAll()`, `PerformanceBudget.resetForTests()`; тест `AuditFixesGameTest.resetAllClearsStaticQueues` | S79.3 |
| F12 | P3 | `ZombieVariants.java:42,108-118`, `Outbreak.java:18,100-102`, `LimbHUD.java:103` | Мёртвое поле `cumulativeWeights`, неиспользуемые импорты (`JsonOps`, `ContextAwareReloadListener` в `ZombieVariants`; дубль импорта `DeferredHolder` и склеенная строка в `Outbreak`), устаревший комментарий `HEIGHT()`/ROWS в `LimbHUD`, лишние проверки/условия в нескольких классах | `grep`/`javac`/чтение; `cumulativeWeights` не читается нигде; комментарии не совпадают с константами | Исправлено (S79.3): S01/S02/S03/S04 — удалены мёртвое поле/импорты, исправлены формат и комментарии, гейт частоты ночной толпы раз в секунду; поведение не менялось | S79.3 |
| F13 | P3 | `Config.java:20` | `@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD)` — `Bus` deprecated for removal с 1.21.1 (2 предупреждения компилятора); FML 4.0.45 сам направляет слушателей по типу события (`IModBusEvent`), атрибут `bus` не нужен | `loader-4.0.45`: `EventBusSubscriber$Bus` помечен `@Deprecated(forRemoval=true, since="1.21.1")`; `AutomaticEventSubscriber` проверяет `IModBusEvent`; `ModConfigEvent` — mod-bus событие | Исправлено (S79.2): `@EventBusSubscriber(modid=...)`; предупреждения компилятора исчезли; сборка зелёная | S79.2 |
| F14 | P2 | `EventState.java:257` | Условие `start == START_UNKNOWN || start < 0` считает legacy-маркером любой отрицательный старт: при малом `gameTime` (ранний мир/тесты) сдвиг старта на 86400 тиков назад даёт отрицательный `start`, и событие не заканчивается (`onNewDay` сбрасывает старт на now). В S79.2 два теста событий упали именно из-за этого (в S77.1 прогон шёл 14 мин, `gameTime` был больше 86408) | Лог S79.2: `onnewdayticksduration`, `restoredeventstatusdoesnotadvanceduration`; `EventState.java:257-261`; тесты `EventSchedulerGameTest` | Исправлено (S79.2): legacy только `start == START_UNKNOWN` (`-1`); существующие тесты событий покрывают | S79.2 |

### 5.1. Подтверждённые гипотезы/проверенные области

- H-01 (пакеты): все пять пакетов `playToClient`; ручной decode `LimbSyncPacket` фиксированного размера `Limb.COUNT`; числовые поля на клиенте зажимаются; серверных обработчиков клиентских данных нет — P0/P1 не подтверждены.
- H-02 (команды): `/outbreak` требует permission 2; `/outbreakstate` `requires(true)` и работает только с `source.getPlayer()`, аргументов цели нет; диапазоны аргументов ограничены (`integer(0)`, `1..1000`, stage 0..3); переполнения/обход прав не подтверждены (остаётся тест на сервере).
- H-03 (память): очереди `PENDING`, `PENDING_CHUNKS`, `PENDING_CROWD` очищаются в `resetForTests`/`resetAll` (кроме F11); `WeakHashMap` ограничен игроками; критичных утечек не подтверждено.
- H-04 (конфиг): найдены F01, F07, F08, F09 (неиспользуемые/неверные ключи); остальные списки/диапазоны проверяются в S80 документацией.
- H-05 (тяжёлые системы): сканы в основном гейтятся раз в секунду/на волну; `BloodMoonHandler`/`BlueMoonHandler` обходят `AABB.INFINITE` раз в секунду в ночь события и `VanillaRaidSuppression` — большой sweep раз в секунду; это осознанные компромиссы, отмечены как кандидаты оптимизации S79.3, не P0.
- H-06 (персистентность): форматы `EventState`/`LimbData`/`InfectionData` устойчивы к пустому/битому NBT (есть тесты `s117Errors`), кроме F03/F04 (некорректные строковые id); старые миры грузятся.
- H-07 (ошибки/логи): `TextureFallback`, `EggColors`, `ZombieVariants` ловят ошибки и используют `WarnOnce`/кеш; исключений в лог-путях не подтверждено.
- H-08 (клиент/сервер): F05; отдельных утечек клиентских классов в общие, кроме ложного negatives теста, не найдено.
- H-09 (упрощения): F12 и список ниже.

## 7. Кандидаты на упрощение S79.3

| ID | Файл:строка | Что упростить | Риск для поведения/производительности | Решение |
|---|---|---|---|---|
| S01 | `ZombieVariants.java:42,108-118` | Удалить мёртвое поле `cumulativeWeights` и неиспользуемые импорты; не менять публичный API | Нет (поле не читается) | Применено (S79.3) |
| S02 | `Outbreak.java:18,100-102` | Убрать дубль импорта `DeferredHolder`, разнести два объявления в строке 100-101, удалить неиспользуемые импорты (проверить по компилятору) | Нет | Применено (S79.3) |
| S03 | `LimbHUD.java:103` | Исправить комментарий `HEIGHT()` (8 рядов, а не 6) и привести константы/комментарии в соответствие | Нет | Применено (S79.3) |
| S04 | `NightCrowdHandler.java:42-52` | Гейт `crowdDue` работает каждый тик; можно проверять раз в секунду (как остальные) — поведение спавна не меняется (ночь/ключ ночи) | Низкий; проверить тестами ночной толпы | Применено (S79.3): проверка раз в 20 тиков; тесты зелёные |
| S05 | `OutbreakStateReset.java:47-71` | Централизовать очистку (добавить F11), без изменения поведения | Нет | Применено (S79.3) |
| S06 | `VariantAbilities.java:340-370` | Вывести `LAST_ACTION` на `WeakHashMap`/очистку по UUID вместо `clear()` при >1024, чтобы не сбрасывать кулдауны всех зомби | Средний (меняет частоту способностей при >1024 ключах) | Отклонено: менять поведение способностей без необходимости в 1.5.0 не будем |

## 8. Результаты проверок S79.2/S79.3

| Проверка | Дата | Результат | Команда/условие |
|---|---|---|---|
| Базовая линия S77.1 | 2026-12-20 | build OK; unit 36/0/15; GameTest 460 (1 fail — флейк); test_compat FAIL; creative_inventory FAIL | см. PROGRESS «Окружение» |
| S79.1 аудит | 2026-12-20 | 177 Java-файлов, 162 ресурса, build.gradle/скрипты; найдено F01–F12 (P2: F01–F10, P3: F11–F12), проверено H-01..H-09 | чтение кода, grep, сверка с исходниками 1.21.1, лог GameTest S77.1 |
| S79.2 исправления | 2026-12-20 | `./gradlew build` BUILD SUCCESSFUL; `./gradlew runGameTestServer` — **All 467 required tests passed** (5.64 мин тесты; сохранение мира ~13 мин, общий BUILD SUCCESSFUL 18m39s); `python3 scripts/test_compat.py` — OK (4 tests); исправлены F01–F08, F10, F13, F14 + регрессионные тесты `AuditFixesGameTest` (батч s79Audit) и обновлённые `SupplyDropGameTest`/`HordeFogGameTest`; F09 отложено (audit/TODO.md, «Решения и допущения») | build/test/GameTest/test_compat; первый прогон 467 (5 fail) выявил F14 и необходимость 7x7 соседей в F06 — исправлено, повторный прогон 467/467 |
| S79.3 упрощения/регрессия | 2026-12-20 | `./gradlew build` BUILD SUCCESSFUL; `python3 scripts/test_compat.py` 4/4 OK; `python3 scripts/test_zombie_textures.py` 46/46 OK; `./gradlew runGameTestServer` — **All 468 required tests passed** (тесты 15.00 с; общий BUILD SUCCESSFUL 17m07s — сохранение тестового мира); F11/S01–S05 применены (`OutbreakStateReset` чистит PENDING/кэш/PerformanceBudget, удалены мёртвые импорты/поле, исправлены комментарии, `NightCrowdHandler` раз в секунду), S06 отклонён; HordeFogGameTest(F06) перенесён на чанк тестовой структуры без forced-чанков; старые форматы NBT и персистентность покрыты GameTest (`s117Errors`, `s41Data` и др.), GameTestServer — серверная проверка; полноценный мультиплеер/2 клиента — приёмка S81.2 | build + test_compat + test_zombie_textures + полный GameTest 468/468; до этого в S79.2 был прогон 467/467; поведение/идентификаторы не менялись |

## Приложение A. Полный перечень Java-файлов `src/` (177 файлов)

| Область | Файлов | Строк |
|---|---:|---:|
| Волны, спавн, лимиты, орда | 58 | 12354 |
| Заражённые, виды, носители, ИИ | 36 | 5971 |
| Конфиг, ядро, команды, защита | 11 | 2885 |
| Миксины/клиент | 3 | 71 |
| Прочее/утилиты | 8 | 1985 |
| Сеть и пакеты | 6 | 503 |
| События и ящик с припасами | 29 | 5617 |
| Тесты (прочие/юнит) | 2 | 227 |
| Части тела, лечение, медицина | 24 | 4574 |

| Файл | Строк | Область |
|---|---:|---|
| `src/main/java/com/skadiproject/outbreak/AbilityState.java` | 47 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/AbilityStateGameTest.java` | 144 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/AntidoteCureGameTest.java` | 402 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/AntidoteHandler.java` | 254 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/AntisepticItem.java` | 32 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/BloodMoonGameTest.java` | 209 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/BloodMoonHandler.java` | 215 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/BlueMoonGameTest.java` | 262 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/BlueMoonHandler.java` | 192 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/BossSerumGlintGameTest.java` | 70 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/BossSpawnHandler.java` | 323 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/CapAccuracyGameTest.java` | 189 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/CapEnforcementGameTest.java` | 135 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/CarrierGrammar.java` | 50 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/CarrierGrammarGameTest.java` | 124 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ClientConfig.java` | 84 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java` | 204 | Прочее/утилиты |
| `src/main/java/com/skadiproject/outbreak/CommandHandler.java` | 1117 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/Config.java` | 849 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/CreativeBehaviorGameTest.java` | 83 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/CreativeProtectionGameTest.java` | 289 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/CreativeTabContent.java` | 128 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/CreativeTabGameTest.java` | 206 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/DebugLogListener.java` | 23 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/DimensionConfigGameTest.java` | 106 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/EggClient.java` | 23 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/EggColors.java` | 119 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/EggErrorGameTest.java` | 173 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/EndBlockGameTest.java` | 100 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/EndBlockHandler.java` | 84 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ErrorHandlingGameTest.java` | 143 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/ErrorRecoveryGameTest.java` | 148 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/EventClientHandler.java` | 130 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/EventClientState.java` | 41 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/EventSchedulerGameTest.java` | 275 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/EventState.java` | 389 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/EventStateWorldGameTest.java` | 172 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java` | 92 | Сеть и пакеты |
| `src/main/java/com/skadiproject/outbreak/ExistingMobReplacer.java` | 100 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/HealthHazard.java` | 24 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/HordeFogGameTest.java` | 285 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/HordeHandler.java` | 206 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ImmunityCommandGameTest.java` | 120 | Тесты (прочие/юнит) |
| `src/main/java/com/skadiproject/outbreak/ImmunityInheritanceHandler.java` | 45 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/InfectedDrops.java` | 155 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/InfectedDropsGameTest.java` | 376 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/InfectedNameGameTest.java` | 97 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/InfectedVariantsGameTest.java` | 167 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java` | 49 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/InfectedZombieEggItem.java` | 185 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/InfectedZombieRenderer.java` | 95 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/InfectedZombieVillagerRenderer.java` | 35 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/InfectionData.java` | 179 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/InfectionDataGameTest.java` | 2738 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/InfectionImmunity.java` | 56 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/InfectionImmunityGameTest.java` | 265 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/InfectionSymptomsHandler.java` | 207 | Прочее/утилиты |
| `src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java` | 101 | Сеть и пакеты |
| `src/main/java/com/skadiproject/outbreak/LeatherRecipeGameTest.java` | 146 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/Limb.java` | 76 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbCommandGameTest.java` | 136 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbDamageGameTest.java` | 229 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java` | 339 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbData.java` | 250 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbDataGameTest.java` | 272 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbEffectGameTest.java` | 469 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java` | 283 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbHUD.java` | 153 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbHUDState.java` | 74 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbMedicalGameTest.java` | 366 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbSyncGameTest.java` | 121 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java` | 151 | Сеть и пакеты |
| `src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java` | 136 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/MedicalDebuffGameTest.java` | 154 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/MedicalInterruptHandler.java` | 41 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/MedicalItem.java` | 260 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/MedicalItemEffects.java` | 152 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/MedicalLootGameTest.java` | 209 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/MedicalLootModifier.java` | 57 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/MobOrigins.java` | 136 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/MobOriginsGameTest.java` | 52 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/MobReplacementGameTest.java` | 627 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/MobReplacementHandler.java` | 549 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/MobReplacementUnderCapGameTest.java` | 280 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ModelGallery.java` | 212 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/ModelGalleryGameTest.java` | 132 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/NaturalSpawnSubstitutionGameTest.java` | 513 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/NetherGameTest.java` | 126 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/NetherLootModifier.java` | 49 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/NetherSpawnHandler.java` | 56 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/NightCrowdHandler.java` | 203 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/Outbreak.java` | 424 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/OutbreakSounds.java` | 154 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/OutbreakStateReset.java` | 73 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/PenConversionGameTest.java` | 260 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/PerfVerdict.java` | 75 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/PerfVerdictGameTest.java` | 107 | Тесты (прочие/юнит) |
| `src/main/java/com/skadiproject/outbreak/PerformanceBudget.java` | 100 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java` | 233 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java` | 353 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/PlayerProtection.java` | 71 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/RemoteVillageGameTest.java` | 110 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/RemoteVillageInfection.java` | 208 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/SleepRestrictionHandler.java` | 33 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/SoundEventsGameTest.java` | 92 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/SpawnCapGameTest.java` | 110 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/SpawnDensityMatrixGameTest.java` | 296 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/SplintItemGameTest.java` | 108 | Части тела, лечение, медицина |
| `src/main/java/com/skadiproject/outbreak/StorageEvents.java` | 53 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/StorageIndex.java` | 179 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/SunRuleHandler.java` | 73 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/SupplyCrateBlock.java` | 60 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/SupplyCrateBlockEntity.java` | 266 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/SupplyDropGameTest.java` | 401 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java` | 467 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/TextureFallback.java` | 165 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/TextureFallbackGameTest.java` | 278 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/TexturePipelineGameTest.java` | 261 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/TextureRegistry.java` | 239 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/TextureRegistryGameTest.java` | 180 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/UnlimitedSpawnGameTest.java` | 86 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/VanillaRaidSuppression.java` | 164 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/VanillaRaidSuppressionGameTest.java` | 63 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/VariantAbilities.java` | 403 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/VillageRaidGameTest.java` | 634 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/VillageRaidHandler.java` | 446 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/VillagerProtectionGameTest.java` | 56 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WarnOnce.java` | 45 | Конфиг, ядро, команды, защита |
| `src/main/java/com/skadiproject/outbreak/WaveCalculator.java` | 42 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveDebuffEffects.java` | 135 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveEventListener.java` | 23 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveEventState.java` | 37 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveEventSubscriber.java` | 46 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveEvents.java` | 45 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveHUD.java` | 36 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveHUDPacketHandler.java` | 23 | Сеть и пакеты |
| `src/main/java/com/skadiproject/outbreak/WaveHUDRenderer.java` | 71 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveStartAnnouncer.java` | 64 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveState.java` | 215 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java` | 77 | Сеть и пакеты |
| `src/main/java/com/skadiproject/outbreak/WorldCompatGameTest.java` | 126 | События и ящик с припасами |
| `src/main/java/com/skadiproject/outbreak/ZombieBreakBlockGoal.java` | 265 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieBuildGoal.java` | 336 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieCapHandler.java` | 337 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieClimbGoal.java` | 83 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieCrowdGoal.java` | 209 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieDensityController.java` | 314 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieDensityGameTest.java` | 155 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieDimensions.java` | 73 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieDimensionsGameTest.java` | 233 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieEggCatalog.java` | 98 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieEggGameTest.java` | 434 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieEmpoweredLayer.java` | 57 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieGlowLayer.java` | 58 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieGrowthGameTest.java` | 175 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieJumpGoal.java` | 106 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieLimits.java` | 113 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieLimitsGameTest.java` | 123 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombiePerfGameTest.java` | 172 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieRotLayer.java` | 51 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieSkill.java` | 77 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieSkillManager.java` | 82 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieSpawn.java` | 47 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/ZombieStorageGoal.java` | 185 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java` | 59 | Сеть и пакеты |
| `src/main/java/com/skadiproject/outbreak/ZombieVariant.java` | 61 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieVariants.java` | 154 | Заражённые, виды, носители, ИИ |
| `src/main/java/com/skadiproject/outbreak/ZombieVillagerCure.java` | 99 | Волны, спавн, лимиты, орда |
| `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java` | 911 | Прочее/утилиты |
| `src/main/java/com/skadiproject/outbreak/mixin/MobEffectInstanceAccessor.java` | 18 | Миксины/клиент |
| `src/main/java/com/skadiproject/outbreak/mixin/MobEffectInstanceMixin.java` | 31 | Миксины/клиент |
| `src/main/java/com/skadiproject/outbreak/mixin/client/BloodMoonSkyMixin.java` | 22 | Миксины/клиент |
| `src/test/java/com/skadiproject/outbreak/ItemTextureTest.java` | 148 | Прочее/утилиты |
| `src/test/java/com/skadiproject/outbreak/OutbreakTest.java` | 204 | Прочее/утилиты |
| `src/test/java/com/skadiproject/outbreak/ResourceTextureTest.java` | 200 | Прочее/утилиты |
| `src/test/java/com/skadiproject/outbreak/SimpleTest.java` | 21 | Прочее/утилиты |
| `src/test/java/com/skadiproject/outbreak/WaveCalculatorTest.java` | 90 | Прочее/утилиты |
