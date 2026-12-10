# 4. План интеграции SonarCloud

> Примечание: в 2025 году SonarCloud частично переименован в **SonarQube Cloud**; названия
> экранов и некоторых GitHub Actions могли измениться. Перед началом сверяйтесь с актуальной
> документацией SonarQube Cloud / SonarCloud.

## 4.1. Цели
- Автоматический анализ качества кода Kotlin при каждом pull request.
- Контроль багов, уязвимостей, code smells, дублирования (Quality Gate).
- Соблюдение ограничения: **без Gradle/Maven**, только `.sh`-скрипты.

## 4.2. Выбор способа анализа

| Способ | Плюсы | Минусы | Решение |
|--------|-------|--------|---------|
| Automatic Analysis (SonarCloud сам анализирует репозиторий) | Нет CI, настраивается за минуты | Нет покрытия тестами, нет контроля над сборкой | Допустим как быстрый старт |
| CI-based analysis (sonar-scanner в GitHub Actions) | Полный контроль, можно добавить покрытие | Нужен workflow и секрет | **Рекомендуется** |

Для проекта без системы сборки подходит **sonar-scanner CLI**/готовая GitHub Action, а не плагины Gradle/Maven.

## 4.2.1. Для GitVerse
SonarCloud интегрируется напрямую с GitHub, GitLab, Bitbucket и Azure DevOps. Если репозиторий
в GitVerse, варианты: (а) зеркалировать репозиторий на GitHub и анализировать его;
(б) запускать `sonar-scanner` локально/в CI GitVerse с токеном (без декорации PR). Уточните у преподавателя, где обязателен анализ.

## 4.3. Пошаговый план

### Шаг 1. Подготовка репозитория
1. Убедиться, что код находится в основной ветке и сборка проходит (`./build.sh && ./test.sh`).
2. Добавить `.gitignore`: `app.jar`, `build/`, `lib/`, `.scannerwork/`.
3. Убедиться, что в репозитории нет файлов Gradle/Maven.

### Шаг 2. Регистрация и организация
1. Зайти на сайт SonarCloud и авторизоваться через GitHub.
2. Создать организацию (**Import an organization from GitHub**) и выдать приложению SonarCloud доступ к нужному репозиторию.
3. Запомнить **organization key**.

### Шаг 3. Создание проекта
1. **Analyze new project** → выбрать репозиторий.
2. Выбрать, что считается «новым кодом» (рекомендация: _Previous version_ или _Number of days_).
3. Выбрать способ анализа **With GitHub Actions** (CI-based). Если включён Automatic Analysis, отключить его: _Administration → Analysis Method_.
4. Записать **project key**.

### Шаг 4. Токен
1. Сгенерировать токен: _My Account → Security → Generate Tokens_.
2. В репозитории GitHub: _Settings → Secrets and variables → Actions → New repository secret_, имя `SONAR_TOKEN`.
3. Токен нигде не хранить в коде.

### Шаг 5. Конфигурация анализатора
Создать `sonar-project.properties` в корне:

```properties
sonar.organization=<organization-key>
sonar.projectKey=<project-key>
sonar.projectName=lab1-resource-access

# Исходники и тесты
sonar.sources=src
sonar.sourceEncoding=UTF-8
# sonar.tests=tests            # если появятся юнит-тесты

# Kotlin не требует бинарников, но при необходимости:
# sonar.java.binaries=build
```

### Шаг 6. Workflow GitHub Actions
Файл `.github/workflows/sonar.yml` (эскиз; версии действий уточнить в документации):

```yaml
name: Sonar
on:
  push:
    branches: [main]
  pull_request:
    types: [opened, synchronize, reopened]

jobs:
  analyze:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0        # полная история для корректного анализа "нового кода"

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17

      - name: Install Kotlin compiler
        run: |
          curl -fL -o kotlin.zip https://github.com/JetBrains/kotlin/releases/download/v2.0.21/kotlin-compiler-2.0.21.zip
          unzip -q kotlin.zip -d "$HOME"
          echo "$HOME/kotlinc/bin" >> "$GITHUB_PATH"

      - name: Build and test
        run: |
          chmod +x build.sh test.sh
          ./build.sh
          ./test.sh

      - name: SonarCloud scan
        uses: SonarSource/sonarqube-scan-action@v5   # ранее: SonarSource/sonarcloud-github-action
        env:
          SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}
```
> Версию Kotlin можно взять ту же, что на машинах студентов. Секрет `SONAR_TOKEN`
> недоступен PR из форков — для PR внутри репозитория всё работает.

### Шаг 7. Quality Gate
1. Использовать встроенный **Sonar way** либо создать собственный.
2. Рекомендуемые условия для нового кода: 0 новых багов, 0 уязвимостей, рейтинг сопровождаемости не хуже A, дублирование < 3 %, Security Hotspots проверены.
3. Покрытие тестами добавить как условие только после шага 9.

### Шаг 8. Защита ветки и PR
1. _Settings → Branches → Branch protection rules_ для основной ветки: требовать PR и проходящий статус **SonarCloud Code Analysis**.
2. Проверить, что в PR появляется комментарий/статус анализа.

### Шаг 9. (Опционально) Покрытие тестами
1. Запускать JVM с JaCoCo-агентом: `java -javaagent:lib/jacocoagent.jar=destfile=jacoco.exec -jar app.jar ...` в `test.sh`.
2. Сформировать XML-отчёт через `jacococli.jar report`.
3. Указать в `sonar-project.properties`: `sonar.coverage.jacoco.xmlReportPaths=jacoco.xml`.
4. После появления юнит-тестов (этап 6 плана рефакторинга) покрытие станет информативным.

### Шаг 10. Разбор первых результатов
1. Открыть дашборд проекта, оценить Issues, Security Hotspots, Duplications.
2. Ожидаемые замечания для текущего кода:
   - слишком высокая когнитивная сложность и размер `run()`;
   - перехват `Throwable` (`catch (e: Throwable)`);
   - «магические» числа в кодах ответа;
   - жёстко заданные тестовые пароли и соли в коде (Security Hotspot / уязвимость «hard-coded credentials»), допустимо для учебного проекта — пометить как _Safe_ с комментарием.
3. Составить задачи на исправление и связать с планом `02-refactoring-plan.md`.

### Шаг 11. Бейдж и документация
1. Добавить бейдж Quality Gate в `readme.md` (ссылка из _Project Information → Badges_).
2. Описать в `readme.md`, как запустить анализ локально (опционально):
   ```bash
   sonar-scanner -Dsonar.token=$SONAR_TOKEN
   ```

## 4.4. Контрольный список
- [ ] Репозиторий подключён к SonarCloud
- [ ] Automatic Analysis отключён (при CI-анализе)
- [ ] Секрет `SONAR_TOKEN` добавлен
- [ ] `sonar-project.properties` в репозитории
- [ ] Workflow собирает проект через `build.sh` (без Gradle/Maven)
- [ ] Quality Gate настроен
- [ ] Статус анализа обязателен для merge
- [ ] Первые замечания разобраны и заведены в план рефакторинга

## 4.5. Риски
| Риск | Решение |
|------|---------|
| В CI нет `kotlinc` | Скачивание релиза Kotlin в workflow (шаг 6) |
| Анализ Kotlin требует JDK | `actions/setup-java` |
| Анализ не видит «новый код» | `fetch-depth: 0` в `checkout` |
| Токен утёк | Хранить только в Secrets, при утечке — отозвать и пересоздать |
| Репозиторий на GitVerse | Зеркало на GitHub или локальный `sonar-scanner` (п. 4.2.1) |
