#!/usr/bin/env bash
# Сборка app.jar без систем сборки: kotlinc + jar.
# Требуется: JDK (java, jar), kotlinc, curl (для скачивания kotlinx-cli).
set -euo pipefail
cd "$(dirname "$0")"

CLI_VERSION="0.3.6"
CLI_JAR="lib/kotlinx-cli-jvm-${CLI_VERSION}.jar"
CLI_URL="https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-cli-jvm/${CLI_VERSION}/kotlinx-cli-jvm-${CLI_VERSION}.jar"

mkdir -p lib
if [ ! -f "$CLI_JAR" ]; then
    echo "Скачиваю kotlinx-cli..."
    curl -fL -o "$CLI_JAR" "$CLI_URL"
fi

rm -rf build app.jar
mkdir -p build/cli

# 1. Компиляция вместе с рантаймом Kotlin
kotlinc src/Main.kt -cp "$CLI_JAR" -include-runtime -d app.jar

# 2. Добавляем классы kotlinx-cli в app.jar, чтобы запускать через java -jar
(cd build/cli && jar xf "../../$CLI_JAR")
rm -rf build/cli/META-INF
jar uf app.jar -C build/cli .

rm -rf build
echo "Готово: app.jar"
