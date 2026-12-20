---
title: Известные проблемы
audience: developer
status: draft
source: [CHANGELOG.md, agent/PROGRESSv1_5_0.md, audit/AUDIT_CODE.md, audit/TODO.md, src/main/java/com/skadiproject/outbreak/TextureRegistry.java, src/main/java/com/skadiproject/outbreak/TextureFallback.java, src/main/java/com/skadiproject/outbreak/LimbData.java, src/main/java/com/skadiproject/outbreak/Config.java, src/main/java/com/skadiproject/outbreak/SupplyDropHandler.java]
updated: 2026-12-20
commit: caf1715
---

# Известные проблемы

Актуально для версии 1.5.0 (ревизия S79, отчёт `audit/AUDIT_CODE.md`). Исторические разделы `CHANGELOG.md` сохраняют статус прошлых релизов.

| Проблема | Категория | Обходной путь |
|---|---|---|
| Внешний вид зависит от ванильной модели: два вида одного архетипа различаются текстурой, а не силуэтом | Ресурсы | Осознанное ограничение подхода «ванильные модели + текстуры»; узнаваемость задаётся лицом, палитрой и маркерами |
| Джунгли-вид (Jungle) требует доработки спавна в биомах | Спавн | Отложено; вид не включён в пул спавна (см. отложенные задачи в `audit/`) |
| Ключи `supplyMedWeight` / `supplyFoodWeight` / `supplyBonusWeight` объявлены в конфиге и описаны, но в 1.5.0 не влияют на выбор случайного лута (F09 в `audit/AUDIT_CODE.md`) | Конфиг/лут | Оставлено без изменения баланса до решения владельца; фактический лут всегда содержит ≥1 лекарство и ≥1 еду, бонус — `supplyBonusChance`/`supplyBonusItems` |
| Флейк `daytimehordestartswithonebudgetedbatch` (таймаут форсированных чанков на координатах +512) | Тесты | Исправлен в S79.3: тест перенесён на чанк тестовой структуры, кольцо 8–1, forced-чанки не используются |
| ~~Креативный игрок умирает от прямого урона босса/событий (`genericKill`)~~ | Геймплей | Исправлено в 1.2.1: тип урона `outbreak:infection` + `PlayerProtection.canModHurt` |
| ~~Креативный игрок умирает от заражения на 3-й стадии~~ | Геймплей | Проверено: `PlayerProtection.canModHurt` защищает Творческий/Наблюдатель; страница `About-Creative-Tab` исправлена в 1.5.0 |

## Совместимость и старые миры

- Проверенная совместимость (историческая проверка 1.2.1): JEI 19.76.1.484, Jade 15.10.6, MezzConfig 0.7.1, Sodium 0.8.14-beta.3, Iris 1.8.14-beta.1. Выделенный сервер с JEI/Jade/MezzConfig стартует без мода-ошибок; клиент с Sodium показывает модели без артефактов. Sodium/Iris — клиентские моды, на выделенном сервере не запускаются (ограничение самих модов).
- В 1.5.0 авто-регрессия: `./gradlew build`, `python3 scripts/test_compat.py` (4/4), `python3 scripts/test_zombie_textures.py` (46/46), `./gradlew runGameTestServer` — 468/468; отдельный серверный прогон — GameTestServer. Полноценная приёмка в одиночной игре и мультиплеере — S81.2 (человек).
- Миры 1.0.0–1.4.4 открываются без конвертации: отсутствие `outbreak:infection_immunity` = нет иммунитета, отсутствие `outbreak:limb_data` = все части здоровы, старые форматы событий мигрируют по правилам 1.4.4 (маркер `−1` / тики от старта). NBT-устойчивость проверяется `ErrorHandlingGameTest` (`s117Errors`) и `InfectionDataGameTest`.

## Исторические находки из журналов версий

- «Гонки волны» в тестах S3/S6 были симптомом реального бага: детёныши Королевы наследовали вариант `queen` и размножались экспоненциально. Исправлено гвардией `isBaby()` в `onQueenTick` (fix b070133).
- Потеря 39% FPS в 1.1: `TextureFallback` открывал PNG на каждый кадр для каждого зомби. Исправлено кэшем решения по id (`0c6a377`); GameTest `cacheAvoidsRepeatedFileChecks`. Разбор — на странице [производительность внешнего вида](Dev-Model-Performance).

Новые проблемы фиксируйте в журнале активной версии (`agent/PROGRESSv1_5_0.md`) и `CHANGELOG.md`; отложенные задачи — в `audit/` (отложенные задачи и решения владельца).

## См. также

- [Отладка](Dev-Debugging)
- [Проблемы настройки](Config-Troubleshooting)
- [Производительность внешнего вида](Dev-Model-Performance)
- [Тестирование](Dev-Testing)
