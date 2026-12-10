# FACTS.md: фактические точки изменения кода для релиза 1.4.0

Собрано на S43.2 по фактическому коду ветки `dev-1.4` (база = тег `v1.3.1`, код не менялся с релиза). Пути указаны от корня репозитория, номера строк соответствуют коммиту `9f9e86c` (S43.1). Требования: `PLAN.md` 1.4.0 разделы 1–6.

Проверка API NeoForge 1.21.1 выполнена по исходникам в кэше Gradle (`neoformruntime/intermediate_results/sourcesAndCompiledWithNeoForge_cf608d0e188e267f60d944850dd306c23943273e_output.jar`), версия NeoForge — 21.1.268.

---

## 1. Attachment-данные на игроке — для S44.1

Файл: `src/main/java/com/skadiproject/outbreak/Outbreak.java`

| Факт | Где (класс, метод, строки) |
| --- | --- |
| Данные игрока регистрируются через `DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES` | строки 81–82 |
| Образец с Codec: `INFECTION_IMMUNITY` — `AttachmentType.builder(() -> false).serialize(Codec.BOOL).build()` | строки 86–89 |
| Образец с условием сохранения: `ZOMBIE_VILLAGER_CURE` — `serialize(Codec.INT, ticks -> ticks > 0)` (не сохраняет значение по умолчанию) | строки 94–97 |
| Образец с классом `INBTSerializable`: `INFECTION_DATA` — `AttachmentType.serializable(InfectionData::new).build()` | строки 123–125 |
| Вывод для S44.1: `limb_data` удобнее делать `AttachmentType.serializable(LimbData::new)` по образцу `INFECTION_DATA` — LimbData реализует `INBTSerializable<CompoundTag>` | — |
| Без `copyOnDeath()`: после смерти вложение сбрасывается к значению по умолчанию (комментарий в коде: «после смерти игрок возрождается здоровым», PLAN 6) | комментарий строк 117–122 |
| Синхронизация при входе: `onPlayerLoggedIn` — `InfectionSyncPacket.sendCurrent(player)`; сюда же добавится отправка частей | строки 326–334 |
| Сброс заражения при смерти: `PlayerInfectionHandler.onLivingDeath` — `data.clearAll()` + `InfectionSyncPacket.send(player, 0)` для смерти не от заражения | `PlayerInfectionHandler.java` 278–292 |

## 2. События урона и падения — для S44.2, S44.3

Файл: `src/main/java/com/skadiproject/outbreak/PlayerDebuffHandler.java` и исходники NeoForge

| Факт | Где (класс, метод, строки) |
| --- | --- |
| `LivingDamageEvent.Post` — рабочая точка распределения урона по частям: фильтр `ServerPlayer` (63–66), `source.getEntity()` (67–70), `event.getNewDamage()` (71–73) | `PlayerDebuffHandler.java` 62–103 |
| Источник ванильного урона у падения — `DamageType` `minecraft:fall`; в `LivingDamageEvent.Post` фильтруется через `source.is(...)` по образцу `PlayerProtection.isInfectionDamage` (source.is(ResourceKey)) | `PlayerProtection.java` 58–60; `LivingDamageEvent` — NeoForge |
| `LivingFallEvent` (NeoForge 1.21.1) — **отменяемый**, поля `getDistance()`, `getDamageMultiplier()`, `setDistance()`, `setDamageMultiplier()`; постится ДО расчёта урона из `LivingEntity.causeFallDamage` через `CommonHooks.onLivingFall` (возвращает null при отмене — урона не будет) | NeoForge: `LivingFallEvent.java`, `CommonHooks.java` 371–374; `LivingEntity.java` 1646–1652 |
| Вывод: урон от падения можно ловить в одном месте — `LivingDamageEvent.Post` по фильтру «источник = fall» (без `LivingFallEvent`); `LivingFallEvent` нужен только если захотим изменить сам урон, не отменяя его | — |
| Направление атаки: позиция атакующего относительно взгляда игрока — `player.getViewVector(1.0F)` или `player.getYRot()` (существующий код не использует; вычислять по `attacker.position()` минус `player.position()`, знак через `yaw`) | `PlayerInfectionHandler.java` (нет использования) — новая логика S44.2 |
| Рассеянный урон (стихии): в `DamageSource` может не быть `getEntity()` (null) и не быть позиции; фильтр — `source.getDirectEntity() == null && source.getEntity() == null` → рассеянные веса. У снарядов `getEntity()` = владелец (лучник), `getDirectEntity()` = снаряд | NeoForge `DamageSource` API |
| Творческий/Наблюдатель: `PlayerProtection.canModHurt(Player)` — единственная проверка | `PlayerProtection.java` 42–48 |

## 3. Атрибуты, прыжок и спринт — для S45.1, S45.2

Исходники NeoForge/Minecraft 1.21.1

| Факт | Где (класс, метод, строки) |
| --- | --- |
| `AttributeModifier` в 1.21.1 — **record** `AttributeModifier(ResourceLocation id, double amount, Operation operation)`; есть `is(ResourceLocation)`, CODEC, STREAM_CODEC | `AttributeModifier.java` |
| `AttributeInstance`: `addTransientModifier(modifier)` (не персистится — подходит для пересчёта в тике), `addPermanentModifier`, `removeModifier(ResourceLocation)` (возвращает boolean), `hasModifier(ResourceLocation)`, `getModifier(ResourceLocation)`, `removeModifiers()` | `AttributeInstance.java` 68–130 |
| `Attributes.MOVEMENT_SPEED`, `Attributes.JUMP_STRENGTH`, `Attributes.ATTACK_DAMAGE` — `Holder<Attribute>`; `JUMP_STRENGTH` есть у всех живых сущностей (`LivingEntity` default attributes, строка 334) | `Attributes.java` 27, 80, 114; `LivingEntity.java` 334 |
| `LivingEntity.getJumpPower()` = `getAttributeValue(JUMP_STRENGTH) * multiplier * blockJumpFactor + jumpBoostPower`; `jumpFromGround()` не прыгает, если jump power ≤ 1.0E-5 | `LivingEntity.java` 2168–2196 |
| `LivingJumpEvent` — **не отменяемый** и без result; постится из `jumpFromGround()` после `setDeltaMovement` (поздно для запрета) | NeoForge: `LivingEvent.java` (вложенный `LivingJumpEvent`), `CommonHooks.onLivingJump` 408–410 |
| Вывод: запрет прыжка — модификатор `JUMP_STRENGTH` с отрицательным amount (transient), синхронно снимаемый; `addAttribute` у мода не используется — модификатор `outbreak:limb_<часть>` добавляется через `addTransientModifier`, снимается `removeModifier(id)`. Значение по умолчанию `JUMP_STRENGTH` игрока = 0.42 → модификатор −1.0 достаточно (с учётом Jump Boost) | — |
| Спринт: серверный сброс `player.setSprinting(false)` в тик-обработчике; в 1.21.1 `isSprinting/setSprinting` на Entity | `LivingEntity.java` (setSprinting на Entity) |

## 4. Свой тип урона, титры и чат — для S44.3 (смерть от головы)

| Факт | Где (класс, методы, строки) |
| --- | --- |
| Образец своего типа урона: `PlayerProtection.INFECTION_DAMAGE` = `ResourceKey<DamageType>` + JSON `src/main/resources/data/outbreak/damage_type/infection.json` | `PlayerProtection.java` 30–33, 51; ресурс |
| Ключи сообщений о смерти: `death.attack.outbreak.infection` / `.player` в `en_us.json`/`ru_ru.json` (строки 63–64) — по образцу добавится `death.attack.outbreak.head_trauma` | `assets/outbreak/lang/*.json` 63–64 |
| Получение источника: `level.damageSources().source(INFECTION_DAMAGE)` | `PlayerProtection.java` 51–53 |
| Титры: `player.connection.send(ClientboundSetTitlesAnimationPacket(10, 70, 20))` + `ClientboundSetSubtitleTextPacket` + `ClientboundSetTitleTextPacket` — образец `WaveStartAnnouncer.announce` (только Верхний мир, строки 25–27 — для частей ограничение не нужно) | `WaveStartAnnouncer.java` 30–46 |
| Сообщение в чат: `player.sendSystemMessage(Component.translatable(...))`; предостережение при < 25 % — по этому образцу | `CommandHandler.java` (отправка результатов), `ImmunityCommandGameTest.java` 42 |
| Смерть: `player.hurt(source, Float.MAX_VALUE)` или `player.kill()`; `LivingDeathEvent` сработает, `PlayerInfectionHandler.onLivingDeath` сбросит заражение не от заражения-причины (двойник не создаётся, т. к. `isInfectionDamage` false) | `PlayerInfectionHandler.java` 278–296 |

## 4а. Заголовок Hud Message (у Вардена) — альтернатива титрам

| Факт | Где |
| --- | --- |
| `ClientboundPlayerCombatKillPacket` (экран смерти «You died!») генерируется ванилью сам по типу урона | ваниль |
| Титры видны и в одиночной игре, и на сервере (пакеты connection.send) | `WaveStartAnnouncer` |

## 5. Лечение и предметы — для S46.1–S46.4

Файлы: `MedicalItem.java`, `MedicalItemEffects.java`, `MedicalInterruptHandler.java`

| Факт | Где (класс, метод, строки) |
| --- | --- |
| `MedicalItem` — абстрактный базовый класс предметов мода: `use` → `startUsingItem`, `getUseDuration` (конфиг, тики), `getUseAnimation` (UseAnim.EAT/DRINK), `finishUsingItem` (эффекты на сервере), `appendHoverText` (описание `.desc`) | `MedicalItem.java` 55–155 |
| Разновидности через enum `UseKind`: BANDAGE, PILLS, MEDKIT, SYRINGE, SERUM (UseAnim + supplier эффектов `MedicalItemEffects::applyBandage` и т. д., строки 157–177) | `MedicalItem.java` 157–177 |
| Расход: MEDKIT — `stack.consume(1, entity)`; SYRINGE — durability; в `finishUsingItem` | `MedicalItem.java` 131–153 |
| **Точка расширения бинта/аптечки (S46.3):** статические методы `MedicalItemEffects.applyBandage(LivingEntity)` (один лёгкий дебафф + Иссушение, строки 45–61), `applyMedkit(LivingEntity)` (все дебаффы + `MEDKIT_HEAL_AMOUNT` HP, строки 85–93); оба возвращают `Result(debuffsRemoved, witherRemoved, healed)` — расширить record и методы | `MedicalItemEffects.java` 45–96 |
| Эффекты: `data.getDebuffs()` → `removeDebuff` (данные + ванильный эффект) | `MedicalItemEffects.java` 98–127 |
| Прерывание: `MedicalInterruptHandler.onLivingIncomingDamage` — `stopUsingItem()` при уроне в момент применения `MedicalItem` | `MedicalInterruptHandler.java` 18–39 |
| Регистрация предмета: `Outbreak.ITEMS` (DeferredRegister.Items) + `CreativeTabContent` группа «Лечение» | `Outbreak.java` 73; `CreativeTabContent.java` |
| Рецепт: `data/outbreak/recipe/<id>.json` + ачивка `data/outbreak/advancement/recipes/misc/<id>.json` (образец `leather_from_rotten_flesh`) | ресурсы |
| Лут: под-таблица `data/outbreak/loot_table/chests/medical_loot.json` (бинт 30, таблетки 30, антисептик 20, шприц 10, антидот 8, аптечка 2) + модификаторы `medical_*.json` (16 покрытий) — шина добавляется весом ~10–15 | ресурсы; `MedicalLootModifier.java` |
| Ключи конфига лечения: `MEDKIT_HEAL_AMOUNT` и `USE_TIME_*` в `Config` | `Config.java` 271–285 |

## 6. Тик-обработчик — для S45.1

| Факт | Где (класс, метод, строки) |
| --- | --- |
| Образец тик-обработчика сущности: `ZombieVillagerCure.onEntityTickPost` — `EntityTickEvent.Post`, фильтр `entity instanceof ServerPlayer`/сущность, счётчик в attachment, NBT-персистентность | `ZombieVillagerCure.java` 78–96 |
| Образец тик-обработчика уровня/игрока: `SunRuleHandler` (только сервер) | `SunRuleHandler.java` |
| Для частей нужен обработчик игрока: `ServerTickEvent.Post` + проход по `server.getPlayerList().getPlayers()` (фильтр «есть повреждения») или `EntityTickEvent.Post` на игроке — оба образца есть в коде | — |

## 7. Пакеты и HUD — для S47.1–S47.3

| Факт | Где (класс, метод, строки) |
| --- | --- |
| Образец пакета сервер→клиент: `InfectionSyncPacket` — record с `TYPE`, `STREAM_CODEC` (StreamCodec.composite), `send(ServerPlayer, ...)`, регистрация во вложенном классе `Registration` через `RegisterPayloadHandlersEvent` → `PayloadRegistrar("1").playToClient(TYPE, STREAM_CODEC, handler)` | `InfectionSyncPacket.java` 20–66 |
| Обработчик на клиенте пишет в статическое поле `InfectionSymptomsHandler.clientStage` — по образцу `LimbHUD` будет хранить копию частей | `InfectionSyncPacket.java` 60–64 |
| `LimbSyncPacket` — по образцу: 6 прочностей + флаг кровотечения (8 полей, composite до 6 аргументов → прочности одним массивом/CompoundTag или composite из 7 полей; StreamCodec.composite ограничен числом аргументов — при превышении использовать `FriendlyByteBuf` ручной кодек) | — |
| HUD: `WaveHUD.onRenderGuiPost` — `RenderGuiEvent.Post`, проверки `mc.level`, `mc.player`, `hideGui`, F3, рендер через `WaveHUDRenderer.render(guiGraphics, state)` | `WaveHUD.java` 18–36 |
| Позиция/масштаб: `ClientConfig.HUD_X/HUD_Y/HUD_SCALE` (строки 16–26) — по образцу `limbHudX/Y/Scale` | `ClientConfig.java` 12–30 |
| Мигание: индикатор стадии заражения в `InfectionSymptomsHandler` (пульсация) — образец для мигания кровотечения | `InfectionSymptomsHandler.java` 63–102 |

## 8. Команды — для S44.4

| Факт | Где (класс, метод, строки) |
| --- | --- |
| `/outbreak` — `Commands.literal("outbreak").requires(source -> source.hasPermission(2))` | `CommandHandler.java` 66–68 |
| Подкоманды: wave, day, info, reload, cap, madness, infect, cure, immunity, summon, gallery | строки 68–119 |
| Селектор целей: `EntityArgument.getEntities` (immunity) — для `limbs` по образцу; пустой селектор перехватывается `CommandSyntaxException` | `CommandHandler.java` 116–119 |
| `/outbreak reload` перечитывает конфиг | строка 86–88 |

## 9. Мёртвый код и известные ограничения

| Факт | Влияние на релиз |
| --- | --- |
| `run/logs` содержит `latest.log` прошлых прогонов; корневые PLAN/AGENT_PLAN/PROGRESS/ROADMAP восстановлены в S43.0 (коммит c368e39) после коммита «Clear» e7e700f, удалившего их и `docs/release131/` | учитывать при diff и в отчётах |
| `MobOrigins` не используется системой частей (части — только игрок) | — |
| `debug.txt` в корне (4.4 МБ) не в git (в .gitignore?) — проверить `git check-ignore` | при необходимости не коммитить |

## 10. Наследие тестов — для S44.5+

| Факт | Где |
| --- | --- |
| GameTest-хелперы: `makeMockPlayer` (мок-игрок не `ServerPlayer`), батчи идут последовательно, параллельны только тесты внутри батча | `GameTestBatchFactory`, заметки 1.0 |
| Мутирующий конфиг в тестах: батч с setupTicks=30, чтобы не отравить параллельные (образец s394Drops) | `InfectedDropsGameTest` |
| Тест команды исполняет реальный диспетчер сервера (источник-перехватчик сообщений) | `ImmunityCommandGameTest` |
| `runServer` пробрасывает stdin — команды можно подавать в лог | build.gradle |
