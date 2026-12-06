---
title: Архитектура
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/InfectedZombieRenderer.java]
updated: 2026-12-07
commit: 13088df
---

# Архитектура

Код мода находится в одном пакете `com.skadiproject.outbreak`; логически делится на слои ниже. Разделение client/server строгое: клиентские классы (`WaveHUD`, `WaveHUDRenderer`, `InfectionSymptomsHandler`, `EventClientHandler`, `InfectedZombieClient`, `InfectedZombieRenderer`, `EventClientState`, `ClientPerfHandler`, `ZombieGlowLayer`, `ZombieEmpoweredLayer`, `ZombieRotLayer`, `InfectedZombieVillagerRenderer`) помечены `@EventBusSubscriber(value = Dist.CLIENT)` или регистрируются на клиенте.

С версии 1.1 внешний вид зомби вынесен в данные: `TextureRegistry` (id → архетип, текстура) не имеет клиентских зависимостей и проверяется серверным GameTest, а `InfectedZombieRenderer` только читает его. Поэтому на выделенном сервере нет ни одной текстуры — и это правильно.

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

## Внешний вид зомби: выбор текстуры

```mermaid
flowchart LR
    Z[InfectedZombie: variantId, origin, bossRound, playerUuid] --> R[TextureRegistry.select]
    R --> F[TextureFallback.resolve: кэш по id]
    F -->|файл есть| T[Текстура вида 1.1]
    F -->|файла нет| L[Текстура 1.0 + одно предупреждение]
    T --> RD[InfectedZombieRenderer]
    RD --> G[ZombieGlowLayer: 17 видов]
    RD --> E[ZombieEmpoweredLayer: боссы 2-го круга]
    RD --> RT[ZombieRotLayer: двойник игрока]
```

Приоритет выбора — двойник игрока → босс → вид → origin → база. Слой
включается проверкой записи реестра, поэтому у вида без слоя прохода нет.
Клиентский ключ `customModels=false` полностью возвращает вид 1.0;
кэш `TextureFallback` сбрасывается при перезагрузке ресурсов (`F3+T`).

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

- [Карта кода](Dev-Code-Map) — все классы
- [systems/](Dev-System-Wave) — сквозные описания
