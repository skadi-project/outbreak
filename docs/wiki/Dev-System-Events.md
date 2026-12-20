---
title: Система событий
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/EventState.java, src/main/java/com/skadiproject/outbreak/WaveEventSubscriber.java, src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/java/com/skadiproject/outbreak/OutbreakStateReset.java, src/main/java/com/skadiproject/outbreak/EventSyncPacket.java, src/main/java/com/skadiproject/outbreak/EventClientHandler.java, src/main/java/com/skadiproject/outbreak/EventClientState.java, src/main/java/com/skadiproject/outbreak/mixin/client/BloodMoonSkyMixin.java]
updated: 2026-12-20
commit: d12bc7c
---

# Система событий

Планировщик случайных событий мира: ящик с припасами, Кровавая луна, Голубая луна, орда, туман.

## Шаги

1. При смене номера суток вперёд `WaveEventSubscriber` вызывает `EventState.onNewDay(world, rollChances)`. Первый тик после запуска и перевод времени назад только запоминают номер суток. Длительность события — честные тики от старта: `activeStart` (абсолютный `level.getGameTime()`) + `activeTicks` (сутки конфига × 24000; `onNewDay` не гасит: конец при `now-start >= ticks`). Наследие «осталось дней» из сохранений до 1.4.4 — маркер старта −1: срок идёт от первого дня после загрузки (не мгновенный конец); новый формат NBT `тип:старт:тики`, roundtrip стабилен (`fog:-1:24000` не теряется). Ванильный рейд дурного знамения гасится причиной (снятие `BAD_OMEN` в 3 слоя: `LivingEntityUseItemEvent.Finish` питья зелья / `MobEffectEvent.Added` / `ServerTickEvent.Pre` перед фазой сущностей) — рейд не создаётся (про рейдеров и полосу: событие мира `About-World-Rules`, обработчик `VanillaRaidSuppression`, не `EventState`).
2. Уменьшаются таймеры активных событий, даже если игроков нет. Завершение вызывает сообщение и обновление флагов через `EventSyncPacket` в Верхнем мире.
3. Только если в Верхнем мире есть игроки: бросок шанса по каждому неактивному и неконфликтному событию по формуле `min(eventChanceMax, base + eventChancePerWave * (волна − 1))`, где `base` — соответствующий ключ `event*Base`.
4. При старте `start(world, type)`:
   - `horde` → `HordeHandler.executeOnStart` (кольцо спавна);
   - `blood_moon`/`blue_moon` → один анонс на старт события (title + звук) через `announceOnStart`; ночной тик, смена суток, вторая ночь активного события, повторный запуск и рестарт/переподключение не дублируют анонс (S60.1);
   - `supply_drop` → `SupplyDropHandler.spawnCrate` (точка в радиусе `supplyDropMinRadius..MaxRadius`, до `supplyDropAttempts` попыток); толпа к ящику — только первое открытие (`onCrateOpened`, putIfAbsent: повторное открытие и переустановка ящика не дублируют очередь; интервал `supplyCrowdTimerMinutes`, лимит `supplyCrowdCount` и бюджеты мира/игрока; выпуск помечается NBT-флагом ящика — перезагрузка чанка не повторяет толпу) (S60.2);
5. Сообщение всем игрокам и `EventSyncPacket.sendToAll` (клиентские эффекты: туман, небо).

## Конфликты и длительность

Кровавая и Голубая луны взаимоисключающие (`EventState.CONFLICTS`, S68.1). Запуск второй луны при активной первой **замещает** её: `EventState.start` штатно останавливает конфликтующие активные события (без отдельного анонса уходящего — у нового ровно один анонс перехода через `announceOnStart` с guard `announcedDay`; сообщение «Событие началось» для уходящей луны не дублируется), обновляет флаги через `EventSyncPacket`. Утренний бросок `onNewDay` и команда `/outbreak event start` идут через тот же `start` (проверка `conflicts()` из ролл-пути убрана — замена происходит внутри `start`). Если в сохранении оказались обе луны (наследие), `EventState.load` сводит к одной: больший остаток дней, при равенстве — `blood_moon` (допущение записано в журнал). Событие не может держать два флага одновременно ни командой, ни броском, ни после загрузки. Ванильный рейд дурного знамения подавлен `VanillaRaidSuppression` (не `EventState`): `BAD_OMEN` снимается в трёх точках, рейдеры `Raider` не добавляются и подметаются раз в секунду, активный рейд гасится `Raid.stop()`.

Длительности: `eventBloodMoonDays` (1), `eventBlueMoonDays` (3, сокращается: `max(1, base − (волна−1)/2)`, в Безумии 1), `eventFogDays` (1); `supply_drop` и `horde` — разовые (1 день).

## Эффекты событий

| Событие | Обработчик | Эффект |
|---|---|---|
| `blood_moon` | `BloodMoonHandler`, `BloodMoonSkyMixin` | ×`bloodMoonHealthMult` (1.5) здоровье, ×1.5 урон, ×2 спавн, ×2 толпы. Клиентский mixin тонирует результат `ClientLevel.getSkyColor` после ванильной обработки дождя и грозы |
| `blue_moon` | `BlueMoonHandler` | зомби мирны (S69.1): цель-игрок не назначается у **любого** `Zombie` — `InfectedZombie.setTarget` отвергает назначение сразу (все пути: спавн-контроллер, Орда, ночная толпа, вход в мир, повторный тик), тикер сбрасывает цель у `Zombie.class` каждый тик и останавливает навигацию (преследование и замах без цели не начинаются), `LivingIncomingDamageEvent` отменяет первый урон зомби по игроку (пути мимо `canAttack`); удар игрока по зомби ставит общий NBT-флаг провокации (у всех `Zombie`) и возвращает цель-игрока; `VariantAbilities.spit` (спиттер, бросок яда по игроку) при луне не выполняется (спровоцированный и цели не-игроки не тронуты). `InfectedZombie.canAttack` — ранний гейт цели-гола. Кровавая луна нейтральности не даёт. |
| `horde` | `HordeHandler` | `hordeBaseSize + hordePerWave*(волна−1)` зомби в кольце от `hordeInnerRadius` |
| `fog` | `EventClientHandler` | густой туман (визуал) |
| `supply_drop` | `SupplyDropHandler`, `SupplyCrateBlockEntity` | ящик: в случайном режиме (`supplyLootMode = random`) ≥1 лекарство из пула, отдельные шансы антидота (`supplyAntidoteChance`) и антисептика (50%), ≥1 вид еды, бонус `supplyBonusItems` с шансом `supplyBonusChance`; `guaranteed` — прежний фиксированный набор. Через `supplyCrowdTimerMinutes` после первого вскрытия сходится толпа `supplyCrowdCount` (флаг в NBT ящика) |

## Управление вручную

`/outbreak event start <type> | stop [type] | list` — типы из `EventState.ALL_TYPES`. Отказ старта при конфликте или если событие уже активно.

## Хранение и привязка к миру

`EventState` — SavedData `outbreak_event_state`: в NBT ключ `active` — список строк `тип:старт:тики` (абсолютный `gameTime` старта и длительность в тиках), переживает перезапуск сервера. Старые записи `тип:дни` читаются с миграцией: срок идёт от первого дня после загрузки (маркер старта `-1`), а не заканчивается мгновенно; данные 1.2.0+ без конвертации не теряются.

`EventState.get(ServerLevel)` всегда обращается к данным **Верхнего мира** — события принадлежат ему одному. Команды `event start|stop|list` из другого измерения отклоняются с пояснением.

`OutbreakStateReset` сбрасывает статические кэши на `ServerStartedEvent` и `ServerStoppedEvent`, в том числе `WaveEventSubscriber.DayTracker`. После старта он восстанавливает отметки объявлений активных лун, чтобы не воспроизводить титр и звук старта заново в уже начавшиеся сутки Голубой луны или ночь Кровавой.

При входе `Outbreak` отправляет только входящему `EventSyncPacket` и, в Верхнем мире, текст из `EventState.activeNotices()` с названием события и оставшимися сутками. При смене измерения пакет отправляется повторно, вне Верхнего мира все три флага выключены. Эти пути не вызывают `start` и не меняют таймеры.

На клиенте `EventClientState.clear()` вызывается на `ClientPlayerNetworkEvent.LoggingOut` и `LoggingIn` — иначе небо и туман прошлого мира оставались на экране. Рассылка `EventSyncPacket` идёт по измерению (`sendToPlayersInDimension`), а не всем игрокам сервера.

### Загрузка повреждённых данных

`EventState.load` пропускает записи, которых нет в `ALL_TYPES`, и записи с нечисловым или неположительным остатком дней. Раньше строка `fog:-5` или `unknown_type:2` из мусора становилась активным событием.

## Тесты

`EventSchedulerGameTest`, `HordeFogGameTest`, `BloodMoonGameTest`, `BlueMoonGameTest`, `SupplyDropGameTest`; `onNewDay(world, rollChances=false)` — тикер длительности без случайных стартов.

## Исходники

- `src/main/java/com/skadiproject/outbreak/EventState.java` — планировщик
- `src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java` и `SupplyCrate*`
- `src/main/java/com/skadiproject/outbreak/BloodMoonHandler.java`, `BlueMoonHandler.java`, `HordeHandler.java`
- `src/main/java/com/skadiproject/outbreak/EventSyncPacket.java`, `EventClientHandler.java`
- `src/main/java/com/skadiproject/outbreak/WaveEventSubscriber.java` — отслеживание смены суток
- `src/main/java/com/skadiproject/outbreak/mixin/client/BloodMoonSkyMixin.java` — тонировка неба после расчёта погоды

## См. также

- [События](About-Events) — для игроков
- [Система волн](Dev-System-Wave) — откуда берётся смена дня
