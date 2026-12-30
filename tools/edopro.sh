#!/bin/sh
# Scripts EDOPro (ProjectIgnis) de plusieurs cartes en un appel, sans les lignes qui n'aident pas à lire la règle
# (descriptions, catégories, indentation) : environ 25 % de tokens en moins. Usage : tools/edopro.sh 54447022 85103922 …
for id in "$@"; do
    echo "== c$id"
    curl -sf "https://raw.githubusercontent.com/ProjectIgnis/CardScripts/master/official/c$id.lua" \
        | tr '\r' '\n' \
        | sed -e 's/^[[:space:]]*//' -e '/^$/d' -e '/^--/d' -e '/SetDescription\|SetCategory\|SetOperationInfo\|HINT_SELECTMSG\|^local s,id=GetID()$\|^c:RegisterEffect\|^end$/d' \
        || echo "introuvable"
done
