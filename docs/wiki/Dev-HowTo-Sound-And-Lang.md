---
title: Как добавить звук и перевод
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/OutbreakSounds.java, src/main/resources/assets/outbreak/sounds.json, src/main/resources/assets/outbreak/lang/ru_ru.json]
updated: 2026-12-20
commit: 6e5d211
---

# Как добавить звук и перевод

Цель: новое звуковое событие мода и ключи локализации. Время: ~20 минут.

## Шаг 1. Звуковое событие

`src/main/java/com/skadiproject/outbreak/OutbreakSounds.java` — добавьте рядом с остальными:

```java
public static final Supplier<SoundEvent> METEOR_WHISTLE = register("meteor_whistle");
```

`register` создаёт запись в `DeferredRegister<SoundEvent> SOUND_EVENTS`, который регистрируется в конструкторе `Outbreak` — отдельной регистрации не нужно.

## Шаг 2. sounds.json

`src/main/resources/assets/outbreak/sounds.json`:

```json
"meteor_whistle": {
  "category": "hostile",
  "sounds": [ { "name": "minecraft:block/bell/bell_use01", "stream": false } ]
}
```

Мод не содержит собственных .ogg: ссылайтесь на ванильные звуки (`minecraft:...`) или добавьте файл в `assets/outbreak/sounds/meteor_whistle.ogg` и укажите `"name": "outbreak:meteor_whistle"`.

## Шаг 3. Воспроизведение

Сервер: `level.playSound(null, pos, OutbreakSounds.METEOR_WHISTLE.get(), SoundSource.HOSTILE, громкость, высота)`. Клиент: `Minecraft.getInstance().getSoundManager().play(...)` по образцу `InfectionSymptomsHandler` (событие `outbreak:heartbeat`).

## Шаг 4. Переводы

`assets/outbreak/lang/ru_ru.json` и `en_us.json` (112 ключей в каждом):

```json
"item.outbreak.splint": "Шина",
"item.outbreak.splint.desc": "Иммобилизует конечность"
```

Правила ключей: `item.outbreak.<id>`, `block.outbreak.<id>`, `entity.outbreak.<id>`, `hud.outbreak.<смысл>`. `%s` — подстановки значений.

> **Не проверено сборкой.** Шаги руководства не проверялись отдельной сборкой в 1.5.0.

## Проверка

```bash
./gradlew build && ./gradlew runGameTestServer
```

`SoundEventsGameTest` проверяет звуковые события мода. В игре (`runClient`): воспроизведите звук через систему, которая его использует, и проверьте русскую/английскую локализацию (переключение языка в настройках).

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| Звук «не найден» в логе | Нет записи в `sounds.json` или опечатка имени | Шаг 2 |
| `translation not found` в тултипе | Ключ только в одном lang-файле | Добавьте в оба |
| Тихо, но ошибок нет | `category`/громкость не подходит | Проверьте параметры `playSound` |

## См. также

- [Ключи локализации](Ref-Lang-Keys)
- [Реестр идентификаторов](Ref-Registry) — звуковые события
