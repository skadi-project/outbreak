---
title: Пакет core
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/java/com/skadiproject/outbreak/CommandHandler.java, src/main/java/com/skadiproject/outbreak/OutbreakSounds.java, src/main/java/com/skadiproject/outbreak/PerformanceBudget.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java, src/main/java/com/skadiproject/outbreak/Limb.java, src/main/java/com/skadiproject/outbreak/LimbData.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java, src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java, src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java]
updated: 2026-12-20
commit: 6e5d211
---

# Пакет core

Классы ядра: главный класс мода, команды, звуки, бюджет производительности, отладочный лог. (Физически все классы лежат в одном пакете `com.skadiproject.outbreak`; страницы пакетов — тематические группы.)

## Назначение

Точка входа мода и инфраструктура, которой пользуются все остальные группы.

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `Outbreak` | `@Mod("outbreak")`: регистрация реестров, конфигов, пакетов, `commonSetup` | конструктор, `sendToClient(ServerPlayer)` |
| `CommandHandler` | Команда `/outbreak` (уровень 2): волны, сутки, события, заражение, галерея, модель, стресс-тест | `register(dispatcher)` |
| `OutbreakSounds` | DeferredRegister 11 звуковых событий | `SOUND_EVENTS` |
| `PerformanceBudget` | Бюджет пересчётов путей в тик | — |
| `DebugLogListener` | Лог волн/суток при `debug = true` | `onWaveStart`, `onDayStart` |
| `ModelGallery` | Стенд моделей: группы `VARIANTS`/`BOSSES`/`CARRIERS`/`ALL`, метка `TAG` (не считается лимитом) | `spawn`, `clear`, `ids`, `isGallery` |
| `PerfVerdict` | Вердикт по двум замерам кадра (порог `maxFpsDropPercent`, баннер «упёрся в лимит FPS»); без клиентских зависимостей | `evaluate` |
| `CreativeTabContent` | Содержимое вкладки Креатива из реестров по группам (S22.2); яйца — из каталога (S23.4) | `displayItems`, `groupOf` |
| `InfectedZombieEggItem` | Яйцо призыва (S23.2): ПКМ по блоку, раздатчик, названия, расход | `spawnZombie`, `useOn`, `DISPENSE_BEHAVIOR` |
| `ZombieEggCatalog` | Каталог 43 яиц: базовый, 14 видов, 5 боссов и 23 носителя (S23.1; 8 носителей добавлены в 1.4.4) | `all`, `spawnFor`, `carriersHostile`, `carriersAnimal` |
| `ZombieSpawn` | Компонент данных яйца: вид или носитель; кодек и сетевой кодек | `CODEC`, `forVariant`, `forOrigin` |
| `EggColors` | Цвета яиц: виды — детерминированно из id, носители — смесь ванильного яйца с зелёным `0x4F9E4A` | `primary`, `secondary` |
| `WarnOnce` | Одно предупреждение в лог на идентификатор, лимит 256 ключей (S24.4) | `first(key)` |
| `Limb` | enum шести частей тела: `serialName`, `id` (`outbreak:limb_<part>`), `maxHp` | — |
| `LimbData` | Attachment `outbreak:limb_data`: прочности, кровотечение, `headWarned` | `damage`, `heal`, `addRegen`, `restoreFull` |
| `LimbDamageHandler` | `LivingDamageEvent.Post`: распределение урона по частям, смерть от головы | `applyDamage`, `afterDamage`, `pick` |
| `LimbEffectHandler` | Тик-пересчёт эффектов частей (модификаторы, кровотечение, регенерация) | `recalc`, `clearModifiers` |
| `LimbSyncPacket` | Пакет сервер→клиент «только при изменении» | `sendIfChanged`, `sendCurrent` |

## Как это работает

В конструкторе `Outbreak` регистрируются все `DeferredRegister` (BLOCKS, ITEMS, ENTITY_TYPES, BLOCK_ENTITY_TYPES, CREATIVE_MODE_TABS, SOUND_EVENTS, ATTACHMENT_TYPES, GLOBAL_LOOT_MODIFIER_SERIALIZERS, DATA_COMPONENT_TYPES), два конфига (COMMON и CLIENT) и слушатель `EntityAttributeCreationEvent`. `commonSetup` регистрирует слушателей канала волн и поведение раздатчика для яйца (`DispenserBlock.registerBehavior`). Класс также подписан на игровую шину: `RegisterCommandsEvent`, `AddReloadListenerEvent`, `LevelEvent.Load`, `PlayerEvent.PlayerLoggedInEvent` (шлёт и `LimbSyncPacket.sendCurrent`), `PlayerEvent.PlayerChangedDimensionEvent`, `ServerStoppedEvent`. С 1.4 в корневом пакете живут и классы частей тела (`Limb`, `LimbData`, …) — сквозное описание в [системе частей](Dev-System-Limbs).

Вкладка `outbreak` (S22.1): название `itemGroup.outbreak`, иконка — шприц с антидотом (лениво, с запасным пустым стеком), поиск, `withTabsBefore(SPAWN_EGGS)`. Обработчик `BuildCreativeModeTabContentsEvent` удалён: предметы мода живут только в своей вкладке (S22.3, тест `vanillaTabsHaveNoModItems`).

## Зависимости

От всех остальных групп — только через регистрацию; другие группы ссылаются на `Outbreak.MODID`, `Outbreak.LOGGER`, реестры предметов.

## Конфиг

Читает при отладке: `debug`, `spawnInfected`, `spawnChance` и другие (логирование в `commonSetup`).

## Как расширять

- Новый звук: [how-to-add-sound-and-lang](Dev-HowTo-Sound-And-Lang)
- Новый ключ конфига: [how-to-add-config-option](Dev-HowTo-Config-Option)

## Подводные камни

- Шаблонные `EXAMPLE_BLOCK`, `EXAMPLE_ITEM` и вкладка `example_tab` удалены из мода целиком (решение 24): новый предмет добавляйте реестром `ITEMS` — во вкладку он попадёт автоматически по классификации (`CreativeTabContent.groupOf`); неклассифицированный предмет пропускается с предупреждением.
- `commonSetup` выполняется один раз; регистрация слушателей волн и раздатчика яиц — там, а не в конструкторе.
- Данные видов (`zombie_variants`) не доступны на клиенте при построении вкладки: список яиц — константа `ZombieEggCatalog`, а `catalogMatchesData` следит за совпадением с JSON.
- Цвет яйца всегда с альфой `0xFF000000|rgb`: `ItemRenderer` 1.21.1 делает квадрат прозрачным, если альфа тона 0.

## Тесты

`SoundEventsGameTest` (звуки), `ErrorHandlingGameTest`, `DimensionConfigGameTest`, вкладка: `CreativeTabGameTest`, `CreativeBehaviorGameTest`, яйца: `ZombieEggGameTest`, `EggErrorGameTest`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/Outbreak.java`: главный класс, реестры, вкладка
- `src/main/java/com/skadiproject/outbreak/CreativeTabContent.java`: содержимое вкладки
- `src/main/java/com/skadiproject/outbreak/InfectedZombieEggItem.java`: яйцо призыва
- `src/main/java/com/skadiproject/outbreak/ZombieEggCatalog.java`: каталог яиц
- `src/main/java/com/skadiproject/outbreak/ZombieSpawn.java`: компонент данных яйца
- `src/main/java/com/skadiproject/outbreak/EggColors.java`: цвета яиц
- `src/main/java/com/skadiproject/outbreak/WarnOnce.java`: одно предупреждение на id
- `src/main/java/com/skadiproject/outbreak/CommandHandler.java`: команды
- `src/main/java/com/skadiproject/outbreak/OutbreakSounds.java`: звуки
- `src/main/java/com/skadiproject/outbreak/PerformanceBudget.java`: бюджет тика
- `src/main/java/com/skadiproject/outbreak/DebugLogListener.java`: отладочный лог

## Сброс состояния мира

`OutbreakStateReset` подписан на `ServerStartedEvent` и `ServerStoppedEvent` и обнуляет статические кэши: орду (`HordeHandler.executedDay`), луны (`announcedNight`/`announcedDay`), ночную толпу, боссбары, индекс хранилищ (`StorageIndex`), очередь чанков деревень, лимит из `/outbreak cap`, кулдауны видов, контроллер плотности, кэш текстур, очереди пакетов (`LimbSyncPacket`, `InfectionSyncPacket`) и `PerformanceBudget`. Публичный `resetAll()` используют и тесты.

Причина: ключи суток и ночей у разных миров совпадают, и без сброса события нового мира считались «уже сыгранными».
