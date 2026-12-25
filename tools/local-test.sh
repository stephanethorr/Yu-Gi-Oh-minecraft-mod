#!/bin/bash
# Tests Java purs sans Gradle : JDK 25 + JUnit console, compile engine+core+tests (~10 s).
# Linux (cloud) : apt-get install -y openjdk-25-jdk-headless junit5. Windows (Git Bash) : jars pris seuls dans ~/.m2 (sinon YGO_GSON / YGO_JUNIT)
#   (mvn dependency:get -Dartifact=org.junit.platform:junit-platform-console-standalone:1.13.4 les met dans ~/.m2).
# Usage : tools/local-test.sh --select-class com.ygocraft.core.AstBatchJTest [--details=tree]   (ou --scan-classpath : tout, ~15-25 min ;
#   --parallel : tout aussi, une JVM par classe sur tous les cœurs, bien plus rapide)
R="$(cd "$(dirname "$0")/.." && { pwd -W 2>/dev/null || pwd; })"; O="${YGO_OUT:-$R/build/local-test}"
M=~/.m2/repository; GV=2.13.1; GJ=$M/com/google/code/gson/gson/$GV/gson-$GV.jar   # Gson de Gradle (2.10) trop vieux pour RarityDataTest
[ -z "$YGO_GSON" ] && ! ls $M/com/google/code/gson/gson/*/gson-2*[0-9].jar >/dev/null 2>&1 && mkdir -p "${GJ%/*}" && curl -sfo "$GJ" https://repo1.maven.org/maven2/com/google/code/gson/gson/$GV/gson-$GV.jar
G="${YGO_GSON:-$(ls /opt/gradle-*/lib/gson-*.jar /opt/apache-maven-*/lib/gson-2*.jar $M/com/google/code/gson/gson/*/gson-2*[0-9].jar 2>/dev/null | awk -F/ "{print \$NF, \$0}" | sort -V | tail -1 | cut -d" " -f2)}"
J="${YGO_JUNIT:-$(ls /usr/share/java/junit-platform-console-standalone.jar $M/org/junit/platform/junit-platform-console-standalone/*/*.jar 2>/dev/null | head -1)}"
S=':'; [[ "$OSTYPE" == msys* || "$OSTYPE" == cygwin* ]] && { S=';'; G=$(cygpath -m "$G"); J=$(cygpath -m "$J"); }
mkdir -p "$R/build"; D="$O.durations"; cp "$O/durations.txt" "$D" 2>/dev/null || cp "$R/tools/durations.txt" "$D" 2>/dev/null || : > "$D"   # durées du run précédent
rm -rf "$O"; mkdir -p "$O/main" "$O/test"
find "$R"/engine/src/main "$R"/core/src/main -name '*.java' > "$O/main.txt"; find "$R"/engine/src/test "$R"/core/src/test -name '*.java' > "$O/test.txt"
javac --release 25 -nowarn -encoding UTF-8 -cp "$G" -d "$O/main" @"$O/main.txt" 2>&1 | grep -v 'Picked\|^Note:'
javac --release 25 -nowarn -encoding UTF-8 -cp "$G$S$J$S$O/main" -d "$O/test" @"$O/test.txt" 2>&1 | grep -v 'Picked\|^Note:'
cd "$R/core" || exit 1
if [ "$1" = --parallel ]; then   # toute la suite sur tous les cœurs : 36 paquets de classes équilibrés par durée (données et JIT partagés), un fuzz par JVM ; journaux dans $O/logs
  mkdir -p "$O/logs" "$O/xml"; L="$O/logs"; export O S G J L
  one() { n="${1##*.}"; n="${n//[^A-Za-z0-9#]/_}"; java -Dfile.encoding=UTF-8 -Xmx2g -cp "$O/main$S$O/test$S$G$S$J" org.junit.platform.console.ConsoleLauncher --disable-banner --details=summary --reports-dir="$O/xml/$n" $1 > "$L/$n.log" 2>&1 || echo "ÉCHEC $n ($L/$n.log)"; }
  export -f one
  { for f in "$R"/core/src/test/java/com/ygocraft/core/FocusFuzz[0-9]*Test.java; do c="com.ygocraft.core.$(basename "$f" .java)"
      grep -A1 '^ *@Test' "$f" | sed -n 's/.*void \([A-Za-z0-9_]*\)(.*/--select-method='"$c"'#\1/p'; done
    (cd "$O/test" && find . -name '*Test.class' ! -name 'FocusFuzz*Test.class' | sed 's|^\./||;s|/|.|g;s|\.class$||;s|^|--select-class=|') | awk -v F="$D" 'BEGIN {while ((getline l < F) > 0) {split(l, f, " "); d[f[2]] = f[1]}} {c = $0; sub(/.*\./, "", c); print d[c] + 1, $0}' | sort -k1,1rn -k2 \
      | awk '{k = 1; for (i = 2; i <= 36; i++) if (s[i] < s[k]) k = i; s[k] += $1; b[k] = b[k] " " $2} END {for (i in b) print s[i], b[i]}' | sort -rn | cut -d' ' -f2-; } > "$O/jobs.txt"
  tr '\n' '\0' < "$O/jobs.txt" | xargs -0 -P "$(nproc)" -I{} bash -c 'one "$1"' _ {} | tee "$O/failed.txt"
  cat "$O"/xml/*/*.xml | awk -F'"' '/<testcase /{for(i=1;i<NF;i++){if($i~/ classname=$/)c=$(i+1);if($i~/ time=$/)t=$(i+1)} sub(/.*\./,"",c);d[c]+=t} END{for(c in d)printf "%d %s\n",d[c]+.5,c}' | sort -rn > "$O/durations.txt"
  echo "$(wc -l < "$O/jobs.txt") lancements, $(cat "$L"/*.log | sed -n 's/^\[ *\([0-9]*\) tests successful.*/\1/p' | paste -sd+ | bc) tests réussis, $(wc -l < "$O/failed.txt") lancements en échec, ${SECONDS} s"
  echo "Classes les plus lentes (s) :"; head -15 "$O/durations.txt"
  [ ! -s "$O/failed.txt" ]; exit
fi
java -Dfile.encoding=UTF-8 -cp "$O/main$S$O/test$S$G$S$J" org.junit.platform.console.ConsoleLauncher --disable-banner --details=summary "$@" 2>&1 | grep -v 'Picked\|WARNING\|deprecated\|Please use'
