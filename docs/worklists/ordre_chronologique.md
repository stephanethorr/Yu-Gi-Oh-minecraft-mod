# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2009-12-11 (Stardust Overdrive: Special Edition).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-24, complété le même jour), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2010-01-01 · JUMP · Shonen Jump Vol. 8, Issue 1 promotional card (1)
- [ ] 2010-01-05 · TWED · Twilight Edition (1)
- [ ] 2010-01-05 · JMP · Ultimate Edition (1)
- [ ] 2010-01-05 · YG04 · Yu-Gi-Oh! GX Volume 4 promotional card (1)
- [ ] 2010-01-09 · TU02 · Turbo Pack: Booster Two (21)
- [ ] 2010-01-15 · DP09 · Duelist Pack: Yusei 2 (30)
- [ ] 2010-01-29 · DT01 · Duel Terminal 1 (100)
- [ ] 2010-02-02 · YR01 · Yu-Gi-Oh! R Volume 3 promotional card (1)
- [ ] 2010-02-06 · ABPF · Absolute Powerforce Sneak Peek Participation Card (1)
- [ ] 2010-02-12 · ABPF · Absolute Powerforce (100)
- [ ] 2010-02-19 · SDMM · Machina Mayhem Structure Deck (37)
- [ ] 2010-02-23 · WC10 · Yu-Gi-Oh! 5D's World Championship 2010: Reverse of Arcadia promotional cards (3)
- [ ] 2010-03-01 · JUMP · Shonen Jump March 2010 subscription bonus (2)
- [ ] 2010-03-01 · JUMP · Shonen Jump Vol. 8, Issue 3 promotional card (1)
- [ ] 2010-03-05 · DPCT · Duelist Pack Collection Tin 2010 (10)
- [ ] 2010-03-26 · ABPF · Absolute Powerforce: Special Edition (2)
- [ ] 2010-04-16 · DPKB · Duelist Pack: Kaiba (40)
- [ ] 2010-04-29 · YR04 · Yu-Gi-Oh! R Volume 4 promotional card (1)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
