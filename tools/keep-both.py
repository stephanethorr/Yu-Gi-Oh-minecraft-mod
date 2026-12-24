#!/usr/bin/env python3
"""Fusion de lots parallèles : dans chaque fichier en conflit, garde les DEUX côtés. Ajoute la virgule manquante dans les
JSON de langue et les énumérations. Compiler ensuite : deux méthodes ajoutées au même endroit peuvent partager une « } ».
Usage : tools/keep-both.py [fichiers…]   (sans argument : tous les fichiers en conflit)"""
import re, subprocess, sys
files = sys.argv[1:] or subprocess.run(['git', 'diff', '--name-only', '--diff-filter=U'], capture_output=True, text=True).stdout.split()
def join(path, ours, theirs):
    lines = ours.rstrip('\n').split('\n')
    enum = path.endswith('.java') and re.fullmatch(r'\s*[A-Z][A-Z0-9_]+\s*', lines[-1])
    if (path.endswith('.json') and not lines[-1].rstrip().endswith((',', '{', '['))) or enum:
        lines[-1] += ','
    return '\n'.join(lines) + '\n' + theirs
for f in files:
    s = open(f, encoding='utf-8').read()
    s, n = re.subn(r'^<<<<<<< [^\n]*\n(.*?)(?:^\|\|\|\|\|\|\| [^\n]*\n.*?)?^=======\n(.*?)^>>>>>>> [^\n]*\n', lambda m: join(f, m[1], m[2]), s, flags=re.S | re.M)
    open(f, 'w', encoding='utf-8').write(s)
    print(f'{f} : {n} conflit(s)')
