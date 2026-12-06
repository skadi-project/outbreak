---
title: Тестирование
audience: developer
status: draft
source: [build.gradle, src/main/java/com/skadiproject/outbreak, PROGRESS.md, src/main/java/com/skadiproject/outbreak/TextureRegistryGameTest.java, src/main/java/com/skadiproject/outbreak/ModelGalleryGameTest.java, src/main/java/com/skadiproject/outbreak/PerfVerdictGameTest.java]
updated: 2026-12-07
commit: 50be428
---

# Тестирование

Как запускать и писать тесты мода.

## Запуск

| Что | Команда |
|---|---|
| Сборка + юнит-тесты | `./gradlew build` |
| Только юнит-тесты (JUnit 5) | `./gradlew test` |
| Все GameTest (сервер без экрана) | `./gradlew runGameTestServer` |

Последний прогон: 205 методов `@GameTest` в 23 классах плюс 50 модульных
тестов `python3 -m unittest discover -s scripts -p "test_*.py"` (версия 1.1.0).
GameTest падает сборкой при провале (сервер крашится по умолчанию при
отсутствии тестов — включено в run-конфигурации ModDevGradle).

## Что покрыто GameTest (23 класса, 205 методов `@GameTest`)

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
| `TextureRegistryGameTest` / `TexturePipelineGameTest` / `TextureFallbackGameTest` | Реестр текстур, раскладка, откат на 1.0, кэш проверок |
| `ModelGalleryGameTest` | Галерея, метка `outbreak_gallery`, лимиты |
| `ZombieDimensionsGameTest` / `AbilityStateGameTest` | Габариты по видам, состояния умений |
| `PerfVerdictGameTest` / `WorldCompatGameTest` | Вердикт замера, совместимость миров 1.0 |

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

`/outbreak wave N`, `/outbreak day 100` (Безумие), `/outbreak infect @s 2`, `/outbreak event start <type>`, `/outbreak stress 100` — быстрый прогон состояний. Внешний вид смотрится командой `/outbreak gallery all` (стенд моделей), одна модель — `/outbreak model <id>`, усиленный облик — `/outbreak model <id> <круг>`. Замер FPS — `/outbreak perf measure <сек>`. Всё, что требует экрана (HUD, текстуры, звуки), — проверяет человек по `docs/_meta/REVIEW.md`.

## Исходники

- `build.gradle` — конфигурация test/runGameTestServer
- `src/main/java/com/skadiproject/outbreak/*GameTest.java`

## См. также

- [Отладка](Dev-Debugging) — отладка
- [Производительность внешнего вида](Dev-Model-Performance) — замер FPS
- `PROGRESS.md` — журнал прогонов
