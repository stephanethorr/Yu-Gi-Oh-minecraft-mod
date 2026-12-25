# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2010-11-02 (Collectible Tins 2010 Wave 2).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-24, complété le même jour), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2010-11-06 · STBL · Starstrike Blast Sneak Peek Participation Card (1)
- [ ] 2010-11-11 · STBL · Starstrike Blast (100)
- [ ] 2010-11-13 · TU04 · Turbo Pack: Booster Four (21)
- [ ] 2010-11-23 · XSPU · X-Saber Power-Up (1)
- [ ] 2010-12-01 · DL11 · Duelist League 2 participation cards (21)
- [ ] 2010-12-01 · JUMP · Shonen Jump December 2010 subscription bonus (2)
- [ ] 2010-12-02 · HA03 · Hidden Arsenal 3 (60)
- [ ] 2010-12-07 · YDT1 · Yu-Gi-Oh! 5D's Duel Transer promotional cards (3)
- [ ] 2011-01-01 · JMPS / JUMP · Shonen Jump Vol. 9, Issue 1 promos (1+1)
- [ ] 2011-01-21 · DP10 · Duelist Pack: Yusei 3 (30)
- [ ] 2011-01-25 · DT04 · Duel Terminal 4 (100)
- [ ] 2011-02-05 · STOR · Storm of Ragnarok Sneak Peek (1)
- [ ] 2011-02-08 · STOR · Storm of Ragnarok (100)
- [ ] 2011-02-12 · DEM1 · Demo Pack (20)
- [ ] 2011-02-22 · YMP1 / MOV2 · 3D Bonds Beyond Time (9+1)
- [ ] 2011-03-01 · JUMP / YG06 · promos (1+1)
- [ ] 2011-03-04 · SDDL · Dragunity Legion Structure Deck (39)
- [ ] 2011-03-22 · STOR · Storm of Ragnarok: Special Edition (2)
- [ ] 2011-03-31 · DPC5 · Duelist Pack Collection Tin 2011 (4)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
