---
title: Система событий
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/EventState.java]
updated: 2026-12-05
commit: 301053e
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

## Хранение

`EventState` — SavedData `outbreak_event_state` (карта «тип → оставшиеся дни»), переживает перезапуск сервера.

## Тесты

`EventSchedulerGameTest`, `HordeFogGameTest`, `BloodMoonGameTest`, `BlueMoonGameTest`, `SupplyDropGameTest`; `onNewDay(world, rollChances=false)` — тикер длительности без случайных стартов.

## Исходники

- `src/main/java/com/skadiproject/outbreak/EventState.java` — планировщик
- `src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java` и `SupplyCrate*`
- `src/main/java/com/skadiproject/outbreak/BloodMoonHandler.java`, `BlueMoonHandler.java`, `HordeHandler.java`
- `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`, `EventClientHandler.java`

## См. также

- [01-about/events.md](../../01-about/events.md) — для игроков
- [wave-system.md](wave-system.md) — откуда берётся смена дня
