---
title: Тестирование
audience: developer
status: draft
source: [build.gradle, src/main/java/com/skadiproject/outbreak, src/test/java/com/skadiproject/outbreak, agent/PROGRESSv1_4_4.md, src/main/java/com/skadiproject/outbreak/TextureRegistryGameTest.java, src/main/java/com/skadiproject/outbreak/ModelGalleryGameTest.java, src/main/java/com/skadiproject/outbreak/PerfVerdictGameTest.java, src/main/java/com/skadiproject/outbreak/LimbDataGameTest.java, src/main/java/com/skadiproject/outbreak/LimbDamageGameTest.java, src/main/java/com/skadiproject/outbreak/LimbEffectGameTest.java]
updated: 2026-12-20
commit: 74161c0
---

# Тестирование

Как запускать и писать тесты мода.

## Запуск

| Что | Команда |
|---|---|
| Сборка + юнит-тесты | `./gradlew build` |
| Только юнит-тесты (JUnit 5) | `./gradlew test` |
| Все GameTest (сервер без экрана) | `./gradlew runGameTestServer` |

Последний прогон (1.5.0, S81.2): 469 методов `@GameTest` в 63 классах, 36 юнит-тестов
JUnit 5 в `src/test` (включая `ResourceTextureTest`) и модульные тесты
скриптов `python3 -m unittest discover -s scripts -p "test_*.py"`.
GameTest падает сборкой при провале (сервер крашится по умолчанию при
отсутствии тестов — включено в run-конфигурации ModDevGradle).

## Что покрыто GameTest (63 класса, 469 методов `@GameTest`)

| Класс | Система |
|---|---|
| `InfectionDataGameTest` (2590 строк) | Стадии, лечение, счётчики, сериализация |
| `MobReplacementGameTest` (602) | Замена мобов, жители, животные |
| `EventSchedulerGameTest` | Планировщик событий, конфликты, длительность |
| `BloodMoonGameTest` / `BlueMoonGameTest` | Множители лун |
| `HordeFogGameTest` | Орда и туман |
| `SupplyDropGameTest` | Ящик с припасами; `randomModeWeightFormula` — формула F09 весов лекарств/еды/бонуса; `ModelGalleryGameTest` — 24 носителя в галерее |
| `VillageRaidGameTest` / `VillagerProtectionGameTest` / `RemoteVillageGameTest` | Деревни |
| `EndBlockGameTest` / `NetherGameTest` | Измерения |
| `DimensionConfigGameTest` / `ErrorHandlingGameTest` | Конфиги, устойчивость |
| `SoundEventsGameTest` | Звуковые события |
| `TextureRegistryGameTest` / `TexturePipelineGameTest` / `TextureFallbackGameTest` | Реестр текстур, раскладка, откат на 1.0, кэш проверок |
| `ModelGalleryGameTest` | Галерея, метка `outbreak_gallery`, лимиты |
| `ZombieDimensionsGameTest` / `AbilityStateGameTest` | Габариты по видам, состояния умений |
| `PerfVerdictGameTest` / `WorldCompatGameTest` | Вердикт замера, совместимость миров 1.0 |
| `CreativeTabGameTest` | Регистрация вкладки, состав по группам, чистота ванильных вкладок, отсутствие ванильных предметов |
| `CreativeBehaviorGameTest` | Креатив: ящик ставится/ломается/выбор блока, лекарства без расхода |
| `ZombieEggGameTest` | Каталог яиц vs данные, спавн всех типов, раздатчик, цвета, охрана выживания |
| `EggErrorGameTest` | Неизвестный вид/носитель, битый компонент, `WarnOnce`, запасные имена/цвета |
| `InfectedDropsGameTest` | Дроп материалов носителей и гнилой плоти с заражённых животных (границы из конфига) |
| `AntidoteCureGameTest` | Лечение мобов и зомби-жителей антидотом: таймер, конвертация, иммунитет |
| `InfectionImmunityGameTest` | Блокировка всех путей заражения иммунной сущностью |
| `ImmunityCommandGameTest` | Команды `/outbreak immunity` и `immunity clear` |
| `LeatherRecipeGameTest` | Рецепт кожи из гнилой плоти, остаток антисептика, ачивка книги рецептов |
| `LimbDataGameTest` | NBT-цикл прочностей, старые миры (пустой тег = здоров), пороги состояний |
| `LimbDamageGameTest` | Направления удара (фронт/тыл/бок), рассеянные веса, падения по ногам, перелив в торс, смерть/предупреждение головы, Творческий, `limb.enabled=false` |
| `LimbEffectGameTest` | Модификаторы скорости/прыжка, запрет спринта, эффекты рук/головы/торса, кровотечение, изоляция от `InfectionData` |
| `LimbMedicalGameTest` | Шина (ломает/не тратится без перелома), бинт останавливает кровотечение, аптечка, естественная регенерация |
| `LimbSyncGameTest` | Кодек-цикл пакета, здоровый снапшот, фильтр «отправлять только при изменении» |
| `LimbCommandGameTest` | Команды `/outbreak limbs` / `clear` / `hurt` / `heal` через реальный диспетчер |
| `AuditFixesGameTest` (батч `s79Audit`) | Регрессии исправлений 1.5.0: дефолт `wheat_seeds`, копия стека шлема, битый id дебаффа, guard `#`-тега `StorageIndex`, сброс статических очередей |
| `VanillaRaidSuppressionGameTest`, `BossSerumGlintGameTest`, `CarrierGrammarGameTest`, `InfectedNameGameTest`, `InfectedVariantsGameTest`, `InfectedDropsGameTest`, `Cure`/`Immunity`-тесты (`AntidoteCureGameTest`, `InfectionImmunityGameTest`, `ImmunityCommandGameTest`) | Рейды/знамение, имена и дроп носителей, лечение мобов и иммунитет (1.3.1–1.4.4) |
| `ZombieDensityGameTest`, `ZombieLimitsGameTest`, `ZombiePerfGameTest`, `ZombieGrowthGameTest`, `SpawnCapGameTest`, `SpawnDensityMatrixGameTest`, `UnlimitedSpawnGameTest`, `CapAccuracyGameTest`, `CapEnforcementGameTest`, `MobReplacementUnderCapGameTest`, `NaturalSpawnSubstitutionGameTest`, `WorldCompatGameTest` | Лимиты, контроллер плотности, совместимость миров |
| `EventStateWorldGameTest`, `EventSchedulerGameTest`, `ErrorRecoveryGameTest`, `MedicalDebuffGameTest`, `MedicalLootGameTest`, `MobOriginsGameTest`, `PenConversionGameTest`, `SplintItemGameTest`, `CreativeProtectionGameTest` | События по мирам, устойчивость, лут, происхождение и прочее |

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
| `ResourceTextureTest` | 5 | Ресурсы релиза 1.3.0: каждая текстура — квадратный PNG до 128×128 и 64 КБ, декодируется и не является чистым пурпурным заполнителем (248, 0, 248), `.mcmeta` структурно корректны, каждая текстура предметов соответствует зарегистрированному предмету или слою яйца (журнал `MAPPING.md` удалён в Clear `e7e700f`), текстуры модели блока разрешаются в файлы |
| `SimpleTest` | 2 | Санитарная проверка окружения |

## Ручная проверка в игре

`/outbreak wave N`, `/outbreak day 100` (Безумие), `/outbreak infect @s 2`, `/outbreak event start <type>`, `/outbreak stress 100`, `/outbreakstate` — быстрый прогон состояний. Внешний вид смотрится командой `/outbreak gallery all` (стенд моделей), одна модель — `/outbreak model <id>`, усиленный облик — `/outbreak model <id> <круг>`. Замер FPS — `/outbreak perf measure <сек>`. Всё, что требует экрана (HUD, текстуры, звуки), — проверяет человек по `docs/_meta/REVIEW.md`.

## Исходники

- `build.gradle` — конфигурация test/runGameTestServer
- `src/main/java/com/skadiproject/outbreak/*GameTest.java` — GameTest-классы
- `src/test/java/com/skadiproject/outbreak/` — юнит-тесты (5 классов, 36 тестов)

## См. также

- [Отладка](Dev-Debugging) — отладка
- [Производительность внешнего вида](Dev-Model-Performance) — замер FPS
- `agent/PROGRESSv1_5_0.md` — журнал прогонов активной версии
