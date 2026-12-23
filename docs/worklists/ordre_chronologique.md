# Ordre chronologique unique : extensions classiques ET produits spéciaux

Consigne du propriétaire (2026-12-23) : UN SEUL agent, UNE SEULE liste. Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : les classiques jusqu'à POTD et CDIP, et tous les produits jusqu'au 2007-01-02 (GX03).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-23), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2007-01-17 · SD10 · Structure Deck: Machine Re-Volt (37)
- [ ] 2007-01-27 · SJCS (code à rendre unique) · Shonen Jump Championship 2007 Prize Card A (1)
- [ ] 2007-02-06 · CP02 · Champion Pack: Game Two (20)
- [ ] 2007-02-07 · DP03 · Duelist Pack: Jaden Yuki 2 (30)
- [ ] 2007-02-07 · DP05 · Duelist Pack: Aster Phoenix (30)
- [ ] 2007-02-24 · STON (code à rendre unique) · Strike of Neos Sneak Peek Participation Card (1)
- [ ] 2007-02-28 · STON · **EXTENSION CLASSIQUE** Strike of Neos (69)
- [ ] 2007-03-07 · DP04 · Duelist Pack: Zane Truesdale (30)
- [ ] 2007-03-14 · STON (code à rendre unique) · Strike of Neos: Special Edition (2)
- [ ] 2007-03-20 · WC07 · Yu-Gi-Oh! World Championship 2007 promotional cards (3)
- [ ] 2007-04-21 · JUMP (code à rendre unique) · Shonen Jump Vol. 5, Issue 4 promotional card (1)
- [ ] 2007-05-05 · FOTB (code à rendre unique) · Force of the Breaker Sneak Peek Participation Card (1)
- [ ] 2007-05-15 · CP03 · Champion Pack: Game Three (20)
- [ ] 2007-05-16 · FOTB · **EXTENSION CLASSIQUE** Force of the Breaker (69)
- [ ] 2007-06-01 · JUMP (code à rendre unique) · Shonen Jump Vol. 5, Issue 6 promotional card (1)
- [ ] 2007-06-25 · FOTB (code à rendre unique) · Force of the Breaker: Special Edition (2)
- [ ] 2007-07-15 · JUMP (code à rendre unique) · Shonen Jump 2007 subscription bonus (2)
- [ ] 2007-07-25 · YSDJ · Starter Deck: Jaden Yuki (41)
- [ ] 2007-07-25 · YSDS · Starter Deck: Syrus Truesdale (41)
- [ ] 2007-07-26 · PP01 · Premium Pack (TCG) (15)
- [ ] 2007-07-28 · WCPS (code à rendre unique) · Yu-Gi-Oh! World Championship 2007 prize cards (3)
- [ ] 2007-08-04 · HL04 (code à rendre unique) · Hobby League 4 participation card D (1)
- [ ] 2007-08-04 · TAEV (code à rendre unique) · Tactical Evolution Sneak Peek Participation Card (1)
- [ ] 2007-08-15 · TAEV · **EXTENSION CLASSIQUE** Tactical Evolution (90)
- [ ] 2007-08-18 · SJCS (code à rendre unique) · Shonen Jump Championship 2007 Prize Card B (1)
- [ ] 2007-08-29 · CT04 · Collectible Tins 2007 Wave 1 (3)

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
