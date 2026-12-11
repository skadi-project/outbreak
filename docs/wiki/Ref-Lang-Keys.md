---
title: Ключи локализации
audience: developer
status: draft
source: [src/main/resources/assets/outbreak/lang/ru_ru.json, src/main/resources/assets/outbreak/lang/en_us.json]
updated: 2026-12-11
commit: 7c8855a
---

# Ключи локализации

Собрано из `assets/outbreak/lang/ru_ru.json` и `en_us.json` (74 ключа каждый; 19 из них — названия видов в шаблоне `<вид>` ниже). `%s` — подстановки значений.

## Таблица

| Ключ | Русский | Английский |
|---|---|---|
| `itemGroup.outbreak` | Outbreak | Outbreak |
| `block.outbreak.supply_crate` | Ящик с припасами | Supply Crate |
| `hud.outbreak.wave` | Волна %s · Сутки %s · до следующей: %s суток | Wave %s · Day %s · next in %s days |
| `hud.outbreak.wave_madness` | Безумие · Сутки %s · до следующей: %s суток | Madness · Day %s · next in %s days |
| `hud.outbreak.cap` | Лимит зомби: %s | Zombie limit: %s |
| `hud.outbreak.infection_stage` | Стадия заражения: %s | Infection stage: %s |
| `entity.outbreak.infected_zombie` | Заражённый зомби | Infected Zombie |
| `entity.outbreak.infected_zombie.<вид>` | Названия 14 видов и 5 боссов: Бегун, Громила, Копатель, Плевун, Крикун, Прораб, Верхолаз, Следопыт, Подрывник, Фантом, Броненосец, Токсичный, Мутант, Королева; Колосс, Палач, Матка улья, Некромант, Нулевой пациент | Runner, Brute, Digger, Spitter, Screamer, Foreman, Climber, Tracker, Bomber, Phantom, Armadillo, Toxic, Mutant, Queen; Colossus, Executioner, Hive Queen, Necromancer, Patient Zero |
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
| `item.outbreak.infected_zombie_egg` | Яйцо призыва: %s | Spawn Egg: %s |
| `item.outbreak.infected_zombie_egg.carrier` | Яйцо призыва: Заражённый %s | Spawn Egg: Infected %s |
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

Заметки 1.2:

- `itemGroup.outbreak` — название вкладки Креатива «Outbreak» (шаблонный ключ MDK с этим же именем был заменён в S22.1); шаблонные `block.outbreak.example_block` и `item.outbreak.example_item` удалены вместе с предметами (решение 24).
- Ключи `entity.outbreak.infected_zombie.<вид>` (19 шт.) введены в 1.2 для названий яиц призыва (решение 20); в `en_us`/`ru_ru` нет ключей для двойника игрока и носителя-жителя — их имена в UI яиц не используются. В 1.3.1 новых ключей не добавлялось: сообщения команд `/outbreak immunity` и логи пишутся строками в коде, не переводами.
- Шаблоны яиц: обычный — `item.outbreak.infected_zombie_egg` (подставляется вид), носитель — `.carrier` (подставляется ванильное имя оригинала из `entity.minecraft.<originId>`; без перевода — читаемое имя из идентификатора через `Component.translatableWithFallback`).

## Ключи 1.2.1

| Ключ | ru_ru | en_us |
|---|---|---|
| `death.attack.outbreak.infection` | `%1$s умер от заражения` | `%1$s died of infection` |
| `death.attack.outbreak.infection.player` | `%1$s погиб от заражения, которое распространил %2$s` | `%1$s was killed by infection spread by %2$s` |
| `item.outbreak.infected_zombie_egg.carrier` | `Яйцо призыва: Заражённый %s` | `Spawn Egg: Infected %s` |
| `item.outbreak.infected_zombie_egg.carrier_f` | `Яйцо призыва: Заражённая %s` | `Spawn Egg: Infected %s` |

Ключ `carrier_f` выбирается для носителей женского рода: корова, овца, курица, свинья, лошадь (`CarrierGrammar`).

## Ключи 1.4 (части тела)

| Ключ | ru_ru | en_us |
|---|---|---|
| `item.outbreak.splint` | Шина | Splint |
| `item.outbreak.splint.desc` | Фиксирует сломанную руку или ногу | Fixes a broken arm or leg |
| `outbreak.limb.head_warning` | Голова тяжело ранена — следующий удар в голову может стать смертельным! | Your head is badly injured — the next hit to the head can be fatal! |
| `outbreak.limb.splint_not_needed` | Нет сломанных руки или ноги — шина не нужна | No broken arm or leg — the splint is not needed |
| `outbreak.limb.head_trauma.title` | ЧЕРЕПНО-МОЗГОВАЯ ТРАВМА | FATAL HEAD TRAUMA |
| `outbreak.limb.head_trauma.subtitle` | `%1$s получил смертельный удар в голову` | `%1$s suffered a lethal blow to the head` |
| `death.attack.outbreak.head_trauma` | `%1$s погиб от черепно-мозговой травмы` | `%1$s died of a fatal head trauma` |
| `death.attack.outbreak.head_trauma.player` | `%1$s получил смертельную черепно-мозговую травму по вине %2$s` | `%1$s suffered a lethal head trauma because of %2$s` |
| `death.attack.outbreak.bleeding` | `%1$s истёк кровью` | `%1$s bled out` |
| `death.attack.outbreak.bleeding.player` | `%1$s истёк кровью по вине %2$s` | `%1$s was bled out by %2$s` |

Заметки: вывод команд `/outbreak limbs` пишется строками в коде (как у `immunity`), не переводами. Титр при смерти от головы виден и в одиночной игре, и на сервере (`connection.send`).

## См. также

- [Звук и перевод](Dev-HowTo-Sound-And-Lang) — как добавить ключ
- [Файлы данных](Ref-Data-Files) — файлы ресурсов
