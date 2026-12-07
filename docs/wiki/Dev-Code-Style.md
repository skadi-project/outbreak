---
title: Стиль кода
audience: developer
status: draft
source: [AGENTS.md, src/main/java/com/skadiproject/outbreak, src/main/java/com/skadiproject/outbreak/TextureFallback.java, scripts/test_compat.py]
updated: 2026-12-07
commit: 5bda116
---

# Стиль кода

Соглашения, фактически принятые в коде мода, и порядок внесения изменений.

## Соглашения

| Область | Правило | Пример из кода |
|---|---|---|
| Числа | Все пороги и множители в конфиге (`ModConfigSpec`), не в коде (правило 4) | `Config.SKILL_DOORS_WAVE` |
| Комментарии | Ссылка на задачу этапа (S7.3 и т. п.) + обоснование решения | `// S7.3: ломка блоков (PLAN.md раздел 4...)` |
| Javadoc | У публичных record/методов — назначение и контекст | `ZombieVariant` |
| Сервер/клиент | Игровая логика только на сервере; клиент — только отображение | `@EventBusSubscriber(value = Dist.CLIENT)` |
| Данные | Состояние переживает перезапуск: `SavedData`, attachment, сериализация (правило 5) | `WaveState`, `InfectionData` |
| Производительность | Частотные ключи, бюджеты, кэши (правило 6) | `PerformanceBudget`, `StorageIndex`, `TextureFallback` (кэш проверок текстуры) |
| Имена классов | Тематические, без суффиксов Manager/Handler без причины | `WaveStartAnnouncer`, `HordeHandler` |
| Обработка ошибок | Безопасные fallback (вне диапазона конфига — дефолт NeoForge; пропавшая текстура — вид 1.0); `ErrorHandlingGameTest` проверяет устойчивость | `TextureFallback` |
| Клиентский код | Не попадает в общие классы: сторож `scripts/test_compat.py` (иначе падает выделенный сервер) | `TextureRegistry` (без клиентских зависимостей) |
| Русский в комментариях/сообщениях | Допустим и принят для сообщений игрокам и комментариев задач | `EventState.start` |
| Предупреждения в лог | Не спамить: одно предупреждение на идентификатор (`WarnOnce.first("категория:" + id)`) | `EggColors`, `InfectedZombieEggItem` |
| Внешние данные | Данные из компонентов/сети проверять до обращения к реестрам: `ResourceLocation.isValidPath`, кодеки возвращают `DataResult.error` вместо исключения | `InfectedZombieEggItem` |

## Как предлагать изменения

1. Описание проблемы/идеи в issue.
2. Ветка от `main`.
3. Реализация с `./gradlew build` (юнит-тесты) и `./gradlew runGameTestServer` (GameTest) — зелёные обязательно.
4. Pull request со ссылкой на issue.

## Правила коммитов

- `S?.??: краткое описание` — задачи плана.
- `docs: ...` — документация; `docs(code): ...` — только Javadoc/комментарии.
- `fix: ...` — регрессии; `refactor: ...` — рефакторинг отдельным коммитом.

## См. также

- [Точки расширения](Dev-Extension-Points)
- [Сборка и публикация](Dev-Build-And-Release)
