---
title: Ключи локализации
audience: developer
status: draft
source: [src/main/resources/assets/outbreak/lang/ru_ru.json, src/main/resources/assets/outbreak/lang/en_us.json]
updated: 2026-12-05
commit: 6ee6dcd
---

# Ключи локализации

Собрано из `assets/outbreak/lang/ru_ru.json` и `en_us.json` (42 ключа каждый). `%s` — подстановки значений.

## Таблица

| Ключ | Русский | Английский |
|---|---|---|
| `itemGroup.outbreak` | Example Mod Tab | Example Mod Tab |
| `block.outbreak.example_block` | Example Block | Example Block |
| `block.outbreak.supply_crate` | Ящик с припасами | Supply Crate |
| `item.outbreak.example_item` | Example Item | Example Item |
| `hud.outbreak.wave` | Волна %s · Сутки %s · до следующей: %s суток | Wave %s · Day %s · next in %s days |
| `hud.outbreak.wave_madness` | Безумие · Сутки %s · до следующей: %s суток | Madness · Day %s · next in %s days |
| `hud.outbreak.cap` | Лимит зомби: %s | Zombie limit: %s |
| `hud.outbreak.infection_stage` | Стадия заражения: %s | Infection stage: %s |
| `entity.outbreak.infected_zombie` | Заражённый зомби | Infected Zombie |
| `item.outbreak.infected_meat` | Заражённое мясо | Infected Meat |
| `item.outbreak.bandage` | Бинт | Bandage |
| `item.outbreak.bandage.desc` | Снимает один лёгкий дебафф и Иссушение | Removes one light debuff and Wither |
| `item.outbreak.pills` | Таблетки | Pills |
| `item.outbreak.pills.desc` | Снимают Тошноту, Голод и Слепоту | Removes Nausea, Hunger and Blindness |
| `item.outbreak.medkit` | Аптечка | Medkit |
| `item.outbreak.medkit.desc` | Снимает все дебаффы, немного лечит | Removes all debuffs and heals a bit |
| `item.outbreak.empty_syringe` | Пустой шприц | Empty Syringe |
| `item.outbreak.empty_syringe.desc` | Заготовка для шприца с антидотом | Crafting part for the antidote syringe |
| `item.outbreak.antidote_syringe` | Шприц с антидотом | Antidote Syringe |
| `item.outbreak.antidote_syringe.desc` | Лечит заражение с шансом по стадии. Можно применить к другому игроку | Cures infection with a stage-based chance. Can be used on another player |
| `item.outbreak.boss_serum` | Редкая сыворотка | Rare Serum |
| `item.outbreak.boss_serum.desc` | Трофей боссов. Гарантированно лечит любую стадию заражения | Boss trophy. Guaranteed cure from any infection stage |
| `item.outbreak.antiseptic` | Антисептик | Antiseptic |
| `item.outbreak.antiseptic.desc` | Очищает заражённое мясо (4 применения) | Cleans infected meat (4 uses) |
| `outbreak.wave_start` | ВОЛНА %s | WAVE %s |
| `outbreak.wave_start.madness` | БЕЗУМИЕ | MADNESS |
| `outbreak.wave_start.subtitle` | Эпидемия усиливается… | The outbreak intensifies… |
| `outbreak.configuration.title` | Outbreak Configs | Outbreak Configs |
| `outbreak.configuration.section.outbreak.common.toml` | Outbreak Configs | Outbreak Configs |
| `outbreak.configuration.section.outbreak.common.toml.title` | Outbreak Configs | Outbreak Configs |
| `outbreak.configuration.items` | Item List | Item List |
| `outbreak.configuration.logDirtBlock` | Log Dirt Block | Log Dirt Block |
| `outbreak.configuration.magicNumberIntroduction` | Magic Number Text | Magic Number Text |
| `outbreak.configuration.magicNumber` | Magic Number | Magic Number |
| `event.outbreak.blood_moon.title` | §4КРОВАВАЯ ЛУНА | §4BLOOD MOON |
| `event.outbreak.blood_moon.subtitle` | §cЗомби этой ночи сильнее и их больше | §cTonight's zombies are stronger and more numerous |
| `event.outbreak.blue_moon.title` | §9ГОЛУБАЯ ЛУНА | §9BLUE MOON |
| `event.outbreak.blue_moon.subtitle` | §bЗомби спокойны... пока их не спровоцировать | §bZombies are calm... until provoked |
| `event.outbreak.horde.title` | §4ОРДА | §4HORDE |
| `event.outbreak.horde.subtitle` | §cЗомби идут со всех сторон — всего %s | §cZombies are closing in from all sides — %s total |
| `event.outbreak.village_raid.title` | §4РЕЙД НА ДЕРЕВНЮ | §4VILLAGE RAID |
| `event.outbreak.village_raid.subtitle` | §cЗомби атакуют деревню! Защити жителей или заражение неизбежно | §cZombies are attacking the village! Protect the villagers or infection is certain |

Ключи `block.outbreak.example_block`, `item.outbreak.example_item`, `itemGroup.outbreak`, `outbreak.configuration.*` — остатки шаблона NeoForge MDK, не относятся к геймплею.

## См. также

- [05-developer/extending/how-to-add-sound-and-lang.md](../05-developer/extending/how-to-add-sound-and-lang.md) — как добавить ключ
- [06-reference/data-files-reference.md](data-files-reference.md) — файлы ресурсов
