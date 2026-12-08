---
title: Клиентский конфиг
audience: player
status: draft
source: [src/main/java/com/skadiproject/outbreak/ClientConfig.java, src/main/java/com/skadiproject/outbreak/PerfVerdict.java]
updated: 2026-12-07
commit: 13088df
---

# Клиентский конфиг

Настройки интерфейса игрока. Файл: `config/outbreak-client.toml` — у каждого игрока свой, на сервер не влияет. Ключи — из `ClientConfig.java`.

## HUD волны

| Ключ | Тип | По умолчанию | Диапазон | Описание |
|---|---|---|---|---|
| `hudEnabled` | логический | `true` | — | Показывать индикатор волны |
| `hudX` | число | `4` | 0–4096 | Отступ HUD от левого края (пиксели) |
| `hudY` | число | `4` | 0–4096 | Отступ HUD от верхнего края (пиксели) |
| `hudScale` | число | `1.0` | 0.5–4.0 | Масштаб текста HUD |
| `hudShowCap` | логический | `false` | — | Показывать лимит зомби на HUD |

## Симптомы заражения

| Ключ | Тип | По умолчанию | Диапазон | Описание |
|---|---|---|---|---|
| `heartbeatEnabled` | логический | `true` | — | Звук сердцебиения при заражении (чаще и громче с каждой стадией) |
| `screenEffectsEnabled` | логический | `true` | — | Пульсирующее затемнение экрана при заражении (красная overlay на 3-й стадии) |
| `symptomsBadgeEnabled` | логический | `true` | — | Бейдж стадии заражения на HUD |

## Внешний вид зомби (1.1)

Ключи из раздела S14.2/S16.5 `ClientConfig.java`. Файл: `config/outbreak-client.toml`.

| Ключ | Тип | По умолчанию | Диапазон | Описание |
|---|---|---|---|---|
| `customModels` | логический | `true` | — | Новые текстуры 1.1; `false` возвращает вид 1.0 |
| `modelGlow` | логический | `true` | — | Слои свечения (глаза, вены) поверх текстур |
| `customZombieVillager` | логический | `true` | — | Собственная текстура зомби-жителя (слои профессии сохраняются) |
| `maxFpsDropPercent` | число | `15` | 0–100 | Допустимая потеря FPS при замере (`/outbreak perf measure`), проценты |

`customModels` переключается на лету командой `/outbreak perf models on|off`
(она меняет ключ и сохраняет файл). Рендерер и слои читают ключ на каждом
кадре, поэтому смена `customModels` и `modelGlow` действует сразу. Кэш
`TextureFallback` (какая текстура реально нашлась) сбрасывается при
перезагрузке ресурсов `F3+T` — после смены ресурспака дайте игре
перезагрузить ресурсы.

`maxFpsDropPercent` — только порог для вердикта команды замера: сама
команда не меняет графику, а сравнивает два замера (с моделями и без) и
говорит, уложились ли вы в бюджет. Бюджет 1.1: потеря не больше 15%.
Фактический замер на RTX 5060 — 8,9% на 100 зомби (см.
[производительность внешнего вида](Dev-Model-Performance)).

## Пример

```toml
hudEnabled = true
hudX = 8
hudY = 12
hudScale = 1.5
hudShowCap = true
heartbeatEnabled = false
customModels = true
modelGlow = true
customZombieVillager = true
maxFpsDropPercent = 15
```

## См. также

- [Справочник конфига](Ref-Config) — общий список ключей
- [О моде](About-Overview) — где лежит файл и как менять
