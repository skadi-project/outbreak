---
title: Данные и сохранение
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveState.java, src/main/java/com/skadiproject/outbreak/EventState.java, src/main/java/com/skadiproject/outbreak/InfectionData.java]
updated: 2026-12-05
commit: 301053e
---

# Данные и сохранение

Что и где хранится; всё переживает перезапуск сервера (правило 5 AGENTS.md).

## Данные мира (SavedData)

| Класс | NBT-имя | Содержимое | Где хранится |
|---|---|---|---|
| `WaveState` | `outbreak_wave_state` | `day`, `wave`, `madness`, `bossWave` | Верхний мир (`overworld.getDataStorage()`) |
| `EventState` | `outbreak_event_state` | карта «тип события → оставшиеся дни» | Верхний мир |
| `WaveEventState` | (служебное) | время смены дня для GameTest | Верхний мир |

Паттерн: `world.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(EventState::new, EventState::load), DATA_NAME)` — состояние общее для всех измерений, берётся всегда из Верхнего мира, чтобы загрузка Нижнего мира не перезаписала волну нулями.

## Данные игрока (Attachment)

`outbreak:infection_data` (`InfectionData`), тип `AttachmentType.serializable(InfectionData::new)`:

- `stage` (0–3), `stageTicksLeft` — стадия и тики до следующей
- счётчик минут в Нижнем мире (`netherInfectionThresholdMinutes`)
- список `DebuffEntry(effectId, amplifier, durationTicks)`

Сериализуется автоматически в данные игрока → заражение переживает выход из мира. `copyOnDeath` не установлен: после смерти игрок возрождается здоровым (PLAN.md раздел 6).

## Не сохраняется

- `StorageIndex` (кэш хранилищ) — восстанавливается при сканировании/событиях блоков.
- Состояние боссбаров `BossSpawnHandler` — пересоздаётся; `bossWave` в `WaveState` защищает от повторного спавна босса.
- Клиентские состояния (`EventClientState`, данные `WaveHUDPacketHandler`) — приходят пакетами заново при входе.

## Формат NBT

`InfectionData.save/load`: `Stage` (int), `StageTicksLeft` (int) и поля счётчиков/дебаффов; `WaveState` и `EventState` аналогично пишут свои поля в `CompoundTag`.

## Тесты

`InfectionDataGameTest` (сериализация и стадии), `EventSchedulerGameTest` (персистентность событий).

## Исходники

- `src/main/java/com/skadiproject/outbreak/WaveState.java` — данные волн
- `src/main/java/com/skadiproject/outbreak/EventState.java` — события
- `src/main/java/com/skadiproject/outbreak/InfectionData.java` — attachment
- `src/main/java/com/skadiproject/outbreak/WaveEventState.java`

## См. также

- [03-configuration/server-admin.md](../../03-configuration/server-admin.md) — бэкапы для администраторов
- [networking.md](networking.md) — как данные доходят до клиента
