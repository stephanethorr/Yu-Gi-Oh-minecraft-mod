#!/usr/bin/env python3
"""Importe tout un lot d'un coup : compile l'importeur, importe chaque produit, applique la règle 16 (un produit spécial
sans carte nouvelle à sa date est effacé), câble les extensions (tools/wire-set.sh) et écrit pending-scripts.txt.
Usage : tools/import-lot.py lot.txt > cartes.txt
lot.txt, dans l'ordre de sortie, une ligne = les arguments de SetImporter (# = commentaire) :
    --set DREV                                   (extension classique)
    --set DT02 --special 3 --price 80
    --set JUMP --code J807 --special 1 --name "Shonen Jump Vol. 8, Issue 7 promotional card"
"""
import glob, json, os, shlex, subprocess, sys

spec = [shlex.split(l, comments=True) for l in open(sys.argv[1], encoding='utf-8')]
spec = [a for a in spec if a]
os.chdir(os.path.dirname(os.path.abspath(__file__)) + '/..')
R = 'mod/src/main/resources/data/ygocraft/ygocraft'
J = '/usr/lib/jvm/java-25-openjdk-amd64/bin/'
J = J if os.path.isdir(J) else ''
gson = sorted(glob.glob('/opt/apache-maven-*/lib/gson-2*.jar') + glob.glob('/opt/gradle-*/lib/gson-2*.jar'))[0]
os.makedirs('build/tools-local', exist_ok=True)
sources = [f for d in ('tools', 'core', 'engine') for f in glob.glob(f'{d}/src/main/**/*.java', recursive=True)]
subprocess.run([J + 'javac', '--release', '25', '-nowarn', '-encoding', 'UTF-8', '-cp', gson, '-d', 'build/tools-local', *sources],
               check=True, stdout=sys.stderr)

def opt(a, k):
    return a[a.index(k) + 1] if k in a else None

def names(path):
    return {c['name']['en'] for c in json.load(open(path, encoding='utf-8'))['cards']}

codes = [(opt(a, '--code') or opt(a, '--set')).lower() for a in spec]
known = set().union(*(names(f) for f in glob.glob(R + '/cards/*.json') if os.path.basename(f)[:-5] not in codes))
kept = []
for a, code in zip(spec, codes):
    subprocess.run([J + 'java', '-cp', f'build/tools-local{os.pathsep}{gson}', 'com.ygocraft.tools.SetImporter', *a],
                   check=True, stdout=sys.stderr)
    mine = names(f'{R}/cards/{code}.json')
    special = '--special' in a
    if special and not mine - known:
        for f in (f'cards/{code}', f'sets/{code}', f'boosters/{code}_special'):
            os.remove(f'{R}/{f}.json')
        print(f'règle 16 : {code} non créé (aucune carte nouvelle)', file=sys.stderr)
        continue
    known |= mine
    kept.append(code)
    title = json.load(open(f'{R}/sets/{code}.json', encoding='utf-8'))['name']['en']
    subprocess.run(['tools/wire-set.sh', *(['--special'] if special else []), code, title], check=True, stdout=sys.stderr)
subprocess.run(['tools/new-cards.py', '--pending', *kept], check=True)
