---
title: Справочник команд
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/CommandHandler.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java, src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java, src/main/java/com/skadiproject/outbreak/Limb.java]
updated: 2026-12-20
commit: 6ec5598
---

# Справочник команд

Почти все команды мода находятся под корневой командой `/outbreak` и требуют уровень оператора 2 (`source.hasPermission(2)`, `CommandHandler.register`). Исключения: `/outbreak perf` — клиентская команда без op-прав, `/outbreakstate` — отдельная команда для любого игрока. Страница собрана из кода.

## Таблица команд

| Синтаксис | Права | Описание | Пример |
|---|---|---|---|
| `/outbreak wave <value>` | уровень 2 | Задать номер волны (целое ≥ 0). Запускает событие начала волны (замена мобов, анонс) и сбрасывает защиту от повтора босса. | `/outbreak wave 5` |
| `/outbreak wave next` | уровень 2 | Переключить на следующую волну. | `/outbreak wave next` |
| `/outbreak day <value>` | уровень 2 | Задать номер суток (целое ≥ 1). Волна пересчитывается из суток, запускается событие начала дня. | `/outbreak day 100` |
| `/outbreak info` | уровень 2 | Показать состояние: волна, сутки, время до следующей волны, лимит зомби, Безумие, заражение смотрящего, счётчик Нижнего мира. | `/outbreak info` |
| `/outbreak reload` | уровень 2 | Перечитать конфиги мода. | `/outbreak reload` |
| `/outbreak cap` | уровень 2 | Показать текущий лимит зомби на игрока (`maxZombiesPerPlayer`), число игроков в расчёте, текущую цель обычного спавна, мировой лимит и число зомби в мире. | `/outbreak cap` |
| `/outbreak cap <value>` | уровень 2 | Задать мировой лимит зомби (`maxZombiesPerWorld`). Верхней границы нет; **`0` = без лимита**. Значение выше `limitsWarnThreshold` (150) даёт предупреждение о возможных зависаниях. Сохраняется в `outbreak-common.toml`. | `/outbreak cap 300`, `/outbreak cap 0` |
| `/outbreak cap player <value>` | уровень 2 | Задать лимит зомби на игрока (`maxZombiesPerPlayer`) для отправителя-игрока; сохраняется в конфиг и рассылается на клиенты пакетом `zombie_sync` (HUD). | `/outbreak cap player 50`, `/outbreak cap player 0` |
| `/outbreak madness <on\|off>` | уровень 2 | Включить или выключить Безумие принудительно (значения: `on`, `off`, `true`, `false`). | `/outbreak madness on` |
| `/outbreak infect <player> [stage]` | уровень 2 | Заразить игрока; `stage` 0–3 (по умолчанию 1). | `/outbreak infect Steve 2` |
| `/outbreak cure <player>` | уровень 2 | Полностью вылечить игрока от заражения. | `/outbreak cure Steve` |
| `/outbreak immunity <targets>` | уровень 2 | Показать состояние иммунитета каждой цели (иммунен/не иммунен, тип и координаты). Пустой селектор даёт сообщение «Цели не найдены…». Выдать иммунитет командой нельзя — только лечением антидотом. | `/outbreak immunity @e[type=cow,distance=..10]` |
| `/outbreak immunity clear <targets>` | уровень 2 | Снять признак иммунитета у целей (применяется ко всем сущностям селектора, иммунным и нет). | `/outbreak immunity clear @e[type=cow,distance=..10]` |
| `/outbreak limbs <targets>` | уровень 2 | Показать прочность всех шести частей каждой цели с состоянием (ранена/тяжело/СЛОМАНА) и кровотечением; сводка «Повреждённых: N из M». | `/outbreak limbs @a` |
| `/outbreak limbs clear <targets>` | уровень 2 | Сбросить все части целей до максимума (модификаторы снимаются сразу, HUD обновляется). | `/outbreak limbs clear Steve` |
| `/outbreak limbs hurt <part> <amount> [targets]` | уровень 2 | Уронить часть напрямую (минуя события; смерть от головы и предупреждение срабатывают). Части: `head`, `torso`, `arm_left`, `arm_right`, `leg_left`, `leg_right`; `amount` 1–1000; без селектора — сам источник. | `/outbreak limbs hurt leg_left 30 Steve` |
| `/outbreak limbs heal <part> <amount> [targets]` | уровень 2 | Восстановить часть напрямую. Симметрина `hurt` — для тестов и карт. | `/outbreak limbs heal head 60 Steve` |
| `/outbreak summon <variant>` | уровень 2 | Призвать заражённого зомби указанного вида рядом с игроком. Виды: `base` + все ID из `data/outbreak/zombie_variants/`. | `/outbreak summon brute` |
| `/outbreak stress <count>` | уровень 2 | Призвать 1–300 зомби (стресс-тест лимитов и производительности). Виды раздаются по кругу, чтобы в замер попали свечение и усиление. | `/outbreak stress 100` |
| `/outbreak gallery [group]` | уровень 2 | Стенд моделей перед игроком. Группы: `variants`, `bosses`, `carriers`, `all` (по умолчанию `all`). | `/outbreak gallery all` |
| `/outbreak gallery clear` | уровень 2 | Убрать стенд моделей. | `/outbreak gallery clear` |
| `/outbreak model <id> [round]` | уровень 2 | Одна модель по id из галереи в 4 блоках перед игроком; `round` 0–5 — круг босса (для усиленного облика). | `/outbreak model colossus 2` |
| `/outbreak perf measure <seconds>` | клиент | Замер времени кадра, `seconds` 1–120. Второй замер сравнивается с первым и сверяется с порогом `maxFpsDropPercent`. | `/outbreak perf measure 20` |
| `/outbreak perf models <on\|off>` | клиент | Переключить `customModels` на лету и сохранить клиентский конфиг. | `/outbreak perf models off` |
| `/outbreak event start <type>` | уровень 2 | Запустить событие вручную. Типы: `supply_drop`, `blood_moon`, `blue_moon`, `horde`, `fog`. Отказ при конфликте (луны несовместимы). | `/outbreak event start blood_moon` |
| `/outbreak event stop [type]` | уровень 2 | Остановить указанное событие или все, если тип не задан. | `/outbreak event stop` |
| `/outbreak event list` | уровень 2 | Показать активные события. | `/outbreak event list` |
| `/outbreakstate` | любой игрок | Отдельная от `/outbreak` команда (без op-прав): показать свои части тела (прочность, состояние, кровотечение), стадию заражения, секунды до перехода и счётчик Нижнего мира. В консоли недоступна, чужие данные не показывает. | `/outbreakstate` |

## Заметки

- `/outbreak wave` сбрасывает защиту от повторного спавна босса (`WaveState.setWave`), чтобы боссовая волна всегда выдавала босса при явной установке.
- `/outbreak day` — удобный способ быстрой проверки: волна = сутки / 10 (см. [Dev-System-Wave](Dev-System-Wave)).
- `/outbreak limbs hurt` при обнулении головы выполняет ту же логику смерти, что и удар (титр, `outbreak:head_trauma`), поэтому годится для проверки `limb.headBreakFatal` без зомби. `limbs`/`limbs clear` требуют селектор целей (как `immunity`).
- Все события видны всем игрокам сервера; при старте события рассылается `event_sync` и сообщение в чат.
- Галерея и `/outbreak model` спавнят зомби с меткой `ModelGallery.TAG`: они не считаются лимитом зомби, не двигаются и не получают урон. Ставьте их в творческом режиме и убирайте `gallery clear`.
- `/outbreak perf` — **клиентская** команда (`RegisterClientCommandsEvent`, `ClientPerfHandler`): она есть только в клиенте игрока и в одиночной игре. На выделенном сервере `/outbreak perf` недоступна.
- Для честного замера: снять лимит FPS (Настройки → Графика → Макс. FPS: без ограничений, VSync выкл), `/outbreak perf models on`, `measure`, затем `models off`, `measure`. При включённом лимите команда предупреждает, что замер упрётся в потолок.

## См. также

- [Команды](Config-Commands) — то же с примерами сценариев
- [Справочник конфига](Ref-Config) — ключи, которые меняет `reload`
