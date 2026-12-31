# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2016-03-01 (Breakers of Shadow, ZEXAL Volume 8).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-31), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.

## Liste

- [ ] 2016-03-17 · PGL3 · Premium Gold: Infinite Gold (100)
- [ ] 2016-03-18 · OP01 · OTS Tournament Pack 1 (27)
- [ ] 2016-04-05 · YF09 · Yu-Gi-Oh! 5D's Volume 9 promotional card (1)
- [ ] 2016-04-14 · MIL1 · Millennium Pack (48)
- [ ] 2016-04-20 · JUMP · Weekly Shonen Jump April 2016 membership promotional card (1)
- [ ] 2016-04-30 · SHVI · Shining Victories Sneak Peek Participation Card (1)
- [ ] 2016-05-05 · SHVI · Shining Victories (100)
- [ ] 2016-05-26 · YS16 · Starter Deck: Yuya (43)
- [ ] 2016-06-16 · SHVI · Shining Victories: Special Edition (4)
- [ ] 2016-07-01 · JMPS · WSJ Jump Pack Fall 2016 promotional card (1)
- [ ] 2016-07-04 · JUMP · Weekly Shonen Jump July 2016 membership promotional card (1)
- [ ] 2016-07-07 · SR02 · Rise of the True Dragons Structure Deck (41)

Ensuite, ajouter les lignes suivantes (API `cardsets.php`), Liens compris. Le portage ne vient qu'une fois toutes les cartes faites.

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
