# 3. Чистая архитектура

## 3.1. Принцип

Зависимости направлены **только внутрь**: инфраструктура → адаптеры → приложение → домен.
Внутренние слои ничего не знают о внешних (консоль, kotlinx-cli, способ хранения данных, SHA-256).

```
┌──────────────────────────────────────────────┐
│ Frameworks & Drivers: main, kotlinx-cli,      │
│ InMemory-хранилища, Sha256PasswordHasher      │
│  ┌────────────────────────────────────────┐  │
│  │ Interface Adapters: CLI-парсер,         │  │
│  │ ExitCodeMapper, HelpPrinter             │  │
│  │  ┌──────────────────────────────────┐  │  │
│  │  │ Application: AccessResourceUseCase│  │  │
│  │  │ порты (интерфейсы), проверки      │  │  │
│  │  │  ┌────────────────────────────┐  │  │  │
│  │  │  │ Domain: User, Resource,     │  │  │  │
│  │  │  │ ResourcePath, Action, Volume│  │  │  │
│  │  │  └────────────────────────────┘  │  │  │
│  │  └──────────────────────────────────┘  │  │
│  └────────────────────────────────────────┘  │
└──────────────────────────────────────────────┘
```

## 3.2. Слои приложения

### Слой 1. Домен (Entities)
Бизнес-правила, не зависящие от приложения и технологий.

| Компонент | Описание |
|-----------|----------|
| `Action` | READ, WRITE, EXECUTE |
| `User` | Логин, соль, хэш пароля |
| `ResourcePath` | Value-object: формат (`[A-Za-z0-9_]{1,20}` через точку), `ancestors()` |
| `Volume` | Value-object: неотрицательное целое |
| `Resource` | Путь + максимальный объём |
| `Permission` / `PermissionPolicy` | Правило наследования прав от предков |
| `AccessStatus` | Результат: SUCCESS, WRONG_PASSWORD, WRONG_LOGIN, UNKNOWN_ACTION, NO_ACCESS, NO_RESOURCE, BAD_FORMAT, VOLUME_EXCEEDED (без привязки к числам процесса) |

### Слой 2. Приложение (Use Cases)
Сценарий «запросить доступ к ресурсу» и абстракции, которые он требует.

| Компонент | Описание |
|-----------|----------|
| `AccessResourceUseCase` | Применяет цепочку проверок в заданном порядке |
| `AccessRequest`, `AccessResult` | Входная и выходная модели |
| `AccessCheck` (интерфейс) и реализации | `LoginCheck`, `PasswordCheck`, `ActionCheck`, `FormatCheck`, `ResourceExistsCheck`, `PermissionCheck`, `VolumeLimitCheck` |
| Порты (интерфейсы): `UserRepository`, `ResourceRepository`, `PermissionRepository`, `PasswordHasher` | Контракты для внешнего слоя |

### Слой 3. Интерфейсные адаптеры
Преобразуют данные между внешним миром и use case.

| Компонент | Описание |
|-----------|----------|
| `ArgumentsParser` (интерфейс) | Из `Array<String>` в `ParsedArgs` / ошибка |
| `ExitCodeMapper` | `AccessStatus` → число 0, 2…8; справка → 1 |
| `HelpPrinter` | Формирует и печатает справку |
| `CliController` | Связывает парсер, use case и маппер кода |

### Слой 4. Фреймворки и инфраструктура
| Компонент | Описание |
|-----------|----------|
| `Main.kt` | Composition root: создаёт реализации, внедряет зависимости, вызывает `exitProcess` |
| `KotlinxCliArgumentsParser` | Реализация `ArgumentsParser` на kotlinx-cli |
| `InMemoryUserRepository`, `InMemoryResourceRepository`, `InMemoryPermissionRepository` | Данные, хранящиеся в коде |
| `Sha256PasswordHasher` | Реализация `PasswordHasher` на `java.security.MessageDigest` |
| Скрипты `build.sh`, `run.sh`, `test.sh` | Сборка, запуск, сквозные тесты |

## 3.3. Соответствие текущего кода слоям

| Текущий элемент (`Main.kt`) | Целевой слой | Целевой компонент |
|-----------------------------|--------------|-------------------|
| `enum Action` | Домен | `domain.Action` |
| `class User` | Домен | `domain.User` |
| `RESOURCE_REGEX` | Домен | `domain.ResourcePath` |
| `object Code` | Домен + адаптеры | `AccessStatus` (домен) и `ExitCodeMapper` (адаптер) |
| `hasAccess()` | Домен | `PermissionPolicy` |
| `run()` — проверки | Приложение | `AccessResourceUseCase` + `AccessCheck`-реализации |
| `run()` — разбор аргументов | Адаптеры / инфраструктура | `ArgumentsParser`, `KotlinxCliArgumentsParser` |
| `help()`, `HELP_TEXT` | Адаптеры | `HelpPrinter` |
| `hashPassword()` | Инфраструктура | `Sha256PasswordHasher` (через порт `PasswordHasher`) |
| `users`, `resources`, `permissions` | Инфраструктура | `InMemory*Repository` (через порты) |
| `main()` | Инфраструктура | Composition root |

## 3.4. Целевая структура пакетов

Без систем сборки пакеты — это папки с `.kt`-файлами; `kotlinc` компилирует все сразу.

```
src/
└── lab1/
    ├── domain/
    │   ├── Action.kt
    │   ├── User.kt
    │   ├── ResourcePath.kt
    │   ├── Volume.kt
    │   ├── Resource.kt
    │   ├── PermissionPolicy.kt
    │   └── AccessStatus.kt
    ├── application/
    │   ├── AccessResourceUseCase.kt
    │   ├── AccessRequest.kt
    │   ├── AccessResult.kt
    │   ├── checks/
    │   │   ├── AccessCheck.kt
    │   │   ├── LoginCheck.kt
    │   │   ├── PasswordCheck.kt
    │   │   ├── ActionCheck.kt
    │   │   ├── FormatCheck.kt
    │   │   ├── ResourceExistsCheck.kt
    │   │   ├── PermissionCheck.kt
    │   │   └── VolumeLimitCheck.kt
    │   └── ports/
    │       ├── UserRepository.kt
    │       ├── ResourceRepository.kt
    │       ├── PermissionRepository.kt
    │       └── PasswordHasher.kt
    ├── adapters/
    │   └── cli/
    │       ├── ArgumentsParser.kt
    │       ├── ParsedArgs.kt
    │       ├── CliController.kt
    │       ├── ExitCodeMapper.kt
    │       └── HelpPrinter.kt
    └── infrastructure/
        ├── KotlinxCliArgumentsParser.kt
        ├── Sha256PasswordHasher.kt
        └── inmemory/
            ├── InMemoryUserRepository.kt
            ├── InMemoryResourceRepository.kt
            └── InMemoryPermissionRepository.kt
src/Main.kt                # composition root
```

## 3.4.1. Что нужно вынести в отдельные пакеты

1. **`domain`** — всё, что не зависит от `kotlinx.cli`, `println`, `MessageDigest`.
2. **`application`** — сценарий и порты. Импортирует только `domain`.
3. **`adapters.cli`** — преобразование аргументов и кодов. Импортирует `application`, `domain`.
4. **`infrastructure`** — реализации портов, библиотека kotlinx-cli, `MessageDigest`.
5. **Корень (`Main.kt`)** — единственное место, знающее обо всех слоях.

## 3.5. Абстракции, которые нужно добавить

| Интерфейс | Расположение | Методы (эскиз) | Зачем |
|-----------|--------------|----------------|-------|
| `UserRepository` | `application.ports` | `findByLogin(login): User?` | Источник пользователей |
| `ResourceRepository` | `application.ports` | `findMaxVolume(path): Volume?` | Источник ресурсов и лимитов |
| `PermissionRepository` | `application.ports` | `findPermissions(login): Map<ResourcePath, Set<Action>>` | Источник прав |
| `PasswordHasher` | `application.ports` | `hash(password, salt): ByteArray`, `matches(password, user): Boolean` | Замена алгоритма |
| `AccessCheck` | `application.checks` | `check(request, context): AccessStatus?` | Расширяемая цепочка проверок |
| `ArgumentsParser` | `adapters.cli` | `parse(args): ParseResult` | Изоляция kotlinx-cli |
| `Output` | `adapters.cli` | `print(text)` | Тестируемый вывод справки |

## 3.6. План реструктуризации

| Шаг | Действие | Проверка |
|-----|----------|----------|
| 1 | Создать структуру папок и перенести без изменения логики модель (`Action`, `User`) | `test.sh` 10/10 |
| 2 | Ввести `ResourcePath`, `Volume`, `AccessStatus` | `test.sh` |
| 3 | Определить порты и перенести данные в `InMemory*Repository` | `test.sh` |
| 4 | Вынести `Sha256PasswordHasher` за интерфейс | `test.sh` |
| 5 | Реализовать `AccessCheck`-цепочку и `AccessResourceUseCase` | `test.sh` + юнит-тесты |
| 6 | Вынести CLI: `KotlinxCliArgumentsParser`, `HelpPrinter`, `ExitCodeMapper`, `CliController` | `test.sh` |
| 7 | Сократить `Main.kt` до composition root | `test.sh` |
| 8 | Обновить `build.sh` (`kotlinc $(find src -name '*.kt')`), `readme.md` | сборка с нуля |

Правило проверки зависимостей: в `domain` и `application` не должно быть импортов
`kotlinx.cli.*`, `java.security.*`, `kotlin.system.*`. Это можно контролировать
командой `grep -R "import kotlinx.cli\|import java.security\|exitProcess" src/lab1/domain src/lab1/application`
(результат должен быть пустым) — её можно добавить в CI.

## 3.7. Тестируемость после реструктуризации

| Уровень | Что тестируется | Как |
|---------|-----------------|-----|
| Юнит | `ResourcePath`, `PermissionPolicy`, каждая `AccessCheck` | Без процесса JVM, с фиктивными репозиториями |
| Интеграционный | `AccessResourceUseCase` + `InMemory*Repository` | Запрос → ожидаемый `AccessStatus` |
| Сквозной (e2e) | Весь запуск `java -jar app.jar` | Существующий `test.sh` |

## 3.8. Ожидаемые выгоды и компромиссы

**Выгоды:** замена хранилища (файл/БД) и хэширования без правки бизнес-логики; тестируемость;
понятная точка расширения для новых проверок.

**Компромиссы:** больше файлов и интерфейсов для небольшого приложения; нужно следить,
чтобы абстракции не плодились без необходимости (YAGNI) — вводить только перечисленные в п. 3.5.
