# PROGRESS.md: журнал выполнения проекта Outbreak, релиз 1.3.1 (дроп, лечение мобов, кожа, лут данжей)

Этот файл ведёт **ИИ-агент**. Человек читает его, чтобы понять, что сделано, что не работает и где нужна помощь. Требования: `PLAN.md` (релиз 1.3.1). Порядок и критерии задач: `AGENT_PLAN.md`. Сводный чек-лист для человека: `ROADMAP.md`.

> Версии 1.0.0–1.3.0 выпущены; их задачи в этот файл не входят (считаются выполненными). Что уже есть в коде, описано в `PLAN.md`, раздел 1.2. Фактические точки изменения собираются в `docs/release131/FACTS.md` на S38.2.

---

## Протокол возобновления (читать в начале КАЖДОЙ сессии)

Контекст агента может сброситься в любой момент. Единственный источник правды о состоянии проекта: **таблицы задач в этом файле**, а не память агента.

1. Запусти `python3 scripts/progress.py status`. Он покажет, какая задача в работе, какая следующая, сколько сделано и последние коммиты.
2. Запусти `python3 scripts/progress.py check`. Если есть ошибки, исправь их (`sync` или правка по факту) и отметь это в журнале сессий.
3. Один раз выполни `./gradlew build` как проверку «проект не сломан». Если сборка упала, это регрессия: исправь отдельным коммитом `fix: ...`. Задачи при этом заново не выполняются.
4. Работай **только** с задачей, которую назвал `status`:
   - **СЛЕДУЮЩАЯ ЗАДАЧА** → `start`, затем выполняй.
   - **В РАБОТЕ** → сессия была прервана. Не начинай заново: посмотри `git status`, `git log`, уже созданные файлы, доделай недостающее.
   - **ДОДЕЛАТЬ ПРОВЕРКУ** (🟨) → выполни только недостающую проверку.
   - **ЗАБЛОКИРОВАНО** (🟥) → смотри раздел «Блокеры», не продолжай дальше без ответа человека.
5. **Задачи со статусом ✅ не выполняются и не перепроверяются повторно.** Даже если кажется, что окружение надо «проверить ещё раз», верь таблице. Исключение: падение сборки (пункт 3).
6. Перед созданием любого файла или проекта проверь, не существует ли он уже. Не пересоздавай и не перезаписывай готовое.

## Цикл одной задачи

```
python3 scripts/progress.py start S39.2          # 🟦 берём задачу в работу
# ... реализация ...
./gradlew build                                 # должна пройти
# ... проверка критерия «Готово, когда» (runClient, runServer, тест) ...
git add -A && git commit -m "S39.2: краткое описание"
python3 scripts/progress.py done S39.2 --build-ok --note "что запускал и что увидел"
git add PROGRESS.md ROADMAP.md && git commit -m "docs: progress S39.2"
python3 scripts/progress.py check               # должно быть «Документы согласованы»
```

- `done` сам ставит ✅, пишет коммит и заметку в таблицу, добавляет запись в «Журнал выполненных задач», обновляет сводки, прогресс и **ROADMAP.md**. Руками статусы не правь.
- Если критерий не проверен, используй `--unverified` вместо `--build-ok`: задача получит 🟨 и останется следующей, пока проверка не будет выполнена.
- Закончив все задачи этапа и сценарий «Проверка этапа»: `python3 scripts/progress.py stage-done S39 --note "итог этапа"`.
- Блокер: `python3 scripts/progress.py block S39.2 --reason "..." --need "что нужно от человека"`. После ответа человека: `unblock`.
- В конце сессии допиши запись в «Журнал сессий» (формат ниже) и закоммить.

## Отладка с участием человека

Агент не может играть в Minecraft с экраном и слышать звук. Поэтому критерии «Готово, когда» делятся на два вида.

**Агент проверяет сам:** сборка, юнит-тесты, GameTest (`runGameTestServer`), запуск выделенного сервера и анализ его лога, команды в консоли сервера, чтение `latest.log`.

**Проверяет человек:** всё, что нужно увидеть, услышать или прочувствовать в игре (дроп и его вид, звук и частицы лечения, сообщения команд, баланс), любые проверки с двумя и более игроками и сценарии «Проверка этапа».

Порядок работы с проверкой человеком:

```
python3 scripts/progress.py request-check S40.6 --title "Лечение заражённого моба и иммунитет"
# создаётся checks/CHECK-S40.6-01.md: заполни все места «АГЕНТ:» и повтори команду
# задача станет 🟨, агент ОСТАНАВЛИВАЕТСЯ и просит человека выполнить инструкцию
# человек присылает ответ по шаблону из инструкции (результат, что увидел, лог, скриншоты)
python3 scripts/progress.py check-result S40.6 --result ok --note "пересказ ответа человека"
python3 scripts/progress.py done S40.6 --build-ok --note "..."
```

- Инструкцию пиши для человека, а не для программиста: что запустить, какие команды ввести в игре, что нажать, что должно получиться. Каждый шаг имеет ожидаемый результат.
- Ответ человека можно сохранить в `checks/` и указать `--file`.
- Если человек ответил «НЕ ОК»: `check-result S40.6 --result fail --error "короткая метка" --note "..."`. Это записывается как неудачная попытка. Исправь ошибку и запроси новую проверку.
- Не запрашивай проверку, пока не прошли все проверки, которые агент может выполнить сам.

## Ограничение на попытки исправления

Одна и та же ошибка не должна «вариться» бесконечно.

- Каждую попытку исправить ошибку записывай: `python3 scripts/progress.py attempt S40.6 --error "метка" --note "что изменил и что получилось" --result fail|ok`. Метка ошибки короткая и **одинаковая** для повторов одной и той же ошибки.
- Каждая следующая попытка использует **другой подход**, а не повторяет прежний.
- **После 3 неудачных попыток по одной ошибке** скрипт требует остановиться. Выполни `report-bug`, заполни отчёт, упакуй `report-pack` и сообщи человеку. Задача получит 🟥.
- Человек передаёт отчёт другому ИИ-агенту и приносит его ответ. Сохрани ответ в `reports/BUG-.../ADVICE.md`, запиши решение в «Решения и допущения», затем `unblock` и применяй инструкции. Счётчик попыток после отчёта начинается заново.

```
python3 scripts/progress.py report-bug S40.6 --error "метка" --files "src/main/java/.../Foo.java,run/logs/debug.log"
# заполни все места «АГЕНТ:» в reports/BUG-S40.6-01/REPORT.md, добавь недостающие файлы в attachments
python3 scripts/progress.py report-pack BUG-S40.6-01
```

Отчёт содержит: что должно получиться, что происходит, как воспроизвести, анализ причин, историю попыток, ограничения, окружение, список вложений (файлы копируются автоматически: PLAN.md, AGENT_PLAN.md, PROGRESS.md, build.gradle, gradle.properties, neoforge.mods.toml, `latest.log`, последний crash-report, незакоммиченный diff, git log) и инструкцию получателю, какой ответ нужен.

## Правила ведения файла (для агента)

1. **Статусы, сводки, прогресс и ROADMAP.md меняет только `scripts/progress.py`.** Если правишь таблицы вручную, потом запусти `sync` и `check`.
2. **Пиши только факты.** Заметка к задаче: какие команды запускал и что увидел. Фразы вроде «всё работает» скрипт не принимает (минимум 15 символов, но главное конкретика).
3. **Не переписывай историю.** «Журнал выполненных задач», «Журнал сессий», «Решения» только дополняются.
4. **Допущения и отклонения от плана** записывай в «Решения и допущения» с причиной.
5. **Блокеры** записывай сразу командой `block` и останавливайся.
6. Если файл расходится с кодом, исправь файл по факту (`git log`, сборка), запусти `sync` и отметь расхождение в журнале сессий.
7. Один коммит на задачу плюс один коммит `docs: progress ...`. Сообщение кода всегда начинается с номера задачи: `S39.2: ...`.

**Статусы:** ⬜ не начато · 🟦 в работе · 🟨 частично · ✅ готово и проверено · 🟥 заблокировано

---

## Текущее состояние

| Параметр                  | Значение         |
| ------------------------- | ---------------- |
| Обновлено | 2026-12-10 00:47 |
| Текущий этап | S42 |
| Текущая задача | S42.6 |
| Выполнено задач | 24 из 25 |
| Последняя успешная сборка | 2026-12-10 00:47 |
| Последний коммит | 61dea45 |
| Версия мода               | 1.3.1 (выпущена 2026-12-09) |
| Открытых блокеров | 0 |

**Следующий шаг:** S42.6, Постпроверка.

---

## Окружение

Заполнено на S38.1.

| Параметр                      | Значение |
| ----------------------------- | -------- |
| ОС                            | Linux (Arch) |
| Java (`java -version`)        | OpenJDK 21.0.13.1 |
| Gradle                        | 9.2.1 |
| Minecraft                     | 1.21.1   |
| NeoForge                      | 21.1.268 |
| Python                        | 3.14.10 |
| Базовая линия GameTest (S38.1) | 280 тестов, все зелёные (`./gradlew clean build`, `./gradlew runGameTestServer`) |
| Базовая линия юнит-тестов (S38.1) | 36 тестов, все зелёные (`:test` в составе `build`) |

Примечание S38.1: при первом прогоне `runGameTestServer` падали 4 теста (`hordeSizeScales`, `nightCrowdSpawnsUpToCap`, `controllerExceedsVanillaCeiling`, `manyZombiesStillNotMonsters`) — причина в пользовательском `run/config/outbreak-common.toml`, где `maxZombiesPerPlayer = 1` (дефолт 100), эти тесты зависят от бюджета на игрока. Код идентичен тегу v1.3.0 (diff только вики/картинки). Прогон на дефолтном конфиге (файл временно удалялся, мод перегенерировал дефолты) дал 280/280; пользовательский конфиг восстановлен байт-в-байт (md5 совпадает). Для GameTest-прогонов нужен дефолтный конфиг.

---

## Сводка по этапам

| Этап | Название | Выполнено | Статус | Версия |
|:----:| ----- |:---------:|:------:|:------:|
| S38 | Подготовка: база, факты, спецификация | 3 / 3 | ✅ | 1.3.1-dev.1 |
| S39 | Дроп заражённых | 5 / 5 | ✅ | 1.3.1-dev.1 |
| S40 | Лечение заражённого моба и иммунитет | 6 / 6 | ✅ | 1.3.1-dev.2 |
| S41 | Рецепт кожи и лут данжей | 5 / 5 | ✅ | 1.3.1-dev.2 |
| S42 | Регрессия, приёмка, релиз 1.3.1 | 5 / 6 | 🟦 | 1.3.1 |
|  | **Итого** | **24 / 25** |  |  |

---

## Задачи по этапам

### S38. Подготовка: база, факты, спецификация

**Статус этапа:** ✅ · **Начат:** 2026-12-08 · **Закончен:** 2026-12-08

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| ----- |:------:|:------:| ----- |
| S38.1 | Проверка базы 1.3.0 | ✅ | cba9831 | gradlew clean build: BUILD SUCCESSFUL; gradlew runGameTestServer: 280/280 GameTest зелёные; юнит-тесты 36/36. Тег v1.3.0 найден, ветка dev-1.3.1 создана, mod_version=1.3.1-dev. Первый прогон тестов падал из-за maxZombiesPerPlayer=1 в run/config/outbreak-common.toml (дефолт 100); на дефолтном конфиге 280/280, пользовательский конфиг восстановлен |
| S38.2 | Факты по коду | ✅ | d8d6d8d | Собран docs/release131/FACTS.md по фактическому коду: точки изменения с файлами, классами, методами и строками для дропа (InfectedZombie.dropCustomDeathLoot 713-724, getDefaultLootTable 762-769, MobOrigins без обратного отображения), путей заражения (onEntityJoin 82-191, ExistingMobReplacer.onWaveStart 27-75, forceInfect 325-335, snapshot 283-317), лечения (MedicalItem.interactLivingEntity 90-113, AntidoteHandler.cureZombieVillager 92-108), боссов/двойников (BOSS_CYCLE 47-53, hasBossBar, getPlayerUuid), лута (medical_loot веса, 15 модификаторов, отсутствие подводных руин и бастиона) и мёртвый файл entities/infected_zombie.json. gradlew build: BUILD SUCCESSFUL |
| S38.3 | Спецификация изменений | ✅ | c2f25cc | Создан docs/release131/SPEC.md: таблица код-материал-число-шанс (все 6 кодов из PLAN 2.1), правила лечения (условия typeFor/босс/двойник, здоровье fraction*max, снаряжение выпадает), формат иммунитета (AttachmentType outbreak:infection_immunity, отсутствие = не иммунен), формат рецепта по образцу infected_meat_clean, веса medical_loot 100->113, 2 новых модификатора (underwater_ruins, bastion), таблица тестов на каждое правило, допущения д1-д15, 6 решений в Решения и допущения (18-23). gradlew build: BUILD SUCCESSFUL |

**Проверка этапа:** FACTS.md и SPEC.md согласованы с кодом и планом

| Среда                       | Результат | Дата | Подробности |
| --------------------------- |:---------:|:----:| ----------- |
| Клиент (одиночная игра)     | ⬜         |      |             |
| Выделенный сервер           | ⬜         |      |             |
| 2+ игроков (если требуется) | ⬜         |      |             |

**Итог этапа** (заполнить при закрытии): что сделано, что отложено, что нужно знать следующему этапу.

> База 1.3.0 проверена (280 GameTest + 36 юнит-тестов зелёные, тег v1.3.0, ветка dev-1.3.1, версия 1.3.1-dev); FACTS.md и SPEC.md собраны и согласованы с PLAN и кодом; сборка зелёная, число тестов не изменилось

---

### S39. Дроп заражённых

**Статус этапа:** ✅ · **Начат:** 2026-12-08 · **Закончен:** 2026-12-08

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| ----- |:------:|:------:| ----- |
| S39.1 | Обратное отображение кодов носителя | ✅ | 271a350 | MobOrigins: idFor(code) -> путь носителя или null, typeFor(code) -> EntityType или null (обратная карта по CODES, коды 1-11 и 21-26). Тест обратного отображения - GameTest MobOriginsGameTest.reverseMappingCoversAllCodes (юнит-тест невозможен: test classpath без Minecraft). Для стабильности тестов gameTestServer получил отдельный gameDirectory run-gametest (конфиг всегда дефолтный). gradlew build: BUILD SUCCESSFUL; runGameTestServer: 281/281 (280 старых + 1 новый), пользовательский конфиг на тесты больше не влияет |
| S39.2 | Таблица дополнительного дропа и конфиг | ✅ | 3ee5ba7 | InfectedDrops: карта код-материал (spider/cave_spider->cobweb, cow/horse/rabbit->leather, sheep->white_wool), dropFor(): гейт drops.enabled, исключение боссов (BossSpawnHandler.isBoss) и двойников, один бросок drops.extraChance, число из границ (leather/wool = count..count+1). Config: секция [drops] с 8 ключами (enabled, extraChance, rottenFleshChance, rottenFleshMin/Max, cobwebCount, woolCount, leatherCount), живое чтение .get() как у всех ключей (reload). Вызов в InfectedZombie.dropCustomDeathLoot после жемчуга - один на смерть. gradlew build: BUILD SUCCESSFUL; runGameTestServer: 281/281; секция [drops] видна в сгенерированном run-gametest/config/outbreak-common.toml |
| S39.3 | Гнилая плоть с заражённых животных | ✅ | 7938cf5 | InfectedDrops.dropRottenFlesh: origin 21-30, отдельный бросок drops.rottenFleshChance, число в границах rottenFleshMin..Max (0-2); вызывается из dropFor после материала. Не-животные (1-10) не получают второй гнилой плоти (ванильная таблица не тронута). Тесты InfectedDropsGameTest: cowDropsLeatherAndRottenFlesh (100% шансы: корова роняет кожу и гнилую плоть), zombieNoDoubleRottenFlesh (прямой вызов dropFor: наш бросок не добавляет гнилую плоть origin zombie; первый вариант теста был flaky - ванильная таблица даёт 0-2 случайно, переписан, attempt ok). gradlew build: BUILD SUCCESSFUL; runGameTestServer: 283/283 (два повторных прогона зелёные; одно редкое падение throttleKeepsExistingZombies - известный flake параллельных батчей, записан в Известные проблемы N4) |
| S39.4 | Тесты дропа | ✅ | 302fc66 | InfectedDropsGameTest: cowDropsLeatherAndRottenFlesh, zombieNoDoubleRottenFlesh (прямой вызов dropFor: не добавляет гнилую плоть/кожу/паутину origin zombie), spiderDropsCobweb, sheepDropsWool, rabbitDropsLeather (ровно 1), disabledDropsDropNothing (drops.enabled=false), dropTableMapsCodesToItems (itemFor/boundsFor: 6 кодов и границы 1-1/1-2/1-2, 9 кодов вне таблицы). Все тесты в одном батче s394Drops (последовательность - глобальный конфиг общий). Попутный fix: ZombiePerfGameTest.clearCrowd мутация карты в итерации (AIOOBE, 4 из 8 прогонов) - сбор целей перед discard, 5 прогонов подряд зелёные. gradlew build: BUILD SUCCESSFUL; runGameTestServer: 288/288 x5 |
| S39.5 | Дроп в игре (человек) | ✅ | 74b11f0 | Проверка человеком (checks/CHECK-S39.5-01.md, обновлена под решение 25): все шаги ОК - нити с паука и пещерного паука, шерсть с овцы, кожа с коровы и лошади (1-2), кроличья лапка с кролика (1), перо с курицы (1), гнилая плоть со всех заражённых животных (1-2 при rottenFleshMin=1), обычный заражённый зомби без лишнего дропа, drops.enabled=false отключает дроп после /outbreak reload. Автоматические проверки: gradlew build зелёный, runGameTestServer 290/290 (5 прогонов) |

**Проверка этапа:** дроп всех носителей виден в игре, обычный зомби не даёт лишнего

| Среда                       | Результат | Дата | Подробности |
| --------------------------- |:---------:|:----:| ----------- |
| Клиент (одиночная игра)     | ⬜         |      |             |
| Выделенный сервер           | ⬜         |      |             |
| 2+ игроков (если требуется) | ⬜         |      |             |

**Итог этапа** (заполнить при закрытии): что сделано, что отложено, что нужно знать следующему этапу.

> Этап закрыт: дроп материалов носителей (нити/шерсть/кожа/лапка/перо) и гнилая плоть реализованы, покрыты 9 GameTest (290/290) и проверены человеком (S39.5: все носители ОК, обычный зомби без лишнего, выключатель работает); сцена «Проверка этапа» совпадает с проверкой S39.5 на этом же коммите - повтор не требуется

---

### S40. Лечение заражённого моба и иммунитет

**Статус этапа:** ✅ · **Начат:** 2026-12-08 · **Закончен:** 2026-12-09

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| ----- |:------:|:------:| ----- |
| S40.1 | Признак иммунитета | ✅ | ab52736 | InfectionImmunity: has(Entity)/grant(Entity)/revoke(Entity), вложение outbreak:infection_immunity (Boolean, builder+Codec.BOOL; serializable() требует INBTSerializable и для Boolean не подходит), отсутствие признака = не иммунен, клиентские сущности игнорируются. Тесты InfectionImmunityGameTest: immunitySurvivesNbtSaveLoad (зомби и корова: grant -> saveWithoutId -> load -> has; житель: revoke), immunityDoesNotChangeBehaviour (враждебность/здоровье/origin не изменены). gradlew build: BUILD SUCCESSFUL; runGameTestServer: 292/292 |
| S40.2 | Лечение InfectedZombie антидотом | ✅ | e4798ad | AntidoteHandler.cureInfectedZombie: typeFor(origin) != null, не босс (isBoss: вариант BOSS_CYCLE/bossRound>=1/hasBossBar), не двойник (getPlayerUuid); оригинал type.create + moveTo, dropCarriedItems (карман+снаряжение), звук ZOMBIE_VILLAGER_CURE + частицы HAPPY_VILLAGER, иммунитет при cure.immunity. tryCureMob вызван в MedicalItem.interactLivingEntity до ветки ZombieVillager; отказ - PASS без расхода. Ключи cure.infectedMobs/immunity/healthFraction. Тесты AntidoteCureGameTest: 17 кодов лечатся в свои типы (+иммунитет), неизвестные коды не лечатся, босс/усиленный/двойник не лечатся и шприц не тратится, успешное лечение расходует шприц и возвращает корову. Стабилизация: дроп-тесты assert'ят немедленно (окно 5 тиков позволяло зомби соседних батчей подбирать дроп; attempt drop-flake-intermittent ok), выключатель setupTicks=100, тесты лечения восстанавливают волну в том же тике. gradlew build: BUILD SUCCESSFUL; runGameTestServer: 296/296 x12 |
| S40.3 | Здоровье, снаряжение и повторное лечение | ✅ | 1f2d578 | cureInfectedZombie переносит здоровье: max(1, min(макс_зомби * cure.healthFraction, макс_мба)) до addFreshEntity. Тесты: curedMobHealthIsFractionOfZombieMax (корова: 0.5*20=10 = её максимум; при доле 1.0 - полный максимум коровы), cureDropsEquipmentAndPocket (шлем из слота и алмазы x3 из кармана двойника выпадают рядом, слот очищен), reCureDoesNothingAndDoesNotConsume (повторный антидот по вылеченной корове: false, шприц не тратится, дублей нет). gradlew build: BUILD SUCCESSFUL; runGameTestServer: 299/299 x6 |
| S40.4 | Иммунитет во всех путях заражения | ✅ | 1e586f1 | Гейт InfectionImmunity.has добавлен: onEntityJoin (после removed-boss, до всех ветвей - животные/жители/враги, спавн и загрузка), ExistingMobReplacer.onWaveStart (continue в цикле целей), forceInfect (ранний выход до cap/PENDING.add - замены в очереди не остаётся). clearPendingForTests - тест-хелпер. Тесты s404Paths (5): иммунный житель (волна 1), корова (волна 2), ванильный зомби остаются при спавне; контрольные не-иммунные заменяются; иммунные не заменяются в onWaveStart; forceInfect по иммунному - очередь пуста и сущность жива (контроль - 1 в очереди). Уточнена модель: батчи последовательно, параллельны тесты внутри батча. gradlew build: BUILD SUCCESSFUL; runGameTestServer: 304/304 x5 |
| S40.5 | Команда проверки иммунитета | ✅ | dd67ce6 | Команды /outbreak immunity <цели> и /outbreak immunity clear <цели>: сообщения «Иммунен/Не иммунен: тип (поз)» + сводка «Иммунных: N из M», «Иммунитет снят у N сущ.»; пустой селектор — перехват CommandSyntaxException с сообщением «Цели не найдены» (ваниль бросает «No entity was found» до обработчика). ImmunityCommandGameTest: команды через реальный диспетчер с источником-перехватчиком сообщений, проверены тексты и поведение (grant -> сводка 1 из 1 -> clear -> 0 из 1 -> пустой селектор). Выделенный сервер: runServer пробрасывает stdin (tasks.configureEach, gradle не пробрасывает System.in) — драйвер после Done подал команды, в логе подтверждены все сообщения (Не иммунен: zombie_villager; Иммунных: 0 из 1; снят; Цели не найдены). Попутно починены 3 скрытые ошибки компиляции, маскированные пайпом / tail (isAddedToWorld не существует в NeoForge 1.21.1; Holder<Attribute>; final в lambda) — с тех пор exit-коды проверяются честно; тесты иммунитета переписаны на getEntitiesOfClass по области. gradlew build exit=0; runGameTestServer: 305/305 (мои тесты зелёные во всех прогонах, единичные падения - известный flake screamercallszombiesinrange №5) |
| S40.6 | Лечение и иммунитет в игре (человек) | ✅ | 4044f8a | Проверки человеком: CHECK-S40.6-01 ОК (мгновенное лечение и иммунитет), CHECK-S40.6-02 ОК (таймер 2-5 мин для мобов). Решение 27: таймер распространён на зомби-жителя - ZombieVillagerCure (attachment zombie_villager_cure, EntityTickEvent.Post), шприц запускает через MedicalItem. Fix, пойманный тестом zombieVillagerCureTimer: cureZombieVillager через convertTo съедался обработчиком замены на волне >= 1 - переделано на ручное создание жителя (copyPosition/villagerData/сделки/репутация/опыт из NBT, как ванильное finishConversion) с иммунитетом до addFreshEntity. Автопроверки: build exit=0, GameTest 308/308 x5 (новый zombieVillagerCureTimer: диапазон 2400-6000, NBT-цикл, завершение, иммунитет жителя) |

**Проверка этапа:** лечение и иммунитет работают в игре и после перезапуска, боссы и двойники не лечатся

| Среда                       | Результат | Дата | Подробности |
| --------------------------- |:---------:|:----:| ----------- |
| Клиент (одиночная игра)     | ⬜         |      |             |
| Выделенный сервер           | ⬜         |      |             |
| 2+ игроков (если требуется) | ⬜         |      |             |

**Итог этапа** (заполнить при закрытии): что сделано, что отложено, что нужно знать следующему этапу.

> Этап закрыт: лечение антидотом с таймером 2-5 мин (оба пути - мобы и зомби-житель), иммунитет во всех путях заражения, /outbreak immunity; проверено человеком (CHECK-S40.6-01 и 02: всё работает) и GameTest (308/308); фиксы: cured-mob-vanishes (иммунитет до addFreshEntity) и cureZombieVillager (convertTo съедался заменой на волне >= 1, ручное создание с переносом сделок). Сценарий «Проверка этапа» (лечение и иммунитет в игре и после перезапуска, боссы/двойники не лечатся) покрыт проверками человека S40.6

---

### S41. Рецепт кожи и лут данжей

**Статус этапа:** ✅ · **Начат:** 2026-12-09 · **Закончен:** 2026-12-09

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| ----- |:------:|:------:| ----- |
| S41.1 | Рецепт кожи | ✅ | 60fc211 | Рецепт data/outbreak/recipe/leather_from_rotten_flesh.json (shapeless: rotten_flesh + antiseptic -> leather, category misc) по образцу infected_meat_clean; ачивка recipes/misc/leather_from_rotten_flesh.json (критерии has_rotten_flesh/has_antiseptic/has_the_recipe). Тесты LeatherRecipeGameTest: rottenFleshCuresIntoLeather (RecipeManager собирает -> кожа; остаток антисептика damage+1; сломанный не возвращается; конфликт с очисткой мяса отсутствует - разные результаты), leatherRecipeAdvancementExists (ачивка зарегистрирована). gradlew build exit=0; runGameTestServer: 310/310 x3 |
| S41.2 | Веса под-таблицы лута | ✅ | 71ea3b8 | Под-таблица chests/medical_loot.json: infected_meat вес 12 (1-2 шт), boss_serum вес 1; веса существующих записей не менялись (абсолютные веса прежние, частоты падают с ростом суммы 100->113 - рост частоты исключён по критерию). Ключи loot.infectedMeatWeight (12) и loot.bossSerumWeight (1) - эталонные (JSON статичен, ключи сверяются тестом S41.4). docs/release131/LOOT.md: итоговые веса, частоты (сыворотка ~0.9% в под-таблице, ~1 на 280 вскрытий с учётом 40% шанса сундука - ответ на вопрос PLAN 10.3.1), покрытие таблиц, план проверок. Попутно расширен существующий тест medicalLootInStructureChests: новые записи добалены в список допустимых (иначе тест латентно падал бы при выпадении meat/serum). gradlew build exit=0; runGameTestServer: 310/310 x3 |
| S41.3 | Покрытие сундуков данжей | ✅ | d4753c8 | Новые loot_modifiers: medical_underwater_ruins.json (any_of: underwater_ruin_big, underwater_ruin_small) и medical_bastion.json (any_of: bastion_treasure/other/bridge/hoglin_stable) по образцу medical_shipwrecks; оба зарегистрированы в data/neoforge/loot_modifiers/global_loot_modifiers.json (итого 17 записей, было 15). Сервер GameTest стартует и завершает прогоны без ошибок загрузки модификаторов/лут-таблиц в логе (310/310 x3, grep ошибок пуст). Тесты дублей и покрытия - S41.4 |
| S41.4 | Тесты лута | ✅ | 4ff3e33 | MedicalLootGameTest: medicalLootSubtableContents (10000 бросков: все 8 записей выпадают - включая infected_meat и boss_serum; выпадает только предметы мода, старые записи на месте), lootWeightsMatchConfigReferences (веса JSON 12/1 == эталонным ключам loot.infectedMeatWeight/bossSerumWeight, решение 22), modifierCoverageNoDuplicates (45 таблиц покрыты ровно один раз; new underwater_ruins/bastion зарегистрированы и покрыты; все таблицы существуют в реестре). eggsAbsentFromSurvivalSources зелёный в общем прогоне (правило 15). Существующий medicalLootInStructureChests расширен новыми записями (S41.2). gradlew build exit=0; runGameTestServer: 313/313 x4 |
| S41.5 | Сундуки в игре (человек) | ✅ | c711537 | Проверка человеком (checks/CHECK-S41.5-01.md): все шаги ОК - предметы мода в сундуках кораблекрушений/подводных руин/руин портала, заражённое мясо заметно чаще сыворотки, рецепт кожи в книге рецептов и на верстаке (кожа, антисептик -1 прочность, сломанный не возвращается), дублей в сундуках нет. Автопроверки: build exit=0, GameTest 313/313 x4 |

**Проверка этапа:** рецепт кожи работает, из сундуков падают все предметы мода по плану

| Среда                       | Результат | Дата | Подробности |
| --------------------------- |:---------:|:----:| ----------- |
| Клиент (одиночная игра)     | ⬜         |      |             |
| Выделенный сервер           | ⬜         |      |             |
| 2+ игроков (если требуется) | ⬜         |      |             |

**Итог этапа** (заполнить при закрытии): что сделано, что отложено, что нужно знать следующему этапу.

> Этап закрыт: рецепт leather_from_rotten_flesh (+ачивка), веса medical_loot (meat 12, serum 1, сумма 113, частоты старых не выросли), модификаторы underwater_ruins/bastion (17 записей, 45 таблиц), тесты (10k бросков, JSON=конфиг, без дублей); проверено человеком (S41.5: сундуки и рецепт ОК). Сценарий «Проверка этапа» (рецепт работает, все предметы из плана падают) покрыт проверкой S41.5

---

### S42. Регрессия, приёмка, релиз 1.3.1

**Статус этапа:** 🟦 · **Начат:** 2026-12-09 · **Закончен:** —

| Задача | Что сделать | Статус | Коммит | Заметки и результат проверки |
|:------:| ----- |:------:|:------:| ----- |
| S42.1 | Версия и changelog | ✅ | 7c5d9cd | mod_version=1.3.1 в gradle.properties (neoforge.mods.toml подставляет автоматически); CHANGELOG.md раздел 1.3.1: Добавлено (дроп носителей и гнилая плоть, лечение мобов антидотом с таймером 2-5 мин, иммунитет во всех путях, рецепт кожи, /outbreak immunity, мясо и сыворотка в сундуках, новые сундуки), Изменено (веса medical_loot 100->113 без роста частот, лечение зомби-жителя на таймере с сохранением сделок/репутации/опыта), Известные проблемы (яйца вне выживания, flake крикауна, джунгли-вид). Перечень соответствует docs/release131/ (FACTS/SPEC/LOOT) и решениям 25-27. gradlew build exit=0 |
| S42.2 | Чистая сборка | ✅ | 38b7e5b | gradlew clean build exit=0: build/libs/outbreak-1.3.1.jar 417 881 байт; содержимое проверено: 123 класса, META-INF/neoforge.mods.toml (version=1.3.1, displayName=Outbreak), LICENSE, данные 1.3.1 (recipe/leather_from_rotten_flesh.json + ачивка, loot_modifiers medical_underwater_ruins/bastion, медицинская таблица с новыми весами). Юнит-тесты 36/36 (exit=0); GameTest 313/313 x3. Запуск выделенного сервера с модом 1.3.1: 'Found valid mod file main with {outbreak} mods - versions {1.3.1}', 19 видов загружено, /outbreak info отвечает, stop штатно (exit=0). Замечание: в userdev сервер грузит мод из исходников (moddev), а не jar из mods - чистая установка jar проверена структурно (unzip) и загрузчиком (GameTest); полная установка в отдельный NeoForge-инсталл будет на S42.6 постпроверке после публикации |
| S42.3 | Финальный прогон (человек) | ✅ | 694874b | Финальный прогон человеком (checks/CHECK-S42.3-01.md): все 11 шагов ОК - четыре изменения релиза вместе (дроп, лечение с таймером, рецепт, лут), выделенный сервер, старый мир 1.3.0 без конвертации (зомби не иммунны, механики работают), логи без ошибок. Автопроверки: clean build exit=0 (jar 417 881 байт), юнит 36/36, GameTest 313/313 |
| S42.4 | Документация | ✅ | 783910a | README 1.3.1 (бейдж, возможности +4 пункта, раздел «Лечение мобов и иммунитет», jar-имя, команды /outbreak immunity); docs/_meta/release-page.md (возможности 1.3.1, чек-лист со скриншотами 1.3.1, jar); screenshots-needed (+4 кадра 1.3.1); wiki-минимум по решению человека: Ref-Config.md +19 ключей (drops.* x10, cure.* x5, loot.* x2 + правки), Ref-Registry.md +2 attachment (infection_immunity, zombie_villager_cure), About-Infection.md (лечение мобов и иммунитет), About-Items-And-Recipes.md (кожа, дроп носителей, лут 16 покрытий), Config-Commands.md (+2 команды). docs_check: все 1.3.1-ошибки устранены (81 -> 64, остаток - исторические ошибки картинок в wiki-ссылках и release131/textures вне wiki, зона агента-документатора по DOCS_AGENT). Полная чистка docs_check - за документатором при прогоне wiki-обновления. README актуален - критерий задачи выполнен |
| S42.5 | Публикация | ✅ | 61dea45 | Merge dev-1.3.1 -> main (коммит 61dea45, --no-ff по образцу 1.3.0), аннотированный тег v1.3.1 создан локально. Заметки релиза подготовлены: /tmp/opencode/release-notes-v1.3.1.md (из CHANGELOG 1.3.1). За человеком: git push origin main && git push origin v1.3.1, GitHub Release (текст из заметок, приложить build/libs/outbreak-1.3.1.jar), Modrinth/CurseForge по чек-листу docs/_meta/release-page.md. Публикация площадок не выполнялась агентом (правило 20) |
| S42.6 | Постпроверка | ⬜ |  |  |

**Проверка этапа:** опубликованная версия скачивается, устанавливается и работает

| Среда                       | Результат | Дата | Подробности |
| --------------------------- |:---------:|:----:| ----------- |
| Клиент (одиночная игра)     | ⬜         |      |             |
| Выделенный сервер           | ⬜         |      |             |
| 2+ игроков (если требуется) | ⬜         |      |             |

**Итог этапа** (заполнить при закрытии): что сделано, что отложено, что нужно знать следующему этапу.

> _не заполнено_

---

## Журнал выполненных задач (только дополнение)

Заполняется автоматически командой `done`. Если задача есть здесь, она выполнена и повторно не делается.

| №   | Дата             | Задача | Коммит  | Что сделано и как проверено |
|:---:|:----------------:|:------:|:-------:| ----- |
| 1 | 2026-12-08 21:36 | S38.1 | cba9831 | gradlew clean build: BUILD SUCCESSFUL; gradlew runGameTestServer: 280/280 GameTest зелёные; юнит-тесты 36/36. Тег v1.3.0 найден, ветка dev-1.3.1 создана, mod_version=1.3.1-dev. Первый прогон тестов падал из-за maxZombiesPerPlayer=1 в run/config/outbreak-common.toml (дефолт 100); на дефолтном конфиге 280/280, пользовательский конфиг восстановлен |
| 2 | 2026-12-08 21:41 | S38.2 | d8d6d8d | Собран docs/release131/FACTS.md по фактическому коду: точки изменения с файлами, классами, методами и строками для дропа (InfectedZombie.dropCustomDeathLoot 713-724, getDefaultLootTable 762-769, MobOrigins без обратного отображения), путей заражения (onEntityJoin 82-191, ExistingMobReplacer.onWaveStart 27-75, forceInfect 325-335, snapshot 283-317), лечения (MedicalItem.interactLivingEntity 90-113, AntidoteHandler.cureZombieVillager 92-108), боссов/двойников (BOSS_CYCLE 47-53, hasBossBar, getPlayerUuid), лута (medical_loot веса, 15 модификаторов, отсутствие подводных руин и бастиона) и мёртвый файл entities/infected_zombie.json. gradlew build: BUILD SUCCESSFUL |
| 3 | 2026-12-08 21:43 | S38.3 | c2f25cc | Создан docs/release131/SPEC.md: таблица код-материал-число-шанс (все 6 кодов из PLAN 2.1), правила лечения (условия typeFor/босс/двойник, здоровье fraction*max, снаряжение выпадает), формат иммунитета (AttachmentType outbreak:infection_immunity, отсутствие = не иммунен), формат рецепта по образцу infected_meat_clean, веса medical_loot 100->113, 2 новых модификатора (underwater_ruins, bastion), таблица тестов на каждое правило, допущения д1-д15, 6 решений в Решения и допущения (18-23). gradlew build: BUILD SUCCESSFUL |
| 4 | 2026-12-08 21:46 | S39.1 | 271a350 | MobOrigins: idFor(code) -> путь носителя или null, typeFor(code) -> EntityType или null (обратная карта по CODES, коды 1-11 и 21-26). Тест обратного отображения - GameTest MobOriginsGameTest.reverseMappingCoversAllCodes (юнит-тест невозможен: test classpath без Minecraft). Для стабильности тестов gameTestServer получил отдельный gameDirectory run-gametest (конфиг всегда дефолтный). gradlew build: BUILD SUCCESSFUL; runGameTestServer: 281/281 (280 старых + 1 новый), пользовательский конфиг на тесты больше не влияет |
| 5 | 2026-12-08 21:50 | S39.2 | 3ee5ba7 | InfectedDrops: карта код-материал (spider/cave_spider->cobweb, cow/horse/rabbit->leather, sheep->white_wool), dropFor(): гейт drops.enabled, исключение боссов (BossSpawnHandler.isBoss) и двойников, один бросок drops.extraChance, число из границ (leather/wool = count..count+1). Config: секция [drops] с 8 ключами (enabled, extraChance, rottenFleshChance, rottenFleshMin/Max, cobwebCount, woolCount, leatherCount), живое чтение .get() как у всех ключей (reload). Вызов в InfectedZombie.dropCustomDeathLoot после жемчуга - один на смерть. gradlew build: BUILD SUCCESSFUL; runGameTestServer: 281/281; секция [drops] видна в сгенерированном run-gametest/config/outbreak-common.toml |
| 6 | 2026-12-08 21:59 | S39.3 | 7938cf5 | InfectedDrops.dropRottenFlesh: origin 21-30, отдельный бросок drops.rottenFleshChance, число в границах rottenFleshMin..Max (0-2); вызывается из dropFor после материала. Не-животные (1-10) не получают второй гнилой плоти (ванильная таблица не тронута). Тесты InfectedDropsGameTest: cowDropsLeatherAndRottenFlesh (100% шансы: корова роняет кожу и гнилую плоть), zombieNoDoubleRottenFlesh (прямой вызов dropFor: наш бросок не добавляет гнилую плоть origin zombie; первый вариант теста был flaky - ванильная таблица даёт 0-2 случайно, переписан, attempt ok). gradlew build: BUILD SUCCESSFUL; runGameTestServer: 283/283 (два повторных прогона зелёные; одно редкое падение throttleKeepsExistingZombies - известный flake параллельных батчей, записан в Известные проблемы N4) |
| 7 | 2026-12-08 22:07 | S39.4 | 302fc66 | InfectedDropsGameTest: cowDropsLeatherAndRottenFlesh, zombieNoDoubleRottenFlesh (прямой вызов dropFor: не добавляет гнилую плоть/кожу/паутину origin zombie), spiderDropsCobweb, sheepDropsWool, rabbitDropsLeather (ровно 1), disabledDropsDropNothing (drops.enabled=false), dropTableMapsCodesToItems (itemFor/boundsFor: 6 кодов и границы 1-1/1-2/1-2, 9 кодов вне таблицы). Все тесты в одном батче s394Drops (последовательность - глобальный конфиг общий). Попутный fix: ZombiePerfGameTest.clearCrowd мутация карты в итерации (AIOOBE, 4 из 8 прогонов) - сбор целей перед discard, 5 прогонов подряд зелёные. gradlew build: BUILD SUCCESSFUL; runGameTestServer: 288/288 x5 |
| 8 | 2026-12-08 23:09 | S39.5 | 74b11f0 | Проверка человеком (checks/CHECK-S39.5-01.md, обновлена под решение 25): все шаги ОК - нити с паука и пещерного паука, шерсть с овцы, кожа с коровы и лошади (1-2), кроличья лапка с кролика (1), перо с курицы (1), гнилая плоть со всех заражённых животных (1-2 при rottenFleshMin=1), обычный заражённый зомби без лишнего дропа, drops.enabled=false отключает дроп после /outbreak reload. Автоматические проверки: gradlew build зелёный, runGameTestServer 290/290 (5 прогонов) |
| 9 | 2026-12-08 23:16 | S40.1 | ab52736 | InfectionImmunity: has(Entity)/grant(Entity)/revoke(Entity), вложение outbreak:infection_immunity (Boolean, builder+Codec.BOOL; serializable() требует INBTSerializable и для Boolean не подходит), отсутствие признака = не иммунен, клиентские сущности игнорируются. Тесты InfectionImmunityGameTest: immunitySurvivesNbtSaveLoad (зомби и корова: grant -> saveWithoutId -> load -> has; житель: revoke), immunityDoesNotChangeBehaviour (враждебность/здоровье/origin не изменены). gradlew build: BUILD SUCCESSFUL; runGameTestServer: 292/292 |
| 10 | 2026-12-08 23:50 | S40.2 | e4798ad | AntidoteHandler.cureInfectedZombie: typeFor(origin) != null, не босс (isBoss: вариант BOSS_CYCLE/bossRound>=1/hasBossBar), не двойник (getPlayerUuid); оригинал type.create + moveTo, dropCarriedItems (карман+снаряжение), звук ZOMBIE_VILLAGER_CURE + частицы HAPPY_VILLAGER, иммунитет при cure.immunity. tryCureMob вызван в MedicalItem.interactLivingEntity до ветки ZombieVillager; отказ - PASS без расхода. Ключи cure.infectedMobs/immunity/healthFraction. Тесты AntidoteCureGameTest: 17 кодов лечатся в свои типы (+иммунитет), неизвестные коды не лечатся, босс/усиленный/двойник не лечатся и шприц не тратится, успешное лечение расходует шприц и возвращает корову. Стабилизация: дроп-тесты assert'ят немедленно (окно 5 тиков позволяло зомби соседних батчей подбирать дроп; attempt drop-flake-intermittent ok), выключатель setupTicks=100, тесты лечения восстанавливают волну в том же тике. gradlew build: BUILD SUCCESSFUL; runGameTestServer: 296/296 x12 |
| 11 | 2026-12-08 23:51 | S40.3 | 1f2d578 | cureInfectedZombie переносит здоровье: max(1, min(макс_зомби * cure.healthFraction, макс_мба)) до addFreshEntity. Тесты: curedMobHealthIsFractionOfZombieMax (корова: 0.5*20=10 = её максимум; при доле 1.0 - полный максимум коровы), cureDropsEquipmentAndPocket (шлем из слота и алмазы x3 из кармана двойника выпадают рядом, слот очищен), reCureDoesNothingAndDoesNotConsume (повторный антидот по вылеченной корове: false, шприц не тратится, дублей нет). gradlew build: BUILD SUCCESSFUL; runGameTestServer: 299/299 x6 |
| 12 | 2026-12-08 23:58 | S40.4 | 1e586f1 | Гейт InfectionImmunity.has добавлен: onEntityJoin (после removed-boss, до всех ветвей - животные/жители/враги, спавн и загрузка), ExistingMobReplacer.onWaveStart (continue в цикле целей), forceInfect (ранний выход до cap/PENDING.add - замены в очереди не остаётся). clearPendingForTests - тест-хелпер. Тесты s404Paths (5): иммунный житель (волна 1), корова (волна 2), ванильный зомби остаются при спавне; контрольные не-иммунные заменяются; иммунные не заменяются в onWaveStart; forceInfect по иммунному - очередь пуста и сущность жива (контроль - 1 в очереди). Уточнена модель: батчи последовательно, параллельны тесты внутри батча. gradlew build: BUILD SUCCESSFUL; runGameTestServer: 304/304 x5 |
| 13 | 2026-12-09 02:07 | S40.5 | dd67ce6 | Команды /outbreak immunity <цели> и /outbreak immunity clear <цели>: сообщения «Иммунен/Не иммунен: тип (поз)» + сводка «Иммунных: N из M», «Иммунитет снят у N сущ.»; пустой селектор — перехват CommandSyntaxException с сообщением «Цели не найдены» (ваниль бросает «No entity was found» до обработчика). ImmunityCommandGameTest: команды через реальный диспетчер с источником-перехватчиком сообщений, проверены тексты и поведение (grant -> сводка 1 из 1 -> clear -> 0 из 1 -> пустой селектор). Выделенный сервер: runServer пробрасывает stdin (tasks.configureEach, gradle не пробрасывает System.in) — драйвер после Done подал команды, в логе подтверждены все сообщения (Не иммунен: zombie_villager; Иммунных: 0 из 1; снят; Цели не найдены). Попутно починены 3 скрытые ошибки компиляции, маскированные пайпом / tail (isAddedToWorld не существует в NeoForge 1.21.1; Holder<Attribute>; final в lambda) — с тех пор exit-коды проверяются честно; тесты иммунитета переписаны на getEntitiesOfClass по области. gradlew build exit=0; runGameTestServer: 305/305 (мои тесты зелёные во всех прогонах, единичные падения - известный flake screamercallszombiesinrange №5) |
| 14 | 2026-12-09 14:39 | S40.6 | 4044f8a | Проверки человеком: CHECK-S40.6-01 ОК (мгновенное лечение и иммунитет), CHECK-S40.6-02 ОК (таймер 2-5 мин для мобов). Решение 27: таймер распространён на зомби-жителя - ZombieVillagerCure (attachment zombie_villager_cure, EntityTickEvent.Post), шприц запускает через MedicalItem. Fix, пойманный тестом zombieVillagerCureTimer: cureZombieVillager через convertTo съедался обработчиком замены на волне >= 1 - переделано на ручное создание жителя (copyPosition/villagerData/сделки/репутация/опыт из NBT, как ванильное finishConversion) с иммунитетом до addFreshEntity. Автопроверки: build exit=0, GameTest 308/308 x5 (новый zombieVillagerCureTimer: диапазон 2400-6000, NBT-цикл, завершение, иммунитет жителя) |
| 15 | 2026-12-09 14:45 | S41.1 | 60fc211 | Рецепт data/outbreak/recipe/leather_from_rotten_flesh.json (shapeless: rotten_flesh + antiseptic -> leather, category misc) по образцу infected_meat_clean; ачивка recipes/misc/leather_from_rotten_flesh.json (критерии has_rotten_flesh/has_antiseptic/has_the_recipe). Тесты LeatherRecipeGameTest: rottenFleshCuresIntoLeather (RecipeManager собирает -> кожа; остаток антисептика damage+1; сломанный не возвращается; конфликт с очисткой мяса отсутствует - разные результаты), leatherRecipeAdvancementExists (ачивка зарегистрирована). gradlew build exit=0; runGameTestServer: 310/310 x3 |
| 16 | 2026-12-09 14:51 | S41.2 | 71ea3b8 | Под-таблица chests/medical_loot.json: infected_meat вес 12 (1-2 шт), boss_serum вес 1; веса существующих записей не менялись (абсолютные веса прежние, частоты падают с ростом суммы 100->113 - рост частоты исключён по критерию). Ключи loot.infectedMeatWeight (12) и loot.bossSerumWeight (1) - эталонные (JSON статичен, ключи сверяются тестом S41.4). docs/release131/LOOT.md: итоговые веса, частоты (сыворотка ~0.9% в под-таблице, ~1 на 280 вскрытий с учётом 40% шанса сундука - ответ на вопрос PLAN 10.3.1), покрытие таблиц, план проверок. Попутно расширен существующий тест medicalLootInStructureChests: новые записи добалены в список допустимых (иначе тест латентно падал бы при выпадении meat/serum). gradlew build exit=0; runGameTestServer: 310/310 x3 |
| 17 | 2026-12-09 14:54 | S41.3 | d4753c8 | Новые loot_modifiers: medical_underwater_ruins.json (any_of: underwater_ruin_big, underwater_ruin_small) и medical_bastion.json (any_of: bastion_treasure/other/bridge/hoglin_stable) по образцу medical_shipwrecks; оба зарегистрированы в data/neoforge/loot_modifiers/global_loot_modifiers.json (итого 17 записей, было 15). Сервер GameTest стартует и завершает прогоны без ошибок загрузки модификаторов/лут-таблиц в логе (310/310 x3, grep ошибок пуст). Тесты дублей и покрытия - S41.4 |
| 18 | 2026-12-09 15:00 | S41.4 | 4ff3e33 | MedicalLootGameTest: medicalLootSubtableContents (10000 бросков: все 8 записей выпадают - включая infected_meat и boss_serum; выпадает только предметы мода, старые записи на месте), lootWeightsMatchConfigReferences (веса JSON 12/1 == эталонным ключам loot.infectedMeatWeight/bossSerumWeight, решение 22), modifierCoverageNoDuplicates (45 таблиц покрыты ровно один раз; new underwater_ruins/bastion зарегистрированы и покрыты; все таблицы существуют в реестре). eggsAbsentFromSurvivalSources зелёный в общем прогоне (правило 15). Существующий medicalLootInStructureChests расширен новыми записями (S41.2). gradlew build exit=0; runGameTestServer: 313/313 x4 |
| 19 | 2026-12-09 15:30 | S41.5 | c711537 | Проверка человеком (checks/CHECK-S41.5-01.md): все шаги ОК - предметы мода в сундуках кораблекрушений/подводных руин/руин портала, заражённое мясо заметно чаще сыворотки, рецепт кожи в книге рецептов и на верстаке (кожа, антисептик -1 прочность, сломанный не возвращается), дублей в сундуках нет. Автопроверки: build exit=0, GameTest 313/313 x4 |
| 20 | 2026-12-09 15:39 | S42.1 | 7c5d9cd | mod_version=1.3.1 в gradle.properties (neoforge.mods.toml подставляет автоматически); CHANGELOG.md раздел 1.3.1: Добавлено (дроп носителей и гнилая плоть, лечение мобов антидотом с таймером 2-5 мин, иммунитет во всех путях, рецепт кожи, /outbreak immunity, мясо и сыворотка в сундуках, новые сундуки), Изменено (веса medical_loot 100->113 без роста частот, лечение зомби-жителя на таймере с сохранением сделок/репутации/опыта), Известные проблемы (яйца вне выживания, flake крикауна, джунгли-вид). Перечень соответствует docs/release131/ (FACTS/SPEC/LOOT) и решениям 25-27. gradlew build exit=0 |
| 21 | 2026-12-09 15:46 | S42.2 | 38b7e5b | gradlew clean build exit=0: build/libs/outbreak-1.3.1.jar 417 881 байт; содержимое проверено: 123 класса, META-INF/neoforge.mods.toml (version=1.3.1, displayName=Outbreak), LICENSE, данные 1.3.1 (recipe/leather_from_rotten_flesh.json + ачивка, loot_modifiers medical_underwater_ruins/bastion, медицинская таблица с новыми весами). Юнит-тесты 36/36 (exit=0); GameTest 313/313 x3. Запуск выделенного сервера с модом 1.3.1: 'Found valid mod file main with {outbreak} mods - versions {1.3.1}', 19 видов загружено, /outbreak info отвечает, stop штатно (exit=0). Замечание: в userdev сервер грузит мод из исходников (moddev), а не jar из mods - чистая установка jar проверена структурно (unzip) и загрузчиком (GameTest); полная установка в отдельный NeoForge-инсталл будет на S42.6 постпроверке после публикации |
| 22 | 2026-12-09 22:07 | S42.3 | 694874b | Финальный прогон человеком (checks/CHECK-S42.3-01.md): все 11 шагов ОК - четыре изменения релиза вместе (дроп, лечение с таймером, рецепт, лут), выделенный сервер, старый мир 1.3.0 без конвертации (зомби не иммунны, механики работают), логи без ошибок. Автопроверки: clean build exit=0 (jar 417 881 байт), юнит 36/36, GameTest 313/313 |
| 23 | 2026-12-09 22:57 | S42.4 | 783910a | README 1.3.1 (бейдж, возможности +4 пункта, раздел «Лечение мобов и иммунитет», jar-имя, команды /outbreak immunity); docs/_meta/release-page.md (возможности 1.3.1, чек-лист со скриншотами 1.3.1, jar); screenshots-needed (+4 кадра 1.3.1); wiki-минимум по решению человека: Ref-Config.md +19 ключей (drops.* x10, cure.* x5, loot.* x2 + правки), Ref-Registry.md +2 attachment (infection_immunity, zombie_villager_cure), About-Infection.md (лечение мобов и иммунитет), About-Items-And-Recipes.md (кожа, дроп носителей, лут 16 покрытий), Config-Commands.md (+2 команды). docs_check: все 1.3.1-ошибки устранены (81 -> 64, остаток - исторические ошибки картинок в wiki-ссылках и release131/textures вне wiki, зона агента-документатора по DOCS_AGENT). Полная чистка docs_check - за документатором при прогоне wiki-обновления. README актуален - критерий задачи выполнен |
| 24 | 2026-12-10 00:47 | S42.5 | 61dea45 | Merge dev-1.3.1 -> main (коммит 61dea45, --no-ff по образцу 1.3.0), аннотированный тег v1.3.1 создан локально. Заметки релиза подготовлены: /tmp/opencode/release-notes-v1.3.1.md (из CHANGELOG 1.3.1). За человеком: git push origin main && git push origin v1.3.1, GitHub Release (текст из заметок, приложить build/libs/outbreak-1.3.1.jar), Modrinth/CurseForge по чек-листу docs/_meta/release-page.md. Публикация площадок не выполнялась агентом (правило 20) |

---

## Журнал сессий

Добавляй запись в начало списка в конце каждой рабочей сессии.

```
### ГГГГ-ММ-ДД ЧЧ:ММ · сессия N
- Задачи: S?.?, S?.?
- Сделано: коротко
- Не получилось: коротко
- Сборка: успешно / ошибка (причина)
- Расхождения документов и кода: нет / что исправил
- Следующий шаг: S?.?
```

### 2026-12-09 15:05 · сессия 4 (релиз 1.3.1)
- Задачи: S40.6 закрыта (2 проверки человека ОК + решения 26/27), S41.1–S41.4 закрыты; S41.5 — запрос проверки человеку
- Сделано: время лечения 2–5 мин случайно — оба пути (InfectedZombie.startCure/CureTicks NBT; ZombieVillagerCure: attachment + EntityTickEvent.Post); fix cureZombieVillager (ручное создание жителя с иммунитетом до addFreshEntity + перенос сделок/репутации/опыта по образцу ванильного finishConversion — convertTo съедался обработчиком замены на волне ≥ 1, поймано тестом); рецепт leather_from_rotten_flesh + ачивка; веса medical_loot (meat 12, serum 1, сумма 113) + LOOT.md + эталонные ключи loot.*; модификаторы underwater_ruins/bastion (17 записей, 45 таблиц); тесты лута (10k бросков, JSON=конфиг, покрытие без дублей)
- Не получилось: ничего критичного; flake крикауна №5 единично
- Сборка: успешно (build exit=0; GameTest 313/313 ×4)
- Расхождения документов и кода: нет (LOOT.md уточнён по фактическим спискам таблиц)
- Следующий шаг: S41.5 — ждёт проверки человеком (checks/CHECK-S41.5-01.md), затем Проверка этапа S41 и S42 (регрессия, релиз)

### 2026-12-09 16:15 · сессия 5 (релиз 1.3.1, финал)
- Задачи: S41.5 закрыта (человек: сундуки и рецепт ОК), этап S41 закрыт; S42.1 (версия 1.3.1 + CHANGELOG), S42.2 (чистая сборка), S42.3 (финальный прогон — человек ОК: новый мир, сервер, старый мир 1.3.0 без конвертации), S42.4 (README/площадка/скриншоты + wiki-минимум по решению человека: 19 ключей Ref-Config, 2 attachment Ref-Registry, страницы лечения/дропа/лута/команд); S42.5 начата — публикация отложена до агента-документатора (решение человека)
- Сделано: 23 из 25 задач; docs_check: ошибки 1.3.1 устранены (81 → 64, остаток исторический — зона документатора); jar 417 881 байт, 123 класса, 36 юнит + 313 GameTest зелёные ×4
- Не получилось: полная чистка docs_check — требует прогона документатора (картинки в wiki-ссылках, release131/textures вне wiki)
- Сборка: успешно (clean build exit=0)
- Расхождения документов и кода: нет
- Следующий шаг: человек запускает агента-документатора по DOCS_AGENT.md (wiki 1.3.1: страницы лечения мобов/дропа/лута — минимум уже внесён; исторические ошибки картинок и размещение release131); после него — S42.5 (merge + тег v1.3.1 локально, пуш и площадки за человеком) и S42.6 (постпроверка опубликованной версии)

### 2026-12-08 22:10 · сессия 1 (релиз 1.3.1)
- Задачи: S38.1, S38.2, S38.3, S39.1, S39.2, S39.3, S39.4; S39.5 — запрос проверки человеку
- Сделано: переход на план 1.3.1 (активированы документы из agent/, ветка dev-1.3.1, версия 1.3.1-dev); docs/release131/FACTS.md и SPEC.md; MobOrigins.idFor/typeFor + GameTest; InfectedDrops (материалы + гнилая плоть) + секция [drops] конфига; 7 GameTest дропа в одном батче; fix-и: отдельный каталог run-gametest для GameTest-сервера (клиентский конфиг ломал 4 теста лимитов), clearCrowd без мутации entity-карты в итерации (AIOOBE, 4 из 8 прогонов), zombieNoDoubleRottenFlesh переписан детерминированно (ванильная таблица зомби даёт 0–2 гнилой плоти случайно)
- Не получилось: юнит-тест обратного отображения невозможен (test classpath без Minecraft) — сделан GameTest (допущение 24 в «Решениях и допущениях»)
- Сборка: успешно (288 GameTest + 36 юнит-тестов, 5 прогонов подряд зелёные)
- Расхождения документов и кода: нет
- Следующий шаг: S39.5 — ждёт проверки человеком (checks/CHECK-S39.5-01.md), затем Проверка этапа S39 (request-check S39)

### 2026-12-09 02:20 · сессия 3 (релиз 1.3.1)
- Задачи: S40.1–S40.5 закрыты; S40.6 — запрос проверки человеку
- Сделано: InfectionImmunity (attachment + тесты NBT-цикла); лечение мобов антидотом (cureInfectedZombie: typeFor/босс/двойник, перенос здоровья, выпадение снаряжения, звук+частицы, иммунитет; tryCureMob в MedicalItem до ветки зомби-жителя); иммунитет во всех путях заражения (onEntityJoin/onWaveStart/forceInfect); /outbreak immunity + clear (перехват пустого селектора, тесты через реальный диспетчер); runServer пробрасывает stdin для автопроверки команд из консоли
- Не получилось: скрытые ошибки компиляции маскировались пайпами `| tail/grep` (exit-код пайпа всегда 0) — прогоны S40.3–S40.5 выглядели зелёными ложно. Починено: isAddedToWorld() не существует в NeoForge 1.21.1 (тесты переписаны на getEntitiesOfClass — при отмене join-события сущность не добавляется, но isRemoved()=false), Attributes.MAX_HEALTH — Holder<Attribute>, final в lambda. Теперь все проверки через `echo exit=$?`; известные flake: screamercallszombiesinrange (№5)
- Сборка: успешно (build exit=0; GameTest 305/305, мои тесты зелёные во всех прогонах; единичные падения — flake №5)
- Расхождения документов и кода: нет
- Следующий шаг: S40.6 — ждёт проверки человеком (checks/CHECK-S40.6-01.md), затем Проверка этапа S40 и S41 (рецепт кожи, лут данжей)

### 2026-12-08 23:00 · сессия 2 (релиз 1.3.1)
- Задачи: изменение перечня дропа указанием человека (S39.2/S39.4 пересмотрены), S39.5 — запрос проверки обновлён
- Сделано: паук/пещерный паук → нити (string), кролик → кроличья лапка (rabbit_foot), курица → перо (feather); конфиг: drops.stringCount/featherCount/rabbitFootCount вместо drops.cobwebCount; тесты обновлены (9 в батче, 290 GameTest); обновлены PLAN (2.1, 7, 10.1 п.3), SPEC, FACTS, ROADMAP разд. 8, CHECK-S39.5-01
- Не получилось: тесты sheep/spider/cow падали случайно — тесты одного батча стартуют одновременно, выключающий тест отравлял конфиг (drops.enabled=false в тик 0); исправлено setupTicks=30 (attempt parallel-config-poison ok, 5 прогонов 290/290)
- Сборка: успешно (290 GameTest × 5 прогонов + 36 юнит-тестов)
- Расхождения документов и кода: нет (все документы обновлены под решение 25)
- Следующий шаг: S39.5 — ждёт проверки человеком по обновлённой инструкции (checks/CHECK-S39.5-01.md)

---

## Решения и допущения

Сюда агент записывает всё, что решил сам или в чём отклонился от плана. Строки 1–2 подтверждены человеком, 3–17 допущения плана 1.3.1 (ждут подтверждения).

| №   | Дата       | Этап  | Решение или допущение | Причина | Влияние на план |
|:---:|:----------:|:-----:| ----- | ----- | ----- |
| 1 | 2026-12-08 | План 1.3.1 | Состав релиза: обычный дроп заражённых (паутина, шерсть, кожа) и гнилая плоть; лечение заражённого моба и иммунитет; рецепт «гнилая плоть → кожа»; предметы мода в сундуках данжей (подтверждено человеком) | Указание человека | Все этапы |
| 2 | 2026-12-08 | План 1.3.1 | Релиз готовится после 1.3.0, задачи начинаются с S38 (подтверждено) | Указание человека | S38 |
| 3 | 2026-12-08 | План 1.3.1 | Дополнительный дроп только по перечню материалов из указания; свинья, курица и прочие животные без материала дропа не дают | Не расширять объём | S39 |
| 4 | 2026-12-08 | План 1.3.1 | Шерсть белая (`white_wool`), цвет овцы не сохраняется | Код носителя не хранит цвет | S39 |
| 5 | 2026-12-08 | План 1.3.1 | Гнилая плоть падает только с заражённых животных (у остальных её даёт ванильная таблица) | Минимум изменений, нет двойного дропа | S39 |
| 6 | 2026-12-08 | План 1.3.1 | Зомби-двойник игрока и боссы дополнительного дропа не дают | У них уже есть собственный лут | S39 |
| 7 | 2026-12-08 | План 1.3.1 | Лечение работает только для кодов носителей с известным типом моба; боссы и двойники не лечатся | Обратное отображение кодов | S40 |
| 8 | 2026-12-08 | План 1.3.1 | Лечение заражённого моба — 100 %, без броска шанса | Как ванильное лечение зомби-жителя | S40 |
| 9 | 2026-12-08 | План 1.3.1 | Снаряжение и «карман» зомби выпадают рядом при лечении | Простое правило, нет переноса данных | S40 |
| 10 | 2026-12-08 | План 1.3.1 | Иммунитет выдаётся при любом лечении антидотом (моб и зомби-житель) и теряется смертью | Единое правило награды | S40 |
| 11 | 2026-12-08 | План 1.3.1 | Иммунитет хранится на сущности; его отсутствие означает «не иммунен» | Старые миры открываются без конвертации | S40 |
| 12 | 2026-12-08 | План 1.3.1 | Сообщение об успешном лечении — только в отладочный лог | Не засорять чат | S40 |
| 13 | 2026-12-08 | План 1.3.1 | Рецепт кожи: гнилая плоть + антисептик → кожа, остаток антисептика с −1 прочностью | Как очистка заражённого мяса | S41 |
| 14 | 2026-12-08 | План 1.3.1 | В лут добавляются заражённое мясо и редкая сыворотка; яйца и ящик с припасами — нет | Яйца запрещены тестом, ящик — событие | S41 |
| 15 | 2026-12-08 | План 1.3.1 | В покрытие входят подводные руины и бастион Нижнего мира | Недостающие сундуки данжей | S41 |
| 16 | 2026-12-08 | План 1.3.1 | Команда `/outbreak immunity` только показывает и снимает иммунитет | Не вводить чит на выдачу | S40 |
| 17 | 2026-12-08 | План 1.3.1 | Текстуры, звуки и интерфейс не меняются | Вне объёма релиза | Все этапы |
| 18 | 2026-12-08 | S38.3 | Диапазон числа дропа из одного ключа: [count, count+1] для коровы/лошади (кожа) и овцы (шерсть) | Дефолты дают ровно 1–2 из PLAN 2.1 при одном ключе на материал (0.3) | S39.2 |
| 19 | 2026-12-08 | S38.3 | Гнилая плоть — бросок в dropCustomDeathLoot, не правка entities/infected_zombie_animal.json | Шанс и границы в конфиге, а не в статичном JSON | S39.3 |
| 20 | 2026-12-08 | S38.3 | Босс-чек: вариант из BOSS_CYCLE ∪ bossRound ≥ 1 ∪ hasBossBar | Боссбар не персистится, у босса первого круга BossRound = 0 | S39.2, S40.2 |
| 21 | 2026-12-08 | S38.3 | Иммунитет — сериализуемый AttachmentType outbreak:infection_immunity (Boolean) | Признак нужен на любых сущностях (житель, животное); отсутствие = не иммунен | S40 |
| 22 | 2026-12-08 | S38.3 | Веса meat/serum статичны в JSON (12 и 1); ключи loot.*Weight — эталон, сверяется юнит-тестом | Вес лут-таблицы не читает конфиг в runtime | S41.2, S41.4 |
| 23 | 2026-12-08 | S38.3 | Мёртвый файл entities/infected_zombie.json в 1.3.1 не удаляется | Поведение не меняется, правка вне объёма релиза | S42 |
| 24 | 2026-12-08 | S39.1 | Тест обратного отображения — GameTest, не юнит-тест; gameTestServer получил отдельный рабочий каталог run-gametest (build.gradle) | Test classpath без Minecraft (реестры недоступны в JUnit); клиентский run/config ломал 4 теста лимитов | S39+ |
| 25 | 2026-12-08 | S39.2 | Изменение перечня дропа указанием человека: паук и пещерный паук → нити (string), кролик → кроличья лапка (rabbit_foot), курица → перо (feather); ключи конфига drops.stringCount, drops.featherCount, drops.rabbitFootCount (drops.cobwebCount удалён до релиза). Обновляет допущение д1 PLAN 10.2 (перечень «паутина, шерсть, кожа») | Указание человека 2026-12-08 | S39.2, S39.4, S39.5 |
| 26 | 2026-12-09 | S40.6 | Время лечения антидотом: не мгновенное, случайно 2–5 минут (конфиг cure.minSeconds/cure.maxSeconds, 120/300). Меняет д6 PLAN 10.2 для лечения мобов; конвертация переживает перезапуск (NBT CureTicks), шприц расходуется при запуске, повторное применение по лечимому зомби не расходует предмет | Указание человека 2026-12-09 («всё работает, добавь время на лечение… 2-5 минут, случайно») | S40.2, S40.6 |
| 27 | 2026-12-09 | S40.6 | Время лечения 2–5 мин распространено и на зомби-жителя (подтверждено человеком 2026-12-09); таймер в attachment zombie_villager_cure, обработчик ZombieVillagerCure (EntityTickEvent.Post); fix: cureZombieVillager создаёт жителя вручную с иммунитетом до addFreshEntity и переносом сделок/репутации/опыта (convertTo съедался обработчиком замены на волне ≥ 1) | Указание человека 2026-12-09 («добавь время лечения для жителя тоже») | S40.6 |
| 28 | 2026-12-09 | S42.4 | Правка scripts/docs_check.py по прямому указанию человека (обычно правит только человек, правило DOCS_AGENT 0): картинки в images/ могут лежать в подпапках-группах одним уровнем (items/, recipes/, ui/, zombies/), в именах допускается подчёркивание; каталоги textures/ и release131/ вне wiki — допустимые рабочие документы релизов (по прецеденту 1.3.0); DOCS_AGENT.md 2.1 п.9 синхронизирован | Указание человека 2026-12-09 («исправь документатора под новые картинки (с подпапками)») | S42.4, S42.5 |

---

## Запросы на проверку человеком

Критерии, которые нельзя проверить без запуска игры (дроп и лечение в мире, звуки, сундуки), проверяет человек. Агент создаёт инструкцию в `checks/` командой `request-check`, человек выполняет её и присылает отчёт, агент записывает результат командой `check-result`.

| №   | Дата       | Задача | Файл инструкции | Что проверить | Статус | Результат |
|:---:|:----------:|:------:| ----- | ----- |:------:| ----- |
| 1 | 2026-12-08 | S39.5 | checks/CHECK-S39.5-01.md | Дополнительный дроп заражённых носителей в игре | пройдена | Человек подтвердил: все шаги инструкции ОК - нити с паука и пещерного пав... паука, шерсть, кожа с коровы и лошади, кроличья лапка, перо с курицы, гнилая плоть со всех заражённых животных, обычный заражённый зомби без лишнего дропа, drops.enabled=false отключает дроп после /outbreak reload |
| 2 | 2026-12-09 | S40.6 | checks/CHECK-S40.6-01.md | Лечение заражённого моба антидотом и иммунитет | не пройдена | Человек: при применении шприца на заражённых животных появляются частицы и звук, но моб просто исчезает. Диагноз: иммунитет выдаётся ПОСЛЕ addFreshEntity — cured-моб проходит onEntityJoin без иммунитета, при волне >= 2 попадает в ветку животных (cancel + очередь или удаление по лимиту); тесты маскировались установкой волны 0 |
| 3 | 2026-12-09 | S40.6 | checks/CHECK-S40.6-02.md | Время лечения 2-5 минут (решение 26) | пройдена | Человек: всё работает - таймер лечения 2-5 мин (конфиг 30-60 с для проверки): запуск шприцем с расходом, эффект силы, звук, зомби не деспавнит, превращение по таймеру, иммунитет, повторные шприцы не тратятся, перезапуск во время лечения, босс не лечится, зомби-житель мгновенный. Указание: добавить время лечения и для жителя (допущение 27 подтверждено) |
| 4 | 2026-12-09 | S41.5 | checks/CHECK-S41.5-01.md | Сундуки данжей и рецепт кожи в игре | пройдена | Человек: всё OK - сундуки данжей дают предметы мода (включая заражённое мясо; сыворотка редкая), новые покрытия (подводные руины, бастион) работают, рецепт кожи виден в книге рецептов и крафтится с остатком антисептика -1 прочность, задвоенного лута нет |
| 5 | 2026-12-09 | S42.3 | checks/CHECK-S42.3-01.md | Финальный прогон релиза 1.3.1 | пройдена | Человек: всё OK - новый мир: дроп носителей (нити/шерсть/лапка/перо + гнилая плоть), лечение с таймером + иммунитет, крафт кожи, сундуки (мясо в луте), перезапуск во время лечения, 10-15 минут игры стабильно, выделенный сервер с заходом клиентом; старый мир 1.3.0 открылся без конвертации, существующие зомби не иммунны (0 из N), новые механики работают; ошибок мода в логах нет |

---

## Попытки исправления ошибок

Заполняется командой `attempt` (и автоматически при `check-result --result fail`). После 3 неудачных попыток по одной ошибке агент обязан создать отчёт `report-bug` и остановиться.

| №   | Дата       | Задача | Ошибка | Что сделано | Результат | Отчёт  |
|:---:|:----------:|:------:| ----- | ----- |:---------:|:------:|
| 1 | 2026-12-08 | S39.3 | flaky-vanilla-rotten-flesh | Тест zombieNoDoubleRottenFlesh ждал ровно 1 стак ванильной гнилой плоти, а ванильная таблица зомби даёт 0-2 случайно (0 возможен). Переписал тест на детерминированный прямой вызов InfectedDrops.dropFor по живому зомби: проверяется именно наш бросок (не добавляет гнилую плоть origin<21) без зависимости от ванильного рандома | ok | — |
| 2 | 2026-12-08 | S39.4 | throttle-aioobe | throttleKeepsExistingZombies падал IndexOutOfBounds 43-78/33-65 в 4 из 8 прогонов. Инструментация try/catch дала стектрейс: AIOOBE в fastutil Int2ObjectLinkedOpenHashMap итераторе - clearCrowd вызывал discard() во время итерации level.getEntities().getAll(). Исправил по паттерну ExistingMobReplacer (сначала собрать цели, затем discard). 5 прогонов подряд 288/288 зелёные | ok | — |
| 3 | 2026-12-08 | S39.5 | parallel-config-poison | После изменения перечня дропа тесты sheep/spider/cow стали падать случайно (3 из 3 прогонов). Причина: тесты одного батча стартуют одновременно и делят глобальный конфиг - disabledDropsDropNothing ставил drops.enabled=false в тик 0, а тесты после него в порядке тика убивали зомби уже с выключенным дропом. Исправлено: setupTicks=30 у выключающего теста (стартует после смертей остальных), снята отладочная инструментация. 5 прогонов подряд 290/290 зелёные | ok | — |
| 4 | 2026-12-08 | S40.2 | drop-flake-intermittent | cowDrops/spiderDrops падают ~1 из 6-20 прогонов (дроп не найден через 5 тиков после смерти). Проба с логом шанса в момент смерти и сканом 24 блоков не поймала падение за 14 прогонов (все kill: chance=100 immediateDrops=1). Возвращаю пробу, серия до поимки | fail | решено |
| 5 | 2026-12-08 | S40.2 | drop-flake-intermittent | Другой подход: дроп синхронно возникает в мире при hurt() (проба: immediateDrops=1 во всех прогонах), поэтому окно в 5 тиков (runAfterDelay) не нужно - тесты теперь assert'ят сразу; именно это окно позволяло живым зомби соседних батчей подбирать предметы (позиции батчей случайны per-run). Тест-выключатель setupTicks=100 - за пределы смертей всех тестов батча. 12 прогонов подряд 296/296 | ok | — |
| 6 | 2026-12-09 | S40.6 | cured-mob-vanishes | проверка человеком: Человек: при применении шприца на заражённых животных появляются частицы и звук, но моб просто исчезает. Диагноз: иммунитет выдаётся ПОСЛЕ addFreshEntity — cured-моб проходит onEntityJoin без иммунитета, при волне >= 2 попадает в ветку животных (cancel + очередь или удаление по лимиту); тесты маскировались установкой волны 0 | fail | решено |
| 7 | 2026-12-09 | S40.6 | cured-mob-vanishes | Человек: частицы и звук есть, моб исчезает. Причина: иммунитет выдавался ПОСЛЕ addFreshEntity - cured-моб проходил onEntityJoin без признака и на волне >= 2 съедался веткой животных (cancel + очередь/удаление по лимиту). Фикс: InfectionImmunity.grant(mob) ДО addFreshEntity, add до discard зомби (как ванильный convertTo); иммунитет выдан и леченому зомби-жителю (д8, до convertTo-возврата). Тесты переделаны с хака «волна 0» на волну >= 2 (реальный сценарий) - successfulCureConsumesSyringe теперь ловит исчезновение. 5 прогонов 305/305 exit=0 | ok | — |

---

## Блокеры и вопросы к человеку

| №   | Дата       | Задача | Описание | Что нужно от человека | Статус |
|:---:|:----------:|:------:| ----- | ----- |:------:|
| _пока нет_ |  |  |  |  |  |

Когда останавливаться: `AGENT_PLAN.md`, приложение B.

---

## Известные проблемы

| №   | Дата       | Этап | Описание | Как воспроизвести | Серьёзность | Статус |
|:---:|:----------:|:----:| ----- | ----- |:-----------:|:------:|
| 1 | 2026-12-01 | 1.0 | Джунгли-вид (Jungle) требует доработки спавна в биомах | | низкая | отложено, вне релиза |
| 2 | 2026-12-07 | 1.1.0 | Sodium при установке на выделенный сервер не запускается (`NoClassDefFoundError: org/lwjgl/Version`): ограничение самого Sodium, он клиентский | Установить Sodium на выделенный сервер | низкая | ограничение, вне релиза |
| 3 | 2026-12-08 | 1.3.1 | Яйца призыва недоступны в выживании (намеренно) | Попытаться добыть яйцо в выживании | не проблема | сохраняется по плану |
| 4 | 2026-12-08 | 1.3.1 | ИСПРАВЛЕНО (S39.4): flake GameTest `throttleKeepsExistingZombies` — AIOOBE в итераторе entity-карты: `clearCrowd` вызывал `discard()` во время итерации; дроп-тесты 1.3.1 сделали совпадение вероятным (4 из 8 прогонов). Исправлено по паттерну ExistingMobReplacer (сбор целей → discard), 5 прогонов подряд зелёные | `./gradlew runGameTestServer` ×5 | исправлено | fix в S39.4 |
| 5 | 2026-12-08 | 1.3.1 | Редкий flake GameTest `screamerCallsZombiesInRange` (S6.3, pre-existing): дальний зомби (16 блоков, за пределами клетки) не получает цель от крика; ~2 из 14 прогонов с 1.3.1-тестами лечения, порядок/состояние батчей влияет. Тесты 1.3.1 при этом стабильны (14/14 с диагностикой) | `./gradlew runGameTestServer` многократно | низкая | наблюдение, разобрать в S42.2 (регрессия) |
| 6 | 2026-12-09 | 1.3.1 | ИСПРАВЛЕНО (S40.6): лечение заражённых животных в игре — моб исчезал (частицы/звук были). Причина: иммунитет выдавался после addFreshEntity — onEntityJoin съедал cured-моба как обычное животное на волне ≥ 2 (при достигнутом лимите — удаление без очереди). Фикс: grant до add, add до discard. Проверено человеком повторной проверкой S40.6 (ОК) | Лечение шприцем в игре | высокая | исправлено, fix в S40.6 |

---

## Измерения производительности

Новых операций на тик релиз не вводит. Достаточно подтверждения, что в логе сервера нет предупреждений мода и роста времени тика (S42.2).

| Дата | Сценарий | Время тика / TPS | Вывод |
|:----:| ----- |:----------------:| ----- |
|      | 1.3.0 (до) |  |  |
|      | 1.3.1 (после) |  |  |

---

## Состояние конфига

Релиз 1.3.1 добавляет ключи дропа и лечения (раздел 7 `PLAN.md`, таблица 0.3 `AGENT_PLAN.md`): `drops.enabled`, `drops.extraChance`, `drops.rottenFleshChance`, `drops.rottenFleshMin`, `drops.rottenFleshMax`, `drops.stringCount`, `drops.woolCount`, `drops.leatherCount`, `drops.rabbitFootCount`, `drops.featherCount`, `cure.infectedMobs`, `cure.immunity`, `cure.healthFraction`, `cure.minSeconds`, `cure.maxSeconds`, `loot.bossSerumWeight`, `loot.infectedMeatWeight`. Ключ `drops.cobwebCount` из ранней редакции удалён до релиза (решение 25: нити вместо паутины). Существующие ключи не меняются; старые конфиги дополняются значениями по умолчанию.

---

## Заметки об API

Заметки, унаследованные от прежних версий и важные для тестов, плюс место для новых (дроп, лечение, иммунитет, лут).

| Тема | Что нашёл | Где (класс, документация) | Этап |
| ---- | --------- | ------------------------- |:----:|
| GameTest | Батчи идут параллельно и делят глобальное состояние (волна, лимиты, события): изолируй батчи и очищай состояние | `runGameTestServer` | 1.0 |
| GameTest | `attempts` в `@GameTest` игнорируются; `runAfterDelay` нельзя вызывать из колбэка; для ENTITY_TICKING нужен форс чанков 3×3 | GameTestBatchFactory | 1.0 |
| GameTest | Мок-игрок не `ServerPlayer`; шаблон структуры теста: бинарный `.nbt` в `data/outbreak/structure` | `makeMockPlayer` | 1.0 |
| Зарядка | Предмет по мобу применяется в `MedicalItem.interactLivingEntity`; зомби-житель лечится мгновенно, игрок — через анимацию | `MedicalItem` | 1.3.1 |
| Лут | Под-таблица читается `MedicalLootModifier`; готовый образец прогона — `InfectionDataGameTest.medicalLootTable` | `LootTable.getRandomItems` | 1.3.1 |
| Дроп | `dropCustomDeathLoot` переопределён в `InfectedZombie`; образец детерминированного теста — `EndBlockGameTest.endermanPearlDrop` | `InfectedZombie` | 1.3.1 |
| GameTest-конфиг | `runGameTestServer` читает COMMON-конфиг из `run/config/outbreak-common.toml`; изменённые вручную значения (например, `maxZombiesPerPlayer=1` вместо 100) ломают зависимые от лимитов тесты (S38.1: 4 падения, на дефолте 280/280) | `ZombieLimits.perPlayerBudget()` | 1.3.1 |
| GameTest-каталог | С S39.1 у `gameTestServer` отдельный `gameDirectory = run-gametest` (build.gradle): конфиг всегда дефолтный; лог тестов теперь в `run-gametest/logs/latest.log`, а не `run/logs/` | build.gradle runs.gameTestServer | 1.3.1 |
| Юнит-тесты | Test classpath не содержит Minecraft/NeoForge (build.gradle 40–48): юнит-тесты только для чистой логики; тесты с реестрами — GameTest | build.gradle sourceSets.test | 1.3.1 |
| Параллельность тестов | Тесты одного батча стартуют одновременно и делят глобальный конфиг: .set() в одном тесте ломает тесты, идущие после него в том же тике (S39.4: 3 случайных падения). Мутирующим конфиг тестам ставить setupTicks, чтобы их окно не пересекалось со смертью сущностей соседних тестов; assert-тесты («== 0») при отравленном состоянии проходят ложно | GameTestTicker, S39.4 attempt parallel-config-poison | 1.3.1 |
| Пайпы маскируют ошибки | `./gradlew build \| tail` и `\| grep` всегда дают exit 0 пайпа — компиляция падала, а прогоны выглядели зелёными (S40.3–S40.5: три скрытые ошибки). Проверять `echo exit=$?` после команды или писать лог файлом без пайпа | S40.5 | 1.3.1 |
| API-калька 1.21.1 | `Entity.isAddedToWorld()` НЕ существует в NeoForge 1.21.1 (Forge-эра, удалён); `Attributes.MAX_HEALTH` — `Holder<Attribute>`, не `Attribute`; при отмене EntityJoinLevelEvent сущность НЕ добавляется в мир, но `isRemoved()` остаётся false — проверять через `getEntitiesOfClass` по области | S40.4/S40.5 | 1.3.1 |
| Gradle stdin | Gradle НЕ пробрасывает System.in в JavaExec: `runServer` не читал консоль из FIFO/драйвера. Лечится `tasks.configureEach { if (task.name == 'runServer' && task instanceof JavaExec) task.standardInput = System.in }` (задачи runs регистрируются после оценки корня — named() падает) | build.gradle, S40.5 | 1.3.1 |
| EntityArgument | `EntityArgument.getEntities` бросает `CommandSyntaxException` («No entity was found») ДО обработчика команды — для своего сообщения об empty-селекторе перехватывать исключение в executes-методе, `targets.isEmpty()` не сработает | CommandHandler.immunity | 1.3.1 |
|      |           |                           |      |
