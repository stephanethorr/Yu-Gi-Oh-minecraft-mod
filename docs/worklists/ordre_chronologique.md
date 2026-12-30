# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2015-03-30 (Demo Deck 2015, non créé).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-26), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.

## Liste

- [ ] 2015-04-16 · WSUP · World Superstars (50)
- [ ] 2015-05-07 · JUMP · Weekly Shonen Jump April 2015 membership promotional card (1)
- [ ] 2015-05-09 · CROS · Crossed Souls Sneak Peek Participation Card (1)
- [ ] 2015-05-14 · CROS · Crossed Souls (100)
- [ ] 2015-05-28 · YS15 · 2-Player Starter Deck: Yuya & Declan (42)
- [ ] 2015-05-29 · YS15 · Dark Legion Starter Deck (29)
- [ ] 2015-05-29 · YS15 · Saber Force Starter Deck (28)
- [ ] 2015-06-04 · AP07 · Astral Pack Seven (27)
- [ ] 2015-06-12 · SP15 · Star Pack ARC-V (50)
- [ ] 2015-06-19 · DPBC · Duelist Pack: Battle City (47)

Ensuite, ajouter les lignes suivantes (API `cardsets.php`), Liens compris. Le portage ne vient qu'une fois toutes les cartes faites.

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
