---
title: Система частей тела
audience: developer
status: draft
source: [src/main/java/com/skadiproject/outbreak/Limb.java, src/main/java/com/skadiproject/outbreak/LimbData.java, src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java, src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java, src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java, src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java, src/main/java/com/skadiproject/outbreak/LimbHUD.java, src/main/java/com/skadiproject/outbreak/LimbHUDState.java, src/main/java/com/skadiproject/outbreak/PlayerInfectionHandler.java, src/main/java/com/skadiproject/outbreak/Outbreak.java, src/main/java/com/skadiproject/outbreak/CommandHandler.java]
updated: 2026-12-20
commit: 27d4674
---

# Система частей тела

Сквозное описание механики 1.4.0: attachment данных → обработчик урона → тик-пересчёт эффектов → пакет → HUD. Всё, кроме HUD и `LimbHUDState`, работает на сервере.

## Компоненты

| Класс | Слой | Роль |
|---|---|---|
| `Limb` | общий | enum шести частей; `serialName()` для команд/NBT, `id()` — ID атрибут-модификаторов `outbreak:limb_<part>`, `maxHp()` из конфига |
| `LimbData` | данные | прочности в attachment `outbreak:limb_data` (`INBTSerializable<CompoundTag>`) |
| `LimbDamageHandler` | сервер | распределение урона (`LivingDamageEvent.Post`), смерть от головы |
| `LimbEffectHandler` | сервер | тик-пересчёт дебаффов и атрибут-модификаторов (`EntityTickEvent.Post`), кровотечение, регенерация |
| `LimbsMedicalEffects` | сервер | эффекты лечения: шина, бинт, аптечка |
| `LimbSyncPacket` | сеть | сервер → клиент, только при изменении |
| `LimbHUDState` / `LimbHUD` | клиент | копия данных и силуэт на `RenderGuiEvent.Post` |

## Данные

`Outbreak.LIMB_DATA` — `AttachmentType.serializable(LimbData::new)` (по образцу `INFECTION_DATA`), без `copyOnDeath`:

- `int[] hp` длины 6 в порядке `Limb.values()` (порядок канонический — он же в пакете);
- `boolean bleeding` — кровотечение сломанного торса; включается в `damage()` в момент перелома торса, тик-обработчик его **не переустанавливает** (иначе бинт затирался бы через полсекунды);
- `boolean headWarned` — однократность предупреждения о голове;
- `double[] regenCarry` — дробный остаток регенерации, не сериализуется.

NBT (`serializeNBT`/`deserializeNBT` в `LimbData`): массивы `Hp` и `MaxHp` (последний добавлен в 1.4.1), флаги `Bleeding` и `HeadWarned`. `-1` означает здоровую часть, `0` — перелом. Положительная прочность ниже сохранённого максимума пересчитывается как `max(1, floor(hp × новый максимум / сохранённый максимум))`; значение не ниже сохранённого максимума означает здоровую часть. Флаг кровотечения сохраняется, если торс остаётся сломанным.

Для записи 1.4.0 без `MaxHp` проверка идёт по каждой части отдельно: если текущий максимум равен новому дефолту (20/20/10/10), прежним считается старый дефолт (60/60/30/30); иначе прежним считается текущий максимум. Порядок перехода — в [руководстве по частям тела](About-Limbs). Если вложения ещё нет, все части здоровы.

## Обработка урона (`LimbDamageHandler`)

Точка — `LivingDamageEvent.Post` (после расчёта урона). Гейты: `entity instanceof ServerPlayer`, `limb.enabled`, `PlayerProtection.canModHurt` (Творческий/Наблюдатель), `event.getNewDamage() > 0`, не `isIgnored` (голод `starve`, `/kill` `generic_kill` и собственные типы мода `head_trauma`/`bleeding` — защита от рекурсии).

```java
// src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java
float transferred = damage * Config.LIMB_TRANSFER_FACTOR.get().floatValue();
if (source.is(DamageTypes.FALL)) {
    applyFallDamage(data, damage, transferred, random);   // < 3 HP — мимо; >= 6 — обе ноги
} else if (source.getEntity() != null || source.getDirectEntity() != null) {
    weights = directionalWeights(player, attacker, source); // по углу: FRONT/BACK/LEFT/RIGHT
} else {
    weights = SCATTERED;                                    // стихии «по площади»
}
applyToLimb(data, pick(weights, random), transferred);
```

Направление — горизонтальный угол от взгляда игрока к атакующему (`horizontalAngleTo`): |угол| ≤ 60° — фронт (торс 40, руки 15+15, голова 15, ноги 7+8); > 120° — тыл (торс 50, ноги 25+25); сбоку — ближняя рука 40, торс 30, голова 15, ближняя нога 15. Крипероподобные и паукообразные `InfectedZombie` (origin `CREEPER`/`SPIDER`/`CAVE_SPIDER`) удваивают веса ног и вдвое режут руки. Выбор — накопление весов по `random` игрока (`pick`).

Перелив (`applyToLimb`): если часть уже сломана и урон в неё не вошёл — остаток в `TORSO` (кроме головы). Урон пишет `LimbData.damage()` с капом на 0; она же включает `bleeding` при переломе торса.

`afterDamage(player, data)` (вызывается и командой `limbs hurt`): при `hp(HEAD) == 0` и `limb.headBreakFatal` — титр «Черепно-мозговая травма» умершему и всем в радиусе 64 (`ClientboundSetTitles*`-пакеты по образцу `WaveStartAnnouncer`) и `player.hurt` собственным типом `outbreak:head_trauma` (`ResourceKey` + `data/outbreak/damage_type/head_trauma.json`) с `Float.MAX_VALUE`. Двойник не создаётся: причина смерти — не `outbreak:infection`, `PlayerInfectionHandler.onLivingDeath` идёт в ветку «не от заражения». При `isCriticallyInjured(HEAD)` и `!headWarned` — однократное сообщение `outbreak.limb.head_warning` и низкий нотный блок.

## Тик-пересчёт (`LimbEffectHandler`)

`EntityTickEvent.Post` по `ServerPlayer`, раз в `limb.tickInterval` (фаза `player.getId() % interval` — размазка нагрузки). Ранний выход при `!hasAnyDamage()` — здоровый игрок не стоит ничего. `recalc(player, data)` пересчитывает каждый раз с нуля:

- **Ноги**: модификаторы `outbreak:limb_leg_left/right` на `MOVEMENT_SPEED` (`addTransientModifier`, `MULTIPLY_TOTAL`: −15% ранена, −45% сломана) — снять все свои, добавить актуальные;
- **Прыжок/спринт**: при сломанной любой ноге модификатор `outbreak:limb_jump` на `JUMP_STRENGTH` (−1.0, `ADD_VALUE`; `LivingJumpEvent` в 1.21.1 не отменяемый) и серверный `setSprinting(false)`;
- **Руки**: худшая задаёт уровень — Слабость I (ранена) / Слабость II + Усталость I (сломана); `MobEffectInstance` с таймером на 2 пересчёта + запас, состояние ушло — эффект истекает сам (форс-снятие убило бы чужую Слабость от ведьмы);
- **Голова**: эпизоды Тошноты раз в 600 тиков (сломанная — постоянно + вспышки Слепоты раз в 200 тиков), фаза `player.getId()`;
- **Торс**: Усталость I при ранении; кровотечение — тик `tickBleeding` раз в `limb.bleedIntervalSeconds` наносит `limb.bleedDamage` HP источником `outbreak:bleeding`;
- **Регенерация** (`naturalRegen`): раненые (не сломанные) части `limb.naturalRegenPerMinute/60 × interval/20` HP при полном HP и сытости ≥ 18; дробные копятся в `regenCarry`.

`clearModifiers(player)` — обязательное снятие всех модификаторов (правило 14 «анти-залипание»): вызывается из смерти, `limbs clear`, `limb.enabled = false` и здоровых частей.

**Изоляция слоёв (правило 13):** ни один эффект частей не пишется в `InfectionData.addDebuff`, `maxDebuffs` не задействуется, `/outbreak cure` части не трогает.

## Лечение (`LimbsMedicalEffects` + `MedicalItem.UseKind.SPLINT`)

`MedicalItem` получил `UseKind.SPLINT` (5 с, `limb.splintUseSeconds`); предмет — `Outbreak.SPLINT` (`outbreak:splint`). `applySplint`: первая по порядку сломанная рука/нога восстанавливается до `limb.splintRestore` (0.5) максимума; без сломанных конечностей предмет не расходуется (сообщение `outbreak.limb.splint_not_needed`, проверка в `MedicalItem.use` и `interactLivingEntity`). `bandageStopBleeding` и `medkitHealLimbs` (каждая часть + `limb.medkitHeal` максимума) расширены в старые бинт/аптечку. После лечения — `LimbEffectHandler.recalc` и мгновенная отправка пакета (мок-игрок в тестах — не `ServerPlayer`, гейт `instanceof`).

## Синхронизация и HUD

`LimbSyncPacket(int[] hp, int[] maxHp, boolean bleeding)` — ручной `StreamCodec` через `FriendlyByteBuf` (`composite` ограничен числом аргументов); `equals`/`hashCode` переопределены содержательно (record с массивами сравнивает ссылки). `sendIfChanged(player)` сверяет снапшот в `WeakHashMap<UUID, LimbSyncPacket>` — пакет уходит только при изменении; `sendCurrent` (без фильтра) — при входе игрока (`Outbreak.onPlayerLoggedIn`). Отправка после тик-пересчёта и в точках мгновенного изменения: лечение, команды `limbs`, смерть.

Обработчик на клиенте пишет в `LimbHUDState.accept` (клиентская статика по образцу `InfectionSymptomsHandler.clientStage`; класс не `@EventBusSubscriber` — вызывается только с клиента). Вспышка урона: пакет с уменьшенной прочностью отмечает `lastDamageTick`, рамка поля белая 10 тиков.

`LimbHUD` (`RenderGuiEvent.Post`, `Dist.CLIENT`): силуэт сеткой 4×8 «пикселей» (`fill`, без текстур) — голова 2×2, торс 2×3, руки 1×3 по бокам, ноги 1×3 под торсом; цвет ≥ 50% зелёный / < 50% жёлтый / < 25% красный / 0 серый; кровотечение проверяется **первым** (мигание торса красный/тёмный по `gameTime % 20 < 10`), позиция/масштаб — `ClientConfig.limbHudX/Y/Scale`, гейты F3/`hideGui`/первый пакет.

## Смерть и команды

`PlayerInfectionHandler.onLivingDeath`: при `limb.enabled && limb.resetOnDeath` — `restoreFull()`, `clearModifiers`, отправка пакета «здоров» (до ветки заражения; мёртвый игрок не тикается — сброс обязан быть здесь). `CommandHandler`: `limbs <цели>` (таблица с цветами статусов и кровотечением), `limbs clear <цели>` (restoreFull + clearModifiers + пакет), `limbs hurt|heal <часть> <hp> [цели]` — прямой вызов `LimbData.damage`/`heal` + `afterDamage` (смерть от головы срабатывает и здесь) + пакет; без селектора — сам источник.

## Формулы и константы

- Тяжёлое ранение: доля < `LimbData.CRITICAL_FRACTION` (0.25, константа, не конфиг);
- Длительность эффектов частей: `tickInterval × 2 + 20` тиков;
- Замедления: −0.15 / −0.45 (константы `LimbEffectHandler`);
- Веса выбора части — статические таблицы `FRONT`/`BACK`/`LEFT`/`RIGHT`/`SCATTERED` (допущение «д5»: кодом, не конфигом).

## Тесты

`LimbDataGameTest` (NBT-цикл, старые миры), `LimbDamageGameTest` (направления, стихии, падения, перелив, смерть/предупреждение головы, Творческий, выключатель), `LimbEffectGameTest` (модификаторы, прыжок, спринт, эффекты, кровотечение, изоляция от `InfectionData`), `LimbMedicalGameTest` (шина, бинт, аптечка, регенерация), `LimbSyncGameTest` (кодек, фильтр изменений), `LimbCommandGameTest` (команды через реальный диспетчер). Итого 66 GameTest-методов в шести limb-классах (11+12+20+16+3+4) плюс 8 регрессионных в `AuditFixesGameTest`.

## Исходники

- `src/main/java/com/skadiproject/outbreak/Limb.java` — enum частей
- `src/main/java/com/skadiproject/outbreak/LimbData.java` — attachment-данные
- `src/main/java/com/skadiproject/outbreak/LimbDamageHandler.java` — распределение урона, смерть от головы
- `src/main/java/com/skadiproject/outbreak/LimbEffectHandler.java` — тик-эффекты, кровотечение, регенерация
- `src/main/java/com/skadiproject/outbreak/LimbsMedicalEffects.java` — шина/бинт/аптечка
- `src/main/java/com/skadiproject/outbreak/LimbSyncPacket.java` — пакет
- `src/main/java/com/skadiproject/outbreak/LimbHUDState.java`, `LimbHUD.java` — клиент

## См. также

- [Части тела](About-Limbs) — описание для игроков
- [Система заражения](Dev-System-Infection) — параллельный слой статуса
- [Сетевые пакеты](Ref-Network) — таблица пакетов
- [Справочник конфига](Ref-Config) — секция `[limb]`
- [Данные и сохранение](Dev-System-Persistence) — `limb_data` среди вложений
