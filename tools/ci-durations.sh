#!/bin/sh
# Reprend dans tools/durations.txt les durées mesurées par la CI (lignes « LENT ») : tools/ci-durations.sh [id du run]
# Sans id : dernier run « Build » vert de main. Les classes absentes du journal gardent leur ancienne valeur.
cd "$(dirname "$0")/.." || exit 1
R=repos/stephanethorr/Yu-Gi-Oh-minecraft-mod
run=${1:-$(gh api "$R/actions/workflows/build.yml/runs?branch=main&status=success&per_page=1" --jq '.workflow_runs[0].id')}
for j in $(gh api "$R/actions/runs/$run/jobs" --jq '.jobs[] | select(.name|startswith("tests")) | .id'); do
    gh api "$R/actions/jobs/$j/logs" | sed -n 's/.*LENT \([0-9]*\) s .*\.\([A-Za-z0-9_]*\)$/\1 \2/p'
done > build.ci-durations
[ -s build.ci-durations ] || { echo "aucune ligne LENT dans le run $run"; rm build.ci-durations; exit 1; }
awk 'NR==FNR {d[$2]=$1; next} !($2 in d) {d[$2]=$1} END {for (c in d) print d[c], c}' build.ci-durations tools/durations.txt | sort -k1,1rn -k2 > build.durations && mv build.durations tools/durations.txt
echo "$(wc -l < build.ci-durations) classes mises à jour depuis le run $run"; rm build.ci-durations
