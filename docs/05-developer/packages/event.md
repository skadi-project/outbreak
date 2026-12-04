---
title: Пакет event
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/EventState.java, src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java, src/main/java/com/skadiproject/outbreak/BloodMoonHandler.java, src/main/java/com/skadiproject/outbreak/BlueMoonHandler.java, src/main/java/com/skadiproject/outbreak/HordeHandler.java, src/main/java/com/skadiproject/outbreak/WaveStartAnnouncer.java]
updated: 2026-12-05
commit: 4521d12
---

# Пакет event

Планировщик случайных событий мира и обработчики событий: ящик с припасами, луны, орда, туман.

## Назначение

Каждое игровое утро — бросок шанса по каждому событию; длительность в днях; состояние в SavedData.

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `EventState` | SavedData `outbreak_event_state`: активные события → оставшиеся дни; конфликты; бросок шанса | `start`, `stop`, `onNewDay`, `chanceFor`, `effectiveDurationDays` |
| `SupplyDropHandler` | Ящик с припасами: поиск точки (радиусы из конфига), спавн, толпа зомби после вскрытия | `spawnCrate` |
| `SupplyCrateBlock` / `SupplyCrateBlockEntity` | Блок и блочная сущность ящика | содержимое, `PlayerInteractEvent` |
| `BloodMoonHandler` | Кровавая луна: множители здоровья/урона/спавна/толп; красное небо (синхронизируется `event_sync`) | `onEntityJoin`, `onServerTick` |
| `BlueMoonHandler` | Голубая луна: зомби мирны, пока не спровоцированы | `onIncomingDamage` |
| `HordeHandler` | Орда: кольцо спавна (`hordeInnerRadius`..) вокруг игрока | `executeOnStart` |
| `WaveStartAnnouncer` | Анонс волны: title + `wave_siren` | `onWaveStart` |

## Как это работает

Шанс события: `min(eventChanceMax, base + eventChancePerWave * (волна − 1))`. Конфликт: Кровавая и Голубая луна не активны одновременно (`CONFLICTS`). Длительности из конфига (`event*Days`); Голубая луна сокращается с волнами (`effectiveDurationDays`: от base на 1-й волне до 1 к 9-й, в Безумии — 1). При старте/конце — сообщение всем игрокам и `EventSyncPacket.sendToAll`.

## Данные

`EventState` — SavedData (переживает перезапуск). Позиция ящика — в блочной сущности.

## Конфиг

`eventSupplyDropBase`, `eventBloodMoonBase`, `eventBlueMoonBase`, `eventHordeBase`, `eventFogBase`, `eventChancePerWave`, `eventChanceMax`, `eventBloodMoonDays`, `eventBlueMoonDays`, `eventFogDays`, `supplyDrop*`, `supplyMedItems`, `supplyFoodItems`, `supplyAntidoteChance`, `supplyCrowd*`, `bloodMoon*`, `hordeBaseSize`, `hordePerWave`, `hordeInnerRadius`.

## Как расширять

[how-to-add-event](../extending/how-to-add-event.md): добавить константу типа в `EventState.ALL_TYPES`, обработчик-тикер, ключи длительности и шанса.

## Подводные камни

- `onNewDay(world, false)` — для тестов: без случайных стартов.
- Разовые события (`supply_drop`, `horde`) длятся 1 день независимо от конфига.

## Тесты

`EventSchedulerGameTest` (планировщик), `SupplyDropGameTest`, `BloodMoonGameTest`, `BlueMoonGameTest`, `HordeFogGameTest`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/EventState.java`
- `src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java`, `SupplyCrateBlock.java`, `SupplyCrateBlockEntity.java`
- `src/main/java/com/skadiproject/outbreak/BloodMoonHandler.java`, `BlueMoonHandler.java`, `HordeHandler.java`
- `src/main/java/com/skadiproject/outbreak/WaveStartAnnouncer.java`
