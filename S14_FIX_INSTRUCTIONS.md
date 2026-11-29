# S1.4: инструкция по исправлению (для ИИ-агента)

**Проект**: мод Outbreak, NeoForge 21.1.x (Minecraft 1.21.1)
**Задача**: S1.4, система событий волн (`WaveEventListener`, `onWaveStart`, `onDayStart`)
**Критерий готовности**: при `debug: true` в логе видна запись о начале каждой волны.

---

## 1. Диагноз

В предыдущем отчёте сделан неверный вывод, что NeoForge «противоречив». Правила регистрации обработчиков в NeoForge 1.21.1 однозначны:

| Способ регистрации | Методы с `@SubscribeEvent` |
|---|---|
| `NeoForge.EVENT_BUS.register(new X())` | **нестатические** |
| `NeoForge.EVENT_BUS.register(X.class)` | **статические** |
| `@EventBusSubscriber` на классе | **статические** (авто-регистрация на game bus, эквивалент `register(X.class)`) |

Правильный вариант для `WaveEventSubscriber` один: **`@EventBusSubscriber` + статические методы, без ручной регистрации**. Это «Попытка 2» из отчёта, но в ней были дефекты ниже.

### Найденные дефекты

1. **Двойная регистрация** (`Outbreak.java`, конструктор):
   ```java
   NeoForge.EVENT_BUS.register(WaveEventSubscriber.class);   // ← ЛИШНЕЕ
   ```
   Класс уже помечен `@EventBusSubscriber`, его регистрирует сам NeoForge. Строку нужно удалить.
   Строку `NeoForge.EVENT_BUS.register(this);` **не трогать**: в `Outbreak` обработчики нестатические, там она нужна.

2. **Неверный или отсутствующий импорт `SubscribeEvent`** в `WaveEventSubscriber.java`.
   В отчёте импорта нет вовсе, а `net.neoforged.fml.common.SubscribeEvent` в 1.21.1 не существует.
   Нужен: `net.neoforged.bus.api.SubscribeEvent` (как в `Outbreak.java`).
   Скорее всего, сборка падала или тестировался старый jar.

3. **`LOGGER.debug` не виден в `latest.log`** по умолчанию. Критерий «при `debug: true`» означает **флаг в конфиге мода**, а не уровень логгера. В `Outbreak.commonSetup` в `Config` нет поля `DEBUG`, судя по перечисленным значениям. Нужно проверить `Config.java` и при отсутствии добавить.

4. **Сброс состояния при старте сервера** (`Outbreak.onServerStarting`):
   ```java
   waveState.setDay(0);
   waveState.setWave(0);
   waveState.setMadness(false);
   ```
   Это затирает сохранённое состояние мира при каждом запуске и может ложно вызвать уведомления. Убрать или оставить только как временный тестовый код, но явно пометить.

5. **Хрупкое отслеживание в подписчике**: статические `lastDay = 0`, `lastWave = 0` не сбрасываются между мирами (в одиночной игре сервер перезапускается в одном процессе). Нужно сбрасывать их на `ServerStoppedEvent` или хранить день в `WaveState`.

6. **Лог «Server tick» на каждый тик на уровне INFO**: засоряет лог, оставить только на время диагностики и затем удалить.

---

## 2. План действий (выполнять по порядку)

### Шаг 0. Подготовка
- Прочитать `WaveState.java`, `Config.java`, `WaveEventListener.java`, `WaveEventSubscriber.java`, `Outbreak.java`.
- Убедиться, что в `WaveEventSubscriber.java` нет второй копии класса/пакета и что файл лежит в `src/main/java/com/skadiproject/outbreak/`.

### Шаг 1. Убрать лишнюю регистрацию
В `Outbreak.java` удалить:
```java
// Register wave event subscriber with event bus
NeoForge.EVENT_BUS.register(WaveEventSubscriber.class);
```

### Шаг 2. Конфиг: флаг debug
Проверить, есть ли в `Config.java` булевый параметр отладки. Если нет, добавить (подстроить под стиль существующего `Config`):
```java
public static final ModConfigSpec.BooleanValue DEBUG = BUILDER
        .comment("Enable verbose debug logging")
        .define("debug", false);
```
Добавлять нужно до `BUILDER.build()`. Если параметр уже есть под другим именем, использовать его.

### Шаг 3. Реестр слушателей (не в `SavedData`)
`WaveState`, судя по `WaveState.get(world)`, является `SavedData`, и его экземпляры пересоздаются при загрузке мира. **Список слушателей в нём хранить нельзя.** Создать отдельный статический реестр:

```java
package com.skadiproject.outbreak;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import net.minecraft.server.level.ServerLevel;

public final class WaveEvents {
    private static final List<WaveEventListener> LISTENERS = new CopyOnWriteArrayList<>();

    private WaveEvents() {}

    public static void register(WaveEventListener listener) {
        LISTENERS.add(listener);
    }

    public static void fireWaveStart(ServerLevel world, int wave) {
        for (WaveEventListener l : LISTENERS) l.onWaveStart(world, wave);
    }

    public static void fireDayStart(ServerLevel world, int day) {
        for (WaveEventListener l : LISTENERS) l.onDayStart(world, day);
    }
}
```

Встроенный слушатель для лога (критерий S1.4):
```java
package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;

public class DebugLogListener implements WaveEventListener {
    @Override
    public void onWaveStart(ServerLevel world, int wave) {
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Wave {} started", wave);
        }
    }

    @Override
    public void onDayStart(ServerLevel world, int day) {
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Day {} started", day);
        }
    }
}
```
Зарегистрировать его в `Outbreak.commonSetup` (или `onServerStarting`):
```java
WaveEvents.register(new DebugLogListener());
```
Если `commonSetup` вызывается один раз за запуск, дублей не будет. Не регистрировать слушатель повторно при каждом старте сервера.

Интерфейс `WaveEventListener` уже соответствует требованиям (`onWaveStart(ServerLevel, int)`, `onDayStart(ServerLevel, int)`), менять его не нужно.

### Шаг 4. Подписчик на тики
Заменить `WaveEventSubscriber.java` целиком:

```java
package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;                 // именно bus.api!
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Outbreak.MODID)   // game bus по умолчанию
public class WaveEventSubscriber {

    private static long lastDay = -1;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel world = event.getServer().overworld();
        if (world == null) return;

        long currentDay = world.getDayTime() / 24000L;
        if (currentDay != lastDay) {
            lastDay = currentDay;
            WaveState.get(world).notifyDayStart(world);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        lastDay = -1;
    }
}
```

Замечания:
- Методы **статические**, ручной регистрации нет.
- `lastDay = -1` гарантирует вызов `onDayStart` для текущего дня при первом тике.
- Проверять `isClientSide` не нужно: `ServerTickEvent` приходит только на серверной стороне.

### Шаг 5. `WaveState`: уведомления
`notifyDayStart` и `notifyWaveStart` должны вызывать реестр:
```java
public void notifyDayStart(ServerLevel world) {
    this.day = (int) (world.getDayTime() / 24000L);   // если день хранится в состоянии
    setDirty();
    WaveEvents.fireDayStart(world, day);
}

public void notifyWaveStart(ServerLevel world) {
    WaveEvents.fireWaveStart(world, wave);
}
```
Волны **не опрашивать в тике**, а вызывать `notifyWaveStart` в месте, где волна фактически меняется, например:
```java
public void setWave(ServerLevel world, int newWave) {   // или существующий setWave/advanceWave
    if (newWave != this.wave) {
        this.wave = newWave;
        setDirty();
        notifyWaveStart(world);
    }
}
```
Если существующий `setWave(int)` не принимает `ServerLevel`, выбрать минимально инвазивный вариант: либо добавить перегрузку, либо вызвать `notifyWaveStart` из того кода (команда, таймер волн), который вызывает `setWave`. Прежде чем менять сигнатуры, найти все вызовы `setWave` через grep.

### Шаг 6. `Outbreak.onServerStarting`
Убрать сброс (`setDay(0)`, `setWave(0)`, `setMadness(false)`), чтобы не затирать сохранённое состояние. Если сброс нужен для тестов, оставить только под `if (Config.DEBUG.get())` и добавить комментарий. Остальной код класса (`register(this)`, `onRegisterCommands`, `onServerStopped`) не менять.

---

## 3. Проверка

1. `./gradlew clean build` должен пройти без ошибок. При ошибках про `SubscribeEvent` проверить импорт (`net.neoforged.bus.api.SubscribeEvent`).
2. В конфиге мода (`outbreak-common.toml`) поставить `debug = true`. Конфиг может быть в `run/config/` или `runs/server/config/`, в зависимости от run-конфигурации.
3. Запустить `./gradlew runServer`.
4. В `logs/latest.log` (не `debug.log`) должны появиться:
   - `[Outbreak] Day N started` при старте и при смене дня (можно ускорить командой `/time add 24000`);
   - `[Outbreak] Wave N started` при смене волны (командой мода, которая меняет волну).
5. При `debug = false` этих строк быть не должно.
6. В логе не должно быть `IllegalArgumentException` про `static`.

Диагностика, если лог пуст:
- Временно добавить в конструктор `Outbreak` строку `LOGGER.info("Outbreak constructor")`, чтобы убедиться, что запускается именно собранная версия.
- Временно добавить `LOGGER.info("tick")` с ограничением по `event.getServer().getTickCount() % 200 == 0`, чтобы подтвердить вызов обработчика, и удалить после проверки.
- Альтернативный способ без аннотации: убрать `@EventBusSubscriber` с класса и в конструкторе `Outbreak` написать `NeoForge.EVENT_BUS.addListener(WaveEventSubscriber::onServerTick);`. Это обходит сканирование аннотаций и даёт те же гарантии. Но использовать **один** способ: либо аннотацию, либо `addListener`.

---

## 4. Чего делать нельзя

- Нельзя одновременно использовать `@EventBusSubscriber` и ручной `register(...)` для одного класса.
- Нельзя смешивать статические методы с `register(new X())` и нестатические с `register(X.class)` или `@EventBusSubscriber`.
- Нельзя импортировать `net.neoforged.fml.common.SubscribeEvent` (в 1.21.1 его нет) и `net.minecraftforge.*`.
- Нельзя хранить слушателей в `SavedData`.
- Нельзя оставлять INFO-лог на каждый тик.
- Нельзя считать S1.4 готовым, пока не получено подтверждение в `latest.log` при `debug = true`.

## 5. Определение готовности

- [ ] Лишняя регистрация `WaveEventSubscriber.class` удалена
- [ ] Импорт `net.neoforged.bus.api.SubscribeEvent` корректен
- [ ] В `Config` есть флаг `debug`
- [ ] Реестр `WaveEvents` и `DebugLogListener` созданы и подключены
- [ ] `notifyDayStart` и `notifyWaveStart` вызывают слушателей
- [ ] Сброс состояния в `onServerStarting` убран
- [ ] `./gradlew build` проходит
- [ ] В `latest.log` при `debug = true` видны записи о дне и волне
- [ ] Статус S1.4 обновлён в `AGENT_PLAN.md` (🟦 → ✅)
