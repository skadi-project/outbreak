---
title: Админ-команды
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/CommandHandler.java, src/main/java/com/skadiproject/outbreak/ModelGallery.java, src/main/java/com/skadiproject/outbreak/ClientPerfHandler.java, src/main/java/com/skadiproject/outbreak/Limb.java]
updated: 2026-12-13
commit: ab31e21
---

# Админ-команды

Все команды мода — под `/outbreak`, право — уровень оператора 2. Полный справочник: [Справочник команд](Ref-Commands).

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
| Проверить иммунитет сущностей (1.3.1) | `/outbreak immunity @e[type=cow,distance=..10]` |
| Снять иммунитет сущностей (1.3.1) | `/outbreak immunity clear @e[type=cow,distance=..10]` |
| Прочность частей игрока (1.4) | `/outbreak limbs Steve` |
| Сломать игроку ногу (1.4) | `/outbreak limbs hurt leg_left 30 Steve` |
| Вылечить игроку голову (1.4) | `/outbreak limbs heal head 60 Steve` |
| Сбросить все части (1.4) | `/outbreak limbs clear Steve` |
| Призвать Брута | `/outbreak summon brute` |
| Стресс-тест 100 зомби | `/outbreak stress 100` |
| Стенд всех моделей перед собой | `/outbreak gallery all` |
| Только боссы в галерее | `/outbreak gallery bosses` |
| Одна модель | `/outbreak model runner` |
| Колосс в усиленном облике (2-й круг) | `/outbreak model colossus 2` |
| Убрать стенд | `/outbreak gallery clear` |
| Замер FPS: 20 с с моделями | `/outbreak perf models on` затем `/outbreak perf measure 20` |
| Замер FPS: 20 с без моделей | `/outbreak perf models off` затем `/outbreak perf measure 20` |
| Начать Кровавую луну | `/outbreak event start blood_moon` |
| Остановить все события | `/outbreak event stop` |
| Список активных событий | `/outbreak event list` |

## Заметки

- Типы событий: `supply_drop`, `blood_moon`, `blue_moon`, `horde`, `fog`. Кровавая и Голубая луны конфликтуют: одновременно активна только одна.
- `/outbreak wave 10` спавнит босса заново даже если босс этой волны уже приходил (сброс защиты в `WaveState.setWave`).
- `/outbreak day 100` включает Безумие естественным путём (волна = сутки/10).
- `/outbreak limbs hurt` с частью `head` и уроном, обнуляющим голову, убивает игрока как настоящий удар (титр, сообщение о смерти) — быстрый тест `limb.headBreakFatal` без зомби. Синтаксис частей: `head`, `torso`, `arm_left`, `arm_right`, `leg_left`, `leg_right`.
- `/outbreak gallery` без аргумента ставит все модели; группы: `variants` (виды), `bosses` (боссы), `carriers` (носители), `all`. `/outbreak model <id> [круг]` — одна модель в 4 блоках перед игроком; `круг` 0–5 включает усиленный облик босса.
- Зомби галереи помечены меткой `outbreak_gallery`: не считаются лимитом, не двигаются, неуязвимы. Убирайте их `gallery clear`, иначе они останутся в мире.
- `/outbreak perf` — **клиентская** команда, на выделенном сервере её нет. Для честного замера снимите лимит FPS (Настройки → Графика → Макс. FPS: без ограничений, VSync выкл), затем `perf models on` → `measure`, `perf models off` → `measure`. Порог сравнения — клиентский ключ `maxFpsDropPercent` (15%).

## См. также

- [Справочник команд](Ref-Commands)
- [Рецепты настроек](Config-Cookbook)

## `/outbreak cap`

Команда принимает любые неотрицательные значения, верхней границы нет. `0` снимает лимит (в HUD и в выводе команды показывается `∞`). Значение выше `limitsWarnThreshold` (по умолчанию 150) даёт предупреждение о возможных зависаниях.

Команда меняет предел на игрока; мировой предел `maxZombiesPerWorld` продолжает действовать. Увеличение `cap` не повышает цель контроллера: при стандартных значениях `densityBase` и `densityPerWave` на волне 6 цель равна 50. См. [спавн и замену мобов](Dev-System-Spawning).
