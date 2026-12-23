# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2008-08-05 (Starter Deck 5D's).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-23), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2008-08-09 · TDGS · The Duelist Genesis Sneak Peek Participation Card (1)
- [ ] 2008-08-18 · CT05 · Collectible Tins 2008 Wave 1 (2)
- [ ] 2008-09-01 · CP07 · Champion Pack: Game Seven (20)
- [ ] 2008-09-01 · JUMP · Shonen Jump Vol. 6, Issue 9 promotional card (1)
- [ ] 2008-09-02 · TDGS · **EXTENSION CLASSIQUE** The Duelist Genesis (100)
- [ ] 2008-09-23 · CT05 · Collectible Tins Exclusive 2008 (3)
- [ ] 2008-10-07 · TDGS · The Duelist Genesis: Special Edition (2)
- [ ] 2008-10-21 · SDZW · Zombie World Structure Deck (37)
- [ ] 2008-11-01 · CSOC · Crossroads of Chaos Sneak Peek Participation Card (1)
- [ ] 2008-11-03 · CT05 · Collectible Tins 2008 Wave 2 (2)
- [ ] 2008-11-04 · YG02 · Yu-Gi-Oh! GX Volume 2 promotional card (1)
- [ ] 2008-11-05 · JUMP · Shonen Jump Vol. 6, Issue 12 promotional card (1)
- [ ] 2008-11-18 · CSOC · **EXTENSION CLASSIQUE** Crossroads of Chaos (100)
- [ ] 2008-11-21 · DLG1 · Dark Legends (113)
- [ ] 2008-11-28 · GX06 · Yu-Gi-Oh! GX Tag Force 3 promotional cards (3)
- [ ] 2008-12-08 · YAP1 · Anniversary Pack (8)
- [ ] 2008-12-09 · CSOC · Crossroads of Chaos: Special Edition (2)
- [ ] 2009-01-01 · JUMP · Shonen Jump Vol. 7, Issue 1 promotional card (1)
- [ ] 2009-01-05 · CP08 · Champion Pack: Game Eight (20)
- [ ] 2009-02-01 · JUMP · Shonen Jump February 2009 subscription bonus (2)
- [ ] 2009-02-24 · DP08 · Duelist Pack: Yusei (30)
- [ ] 2009-02-28 · CRMS · Crimson Crisis Sneak Peek Participation Card (1)
- [ ] 2009-03-01 · JUMP · Shonen Jump Vol. 7, Issue 3 promotional card (1)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
