# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2013-03-21 (Cosmo Blazer et ses produits).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-26), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2013-04-02 · YF04 · Yu-Gi-Oh! 5D's Volume 4 promotional card (1)
- [ ] 2013-04-19 · AP02 · Astral Pack Two (25)
- [ ] 2013-04-26 · HA07 · Hidden Arsenal 7: Knight of Stars (70)
- [ ] 2013-05-11 · LTGY · Lord of the Tachyon Galaxy Sneak Peek Participation Card (1)
- [ ] 2013-05-17 · LTGY · Lord of the Tachyon Galaxy (100)
- [ ] 2013-06-04 · YZ03 · Yu-Gi-Oh! ZEXAL Volume 3 promotional card (1)
- [ ] 2013-06-14 · YS13 · Super Starter Power-Up Pack (15)
- [ ] 2013-06-14 · YS13 · Super Starter: V for Victory (42)
- [ ] 2013-06-28 · BP02 · Battle Pack 2: War of the Giants (215)
- [ ] 2013-07-01 · DL16 · Duelist League 16 participation cards (20)
- [ ] 2013-07-09 · JUMP · Weekly Shonen Jump July 2013 membership promotional card (1)
- [ ] 2013-07-12 · NUMH · Number Hunters (60)
- [ ] 2013-08-03 · JOTL · Judgment of the Light Sneak Peek Participation Card (1)
- [ ] 2013-08-08 · JOTL · Judgment of the Light (100)
- [ ] 2013-08-30 · CT10 · 2013 Collectible Tins Wave 1 (9)
- [ ] 2013-09-01 · YCSW · Yu-Gi-Oh! Championship Series 2013 Prize Card (1)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
