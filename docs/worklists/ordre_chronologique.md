# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2014-09-11 (Duelist Alliance : Deluxe Edition, Pendules).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-26), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.

## Liste

- [ ] 2014-10-08 · JUMP · Weekly Shonen Jump November 2014 membership promotional card (1)
- [ ] 2014-10-16 · SDGR · Geargia Rampage Structure Deck (35)
- [ ] 2014-10-23 · LC05 · Legendary Collection 5D's (5)
- [ ] 2014-10-23 · LC5D · Legendary Collection 5D's Mega Pack (256)
- [ ] 2014-11-01 · NECH · The New Challengers Sneak Peek Participation Card (1)
- [ ] 2014-11-06 · NECH · The New Challengers (100)
- [ ] 2014-11-20 · NKRT · Noble Knights of the Round Table Box Set (38)
- [ ] 2014-11-20 · NKRT · Noble Knights of the Round Table Power-Up Pack (6)
- [ ] 2014-12-04 · NECH · The New Challengers: Super Edition (14)
- [ ] 2014-12-05 · AP06 · Astral Pack Six (28)
- [ ] 2015-01-10 · SECE · Secrets of Eternity Sneak Peek Participation Card (1)
- [ ] 2015-01-15 · SECE · Secrets of Eternity (100)
- [ ] 2015-01-29 · SDHS · HERO Strike Structure Deck (45)
- [ ] 2015-02-03 · YZ06 · Yu-Gi-Oh! ZEXAL Volume 6 promotional card (1)
- [ ] 2015-02-12 · THSF · The Secret Forces (60)
- [ ] 2015-02-19 · JUMP · Weekly Shonen Jump February 2015 membership promotional card (1)
- [ ] 2015-02-26 · SECE · Secrets of Eternity: Super Edition (14)
- [ ] 2015-03-03 · YF07 · Yu-Gi-Oh! 5D's Volume 7 promotional card (1)
- [ ] 2015-03-19 · PGL2 · Premium Gold: Return of the Bling (91)
- [ ] 2015-03-30 · DEM2 · Demo Deck 2015 (20)

Ensuite, ajouter les lignes suivantes (API `cardsets.php`), Liens compris. Le portage ne vient qu'une fois toutes les cartes faites.

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
