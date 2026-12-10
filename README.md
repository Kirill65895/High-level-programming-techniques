# Лабораторная работа №2 — анализ и план рефакторинга

Авторы: Курашов Кирилл

Рефакторинг в этой работе **не выполняется**: только анализ и планы.
Анализируется проект из `src/Main.kt` (консольное приложение для доступа к ресурсам).

## Содержание
| Файл | Что внутри |
|------|-----------|
| [01-solid-analysis.md](01-solid-analysis.md) | Ревизия кода: нарушения SOLID, места, объяснения, варианты исправления |
| [02-refactoring-plan.md](02-refactoring-plan.md) | Пошаговый план рефакторинга по результатам ревизии |
| [03-clean-architecture.md](03-clean-architecture.md) | Слои, распределение компонентов, план реструктуризации, абстракции |
| [04-sonarcloud-integration.md](04-sonarcloud-integration.md) | Пошаговый план интеграции SonarCloud без систем сборки |

## Порядок сдачи (чек-лист)
1. Добавить преподавателя в соавторы репозитория:
   GitHub — [Winnie-the-Pooh2019](https://github.com/Winnie-the-Pooh2019),
   GitVerse — [NeonBite](https://gitverse.ru/NeonBite)
   (Settings → Collaborators / Участники).
2. Создать отдельную ветку и закоммитить файлы:
   ```bash
   git checkout -b lab2-analysis
   git add docs/
   git commit -m "Lab 2: SOLID analysis, clean architecture and SonarCloud plans"
   git push -u origin lab2-analysis
   ```
3. Открыть pull request `lab2-analysis` → основная ветка.
4. Ссылку на pull request прикрепить в качестве решения.
5. Убедиться, что в репозитории нет Gradle/Maven-файлов (только `.sh`-скрипты).
