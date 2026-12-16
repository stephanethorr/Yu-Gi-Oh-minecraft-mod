#!/bin/bash
# Tests Java purs sans Gradle (session cloud) : JDK 25 + JUnit via apt, compile engine+core+tests en ~9 s.
# Installation une fois : apt-get update && apt-get install -y openjdk-25-jdk-headless junit5
# Usage : tools/local-test.sh --select-class com.ygocraft.core.AstBatchJTest [--details=tree]   (ou --scan-classpath : tout, ~15-25 min)
R="$(cd "$(dirname "$0")/.." && pwd)"; O="${YGO_OUT:-/tmp/ygo-out}"
G=$(ls /opt/gradle-*/lib/gson-*.jar | head -1); J=/usr/share/java/junit-platform-console-standalone.jar
rm -rf "$O"; mkdir -p "$O/main" "$O/test"
javac --release 25 -nowarn -cp "$G" -d "$O/main" $(find "$R"/engine/src/main "$R"/core/src/main -name '*.java') 2>&1 | grep -v Picked
javac --release 25 -nowarn -cp "$G:$J:$O/main" -d "$O/test" $(find "$R"/engine/src/test "$R"/core/src/test -name '*.java') 2>&1 | grep -v Picked
cd "$R/core" && java -cp "$O/main:$O/test:$G:$J" org.junit.platform.console.ConsoleLauncher --disable-banner --details=summary "$@" 2>&1 | grep -v 'Picked\|WARNING\|deprecated\|Please use'
