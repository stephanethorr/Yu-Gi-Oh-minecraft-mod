# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2015-08-06 (Clash of Rebellions).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-26), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.

## Liste

- [ ] 2015-08-27 · SDSE · Synchron Extreme Structure Deck (43)
- [ ] 2015-08-30 · YCSW · Yu-Gi-Oh! Championship Series 2015 Prize Card (1)
- [ ] 2015-09-01 · YZ07 · Yu-Gi-Oh! ZEXAL Volume 7 promotional card (1)
- [ ] 2015-09-17 · MP15 · 2015 Mega-Tin Mega Pack (247)
- [ ] 2015-09-17 · CT12 · 2015 Mega-Tins (6)
- [ ] 2015-10-01 · HSRD · High-Speed Riders (60)
- [ ] 2015-10-06 · YF08 · Yu-Gi-Oh! 5D's volume 8 promotional card (1)
- [ ] 2015-10-07 · JUMP · Weekly Shonen Jump October 2015 membership promotional card (1)
- [ ] 2015-10-23 · AP08 · Astral Pack Eight (27)
- [ ] 2015-10-31 · DOCS · Dimension of Chaos Sneak Peek Participation Card (1)
- [ ] 2015-11-05 · DOCS · Dimension of Chaos (100)
- [ ] 2015-11-12 · YGLD · Yugi's Legendary Decks (126)

Ensuite, ajouter les lignes suivantes (API `cardsets.php`), Liens compris. Le portage ne vient qu'une fois toutes les cartes faites.

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
