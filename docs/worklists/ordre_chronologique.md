# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2010-05-07 (The Shining Darkness).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-24, complété le même jour), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2010-05-16 · YCSW · Yu-Gi-Oh! Championship Series 2010 Prize Cards (3) — cartes-prix : vérifier la règle 19
- [ ] 2010-05-25 · DT02 · Duel Terminal 2 (100)
- [ ] 2010-05-28 · 5DS3 · Starter Deck: Duelist Toolbox (42)
- [ ] 2010-06-02 · YR05 · Yu-Gi-Oh! R Volume 5 promotional card (1)
- [ ] 2010-06-18 · GLD3 · Gold Series 3 (50)
- [ ] 2010-07-01 · JUMP · Shonen Jump Vol. 8, Issue 7 promotional card (1)
- [ ] 2010-07-10 · TU03 · Turbo Pack: Booster Three (21)
- [ ] 2010-07-15 · HA02 · Hidden Arsenal 2 (60)
- [ ] 2010-08-07 · DREV · Duelist Revolution Sneak Peek Participation Card (1)
- [ ] 2010-08-14 · WCPP · World Championship 2010 Card Pack (20)
- [ ] 2010-08-17 · DREV · Duelist Revolution (100)
- [ ] 2010-08-31 · CT07 · Collectible Tins 2010 Wave 1 (15)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
