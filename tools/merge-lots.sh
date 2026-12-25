#!/bin/bash
# Fusion des lots : tools/merge-lots.sh exvc h a c f   (branches origin/lot/<lettre>-exvc, dans l'ordre donné).
# Fusionne, résout les ajouts des deux côtés (keep-both), compile ; s'arrête au premier conflit à la main ou à la 1re erreur.
cd "$(dirname "$0")/.." || exit 1; set=$1; shift
git fetch -q origin
for l in "$@"; do
    echo "== lot $l"
    if ! git merge -q --no-edit "origin/lot/$l-$set" >/dev/null 2>&1; then
        python3 tools/keep-both.py
        if grep -rln '^<<<<<<<\|^>>>>>>>' --include=*.java --include=*.json --include=*.md core engine mod docs; then echo "à la main, puis relancer avec les lots suivants"; exit 1; fi
        git add -A && git commit -qm "Fusion lot $l"
    fi
    tools/comp.sh || exit 1
done
