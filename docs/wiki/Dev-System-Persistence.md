---
title: Данные и сохранение
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveState.java, src/main/java/com/skadiproject/outbreak/EventState.java, src/main/java/com/skadiproject/outbreak/InfectionData.java, src/main/java/com/skadiproject/outbreak/LimbData.java, src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java]
updated: 2026-12-20
commit: d12bc7c
---

# Данные и сохранение

Что и где хранится; всё переживает перезапуск сервера (правило 5 AGENTS.md).

## Данные мира (SavedData)

| Класс | NBT-имя | Содержимое | Где хранится |
|---|---|---|---|
| `WaveState` | `outbreak_wave_state` | `day`, `wave`, `madness`, `bossWave` | Верхний мир (`overworld.getDataStorage()`) |
| `EventState` | `outbreak_event_state` | список `active` строк `тип:старт:тики` (старт в `gameTime` и длительность в тиках; старое `тип:дни` мигрирует маркером старта `-1`) | Верхний мир |

Паттерн: `world.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(EventState::new, EventState::load), DATA_NAME)` — состояние общее для всех измерений, берётся всегда из Верхнего мира, чтобы загрузка Нижнего мира не перезаписала волну нулями. `WaveEventState` — не SavedData: статические `lastWorld`/`lastDay`/`lastWave` для отслеживания смены суток, сбрасываются в `OutbreakStateReset`.

## Данные игрока (Attachment)

`outbreak:infection_data` (`InfectionData`), тип `AttachmentType.serializable(InfectionData::new)`:

- `stage` (0–3), `stageTicksLeft` — стадия и тики до следующей
- счётчик минут в Нижнем мире (`netherInfectionThresholdMinutes`)
- список `DebuffEntry(effectId, amplifier, durationTicks, sourceTagged)`; поле `SourceTagged` в NBT с 1.4.1 указывает, что эффект размечен как дебафф волн. В старых данных поле отсутствует и читается как `false`.

`outbreak:limb_data` (`LimbData`, 1.4) — тот же паттерн:

- `Hp` — прочность шести частей в порядке `Limb.values()` (`-1` — здорова, `0` — сломана); `MaxHp` с 1.4.1 хранит прежнюю шкалу для пропорционального пересчёта ран. Чтение данных без `MaxHp` описано в [системе частей тела](Dev-System-Limbs);
- `bleeding` — кровотечение сломанного торса; `headWarned` — однократность предупреждения о голове;
- дробный остаток регенерации (`regenCarry`) не сериализируется;
- отсутствие вложения (игроки миров 1.0.0–1.3.1) = все части здоровы — конструктор читает максимумы из конфига.

Оба вложения сериализуются автоматически в данные игрока → переживают выход из мира. `copyOnDeath` не установлен: после смерти игрок возрождается здоровым (PLAN.md раздел 6); сброс частей дополнительно делает `PlayerInfectionHandler.onLivingDeath` при `limb.resetOnDeath`.

## Не сохраняется

- `StorageIndex` (кэш хранилищ) — восстанавливается при сканировании/событиях блоков.
- Состояние боссбаров `BossSpawnHandler` — пересоздаётся; `bossWave` в `WaveState` защищает от повторного спавна босса.
- `LimbSyncPacket.LAST_SENT` (снапшоты «последний отправленный», 1.4) — при перезапуске теряется; вход игрока шлёт пакет принудительно (`sendCurrent`).
- Клиентские состояния (`EventClientState`, `LimbHUDState`, данные `WaveHUDPacketHandler`, кэш `TextureFallback`) — приходят пакетами/проверкой заново: кэш текстур сбрасывается при загрузке уровня и перезагрузке ресурсов.

## Данные сущности (NBT зомби)

Из `entity/InfectedZombie.addAdditionalSaveData`:

| Ключ NBT | Что |
|---|---|
| `Variant` | числовой код варианта |
| `VariantId` | строковый id вида; определяет атрибуты и текстуру |
| `Origin` | код `MobOrigins` (исходный моб носителя) |
| `BossRound` | круг босса (0 = первый); нужен для слоя усиленного облика |
| `CureTicks` | оставшиеся тики лечения антидотом (если моб лечится; переживает перезапуск) |
| `SourcePlayer`, `SourcePlayerName` | у двойника игрока — от кого скин |
| `CarriedItems` | переносимые зомби блоки (умение стройки) |

Все поля пишутся в NBT сущности и синхронизируются клиенту, поэтому вид,
круг и облик сохраняются после перезапуска и перехода между измерениями.

## Формат NBT

`InfectionData.save/load`: `Stage` (int), `StageTicksLeft` (int), `NetherTicks` (int), `Debuffs` (список `Effect`/`Amplifier`/`Duration`/`SourceTagged`); `WaveState` пишет `day`, `wave`, `madness`, `bossWave`; `EventState` — `active` (`тип:старт:тики`). `LimbData`: `Hp` (int[6], `-1` = здоров), `MaxHp` (int[6]), `Bleeding` (bool), `HeadWarned` (bool); пустой/отсутствующий тег = здоров.

## Тесты

`InfectionDataGameTest` (сериализация и стадии), `EventSchedulerGameTest` (персистентность событий), `LimbDataGameTest` (NBT-цикл частей, старые миры).

## Исходники

- `src/main/java/com/skadiproject/outbreak/WaveState.java` — данные волн
- `src/main/java/com/skadiproject/outbreak/EventState.java` — события
- `src/main/java/com/skadiproject/outbreak/InfectionData.java` — attachment
- `src/main/java/com/skadiproject/outbreak/LimbData.java` — attachment частей тела
- `src/main/java/com/skadiproject/outbreak/WaveEventState.java`

## См. также

- [Администрирование](Config-Server-Admin) — бэкапы для администраторов
- [Сеть и пакеты](Dev-System-Networking) — как данные доходят до клиента
