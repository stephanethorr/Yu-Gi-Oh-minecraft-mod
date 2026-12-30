#!/usr/bin/env python3
"""Avancement : cartes du mod (noms distincts, hors pending-scripts) / toutes les cartes TCG (YGOPRODeck, hors Jetons
et cartes Skill). Usage : tools/progress.py  (sur main, après fusion)."""
import glob, json, os, urllib.request
os.chdir(os.path.dirname(os.path.abspath(__file__)) + '/..')
req = urllib.request.Request('https://db.ygoprodeck.com/api/v7/cardinfo.php?misc=yes', headers={'User-Agent': 'ygocraft-tools'})
api = json.load(urllib.request.urlopen(req, timeout=120))['data']
total = {c['name'] for c in api if c.get('misc_info', [{}])[0].get('tcg_date') and c['type'] not in ('Token', 'Skill Card')}
pending = 'core/src/test/resources/pending-scripts.txt'
waiting = {int(l.split()[0]) for l in open(pending, encoding='utf-8') if l[:1].isdigit()} if os.path.exists(pending) else set()
done = {c['name']['en'] for f in glob.glob('mod/src/main/resources/data/ygocraft/ygocraft/cards/*.json')
        for c in json.load(open(f, encoding='utf-8'))['cards'] if c['id'] not in waiting and c.get('frame') != 'token'}
n, t = len(done & total), len(total)
print(f'Avancement : {n} cartes sur {t} ({100 * n / t:.1f} %), reste {t - n}. Hors total TCG : {len(done - total)}.')
