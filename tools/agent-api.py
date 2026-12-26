#!/usr/bin/env python3
"""Écrit docs/AGENT_API.md : les signatures utiles aux agents de cartes (une ligne par méthode : se cherche par grep), pour ne plus relire les sources."""
import os, re
os.chdir(os.path.dirname(os.path.abspath(__file__)) + '/..')
E = 'engine/src/main/java/com/ygocraft/engine'
files = [('Tests : RealDuel', 'core/src/test/java/com/ygocraft/core/RealDuel.java'),
         ('Tests : TdgsKit', 'core/src/test/java/com/ygocraft/core/TdgsKit.java'),
         ('EffectContext (scripts)', E + '/effect/EffectContext.java'), ('EffectParts (coûts, cibles)', E + '/effect/EffectParts.java'),
         ('Filters', E + '/effect/Filters.java'), ('Builder d\'effet', E + '/effect/EffectDefinition.java')]
out = ['# Antisèche des agents (générée par tools/agent-api.py ; grep -i, ne pas lire en entier ni les sources)']
for title, path in files:
    if not os.path.exists(path):
        continue
    seen, sigs = set(), []
    for line in open(path, encoding='utf-8'):
        m = re.match(r'\s*(?:public |static |default |final |synchronized )*(?:<[^>]+> )?([\w.<>\[\], ?]+?) (\w+)\((.*)', line)
        if not m or (m[1].split() or ['new'])[-1] in ('new', 'return', 'else') or m[1].startswith(('private', 'throw')) or line.strip().startswith(('private', 'return', 'if', '}', 'record')):
            continue
        args = m[3].split(') {')[0].split(');')[0].split(') ->')[0].rstrip(' ,')
        if (m[2], args) not in seen:
            seen.add((m[2], args)); sigs.append(f'{m[2]}({args})')
    out += [f'\n## {title} — `{path}`'] + sigs
open('docs/AGENT_API.md', 'w', encoding='utf-8').write('\n'.join(out) + '\n')
