---
title: Пакет client
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveHUD.java, src/main/java/com/skadiproject/outbreak/WaveHUDRenderer.java, src/main/java/com/skadiproject/outbreak/EventClientHandler.java, src/main/java/com/skadiproject/outbreak/InfectionSymptomsHandler.java, src/main/java/com/skadiproject/outbreak/InfectedZombieRenderer.java, src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java]
updated: 2026-12-05
commit: 4521d12
---

# Пакет client

Клиентская часть: HUD, симптомы заражения, эффекты событий, рендер зомби.

## Назначение

Только отображение. Все данные приходят пакетами (`wave_sync`, `zombie_sync`, `infection_sync`, `event_sync`); расчётов геймплея на клиенте нет.

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `WaveHUD` / `WaveHUDRenderer` | Индикатор волны (клиентский конфиг `hud*`) | `onRenderGuiPost` (`RenderGuiEvent.Post`) |
| `WaveHUDPacketHandler` | Приём `wave_sync`/`zombie_sync` | обновление клиентского состояния |
| `InfectionSymptomsHandler` | Сердцебиение (`heartbeatEnabled`), затемнение экрана, бейдж стадии | `onClientTickPost`, `onRenderGuiPost` |
| `EventClientHandler` / `EventClientState` | Эффекты событий: туман, цвет неба кровавой луны | `onComputeFogColor`, `onRenderFog`, `onClientTick` |
| `InfectedZombieClient` | Регистрация рендерера | `onRegisterRenderers` |
| `InfectedZombieRenderer` | Текстура зомби по виду (`ZombieVariant.textureLocation`) | — |

## Как это работает

```mermaid
flowchart LR
    S[Сервер] -- wave_sync/zombie_sync/infection_sync/event_sync --> C[Клиентские состояния]
    C --> H[WaveHUD: RenderGuiEvent.Post]
    C --> I[InfectionSymptomsHandler: ClientTick + GUI]
    C --> E[EventClientHandler: туман и небо]
    E --> F[ViewportEvent.ComputeFogColor]
```

Симптомы: интервалы сердцебиения `HEARTBEAT_INTERVALS[stage]` — короче с каждой стадией; звук — событие мода `outbreak:heartbeat` (звучание в `sounds.json`).

## Данные

`EventClientState` — клиентская копия активных событий; `WaveHUDPacketHandler` хранит волну/день/лимит.

## Конфиг

Клиентский (`ClientConfig`): `hudEnabled`, `hudX`, `hudY`, `hudScale`, `hudShowCap`, `heartbeatEnabled`, `screenEffectsEnabled`, `symptomsBadgeEnabled`.

## Как расширять

[how-to-add-sound-and-lang](../extending/how-to-add-sound-and-lang.md); новый HUD-элемент — по образцу `WaveHUD` на `RenderGuiEvent.Post`.

## Подводные камни

- Классы клиента нельзя загружать на выделенном сервере: все в `@EventBusSubscriber(value = Dist.CLIENT)` или регистрируются через `InfectedZombieClient`.
- Текстура вида — путь без `assets/outbreak/` и без `.png` в JSON вида.

## Тесты

`SoundEventsGameTest` — звуковые события; визуальное — проверяет человек (см. `docs/_meta/REVIEW.md`).

## Исходники

- `src/main/java/com/skadiproject/outbreak/WaveHUD.java`, `WaveHUDRenderer.java`, `WaveHUDPacketHandler.java`
- `src/main/java/com/skadiproject/outbreak/InfectionSymptomsHandler.java`
- `src/main/java/com/skadiproject/outbreak/EventClientHandler.java`, `EventClientState.java`
- `src/main/java/com/skadiproject/outbreak/InfectedZombieClient.java`, `InfectedZombieRenderer.java`
