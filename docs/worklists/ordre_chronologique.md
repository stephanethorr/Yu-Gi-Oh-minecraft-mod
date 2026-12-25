# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2012-05-08 (Galactic Overlord).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-24, complété le même jour), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2012-05-24 · BP01 · Battle Pack: Epic Dawn (220)
- [ ] 2012-05-25 · DT06 · Duel Terminal 6b (50)
- [ ] 2012-05-29 · BATT · Battle Pack Tournament Prize Cards (20)
- [ ] 2012-05-30 · JUMP · Weekly Shonen Jump Alpha April 2012 membership promotional card (1)
- [ ] 2012-06-01 · DL14 · Duelist League 14 participation cards (20)
- [ ] 2012-06-01 · TU08 · Turbo Pack: Booster Eight (21)
- [ ] 2012-06-05 · YZ01 · Yu-Gi-Oh! ZEXAL Volume 1 promotional card (1)
- [ ] 2012-06-07 · GLD5 · Gold Series: Haunted Mine (55)
- [ ] 2012-06-12 · RYMP · Ra Yellow Mega Pack: Special Edition (1)
- [ ] 2012-06-21 · SDWA · Samurai Warlords Structure Deck (41)
- [ ] 2012-07-24 · HA06 · Hidden Arsenal 6: Omega Xyz (60)
- [ ] 2012-08-10 · CT09 · Collectible Tins 2012 Wave 1 (9)
- [ ] 2012-08-18 · REDU · Return of the Duelist Sneak Peek Participation Card (1)
- [ ] 2012-08-24 · REDU · Return of the Duelist (100)
- [ ] 2012-08-27 · JUMP · Weekly Shonen Jump Alpha July 2012 membership promotional card (1)
- [ ] 2012-09-01 · YCSW · Yu-Gi-Oh! Championship Series 2012 Prize Card (1)
- [ ] 2012-09-21 · REDU · Return of the Duelist: Special Edition (2)
- [ ] 2012-09-27 · LC03 · Legendary Collection 3: Yugi's World (4)
- [ ] 2012-09-28 · DT07 · Duel Terminal 7 (1)
- [ ] 2012-09-28 · DT07 · Duel Terminal 7a (51)
- [ ] 2012-09-29 · LCYW · Legendary Collection 3: Yugi's World Mega Pack (306)
- [ ] 2012-10-02 · YF03 · Yu-Gi-Oh! 5D's Volume 3 promotional card (1)
- [ ] 2012-10-11 · SDRE · Realm of the Sea Emperor Structure Deck (39)
- [ ] 2012-10-12 · JUMP · Weekly Shonen Jump Alpha September 2012 membership promotional card (1)
- [ ] 2012-10-26 · CT09 · Collectible Tins 2012 Wave 2 (9)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
