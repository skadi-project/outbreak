# FACTS.md: фактические точки изменения кода для релиза 1.3.1

Собрано на S38.2 по фактическому коду ветки `dev-1.3.1` (база = тег `v1.3.0`, diff между `v1.3.0` и `main` — только вики/картинки, код не менялся). Пути указаны от корня репозитория, номера строк соответствуют состоянию на коммит `cba9831` (S38.1). Требования: `PLAN.md` 1.3.1 разделы 1–6.

---

## 1. Коды носителей (MobOrigins) — для S39.1

Файл: `src/main/java/com/skadiproject/outbreak/MobOrigins.java`

| Факт | Где (класс, метод, строки) |
| --- | --- |
| Коды 1–10 — враждебные: zombie(1), skeleton(2), creeper(3), spider(4), enderman(5), witch(6), drowned(7), husk(8), stray(9), cave_spider(10) | константы, строки 19–29 |
| Код 11 — villager (жители и торговцы) | строка 32 |
| Коды 21–26 — животные: cow(21), pig(22), sheep(23), chicken(24), horse(25), rabbit(26) | строки 34–40 |
| Реестр `CODES`: `Map<ResourceLocation, Integer>` из 17 записей — источник обратного отображения для S39.1 | строки 42–59 |
| Прямое отображение: `codeFor(EntityType<?>)` → код или 0 | строки 67–70 |
| Прямое отображение по пути ресурса: `codeForId(String)` → код или 0 | строки 76–78 |
| Список идентификаторов в диапазоне кодов (для вкладки Креатива): `idsInRange(min, max)` | строки 85–92 |
| Обратного отображения (код → идентификатор/тип) **нет** — создаётся в S39.1 (`idFor`, `typeFor`) | — |
| Коды без записи в `CODES`: 0, 12–20, 27–30 (ожидаются пустые значения `idFor`/`typeFor`) | — |

## 2. Лут заражённых — для S39.2, S39.3

Файл: `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java`

| Факт | Где (класс, метод, строки) |
| --- | --- |
| Origin хранится в `SynchedEntityData` (`DATA_ID_ORIGIN`), доступ `setOrigin(int)` / `getOrigin()` | строки 39, 547–555 |
| Origin сохраняется в NBT ключом `"Origin"` | `addAdditionalSaveData` 617, `readAdditionalSaveData` 645–646 |
| Таблица лута: `getDefaultLootTable()` — при `isAnimalOrigin()` (origin 21–30) возвращает `outbreak:entities/infected_zombie_animal`, иначе `super` (ванильный `minecraft:entities/zombie`) | строки 762–769 |
| Признак животного происхождения: `isAnimalOrigin()` = origin в [21, 30] | строки 754–756 |
| **Точка подключения дополнительного дропа (S39.2):** `dropCustomDeathLoot(ServerLevel, DamageSource, boolean)` — рядом с жемчугом эндермена (origin == ENDERMAN, шанс `Config.ENDERMAN_PEARL_CHANCE`, число `ENDERMAN_PEARL_COUNT`, `spawnAtLocation`) | строки 713–724 |
| После жемчуга метод выдаёт «карман» `carriedItems` (S4.5) и снаряжение по слотам — дополнительный дроп не должен дублировать эти ветки | строки 725–737 |
| Таблица мяса заражённых животных: `src/main/resources/data/outbreak/loot_table/entities/infected_zombie_animal.json` | ресурс |
| Животные без кода (лиса, волк и т. п.) получают origin 0 в `snapshot()` → НЕ animal-origin → ванильная таблица зомби (гнилая плоть ванилью) | `MobReplacementHandler.snapshot`, строка 285; следствие для S39.3 |
| **Реализовано в S39.2 (обновлено решением 25):** класс `src/main/java/com/skadiproject/outbreak/InfectedDrops.java` — карта MATERIALS (SPIDER/CAVE_SPIDER→STRING, COW/HORSE→LEATHER 1–2, RABBIT→RABBIT_FOOT, CHICKEN→FEATHER, SHEEP→WHITE_WOOL 1–2; перечень изменён указанием человека 2026-12-08), метод `dropFor(InfectedZombie, ServerLevel)`: гейт `DROPS_ENABLED`, босс/двойник (`BossSpawnHandler.isBoss`, `getPlayerUuid`), бросок `DROPS_EXTRA_CHANCE`, число из границ; вызов добавлен в `InfectedZombie.dropCustomDeathLoot` после жемчуга; проверщик `BossSpawnHandler.isBoss(InfectedZombie)` (вариант ∈ BOSS_CYCLE ∪ bossRound ≥ 1 ∪ hasBossBar); ключи секции `[drops]`: enabled, extraChance, rottenFleshChance, rottenFleshMin/Max, stringCount, woolCount, leatherCount, rabbitFootCount, featherCount | InfectedDrops.java, InfectedZombie.java, BossSpawnHandler.java, Config.java |
| **Реализовано в S39.3:** `InfectedDrops.dropRottenFlesh` (private, вызывается из `dropFor`) — origin 21–30, отдельный бросок `DROPS_ROTTEN_FLESH_CHANCE`, число в границах `DROPS_ROTTEN_FLESH_MIN..MAX` (0–2); тест-хелперы `itemFor(code)`, `boundsFor(code)` (для S39.4); выбор «Java-бросок, не JSON» — SPEC 1.3 | InfectedDrops.java |
| **Реализовано в S39.4 (обновлено решением 25):** тесты `InfectedDropsGameTest` (9, батч s394Drops — мутирующий конфиг тест имеет setupTicks=30, чтобы не отравить параллельные тесты): корова кожа+гнилая плоть, зомби без второй гнилой плоти/кожи/нитей/пера (прямой вызов dropFor), паук нити, пещерный паук нити, курица перо, овца шерсть, кролик лапка=1, drops.enabled=false отключает всё, таблица код→предмет→границы (itemFor/boundsFor, замена юнит-теста — допущение 24). Fix: `ZombiePerfGameTest.clearCrowd` — сбор целей перед discard (AIOOBE итератора, 4 из 8 прогонов) | InfectedDropsGameTest.java, ZombiePerfGameTest.java |
| **Реализовано в S40.1:** класс `src/main/java/com/skadiproject/outbreak/InfectionImmunity.java` — `has(Entity)` (через `hasData`, чтение не создаёт вложение), `grant(Entity)`, `revoke(Entity)`; вложение `outbreak:infection_immunity` (Boolean, `AttachmentType.builder(() -> false).serialize(Codec.BOOL)`) в `Outbreak.ATTACHMENT_TYPES`; клиенты/пустые сущности игнорируются. ВАЖНО: `AttachmentType.serializable(...)` требует `INBTSerializable` и для Boolean не компилируется — только кодек-вариант. Тесты NBT-цикла: `InfectionImmunityGameTest` (зомби, корова, житель; revoke) | InfectionImmunity.java, Outbreak.java, InfectionImmunityGameTest.java |
| **Реализовано в S40.2:** `AntidoteHandler.cureInfectedZombie(InfectedZombie)` — условия: ServerLevel, не removed, `typeFor(origin)` != null, не босс (`BossSpawnHandler.isBoss`), не двойник (`getPlayerUuid()`); создание оригинала `type.create(level)` + moveTo (позиция/поворот), `zombie.dropCarriedItems()` (новый public-метод InfectedZombie: карман + снаряжение, как при смерти двойника, без жемчуга и лут-таблицы), discard, звук `ZOMBIE_VILLAGER_CURE` + частицы `HAPPY_VILLAGER` (8), иммунитет при `CURE_IMMUNITY`. Ветка выделена в `tryCureMob(player, stack, target)` (мок-игрок не ServerPlayer), вызов в `MedicalItem.interactLivingEntity` ДО ветки ZombieVillager; отказ — PASS, предмет не расходуется. Ключи конфига: `cure.infectedMobs`, `cure.immunity`, `cure.healthFraction` (0.5). Тесты: `AntidoteCureGameTest` (каждый код 1-11/21-26 → свой тип + иммунитет; неизвестные коды не лечатся; босс hive_queen/усиленный/двойник не лечатся, шприц не тратится; успешное лечение расходует шприц). В тестах лечения волна ставится 0 на время синхронной логики и ВОССТАНАВЛИВАЕТСЯ (prepareWorld/restoreWorld: иначе параллельный зов крикуна читает 0) | AntidoteHandler.java, InfectedZombie.java, MedicalItem.java, Config.java, AntidoteCureGameTest.java |
| **Реализовано в S40.3:** перенос здоровья в `cureInfectedZombie`: `health = max(1, min(макс_зомби * CURE_HEALTH_FRACTION, макс_моба))` до addFreshEntity. Тесты: curedMobHealthIsFractionOfZombieMax (корова 10 при доле 0.5 и потолке; доля 1.0 → полный максимум коровы), cureDropsEquipmentAndPocket (шлем из слота + алмазы x3 из кармана двойника выпадают рядом, слоты очищены), reCureDoesNothingAndDoesNotConsume (повторный антидот по корове — false, шприц цел, новых коров нет) | AntidoteHandler.java, AntidoteCureGameTest.java |
| **Реализовано в S40.4 (правило 14):** иммунитет во всех путях заражения — `MobReplacementHandler.onEntityJoin`: гейт `InfectionImmunity.has(living)` после блока removed-boss до всех ветвей (животные/жители/враги — спавн и загрузка чанка); `ExistingMobReplacer.onWaveStart`: `continue` по иммунитету в цикле целей; `MobReplacementHandler.forceInfect`: ранний выход до cap и `PENDING.add` (замены в очереди не остаётся). Тест-хелпер `MobReplacementHandler.clearPendingForTests()`. Тесты `InfectionImmunityGameTest` (батч s404Paths): иммунные житель/корова/ванильный зомби остаются в мире при спавне на волне 1/2 (контрольные не-иммунные — заменяются, проверка через выборку getEntitiesOfClass по области: при отмене EntityJoinLevelEvent сущность НЕ добавляется в мир, но isRemoved() остаётся false), иммунные не заменяются в `onWaveStart`, `forceInfect` по иммунному не ставит очередь (контроль — 1 в очереди). Модель GameTest уточнена: батчи идут ПОСЛЕДОВАТЕЛЬНО (GameTestRunner.runBatch), параллельны только тесты внутри батча | MobReplacementHandler.java, ExistingMobReplacer.java, InfectionImmunityGameTest.java |
| **Реализовано в S40.5:** команды `/outbreak immunity <цели>` (сообщение «Иммунен/Не иммунен: <тип> (поз)» + сводка «Иммунных: N из M») и `/outbreak immunity clear <цели>` («Иммунитет снят у N сущ.»); права — общие `/outbreak` (hasPermission(2)); пустой селектор: перехват CommandSyntaxException от EntityArgument («Цели не найдены…», ваниль бросает «No entity was found» ДО обработчика); показ-ветка возвращает число иммунных. Тесты `ImmunityCommandGameTest`: команды исполняются реальным диспетчером сервера (источник-перехватчик сообщений, мок-игрок не ServerPlayer), проверяются тексты сообщений и поведение (grant → clear → не иммунен). Проверка на выделенном сервере: `runServer` теперь пробрасывает stdin (`tasks.configureEach { runServer → standardInput = System.in }`, gradle не пробрасывает System.in в JavaExec) — драйвер подаёт команды после «Done», в логе подтверждены все сообщения (runserver7.log) | CommandHandler.java, ImmunityCommandGameTest.java, build.gradle |
| **Реализовано в S40.6 (fix + решение 26/27):** fix cured-mob-vanishes — `InfectionImmunity.grant(mob)` ДО `addFreshEntity`, добавление моба ДО `discard()` зомби (как ванильный convertTo); иммунитет выдан и леченому зомби-жителю. Время лечения (решение 26, оба пути — 27 подтверждено): `InfectedZombie.startCure()` — случайные тики из `CURE_MIN_SECONDS..CURE_MAX_SECONDS` (120–300 с = 2–5 мин), persistence (не деспавнит), снятие слабости + сила (как ванильная конвертация), звук старта, периодический звук в процессе; счётчик в `tick()` (серверная секция), по нулю — `AntidoteHandler.cureInfectedZombie`; состояние в NBT `CureTicks` (переживает перезапуск); `tryCureMob` проверяет босс/двойник/тип на старте (отказ — PASS без расхода) и запускает конвертацию; повторное применение по лечимому — без расхода. Зомби-житель: `ZombieVillagerCure` (attachment `outbreak:zombie_villager_cure` Integer, `EntityTickEvent.Post` по образцу SunRuleHandler, NBT-персистентность), шприц запускает через `MedicalItem`. fix cureZombieVillager: житель создаётся вручную (НЕ convertTo — обработчик замены съедал его на волне ≥ 1, поймано тестом zombieVillagerCureTimer): copyPosition/baby/имя/persistence + villagerData + сделки/репутация/опыт из NBT зомби-жителя (как ванильное finishConversion) + иммунитет до add + тошнота 200 т + частицы. Тесты: syringeStartsCureAndConsumes, cureCompletesAfterTimer, cureTimerSurvivesNbt, zombieVillagerCureTimer (диапазон, NBT, завершение, иммунитет), reCure | AntidoteHandler.java, InfectedZombie.java, ZombieVillagerCure.java, MedicalItem.java, Config.java, Outbreak.java, AntidoteCureGameTest.java, InfectionDataGameTest.java |

## 3. Пути заражения — для S40.4

| Путь | Где (класс, метод, строки) |
| --- | --- |
| Спавн и загрузка чанка (с диска): `MobReplacementHandler.onEntityJoin(EntityJoinLevelEvent)` — ветви: боссы из конфига удаляются (90–97); ZombieVillager пропускается (100–102); Animal при волне ≥ 2 и не приручённое → отмена события + очередь (106–129); Villager при волне ≥ 1 → очередь (132–150); Enemy с волны 1, только Верхний мир (152–191) | `MobReplacementHandler.java` 82–191 |
| Замена существующих мобов при старте волны: `ExistingMobReplacer.onWaveStart` — цели Enemy, Villager (вне радиуса защиты `VillageRaidHandler.protectRadius`) и Animal (не приручённые, с волны 2) → `MobReplacementHandler.queueExisting` | `ExistingMobReplacer.java` 27–75 |
| Принудительное заражение: `MobReplacementHandler.forceInfect(LivingEntity, ServerLevel)` — вызывается рейдами `RemoteVillageInfection` (строка 187) и тестами `VillageRaidGameTest` (строка 62) | `MobReplacementHandler.java` 325–335 |
| Очередь замен исполняется в конце тика: `MobReplacementHandler.onServerTickPost` → `snapshot()` → создание `InfectedZombie` (`setOrigin`, копия здоровья/скорости/урона, вариант для origin 1–10) или `ZombieVillager` (профессия, возраст) | `MobReplacementHandler.java` 221–277, `snapshot` 283–317 |
| Общие гейты всех путей: `ZombieCapHandler.capReached` (переполнение — моб уходит из мира), пропуск `InfectedZombie`/`ZombieVillager`, `event.setCanceled(true)` + `PENDING.add(snapshot(...))` | 112–120, 137–147, 176–186, 327–328, 345–348 |
| **Точки проверки иммунитета (S40.4):** `onEntityJoin` (животные 106–129, жители 132–150, враги 152–191), `ExistingMobReplacer.onWaveStart` (44–67), `forceInfect` (325–335) | — |

## 4. Лечение — для S40.1–S40.3

| Факт | Где (класс, метод, строки) |
| --- | --- |
| **Точка подключения лечения заражённого моба (S40.2):** `MedicalItem.interactLivingEntity` — серверная проверка (92–95), ветка «игрок → игрок» (96–104), ветка `ZombieVillager` (105–111); расход `stack.consume(1, player)` только при успехе, иначе PASS | `src/main/java/com/skadiproject/outbreak/MedicalItem.java` 90–113 |
| Образец лечения моба: `AntidoteHandler.cureZombieVillager(ZombieVillager)` — `convertTo(EntityType.VILLAGER, false)`, перенос villagerData/возраста/здоровья, звук `SoundEvents.ZOMBIE_VILLAGER_CURE`; **частиц лечения сейчас нет** | `src/main/java/com/skadiproject/outbreak/AntidoteHandler.java` 92–108 |
| Лечение игрока (шанс по стадии): `AntidoteHandler.tryCurePlayer` / `tryCure` | 45–56, 66–83 |
| Шприц как предмет-по-мобу уже переопределяет `interactLivingEntity` — S40.2 добавляет ветку до `ZombieVillager` | MedicalItem.java 89–113 |
| Ванильное лечение зомби-жителя золотым яблоком отключено (мод: лечение — только антидот) | `MobReplacementHandler.onEntityInteract` 198–214 |

## 5. Боссы и двойники — правило 13 (S39.2, S40.2)

| Факт | Где (класс, метод, строки) |
| --- | --- |
| Боссы — варианты из `BossSpawnHandler.BOSS_CYCLE`: patient_zero, colossus, hive_queen, executioner, necromancer | `BossSpawnHandler.java` 47–53 |
| Спавн босса: `spawnBoss` — `setOrigin(MobOrigins.ZOMBIE)` (origin обычного зомби!), `setVariantId`, боссбар | 128–179 |
| Runtime-обнаружение босса: `BossSpawnHandler.hasBossBar(entityId)` по карте `BOSS_BARS` (используется в `onBossDeath` для трофеев); карта static, **не персистится** — после перезапуска сервера боссбар не восстанавливается | 57–58, 252–263, 283–285 |
| `BossRound` (NBT `"BossRound"`) отличает только усиленный круг ≥ 1; обычный босс первого круга и обычный зомби оба имеют 0 | `InfectedZombie.java` 558–570, 617–637 |
| Вывод для S40.2: босс-чек по варианту (`getVariantId()` ∈ BOSS_CYCLE) + `getBossRound() >= 1` + `hasBossBar`; конкретный набор — в `SPEC.md` | — |
| Двойник игрока: `getPlayerUuid() != null` (данные `DATA_ID_PLAYER_UUID/NAME`), снаряжение берётся `takePlayerItems`, при смерти всё выпадает в `dropCustomDeathLoot` | `InfectedZombie.java` 47–51, 663–696, 709–738 |

## 6. Лут-таблицы и модификаторы — для S41.1–S41.4

| Факт | Где |
| --- | --- |
| Под-таблица `src/main/resources/data/outbreak/loot_table/chests/medical_loot.json`: веса — bandage 30, pills 30, antiseptic 20, empty_syringe 10, antidote_syringe 8, medkit 2 (сумма 100) | ресурс; точка S41.2 |
| Модификатор: `MedicalLootModifier.doApply` — шанс `Config.CHEST_MEDICAL_LOOT_CHANCE`, вставка под-таблицы через `getRandomItemsRaw` (без повторных модификаторов) | `MedicalLootModifier.java` 40–51 |
| Кодек и регистрация модификатора: `MedicalLootModifier.CODEC`, `Outbreak.MEDICAL_LOOT_MODIFIER_TYPE` | 26–29, `Outbreak.java` |
| Зарегистрированные модификаторы (15): medical_village, medical_dungeon, medical_mineshaft, medical_desert_pyramid, medical_jungle_temple, medical_igloo, medical_strongholds, medical_shipwrecks, medical_ruined_portal, medical_pillager_outpost, medical_ancient_city, medical_buried_treasure, medical_woodland_mansion, medical_trial_chambers, nether_blaze_rods | `data/neoforge/loot_modifiers/global_loot_modifiers.json` |
| Формат модификатора: `data/outbreak/loot_modifiers/<id>.json` с условием `neoforge:loot_table_id` (образец — `medical_dungeon.json` → `minecraft:chests/simple_dungeon`) | ресурсы |
| **Не покрыты (S41.3):** подводные руины (`chests/underwater_ruin_big`, `chests/underwater_ruin_small`), бастион (`chests/bastion_treasure`, `chests/bastion_other`, `chests/bastion_bridge`, `chests/bastion_hoglin_stable`) | — |
| **Неиспользуемый файл лут-таблицы:** `data/outbreak/loot_table/entities/infected_zombie.json` — нет ссылок ни в коде (`getDefaultLootTable` для не-животных возвращает `super` = `minecraft:entities/zombie`), ни в данных; мёртвый файл, поведение не влияет | grep по `src/main` — 0 вхождений |
| Образец теста лута: `InfectionDataGameTest.medicalLootTable` — `getLootTable(...).getRandomItems(params)` по CHEST-контексту | `InfectionDataGameTest.java` ~788–800 |
| Рецепт-образец (S41.1): `data/outbreak/recipe/infected_meat_clean.json` — shapeless `infected_meat` + `antiseptic` → `minecraft:beef`; ачивка `data/outbreak/advancement/recipes/misc/infected_meat_clean.json` | ресурсы |
| Остаток антисептика: `AntisepticItem.getCraftingRemainingItem` — +1 damage, сломанный не возвращается; работает для любого рецепта автоматически | `AntisepticItem.java` 19–31 |

## 7. Команды и тесты — для S40.5 и регрессии

| Факт | Где |
| --- | --- |
| Команды `/outbreak`: wave, day, info, reload, cap, madness, infect, cure, summon, gallery, model, stress, event. S40.5 добавляет `immunity` | `CommandHandler.java` 65–173 |
| Тест «яйца не в выживании» — обязан остаться зелёным (правило 15) | `ZombieEggGameTest.eggsAbsentFromSurvivalSources`, строка 358 |
| Базовая линия S38.1: 280 GameTest + 36 юнит-тестов, зелёные на дефолтном конфиге | PROGRESS.md «Окружение» |
| GameTest-сервер читает COMMON-конфиг `run/config/outbreak-common.toml`; не-дефолтные лимиты ломают 4 теста (заметка в «Окружении») | S38.1 |

## Мёртвый код / неиспользуемые файлы

1. `data/outbreak/loot_table/entities/infected_zombie.json` — не используется (см. раздел 6). Решение об удалении — в SPEC (S38.3); удаление поведения не меняет.
2. `data/outbreak/loot_modifiers/nether_blaze_rods.json` — вне объёма 1.3.1, не трогаем.
