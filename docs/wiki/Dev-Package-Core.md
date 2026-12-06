---
title: Пакет core
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/java/com/skadiproject/outbreak/CommandHandler.java, src/main/java/com/skadiproject/outbreak/OutbreakSounds.java, src/main/java/com/skadiproject/outbreak/PerformanceBudget.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java]
updated: 2026-12-07
commit: 13088df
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

## Как это работает

В конструкторе `Outbreak` регистрируются все `DeferredRegister` (BLOCKS, ITEMS, ENTITY_TYPES, BLOCK_ENTITY_TYPES, CREATIVE_MODE_TABS, SOUND_EVENTS, ATTACHMENT_TYPES, GLOBAL_LOOT_MODIFIER_SERIALIZERS), два конфига (COMMON и CLIENT) и слушатель `EntityAttributeCreationEvent`. `commonSetup` регистрирует слушателей канала волн. Класс также подписан на игровую шину: `RegisterCommandsEvent`, `AddReloadListenerEvent`, `LevelEvent.Load`, `PlayerEvent.PlayerLoggedInEvent`, `ServerStoppedEvent`.

## Зависимости

От всех остальных групп — только через регистрацию; другие группы ссылаются на `Outbreak.MODID`, `Outbreak.LOGGER`, реестры предметов.

## Конфиг

Читает при отладке: `debug`, `spawnInfected`, `spawnChance` и другие (логирование в `commonSetup`).

## Как расширять

- Новый звук: [how-to-add-sound-and-lang](Dev-HowTo-Sound-And-Lang)
- Новый ключ конфига: [how-to-add-config-option](Dev-HowTo-Config-Option)

## Подводные камни

- `EXAMPLE_BLOCK`, `EXAMPLE_ITEM`, вкладка `example_tab` — заглушки MDK; не удаляйте без правки `addCreative`.
- `commonSetup` выполняется один раз; регистрация слушателей волн там, а не в конструкторе.

## Тесты

`SoundEventsGameTest` (звуки), `ErrorHandlingGameTest`, `DimensionConfigGameTest`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/Outbreak.java`: главный класс, реестры
- `src/main/java/com/skadiproject/outbreak/CommandHandler.java`: команды
- `src/main/java/com/skadiproject/outbreak/OutbreakSounds.java`: звуки
- `src/main/java/com/skadiproject/outbreak/PerformanceBudget.java`: бюджет тика
- `src/main/java/com/skadiproject/outbreak/DebugLogListener.java`: отладочный лог
