# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2012-10-26 (Collectible Tins 2012 Wave 2).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-26), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2012-11-03 · ABYR · Abyss Rising Sneak Peek Participation Card (1)
- [ ] 2012-11-09 · ABYR · Abyss Rising (100)
- [ ] 2012-11-23 · AP01 · Astral Pack One (25)
- [ ] 2012-12-04 · YZ02 · Yu-Gi-Oh! ZEXAL Volume 2 promotional card (1)
- [ ] 2012-12-05 · ABYR · Abyss Rising: Special Edition (2)
- [ ] 2012-12-15 · DL15 · Duelist League 15 participation cards (20)
- [ ] 2012-12-25 · JUMP · Weekly Shonen Jump Alpha December 2012 membership promotional card (1)
- [ ] 2013-01-18 · CT09 · Collectible Tins 2012 Wave 2.5 (5)
- [ ] 2013-01-19 · CBLZ · Cosmo Blazer Sneak Peek Participation Card (1)
- [ ] 2013-01-25 · CBLZ · Cosmo Blazer (100)
- [ ] 2013-02-01 · DT07 · Duel Terminal 7b (49)
- [ ] 2013-02-08 · SDOK · Onslaught of the Fire Kings Structure Deck (39)
- [ ] 2013-03-01 · SP13 · Star Pack 2013 (50)
- [ ] 2013-03-07 · ZTIN · Zexal Collection Tin (24)
- [ ] 2013-03-15 · JUMP · Weekly Shonen Jump March 2013 membership promotional card (1)
- [ ] 2013-03-21 · CBLZ · Cosmo Blazer: Special Edition (2)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
