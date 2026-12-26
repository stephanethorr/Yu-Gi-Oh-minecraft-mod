#!/usr/bin/env python3
"""Découpe les cartes à scripter en tranches par archétype : tools/split-lots.py cartes.txt (sortie de import-lot.py)
→ docs/worklists/lot-A.md … lot-H.md. Adapter `groups` aux archétypes du lot ; le reste est réparti par longueur de texte."""
import glob, json, os, re, sys
L=open(sys.argv[1]).read().splitlines()
os.chdir(os.path.dirname(os.path.abspath(__file__))+'/..') if not os.path.isabs(sys.argv[1]) else None
# carte déjà scriptée au texte le plus proche (mots rares partagés) : évite à l'agent de chercher son modèle
where={}
for f in glob.glob('engine/src/main/java/com/ygocraft/cards/**/*.java',recursive=True):
    for n,line in enumerate(open(f,encoding='utf-8'),1):
        for i in re.findall(r'\b(\d{4,})L\b',line): where.setdefault(int(i),f.split('/cards/')[1]+':'+str(n))
words=lambda t:set(re.findall(r'[a-z]{3,}',t.lower()))
done={}
for f in glob.glob('mod/src/main/resources/data/ygocraft/ygocraft/cards/*.json'):
    for c in json.load(open(f,encoding='utf-8'))['cards']:
        if c['id'] in where: done[c['id']]=(c['name']['en'],words(c['text']['en']))
df={}
for n,w in done.values():
    for x in w: df[x]=df.get(x,0)+1
def near(l):
    w=words(l.split('): ',1)[1]); score=lambda v:sum(1/df.get(x,1)**.5 for x in w&v)/(sum(1/df.get(x,1)**.5 for x in w|v) or 1)
    i=max(done,key=lambda i:score(done[i][1]))
    return f'{l}  ≈ {done[i][0]} ({where[i]})' if score(done[i][1])>.12 else l
groups={'A':['Vampire','Bujin','Ghostrick'],
'B':['Spellbook','Evilswarm','Noble','Gishki','Madolche'],
'C':['Fire Fist','Fire Formation','Brotherhood','Mecha Phantom'],
'D':['Dragon','Blue-Eyes','Hieratic','Stone'],
'E':['Number','Heraldic','Chronomaly','Rank-Up','Gagaga','Xyz'],
'F':['Harpie','Amazon','Red-Eyes','Toon','Jester']}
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
# 20 cartes au plus par agent (les cartes en trop, hors archétype d'abord, vont au lot le moins chargé)
for k in names:
    while len(names[k])>20:
        dst=min(names,key=lambda x:len(names[x]))
        if len(names[dst])>=20: sys.exit('plus de 20 cartes par lot : ajouter un lot ou réduire le produit')
        x=next((x for x in reversed(names[k]) if not any(a in x for a in groups[k])),names[k][-1])
        names[k].remove(x); names[dst].append(x)
for k,v in names.items():
    n=len(v); print(k,n,size(k))
    open(f'docs/worklists/lot-{k}.md','w').write(f'# Lot {k} : {n} cartes (id [set] nom (type) : texte)\n\n'+''.join(f'- {near(x)}\n' for x in v))
