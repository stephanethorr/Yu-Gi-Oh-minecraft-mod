#!/bin/bash
# Tests Java purs sans Gradle : JDK 25 + JUnit console, compile engine+core+tests (~10 s).
# Linux (cloud) : apt-get install -y openjdk-25-jdk-headless junit5. Windows (Git Bash) : jars pris seuls dans ~/.m2 (sinon YGO_GSON / YGO_JUNIT)
#   (mvn dependency:get -Dartifact=org.junit.platform:junit-platform-console-standalone:1.13.4 les met dans ~/.m2).
# Usage : tools/local-test.sh --select-class com.ygocraft.core.AstBatchJTest [--details=tree]   (ou --scan-classpath : tout, ~15-25 min)
R="$(cd "$(dirname "$0")/.." && { pwd -W 2>/dev/null || pwd; })"; O="${YGO_OUT:-$R/build/local-test}"
M=~/.m2/repository; GV=2.13.1; GJ=$M/com/google/code/gson/gson/$GV/gson-$GV.jar   # Gson de Gradle (2.10) trop vieux pour RarityDataTest
[ -z "$YGO_GSON" ] && ! ls $M/com/google/code/gson/gson/*/gson-2*[0-9].jar >/dev/null 2>&1 && mkdir -p "${GJ%/*}" && curl -sfo "$GJ" https://repo1.maven.org/maven2/com/google/code/gson/gson/$GV/gson-$GV.jar
G="${YGO_GSON:-$(ls /opt/gradle-*/lib/gson-*.jar $M/com/google/code/gson/gson/*/gson-2*[0-9].jar 2>/dev/null | sort -V | tail -1)}"
J="${YGO_JUNIT:-$(ls /usr/share/java/junit-platform-console-standalone.jar $M/org/junit/platform/junit-platform-console-standalone/*/*.jar 2>/dev/null | head -1)}"
S=':'; [[ "$OSTYPE" == msys* || "$OSTYPE" == cygwin* ]] && { S=';'; G=$(cygpath -m "$G"); J=$(cygpath -m "$J"); }
rm -rf "$O"; mkdir -p "$O/main" "$O/test"
find "$R"/engine/src/main "$R"/core/src/main -name '*.java' > "$O/main.txt"; find "$R"/engine/src/test "$R"/core/src/test -name '*.java' > "$O/test.txt"
javac --release 25 -nowarn -encoding UTF-8 -cp "$G" -d "$O/main" @"$O/main.txt" 2>&1 | grep -v 'Picked\|^Note:'
javac --release 25 -nowarn -encoding UTF-8 -cp "$G$S$J$S$O/main" -d "$O/test" @"$O/test.txt" 2>&1 | grep -v 'Picked\|^Note:'
cd "$R/core" && java -Dfile.encoding=UTF-8 -cp "$O/main$S$O/test$S$G$S$J" org.junit.platform.console.ConsoleLauncher --disable-banner --details=summary "$@" 2>&1 | grep -v 'Picked\|WARNING\|deprecated\|Please use'
