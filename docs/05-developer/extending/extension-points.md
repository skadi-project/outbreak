---
title: Точки расширения
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak]
updated: 2026-12-05
commit: 9301647
---

# Точки расширения

Честный список: что можно расширять без правки ядра мода, а что — внутренняя реализация.

## Стабильные точки расширения

| Точка | Как | Проверено |
|---|---|---|
| Виды зомби | JSON в `data/outbreak/zombie_variants/` (датапак). Кодек `ZombieVariant`, reload-листенер | GameTest + сборка |
| Рецепты и лут | Датапак: `data/outbreak/recipe/`, `data/outbreak/loot_table/`, loot modifiers | — |
| Конфиг | Ключи `Config`/`ClientConfig` — все числа мода | — |
| Команды | Ванильный `/outbreak` — тестовый вход во все системы | — |
| Звуки через `sounds.json` | Переопределение звучания событий мода | `SoundEventsGameTest` |
| Переводы | `assets/outbreak/lang/*.json` | — |

## Внутренняя реализация (может меняться без предупреждения)

- Классы в `com.skadiproject.outbreak` — мод не публикует API-артефакт; зависимости от классов не поддерживаются.
- Канал `WaveEvents`/`WaveEventListener` — внутренний pub/sub, не NeoForge-событие.
- Формат SavedData (`outbreak_wave_state`, `outbreak_event_state`) и attachment `infection_data` — обратная совместимость NBT поддерживается модом, но структура не документирована как API.
- Пакеты (`outbreak:*_sync`) — версия протокола «1», формат полей может расширяться.
- ID видов зомби (`outbreak:summon`, текстуры) — меняются при переработке контента.

## Правила совместимости для дополнений

1. Расширяйтесь данными (JSON, датапаки), а не кодом, где возможно.
2. Если всё же нужен код — мод подключается как обычная зависимость через `build.gradle` (см. [writing-an-addon](writing-an-addon.md)); при каждом обновлении Outbreak сверяйте `CHANGELOG.md`.
3. Не дублируйте системы мода (свой лимит зомби поверх `ZombieCapHandler` конфликтует).

## См. также

- [how-to-add-zombie-variant](how-to-add-zombie-variant.md)
- [writing-an-addon](writing-an-addon.md)
- [../code-style.md](../code-style.md)
