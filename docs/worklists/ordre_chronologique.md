# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2011-11-10 (Photon Shockwave).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-24, complété le même jour), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2011-12-01 · DL13 · Duelist League 13 (20)
- [ ] 2011-12-01 · HA05 · Hidden Arsenal 5: Steelswarm Invasion (60)
- [ ] 2011-12-01 · JUMP · Shonen Jump December 2011 subscription bonus (2)
- [ ] 2011-12-01 · JUMP · Shonen Jump Vol. 9, Issue 10 promo (1)
- [ ] 2011-12-06 · SAAS · Samurai Assault (1)
- [ ] 2012-01-01 · JUMP · Shonen Jump Vol. 10, Issue 1 promo (1)
- [ ] 2012-01-01 · TU07 · Turbo Pack: Booster Seven (21)
- [ ] 2012-01-03 · YG08 · Yu-Gi-Oh! GX Volume 8 promo (1)
- [ ] 2012-01-14 · ORCS · Order of Chaos Sneak Peek (1)
- [ ] 2012-01-20 · ORCS · Order of Chaos (100)
- [ ] 2012-02-03 · SDDC · Dragons Collide Structure Deck (40)
- [ ] 2012-02-03 · DT06 · Duel Terminal 6a (50) et DT06 (2)
- [ ] 2012-02-07 · YF02 · Yu-Gi-Oh! 5D's Volume 2 promo (1)
- [ ] 2012-02-17 · RYMP · Ra Yellow Mega Pack (113)
- [ ] 2012-03-01 · JUMP · Shonen Jump Vol. 10, Issue 3 promo (1)
- [ ] 2012-03-02 · ORCS · Order of Chaos: Special Edition (2)
- [ ] 2012-03-16 · PRC1 · Premium Collection Tin (25)
- [ ] 2012-03-30 · H5SE · Hidden Arsenal 5: Special Edition (2)
- [ ] 2012-04-01 · JUMP · Shonen Jump Vol. 10, Issue 4 promo (1)
- [ ] 2012-04-13 · YS12 · Starter Deck: Xyz Symphony (43)
- [ ] 2012-04-28 · GAOV · Galactic Overlord Sneak Peek (1)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
