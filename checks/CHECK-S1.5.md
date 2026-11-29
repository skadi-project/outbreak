# Проверка S1.5: Синхронизация с клиентом

**Задача:** Клиент в режиме отладки логирует полученные значения волны (wave, day, timeToNextWave, madness).

## Подготовка

1. Откройте `src/main/java/com/skadiproject/outbreak/Config.java`
2. Измените `public static final ConfigSpec<OutbreakConfig> config = new ConfigSpec<>();` на:
   ```java
   public static final ConfigSpec<OutbreakConfig> config = new ConfigSpec<>(() -> {
       Config.DEBUG.set(true);  // Включить режим отладки
       return new OutbreakConfig();
   });
   ```
   Или просто добавьте/измените строку:
   ```java
   public static final BooleanHolder DEBUG = config.define("debug", false);
   ```
   И установите `DEBUG.set(true)` в инициализаторе.

## Проверка в игре

### Шаг 1: Запуск сервера
```bash
./gradlew runServer
```

### Шаг 2: Запуск клиента
В отдельном терминале:
```bash
./gradlew runClient
```

### Шаг 3: Подключение к серверу
1. В Minecraft нажмите "Multiplayer"
2. Добавьте сервер (localhost)
3. Подключитесь к серверу

### Шаг 4: Проверка логов на клиенте

В логах клиента (консоль, где запущен `./gradlew runClient`) проверьте наличие записей вида:
```
[WaveSync] Received: wave=0, day=1, timeToNextWave=9, madness=false
[WaveSync] Packet processed on client thread
```

### Шаг 5: Проверка при изменении волны/суток

1. Подождите, пока наступит день 10 (или используйте `/outbreak day set 10` если реализовано в S2)
2. Проверьте, что появляются записи:
   ```
   [WaveEvents] Firing wave start event for wave 1
   [WaveSync] Received: wave=1, day=10, timeToNextWave=0, madness=false
   [WaveSync] Packet processed on client thread
   ```

## Ожидаемый результат

- При подключении к серверу появляются логи `[WaveSync] Received: wave=X, day=Y, timeToNextWave=Z, madness=true/false`
- При изменении волны (каждые 10 суток) появляются новые логи
- Логи появляются только если `debug: true` в конфиге

## Что приложить

Скопируйте логи из консоли клиента (между `[WaveSync]` сообщениями) и приложите их к ответу.

## Шаблон ответа

```markdown
## Проверка S1.5: Результат

- [ ] При подключении к серверу появляются логи [WaveSync] Received: wave=X, day=Y, timeToNextWave=Z, madness=true/false
- [ ] При наступлении дня 10 появляются логи о начале волны
- [ ] Логи появляются только при debug: true
- [ ] Значения wave, day, timeToNextWave, madness соответствуют состоянию WaveState

## Логи клиента

(Вставьте скопированные логи здесь)
```
