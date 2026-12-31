# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2015-11-05 (Dimension of Chaos).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-31), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.

## Liste

- [ ] 2015-11-12 · YGLD · Yugi's Legendary Decks (126)
- [ ] 2015-12-03 · SDMP · Master of Pendulum Structure Deck (43)
- [ ] 2015-12-10 · DOCS · Dimension of Chaos: Special Edition (4)
- [ ] 2015-12-11 · CORE · Clash of Rebellions: Special Edition (4)
- [ ] 2016-01-09 · BOSH · Breakers of Shadow Sneak Peek Participation Card (1)
- [ ] 2016-01-14 · BOSH · Breakers of Shadow (100)
- [ ] 2016-01-14 · DEM3 · Demo Deck 2016 (20)
- [ ] 2016-01-18 · JUMP · Weekly Shonen Jump January 2016 membership promotional card (1)
- [ ] 2016-01-28 · SR01 · Emperor of Darkness Structure Deck (41)
- [ ] 2016-02-01 · JMPS · WSJ Jump Pack Spring 2016 promotional card (1)
- [ ] 2016-02-11 · WIRA · Wing Raiders (60)
- [ ] 2016-02-25 · BOSH · Breakers of Shadow: Special Edition (4)
- [ ] 2016-03-01 · YZ08 · Yu-Gi-Oh! ZEXAL Volume 8 promotional card (1)

Ensuite, ajouter les lignes suivantes (API `cardsets.php`), Liens compris. Le portage ne vient qu'une fois toutes les cartes faites.

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
