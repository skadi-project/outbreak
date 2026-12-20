---
title: Как добавить умение ИИ
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/ZombieSkill.java, src/main/java/com/skadiproject/outbreak/ZombieSkillManager.java, src/main/java/com/skadiproject/outbreak/ZombieJumpGoal.java]
updated: 2026-12-20
commit: 74161c0
---

# Как добавить умение ИИ

Цель: новое поведение зомби, включающееся с заданной волны. Время: ~30–60 минут. Предполагает знание [системы ИИ](Dev-System-Zombie-AI).

## Шаг 1. Ключ конфига

`src/main/java/com/skadiproject/outbreak/Config.java`:

```java
// S?.?: новое умение
public static final ModConfigSpec.IntValue SKILL_AMBUSH_WAVE = BUILDER
        .comment("Wave from which zombies ambush from behind walls.")
        .defineInRange("skillAmbushWave", 5, 1, 999);
```

## Шаг 2. Элемент enum

`src/main/java/com/skadiproject/outbreak/ZombieSkill.java`: добавьте константу и ветку в `switch` метода волны:

```java
AMBUSH(5),
// в методе волны:
case AMBUSH -> Config.SKILL_AMBUSH_WAVE.get();
```

## Шаг 3. Цель ИИ (Goal)

Создайте `src/main/java/com/skadiproject/outbreak/ZombieAmbushGoal.java` по образцу `ZombieJumpGoal` (106 строк): конструктор принимает `InfectedZombie`, метод `canUse()` проверяет умение (`ZombieSkillManager` / волна из `WaveState`) и бюджет производительности (`PerformanceBudget`) для тяжёлых операций.

## Шаг 4. Подключение к сущности

В `src/main/java/com/skadiproject/outbreak/entity/InfectedZombie.java` (`registerGoals` или в `ZombieSkillManager.applySkills(zombie, wave)`) добавьте цель с проверкой волны — так умение включится у живых зомби при смене волны (слушатель в `Outbreak.commonSetup`).

## Шаг 5. Конфиг-файл и числа

Все числа умения (радиусы, кулдауны) — новые ключи в `Config` по [how-to-add-config-option](Dev-HowTo-Config-Option).

> **Не проверено сборкой.** Шаги руководства не проверялись отдельной сборкой в 1.5.0.

## Проверка

```bash
./gradlew build && ./gradlew runGameTestServer
```

В игре: `/outbreak wave <N-1>` — умения нет; `/outbreak wave <N>` — зомби ведут себя по-новому. Тяжёлые операции проверьте `/outbreak stress 100` и наблюдением TPS.

## Типичные ошибки

| Симптом | Причина | Решение |
|---|---|---|
| Умение не включается | `canUse` не проверяет волну или слушатель `onWaveStart` не обновляет умения | Проверьте цепочку `WaveEvents` → `ZombieSkillManager.onWaveStart` |
| TPS проседает | Перепланирование путей каждый тик | Вставьте проверку `PerformanceBudget` и частотный конфиг-ключ |

## См. также

- [ИИ зомби](Dev-System-Zombie-AI) — существующие умения
- [Производительность](Dev-System-Performance)
