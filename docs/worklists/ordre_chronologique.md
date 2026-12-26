# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2013-10-24 (promo Weekly Shonen Jump de septembre 2013).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-26), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.

## Liste

- [ ] 2013-11-02 · SHSP · Shadow Specters Sneak Peek (1)
- [ ] 2013-11-05 · YF05 · Yu-Gi-Oh! 5D's Volume 5 promo (1)
- [ ] 2013-11-08 · SHSP · Shadow Specters (100)
- [ ] 2013-11-22 · CT10 · 2013 Collectible Tins Wave 2 (9)
- [ ] 2013-12-06 · YSKR · Starter Deck: Kaiba Reloaded (48)
- [ ] 2013-12-06 · YSYR · Starter Deck: Yugi Reloaded (46)
- [ ] 2013-12-13 · DL17 · Duelist League 17 (20)
- [ ] 2013-12-13 · SHSP · Shadow Specters: Special Edition (2)
- [ ] 2013-12-15 · JUMP · Weekly Shonen Jump December 2013 (1)
- [ ] 2014-01-01 · PRIO · Primal Origin Plus (1)
- [ ] 2014-01-07 · YZ04 · ZEXAL Volume 4 promo (1)
- [ ] 2014-01-17 · WGRT · War of the Giants Reinforcements (104)
- [ ] 2014-01-17 · BPW2 · War of the Giants: Round 2 (103)
- [ ] 2014-01-18 · LVAL · Legacy of the Valiant Sneak Peek (1)
- [ ] 2014-01-24 · LVAL · Legacy of the Valiant (100)
- [ ] 2014-02-06 · SDCR · Cyber Dragon Revolution Structure Deck (38)
- [ ] 2014-02-07 · AP04 · Astral Pack Four (26)
- [ ] 2014-02-21 · SP14 · Star Pack 2014 (50)
- [ ] 2014-03-07 · LVAL · Legacy of the Valiant: Deluxe Edition (4)
- [ ] 2014-03-13 · JUMP · Weekly Shonen Jump March 2014 (1)
- [ ] 2014-03-28 · PGLD · Premium Gold (90)
- [ ] 2014-04-04 · FFSE · Fire Fists: Special Edition (1)
- [ ] 2014-04-25 · DRLG · Dragons of Legend (51)
- [ ] 2014-05-10 · PRIO · Primal Origin Sneak Peek (1)
- [ ] 2014-05-16 · PRIO · Primal Origin (100)
- [ ] 2014-06-12 · PRIO · Primal Origin: Deluxe Edition (4)
- [ ] 2014-06-26 · ZDC1 · ZEXAL World Duel Carnival promos (3)
- [ ] 2014-06-27 · DL18 · Duelist League 18 (20)
- [ ] 2014-06-27 · SDLI · Realm of Light Structure Deck (36)
- [ ] 2014-07-01 · YZ05 · ZEXAL Volume 5 promo (1)
- [ ] 2014-07-10 · YS14 · Space-Time Showdown Power-Up Pack (15)
- [ ] 2014-07-10 · YS14 · Super Starter: Space-Time Showdown (40)
- [ ] 2014-07-25 · AP05 · Astral Pack Five (26)
- [ ] 2014-07-31 · BP03 · Battle Pack 3: Monster League (237)

FIN DU CAP après BP03 : Duelist Alliance (2014-08) apporte les Pendules. Ensuite : portage (ROADMAP).

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
