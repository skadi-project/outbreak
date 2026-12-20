---
title: Пакет infection
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java, src/main/java/com/skadiproject/outbreak/InfectionData.java, src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java, src/main/java/com/skadiproject/outbreak/AntidoteHandler.java, src/main/java/com/skadiproject/outbreak/RemoteVillageInfection.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java, src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java]
updated: 2026-12-20
commit: 27d4674
---

# Пакет infection

Заражение игроков: источники, стадии, дебаффы, лечение, счётчик Нижнего мира.

## Назначение

Вся логика заражения игрока на сервере; клиенту отправляется только номер стадии (`InfectionSyncPacket`).

## Ключевые классы

| Класс | Роль | Важные методы |
|---|---|---|
| `InfectionData` | Attachment `outbreak:infection_data`: `stage` (0–`MAX_STAGE`=3), `stageTicksLeft`, счётчик Нижнего мира, список `DebuffEntry` | `getStage`, `setStage`, сериализация в NBT |
| `PlayerInfectionHandler` | Заражение от удара/мяса, тикер стадий, сообщения | `onLivingDamage`, `onEatInfectedMeat`, `onServerTickPost` |
| `PlayerDebuffHandler` | Дебаффы при ударе: пул эффектов растёт с волнами | `onLivingDamage` |
| `AntidoteHandler` | Шанс лечения антидотом по стадии | — |
| `RemoteVillageInfection` | Заражение деревень в далёких чанках | `onChunkLoad`, `onServerTick` |

## Как это работает

```mermaid
stateDiagram-v2
    [*] --> S1: удар зомби (infectionHitChanceWave1..9, Madness) или сырое мясо (infectedMeatInfectionChance)
    S1 --> S2: infectionStageSeconds * 20 тиков
    S2 --> S3
    S3 --> Превращение
    S1 --> [*]: антидот (cureChanceStageN) / смерть игрока (сброс, без copyOnDeath; 1.4 — и сброс частей, limb.resetOnDeath)
```

Шанс заражения интерполируется линейно между `Wave1` и `Wave9`, после 9-й — значение `Wave9`, в Безумии — `Madness`. Дебаффы: пулы эффектов по волнам (`POOL_BASE`: Слабость, Медлительность; `POOL_MID`: + Тошнота, Усталость; `POOL_HIGH`: + Голод, Слепота; `POOL_FULL`: + Иссушение). Максимум одновременно — `maxDebuffs`; Слепота и Тошнота длятся `debuffBlindnessSeconds`/`debuffNauseaSeconds`, а длительность любого боевого дебаффа (включая «постоянные» записи прошлых версий) ограничена потолком `debuffMaxSeconds` (60 с по умолчанию); шанс наложения умножен на `debuffApplyChance`.

> **Заметка.** Классы частей тела (`Limb`, `LimbData`, `LimbDamageHandler`, `LimbEffectHandler`, `LimbsMedicalEffects`) формально лежат в корневом пакете, но по смыслу образуют ту же область «статус игрока» — описание: [Система частей тела](Dev-System-Limbs). Эффекты частей в `InfectionData` не пишутся (изоляция слоёв).

## Данные

Attachment сериализуется (переживает перезапуск сервера), `copyOnDeath` не установлен — после смерти игрок здоров (PLAN.md раздел 6).

## Конфиг

`infectionHitChanceWave1/9/Madness`, `infectionStageSeconds`, `netherInfectionThresholdMinutes`, `cureChanceStage1/2/3`, `infectedMeatInfectionChance`, `debuffHitChance*`, `maxDebuffs`, `debuffBlindnessSeconds`, `debuffNauseaSeconds`, `debuffMaxSeconds`, `debuffApplyChance`, `playerImmunity`, `infectionDecay`, `maxInfection`.

## Как расширять

Новый источник заражения — по образцу `onEatInfectedMeat` (`LivingEntityUseItemEvent.Finish`). См. [infection-system](Dev-System-Infection).

## Подводные камни

- `stageTicksLeft` тикает только пока игрок онлайн (серверный тикер по игрокам).
- Счётчик Нижнего мира убывает в Верхнем мире с той же скоростью.

## Тесты

`InfectionDataGameTest` — самый большой тест-класс (2590 строк): стадии, лечение, счётчики. Части тела: `LimbDataGameTest`, `LimbDamageGameTest`, `LimbEffectGameTest`, `LimbMedicalGameTest`, `LimbSyncGameTest`, `LimbCommandGameTest` — см. [систему частей](Dev-System-Limbs).

## Исходники

- `src/main/java/com/skadiproject/outbreak/InfectionData.java`: данные
- `src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java`: заражение
- `src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java`: дебаффы
- `src/main/java/com/skadiproject/outbreak/AntidoteHandler.java`: антидот
- `src/main/java/com/skadiproject/outbreak/RemoteVillageInfection.java`: деревни

## Защита игрока

| Класс | Роль |
|---|---|
| `PlayerProtection` | `canModHurt(player)` — Творческий и Наблюдатель неуязвимы для мода; `infectionSource(level)` даёт урон `outbreak:infection`; `isInfectionDamage(source)` различает смерть от заражения для зомби-двойника |
| `HealthHazard` | `isFatalDebuff(effect)` — добить может только «кровотечение» (`WITHER`); яд не тикает при здоровье ≤ 1 |
| `CarrierGrammar` | род названий яиц-носителей (`Заражённая корова`) |

`PlayerInfectionHandler.resolveStageEnd(data, canHurt)` — чистая функция шага стадий: `NONE` / `DIED` / `PROTECTED`. В защищённом режиме третья стадия **сохраняется** (таймер в нуле), а не сбрасывается, как было в 1.2.0; при смене режима на Выживание заражение продолжается и убивает.

## См. также

- [Система заражения](Dev-System-Infection)
- [Система частей тела](Dev-System-Limbs) — классы частей в корневом пакете
