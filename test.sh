#!/usr/bin/env bash
# По одному кейсу на каждый код ответа (+ запуск без аргументов).
cd "$(dirname "$0")"
[ -f app.jar ] || ./build.sh

passed=0
total=0

check() {
    local name="$1" expected="$2"
    shift 2
    java -jar app.jar "$@" >/dev/null 2>&1
    local code=$?
    total=$((total + 1))
    if [ "$code" -eq "$expected" ]; then
        echo "OK   [$name] ожидался $expected, получен $code"
        passed=$((passed + 1))
    else
        echo "FAIL [$name] ожидался $expected, получен $code"
    fi
}

check "успех"                    0 --login alice --password qwerty --action read    --resource A.B.C --volume 10
check "справка (--help)"         1 --help
check "неверный пароль"          2 --login alice --password wrong  --action read    --resource A.B.C --volume 10
check "неверный логин"           3 --login nobody --password qwerty --action read   --resource A.B.C --volume 10
check "неизвестное действие"     4 --login alice --password qwerty --action delete  --resource A.B.C --volume 10
check "нет доступа"              5 --login bob   --password 12345  --action read    --resource A.B   --volume 10
check "несуществующий ресурс"    6 --login alice --password qwerty --action read    --resource A.Z   --volume 10
check "некорректный формат"      7 --login alice --password qwerty --action read    --resource A.B.C --volume abc
check "превышение объема"        8 --login alice --password qwerty --action read    --resource A.B.C --volume 21
check "неверный запуск (без аргументов)" 1

echo "Итого: $passed/$total"
[ "$passed" -eq "$total" ]
