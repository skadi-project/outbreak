---
title: Справочник команд
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/CommandHandler.java]
updated: 2026-12-05
commit: f2c82ee
---

# Справочник команд

Все команды мода находятся под корневой командой `/outbreak` и требуют уровень оператора 2 (`source.hasPermission(2)`, `CommandHandler.register`). Страница собрана из кода.

## Таблица команд

| Синтаксис | Права | Описание | Пример |
|---|---|---|---|
| `/outbreak wave <value>` | уровень 2 | Задать номер волны (0–1000). Запускает событие начала волны (замена мобов, анонс). | `/outbreak wave 5` |
| `/outbreak wave next` | уровень 2 | Переключить на следующую волну. | `/outbreak wave next` |
| `/outbreak day <value>` | уровень 2 | Задать номер суток (1–10000). Волна пересчитывается из суток. | `/outbreak day 100` |
| `/outbreak info` | уровень 2 | Показать состояние: волна, сутки, время до следующей волны, лимит зомби, Безумие, заражение смотрящего, счётчик Нижнего мира. | `/outbreak info` |
| `/outbreak reload` | уровень 2 | Перечитать конфиги мода. | `/outbreak reload` |
| `/outbreak cap <value>` | уровень 2 | Задать лимит зомби на игрока (1–100), с синхронизацией на клиент. | `/outbreak cap 50` |
| `/outbreak madness <on\|off>` | уровень 2 | Включить или выключить Безумие принудительно (значения: `on`, `off`, `true`, `false`). | `/outbreak madness on` |
| `/outbreak infect <player> [stage]` | уровень 2 | Заразить игрока; `stage` 0–3 (по умолчанию 1). | `/outbreak infect Steve 2` |
| `/outbreak cure <player>` | уровень 2 | Полностью вылечить игрока от заражения. | `/outbreak cure Steve` |
| `/outbreak summon <variant>` | уровень 2 | Призвать заражённого зомби указанного вида рядом с игроком. Виды: `base` + все ID из `data/outbreak/zombie_variants/`. | `/outbreak summon brute` |
| `/outbreak stress <count>` | уровень 2 | Призвать 1–300 зомби (стресс-тест лимитов и производительности). | `/outbreak stress 100` |
| `/outbreak event start <type>` | уровень 2 | Запустить событие вручную. Типы: `supply_drop`, `blood_moon`, `blue_moon`, `horde`, `fog`. Отказ при конфликте (луны несовместимы). | `/outbreak event start blood_moon` |
| `/outbreak event stop [type]` | уровень 2 | Остановить указанное событие или все, если тип не задан. | `/outbreak event stop` |
| `/outbreak event list` | уровень 2 | Показать активные события. | `/outbreak event list` |

## Заметки

- `/outbreak wave` сбрасывает защиту от повторного спавна босса (`WaveState.setWave`), чтобы боссовая волна всегда выдавала босса при явной установке.
- `/outbreak day` — удобный способ быстрой проверки: волна = сутки / 10 (см. [система волн](../05-developer/systems/wave-system.md)).
- Все события видны всем игрокам сервера; при старте события рассылается `event_sync` и сообщение в чат.

## См. также

- [03-configuration/commands.md](../03-configuration/commands.md) — то же с примерами сценариев
- [06-reference/config-reference.md](config-reference.md) — ключи, которые меняет `reload`
