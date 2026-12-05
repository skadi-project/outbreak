---
title: Тестирование
audience: developer
status: draft
source: [build.gradle, src/main/java/com/skadiproject/outbreak, PROGRESS.md]
updated: 2026-12-05
commit: 8824161
---

# Тестирование

Как запускать и писать тесты мода.

## Запуск

| Что | Команда |
|---|---|
| Сборка + юнит-тесты | `./gradlew build` |
| Только юнит-тесты (JUnit 5) | `./gradlew test` |
| Все GameTest (сервер без экрана) | `./gradlew runGameTestServer` |

Последний прогон: 112 GameTest OK (S12.3, см. PROGRESS.md). GameTest падает сборкой при провале (сервер крашится по умолчанию при отсутствии тестов — включено в run-конфигурации ModDevGradle).

## Что покрыто GameTest (15 классов, 127 методов `@GameTest`)

| Класс | Система |
|---|---|
| `InfectionDataGameTest` (2590 строк) | Стадии, лечение, счётчики, сериализация |
| `MobReplacementGameTest` (602) | Замена мобов, жители, животные |
| `EventSchedulerGameTest` | Планировщик событий, конфликты, длительность |
| `BloodMoonGameTest` / `BlueMoonGameTest` | Множители лун |
| `HordeFogGameTest` | Орда и туман |
| `SupplyDropGameTest` | Ящик с припасами |
| `VillageRaidGameTest` / `VillagerProtectionGameTest` / `RemoteVillageGameTest` | Деревни |
| `EndBlockGameTest` / `NetherGameTest` | Измерения |
| `DimensionConfigGameTest` / `ErrorHandlingGameTest` | Конфиги, устойчивость |
| `SoundEventsGameTest` | Звуковые события |

Шаблон всех тестов: `data/outbreak/structure/empty_test.nbt`, батчи по системам (например `s93BloodMoon`).

## Как написать новый GameTest

По образцу `BloodMoonGameTest`:

```java
@GameTest(template = "empty_test", batch = "myFeature")
public static void myCheck(GameHelper helper) {
    // WaveState.setWaveSilent(world, N) — смена волны без событий
    helper.startSequence().thenExecute(...).thenSucceed().finish();
}
```

Класс — `@GameTestHolder`-структура проекта (см. существующие файлы); `setWaveSilent` и `EventState.onNewDay(world, rollChances=false)` — тестовые гейты без побочных эффектов.

## Ручная проверка в игре

`/outbreak wave set N`, `/outbreak day 100` (Безумие), `/outbreak infect @s 2`, `/outbreak event start <type>`, `/outbreak stress 100` — быстрый прогон состояний. Всё, что требует экрана (HUD, текстуры, звуки), — проверяет человек по `docs/_meta/REVIEW.md`.

## Исходники

- `build.gradle` — конфигурация test/runGameTestServer
- `src/main/java/com/skadiproject/outbreak/*GameTest.java`

## См. также

- [debugging.md](Dev-Debugging) — отладка
- [testing в PROGRESS.md]../../PROGRESS.md — журнал прогонов
