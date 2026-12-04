---
title: Отладка
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/DebugLogListener.java, src/main/java/com/skadiproject/outbreak/CommandHandler.java]
updated: 2026-12-05
commit: 5407c47
---

# Отладка

Логи, режим debug, команды отладки, типичные ошибки.

## Режим debug

```toml
debug = true   # config/outbreak-common.toml
```

Включает `DebugLogListener` (расширенный лог волн и суток) и отладочные логи `Outbreak.onLevelLoad` (состояние волны при загрузке мира). Помечен префиксом `[Outbreak]`.

## Где логи

- Клиент: `run/logs/latest.log`
- Выделенный сервер: `<папка_сервера>/logs/latest.log`
- Краш-репорты: `run/crash-reports/`

## Быстрое воспроизведение состояний

| Состояние | Команда |
|---|---|
| Волна N | `/outbreak wave N` |
| Безумие | `/outbreak day 100` или `/outbreak madness on` |
| Заражение | `/outbreak infect @s <стадия>` |
| Событие | `/outbreak event start <тип>` |
| Босс | `/outbreak wave 10` затем ночь |
| Нагрузка | `/outbreak stress 100` |

Состояние целиком: `/outbreak info` — волна, сутки, время до волны, лимит, безумие, заражение, счётчик Нижнего мира.

## Типичные ошибки и причины

| Ошибка/симптом | Причина | Что делать |
|---|---|---|
| `Unknown variant: ...` в `/outbreak summon` | Опечатка ID или JSON не загрузился | `/reload`, проверьте `data/outbreak/zombie_variants/` |
| GameTest падает глобальным состоянием | Параллельные тесты читают одну волну | Используйте `WaveState.setWaveSilent` |
| Событие конфликтует | Активна другая луна | `/outbreak event list`, `stop` |
| Конфиг-значение игнорируется | Вне диапазона `defineInRange` | Сверьте со справочником конфига |
| HUD нули после захода в Нижний мир | Устаревший баг, исправлен чтением из `overworld` | Обновите сборку |

## Исходники

- `src/main/java/com/skadiproject/outbreak/DebugLogListener.java` (23 строки)
- `src/main/java/com/skadiproject/outbreak/CommandHandler.java` — все команды
- `src/main/java/com/skadiproject/outbreak/ErrorHandlingGameTest.java` — устойчивость к ошибкам

## См. также

- [testing.md](testing.md)
- [03-configuration/troubleshooting.md](../../03-configuration/troubleshooting.md) — проблемы настройки
