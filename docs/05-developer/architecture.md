---
title: Архитектура
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak]
updated: 2026-12-05
commit: e14cffc
---

# Архитектура

Код мода находится в одном пакете `com.skadiproject.outbreak`; логически делится на слои ниже. Разделение client/server строгое: клиентские классы (`WaveHUD`, `WaveHUDRenderer`, `InfectionSymptomsHandler`, `EventClientHandler`, `InfectedZombieClient`, `InfectedZombieRenderer`, `EventClientState`) помечены `@EventBusSubscriber(value = Dist.CLIENT)` или регистрируются на клиенте.

## Слои

```mermaid
flowchart TD
    A[Регистрация: Outbreak, OutbreakSounds, ZombieVariants] --> B[Данные: WaveState, EventState, InfectionData, StorageIndex]
    B --> C[Серверная логика: WaveEventSubscriber, PlayerInfectionHandler, MobReplacementHandler, BossSpawnHandler, EventState]
    C --> D[Пакеты: WaveSyncPacket, ZombieSyncPacket, InfectionSyncPacket, EventSyncPacket]
    D --> E[Клиент: WaveHUD, InfectionSymptomsHandler, EventClientHandler, InfectedZombieRenderer]
```

- **Регистрация** — `Outbreak.java` (главный класс): реестры предметов/блоков/сущностей/звуков/attachment/лут-модификаторов, регистрация конфигов и пакетов.
- **Данные** — `SavedData` мира (`WaveState`, `EventState`, `WaveEventState`), attachment игрока (`InfectionData`), индекс хранилищ (`StorageIndex`). Всё переживает перезапуск.
- **Серверная логика** — обработчики `ServerTickEvent.Post` и событий сущностей. Вся игровая логика только на сервере.
- **Клиент** — HUD, симптомы, рендеры, эффекты тумана. Читает данные, пришедшие пакетами.

## Шины событий

- Мод-шина (`IEventBus` из конструктора `Outbreak`): регистрация реестров, `RegisterPayloadHandlersEvent`, `EntityAttributeCreationEvent`, `FMLCommonSetupEvent`.
- Игровая шина (`NeoForge.EVENT_BUS`, через `@EventBusSubscriber(modid = "outbreak")`): тики, сущности, игроки.
- Клиентская шина (`@EventBusSubscriber(value = Dist.CLIENT)`).
- Внутренний канал волн: `WaveEvents.register(WaveEventListener)` — pub/sub без NeoForge.

## Поток данных: тик сервера → экран игрока

```mermaid
sequenceDiagram
    participant T as WaveEventSubscriber (ServerTick)
    participant W as WaveState (SavedData)
    participant P as WaveSyncPacket
    participant H as WaveHUD (клиент)
    T->>W: смена суток → wave = day/10
    W->>P: sendToAll: wave, day, timeToNextWave, madness
    P->>H: клиент обновляет HUD и анонс
```

## Жизненный цикл заражения игрока

```mermaid
stateDiagram-v2
    [*] --> Стадия0: удар зомби (шанс по волне) или сырое мясо
    Стадия0 --> Стадия1: тикер PlayerInfectionHandler
    Стадия1 --> Стадия2: infectionStageSeconds прошло
    Стадия2 --> Стадия3
    Стадия3 --> [*]: превращение (LivingDeath/превращение)
    Стадия1 --> [*]: антидот (шанс cureChanceStageN)
    Стадия2 --> [*]: антидот
    Стадия3 --> [*]: антидот
```

Данные живут в attachment `outbreak:infection_data`; без `copyOnDeath` — после смерти игрок здоров.

## См. также

- [code-map.md](code-map.md) — все классы
- [systems/](systems/wave-system.md) — сквозные описания
