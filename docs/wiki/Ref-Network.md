---
title: Сетевые пакеты
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveSyncPacket.java, src/main/java/com/skadiproject/outbreak/ZombieSyncPacket.java, src/main/java/com/skadiproject/outbreak/InfectionSyncPacket.java, src/main/java/com/skadiproject/outbreak/EventSyncPacket.java, src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java, src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java]
updated: 2026-12-20
commit: d12bc7c
---

# Сетевые пакеты

Мод использует 5 пакетов, все направлены **сервер → клиент**. Регистрация — в `RegisterPayloadHandlersEvent` (мод-шина), `PayloadRegistrar` с версией протокола «1».

| ID | Класс | Направление | Поля | Обработчик | Когда отправляется |
|---|---|---|---|---|---|
| `outbreak:wave_sync` | `WaveSyncPacket` | сервер → клиент | `wave: int`, `day: int`, `timeToNextWave: int`, `madness: boolean` | клиентский handler внутри класса → `WaveHUDPacketHandler`/`WaveHUD` | Вход игрока, загрузка мира, смена волны/суток/безумия |
| `outbreak:zombie_sync` | `ZombieSyncPacket` | сервер → клиент | `maxZombiesPerPlayer: int` | клиентский handler внутри класса | Вход игрока, загрузка мира, `/outbreak cap player` |
| `outbreak:infection_sync` | `InfectionSyncPacket` | сервер → клиент | `stage: int` | клиентский handler внутри класса → `InfectionSymptomsHandler` | Вход игрока, смена стадии заражения (`InfectionSyncPacket.sendCurrent`) |
| `outbreak:event_sync` | `EventSyncPacket` | сервер → клиент | `bloodMoon: boolean`, `blueMoon: boolean`, `fog: boolean` | клиентский handler внутри класса → `EventClientState`, `EventClientHandler` | Вход или смена измерения (`sendToPlayer`: вне Верхнего мира все флаги `false`); старт или завершение события (`sendToAll` в Верхнем мире) |
| `outbreak:limb_sync` | `LimbSyncPacket` | сервер → клиент | `hp: int[6]`, `maxHp: int[6]` (порядок `Limb.values()`), `bleeding: boolean`; ручной кодек по `FriendlyByteBuf` | клиентский handler внутри класса → `LimbHUDState.accept` | Вход игрока (`sendCurrent` без фильтра), после тик-пересчёта — **только при изменении** (`sendIfChanged`, снапшот в `WeakHashMap<UUID, …>`), мгновенно при лечении/командах/смерти |

## Синхронизация сущности зомби

Вид, происхождение, круг босса и состояние умения идут не отдельными пакетами, а через **synched entity data** `InfectedZombie` (ванильный механизм, пакеты `clientbound/entity_data`):

| `EntityDataAccessor` | Тип | Что |
|---|---|---|
| `DATA_ID_VARIANT` | int | числовой код варианта |
| `DATA_ID_VARIANT_ID` | String | id вида (текстура, атрибуты) |
| `DATA_ID_ORIGIN` | int | код `MobOrigins` |
| `DATA_ID_ABILITY` | byte | `AbilityState` для позы |
| `DATA_ID_BOSS_ROUND` | byte | круг босса (усиленный облик) |
| `DATA_ID_PLAYER_UUID`, `DATA_ID_PLAYER_NAME` | Optional\<UUID\>, String | у двойника игрока |

Поэтому клиент выбирает нужную текстуру, слой и [имя заражённого](About-Zombies) без отдельного пакета Outbreak.

## Как добавить пакет

Паттерн в коде: record с `CustomPacketPayload.Type` и статическим `ID` (`ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "имя")`), статический метод `register(PayloadRegistrar)` и `@EventBusSubscriber`-обработчик `onRegisterPayloadHandlers`. Отправка — `PacketDistributor.sendToPlayer(...)` или `sendToAll`. `LimbSyncPacket` показывает два дополнительных приёма: ручной `StreamCodec` по `FriendlyByteBuf` (когда полей больше, чем позволяет `StreamCodec.composite`) и содержательный `equals`/`hashCode` для record с массивами (нужен фильтру «отправлять только при изменении»). Подробное руководство: [как добавить пакет](Dev-Extension-Points).

## См. также

- [Сеть и пакеты](Dev-System-Networking) — поток данных клиент/сервер
- [Производительность внешнего вида](Dev-Model-Performance) — слой свечения и усиления рисуются по synched-данным
