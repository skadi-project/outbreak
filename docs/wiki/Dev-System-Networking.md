---
title: Сеть и пакеты
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java, src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java, src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java, src/main/java/com/skadiproject/outbreak/EventSyncPacket.java, src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java, src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java]
updated: 2026-12-20
commit: 27d4674
---

# Сеть и пакеты

Синхронизация состояния сервер → клиент. Клиент ничего не отправляет (все команды — ванильный механизм `/outbreak`).

## Пакеты

| ID | Поля | Когда |
|---|---|---|
| `outbreak:wave_sync` | wave, day, timeToNextWave, madness | вход игрока, `LevelEvent.Load`, смена волны/суток, `/outbreak wave`, `/outbreak day`, `/outbreak madness` |
| `outbreak:zombie_sync` | cap (лимит на игрока) | вход игрока, `/outbreak cap player` (всем игрокам) |
| `outbreak:infection_sync` | stage, ticksLeft, netherTicks | вход игрока, смена стадии, раз в секунду в Нижнем мире и при идущем заражении (`InfectionSyncPacket.sendCurrent`, `sendStage`) |
| `outbreak:event_sync` | bloodMoon, blueMoon, fog (boolean) | вход или смена измерения (`sendToPlayer`: вне Верхнего мира все флаги `false`), старт/конец события (`sendToAll` в Верхнем мире) |
| `outbreak:limb_sync` | hp[6], maxHp[6], bleeding | вход игрока (`sendCurrent`), после тик-пересчёта и точек лечения/команд — **только при изменении** (`sendIfChanged`) |

## Регистрация

Каждый пакет сам регистрируется: `@EventBusSubscriber`-метод `onRegisterPayloadHandlers(RegisterPayloadHandlersEvent)` на **мод-шине**:

```java
// src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java
PayloadRegistrar registrar = event.registrar("1");
registrar.playToClient(TYPE, STREAM_CODEC, WaveSyncPacket::handle);
```

Версия протокола — «1» у всех пакетов.

## Обработка на клиенте

`WaveSyncPacket.handle` и `ZombieSyncPacket.handle` обновляют данные `WaveHUDPacketHandler`; `InfectionSyncPacket` — `InfectionSymptomsHandler` (стадия, тики до перехода, счётчик Нижнего мира); `EventSyncPacket` — `EventClientState`; `LimbSyncPacket` — `LimbHUDState.accept` (клиентская статика с вспышкой урона). Обработчики выполняются на клиентском потоке и вызывают `client.execute(...)` там, где нужен главный поток.

## Отправка с сервера

`PacketDistributor.sendToPlayer(player, packet)` и `sendToAll`-обёртки внутри пакетных классов. Отправка при входе: `Outbreak.onPlayerLoggedIn` и `Outbreak.onLevelLoad` (первичная синхронизация всем в мире).

`LimbSyncPacket` — единственный пакет с фильтром «отправлять только при изменении»: сервер держит слабую карту `WeakHashMap<UUID, LimbSyncPacket>` последних снапшотов; тик-обработчик вызывает `sendIfChanged(player)` после каждого пересчёта. Ручной `StreamCodec` по `FriendlyByteBuf` — полей больше, чем позволяет `StreamCodec.composite`.

## Как добавить пакет

Скопируйте шаблон любого из пяти классов: record + `TYPE`/`ID` + STREAM_CODEC + `register` + обработчик. См. [события NeoForge](Ref-Events) для контекста регистрации.

## Исходники

- `src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java`
- `src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java`
- `src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java`
- `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`
- `src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java`

## См. также

- [Сетевые пакеты](Ref-Network) — таблица
- [Данные и сохранение](Dev-System-Persistence) — что хранится на сервере
