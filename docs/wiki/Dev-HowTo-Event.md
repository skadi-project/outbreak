---
title: Как добавить событие
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/EventState.java, src/main/java/com/skadiproject/outbreak/EventSyncPacket.java, src/main/java/com/skadiproject/outbreak/HordeHandler.java]
updated: 2026-12-20
commit: a932512
---

# Как добавить событие

Цель: новое случайное событие мира (по образцу орды или лун). Время: ~1–2 часа. Предполагает знание [системы событий](Dev-System-Events).

## Шаг 1. Ключи конфига

`src/main/java/com/skadiproject/outbreak/Config.java`:

```java
public static final ModConfigSpec.IntValue EVENT_METEOR_BASE = BUILDER
        .comment("Base chance (%) of meteor shower each morning at wave 1.")
        .defineInRange("eventMeteorBase", 5, 0, 100);
public static final ModConfigSpec.IntValue EVENT_METEOR_DAYS = BUILDER
        .comment("Duration of the meteor event in days.")
        .defineInRange("eventMeteorDays", 1, 1, 30);
```

## Шаг 2. Константа типа

`src/main/java/com/skadiproject/outbreak/EventState.java`:

```java
public static final String METEOR = "meteor";
// ALL_TYPES: List.of(SUPPLY_DROP, BLOOD_MOON, BLUE_MOON, HORDE, FOG, METEOR)
```

Если событие несовместимо с лунами — добавьте запись в `CONFLICTS`.

## Шаг 3. Ветки планировщика

В `EventState.durationDays` — ветка `case METEOR -> Config.EVENT_METEOR_DAYS.get();`; в `chanceFor` — `case METEOR -> Config.EVENT_METEOR_BASE.get();`.

## Шаг 4. Обработчик

Создайте `MeteorHandler.java` по образцу `HordeHandler`:

```java
@EventBusSubscriber(modid = Outbreak.MODID)
public final class MeteorHandler {
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        // эффект события, пока EventState.isActive(EventState.METEOR)
    }
}
```

Если при старте нужны немедленные действия (спавн, анонс) — добавьте ветку в `EventState.start` по образцу `HORDE → HordeHandler.executeOnStart(world)`.

## Шаг 5. Клиент (опционально)

Визуальные эффекты: добавьте поле в `EventClientState`/`EventSyncPacket` (boolean-флаг по образцу `fog`) и обработку в `EventClientHandler`; `EventSyncPacket` рассылается при входе/смене измерения и старте/конце события.

> **Не проверено сборкой.** Шаги руководства не проверялись отдельной сборкой в 1.5.0.

## Проверка

```bash
./gradlew build && ./gradlew runGameTestServer
```

В игре: `/outbreak event start meteor` — событие началось, сообщение в чат у всех игроков; `/outbreak event list`; `/outbreak event stop meteor`. Случайный старт — проверьте с `eventChancePerWave` подвыше ночью/утром.

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| Команда «Unknown event type» | Тип не добавлен в `ALL_TYPES` | Шаг 2 |
| Событие не заканчивается | Ветка `durationDays` возвращает 0 | Шаг 3 |
| Эффект живёт после остановки | Обработчик не проверяет `isActive` | Шаг 4 |

## См. также

- [how-to-add-config-option](Dev-HowTo-Config-Option)
- [Данные и сохранение](Dev-System-Persistence) — персистентность
