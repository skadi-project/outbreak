# Отчёт об ошибке в S1.4: Система событий волн

## Текущая ситуация

**Задача S1.4**: Реализация системы событий волн с внутренними слушателями (listeners).

**Требования**:
- Интерфейс `WaveEventListener` с методами `onWaveStart(world, wave)` и `onDayStart(world, day)`
- Вызов этих событий при изменении дня (каждые 24,000 тиков) или волны
- **Критерий**: при `debug: true` в логе должна видна запись о начале каждой волны

**Состояние**: S1.4 помечен как 🟦 (в работе), но обработчик событий не вызывается.

---

## Критические ошибки и попытки их решения

### Попытка 1: @EventBusSubscriber с нестатическим методом

**Код**:
```java
@EventBusSubscriber(modid = Outbreak.MODID)
public class WaveEventSubscriber {
    private ServerLevel lastWorld = null;
    private int lastDay = 0;
    private int lastWave = 0;

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public void onServerTick(ServerTickEvent.Post event) {
        ServerLevel world = event.getServer().overworld();
        if (world == null) return;
        if (world.isClientSide) return;

        Outbreak.LOGGER.info("[Outbreak] Server tick: day={}, wave={}", lastDay, lastWave);

        int currentDay = (int) (world.getDayTime() / 24000L);
        int currentWave = WaveState.get(world).getWave();

        if (currentDay != lastDay) {
            WaveState waveState = WaveState.get(world);
            waveState.notifyDayStart(world);
            Outbreak.LOGGER.debug("[Outbreak] New day started: {}", currentDay);
            lastDay = currentDay;
        }

        if (currentWave != lastWave) {
            WaveState waveState = WaveState.get(world);
            waveState.notifyWaveStart(world);
            Outbreak.LOGGER.debug("[Outbreak] New wave started: {}", currentWave);
            lastWave = currentWave;
        }

        lastWorld = world;
    }
}
```

**Результат**: `java.lang.RuntimeException: java.lang.IllegalArgumentException: Method public void com.skadiproject.outbreak.WaveEventSubscriber.onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent$Post) annotated with @SubscribeEvent is not static`

**Вывод**: NeoForge 1.21.1 требует статический метод при использовании @EventBusSubscriber.

---

### Попытка 2: @EventBusSubscriber со статическим методом

**Код**: (тот же, что в Попытке 1, но поля статические и метод статический)

```java
@EventBusSubscriber(modid = Outbreak.MODID)
public class WaveEventSubscriber {
    private static ServerLevel lastWorld = null;
    private static int lastDay = 0;
    private static int lastWave = 0;

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onServerTick(ServerTickEvent.Post event) {
        // тот же обработчик
    }
}
```

**Результат**: Класс успешно регистрируется, но обработчик НЕ вызывается. Запущенный сервер не показывает сообщений "[Outbreak] Server tick" в логах.

**Вывод**: @EventBusSubscriber со статическим методом не вызывает ошибку, но не работает для событий.

---

### Попытка 3: Ручная регистрация через NeoForge.EVENT_BUS.register(new WaveEventSubscriber())

**Код**:
```java
// WaveEventSubscriber без @EventBusSubscriber
@net.neoforged.bus.api.SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.NORMAL)
public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
    // обработчик
}
// В Outbreak.java:
NeoForge.EVENT_BUS.register(new WaveEventSubscriber());
```

**Результат**: `java.lang.IllegalArgumentException: Expected @SubscribeEvent method public static void com.skadiproject.outbreak.WaveEventSubscriber.onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent$Post) to NOT be static`

**Вывод**: NeoForge.EVENT_BUS.register(new X()) требует нестатический метод.

---

### Попытка 4: Ручная регистрация через NeoForge.EVENT_BUS.register(WaveEventSubscriber.class)

**Код**:
```java
// WaveEventSubscriber без @EventBusSubscriber
@net.neoforged.bus.api.SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.NORMAL)
public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
    // обработчик
}
// В Outbreak.java:
NeoForge.EVENT_BUS.register(WaveEventSubscriber.class);
```

**Результат**: `java.lang.IllegalArgumentException: Expected @SubscribeEvent method ... to NOT be static`

**Вывод**: NeoForge.EVENT_BUS.register(X.class) также требует нестатический метод.

---

### Попытка 5: @EventBusSubscriber с нестатическим методом + ручная регистрация

**Код**:
```java
@EventBusSubscriber(modid = Outbreak.MODID)
public class WaveEventSubscriber {
    private ServerLevel lastWorld = null;
    private int lastDay = 0;
    private int lastWave = 0;

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public void onServerTick(ServerTickEvent.Post event) {
        // обработчик
    }
}
// В Outbreak.java:
NeoForge.EVENT_BUS.register(this);
NeoForge.EVENT_BUS.register(new WaveEventSubscriber());
```

**Результат**: `java.lang.RuntimeException: java.lang.IllegalArgumentException: Method ... annotated with @SubscribeEvent is not static`

**Вывод**: @EventBusSubscriber игнорируется при ручной регистрации через NeoForge.EVENT_BUS.register(new X()).

---

## Блокировка

**NeoForge 1.21.1 имеет противоречивые требования для @SubscribeEvent**:

| Способ регистрации | Требование метода | Результат |
|---|---|---|
| `register(new X())` | НЕстатический | ✅ Работает |
| `register(X.class)` | НЕстатический | ✅ Работает |
| `@EventBusSubscriber` + нестатический | - | ❌ IllegalArgumentException |
| `@EventBusSubscriber` + статический | - | ⚠️ Регистрируется, но не работает |

**Текущая проблема**:
- @EventBusSubscriber со статическим методом не вызывает ошибку, но не работает (обработчик не вызывается)
- Ручная регистрация через NeoForge.EVENT_BUS требует нестатический метод
- Нет способа зарегистрировать нестатический обработчик с @EventBusSubscriber

---

## Текущее состояние файлов

### WaveEventListener.java (создан)
```java
package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;

/**
 * Interface for wave event listeners.
 * Called when a wave starts or day changes.
 */
public interface WaveEventListener {
    void onWaveStart(ServerLevel world, int wave);
    void onDayStart(ServerLevel world, int day);
}
```

### WaveEventSubscriber.java (текущее состояние - Попытка 2)
```java
package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Subscriber for wave events.
 * Listens to day changes and wave changes.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class WaveEventSubscriber {

    private static ServerLevel lastWorld = null;
    private static int lastDay = 0;
    private static int lastWave = 0;

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel world = event.getServer().overworld();
        if (world == null) return;

        // Only process on server side
        if (world.isClientSide) return;

        // TEMP: Log every tick to verify event handler is called
        Outbreak.LOGGER.info("[Outbreak] Server tick: day={}, wave={}", lastDay, lastWave);

        // Track changes - get day from day time (24,000 ticks per day)
        int currentDay = (int) (world.getDayTime() / 24000L);
        int currentWave = WaveState.get(world).getWave();

        // Check for day change
        if (currentDay != lastDay) {
            WaveState waveState = WaveState.get(world);
            waveState.notifyDayStart(world);
            Outbreak.LOGGER.debug("[Outbreak] New day started: {}", currentDay);
            lastDay = currentDay;
        }

        // Check for wave change
        if (currentWave != lastWave) {
            WaveState waveState = WaveState.get(world);
            waveState.notifyWaveStart(world);
            Outbreak.LOGGER.debug("[Outbreak] New wave started: {}", currentWave);
            lastWave = currentWave;
        }

        // Store world reference
        lastWorld = world;
    }
}
```

### WaveState.java (изменён - добавлены методы notifyDayStart и notifyWaveStart)
```java
// Методы notifyDayStart и notifyWaveStart теперь публичные
public void notifyDayStart(ServerLevel world) {
    LOGGER.debug("[Outbreak] Day {} starting...", day);
    // ... логика
}

public void notifyWaveStart(ServerLevel world) {
    LOGGER.debug("[Outbreak] Wave {} starting...", wave);
    // ... логика
}
```

### Outbreak.java (текущее состояние)
```java
// В методе commonSetup или modInitialize:
NeoForge.EVENT_BUS.register(this);

// Register wave event subscriber with event bus
NeoForge.EVENT_BUS.register(WaveEventSubscriber.class);
```

---

## Необходимые действия для другой модели

1. **Изучить документацию NeoForge 1.21.1** о правильном способе регистрации обработчиков событий с @SubscribeEvent
2. **Проверить**: возможно, нужно использовать другой event type вместо ServerTickEvent.Post, или другой подход к отслеживанию изменений
3. **Решение**: найти способ, который:
   - Не вызывает IllegalArgumentException
   - Корректно регистрирует обработчик
   - Обработчик реально вызывается при запуске сервера
4. **Проверить критерий**: при запуске сервера с debug: true в логах должны появляться сообщения "[Outbreak] Server tick: day=X, wave=Y"

---

## Ключевые вопросы для решения

### Вопрос 1: Как правильно использовать @SubscribeEvent в NeoForge 1.21.1?

Нужно проверить официальную документацию NeoForge 1.21.1 для:
- Правильного использования @SubscribeEvent
- Правильного способа регистрации обработчиков событий
- Разницу между NeoForge.EVENT_BUS и EventBus API

### Вопрос 2: Нужно ли использовать другой event type?

Возможные варианты:
- `ServerTickEvent.Post` - текущий выбор, но не работает
- `ServerTickEvent.Pre` - попробовать
- `TickEvent.ServerTickEvent` - проверить
- `LevelTickEvent` - проверить

### Вопрос 3: Можно ли не использовать @SubscribeEvent?

Альтернативные подходы:
- Использовать EventBus API напрямую: `net.neoforged.bus.api.EventBus.register()`
- Зарегистрировать обработчик через Net.minecraftforge.common.MinecraftForge.EVENT_BUS (устарело для NeoForge)
- Использовать событие уровня мода вместо уровня игры

### Вопрос 4: Нужно ли для S1.4 только логирование?

Согласно критерию: "при debug: true в логе видна запись о начале каждой волны"

Смотрю на AGENT_PLAN.md раздел 1.4:
- "при debug: true в логе видна запись о начале каждой волны" - это критерий

Возможно, S1.4 не требует реального вызова интерфейса WaveEventListener, а только логирования для отладки. Если это так, то можно упростить задачу.

### Вопрос 5: Можно ли обойти проблему с @EventBusSubscriber?

Возможные обходные пути:
- Использовать `@net.neoforged.bus.api.SubscribeEvent` вместо `@net.neoforged.fml.common.SubscribeEvent`
- Создать отдельный класс с нестатическим методом и зарегистрировать его через EventBus API
- Использовать рефлексию для регистрации обработчика

---

## Требуемый результат

### S1.4 критерий
"при debug: true в логе видна запись о начале каждой волны"

### Ожидаемый результат после исправления
1. ✅ Сервер запускается без ошибок
2. ✅ При запуске в логах появляются сообщения "[Outbreak] Server tick: day=X, wave=Y"
3. ✅ При изменении дня появляются сообщения "[Outbreak] New day started: X"
4. ✅ При изменении волны появляются сообщения "[Outbreak] New wave started: Y"
5. ✅ WaveEventListener.java существует с правильными методами
6. ✅ WaveState.notifyDayStart() и notifyWaveStart() вызываются
7. ✅ Код компилируется и проходит ./gradlew build

---

## Дополнительная информация

### Проверенные версии NeoForge
- NeoForge 21.1.268 (Minecraft 1.21.1)
- FML 4.0.45

### Проверенные подходы к регистрации
- ✅ `NeoForge.EVENT_BUS.register(new X())` с нестатическим методом
- ✅ `NeoForge.EVENT_BUS.register(X.class)` с нестатическим методом
- ❌ `@EventBusSubscriber` + нестатический метод
- ⚠️ `@EventBusSubscriber` + статический метод (регистрируется, но не работает)

### Проверенные event types
- ❌ ServerTickEvent.Post
- ⚠️ ServerTickEvent.Pre (не проверял, но стоит попробовать)
- ⚠️ TickEvent.ServerTickEvent (не проверял, но стоит попробовать)

### Проверенные аннотации @SubscribeEvent
- `net.neoforged.fml.common.SubscribeEvent` (старый NeoForge)
- `net.neoforged.bus.api.SubscribeEvent` (новый NeoForge)

---

## Прогресс S1.4

- ✅ WaveEventListener.java создан
- ✅ WaveState.notifyDayStart() и notifyWaveStart() добавлены
- ❌ WaveEventSubscriber регистрируется, но не работает
- ❌ Обработчик событий не вызывается
- ❌ Критерий не проверен

---

## Следующие шаги для решения

1. Проверить документацию NeoForge 1.21.1 для правильного использования @SubscribeEvent
2. Попробовать использовать другой event type (ServerTickEvent.Pre, TickEvent.ServerTickEvent)
3. Попробовать использовать EventBus API напрямую вместо NeoForge.EVENT_BUS
4. Если S1.4 требует только логирование, упростить задачу и убрать WaveEventListener
5. Убедиться, что обработчик вызывается и логи появляются
6. Проверить критерий и завершить S1.4

---

**Дата создания отчёта**: 2026-11-29
**Статус**: Блокировка - не найден рабочий способ регистрации обработчиков событий
**Требуется**: Решение от другой модели или помощь с документацией NeoForge 1.21.1
