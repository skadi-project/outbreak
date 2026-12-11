---
title: Outbreak — документация
audience: all
status: draft
source: [README.md, PLAN.md, src/main/java/com/skadiproject/outbreak/TextureRegistry.java]
updated: 2026-12-11
commit: 8f6d145
---

# Outbreak — документация

Wiki-документация мода «Outbreak» (NeoForge 1.21.1, Java 21). Outbreak — зомби-мод с волнами: каждые 10 игровых суток начинается новая волна эпидемии, зомби умнеют и мутируют, а после 100 суток наступает бесконечное Безумие.

Релиз **1.4.0**: урон по частям тела (голова/торс/руки/ноги со своей прочностью, эффекты и лечение переломов, HUD-силуэт, шина) — см. [Части тела](About-Limbs). Предыдущий релиз 1.3.1: лечение заражённых мобов, дроп носителей, кожа из гнилой плоти, лут данжей.

**Быстрый старт:** [Установка](Player-Installation) → [Первые дни](Player-First-Days) → [Как лечиться](Player-Healing-Guide).

## О моде

- [О моде](About-Overview) — концепция, особенности, требования
- [Волны и расписание](About-Waves)
- [Заражённые зомби и виды](About-Zombies)
- [Заражение игрока](About-Infection)
- [Части тела](About-Limbs) — локальный урон по шести частям (1.4)
- [Предметы лечения и рецепты](About-Items-And-Recipes)
- [Креатив и вкладка мода](About-Creative-Tab) — вкладка «Outbreak» и яйца призыва (1.2)
- [События мира](About-Events)
- [Правила мира](About-World-Rules)
- [Глоссарий](About-Glossary)
- [Частые вопросы](About-FAQ)

## Руководство игрока

- [Установка](Player-Installation)
- [Первые дни](Player-First-Days)
- [Как лечиться](Player-Healing-Guide)
- [Как действовать при событиях](Player-Events-Guide)
- [Одиночная игра и мультиплеер](Player-Singleplayer-Vs-Multiplayer)
- [Проблемы игрока](Player-Troubleshooting)

## Настройка (игроки и администраторы серверов)

- [Настройка мода](Config-Overview)
- [Клиентский конфиг](Config-Client)
- [Серверный конфиг по разделам](Config-Server)
- [Готовые пресеты](Config-Presets)
- [Рецепты настроек](Config-Cookbook)
- [Админ-команды](Config-Commands)
- [Датапаки](Config-Datapacks)
- [Администрирование сервера](Config-Server-Admin)
- [Проблемы настройки](Config-Troubleshooting)

## Для программистов

- [Раздел для разработчиков](Dev-Overview)
- [Начало работы](Dev-Getting-Started)
- [Архитектура](Dev-Architecture)
- [Структура проекта](Dev-Project-Structure)
- [Карта кода](Dev-Code-Map)

Пакеты кода: [core](Dev-Package-Core) · [config](Dev-Package-Config) · [mob](Dev-Package-Mob) · [infection](Dev-Package-Infection) · [item](Dev-Package-Item) · [event](Dev-Package-Event) · [world](Dev-Package-World) · [client](Dev-Package-Client)

Системы: [волны](Dev-System-Wave) · [заражение](Dev-System-Infection) · [части тела](Dev-System-Limbs) · [ИИ зомби](Dev-System-Zombie-AI) · [спавн и замена мобов](Dev-System-Spawning) · [события](Dev-System-Events) · [сеть](Dev-System-Networking) · [данные](Dev-System-Persistence) · [производительность](Dev-System-Performance)

Расширение: [точки расширения](Dev-Extension-Points) · [новый вид зомби](Dev-HowTo-Zombie-Variant) · [новое умение ИИ](Dev-HowTo-AI-Skill) · [новое событие](Dev-HowTo-Event) · [новый предмет и рецепт](Dev-HowTo-Item-And-Recipe) · [новый ключ конфига](Dev-HowTo-Config-Option) · [звук и перевод](Dev-HowTo-Sound-And-Lang) · [мод-дополнение](Dev-Writing-An-Addon)

Внешний вид зомби (1.1): [производительность внешнего вида](Dev-Model-Performance) · [архетипы и модели-владельцы](Dev-Model-Archetypes) · [спецификация текстур](Dev-Model-Spec) · [стиль-гайд](Dev-Model-Style) · [инвентаризация текстур 1.0](Dev-Model-Textures-V1) · [каталог моделей и текстур](Ref-Model-Catalog)

Прочее: [тестирование](Dev-Testing) · [отладка](Dev-Debugging) · [стиль кода](Dev-Code-Style) · [сборка и публикация](Dev-Build-And-Release) · [известные проблемы](Dev-Known-Issues)

## Справочники

- [Конфиг: все ключи](Ref-Config)
- [Команды](Ref-Commands)
- [Реестр идентификаторов](Ref-Registry)
- [События NeoForge](Ref-Events)
- [Сетевые пакеты](Ref-Network)
- [Файлы данных](Ref-Data-Files)
- [Ключи локализации](Ref-Lang-Keys)

## Ключевые факты

| Параметр | Значение |
|---|---|
| Minecraft | 1.21.1 |
| Загрузчик | NeoForge 21.1.268 |
| Java | 21 |
| Версия мода | 1.4.0 |
| ModID | `outbreak` |
| Команда мода | `/outbreak` (уровень оператора) |
