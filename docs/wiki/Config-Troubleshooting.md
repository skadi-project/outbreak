---
title: Проблемы настройки
audience: admin
status: draft
source: [src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/CommandHandler.java, src/main/java/com/skadiproject/outbreak/ClientConfig.java]
updated: 2026-12-07
commit: 13088df
---

# Проблемы настройки

Таблица «симптом → причина → решение». Все ключи из `Config.java`; команды — из `CommandHandler.java`.

| Симптом | Причина | Решение |
|---|---|---|
| Мод не загружается, в логе ошибка TOML | Синтаксическая ошибка в `config/outbreak-common.toml` (пропущена кавычка, запятая в списке) | Исправьте строку с ошибкой или удалите файл — мод создаст новый |
| Значение конфига «не применяется» | Значение вне диапазона — NeoForge подставляет значение по умолчанию | Проверьте диапазон в [справочнике](Ref-Config) |
| Изменил конфиг, ничего не поменялось на сервере | COMMON-конфиг читается один раз на запуск | `/outbreak reload` или перезапуск сервера |
| `/outbreak` пишет «Недостаточно прав» | Нужен уровень оператора 2 | `/op <ник>` |
| Зомби не появляются | `spawnInfected = false` или `spawnChance = 0`, или волна 0 (до 10-х суток) | Проверьте ключи; волна начинается с 10-х суток (`WaveCalculator`) |
| Ванильные зомби продолжают спавниться | `replaceHostileMobs = false` | Установите `true` и `/outbreak reload` |
| Дракон/Иссушитель не спавнятся | Они в `removedBosses` по умолчанию | Удалите записи из списка `removedBosses` |
| Энд-портал не активируется | `endBlocked = true` | Установите `false` и `/outbreak reload` |
| Слишком много зомби, TPS падает | Большие лимиты или ночные толпы | Снизьте `maxZombiesPerPlayer`, `maxZombiesPerWorld`, `nightCrowdBase`, `repathBudgetPerTick` (см. [Администрирование](Config-Server-Admin)) |
| HUD волны не показывает лимит | `hudShowCap = false` | Включите в `config/outbreak-client.toml` |
| Зомби выглядят как в версии 1.0 (одна текстура) | Клиентский `customModels = false` или ресурспак не загрузился | Проверьте `config/outbreak-client.toml`; `/outbreak perf models on` |
| Нет свечения глаз | `modelGlow = false` или у вида нет слоя | Проверьте `modelGlow`; список светящихся видов — в [командах](Ref-Commands) |
| Зомби-житель без своей текстуры | `customZombieVillager = false` | Включите ключ в клиентском конфиге |
| В логе предупреждение о текстуре, зомби «старый» | Пропал или битый PNG вида (`TextureFallback` откатился на 1.0) | Верните файл `assets/outbreak/textures/entity/infected_zombie/<id>.png`; перезагрузите ресурсы `F3+T` |
| `/outbreak perf` не существует | Команда клиентская, на выделенном сервере её нет | Запускайте замер в клиенте/одиночной игре |
| События не запускаются случайно | Все базовые шансы 0 | Проверьте `eventSupplyDropBase` и аналогичные |
| Кровавая луна не начинается через команду | Уже активна Голубая луна (конфликт) | `/outbreak event stop blue_moon`, затем start |
| Босс не пришёл на 10-й волне | Босс спавнится ночью (`bossDue`: ночь + боссовая волна) | Дождитесь ночи или `/outbreak event list`, `/outbreak info` |
| Конфиг не синхронизируется у игрока | Клиентский HUD-конфиг локальный, серверный клиенту не нужен | Норма: серверные значения используются на сервере |

Если проблема не в списке — соберите лог (`logs/latest.log`) и проверьте `[Outbreak]`-строки; при `debug = true` лог подробнее.

## См. также

- [О моде](About-Overview) — как менять конфиг
- [Проблемы игрока](Player-Troubleshooting) — проблемы игрока
