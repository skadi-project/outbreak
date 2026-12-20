---
title: Отладка
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/DebugLogListener.java, src/main/java/com/skadiproject/outbreak/CommandHandler.java, src/main/java/com/skadiproject/outbreak/TextureFallback.java, src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java]
updated: 2026-12-20
commit: 6e5d211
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
| Босс | `/outbreak wave 10` затем ночь, или `/outbreak model patient_zero` |
| Нагрузка | `/outbreak stress 100` |
| Внешний вид вида | `/outbreak gallery variants` или `/outbreak model runner` |
| Усиленный облик босса | `/outbreak model colossus 2` |
| Замер FPS | `/outbreak perf models on` → `/outbreak perf measure 20` → `models off` → `measure 20` |
| Лимиты и цель спавна | `/outbreak cap` |
| Своё состояние без op-прав | `/outbreakstate` |

Состояние целиком: `/outbreak info` — волна, сутки, время до волны, лимиты и цель спавна, безумие, заражение, счётчик Нижнего мира; `/outbreak cap` — лимит на игрока, мировой лимит, игроки в расчёте, цель и число зомби в мире; `/outbreakstate` — свои части тела, стадия заражения и таймеры без прав оператора.

## Отладка внешнего вида

- Пропала текстура: в `latest.log` одно предупреждение `TextureFallback` на id; зомби рисуется текстурой 1.0. Проверьте файл `assets/outbreak/textures/entity/infected_zombie/<id>.png`.
- Вид «как в 1.0» у всех: клиентский ключ `customModels=false` или незагруженный ресурспак.
- Нет свечения: `modelGlow=false` либо у вида нет `*_glow.png` (список — `GLOW_IDS` в `TextureRegistry`).
- Смена ресурспака не подхватилась: кэш `TextureFallback` сбрасывается только на `F3+T` (перезагрузка ресурсов).
- Замер FPS не даёт вердикта: команда пишет «упёрся в лимит» — снимите лимит FPS и VSync, повторите (см. [производительность внешнего вида](Dev-Model-Performance)).

## Типичные ошибки и причины

| Ошибка/симптом | Причина | Что делать |
|---|---|---|
| `Unknown variant: ...` в `/outbreak summon` | Опечатка ID или JSON не загрузился | `/reload`, проверьте `data/outbreak/zombie_variants/` |
| GameTest падает глобальным состоянием | Параллельные тесты читают одну волну | Используйте `WaveState.setWaveSilent` |
| Событие конфликтует | Активна другая луна | `/outbreak event list`, `stop` |
| Конфиг-значение игнорируется | Вне диапазона `defineInRange` | Сверьте со справочником конфига |
| HUD нули после захода в Нижний мир | Устаревший баг, исправлен чтением из `overworld` | Обновите сборку |

## Исходники

- `src/main/java/com/skadiproject/outbreak/DebugLogListener.java`
- `src/main/java/com/skadiproject/outbreak/CommandHandler.java` — все команды
- `src/main/java/com/skadiproject/outbreak/ErrorHandlingGameTest.java` — устойчивость к ошибкам

## См. также

- [Тестирование](Dev-Testing)
- [Проблемы настройки](Config-Troubleshooting) — проблемы настройки
- [Производительность внешнего вида](Dev-Model-Performance) — замер FPS
