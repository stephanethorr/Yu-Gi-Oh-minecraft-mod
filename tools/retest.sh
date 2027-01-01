#!/bin/bash
# Relance des classes de test sans tout recompiler (hors Gradle) : ne compile que les .java modifiés depuis le dernier passage.
# Usage : tools/retest.sh --select-class com.ygocraft.core.ShviGTest [--details=tree]
# Après une signature ou une constante changée, une suppression ou un changement de branche : tools/comp.sh puis relancer.
cd "$(dirname "$0")/.." || exit 1; R=$PWD; O=build/comp
[ -d /usr/lib/jvm/java-25-openjdk-amd64 ] && PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH
[ -d $O/t ] || tools/comp.sh || exit 1
G=$(tools/gson.sh); J=/usr/share/java/junit-platform-console-standalone.jar; S=$O/stamp; [ -f $S ] || S=$O/m
touch $O/next
for p in "m engine/src/main core/src/main" "t engine/src/test core/src/test"; do
    read -r out dirs <<< "$p"
    changed=$(find $dirs -name '*.java' -newer $S)
    [ -z "$changed" ] || javac --release 25 -nowarn -encoding UTF-8 -cp "$G:$J:$O/m:$O/t" -d $O/$out $changed || exit 1
done
mv $O/next $O/stamp
cd core && java -Xss4m -cp "$G:$J:$R/$O/m:$R/$O/t:src/test/resources" org.junit.platform.console.ConsoleLauncher execute --disable-banner --details=summary "$@"
