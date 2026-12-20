# Инвентаризация кода мода Outbreak

Служебная страница документатора: основа для справочников `Ref-*` и проверки полноты. Обновлено в S80.3 по фактическому коду и ресурсам `src/` (версия 1.5.0). Полный перечень всех 178 Java-файлов `src/` (173 `src/main` + 5 `src/test`) — в `audit/AUDIT_CODE.md`; актуальные группы классов и тесты — в `docs/wiki/Dev-Code-Map.md`, `docs/wiki/Dev-Testing.md`, конфиг — в `docs/wiki/Ref-Config.md` (204 общих + 18 клиентских ключей = 222).

- ModID: `outbreak`, пакет `com.skadiproject.outbreak` (плоский) + `entity/`, `mixin/`, `mixin/client/`
- Minecraft 1.21.1, NeoForge 21.1.268, Java 21, версия мода 1.5.0

## 1. Классы (110 без GameTest-классов)

Все production-классы лежат в одном пакете (кроме `entity/` и `mixin/`); деление на группы ниже — тематическое, как на страницах `Dev-Package-*`.

| Класс | Роль |
|---|---|
| `Outbreak` | `@Mod("outbreak")`: реестры, конфиги, пакеты, вкладка Креатива, `commonSetup`, синхронизация при входе/загрузке мира |
| `Config` | Общий конфиг (`ModConfig.Type.COMMON`, 204 ключа): все игровые числа, предупреждения о больших лимитах |
| `ClientConfig` | Клиентский конфиг (`ModConfig.Type.CLIENT`, 18 ключей): HUD, таймеры, симптомы, внешний вид, силуэт частей |
| `CommandHandler` | Команды `/outbreak ...`, `/outbreakstate`, `/outbreak perf` в клиенте |
| `OutbreakSounds` | `DeferredRegister` 11 звуковых событий |
| `PerformanceBudget` | Бюджет перепланирований пути в тик (`repathBudgetPerTick`) |
| `DebugLogListener` | Расширенный лог волн/суток при `debug = true` |
| `WarnOnce` | Одно предупреждение в лог на ключ (лимит 256 ключей) |
| `OutbreakStateReset` | Сброс статических очередей/кэшей/бюджета на старте/остановке сервера и в тестах |
| `MobOrigins` | Коды происхождения носителей (1–10, 11 житель, 21–34 животные), типы и id |
| `TextureRegistry` | id → архетип/текстура, `GLOW_IDS`, `DOUBLE_ROT_TEXTURE` (без клиентских зависимостей) |
| `TextureFallback` | Проверка существования PNG и откат к 1.0; кэш по id, сброс при перезагрузке ресурсов |
| `ModelGallery` | Стенд моделей `/outbreak gallery`/`model`: группы `variants`/`bosses`/`carriers`/`all`, метка `TAG` |
| `ZombieDimensions` | Габариты и высота глаз по id вида (боссы крупнее; лимит не-босса 0.9×1.95) |
| `PerfVerdict` | Вердикт двух замеров кадра (`maxFpsDropPercent`, «упёрся в лимит») без клиентских зависимостей |
| `WaveState` | SavedData `outbreak_wave_state`: день, волна, Безумие, `bossWave`; события смены |
| `WaveCalculator` | Формулы: волна = сутки/10 с 10-х суток, Безумие с 100-х суток |
| `WaveEvents` / `WaveEventListener` | Внутренний pub/sub канала волн (`onWaveStart`, `onDayStart`) |
| `WaveEventState` | Статические `lastWorld`/`lastDay`/`lastWave` для отслеживания смены суток (не SavedData) |
| `WaveEventSubscriber` | Серверный тикер суток: смена дня, расчёт волны, утренний бросок событий |
| `WaveStartAnnouncer` | Анонс волны: title + звук `wave_siren` |
| `EventState` | SavedData `outbreak_event_state`: активные события (`тип:старт:тики`), конфликты, бросок шанса, миграция старого формата |
| `BloodMoonHandler` | Кровавая луна: множители здоровья/урона/спавна/толп, синхронизация флагов |
| `BloodMoonSkyMixin` | Клиентский mixin: оттенок неба Кровавой луны после погодной обработки |
| `BlueMoonHandler` | Голубая луна: нейтральность всех `Zombie`, отмена первого урона, провокация ударом |
| `HordeHandler` | Событие «орда»: кольцо спавна вокруг игрока |
| `SupplyDropHandler` | Событие «ящик с припасами»: поиск точки, спавн, сборка лута, толпа после вскрытия |
| `SupplyCrateBlock` / `SupplyCrateBlockEntity` | Блок и блочная сущность ящика, инвентарь, NBT-флаг выпуска толпы |
| `VanillaRaidSuppression` | Запрет ванильного рейда «Дурного знамения»: снятие `BAD_OMEN`, удаление `Raider`, `Raid.stop` |
| `VillageRaidHandler` | Ночные рейды на деревни: кластер-ключ, гейты, шлемы зомби путей заражённой деревни |
| `RemoteVillageInfection` | Заражение деревень в далёких/загружаемых чанках |
| `SunRuleHandler` | Солнце не сжигает заражённых зомби (с учётом правил/шлемов) |
| `SleepRestrictionHandler` | Запрет сна при волне > 0 / Безумии |
| `EndBlockHandler` | Блокировка Энда: переход по измерению и активация портала |
| `NetherSpawnHandler` | Запрет враждебного спавна в Нижнем мире; пиглины и страйдеры сохраняются |
| `StorageEvents` / `StorageIndex` | Индексация и кэш позиций хранилищ по чанкам для `ZombieStorageGoal` |
| `ExistingMobReplacer` | Замена уже существующих мобов при старте волны (+ бросок `infectAnimalChance`) |
| `MobReplacementHandler` | Замена спавнящихся/существующих мобов, заражение жителей и животных, очередь замен |
| `ZombieCapHandler` | Лимиты зомби на игрока/мир, счётчик мира, спавн ночных толп |
| `ZombieLimits` | Семантика лимитов: `0` = без лимита, бюджеты, отображение `∞` |
| `ZombieDensityController` | Контроллер плотности: ночная/дневная цель, пачка за тик, мягкая пауза TPS |
| `NightCrowdHandler` | Ночные толпы Безумия: размер/здоровье/урон по волнам |
| `BossSpawnHandler` | Боссы волн 10, 20, …; боссбар, трофеи, усиленный круг после 50-й волны |
| `ZombieSkill` | Enum умений зомби (двери, прыжок, ломка, стройка, лазание, толпа, хранилища) |
| `ZombieSkillManager` | Применение порогов умений к живым зомби при смене волны |
| `VariantAbilities` | Способности видов: Брут, Подрывник, Токсик, Мутант, Королева, Скример, Плевун и др. |
| `ZombieBreakBlockGoal` | Ломка блоков по уровням прочности и волнам |
| `ZombieBuildGoal` | Постройка ступенек/мостов из `buildBlockId` |
| `ZombieClimbGoal` | Лазание по стенам |
| `ZombieCrowdGoal` | Толпа и обход укреплений |
| `ZombieJumpGoal` | Прыжки через 1-блочные препятствия |
| `ZombieStorageGoal` | Охота за хранилищами при удалённом игроке |
| `ZombieVariant` | Record описания вида (JSON-кодек, валидация полей) |
| `ZombieVariants` | Data-driven реестр видов из `data/outbreak/zombie_variants/` |
| `AbilityState` | Enum `NONE`/`SPIT`/`SCREAM`/`BREAK`/`BUILD`/`CLIMB` для поз рендера |
| `entity/InfectedZombie` | Единая сущность всех видов/носителей/боссов: synched data, NBT, лечение, классификация спавна |
| `PlayerInfectionHandler` | Заражение игрока: удар, мясо, стадии, Нижний мир, смерть/двойник, сброс частей |
| `PlayerDebuffHandler` | Дебаффы от ударов: пулы по волнам, потолок `debuffMaxSeconds`, множитель шанса |
| `InfectionData` | Attachment `outbreak:infection_data`: стадия, таймеры, `netherTicks`, список дебаффов |
| `InfectionImmunity` | Attachment `outbreak:infection_immunity`: признак иммунитета сущности |
| `ZombieVillagerCure` | Attachment `outbreak:zombie_villager_cure`: таймер лечения зомби-жителя |
| `AntidoteHandler` | Шанс лечения игрока, запуск/завершение лечения мобов и зомби-жителей |
| `ImmunityInheritanceHandler` | Наследование иммунитета детёнышу при разведении двух иммунных родителей |
| `WaveDebuffEffects` | Изоляция дебаффов волн от других источников одного эффекта (цепочка hidden effect) |
| `MobEffectInstanceAccessor` / `MobEffectInstanceMixin` | Доступ к скрытой цепочке эффектов для `WaveDebuffEffects` |
| `PlayerProtection` | Защита Творческого/Наблюдателя от урона мода, тип урона `outbreak:infection` |
| `HealthHazard` | Правила опасных дебаффов (добивающий эффект, яд при HP ≤ 1) |
| `MedicalItem` | Базовый лечебный предмет: `UseKind` (BANDAGE/PILLS/MEDKIT/SYRINGE/SERUM/SPLINT), применение |
| `MedicalItemEffects` | Эффекты бинта, таблеток, аптечки, антидота, сыворотки; очистка заражения |
| `AntisepticItem` | Антисептик: 4 применения (прочность), очистка мяса и рецепт кожи |
| `MedicalInterruptHandler` | Прерывание применения лекарства уроном (`LivingIncomingDamageEvent`) и движением (`PlayerTickEvent.Post`) |
| `MedicalLootModifier` | GlobalLootModifier `outbreak:medical_loot`: лекарства в сундуках структур |
| `NetherLootModifier` | GlobalLootModifier `outbreak:nether_loot`: стержни ифрита в сундуках крепостей |
| `InfectedDrops` | Дополнительный дроп материалов носителей, гнилая плоть, козий рог |
| `Limb` | Enum шести частей: `serialName`, id модификаторов, `maxHp` из конфига |
| `LimbData` | Attachment `outbreak:limb_data`: прочности, `MaxHp`-шкала, кровотечение, `headWarned`, регенерация |
| `LimbDamageHandler` | `LivingDamageEvent.Post`: выбор части по направлению/стихии/падению, перелив, смерть от головы |
| `LimbEffectHandler` | `EntityTickEvent.Post`: модификаторы скорости/прыжка, эффекты, кровотечение, регенерация |
| `LimbsMedicalEffects` | Шина, остановка кровотечения бинтом, лечение частей аптечкой |
| `LimbSyncPacket` | Пакет `outbreak:limb_sync` (hp/maxHp/bleeding), отправка только при изменении |
| `LimbHUD` / `LimbHUDState` | Клиентский силуэт частей и его состояние (вспышка урона, `lastDamageTick`) |
| `CreativeTabContent` | Содержимое вкладки Креатива из реестров по группам |
| `InfectedZombieEggItem` | Яйцо призыва: ПКМ по блоку, раздатчик, названия, расход, проверка компонента |
| `ZombieEggCatalog` | Каталог 43 яиц: базовый, 14 видов, 5 боссов, 23 носителя |
| `ZombieSpawn` | DataComponent `outbreak:zombie_spawn`: вид или origin, кодек и сетевой кодек |
| `EggColors` | Цвета яиц (из id/ванильного яйца) и `EggClient` (клиентская регистрация цветов) |
| `CarrierGrammar` | Род названий яиц-носителей (10 женских id: `carrier_f`) |
| `WaveSyncPacket` | Пакет `outbreak:wave_sync` (wave, day, timeToNextWave, madness) |
| `ZombieSyncPacket` | Пакет `outbreak:zombie_sync` (maxZombiesPerPlayer) |
| `InfectionSyncPacket` | Пакет `outbreak:infection_sync` (stage, ticksLeft, netherTicks) |
| `EventSyncPacket` | Пакет `outbreak:event_sync` (bloodMoon, blueMoon, fog) |
| `WaveHUD` / `WaveHUDRenderer` / `WaveHUDPacketHandler` | Клиентский HUD волны и обработка `wave_sync`/`zombie_sync` |
| `InfectionSymptomsHandler` | Клиент: сердцебиение, затемнение, бейдж стадии, таймеры заражения/Нижнего мира |
| `EventClientHandler` / `EventClientState` | Клиент: туман/оттенок неба, сброс при входе/выходе из мира |
| `InfectedZombieClient` | Регистрация рендереров и сброс кэша текстур при перезагрузке ресурсов |
| `InfectedZombieRenderer` | Рендерер зомби: текстура из `TextureRegistry`, три слоя, масштаб босса |
| `InfectedZombieVillagerRenderer` | Собственная текстура зомби-жителя (`customZombieVillager`) |
| `ZombieGlowLayer` / `ZombieEmpoweredLayer` / `ZombieRotLayer` | Слои свечения (17 видов), усиленного облика боссов, гнили двойника |
| `ClientPerfHandler` | Клиентские команды `/outbreak perf measure|models`, замер времени кадра |

GameTest-классы: 63 класса `*GameTest` в `src/main/java/com/skadiproject/outbreak/` (469 методов `@GameTest`); полный список и покрытие — в `docs/wiki/Dev-Testing.md` и `audit/AUDIT_CODE.md`. Юнит-тесты: 5 классов, 36 `@Test` в `src/test/java/com/skadiproject/outbreak/`.

## 2. Ключи конфига

- Общий (`Config.java`): 204 ключа, в том числе секции `[cure]`, `[drops]`, `[limb]` (19 ключей).
- Клиентский (`ClientConfig.java`): 18 ключей.
- Полные таблицы и значения по умолчанию: `docs/wiki/Ref-Config.md` (сверено с кодом в S80.2).

## 3. Регистрации (`DeferredRegister`)

| ID | Тип | Где |
|---|---|---|
| `outbreak:infected_zombie` | сущность | `Outbreak.java` |
| `outbreak:supply_crate` | блок + BlockItem + блочная сущность | `Outbreak.java` |
| `outbreak:infected_meat`, `bandage`, `pills`, `medkit`, `empty_syringe`, `antidote_syringe`, `splint`, `antiseptic`, `boss_serum`, `infected_zombie_egg` | предметы | `Outbreak.java` |
| `outbreak:infection_data`, `infection_immunity`, `zombie_villager_cure`, `limb_data` | attachment-типы | `Outbreak.java` |
| `outbreak:zombie_spawn` | DataComponentType | `Outbreak.java` |
| `outbreak:medical_loot`, `nether_loot` | сериализаторы GlobalLootModifier | `Outbreak.java` |
| `outbreak:outbreak` | CreativeModeTab | `Outbreak.java` |
| `outbreak:wave_siren`, `heartbeat`, `screamer_shout`, `infected_growl`, `boss_appear`, `blood_moon_bell`, `blue_moon_chime`, `horde_horn`, `village_raid`, `denied`, `crate_alert` | звуковые события | `OutbreakSounds.java` |
| `outbreak:infection`, `head_trauma`, `bleeding` | типы урона в `data/outbreak/damage_type/` (реестр `minecraft:damage_type`, не `DeferredRegister`) | ресурсы/`LimbDamageHandler` |

Шаблонные `example_block`/`example_item`/`example_tab` удалены из мода.

## 4. Команды

- `/outbreak` (уровень оператора 2): `wave <N>`, `wave next`, `day <N>`, `info`, `reload`, `cap` (показать), `cap <N>` (мировой лимит), `cap player <N>` (лимит на игрока), `madness on|off`, `infect <player> [stage 0–3]`, `cure <player>`, `immunity <targets>`, `immunity clear <targets>`, `limbs <targets>`, `limbs clear <targets>`, `limbs hurt|heal <part> <1–1000> [targets]`, `summon <variant>`, `stress <1–300>`, `gallery [variants|bosses|carriers|all]`, `gallery clear`, `model <id> [0–5]`, `event start <type>`, `event stop [type]`, `event list`.
- `/outbreakstate` — любой игрок, свои части/заражение/таймеры (вне op-гейта).
- `/outbreak perf measure <1–120>`, `/outbreak perf models on|off` — клиентская команда (`ClientPerfHandler`).
- Типы событий: `supply_drop`, `blood_moon`, `blue_moon`, `horde`, `fog`.

## 5. Сетевые пакеты (все сервер → клиент, протокол «1»)

| ID | Поля |
|---|---|
| `outbreak:wave_sync` | wave, day, timeToNextWave, madness |
| `outbreak:zombie_sync` | maxZombiesPerPlayer |
| `outbreak:infection_sync` | stage, ticksLeft, netherTicks |
| `outbreak:event_sync` | bloodMoon, blueMoon, fog |
| `outbreak:limb_sync` | hp[6], maxHp[6], bleeding |

Synched entity data `InfectedZombie`: `DATA_ID_VARIANT`, `DATA_ID_VARIANT_ID`, `DATA_ID_ORIGIN`, `DATA_ID_ABILITY`, `DATA_ID_BOSS_ROUND`, `DATA_ID_PLAYER_UUID`, `DATA_ID_PLAYER_NAME`.

## 6. Файлы данных и ресурсов

- `data/outbreak/zombie_variants/*.json` — 19 видов (14 обычных + 5 боссов; полный список — `Ref-Registry`).
- `data/outbreak/recipe/*.json` — 9 рецептов: `bandage`, `pills`, `medkit`, `empty_syringe`, `antidote_syringe`, `antiseptic`, `infected_meat_clean`, `leather_from_rotten_flesh`, `splint`.
- `data/outbreak/loot_table/` — `entities/infected_zombie.json`, `entities/infected_zombie_animal.json`, `chests/medical_loot.json` (вес шины 12, сумма 125).
- `data/outbreak/loot_modifiers/*.json` — 17 файлов (16 `medical_*` + `nether_blaze_rods`) + `data/neoforge/loot_modifiers/global_loot_modifiers.json`; `medical_*` покрывают 44 таблицы сундуков в 16 группах.
- `data/outbreak/advancement/recipes/misc/*.json` — 9 ачивок-триггеров книги рецептов.
- `data/outbreak/damage_type/*.json` — `infection`, `head_trauma`, `bleeding`; `data/minecraft/tags/damage_type/bypasses_armor.json`.
- `data/outbreak/structure/empty_test.nbt` — шаблон GameTest.
- `assets/outbreak/lang/ru_ru.json` и `en_us.json` — по 112 ключей; `sounds.json` — 11 звуков (все ванильные файлы).
- `assets/outbreak/textures/item/*.png` — 11 PNG (9 предметов + `egg_base`/`egg_spots`, 16×16).
- `assets/outbreak/textures/entity/infected_zombie/*.png` — 69 PNG: 47 основных + 17 `_glow` + 5 `_empowered` (все 64×64); `entity/zombie/double_rot.png` — слой двойника.
- `models/item/*.json` (11), `models/block/supply_crate.json`, `blockstates/supply_crate.json`.

## 7. События NeoForge

Точный список обработчиков — в `docs/wiki/Ref-Events.md` (серверная и клиентская шины, мод-шина, включая `VanillaRaidSuppression`, `OutbreakStateReset`, `Config.onModConfigEvent`, `MedicalInterruptHandler` на `PlayerTickEvent.Post`, `LimbEffectHandler`/`ZombieVillagerCure` на `EntityTickEvent.Post`, `Outbreak.onPlayerChangedDimension`). `BuildCreativeModeTabContentsEvent` мод не слушает (вкладка строится `CreativeTabContent.displayItems`). Внутренний канал волн — `WaveEvents`/`WaveEventListener`.

## 8. Сохраняемые данные

| Данные | NBT-имя | Содержимое |
|---|---|---|
| `WaveState` (SavedData) | `outbreak_wave_state` | `day`, `wave`, `madness`, `bossWave` |
| `EventState` (SavedData) | `outbreak_event_state` | список `active` строк `тип:старт:тики` (старое `тип:дни` мигрирует) |
| `InfectionData` (attachment) | `outbreak:infection_data` | `Stage`, `StageTicksLeft`, `NetherTicks`, `Debuffs`; без `copyOnDeath` |
| `LimbData` (attachment) | `outbreak:limb_data` | `Hp[6]`, `MaxHp[6]`, `Bleeding`, `HeadWarned`; без `copyOnDeath` |
| `InfectionImmunity` (attachment) | `outbreak:infection_immunity` | boolean-иммунитет сущности |
| `ZombieVillagerCure` (attachment) | `outbreak:zombie_villager_cure` | оставшиеся тики лечения зомби-жителя |
| `InfectedZombie` (сущность NBT) | — | `Variant`, `VariantId`, `Origin`, `BossRound`, `CureTicks`, `CarriedItems`, `SourcePlayer`/`SourcePlayerName` |

`WaveEventState` — статический, не сохраняется. `StorageIndex`, боссбары, `LimbSyncPacket.LAST_SENT`, клиентские состояния и кэш `TextureFallback` — эфемерные/пересоздаются.

## 9. Заглушки MDK

Шаблонные предметы/блок/вкладка удалены; ключи `outbreak.configuration.*` в lang остались от шаблона NeoForge MDK и не являются игровым контентом.
