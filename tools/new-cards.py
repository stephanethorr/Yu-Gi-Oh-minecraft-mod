#!/usr/bin/env python3
"""Cartes à effet pas encore scriptées des produits donnés (dans l'ordre de sortie), pour découper les lots.
Usage : tools/new-cards.py crms sdsc rgbt            → « id [set] Nom (type) : texte » sur la sortie
        tools/new-cards.py --pending crms sdsc rgbt  → écrit aussi core/src/test/resources/pending-scripts.txt (toléré par les tests)"""
import glob, json, os, re, sys
os.chdir(os.path.dirname(os.path.abspath(__file__)) + '/..')
R = 'mod/src/main/resources/data/ygocraft/ygocraft/cards'
pending = '--pending' in sys.argv
sets = [a for a in sys.argv[1:] if a != '--pending']
scripted = {int(i) for f in glob.glob('engine/src/main/java/**/*.java', recursive=True) for i in re.findall(r'\b(\d{4,})L\b', open(f, encoding='utf-8').read())}
known = {c['id'] for f in glob.glob(R + '/*.json') if os.path.basename(f)[:-5] not in sets for c in json.load(open(f, encoding='utf-8'))['cards']}
new = []
for s in sets:
    for c in json.load(open(f'{R}/{s}.json', encoding='utf-8'))['cards']:
        if c['id'] in known:
            continue
        known.add(c['id'])
        if c['id'] not in scripted and c.get('frame') != 'normal':
            new.append((s, c))
for s, c in new:
    extra = c.get('spell_type') or c.get('trap_type') or '{frame}/{attribute}/{race}/L{level}/{atk}/{def}'.format_map({'level': 0, 'def': 0, **c})
    print(f"{c['id']} [{s}] {c['name']['en']} ({c['kind']} {extra}): {' '.join(c['text']['en'].split())}")
if pending:
    with open('core/src/test/resources/pending-scripts.txt', 'w', encoding='utf-8') as f:
        f.write('# Cartes importées pas encore scriptées (travail à plusieurs) : tolérées par les tests. Vider à la fin.\n')
        f.writelines(f"{c['id']} {c['name']['en']}\n" for s, c in new)
print(f'{len(new)} cartes à scripter', file=sys.stderr)
