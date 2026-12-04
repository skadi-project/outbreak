---
title: Клиентский конфиг
audience: player
status: draft
source: [src/main/java/com/skadiproject/outbreak/ClientConfig.java]
updated: 2026-12-05
commit: bb37a1d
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

## Пример

```toml
hudEnabled = true
hudX = 8
hudY = 12
hudScale = 1.5
hudShowCap = true
heartbeatEnabled = false
```

> **Не проверено в игре.** Как эффекты выглядят и звучат — проверяется человеком (см. `docs/_meta/REVIEW.md`).

## См. также

- [06-reference/config-reference.md](../06-reference/config-reference.md) — общий список ключей
- [overview.md](overview.md) — где лежит файл и как менять
