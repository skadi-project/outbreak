# Подготовка окружения для разработки модов NeoForge 1.21.1 в VS Code

> **Проект Outbreak 1.5.0.** Minecraft 1.21.1, NeoForge 21.1.268, Java 21, Gradle wrapper 9.2.1 (скачивается сам). Актуальные версии — в `gradle.properties`; сборка — `./gradlew clean build`, тесты — `./gradlew test` (36 юнит-тестов) и `./gradlew runGameTestServer` (469 GameTest, сервер без экрана). Инструкция ниже универсальна для модов NeoForge 1.21.1 в VS Code.

Пошаговая инструкция «с нуля»: от установки Java до первого запуска мода в игре. Подходит для Windows, macOS и Linux (Ubuntu/Debian и Arch); отличия отмечены отдельно.

> **Важно.** Разработчики NeoForge чаще всего используют IntelliJ IDEA: ModDevGradle сам создаёт для неё готовые конфигурации запуска и отладки. VS Code тоже полностью рабочий вариант для написания кода, сборки и запуска через Gradle, и эта инструкция написана именно под него. Единственное место, где VS Code менее удобен, это отладка с точками останова (см. раздел 10).

## 1. Что понадобится: общий список

| Что                              | Зачем                                | Версия                                         |
| -------------------------------- | ------------------------------------ | ---------------------------------------------- |
| JDK (Java Development Kit)       | Компиляция и запуск мода             | **21** (обязательно, 17 и 25 не подойдут)      |
| Git                              | Скачивание шаблонов, контроль версий | любая свежая                                   |
| Visual Studio Code               | Редактор кода                        | последняя                                      |
| Extension Pack for Java          | Поддержка Java в VS Code             | последняя                                      |
| Gradle for Java                  | Работа с Gradle-проектом из VS Code  | входит в Extension Pack                        |
| Minecraft Java Edition + лаунчер | Проверка мода в реальной игре        | 1.21.1                                         |
| NeoForge                         | Загрузчик модов                      | 21.1.268 (в проекте; подходит 21.1.x)          |
| ModDevGradle                     | Gradle-плагин для сборки             | версия из шаблона MDK                          |
| Gradle                           | Система сборки                       | wrapper 9.2.1 (скачивается сам)                |

Gradle, ModDevGradle, NeoForge и сам код Minecraft вручную ставить не нужно: проект скачает их при первой сборке. Вам нужно установить только JDK, Git, VS Code и расширения. Fabric API для NeoForge не нужен и не используется.

## 2. Установка JDK 21

Minecraft 1.21.1 работает на Java 21, поэтому мод тоже собирается JDK 21. Нужен именно JDK (а не JRE), потому что в нём есть компилятор `javac`.

**Windows**

1. Откройте сайт adoptium.net и скачайте установщик **Temurin 21 (JDK)** в формате `.msi`.
2. При установке на шаге «Custom Setup» включите пункты **Add to PATH** и **Set JAVA\_HOME variable**.
3. Завершите установку.

**macOS**

```bash
brew install --cask temurin@21
```

**Linux: Ubuntu/Debian**

```bash
sudo apt install openjdk-21-jdk
```

Если пакета нет в вашем репозитории, установите Temurin 21 из репозитория Adoptium или через SDKMAN:

```bash
curl -s "https://get.sdkman.io" | bash
sdk install java 21-tem
```

**Linux: Arch**

```bash
sudo pacman -S jdk21-openjdk
```

На Arch может быть установлено несколько версий Java. Проверьте и переключите активную:

```bash
archlinux-java status
sudo archlinux-java set java-21-openjdk
```

**Проверка.** Откройте новый терминал и выполните:

```bash
java -version
javac -version
```

Обе команды должны показать версию 21.x. Если показывается другая версия, значит в `PATH` стоит другая Java: удалите её или поставьте JDK 21 первой в `PATH`.

## 3. Установка Git

- **Windows:** скачайте установщик с git-scm.com, все параметры можно оставить по умолчанию.
- **macOS:** `brew install git` (или выполните `git --version`, система сама предложит установить).
- **Ubuntu/Debian:** `sudo apt install git`.
- **Arch:** `sudo pacman -S git`.

Проверка: `git --version`.

## 4. Установка Visual Studio Code

Скачайте VS Code с code.visualstudio.com (или через пакетный менеджер: `winget install Microsoft.VisualStudioCode`, `brew install --cask visual-studio-code`). Установите и запустите.

**Arch:** ставьте официальную сборку Microsoft из AUR (пакет `visual-studio-code-bin`). Сборка `code` из репозиториев Arch использует каталог расширений Open VSX, и часть расширений Microsoft (например, отладчик Java) там может отсутствовать.

## 5. Расширения VS Code

Откройте панель расширений (`Ctrl+Shift+X`) и установите:

**Обязательные**

1. **Extension Pack for Java** (издатель Microsoft). Это набор расширений: Language Support for Java от Red Hat, Debugger for Java, Test Runner for Java, Maven for Java, Project Manager for Java и Gradle for Java.
2. **Gradle for Java** (издатель Microsoft). Обычно уже входит в пакет, но проверьте, что он установлен: он показывает задачи Gradle в боковой панели.

**Рекомендуемые**

- **Error Lens**: подсвечивает ошибки прямо в строке кода.
- **GitLens**: удобная работа с историей Git.
- **TOML Language Support** (например, Even Better TOML): подсветка и проверка файлов `neoforge.mods.toml` и конфигов.
- **Material Icon Theme**: понятные иконки файлов (по желанию).

Примечание: популярный плагин **Minecraft Development** существует только для IntelliJ IDEA. В VS Code аналога нет, поэтому шаблон проекта берётся готовый (см. раздел 7), а подсказки по событиям и регистрации придётся искать в документации NeoForge.

## 6. Minecraft и NeoForge для проверки в реальной игре

Для разработки это не обязательно: задача `runClient` запускает игру прямо из проекта в тестовом режиме без входа в аккаунт. Но чтобы проверить готовый `.jar` как обычный игрок, установите:

1. **Лаунчер Minecraft** (Java Edition) и запустите версию **1.21.1** хотя бы один раз.
2. **Установщик NeoForge** с neoforged.net: выберите Minecraft 1.21.1 и версию 21.1.x (последнюю стабильную), запустите скачанный `.jar` и выберите «Install client». В лаунчере появится профиль NeoForge.
3. Запускайте игру с этим профилем.

Для проверки на сервере тем же установщиком выберите «Install server» и запустите сгенерированный скрипт запуска.

Папка `mods` находится здесь: `%appdata%\.minecraft\mods` (Windows), `~/Library/Application Support/minecraft/mods` (macOS), `~/.minecraft/mods` (Linux). Если папки нет, создайте её.

## 7. Создание проекта

Проще всего взять готовый шаблон MDK (Mod Development Kit) от NeoForged:

1. Откройте на GitHub репозиторий `neoforged/MDK`. Нужен шаблон именно под Minecraft **1.21.1**: выберите ветку или релиз, соответствующий 1.21.1, либо скачайте MDK для 1.21.1 со страницы загрузок на neoforged.net. Основная ветка шаблона может быть под более новую версию игры.
2. Нажмите **Use this template** (создаст ваш репозиторий) или скачайте архив и распакуйте в папку без кириллицы и пробелов в пути (например `C:\dev\outbreak` или `~/dev/outbreak`).
3. Откройте `gradle.properties` и заполните поля: версия Minecraft (`1.21.1`), версия NeoForge (`21.1.x`), **Mod ID** (строчными латинскими буквами, без пробелов, например `outbreak`), название, группа и версия мода. Проверьте, что версии NeoForge и Minecraft согласованы.
4. Переименуйте пакет и главный класс под свой мод.

### Что внутри проекта

```
outbreak/
├── build.gradle                 # настройки сборки (плагин ModDevGradle)
├── gradle.properties            # версии Minecraft, NeoForge, данные мода
├── settings.gradle
├── gradlew / gradlew.bat        # запуск Gradle без отдельной установки
└── src/main/
    ├── java/com/yourname/outbreak/   # код мода (главный класс с @Mod)
    ├── templates/META-INF/neoforge.mods.toml   # описание мода (заполняется из gradle.properties)
    └── resources/
        └── assets/outbreak/     # текстуры, модели, звуки, переводы
```

Положение файла `neoforge.mods.toml` зависит от версии шаблона: в современных шаблонах он лежит в `src/main/templates/META-INF/` и подставляет значения из `gradle.properties`, в старых в `src/main/resources/META-INF/`. В нём указываются загрузчик `javafml`, зависимость от NeoForge и версия Minecraft.

В файле `build.gradle` должны быть: плагин `net.neoforged.moddev` и Java 21. Если вы используете шаблон MDK, это уже настроено.

## 8. Открытие проекта в VS Code

1. В VS Code выберите **File → Open Folder** и откройте папку проекта (ту, где лежит `build.gradle`).
2. Согласитесь доверять папке (Trust).
3. Расширение Java начнёт импорт Gradle-проекта. Это занимает несколько минут: скачиваются Gradle, ModDevGradle, NeoForge и Minecraft. Если импорт не стартовал в течение примерно 30 секунд, откройте файл `build.gradle`.
4. Следите за прогрессом в правом нижнем углу окна. Когда импорт закончится, появится автодополнение для кода игры.

### Указание JDK 21 в настройках

Если VS Code использует не ту Java, откройте `Ctrl+Shift+P`, затем **Preferences: Open User Settings (JSON)** и добавьте (пути замените на свои).

**Windows**

```json
{
  "java.jdt.ls.java.home": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.5.11-hotspot",
  "java.import.gradle.java.home": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.5.11-hotspot",
  "java.configuration.runtimes": [
    {
      "name": "JavaSE-21",
      "path": "C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.5.11-hotspot",
      "default": true
    }
  ]
}
```

**Arch Linux**

```json
{
  "java.jdt.ls.java.home": "/usr/lib/jvm/java-21-openjdk",
  "java.import.gradle.java.home": "/usr/lib/jvm/java-21-openjdk",
  "java.configuration.runtimes": [
    {
      "name": "JavaSE-21",
      "path": "/usr/lib/jvm/java-21-openjdk",
      "default": true
    }
  ]
}
```

**Ubuntu/Debian**

```json
{
  "java.jdt.ls.java.home": "/usr/lib/jvm/java-21-openjdk-amd64",
  "java.import.gradle.java.home": "/usr/lib/jvm/java-21-openjdk-amd64",
  "java.configuration.runtimes": [
    {
      "name": "JavaSE-21",
      "path": "/usr/lib/jvm/java-21-openjdk-amd64",
      "default": true
    }
  ]
}
```

На macOS путь будет вида `/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home`, при установке через SDKMAN: `/home/ВАШ_ПОЛЬЗОВАТЕЛЬ/.sdkman/candidates/java/21-tem`. В JSON нельзя использовать `~`, пишите полный путь. Точные имена папок проверьте командами `ls /usr/lib/jvm` (Linux) или `/usr/libexec/java_home -V` (macOS). Версию Windows-пути (`21.0.5.11`) замените на установленную.

После изменения перезапустите окно VS Code (`Ctrl+Shift+P` → **Developer: Reload Window**).

## 9. Исходный код Minecraft для навигации

В проектах на ModDevGradle отдельная команда генерации исходников не нужна: Minecraft и NeoForge подключаются как зависимости, и классы доступны сразу после синхронизации Gradle. Имена классов и методов используются официальные (Mojang mappings).

Если подсказок нет или классы Minecraft не находятся:

```bash
./gradlew --refresh-dependencies
```

(в Windows PowerShell: `.\gradlew.bat --refresh-dependencies`). Затем откройте `build.gradle` и нажмите `Shift+Alt+U`, чтобы обновить Java-проект. Теперь классы Minecraft можно искать через `Ctrl+P`, поставив в начале запроса `#`.

VS Code показывает исходники игры, декомпилируя классы на лету, поэтому имена параметров методов могут выглядеть как `p_123456_`. Это нормально. Читаемые имена параметров даёт необязательная подсистема **Parchment**: её можно подключить в `build.gradle` по инструкции из документации NeoForge (docs.neoforged.net).

## 10. Запуск и отладка

**Запуск клиента из терминала:**

```bash
./gradlew runClient
```

Откроется Minecraft с вашим модом (без входа в аккаунт). Для проверки серверной части используйте `./gradlew runServer` (при первом запуске примите EULA в файле `eula.txt` в папке запуска).

Другие полезные задачи:

| Команда                       | Что делает                                            |
| ----------------------------- | ----------------------------------------------------- |
| `./gradlew runClient`         | Запуск клиента с модом                                |
| `./gradlew runServer`         | Запуск выделенного сервера с модом                    |
| `./gradlew runGameTestServer` | Запуск тестов GameTest                                |
| `./gradlew runData`           | Генерация данных (datagen), если проект её использует (в Outbreak не используется) |
| `./gradlew build`             | Сборка готового мода                                  |
| `./gradlew clean`             | Очистка результатов сборки                            |

Игровые файлы запуска (миры, логи, `latest.log`) лежат в папке запуска внутри проекта (в шаблоне это `run`). При проблемах смотрите `logs/latest.log` и `crash-reports` там.

Задачи Gradle также доступны в боковой панели Gradle в VS Code: **Tasks** → группа, которую создаёт ModDevGradle.

**Отладка.** Полноценная отладка с точками останова для запуска игры через Gradle в VS Code требует ручной настройки и может не заработать с первого раза. Если не получилось, пользуйтесь логами, выводом в консоль и GameTest. Если отладка с breakpoints для вас важна, удобнее для этого IntelliJ IDEA: ModDevGradle сам создаёт готовые конфигурации запуска для неё.

**Сборка готового мода:**

```bash
./gradlew build
```

Готовый файл появится в `build/libs/` (в Outbreak 1.5.0 — `outbreak-1.5.0.jar`). Нужен файл без суффикса `-sources`. Его кладите в папку `mods`.

## 11. Дополнительные программы для разработки

- **Blockbench** (blockbench.net): бесплатный редактор 3D-моделей для блоков, предметов и мобов.
- **Графический редактор** для текстур: Aseprite, GIMP, Krita или Paint.NET.
- **Документация NeoForge** (docs.neoforged.net): официальные руководства по блокам, предметам, событиям, командам, сети и конфигам. Выбирайте версию документации **1.21.1**.
- **Modrinth / CurseForge**: для публикации мода и скачивания зависимостей. При скачивании чужих модов выбирайте загрузчик NeoForge и Minecraft 1.21.1.
- **JEI** и **Jade** (по желанию): удобны при тестировании предметов и рецептов в игре.
- Экран настроек мода в игре у NeoForge встроенный: отдельные Mod Menu и Cloth Config (они для Fabric) не нужны.

## 12. Частые проблемы

| Проблема                                                         | Решение                                                                                                     |
| ---------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------- |
| `Unsupported class file major version` или «требуется Java 21»   | Gradle запущен не на JDK 21. Проверьте `java -version` и настройки из раздела 8                             |
| На Arch `java -version` показывает не 21                         | Выполните `archlinux-java status` и `sudo archlinux-java set java-21-openjdk`                               |
| Импорт Gradle «завис»                                            | Подождите (первый раз это долго), затем **Java: Clean Java Language Server Workspace** через `Ctrl+Shift+P` |
| Нет автодополнения для классов Minecraft                         | Выполните `./gradlew --refresh-dependencies`, затем `Shift+Alt+U` на `build.gradle`                         |
| Ошибки после смены версий в `gradle.properties`                  | Выполните `./gradlew --stop`, затем `./gradlew clean --refresh-dependencies` и повторите сборку             |
| Игра пишет, что мод требует другую версию NeoForge или Minecraft | Сверьте версии в `neoforge.mods.toml` и `gradle.properties` с установленными                                |
| Игра не находит мод                                              | Проверьте, что в `mods` лежит нужный `.jar`, запущен профиль NeoForge и версия Minecraft 1.21.1             |
| Путь проекта содержит кириллицу или пробелы                      | Перенесите проект в простой путь вроде `C:\dev\outbreak` или `~/dev/outbreak`                               |
| Мод для Fabric не подключается                                   | Это нормально: моды Fabric несовместимы с NeoForge, нужны сборки под NeoForge 1.21.1                        |
| Мод для NeoForge другой версии Minecraft не подключается         | Это нормально: нужны сборки именно под 1.21.1 (21.1.x)                                                      |
| Сервер не стартует из-за EULA                                    | Откройте `eula.txt` в папке запуска и поставьте `eula=true`                                                 |

## 13. Итоговый чек-лист

- [x] `java -version` и `javac -version` показывают 21.x
- [x] `git --version` работает
- [x] VS Code установлен, стоят Extension Pack for Java и Gradle for Java
- [x] Проект создан из шаблона MDK для Minecraft 1.21.1 и открыт в VS Code
- [x] Импорт Gradle завершился без ошибок
- [x] Классы Minecraft находятся через `Ctrl+P` с `#`
- [x] `./gradlew runClient` запускает игру с вашим модом
- [x] `./gradlew runServer` запускает сервер с вашим модом
- [x] `./gradlew build` создаёт `.jar` в `build/libs/`

Когда все пункты отмечены, окружение готово. В проекте Outbreak дальше смотрите [Начало работы для разработчика](../wiki/Dev-Getting-Started.md), [структуру проекта](../wiki/Dev-Project-Structure.md) и активный план `agent/AGENT_PLANv1_5_0.md`.
