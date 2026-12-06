---
title: Данные и сохранение
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/WaveState.java, src/main/java/com/skadiproject/outbreak/EventState.java, src/main/java/com/skadiproject/outbreak/InfectionData.java, src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java]
updated: 2026-12-07
commit: 13088df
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
- Клиентские состояния (`EventClientState`, данные `WaveHUDPacketHandler`, кэш `TextureFallback`) — приходят пакетами/проверкой заново: кэш текстур сбрасывается при загрузке уровня и перезагрузке ресурсов.

## Данные сущности (NBT зомби)

Из `entity/InfectedZombie.addAdditionalSaveData`:

| Ключ NBT | Что |
|---|---|
| `Variant` | числовой код варианта |
| `VariantId` | строковый id вида; определяет атрибуты и текстуру |
| `Origin` | код `MobOrigins` (исходный моб носителя) |
| `BossRound` | круг босса (0 = первый); нужен для слоя усиленного облика |
| `SourcePlayer`, `SourcePlayerName` | у двойника игрока — от кого скин |
| `CarriedItems` | переносимые зомби блоки (умение стройки) |

Все поля пишутся в NBT сущности и синхронизируются клиенту, поэтому вид,
круг и облик сохраняются после перезапуска и перехода между измерениями.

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

- [Администрирование](Config-Server-Admin) — бэкапы для администраторов
- [Сеть и пакеты](Dev-System-Networking) — как данные доходят до клиента
