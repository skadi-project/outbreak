---
title: Установка
audience: player
status: draft
source: [README.md, gradle.properties]
updated: 2026-12-05
commit: 8479481
---

# Установка

Как установить Outbreak на клиент.

## Что нужно

| Что | Версия |
|---|---|
| Minecraft Java Edition | 1.21.1 |
| NeoForge | 21.1.x |
| Мод | `outbreak-1.0.0.jar` |
| Java | 21 (идёт с лаунчером) |

## Шаги

1. Установите NeoForge для Minecraft 1.21.1 через официальный установщик (выберите в лаунчере профиль NeoForge).
2. Найдите папку `mods`:
   - официальный лаунчер: `%APPDATA%\.minecraft\mods` (Windows), `~/Library/Application Support/minecraft/mods` (macOS), `~/.minecraft/mods` (Linux);
   - Prism/MultiMC: папка сборки → `minecraft/mods`.
3. Положите `outbreak-1.0.0.jar` в `mods`.
4. Запустите игру с профилем NeoForge.
5. Проверка: в главном меню → «Моды» → в списке есть **Outbreak**; в мире появится HUD волны в левом верхнем углу.

## На сервер

Мод должен стоять и на сервере, и у игроков (см. [администрирование сервера](../03-configuration/server-admin.md)).

## Если что-то пошло не так

- Игра падает при запуске — версия NeoForge не 21.1.x или Minecraft не 1.21.1.
- Мод в списке, HUD нет — вы в меню; зайдите в мир.
- Смотрите `logs/latest.log`.

Подробнее: [проблемы игрока](troubleshooting.md).

## См. также

- [первые дни](first-days.md) — что делать дальше
- [конфиг игрока](../03-configuration/client-config.md) — настройки HUD
