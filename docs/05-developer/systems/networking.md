---
title: Сеть и пакеты
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java, src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java, src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java, src/main/java/com/skadiproject/outbreak/EventSyncPacket.java]
updated: 2026-12-05
commit: 4521d12
---

# Сеть и пакеты

Синхронизация состояния сервер → клиент. Клиент ничего не отправляет (все команды — ванильный механизм `/outbreak`).

## Пакеты

| ID | Поля | Когда |
|---|---|---|
| `outbreak:wave_sync` | wave, day, timeToNextWave, madness | вход игрока, `LevelEvent.Load`, смена волны/суток, `/outbreak wave`, `/outbreak day`, `/outbreak madness` |
| `outbreak:zombie_sync` | cap | вход игрока, `/outbreak cap` |
| `outbreak:infection_sync` | stage | вход игрока, смена стадии (`InfectionSyncPacket.sendCurrent`, `send`) |
| `outbreak:event_sync` | список активных событий | вход игрока (`sendToPlayer`), старт/конец события (`sendToAll`) |

## Регистрация

Каждый пакет сам регистрируется: `@EventBusSubscriber`-метод `onRegisterPayloadHandlers(RegisterPayloadHandlersEvent)` на **мод-шине**:

```java
// src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java
PayloadRegistrar registrar = event.registrar("1");
registrar.playToClient(TYPE, STREAM_CODEC, WaveSyncPacket::handle);
```

Версия протокола — «1» у всех пакетов.

## Обработка на клиенте

`WaveSyncPacket.handle` и `ZombieSyncPacket.handle` обновляют данные `WaveHUDPacketHandler`; `InfectionSyncPacket` — данные `InfectionSymptomsHandler`; `EventSyncPacket` — `EventClientState`. Обработчики выполняются на клиентском потоке и вызывают `client.execute(...)` там, где нужен главный поток.

## Отправка с сервера

`PacketDistributor.sendToPlayer(player, packet)` и `sendToAll`-обёртки внутри пакетных классов. Отправка при входе: `Outbreak.onPlayerLoggedIn` и `Outbreak.onLevelLoad` (первичная синхронизация всем в мире).

## Как добавить пакет

Скопируйте шаблон любого из четырёх классов: record + `TYPE`/`ID` + STREAM_CODEC + `register` + обработчик. См. [events-reference](../../06-reference/events-reference.md) для контекста регистрации.

## Исходники

- `src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java` (78 строк)
- `src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java`
- `src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java`
- `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`

## См. также

- [06-reference/network-reference.md](../../06-reference/network-reference.md) — таблица
- [data-and-persistence.md](data-and-persistence.md) — что хранится на сервере
