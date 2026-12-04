---
title: Админ-команды
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/CommandHandler.java]
updated: 2026-12-05
commit: bb37a1d
---

# Админ-команды

Все команды мода — под `/outbreak`, право — уровень оператора 2. Полный справочник: [06-reference/commands-reference.md](../06-reference/commands-reference.md).

## Примеры сценариев

| Задача | Команда |
|---|---|
| Перейти к 5-й волне | `/outbreak wave 5` |
| Следующая волна | `/outbreak wave next` |
| Посмотреть состояние | `/outbreak info` |
| Перечитать конфиг после правки | `/outbreak reload` |
| Включить Безумие | `/outbreak madness on` |
| Заразить игрока на 2-ю стадию | `/outbreak infect Steve 2` |
| Вылечить игрока | `/outbreak cure Steve` |
| Призвать Брута | `/outbreak summon brute` |
| Стресс-тест 100 зомби | `/outbreak stress 100` |
| Начать Кровавую луну | `/outbreak event start blood_moon` |
| Остановить все события | `/outbreak event stop` |
| Список активных событий | `/outbreak event list` |

## Заметки

- Типы событий: `supply_drop`, `blood_moon`, `blue_moon`, `horde`, `fog`. Кровавая и Голубая луны конфликтуют: одновременно активна только одна.
- `/outbreak wave 10` спавнит босса заново даже если босс этой волны уже приходил (сброс защиты в `WaveState.setWave`).
- `/outbreak day 100` включает Безумие естественным путём (волна = сутки/10).

## См. также

- [06-reference/commands-reference.md](../06-reference/commands-reference.md)
- [recipes-cookbook.md](recipes-cookbook.md)
