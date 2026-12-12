#!/bin/bash
set -eu
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
for test in tests/*.cpp; do
    echo "$test"
    g++ -std=c++17 -O2 -Iinclude src/*.cpp "$test" -o "$out/check"
    "$out/check"
done
jdk=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
echo "Android PCM and replay"
g++ -std=c++17 -O2 -Iinclude -I"$jdk/include" -I"$jdk/include/linux" src/*.cpp test_android.cpp -o "$out/check"
"$out/check"
echo "Android setup and recovery"
cd ..
"$jdk/bin/javac" -d "$out" mic/tests/setup/*.java Android/app/src/main/java/com/dishii/soh/AssetCopyUtil.java
"$jdk/bin/java" -ea -cp "$out" com.dishii.soh.SetupTest "$out"
