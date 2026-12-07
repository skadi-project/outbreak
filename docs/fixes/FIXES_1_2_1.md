# FIXES_1_2_1.md: причины пяти проблем 1.2.0

Документ этапа S26.2 (план: `PLAN.md` 1.2.1, разделы 1–5; порядок: `AGENT_PLAN.md` S26.2). Составлен по фактическому коду ветки `dev-1.2.1` (база — `main` после слияния `dev-1.2`, `mod_version=1.2.1-dev`). В списках мест нет формулировок «предположительно»: каждое место проверено по исходнику или по ресурсу.

Обозначения: **П1–П5** — проблемы из таблицы раздела 1 `PLAN.md`.

---

## 1. Проблема 1: игрок в Креативе и Наблюдателе умирает от заражения

### 1.1. Симптом

Игрок в режиме Творческий (или Наблюдатель), заражённый командой `/outbreak infect <игрок> 3` или укусом зомби, умирает по окончании третьей стадии так же, как от `/kill`: появляется экран смерти, вещи выпадают (или переносятся в зомби-двойника), сообщение в чате — про `generic_kill`.

Ожидание (`PLAN.md` 2, пункты 1–5): заражение показывает симптомы, но не убивает; `/kill` и пустота убивают по-прежнему.

### 1.2. Шаги воспроизведения на коде 1.2.0

1. Запустить `./gradlew runClient`, создать мир в Творческом режиме.
2. `/outbreak infect @s 3` — поставить третью стадию (таймер полной стадии).
3. Подождать `infection.stageSeconds` секунд (по умолчанию 300 с) либо уменьшить значение в конфиге до 5 с и выполнить `/outbreak reload`.

Результат 1.2.0: игрок умирает; в логе при `debug: true` — `[Outbreak] Infection stage 3 ended: player=... dies`.

Автоматическая проверка до исправления: сценария нет. После S27.3 ожидается GameTest «Творческий переживает третью стадию, Выживание умирает при тех же числах».

### 1.3. Корневая причина

Единственный механизм смертельного урона, обходящего неуязвимость:

| Место | Как наносится | Условие |
| --- | --- | --- |
| `PlayerInfectionHandler.onServerTickPost`, строка 188 | `player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE)` | кончилась третья стадия заражения (`advanceStage` вернул `true`) |

Почему это убивает Творческого и Наблюдателя (проверено по исходникам 1.21.1):

1. `net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL` входит в тег `minecraft:bypasses_invulnerability` (ресурс `data/minecraft/tags/damage_type/bypasses_invulnerability.json`: `minecraft:out_of_world`, `minecraft:generic_kill`).
2. `Entity.isInvulnerableTo` (`Entity.java:2681`) проверяет `this.invulnerable && !source.is(BYPASSES_INVULNERABILITY)`. У Творческого и Наблюдателя `abilities.invulnerable == true` (`GameType.CREATIVE` и `GameType.SPECTATOR` в `GameType.java:58–66`), но тег обхода снимает эту защиту.
3. `Player.hurt` (`Player.java:922`) отсекает урон только на `isInvulnerableTo` и `abilities.invulnerable && !BYPASSES_INVULNERABILITY`; оба гейта пройдены, урон `Float.MAX_VALUE` убивает.
4. Дополнительно: `GENERIC_KILL` входит в тег `bypasses_armor`, поэтому броня не спасает и в Выживании.

`PlayerInfectionHandler.onLivingDeath` (строка 229) различает причину по `DamageTypes.GENERIC_KILL`: именно по этому типу создаётся зомби-двойник. Значит замена типа урона обязана сохранить различение смерти «от заражения» и «от другой причины» — иначе двойник перестанет появляться либо начнёт появляться не там.

### 1.4. Прочие источники урона мода: проверено, неуязвимость не обходят

Полный перебор вызовов урона во всём `src/main` (поиск `hurt(`, `damageSources()`, `explode(`, `setHealth(`, `kill()`, `GENERIC_KILL`):

| Источник | Место | Тип урона | Обходит неуязвимость |
| --- | --- | --- | --- |
| Укус зомби (все виды и боссы) | `InfectedZombie.doHurtTarget` → ванильная атака моба | `mob_attack` | нет |
| Взрыв Подрывника | `VariantAbilities.onBomberDeath` (`level.explode`, `damageSources().explosion(zombie, zombie)`) | `explosion` | нет |
| Ядовитый снаряд Плевуна | `VariantAbilities.spit` (`ThrownPotion` с `Potions.POISON`) | `magic` (эффект) | нет |
| Облако Токсика | `VariantAbilities.onToxicDeath` (`AreaEffectCloud`, `MobEffects.POISON`) | `magic` (эффект) | нет |
| Дебаффы игрока, включая «кровотечение» (`MobEffects.WITHER`) | `PlayerDebuffHandler.applyDebuff` | `wither` (эффект) | нет |
| `setHealth(...)` | `BloodMoonHandler.scale`, `NightCrowdHandler.scaleStats`, `BossSpawnHandler`, `MobReplacementHandler`, `AntidoteHandler.cureZombieVillager`, `ModelGallery` | меняют здоровье **мобов/жителей**, не игрока | — |
| `target.hurtMarked = true` | `VariantAbilities.onZombieAttack` (отбрасывание Тяжеловеса) | не урон | — |

Вывод, меняющий ожидание `PLAN.md`: в коде 1.2.0 существует **ровно один** путь смертельного урона, обходящего неуязвимость, — `genericKill` из тикера заражения. Утверждение плана «для части эффектов боссов и событий тоже используется `genericKill`» на коде не подтверждается: боссы и события наносят обычный урон (атака моба, взрыв, эффекты), который Творческого и Наблюдателя не убивает. Работа S27 поэтому сводится к одному источнику, но центральная проверка «может ли мод повредить этого игрока» всё равно вводится как единая точка (требование `PLAN.md` 2, пункт 1) и применяется во всех перечисленных местах, чтобы при будущих правках поведение не потерялось.

### 1.5. Все затронутые места (для S27)

| Файл | Что менять |
| --- | --- |
| `PlayerInfectionHandler.java` | строка 188: заменить `genericKill` на собственный тип урона мода; строки 222–235: различение причины смерти (двойник) перевести с `GENERIC_KILL` на новый тип; добавить проверку режима игрока (Креатив/Наблюдатель — не убивать, состояние и симптомы сохранять) |
| новый класс (имя задаёт S27.2) | центральная проверка «может ли мод повредить игроку»: `isCreative() \|\| isSpectator()` |
| `PlayerDebuffHandler.java` | наложение дебаффов в Креативе: по `PLAN.md` 2.3 симптомы остаются; смертельные эффекты (`WITHER`) не должны добивать — проверка режима перед наложением «кровотечения» либо снятие эффекта при `getHealth() <= 1` (решение S27.2) |
| `VariantAbilities.java` | взрыв Подрывника и плевок — прогнать через центральную проверку (сегодня неуязвимость их и так отсекает; нужна защита от будущих правок) |
| `src/main/resources/data/outbreak/damage_type/*.json` | **новые** файлы типов урона `outbreak:infection`, `outbreak:boss`, `outbreak:event` |
| `src/main/resources/data/minecraft/tags/damage_type/bypasses_armor.json` | через `data/outbreak/tags/...` или `data/minecraft/tags/...` добавить новые типы в `bypasses_armor` (обход брони, как у `genericKill`) — **не** в `bypasses_invulnerability` |
| `src/main/resources/assets/outbreak/lang/en_us.json`, `ru_ru.json` | сообщения о смерти для новых типов урона |
| Тесты | новый GameTest-класс S27.3; существующий `EndBlockGameTest` (использует `genericKill` на зомби) не затрагивается |

Замечание по совместимости: собственные типы урона — новые файлы данных. Старые миры их не содержат, но типы урона читаются из данных мода при загрузке, поэтому миры 1.0–1.2.0 открываются без конвертации.

---

## 2. Проблема 2: событие из одного мира оказывается активным в другом

### 2.1. Симптом

Событие, запущенное `/outbreak event start fog` (или `blood_moon`, `blue_moon`, `horde`, `supply_drop`) в одном мире, после выхода в меню и входа в другой мир продолжает действовать: туман/оттенок неба/звук, активные события в `/outbreak event list`. Также событие, запущенное в Нижнем мире, действует в Верхнем.

### 2.2. Шаги воспроизведения на коде 1.2.0

1. `runClient`, мир A: `/outbreak event start fog`.
2. Выйти в главное меню, войти в мир B (другой сохранённый мир, в котором событий не запускали).
3. Открыть `/outbreak event list` и посмотреть на небо.

Результат 1.2.0: в мире B активные события — из мира A (визуально туман/луна, в списке перечислены события мира A), пока не выполнить `stop`.

Четвёртый шаг (измерение): в мире A `/outbreak event start fog`, затем войти в Нижний мир — туман в Нижнем не рисуется (гейт по измерению есть), а `/outbreak event list` в Нижнем показывает событие, запущенное в Верхнем.

### 2.3. Корневая причина — три независимых механизма

Состояние события `EventState` само по себе хранится правильно: это `SavedData` (`outbreak_event_state`), то есть файл в папке сохранения, и между разными сохранениями он не переносится. Утечка даёт окружение вокруг него.

**Механизм A. Клиентские статические поля не сбрасываются при выходе из мира.**

| Место | Поле |
| --- | --- |
| `EventClientState.java:10–13` | `bloodMoon`, `blueMoon`, `fog`, `received` — `public static`, никогда не сбрасываются |
| `EventClientHandler.java:34` | `lastBloodNight` — статический ключ ночи уже отыгранного сигнала |
| `EventClientHandler.java:111` | `resetClient()` существует, но **не вызывается ниоткуда** (проверено поиском по всему `src/main`) |

Клиент и встроенный сервер живут в одном процессе JVM: при выходе в меню и входе в другой мир статические поля клиента сохраняют значения прошлого мира. Пакет `EventSyncPacket` при входе отправляется (`Outbreak.onPlayerLoggedIn`), но до его прихода клиент рисует небо/туман прошлого мира, а `lastBloodNight` подавляет звук события в новом мире, если ключ ночи совпал. Это и есть «перенос события в другой мир» в том виде, как его видит человек.

**Механизм B. Серверные статические кэши «исполнено на таких-то сутках» переживают смену мира.** Сами события не переносятся, но их автоматические срабатывания теряются или повторяются в новом мире, потому что ключи суток/ночей у миров совпадают (оба начинаются с 0-х суток):

| Место | Поле | Следствие в новом мире |
| --- | --- | --- |
| `HordeHandler.java:42` | `executedDay` | Орда не выйдет в те же сутки, что и в прошлом мире |
| `BloodMoonHandler.java:36,39` | `lastCheckTick`, `announcedNight` | Анонс кровавой луны пропускается |
| `BlueMoonHandler.java:39,42` | `lastCheckTick`, `announcedDay` | Анонс голубой луны пропускается |
| `SupplyDropHandler.java:50` | `lastCheckGameTime` (и `PENDING_CROWD`, строка 46) | Толпа к ящику прошлого мира обрабатывается в новом |
| `BossSpawnHandler.java:54,57` | `lastCheckTick`, `BOSS_BARS` | Боссбары прошлого мира остаются у нового сервера |
| `NightCrowdHandler.java:36,39` | `lastCrowdNight`, `lastCheckTick` | Ночная толпа не выходит |
| `StorageIndex.java:39,43` | `INDEX`, `SCANNED` (ключ — только `ResourceKey<Level>`) | Индекс хранилищ другого мира: зомби идут к несуществующим сундукам |
| `RemoteVillageInfection.java:45,48` | `PENDING_CHUNKS`, `lastProcessGameTime` | Очередь чанков прошлого мира |
| `VariantAbilities.java:59` | `LAST_ACTION` (ключ — UUID зомби) | Безвредно, но растёт между мирами |
| `ZombieCapHandler.java:30,36,37` | `perPlayerCap`, `lastCountTick`, `cachedWorldCount` | `perPlayerCap` — значение из `/outbreak cap` прошлого мира |
| `WaveEventSubscriber.java:16` | `lastDay` | Сбрасывается в `onServerStopped` — **единственное** поле, которое уже сбрасывается |

Отдельно: `WaveEventState.java` — класс со статическими полями `lastWorld`, `lastDay`, `lastWave` и сеттерами, но на него **нет ни одной ссылки** в `src/main` (проверено поиском `WaveEventState.`). Это мёртвый код; в S28 его можно удалить отдельным коммитом `refactor:`, чтобы он не сбивал чтение.

**Механизм C. Состояние не разделено по измерению, а сообщения/синхронизация идут «по всем».**

| Место | Что происходит |
| --- | --- |
| `EventState.java:52–55` | `get(ServerLevel)` игнорирует аргумент и всегда берёт `overworld().getDataStorage()`; события Нижнего мира и Верхнего — один объект |
| `CommandHandler.java:194,218,241` | `/outbreak event start\|stop\|list` берут `EventState.get(player.serverLevel())`, но получают данные Верхнего мира: команда в Нижнем меняет Верхний мир |
| `EventSyncPacket.java:58–60` | `sendToAll` → `PacketDistributor.sendToAllPlayers`: пакет уходит игрокам всех измерений, хотя `EventClientHandler` рисует эффект только в Верхнем |
| `EventState.java:132,190` | сообщения о старте/конце события уходят только игрокам Верхнего мира (`overworld().players()`), хотя событие могло быть запущено из Нижнего |

### 2.4. Что проверено и что нет

- Перенос `SavedData` между сохранениями **невозможен**: `DimensionDataStorage` создаётся на измерение (`ServerLevel.getDataStorage`, `DimensionDataStorage.java:31–43`), папка `world/data` принадлежит конкретному сохранению. Значит механизм «данные мира утекли в другое сохранение» исключён, и чинить надо A, B, C.
- Механизм A на выделенном сервере не проявляется в той же форме (клиент отдельный процесс), но проявляется у любого клиента, вошедшего в другой мир без перезапуска игры: это и есть сценарий человека.
- Батчи GameTest идут в одном процессе и уже делят эти статические поля — это же свойство описано в «Известных проблемах» 1.0 («Батчи идут параллельно и делят глобальное состояние»).

### 2.5. Все затронутые места (для S28)

| Файл | Что менять |
| --- | --- |
| `EventClientState.java` | добавить `clear()`; вызывать при выходе из мира и при подключении |
| `EventClientHandler.java` | вызывать `resetClient()` из события выхода/подключения клиента; добавить клиентский слушатель `ClientPlayerNetworkEvent.LoggingOut` (или `LevelEvent.Unload` на клиенте) |
| `EventState.java` | `get` хранит состояние по измерению: ключ данных с измерением (например, `outbreak_event_state_<dimension>`), либо явный гейт «события только в Верхнем мире» — выбрать в S28.1 по `PLAN.md` 3.3 |
| `CommandHandler.java` | `event start/stop/list` — работать с измерением игрока осознанно (после решения S28.1), сообщения — игрокам этого измерения |
| `EventSyncPacket.java` | `sendToAll(ServerLevel)` — рассылать игрокам измерения, а не всем (`PacketDistributor.sendToPlayersInDimension` или выборка по `level.players()`) |
| `HordeHandler.java`, `BloodMoonHandler.java`, `BlueMoonHandler.java`, `SupplyDropHandler.java`, `BossSpawnHandler.java`, `NightCrowdHandler.java`, `StorageIndex.java`, `RemoteVillageInfection.java`, `ZombieCapHandler.java`, `VariantAbilities.java` | сброс статики на `ServerStoppedEvent` (и/или `ServerStartedEvent`): завести единый слушатель сброса, чтобы не дублировать подписки в каждом классе |
| Тесты | S28.3: состояние после «сброса сервера» пустое; измерение не влияет на другое; старые файлы читаются; активное событие в сохранении остаётся после перезагрузки того же мира |

Формат сохранения: `EventState.save` пишет `ListTag` строк `тип:дни` под ключом `active`. При смене имени файла данных нужно прочитать старое (`outbreak_event_state`) как состояние Верхнего мира — тогда миры 1.2.0 не теряют активное событие (`PLAN.md` 3.4).

---

## 3. Проблема 3: у редкой сыворотки нет перелива

### 3.1. Симптом

`outbreak:boss_serum` («Редкая сыворотка») выглядит как обычный предмет без блеска и в инвентаре неотличима от шприца антидота.

### 3.2. Шаги воспроизведения на коде 1.2.0

1. `runClient`, мир в Творческом режиме, вкладка «Outbreak».
2. Положить рядом `outbreak:boss_serum` и `outbreak:antidote_syringe`.

Результат 1.2.0: предметы выглядят одинаково — и по силуэту, и по цвету; перелива нет ни у одного.

### 3.3. Корневая причина

**Текстуры совпадают побайтно.** `src/main/resources/assets/outbreak/textures/item/boss_serum.png` и `antidote_syringe.png` — один и тот же файл: `md5 d173a463f8a82308a455b6f73316abcd` у обоих (сравнение выполнено `md5sum`), обе 16×16 RGBA (bit depth 8, color type 6). Модели разные, но ссылаются на эти два идентичных изображения:

| Файл | Содержимое |
| --- | --- |
| `assets/outbreak/models/item/boss_serum.json` | `parent: minecraft:item/generated`, `layer0: outbreak:item/boss_serum` |
| `assets/outbreak/models/item/antidote_syringe.json` | `parent: minecraft:item/generated`, `layer0: outbreak:item/antidote_syringe` |

**Перелива нет, потому что он не задан ни одним из двух способов 1.21.1.** Регистрация (`Outbreak.java:164–166`):

```java
public static final DeferredItem<Item> BOSS_SERUM = ITEMS.registerItem("boss_serum",
        props -> new MedicalItem(props, "item.outbreak.boss_serum.desc", MedicalItem.UseKind.SERUM),
        new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC).stacksTo(4));
```

- `MedicalItem` не переопределяет `isFoil` (проверено: в `MedicalItem.java` такого метода нет).
- Компонент `DataComponents.ENCHANTMENT_GLINT_OVERRIDE` не выставлен.

Как это устроено в 1.21.1 (по исходникам):

- `ItemStack.hasFoil()` (`ItemStack.java:925`): если компонент `ENCHANTMENT_GLINT_OVERRIDE` задан, берётся он, иначе `Item.isFoil(stack)`.
- `Item.isFoil` (`Item.java:348`) по умолчанию возвращает `stack.isEnchanted()` — у сыворотки зачарований нет, поэтому `false`.
- Эталон — зачарованное золотое яблоко: `Items.java:1148` — `new Item.Properties().rarity(Rarity.EPIC).food(...).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)`.

Значит перелив включается одной строкой в `Item.Properties` (компонент — свойство предмета, а не стека), и стеки из старых миров получают его автоматически: данные стека не меняются, как и требует `PLAN.md` 4.3.

### 3.4. Отдельно: редкость уже различается

`Rarity.EPIC` у сыворотки задан, поэтому имя в подсказке уже окрашено (светло-фиолетовый). Это не помогло человеку, потому что проблема в иконке, а не в тексте. `PLAN.md` 4.2 требует сохранить редкость — она сохраняется.

### 3.5. Все затронутые места (для S29)

| Файл | Что менять |
| --- | --- |
| `Outbreak.java:164–166` | добавить `.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)` в свойства `BOSS_SERUM` (вариант по умолчанию). Альтернатива — переопределить `isFoil` в `MedicalItem` для `UseKind.SERUM`; выбирает S29.1, критерий — перелив виден во всех слотах и у выпавшего предмета |
| `src/main/resources/assets/outbreak/textures/item/boss_serum.png` | **решение S29.2**: если после перелива человек всё ещё путает предметы, небольшая правка текстуры (16×16, оригинал) — например, другой цвет жидкости. Сейчас файл идентичен шприцу антидота, это надо исправить как минимум заменой на самостоятельную текстуру |
| `assets/outbreak/models/item/boss_serum.json` | не меняется |
| Лут и рецепты | не меняются: `BossSpawnHandler.dropTrophy` (строка 264) создаёт `new ItemStack(Outbreak.BOSS_SERUM.get())`, компонент приходит из свойств предмета |
| Тесты | S29.3: `new ItemStack(BOSS_SERUM).hasFoil() == true`, у остальных лекарств — `false`; редкость EPIC сохранена |

Важно для правки текстуры: правило 1.2 требует 16×16 и оригинальный рисунок; сравнивать с `empty_syringe.png` (`md5 ee333c78...`) — он отличается, значит образец другого шприца в наборе уже есть.

---

## 4. Итог S26.2

| Проблема | Причина установлена | Механизм | Мест в коде |
| :---: | :---: | --- | :---: |
| П1 | да | `genericKill` из тикера заражения обходит `bypasses_invulnerability`; других таких путей в моде нет | 1 источник урона + 6 мест для центральной проверки |
| П2 | да | (A) клиентские статики без сброса, (B) серверные статики «исполнено на сутках N» без сброса, (C) состояние событий не разделено по измерению | 10 классов статики + 4 места состояния/рассылки |
| П3 | да | перелива нет: ни `ENCHANTMENT_GLINT_OVERRIDE`, ни `isFoil`; текстуры сыворотки и шприца антидота — побайтно один файл | 2 файла |

Следующий шаг — S26.3 (`docs/fixes/FIX_SPEC.md`): решения по каждой проблеме на основе этого документа и `PLAN.md` 2–5, чек-листы ручных проверок и перечень тестов.
