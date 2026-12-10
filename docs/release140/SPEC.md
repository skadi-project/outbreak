# SPEC.md: спецификация изменений релиза 1.4.0

Создано на S43.3. Требования: `PLAN.md` 1.4.0 разделы 2–5; факты: `docs/release140/FACTS.md`; значения по умолчанию: таблица 0.3 `AGENT_PLAN.md`. Допущения из `PLAN.md` 10.2 помечены номером (д1…д15), подтверждения человека — номером пункта 10.1 (п1…п13).

---

## 1. Части тела (S44)

### 1.1. Перечисление и данные (`Limb`, `LimbData`)

`Limb` — enum: `HEAD, TORSO, ARM_LEFT, ARM_RIGHT, LEG_LEFT, LEG_RIGHT`. Метод: `id()` → `"outbreak:limb_" + name().toLowerCase()` (ID атрибут-модификаторов), `maxHp()` → соответствующий ключ конфига.

`LimbData` — класс на игроке, `AttachmentType.serializable(LimbData::new)` с ID `outbreak:limb_data` (по образцу `INFECTION_DATA`, FACTS 1). Реализует `INBTSerializable<CompoundTag>`:

- поле `int[] hp` длины 6 (порядок = `Limb.values()`); `-1` в слоте при десериализации = «использовать максимум» (старые миры);
- поле `boolean bleeding` (кровотечение торса);
- поле `boolean headWarned` (флаг «предупреждение о голове уже отправлено», для однократности п13);
- методы: `hp(Limb)`, `maxHp(Limb)` (из конфига), `damage(Limb, float)` (кап на 0; возврат: сломана ли теперь), `heal(Limb, float)` (кап на максимум), `isInjured(Limb)` (< `injuredThreshold` доли), `isCriticallyInjured(Limb)` (< 25 %), `isBroken(Limb)` (0), `setBroken(Limb)`, `stopBleeding()`, `isBleeding()`, `clearAll()` (сброс: hp = max, bleeding = false, headWarned = false), `hasAnyDamage()` (для тик-фильтра), `serializeNBT/deserializeNBT` (ключи `"Hp"`, `"Bleeding"`, `"HeadWarned"`; пустой/отсутствующий тег = здоров).

Отсутствие вложения = здоров (д по PLAN 2.5): `LimbData.get(player)` → `player.getData(LIMB_DATA)` (значение по умолчанию — полное hp при ленивой инициализации в конструкторе из конфига).

`clearAll()` вызывается при смерти (п7), `limbs clear` (S44.4) и `limb.enabled=false` (снятие эффектов — S45.1).

### 1.2. Таблица частей

| Часть | maxHp (конфиг) | Сломана = смерть? |
| --- | --- | --- |
| HEAD | `limb.maxHpHead` (60, п11) | да, при `limb.headBreakFatal` (п3) |
| TORSO | `limb.maxHpTorso` (60) | нет — кровотечение |
| ARM_LEFT / ARM_RIGHT | `limb.maxHpArm` (30) | нет |
| LEG_LEFT / LEG_RIGHT | `limb.maxHpLeg` (30) | нет |

### 1.3. Распределение урона (`LimbDamageHandler`, S44.2)

Событие: `LivingDamageEvent.Post` (FACTS 2). Гейты: `entity instanceof ServerPlayer`, `limb.enabled`, `PlayerProtection.canModHurt(player)` (Творческий/Наблюдатель, FACTS 2), `event.getNewDamage() > 0`.

Классификация источника по `event.getSource()`:

| Класс | Признак | Правило выбора |
| --- | --- | --- |
| Направленный | `getEntity() != null` (моб, игрок; у снаряда — владелец) | по направлению, ниже |
| Рассеянный | `getEntity() == null && getDirectEntity() == null` и не fall (огонь, лава, утопление, магия, взрыв, кактус, молния, заморозка) | рассеянные веса |
| Падение | `source.is(fall)` | ноги, ниже |
| Игнорируются | голод (`starve`), `/kill` (`generic_kill`), магический само-урон без источника | д13 |

**Направление** (для направленных): вектор `attacker.position() − player.position()`, горизонтальный угол относительно взгляда игрока (`player.getYRot()`):

- фронт: |угол| ≤ 60° → веса: торс 40, руки 15+15, голова 15, ноги 7+8;
- тыл: |угол| > 120° → торс 50, ноги 25+25;
- левый бок: 60° < угол ≤ 120° со стороны лева → ближняя (левая) рука 40, торс 30, голова 15, левая нога 15;
- правый бок: зеркально (правая рука 40, торс 30, голова 15, правая нога 15).

Выбор: `random` игрока, накопление весов. Для крипероподобных/паукообразных `InfectedZombie` (вид из `ZombieVariants`, archetype «special»/паукообразный — список уточняется в коде по `InfectedZombie.getVariantId()`) веса ног ×2, рук ×0.5 (д5, PLAN 2.2).

**Рассеянные веса**: торс 45, руки 14+14, ноги 12+12, голова 3 (д5).

**Падение** (S44.3): фильтр `source.is(fall)`:
- урон < `limb.fallMinDamage` (3.0) — части не повреждаются вовсе;
- `fallMinDamage` ≤ урон < `fallMinDamage * 2` — одна случайная нога получает весь урон;
- урон ≥ `fallMinDamage * 2` — обе ноги поровну (полу-урон каждая).

**Передача**: `LimbData.damage(часть, урон * limb.transferFactor)`. Перелив (д6): если часть уже была сломана и получила повторный урон — урон уходит в TORSO (кроме HEAD: обнуление головы обрабатывается смертью, п3, перелива нет). Обнуление головы при `headBreakFatal=true` → мгновенная смерть (раздел 1.4). Лог в DEBUG по образцу `PlayerDebuffHandler`.

### 1.4. Смерть от сломанной головы (S44.3, п3/п12/п13)

- Условие: `hp(HEAD) == 0` после передачи урона, `limb.headBreakFatal == true`.
- Действие: `player.hurt(headTraumaSource, Float.MAX_VALUE)`; источник `outbreak:head_trauma` по образцу `INFECTION_DAMAGE` (FACTS 4): `ResourceKey<DamageType> HEAD_TRAUMA`, JSON `data/outbreak/damage_type/head_trauma.json` (`"scaling"`, `"effects"`, `"message_id"`), ключи `death.attack.outbreak.head_trauma` (+ `.player`) в en/ru.
- Сразу перед смертью (или в тот же тик) — титр: `player.connection.send(ClientboundSetTitlesAnimationPacket(10, 70, 20))` + `ClientboundSetTitleTextPacket(Component.translatable("outbreak.limb.head_trauma.title"))` + подзаголовок `...subtitle` (по образцу `WaveStartAnnouncer`, FACTS 4). Текст: title «Черепно-мозговая травма», subtitle «Смертельный удар в голову». В радиусе 64 — `level.players()` с фильтром дистанции (д27).
- Двойник не создаётся: причина смерти не `outbreak:infection`, `PlayerInfectionHandler.onLivingDeath` идёт в ветку «смерть не от заражения» → сброс (FACTS 1).
- `headBreakFatal=false`: голова 0 = сломанная часть (дебаффы 2.1) без смерти; титр не показывается.
- **Предупреждение (п13):** после обработки урона, если `isCriticallyInjured(HEAD)` и `!headWarned` и `headBreakFatal` → `player.sendSystemMessage(Component.translatable("outbreak.limb.head_warning"))` («Голова тяжело ранена — следующий удар может стать смертельным»), `headWarned = true`. Сброс флага: голова восстановилась ≥ 25 % (в `heal`/`clearAll`/регенерации — при `hp(HEAD) > maxHp*0.25` флаг снимается).

### 1.5. Сброс при смерти

`PlayerInfectionHandler.onLivingDeath` расширяется (факт FACTS 1): при `limb.resetOnDeath` и любом игроке — `LimbData.clearAll()` (в обе ветки: смерть от заражения и не от; смерть от головы происходит в `LimbDamageHandler` → `hurt` → `onLivingDeath` уже сбросит). Отправка пакета «все здоровы» — S47.1.

## 2. Дебаффы и ограничения (S45)

### 2.1. Таблица эффектов

| Часть | Ранена (< 50 %) | Сломана (0) |
| --- | --- | --- |
| Нога (каждая) | модификатор `MOVEMENT_SPEED` −15 % | −45 % + запрет спринта + запрет прыжка (модификатор `JUMP_STRENGTH` −1.0) |
| Рука (каждая) | Слабость I | Слабость II + Усталость I |
| Голова | эпизоды Тошноты `limb.headNauseaSeconds` (10 с) раз в 30 с | Тошнота постоянно + вспышки Слепоты `limb.blindFlashSeconds` (3 с) раз в 10 с |
| Торс | Усталость I | кровотечение (2.2) |

Пороги: «ранена» = `hp < maxHp * limb.injuredThreshold` (0.5); «критически» < 25 % (только HUD и предупреждение головы); «сломана» = 0. Состояния вычисляются из hp, не хранятся.

### 2.2. Кровотечение

- Включается при `isBroken(TORSO)` (вычисляется, флаг `bleeding` в данных выставляется тик-обработчиком для учёта таймера), останавливается бинтом (S46.3) и аптечкой, `clearAll`.
- Тик: раз в `limb.bleedIntervalSeconds` (30 с) урон `limb.bleedDamage` (1.0) через `player.hurt(INFECTION_DAMAGE…` — **нет**: через собственный источник `outbreak:bleeding` (JSON по образцу; `death.attack.outbreak.bleeding`), чтобы не путать с заражением. Защита `PlayerProtection.canModHurt` (HealthHazard-паттерн, FACTS 2).
- Ванильный `INFINITE_DURATION` для Тошноты сломанной головы; вспышки Слепоты — `MobEffectInstance(BLINDNESS, seconds*20, 0)`.

### 2.3. Тик-обработчик (`LimbEffectHandler`, S45.1)

`EntityTickEvent.Post` по игрокам (`instanceof ServerPlayer`), интервал `limb.tickInterval` (10 тиков; счётчик в статике по игроку или в `LimbData` поле `tickPhase` — не персистентно, вычисляется от `level.getGameTime() % interval == 0`). Фильтр: `LimbData.hasAnyDamage()` или `isBleeding` — иначе выход без работы.

Действия за пересчёт:
1. Ноги: снять/выставить модификаторы `outbreak:limb_leg_left`/`..._leg_right` на `MOVEMENT_SPEED` (−15 %/−45 %; обе ноги — модификаторы суммируются, но суммарно кап −60 %: второй модификатор −45 % применяется к остатку — фактически −53 %; допустимо, д8) и `JUMP_STRENGTH` (−1.0 при сломанной любой ноге, ID `outbreak:limb_jump`).
2. Спринт: при сломанной ноге `player.setSprinting(false)`.
3. Руки: Слабость I/II (`MobEffectInstance(WEAKNESS, interval*20 + 40, 0/1)`, обновление), сломанная — + Усталость I.
4. Голова: таймер эпизодов (в тиках мира по игроку: `gameTime % 600 == phase` → эпизод); сломанная — Тошнота постоянная + `gameTime % 200 == phase` → Слепота.
5. Торс: Усталость I при ранении; кровотечение: `gameTime % (bleedInterval*20)` → урон.
6. Естественная регенерация (S46.4): раненые не сломанные части + `limb.naturalRegenPerMinute / 60.0 * interval` hp за пересчёт при `player.getHealth() >= max` и `foodLevel >= 18`; сломанные — нет; голова: при восстановлении ≥ 25 % снять `headWarned`.
7. Смерть от головы уже обработана в `LimbDamageHandler` мгновенно (1.4).

Модификаторы — `addTransientModifier` (FACTS 3), ID `outbreak:limb_<part>`; при `clearAll`/смерти/`limb.enabled=false` — `removeModifier(id)` для всех шести + `outbreak:limb_jump` (обязательное снятие — правило 14 AGENT_PLAN). Эффекты (Слабость/Усталость/Тошнота/Слепота) при снятии состояния не форс-снимаются (истекут по таймеру ≤ 2 пересчёта), кроме случая `clearAll`/смерти — там ваниль сбрасывает сама.

### 2.4. Изоляция слоёв (правило 13)

Ни один эффект частей не пишется в `InfectionData.addDebuff`; `MAX_DEBUFFS` не задействуется; `/outbreak cure` не трогает части (проверяется тестом S45.5).

## 3. Лечение (S46)

### 3.1. Шина `outbreak:splint` (S46.1, S46.2)

- Класс `SplintItem extends MedicalItem` (UseKind SPLINT: `UseAnim.EAT`, длительность `limb.splintUseSeconds`, эффект — `LimbsMedicalEffects::applySplint`).
- `applySplint(LivingEntity)`: ищет сломанные `ARM_*`/`LEG_*`; если есть — первую по порядку `Limb.values()` восстанавливает до `limb.splintRestore` (0.5) от maxHp, возвращает `Result` с признаком «применено»; нет сломанных руки/ноги — предмет не расходуется (PASS/Result false). Голова/торс не лечатся (д10).
- Рецепт `data/outbreak/recipe/splint.json`: 2 палки по вертикали в середине + кожа слева и справа от центра? — конкретная сетка: палка/кожа/палка в среднем ряду × 2? **Сетка** (шахматный порядок как у `leather_from_rotten_flesh` — бесформенный): shaped 1×3: кожа, палка, кожа → 1 шина (допущение реализации; ингредиенты дёшевы, шина не дефицит). Ачивка `advancement/recipes/misc/splint.json`.
- Текстура `assets/outbreak/textures/item/splint.png` 16×16: две вертикальные палки (коричневые) с белыми обмотками — отличима от бинта (п8).
- Лут: `medical_loot` вес 12 (между антисептиком 20 и шприцем 10).
- Креатив: группа «Лечение» `CreativeTabContent`.
- Локализация: `item.outbreak.splint` / `.desc` («Фиксирует сломанную руку или ногу»).

### 3.2. Бинт (S46.3, п6)

`MedicalItemEffects.applyBandage` расширяется: после существующей логики, если `LimbData.isBleeding()` → `stopBleeding()`, `Result` получает флаг `bleedingStopped`. Существующие поля/поведение record `Result` расширяются, старые вызовы — компилируются с дефолтами.

### 3.3. Аптечка (S46.3, п6)

`MedicalItemEffects.applyMedkit` расширяется: каждая часть `heal(часть, maxHp * limb.medkitHeal)` (включая сломанные и голову), `stopBleeding()`, сброс `headWarned` при восстановлении головы ≥ 25 %.

### 3.4. Естественное восстановление (S46.4, п10)

Реализовано в тик-обработчике (2.3, п.6).

## 4. Индикаторы (S47)

### 4.1. Пакет `LimbSyncPacket`

- Record: `int[] hp` (6, порядок `Limb.values()`), `boolean bleeding`, `int[] maxHp` (для HUD-долей; maxHp из конфига могут отличаться после смены конфига) — ручной `StreamCodec` через `FriendlyByteBuf` (composite ограничен 6 аргументами, FACTS 7): `writeVarIntArray`/`readVarIntArray` + boolean.
- Отправка: при изменении любого hp/bleeding по сравнению с последним отправленным (кэш в `LimbData` поле `syncedHp`/`syncedBleeding`, не персистентно — хранится в отдельном static `WeakHashMap<UUID, snapshot>` в `LimbSyncPacket` для чистоты данных); при входе игрока (`onPlayerLoggedIn`, FACTS 1); при смерти/`clear` — пакет «все здоровы».
- Объединение: не более одного пакета на игрока за тик (флаг «dirty», отправка в `ServerTickEvent.Post`).
- Обработчик: `LimbHUDState.accept(hp, maxHp, bleeding)` (клиентская статика, по образцу `InfectionSymptomsHandler.clientStage`).
- Регистрация: `PayloadRegistrar("1").playToClient` по образцу `InfectionSyncPacket` (FACTS 7).

### 4.2. HUD (`LimbHUD`, S47.2)

- `RenderGuiEvent.Post` (по образцу `WaveHUD`, FACTS 7): проверки level/player/hideGui/F3; рисование только при `ClientConfig.limbHudEnabled`.
- Силуэт: сетка 3×4 «пикселя» × масштаб: голова (верх центр), торс (центр), руки слева/справа от торса, ноги внизу. Цвета: ≥ 50 % зелёный (ARGB 0xFF3FBF3F), < 50 % жёлтый (0xFFFFD139), < 25 % красный (0xFFE04747), 0 серый (0xFF7A7A7A); кровотечение — мигание торса красным/тёмно-красным по `gameTime % 20 < 10`.
- Позиция: X/Y из `ClientConfig.limbHudX/limbHudY` (смещение от точки привязки — нижний левый угол над хотбаром, как WaveHUD по умолчанию), масштаб `limbHudScale`.
- Вспышка при уроне: клиентский счётчик `lastDamageTick` при приёме пакета с уменьшением hp — рамка поля белая на 10 тиков.
- Никаких текстур — `guiGraphics.fill(...)`.

### 4.3. Клиентский конфиг (S47.3)

`ClientConfig`: `limbHudEnabled` (bool, true), `limbHudX` (int, 8), `limbHudY` (int, 60), `limbHudScale` (double, 1.0) — по образцу `HUD_*` (FACTS 7).

## 5. Команды (S44.4)

- `/outbreak limbs <цели>` — таблица: каждая часть «name hp/max (статус)» + кровотечение; пустой селектор — сообщение по образцу immunity (перехват `CommandSyntaxException`).
- `/outbreak limbs clear <цели>` — `clearAll()` + пакет; ответ «Части сброшены у N игр.»
- `/outbreak limbs hurt <часть> <hp> [цели]` — `LimbData.damage` напрямую (минуя события; смерть от головы срабатывает — вызывает ту же логику 1.4); аргумент `часть` — строка `head|torso|arm_left|arm_right|leg_left|leg_right` (SuggestionsProvider); права — общие `/outbreak` hasPermission(2) (д15).
- `/outbreak limbs heal <часть> <hp> [цели]` — симметричная для тестов (мелкое расширение, д15).

## 6. Тесты (S44.5, S45.5, S46.5, S47.4)

| Тест | Что проверяет |
| --- | --- |
| `LimbDataGameTest.persistence` | NBT-цикл: урон → serialize → новый игрок deserialize → значения совны; пустой тег = здоров |
| `LimbDamageGameTest.direction*` | фиксированное зерно: фронт → торс чаще; тыл → ноги; бок → соответствующая рука (статистика 200 бросков или прямой вызов выбора) |
| `LimbDamageGameTest.scatter*` | рассеянный: голова ≤ 5 из 100; торс доминирует |
| `LimbDamageGameTest.fall*` | малый урон — без частей; средний — одна нога; большой — обе |
| `LimbDamageGameTest.overflow` | сломанная нога + урон → торс теряет |
| `LimbDamageGameTest.headDeath` | hp(HEAD)=0 → player умер; `headBreakFatal=false` → жив, сломанная голова |
| `LimbDamageGameTest.headWarning` | < 25 % → флаг headWarned и однократность (второй урон — без второго сообщения; восстановление → сброс флага) |
| `LimbDamageGameTest.creative` | Творческий: урон не пишется |
| `LimbDamageGameTest.disabled` | `limb.enabled=false` → ничего |
| `LimbCommandGameTest` | `limbs`/`clear`/`hurt`/`heal` через реальный диспетчер, тексты |
| `LimbEffectGameTest.slowdown*` | сломанная нога → модификатор есть, hp восстановлено шиной → модификатора нет; обе ноги — сильнее |
| `LimbEffectGameTest.jump` | сломанная нога → jump power ~0 (атрибут −1.0) |
| `LimbEffectGameTest.sprint` | setSprinting(true) → тик → false |
| `LimbEffectGameTest.effects` | руки/голова/торс: эффекты по таблице 2.1; в `InfectionData.getDebuffs()` их НЕТ |
| `LimbEffectGameTest.bleeding` | сломанный торс → HP падает раз в интервал; бинт/аптечка останавливают; Творческий не теряет |
| `LimbMedicalGameTest.splint*` | шина чинит сломанную ногу до 50 %; без сломанных не тратится; голову/торс не лечит; прерывание уроном |
| `LimbMedicalGameTest.bandage/medkit` | бинт останавливает кровотечение; аптечка восстанавливает все части; старое поведение (дебаффы) сохранено |
| `LimbMedicalGameTest.regen` | раненая часть восстанавливается со временем при полном HP/сытости; сломанная — нет |
| `LimbSyncGameTest` | урон → пакет отправлен; без изменений → нет; clear → «все здоровы» |
| `LimbLootGameTest` | шина в `medical_loot`, рецепт собирается (`RecipeManager`) |

Тесты используют мутацию конфига по образцу `InfectedDropsGameTest` (setupTicks=30, последовательные батчи — заметка 1.0, FACTS 10).

## 7. Порядок слоёв и неизменяемое

- `PlayerDebuffHandler` (дебаффы волн) не вызывается из частей и наоборот; в одном ударе работают оба: сначала части (`LivingDamageEvent.Post` два подписчика — порядок не важен, эффекты не пересекаются).
- `MedicalInterruptHandler` не меняется (шина — `MedicalItem`, прерывание работает автоматически).
- `InfectionData`, `InfectionSymptomsHandler`, `WaveHUD`, волны, события, дроп, иммунитет — не меняются.
- Идентификаторы: новые только `outbreak:splint`, `outbreak:limb_data`, `outbreak:limb_*` (модификаторы), `outbreak:head_trauma`, `outbreak:bleeding` (типы урона), пакет `outbreak:limb_sync`.
