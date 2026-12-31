#!/usr/bin/env python3
"""Fusion de lots parallèles : réécrit les conflits en diff3 puis ne résout que les AJOUTS des deux côtés (base vide, ou base
reprise en tête des deux : ligne d'énum). Les vrais conflits (même ligne modifiée) restent marqués : à la main. Compiler ensuite.
Usage : tools/keep-both.py [fichiers…]   (sans argument : tous les fichiers en conflit)"""
import re, subprocess, sys
files = sys.argv[1:] or subprocess.run(['git', 'diff', '--name-only', '--diff-filter=U'], capture_output=True, text=True).stdout.split()
HUNK = re.compile(r'^<<<<<<< [^\n]*\n(.*?)^\|\|\|\|\|\|\| [^\n]*\n(.*?)^=======\n(.*?)^>>>>>>> [^\n]*\n', re.S | re.M)
def comma(path, text):
    lines = text.rstrip('\n').split('\n')
    enum = path.endswith('.java') and re.fullmatch(r'\s*[A-Z][A-Z0-9_]+\s*', lines[-1])
    if (path.endswith('.json') and not lines[-1].rstrip().endswith((',', '{', '['))) or enum:
        lines[-1] += ','
    return '\n'.join(lines) + '\n'
def solve(path, m):
    ours, base, theirs = m[1], m[2], m[3]
    if not base:
        return comma(path, ours) + theirs
    # dernier élément d'une liste Java (« e(…)   // note ») : les deux côtés lui ajoutent une virgule puis leurs lignes
    code = lambda l: l.split('//')[0].strip().rstrip(',')
    o, b, t = (x.rstrip('\n').split('\n') for x in (ours, base, theirs))
    if path.endswith('.java') and len(b) == 1 and code(b[0]).endswith(')') and code(o[0]) == code(b[0]) == code(t[0]):
        o[-1] = re.sub(r'^(.*?[^\s,]),?(\s*//.*)?$', lambda x: x[1] + ',' + (x[2] or ''), o[-1])
        return '\n'.join(o + t[1:]) + '\n'
    head = base.rstrip('\n').rstrip(',')
    if ours.startswith(head) and theirs.startswith(head):
        return comma(path, ours) + theirs[len(head):].lstrip(',').lstrip('\n')
    return m[0]
for f in files:
    subprocess.run(['git', 'checkout', '--conflict=diff3', '--', f], capture_output=True)
    s = open(f, encoding='utf-8').read()
    s = HUNK.sub(lambda m: solve(f, m), s)
    open(f, 'w', encoding='utf-8').write(s)
    left = len(HUNK.findall(s))
    print(f'{f} : ' + (f'{left} conflit(s) À LA MAIN' if left else 'résolu'))
