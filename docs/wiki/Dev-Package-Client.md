---
title: Пакет client
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveHUD.java, src/main/java/com/skadiproject/outbreak/WaveHUDRenderer.java, src/main/java/com/skadiproject/outbreak/EventClientHandler.java, src/main/java/com/skadiproject/outbreak/InfectionSymptomsHandler.java, src/main/java/com/skadiproject/outbreak/InfectedZombieRenderer.java, src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java, src/main/java/com/skadiproject/outbreak/InfectedZombieVillagerRenderer.java, src/main/java/com/skadiproject/outbreak/ZombieGlowLayer.java, src/main/java/com/skadiproject/outbreak/ZombieEmpoweredLayer.java, src/main/java/com/skadiproject/outbreak/ZombieRotLayer.java, src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java, src/main/java/com/skadiproject/outbreak/LimbHUD.java, src/main/java/com/skadiproject/outbreak/LimbHUDState.java]
updated: 2026-12-20
commit: d12bc7c
---

# Пакет client

Клиентская часть: HUD, симптомы заражения, эффекты событий, рендер зомби.

## Назначение

Только отображение. Все данные приходят пакетами (`wave_sync`, `zombie_sync`, `infection_sync`, `event_sync`, `limb_sync`); расчётов геймплея на клиенте нет.

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `WaveHUD` / `WaveHUDRenderer` | Индикатор волны (клиентский конфиг `hud*`) | `onRenderGuiPost` (`RenderGuiEvent.Post`) |
| `WaveHUDPacketHandler` | Приём `wave_sync`/`zombie_sync` | обновление клиентского состояния |
| `InfectionSymptomsHandler` | Сердцебиение (`heartbeatEnabled`), затемнение экрана, бейдж стадии, таймеры заражения/Нижнего мира (`infectionTimerEnabled`, `infectionTimerNetherOnly`) | `onClientTickPost`, `onRenderGuiPost` |
| `EventClientHandler` / `EventClientState` | Эффекты событий: туман, цвет неба кровавой луны | `onComputeFogColor`, `onRenderFog`, `onClientTick` |
| `InfectedZombieClient` | Регистрация рендереров зомби (`InfectedZombieRenderer`, `InfectedZombieVillagerRenderer`) | `onRegisterRenderers` |
| `InfectedZombieRenderer` | Текстура зомби по `TextureRegistry`; навешивает три слоя; масштаб модели босса | `getTextureLocation`, `scale` |
| `InfectedZombieVillagerRenderer` | Собственная текстура зомби-жителя (`customZombieVillager`) | `getTextureLocation` |
| `ZombieGlowLayer` | Слой свечения `RenderType.eyes` у 17 видов | `render` |
| `ZombieEmpoweredLayer` | Слой усиленного облика босса второго круга | `render` |
| `ZombieRotLayer` | Слой «гниль» у двойника игрока (`double_rot.png`) | `render` |
| `ClientPerfHandler` | Клиентская команда `/outbreak perf`: замер времени кадра, переключение `customModels` | `onRegisterCommands`, `onClientTick` |
| `LimbHUDState` | Копия прочностей частей с сервера (`LimbSyncPacket` → `accept`), вспышка урона | `accept`, `isFlashing` |
| `LimbHUD` | Силуэт частей 4×8: цвета по доле, мигание кровотечения, белая рамка урона | `onRenderGuiPost` |
| `PerfVerdict` | Оценка двух замеров кадра и сравнение с `maxFpsDropPercent` (клиентских зависимостей нет, проверяется серверным тестом) | `evaluate` |

## Как это работает

```mermaid
flowchart LR
    S[Сервер] -- wave_sync/zombie_sync/infection_sync/event_sync/limb_sync --> C[Клиентские состояния]
    C --> H[WaveHUD: RenderGuiEvent.Post]
    C --> I[InfectionSymptomsHandler: ClientTick + GUI]
    C --> L[LimbHUD: RenderGuiEvent.Post]
    C --> E[EventClientHandler: туман и небо]
    E --> F[ViewportEvent.ComputeFogColor]
```

Симптомы: интервалы сердцебиения `HEARTBEAT_INTERVALS[stage]` — короче с каждой стадией; звук — событие мода `outbreak:heartbeat` (звучание в `sounds.json`). Силуэт частей: сетка 4×8 «пикселей», `fill` без текстур; HUD не рисуется до первого пакета (`LimbHUDState.isReceived`).

## Данные

`EventClientState` — клиентская копия активных событий; `WaveHUDPacketHandler` хранит волну/день/лимит; `LimbHUDState` — копию прочностей частей и `lastDamageTick` (вспышка).

## Конфиг

Клиентский (`ClientConfig`): `hudEnabled`, `hudX`, `hudY`, `hudScale`, `hudShowCap`, `heartbeatEnabled`, `screenEffectsEnabled`, `symptomsBadgeEnabled`, `infectionTimerEnabled`, `infectionTimerNetherOnly`, `customModels`, `modelGlow`, `customZombieVillager`, `maxFpsDropPercent`, `limbHudEnabled`, `limbHudX`, `limbHudY`, `limbHudScale`.

Внешний вид:
- `customModels=false` — рендерер отдаёт текстуру 1.0; слои проверяют ту же настройку и не рисуются.
- `modelGlow=false` — слой свечения не включается (`ZombieGlowLayer`).
- `customZombieVillager=false` — `InfectedZombieVillagerRenderer` вызывает `super.getTextureLocation`, то есть ванильную текстуру.
- `maxFpsDropPercent` — только порог вердикта `PerfVerdict` в `/outbreak perf measure`.

`TextureFallback` кэширует решение по id, поэтому изменение настроек и смена ресурспака требуют сброса кэша — он происходит на `ResourceManager`-reload (`F3+T`).

## Как расширять

[how-to-add-sound-and-lang](Dev-HowTo-Sound-And-Lang); новый HUD-элемент — по образцу `WaveHUD` на `RenderGuiEvent.Post`.

## Подводные камни

- Классы клиента нельзя загружать на выделенном сервере: все в `@EventBusSubscriber(value = Dist.CLIENT)` или регистрируются через `InfectedZombieClient`.
- Текстура вида — путь без `assets/outbreak/` и без `.png` в JSON вида.

## Тесты

`SoundEventsGameTest` — звуковые события; визуальное — проверяет человек (см. `docs/_meta/REVIEW.md`).

## Исходники

- `src/main/java/com/skadiproject/outbreak/WaveHUD.java`, `WaveHUDRenderer.java`, `WaveHUDPacketHandler.java`
- `src/main/java/com/skadiproject/outbreak/InfectionSymptomsHandler.java`
- `src/main/java/com/skadiproject/outbreak/EventClientHandler.java`, `EventClientState.java`
- `src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java`, `InfectedZombieRenderer.java`, `InfectedZombieVillagerRenderer.java`
- `src/main/java/com/skadiproject/outbreak/ZombieGlowLayer.java`, `ZombieEmpoweredLayer.java`, `ZombieRotLayer.java`
- `src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java`
- `src/main/java/com/skadiproject/outbreak/LimbHUD.java`, `LimbHUDState.java` — HUD частей тела
- `src/main/java/com/skadiproject/outbreak/TextureRegistry.java`, `TextureFallback.java` — данные, но используются клиентом
