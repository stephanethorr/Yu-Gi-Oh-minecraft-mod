#!/usr/bin/env python3
"""Découpe les cartes à scripter en tranches par archétype : tools/split-lots.py cartes.txt (sortie de import-lot.py)
→ docs/worklists/lot-A.md … lot-H.md. Adapter `groups` aux archétypes du lot ; le reste est réparti par longueur de texte."""
import re, sys
L=open(sys.argv[1]).read().splitlines()
groups={'A':['Inzektor'],
'B':['Ninja','Ninjitsu','Goe Goe','Ebisu','Hanzo'],
'C':['Hieratic','Dragon Ruler'],
'D':['Evol','Primordial'],
'E':['Wind-Up','Gagaga','Gogogo','Photon','Number','Utopi','ZW','Galaxy'],
'F':['Steelswarm','Infestation','Gishki','Aquamirror','Gusto','Vylon','Laval','Gem-','Djinn','Constellar'],
'G':['HERO','Mask Change','Neos','Bounzer','roid'],
'H':['Charmer','Koala','X-Saber','Junk','Reactor']}
names={k:[] for k in groups}; rest=[]
for l in L:
    n=l.split(' (')[0]
    k=next((k for k,a in groups.items() if any(x in n for x in a)),None)
    if k is None:
        t=l.split('): ',1)[1]
        k=next((k for k,a in groups.items() if any('"'+x in t for x in a)),None)
    (names[k] if k else rest).append(l)
size=lambda k:sum(150+len(x) for x in names[k])
for l in sorted(rest,key=len,reverse=True):
    names[min(names,key=size)].append(l)
# rééquilibrage : les tranches trop grosses cèdent leurs cartes hors archétype
for _ in range(200):
    hi=max(names,key=size); lo=min(names,key=size)
    free=[x for x in names[hi] if not any(a in x for a in groups[hi])]
    if not free or size(hi)-size(lo)<1200: break
    names[hi].remove(free[-1]); names[lo].append(free[-1])
for k,v in names.items():
    n=len(v); print(k,n,size(k))
    open(f'docs/worklists/lot-{k}.md','w').write(f'# Lot {k} : {n} cartes (id [set] nom (type) : texte)\n\n'+''.join(f'- {x}\n' for x in v))
