#!/bin/bash
# Compile engine + core + leurs tests, sans les lancer (~30 s) : à lancer après chaque fusion de lot.
cd "$(dirname "$0")/.." || exit 1; O=build/comp; rm -rf $O; mkdir -p $O/m $O/t
[ -d /usr/lib/jvm/java-25-openjdk-amd64 ] && PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH
G=$(ls /opt/apache-maven-*/lib/gson-2*.jar /opt/gradle-*/lib/gson-2*.jar ~/.m2/repository/com/google/code/gson/gson/*/gson-2*.jar 2>/dev/null | tail -1); J=/usr/share/java/junit-platform-console-standalone.jar
set -o pipefail
javac --release 25 -nowarn -encoding UTF-8 -cp "$G" -d $O/m $(find engine/src/main core/src/main -name '*.java') 2>&1 | { grep -v 'Picked\|^Note' || true; } &&
javac --release 25 -nowarn -encoding UTF-8 -cp "$G:$J:$O/m" -d $O/t $(find engine/src/test core/src/test -name '*.java') 2>&1 | { grep -v 'Picked\|^Note' || true; } && echo compile OK
