---
title: Тестирование
audience: developer
status: draft
source: [build.gradle, src/main/java/com/skadiproject/outbreak, src/test/java/com/skadiproject/outbreak, PROGRESS.md, src/main/java/com/skadiproject/outbreak/TextureRegistryGameTest.java, src/main/java/com/skadiproject/outbreak/ModelGalleryGameTest.java, src/main/java/com/skadiproject/outbreak/PerfVerdictGameTest.java, src/main/java/com/skadiproject/outbreak/LimbDataGameTest.java, src/main/java/com/skadiproject/outbreak/LimbDamageGameTest.java, src/main/java/com/skadiproject/outbreak/LimbEffectGameTest.java]
updated: 2026-12-11
commit: 6e9b98b
---

# Тестирование

Как запускать и писать тесты мода.

## Запуск

| Что | Команда |
|---|---|
| Сборка + юнит-тесты | `./gradlew build` |
| Только юнит-тесты (JUnit 5) | `./gradlew test` |
| Все GameTest (сервер без экрана) | `./gradlew runGameTestServer` |

Последний прогон (релиз 1.4.0): 381 метод `@GameTest` в 55 классах, 36 юнит-тестов
JUnit 5 в `src/test` (включая `ResourceTextureTest`) и модульные тесты
скриптов `python3 -m unittest discover -s scripts -p "test_*.py"`.
GameTest падает сборкой при провале (сервер крашится по умолчанию при
отсутствии тестов — включено в run-конфигурации ModDevGradle).

## Что покрыто GameTest (55 классов, 381 метод `@GameTest`)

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
| `CreativeTabGameTest` (1.2) | Регистрация вкладки, состав по группам, чистота ванильных вкладок, отсутствие ванильных предметов |
| `CreativeBehaviorGameTest` (1.2) | Креатив: ящик ставится/ломается/выбор блока, лекарства без расхода |
| `ZombieEggGameTest` (1.2) | Каталог яиц vs данные, спавн всех типов, раздатчик, цвета, охрана выживания |
| `EggErrorGameTest` (1.2) | Неизвестный вид/носитель, битый компонент, `WarnOnce`, запасные имена/цвета |
| `InfectedDropsGameTest` (1.3.1) | Дроп материалов носителей и гнилой плоти с заражённых животных (границы из конфига) |
| `AntidoteCureGameTest` (1.3.1) | Лечение мобов и зомби-жителей антидотом: таймер, конвертация, иммунитет |
| `InfectionImmunityGameTest` (1.3.1) | Блокировка всех путей заражения иммунной сущностью |
| `ImmunityCommandGameTest` (1.3.1) | Команды `/outbreak immunity` и `immunity clear` |
| `LeatherRecipeGameTest` (1.3.1) | Рецепт кожи из гнилой плоти, остаток антисептика, ачивка книги рецептов |
| `LimbDataGameTest` (1.4) | NBT-цикл прочностей, старые миры (пустой тег = здоров), пороги состояний |
| `LimbDamageGameTest` (1.4) | Направления удара (фронт/тыл/бок), рассеянные веса, падения по ногам, перелив в торс, смерть/предупреждение головы, Творческий, `limb.enabled=false` |
| `LimbEffectGameTest` (1.4) | Модификаторы скорости/прыжка, запрет спринта, эффекты рук/головы/торса, кровотечение, изоляция от `InfectionData` |
| `LimbMedicalGameTest` (1.4) | Шина (ломает/не тратится без перелома), бинт останавливает кровотечение, аптечка, естественная регенерация |
| `LimbSyncGameTest` (1.4) | Кодек-цикл пакета, здоровый снапшот, фильтр «отправлять только при изменении» |
| `LimbCommandGameTest` (1.4) | Команды `/outbreak limbs` / `clear` / `hurt` / `heal` через реальный диспетчер |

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

## Юнит-тесты (JUnit 5, `src/test`)

Запуск: `./gradlew test`. Всего 36 тестов в 5 классах:

| Класс | Тестов | Что проверяет |
|---|---|---|
| `OutbreakTest` | 16 | Наличие `modId`, класса конфига и его ключей (`spawnInfected`, `viral*`, `infection*` и др.) |
| `WaveCalculatorTest` | 10 | Расчёт волны и Безумия по суткам (0, 9, 10, 29, 30, 99, 100, 110) |
| `ItemTextureTest` | 3 | Текстура сыворотки существует, PNG и с малой палитрой; модель каждого предмета указывает на существующую текстуру |
| `ResourceTextureTest` (1.3) | 5 | Ресурсы релиза 1.3.0: каждая текстура — квадратный PNG до 128×128 и 64 КБ, декодируется и не является чистым пурпурным заполнителем (248, 0, 248), `.mcmeta` структурно корректны, каждая текстура предметов отражена в `docs/textures/MAPPING.md`, текстуры модели блока разрешаются в файлы |
| `SimpleTest` | 2 | Санитарная проверка окружения |

## Ручная проверка в игре

`/outbreak wave N`, `/outbreak day 100` (Безумие), `/outbreak infect @s 2`, `/outbreak event start <type>`, `/outbreak stress 100` — быстрый прогон состояний. Внешний вид смотрится командой `/outbreak gallery all` (стенд моделей), одна модель — `/outbreak model <id>`, усиленный облик — `/outbreak model <id> <круг>`. Замер FPS — `/outbreak perf measure <сек>`. Всё, что требует экрана (HUD, текстуры, звуки), — проверяет человек по `docs/_meta/REVIEW.md`.

## Исходники

- `build.gradle` — конфигурация test/runGameTestServer
- `src/main/java/com/skadiproject/outbreak/*GameTest.java` — GameTest-классы
- `src/test/java/com/skadiproject/outbreak/` — юнит-тесты (5 классов, 36 тестов)

## См. также

- [Отладка](Dev-Debugging) — отладка
- [Производительность внешнего вида](Dev-Model-Performance) — замер FPS
- `PROGRESS.md` — журнал прогонов
