---
title: Сетевые пакеты
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java, src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java, src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java, src/main/java/com/skadiproject/outbreak/EventSyncPacket.java]
updated: 2026-12-05
commit: 6ee6dcd
---

# Сетевые пакеты

Мод использует 4 пакета, все направлены **сервер → клиент**. Регистрация — в `RegisterPayloadHandlersEvent` (мод-шина), `PayloadRegistrar` с версией протокола «1».

| ID | Класс | Направление | Поля | Обработчик | Когда отправляется |
|---|---|---|---|---|---|
| `outbreak:wave_sync` | `WaveSyncPacket` | сервер → клиент | `wave: int`, `day: int`, `timeToNextWave: int`, `madness: boolean` | клиентский handler внутри класса → `WaveHUDPacketHandler`/`WaveHUD` | Вход игрока, загрузка мира, смена волны/суток/безумия |
| `outbreak:zombie_sync` | `ZombieSyncPacket` | сервер → клиент | `cap: int` | клиентский handler внутри класса | Вход игрока, загрузка мира, `/outbreak cap` |
| `outbreak:infection_sync` | `InfectionSyncPacket` | сервер → клиент | `stage: int` | клиентский handler внутри класса → `InfectionSymptomsHandler` | Вход игрока, смена стадии заражения (`InfectionSyncPacket.sendCurrent`) |
| `outbreak:event_sync` | `EventSyncPacket` | сервер → клиент | список активных событий | клиентский handler внутри класса → `EventClientState`, `EventClientHandler` | Вход игрока, старт/конец события (`EventSyncPacket.sendToPlayer`, `sendToAll`) |

## Как добавить пакет

Паттерн в коде: record с `CustomPacketPayload.Type` и статическим `ID` (`ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "имя")`), статический метод `register(PayloadRegistrar)` и `@EventBusSubscriber`-обработчик `onRegisterPayloadHandlers`. Отправка — `PacketDistributor.sendToPlayer(...)` или `sendToAll`. Подробное руководство: [как добавить пакет](../05-developer/extending/extension-points.md).

## См. также

- [05-developer/systems/networking.md](../05-developer/systems/networking.md) — поток данных клиент/сервер
