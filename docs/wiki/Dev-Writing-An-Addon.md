---
title: Свой мод-дополнение
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/templates/META-INF/neoforge.mods.toml, build.gradle, gradle.properties]
updated: 2026-12-13
commit: ab31e21
---

# Свой мод-дополнение

Как сделать отдельный мод, зависящий от Outbreak: jar-зависимость, подписки на события, что стабильно использовать, а что — внутренняя реализация.

## Зависимость от Outbreak

Outbreak **не публикует API-артефакт** (нет maven-репозитория): классы подключаются локально, совместимость между версиями не гарантируется (см. [точки расширения](Dev-Extension-Points)).

Вариант 1 — jar-зависимость: соберите Outbreak (`./gradlew build` → `build/libs/outbreak-1.4.1.jar`), положите jar в `libs/` аддона:

```groovy
repositories {
    flatDir { dirs 'libs' }
}
dependencies {
    implementation name: 'outbreak-1.4.1'
}
```

Вариант 2 — composite build (исходники, для разработки): подключите репозиторий Outbreak в `settings.gradle` аддона и добавьте зависимость на его проект.

## Зависимость в neoforge.mods.toml

В `src/main/resources/META-INF/neoforge.mods.toml` аддона:

```toml
[[dependencies.outbreak_addon]]
    modId="outbreak"
    type="required"
    versionRange="[1.2.0,)"
    ordering="AFTER"
    side="BOTH"
```

## На что опираться

| Точка | Что использовать | Осторожно |
|---|---|---|
| Реестры предметов/блоков | Свои `DeferredRegister` в своём моде; ваши предметы автоматически не попадают во вкладку «Outbreak» — создайте свою `CreativeModeTab` или добавляйте через `BuildCreativeModeTabContentsEvent` | Не регистрируйте свои записи в namespace `outbreak` |
| Заражённый зомби | `InfectedZombie`, `ZombieVariants.byId(...)`, `ZombieSpawn` (компонент `outbreak:zombie_spawn`) | Классы не API: могут меняться без предупреждения |
| Спавн | Своя логика + `InfectedZombieEggItem.spawnZombie` как образец; тип `SPAWN_EGG` обходит лимиты | Лимиты `ZombieCapHandler` применяются только к части типов спавна |
| События волн | `WaveEvents.register(WaveEventListener)` — внутренний канал | Не NeoForge-событие, может меняться |
| Конфиг | Свои ключи в своём моде по образцу `Config`/`ClientConfig` | Ключи Outbreak — внутренняя реализация |

## Минимальный аддон

```java
@Mod("outbreak_addon")
public class OutbreakAddon {
    public OutbreakAddon(IEventBus modBus, ModContainer container) {
        // свои предметы/блоки — своим DeferredRegister на мод-шине
    }

    @SubscribeEvent // игровая шина: NeoForge.EVENT_BUS
    public static void onWaveStart(WaveEventSource source) {
        // реакция на волну через свой WaveEventListener, зарегистрированный в commonSetup
    }
}
```

Проверка: `./gradlew build` аддона с jar Outbreak в `libs/`, затем `runClient` — ваши предметы видны в своей вкладке, зомби Outbreak работают как обычно.

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| `MissingMapping`/краш при загрузке | Оба мода регистрируют один id в `outbreak` | Всегда свой namespace |
| Клиентский код в общих классах | `NoClassDefFoundError` на выделенном сервере | Разделяйте по `Dist.CLIENT` (см. [стиль кода](Dev-Code-Style)) |
| Предмет не виден во вкладке Outbreak | Так и задумано: чужие предметы мод не подбирает | Своя вкладка или `BuildCreativeModeTabContentsEvent` |

## См. также

- [Точки расширения](Dev-Extension-Points) — что стабильно, что внутреннее
- [Как добавить предмет и рецепт](Dev-HowTo-Item-And-Recipe)
- [Стиль кода](Dev-Code-Style)
