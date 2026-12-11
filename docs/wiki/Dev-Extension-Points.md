---
title: Точки расширения
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/LimbData.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java]
updated: 2026-12-11
commit: bd5d9c1
---

# Точки расширения

Честный список: что можно расширять без правки ядра мода, а что — внутренняя реализация.

## Стабильные точки расширения

| Точка | Как | Проверено |
|---|---|---|
| Виды зомби | JSON в `data/outbreak/zombie_variants/` (датапак). Кодек `ZombieVariant`, reload-листенер | GameTest + сборка |
| Рецепты и лут | Датапак: `data/outbreak/recipe/`, `data/outbreak/loot_table/`, loot modifiers | — |
| Текстуры зомби | Свой PNG `assets/outbreak/textures/entity/infected_zombie/<id>.png` (и `_glow`, `_empowered`) — без правки кода | `TextureRegistryGameTest` |
| Конфиг | Ключи `Config`/`ClientConfig` — все числа мода | — |
| Команды | Ванильный `/outbreak` — тестовый вход во все системы | — |
| Звуки через `sounds.json` | Переопределение звучания событий мода | `SoundEventsGameTest` |
| Переводы | `assets/outbreak/lang/*.json` | — |
| Яйца призыва | Один предмет `infected_zombie_egg` + компонент `outbreak:zombie_spawn`; новый вид/носитель из каталога получает яйцо без правки списков | `ZombieEggGameTest` (1.2) |

## Внутренняя реализация (может меняться без предупреждения)

- Классы в `com.skadiproject.outbreak` — мод не публикует API-артефакт; зависимости от классов не поддерживаются.
- Канал `WaveEvents`/`WaveEventListener` — внутренний pub/sub, не NeoForge-событие.
- Формат SavedData (`outbreak_wave_state`, `outbreak_event_state`) и attachment `infection_data`/`limb_data` — обратная совместимость NBT поддерживается модом (в `limb_data` полная часть пишется как `-1`, значения выше максимума приравниваются к «здоров»), но структура не документирована как API.
- Пакеты (`outbreak:*_sync`) — версия протокола «1», формат полей может расширяться.
- ID видов зомби (`outbreak:summon`, текстуры) — меняются при переработке контента.
- `TextureRegistry`/`TextureFallback`/рендереры и слои (`Zombie*Layer`) — клиентская реализация внешнего вида; стабильно расширять через ресурсы (PNG), не через эти классы.
- Вкладка Креатива `outbreak:outbreak` и её наполнение из реестров (`CreativeTabContent`) — внутренняя реализация: новый предмет мода попадает во вкладку автоматически по классификации, а состав и порядок групп могут меняться.

## Правила совместимости для дополнений

1. Расширяйтесь данными (JSON, датапаки), а не кодом, где возможно.
2. Если всё же нужен код — мод подключается как обычная зависимость через `build.gradle` (см. [writing-an-addon](Dev-Writing-An-Addon)); при каждом обновлении Outbreak сверяйте `CHANGELOG.md`.
3. Не дублируйте системы мода (свой лимит зомби поверх `ZombieCapHandler` конфликтует).

## См. также

- [Новый вид зомби](Dev-HowTo-Zombie-Variant)
- [Мод-дополнение](Dev-Writing-An-Addon)
- [Стиль кода](Dev-Code-Style)
- [Каталог моделей и текстур](Ref-Model-Catalog) — где лежат PNG и как они привязаны к id
