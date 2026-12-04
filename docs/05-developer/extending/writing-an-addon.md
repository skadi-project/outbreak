---
title: Свой мод-дополнение
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/templates/META-INF/neoforge.mods.toml, build.gradle]
updated: 2026-12-05
commit: 9301647
---

# Свой мод-дополнение

Как сделать отдельный мод, зависящий от Outbreak.

## Честное предупреждение

Outbreak **не публикует API-артефакт** (нет репозитория maven и dedicated API-пакета). Подключение классов мода возможно только локально (см. ниже) и не гарантирует совместимость между версиями: классы могут меняться без предупреждения (см. [точки расширения](extension-points.md)).

## Подключение локально

Вариант 1 — composite build Gradle (рекомендуемый):

```groovy
// build.gradle аддона
sourceSets.main.java.srcDirs += '../outbreak/src/main/java' // не рекомендуется: копирование
```

Вариант 2 — jar-зависимость:

```groovy
repositories {
    flatDir { dirs 'libs' }
}
dependencies {
    implementation name: 'outbreak-1.0.0'
}
```

Положите собранный jar (`./gradlew build` в репозитории Outbreak → `build/libs/outbreak-1.0.0.jar`) в `libs/` аддона.

## Зависимость в neoforge.mods.toml

В `src/main/resources/META-INF/neoforge.mods.toml` вашего аддона:

```toml
[[dependencies.outbreak_addon]]
    modId="outbreak"
    type="required"
    versionRange="[1.0.0,)"
    ordering="AFTER"
```

## Что использовать в аддоне

| Способ | Пример |
|---|---|
| Data-driven виды зомби | Свой JSON в `data/outbreak/zombie_variants/` в jar аддона (data-driven реестр мода подхватит его через reload-листенер) |
| Рецепты, лут | `data/outbreak/...` в аддоне |
| Конфиг-совместимость | Читайте только документированные ключи (см. config-reference) |
| Свои системы | Свой `@Mod`-класс, свои обработчики; не заменяйте логику Outbreak |

## Минимальный пример: свой вид зомби аддоном

Даже без кода: в jar аддона — `data/outbreak/zombie_variants/mutant_strong.json`:

```json
{ "wave": 5, "maxHealth": 60.0, "speed": 0.3, "weight": 4,
  "texture": "outbreak_addon:textures/entity/mutant_strong" }
```

и текстура в `assets/outbreak_addon/textures/entity/mutant_strong.png`. Аддон зависит от Outbreak (`type="required"`) — вид появится в пуле спавна с 5-й волны.

## Порядок загрузки

NeoForge загружает моды по зависимостям: аддон с `ordering="AFTER"` инициализируется после Outbreak; data-driven контент (рецепты, виды) загружается на reload-этапе сервера — порядок модов не важен.

## Проверка

```bash
./gradlew build   # в репозитории аддона
```

Запуск с обоими модами в `mods/`; вид аддона — `/outbreak summon mutant_strong`.

## См. также

- [extension-points.md](extension-points.md)
- [how-to-add-zombie-variant.md](how-to-add-zombie-variant.md)
