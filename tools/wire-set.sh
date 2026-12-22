#!/bin/bash
# Câble une extension importée (données déjà dans mod/.../data) sur le modèle de la précédente :
# <Set>Scripts vide, booster, RealDuel, BuiltinCardScripts, test des bots, test de couverture.
# Usage : tools/wire-set.sh crv tlm "Cybernetic Revolution" 52     (nouvelle, précédente, nom, cartes à scripter)
# Ensuite : fuzz FocusFuzzTest à ajouter avec le 1er lot (il faut une carte scriptée).
set -e; cd "$(dirname "$0")/.."
n=$1; p=$2; name=$3; todo=$4; N=${n^^}; P=${p^^}; Nc=${n^}; Pc=${p^}
E=engine/src/main/java/com/ygocraft/cards; T=core/src/test/java/com/ygocraft/core
mkdir -p $E/$n
sed "s/$p/$n/g; s/$P/$N/g; s/$Pc/$Nc/g; /${Nc}Scripts[A-Z].register(r);/d" $E/$p/${Pc}Scripts.java > $E/$n/${Nc}Scripts.java
sed -i "s|            new Bundled(\"ygocraft:${p}_classic\", \"\([^\"]*\)\"));|            new Bundled(\"ygocraft:${p}_classic\", \"\1\"),\n            new Bundled(\"ygocraft:${n}_classic\", \"$name\"));|" core/src/main/java/com/ygocraft/core/booster/SealedBoosters.java
reg="com.ygocraft.cards.$p.${Pc}Scripts.registerAll"
sed -i "s|\"$p\"};|\"$p\", \"$n\"};|; s|\(\s*\)$reg(scripts);|&\n\1com.ygocraft.cards.$n.${Nc}Scripts.registerAll(scripts);|" $T/RealDuel.java
sed -i "s|\(\s*\)$reg(registry);|&\n\1com.ygocraft.cards.$n.${Nc}Scripts.registerAll(registry);|" mod/src/main/java/com/ygocraft/mod/builtin/BuiltinCardScripts.java
k=$(grep -o "($P[^)]*) : 50 duels entre bots avec les [0-9]*" $T/LobDataAndBotTest.java | grep -o '[0-9]*$')
sed -i "s|\"$p\"));|\"$p\", \"$n\"));|; s|\(\s*\)$reg(scripts);|&\n\1com.ygocraft.cards.$n.${Nc}Scripts.registerAll(scripts);|; s|($P[^)]*) : 50 duels entre bots avec les \([0-9]*\) extensions|($N) : 50 duels entre bots avec les $((k + 1)) extensions|" $T/LobDataAndBotTest.java
sed "s/$p/$n/g; s/$P/$N/g; s/$Pc/$Nc/g; s/STILL_TO_SCRIPT = [0-9]*/STILL_TO_SCRIPT = $todo/" $T/${Pc}ScriptCoverageTest.java > $T/${Nc}ScriptCoverageTest.java
git diff --stat; git status --short | grep '^??'
