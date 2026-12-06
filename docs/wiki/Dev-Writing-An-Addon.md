---
title: Свой мод-дополнение
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/templates/META-INF/neoforge.mods.toml, build.gradle]
updated: 2026-12-05
commit: 13088df
---

# Свой мод-дополнение

Как сделать отдельный мод, зависящий от Outbreak.

## Честное предупреждение

Outbreak **не публикует API-артефакт** (нет репозитория maven и dedicated API-пакета). Подключение классов мода возможно только локально (см. ниже) и не гарантирует совместимость между версиями: классы могут меняться без предупреждения (см. [точки расширения](Dev-Extension-Points)).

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
    implementation name: 'outbreak-1.1.0'
}
```

Положите собранный jar (`./gradlew build` в репозитории Outbreak → `build/libs/outbreak-1.1.0.jar`) в `libs/` аддона.

## Зависимость в neoforge.mods.toml

В `src/main/resources/META-INF/neoforge.mods.toml` вашего аддона:

```toml
[[dependencies.outbreak_addon]]
    modId="outbreak"
    type="required"
    versionRange="[Точки расширения](Dev-Extension-Points)
- [Новый вид зомби](Dev-HowTo-Zombie-Variant)
