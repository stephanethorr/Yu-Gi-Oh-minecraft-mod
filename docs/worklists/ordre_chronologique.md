# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2009-07-28 (Retro Pack 2).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-24), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2009-08-01 · DLDI · Duelist League Demo 2010 (5)
- [ ] 2009-08-15 · ANPR · Ancient Prophecy Sneak Peek Participation Card (1)
- [ ] 2009-08-15 · DL09 · Duelist League 2010 participation cards (20)
- [ ] 2009-08-15 · TU01 · Turbo Pack: Booster One (21)
- [ ] 2009-08-18 · CT06 · Collectible Tins 2009 Wave 1 (2)
- [ ] 2009-09-01 · ANPR · Ancient Prophecy (100)
- [ ] 2009-09-01 · JUMP · Shonen Jump Vol. 7, Issue 9 promotional card (1)
- [ ] 2009-09-22 · CT06 · Collectible Tins Exclusive 2009 (4)
- [ ] 2009-10-09 · ANPR · Ancient Prophecy: Special Edition (2)
- [ ] 2009-10-23 · SDWS · Warriors' Strike Structure Deck (38)
- [ ] 2009-11-01 · DDY1 · Duel Disk - Yusei Version (1)
- [ ] 2009-11-01 · JUMP · Shonen Jump Vol. 7, Issue 11 promotional card (1)
- [ ] 2009-11-01 · SOVR · Stardust Overdrive Sneak Peek Participation Card (1)
- [ ] 2009-11-03 · CT06 · Collectible Tins 2009 Wave 2 (2)
- [ ] 2009-11-05 · HA01 · Hidden Arsenal (30)
- [ ] 2009-11-17 · SOVR · Stardust Overdrive (100)
- [ ] 2009-11-17 · TF04 · Yu-Gi-Oh! 5D's Tag Force 4 promotional cards (3)
- [ ] 2009-12-11 · SOVR · Stardust Overdrive: Special Edition (2)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
