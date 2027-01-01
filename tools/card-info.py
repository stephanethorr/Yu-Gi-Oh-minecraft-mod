#!/usr/bin/env python3
"""tools/card-info.py "Nom EN" ... : nature, cadre, Niveau, Attribut, Type, ATK/DEF (ou ABSENT), sans grep dans les JSON."""
import glob, json, os, sys

cards = {}
for f in glob.glob(os.path.join(os.path.dirname(__file__), '..', 'mod/src/main/resources/data/ygocraft/ygocraft/cards/*.json')):
    with open(f, encoding='utf-8') as fh:
        for c in json.load(fh)['cards']:
            cards.setdefault(c['name']['en'], c)
for n in sys.argv[1:]:
    c = cards.get(n)
    print(n, '|', 'ABSENT' if not c else ' '.join(str(c[k]) for k in ('id', 'kind', 'frame', 'level', 'rank', 'attribute', 'race', 'atk', 'def') if k in c))
