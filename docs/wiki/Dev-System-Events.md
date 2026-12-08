---
title: Система событий
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/EventState.java]
updated: 2026-12-08
commit: dd85e20
---

# Система событий

Планировщик случайных событий мира: ящик с припасами, Кровавая луна, Голубая луна, орда, туман.

## Шаги

1. Каждое игровое утро `WaveEventSubscriber` вызывает `EventState.onNewDay(world)`.
2. Уменьшаются таймеры активных событий; закончившиеся — сообщение в чат всем игрокам.
3. Бросок шанса по каждому неактивному и неконфликтному событию: `min(eventChanceMax, base + eventChancePerWave * (волна − 1))`, base — `event*Base` ключи.
4. При старте `start(world, type)`:
   - `supply_drop` → `SupplyDropHandler.spawnCrate` (точка в радиусе `supplyDropMinRadius..MaxRadius`, до `supplyDropAttempts` попыток);
   - `horde` → `HordeHandler.executeOnStart` (кольцо спавна);
   - `blood_moon`/`blue_moon` → немедленный анонс (title + звук).
5. Сообщение всем игрокам и `EventSyncPacket.sendToAll` (клиентские эффекты: туман, небо).

## Конфликты и длительность

Кровавая и Голубая луны взаимоисключающие (`EventState.CONFLICTS`). Длительности: `eventBloodMoonDays` (1), `eventBlueMoonDays` (3, сокращается: `max(1, base − (волна−1)/2)`, в Безумии 1), `eventFogDays` (1); `supply_drop` и `horde` — разовые (1 день).

## Эффекты событий

| Событие | Обработчик | Эффект |
|---|---|---|
| `blood_moon` | `BloodMoonHandler` | ×`bloodMoonHealthMult` (1.5) здоровье, ×1.5 урон, ×2 спавн, ×2 толпы, красное небо (клиент) |
| `blue_moon` | `BlueMoonHandler` | зомби мирны; урон по зомби провоцирует (`LivingIncomingDamageEvent`) |
| `horde` | `HordeHandler` | `hordeBaseSize + hordePerWave*(волна−1)` зомби в кольце от `hordeInnerRadius` |
| `fog` | `EventClientHandler` | густой туман (визуал) |
| `supply_drop` | `SupplyDropHandler`, `SupplyCrateBlockEntity` | ящик: `supplyMedItems` лекарств, `supplyFoodItems` еды, шанс `supplyAntidoteChance` антидота; через `supplyCrowdTimerMinutes` после вскрытия сходится толпа `supplyCrowdCount` |

## Управление вручную

`/outbreak event start <type> | stop [type] | list` — типы из `EventState.ALL_TYPES`. Отказ старта при конфликте или если событие уже активно.

## Хранение и привязка к миру (1.2.1)

`EventState` — SavedData `outbreak_event_state` (карта «тип → оставшиеся дни»), переживает перезапуск сервера. Формат не менялся: имя данных и ключ `active` (`тип:дни`) те же, миры 1.2.0 читаются без миграции.

`EventState.get(ServerLevel)` всегда обращается к данным **Верхнего мира** — события принадлежат ему одному. Команды `event start|stop|list` из другого измерения отклоняются с пояснением.

`OutbreakStateReset` сбрасывает статические кэши на `ServerStartedEvent` и `ServerStoppedEvent`: `WaveEventSubscriber.lastDay`, `HordeHandler.executedDay`, `BloodMoonHandler.lastCheckTick/announcedNight`, `BlueMoonHandler`, `NightCrowdHandler`, `SupplyDropHandler`, `BossSpawnHandler.BOSS_BARS`, `StorageIndex`, `RemoteVillageInfection`, `ZombieCapHandler`, `VariantAbilities`, `ZombieDensityController`, `TextureFallback`. Без этого ключи суток и ночей прошлого мира совпадали с новым, и события «не срабатывали».

На клиенте `EventClientState.clear()` вызывается на `ClientPlayerNetworkEvent.LoggingOut` и `LoggingIn` — иначе небо и туман прошлого мира оставались на экране. Рассылка `EventSyncPacket` идёт по измерению (`sendToPlayersInDimension`), а не всем игрокам сервера.

### Загрузка повреждённых данных

`EventState.load` пропускает записи, которых нет в `ALL_TYPES`, и записи с нечисловым или неположительным остатком дней. Раньше строка `fog:-5` или `unknown_type:2` из мусора становилась активным событием.

## Тесты

`EventSchedulerGameTest`, `HordeFogGameTest`, `BloodMoonGameTest`, `BlueMoonGameTest`, `SupplyDropGameTest`; `onNewDay(world, rollChances=false)` — тикер длительности без случайных стартов.

## Исходники

- `src/main/java/com/skadiproject/outbreak/EventState.java` — планировщик
- `src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java` и `SupplyCrate*`
- `src/main/java/com/skadiproject/outbreak/BloodMoonHandler.java`, `BlueMoonHandler.java`, `HordeHandler.java`
- `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`, `EventClientHandler.java`

## См. также

- [События](About-Events) — для игроков
- [Система волн](Dev-System-Wave) — откуда берётся смена дня
