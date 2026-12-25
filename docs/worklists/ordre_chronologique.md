# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2011-07-06 (Yu-Gi-Oh! 5D's Volume 1 promo).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-24, complété le même jour), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2011-07-08 · YS11 · Starter Deck: Dawn of the Xyz (43) — PREMIERS Xyz (moteur, Rang, Matériels superposés, écran) : à faire avant tout le reste
- [ ] 2011-07-22 · HASE · Hidden Arsenal: Special Edition (2)
- [ ] 2011-07-25 · MOV2 · 3D Bonds Beyond Time DVD promotional card (1)
- [ ] 2011-08-01 · WP11 · World Championship 2011 Card Pack (20)
- [ ] 2011-08-04 · TU06 · Turbo Pack: Booster Six (21)
- [ ] 2011-08-06 · GENF · Generation Force Sneak Peek Participation Card (1)
- [ ] 2011-08-07 · YCSW · Championship Series 2011 Prize Card (1)
- [ ] 2011-08-07 · YG09 · Yu-Gi-Oh! GX Volume 9 promo (1)
- [ ] 2011-08-16 · GENF · Generation Force (100)
- [ ] 2011-08-18 · YG07 · Yu-Gi-Oh! GX Volume 7 promo (1)
- [ ] 2011-08-25 · CT08 · Collectible Tins 2011 Wave 1 (9)
- [ ] 2011-09-01 · JUMP · Shonen Jump Vol. 9, Issue 8 promo (1)
- [ ] 2011-09-15 · GENF · Generation Force: Special Edition (2)
- [ ] 2011-09-29 · DT05 · Duel Terminal 5b (50) — code `DT05B` (DT05 est pris par la 5a)
- [ ] 2011-10-04 · LC02 · Legendary Collection 2 (13) + Mega Pack LCGX (266)
- [ ] 2011-10-13 · SDGU · Gates of the Underworld Structure Deck (39)
- [ ] 2011-11-01 · CT08 · Collectible Tins 2011 Wave 2 (9)
- [ ] 2011-11-05 · PHSW · Photon Shockwave Sneak Peek (1)
- [ ] 2011-11-10 · PHSW · Photon Shockwave (100)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
