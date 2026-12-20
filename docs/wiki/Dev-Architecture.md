---
title: Архитектура
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/InfectedZombieRenderer.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java, src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java]
updated: 2026-12-20
commit: 27d4674
---

# Архитектура

Код мода находится в одном пакете `com.skadiproject.outbreak`; логически делится на слои ниже. Разделение client/server строгое: клиентские классы (`WaveHUD`, `WaveHUDRenderer`, `InfectionSymptomsHandler`, `EventClientHandler`, `InfectedZombieClient`, `InfectedZombieRenderer`, `EventClientState`, `ClientPerfHandler`, `ZombieGlowLayer`, `ZombieEmpoweredLayer`, `ZombieRotLayer`, `InfectedZombieVillagerRenderer`) помечены `@EventBusSubscriber(value = Dist.CLIENT)` или регистрируются на клиенте.

С версии 1.1 внешний вид зомби вынесен в данные: `TextureRegistry` (id → архетип, текстура) не имеет клиентских зависимостей и проверяется серверным GameTest, а `InfectedZombieRenderer` только читает его. Поэтому на выделенном сервере нет ни одной текстуры — и это правильно.

## Слои

```mermaid
flowchart TD
    A[Регистрация: Outbreak, OutbreakSounds, ZombieVariants] --> B[Данные: WaveState, EventState, InfectionData, LimbData, StorageIndex]
    B --> C[Серверная логика: WaveEventSubscriber, PlayerInfectionHandler, LimbDamageHandler, LimbEffectHandler, MobReplacementHandler, BossSpawnHandler, EventState]
    C --> D[Пакеты: WaveSyncPacket, ZombieSyncPacket, InfectionSyncPacket, EventSyncPacket, LimbSyncPacket]
    D --> E[Клиент: WaveHUD, InfectionSymptomsHandler, LimbHUD, EventClientHandler, InfectedZombieRenderer]
```

- **Регистрация** — `Outbreak.java` (главный класс): реестры предметов/блоков/сущностей/звуков/attachment/лут-модификаторов/компонентов данных, вкладка Креатива, регистрация конфигов и пакетов.
- **Данные** — `SavedData` мира (`WaveState`, `EventState`, `WaveEventState`), attachment игрока (`InfectionData`, `LimbData`), индекс хранилищ (`StorageIndex`). Всё переживает перезапуск.
- **Серверная логика** — обработчики `ServerTickEvent.Post`/`EntityTickEvent.Post` и событий сущностей. Вся игровая логика только на сервере.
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

## Вкладка Креатива и яйца призыва

Вкладка строится на серверной стороне как `CreativeModeTab` (мод-шина, реестр `CREATIVE_MODE_TAB`), но её содержимое и цвета яиц — вопрос клиента:

```mermaid
flowchart LR
    R[Реестр предметов outbreak] --> G[CreativeTabContent: классификация по коду]
    C[ZombieEggCatalog: 43 записи] --> G
    G --> T[Вкладка outbreak:outbreak]
    T -->|компонент zombie_spawn| K[EggColors/EggClient: тонирование слоёв]
```

- `CreativeTabContent.displayItems` перебирает реестр предметов мода и раскладывает по группам; яйца строятся из `ZombieEggCatalog` по стеку на запись.
- Список яиц — константа в коде (данные видов доступны только на сервере); GameTest `catalogMatchesData` сверяет каталог с JSON-данными. В 1.5.0 в каталоге 43 яйца: базовый зомби, 14 видов, 5 боссов и 23 носителя.
- Цвета яиц считаются на клиенте из компонента `zombie_spawn`; тон всегда непрозрачный — `ItemRenderer` 1.21.1 берёт альфу квадрата из альфы тона.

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

## Части тела: параллельный слой урона

Система 1.4.0 повторяет тот же паттерн «attachment → серверный обработчик → пакет → HUD», но по другому триггеру: урон (`LivingDamageEvent.Post`), а не тик стадий. Полное описание — [Система частей тела](Dev-System-Limbs).

```mermaid
flowchart LR
    U[Урон игроку: LivingDamageEvent.Post] --> D[LimbDamageHandler: выбор части по направлению]
    D --> L[LimbData: damage с переливом в торс]
    L --> E[LimbEffectHandler: EntityTickEvent.Post — эффекты, кровотечение, регенерация]
    E --> S[LimbSyncPacket: только при изменении]
    S --> H[LimbHUDState + LimbHUD: силуэт]
```

Слои заражения и частей не пересекаются: эффекты частей не пишутся в `InfectionData`, урона `infection`/`head_trauma`/`bleeding` в части не распределяются (защита от рекурсии в `LimbDamageHandler.isIgnored`).

## См. также

- [Карта кода](Dev-Code-Map) — все классы
- [Креатив и вкладка мода](About-Creative-Tab) — вкладка и яйца для игроков
- [systems/](Dev-System-Wave) — сквозные описания
- [Система частей тела](Dev-System-Limbs) — слой урона 1.4
