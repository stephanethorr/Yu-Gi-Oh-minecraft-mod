#!/bin/bash
# Tests Java purs sans Gradle : JDK 25 + JUnit console, compile engine+core+tests (~10 s).
# Linux (cloud) : apt-get install -y openjdk-25-jdk-headless junit5. Windows (Git Bash) : YGO_GSON=<gson.jar> YGO_JUNIT=<junit-platform-console-standalone.jar>
#   (mvn dependency:get -Dartifact=org.junit.platform:junit-platform-console-standalone:1.13.4 les met dans ~/.m2).
# Usage : tools/local-test.sh --select-class com.ygocraft.core.AstBatchJTest [--details=tree]   (ou --scan-classpath : tout, ~15-25 min)
R="$(cd "$(dirname "$0")/.." && { pwd -W 2>/dev/null || pwd; })"; O="${YGO_OUT:-$R/build/local-test}"
G="${YGO_GSON:-$(ls /opt/gradle-*/lib/gson-*.jar 2>/dev/null | head -1)}"; J="${YGO_JUNIT:-/usr/share/java/junit-platform-console-standalone.jar}"
S=':'; [[ "$OSTYPE" == msys* || "$OSTYPE" == cygwin* ]] && S=';'
rm -rf "$O"; mkdir -p "$O/main" "$O/test"
find "$R"/engine/src/main "$R"/core/src/main -name '*.java' > "$O/main.txt"; find "$R"/engine/src/test "$R"/core/src/test -name '*.java' > "$O/test.txt"
javac --release 25 -nowarn -encoding UTF-8 -cp "$G" -d "$O/main" @"$O/main.txt" 2>&1 | grep -v 'Picked\|^Note:'
javac --release 25 -nowarn -encoding UTF-8 -cp "$G$S$J$S$O/main" -d "$O/test" @"$O/test.txt" 2>&1 | grep -v 'Picked\|^Note:'
cd "$R/core" && java -Dfile.encoding=UTF-8 -cp "$O/main$S$O/test$S$G$S$J" org.junit.platform.console.ConsoleLauncher --disable-banner --details=summary "$@" 2>&1 | grep -v 'Picked\|WARNING\|deprecated\|Please use'
