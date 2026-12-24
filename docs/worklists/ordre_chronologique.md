# Ordre chronologique unique : extensions classiques ET produits spéciaux

Produit spécial sans aucune carte nouvelle à sa date : ne pas le créer, retirer sa ligne (`CLAUDE.md`, règle 16).

Consigne du propriétaire (2026-12-23) : UNE SEULE liste (lots parallèles : tranches contiguës). Prendre toujours la PREMIÈRE ligne, spéciale ou classique, dans
l'ordre de sortie TCG ; ne jamais avancer les classiques d'un côté et les spéciaux de l'autre. Une ligne validée (CI verte) est SUPPRIMÉE.

Déjà dans le mod : tout ce qui est sorti jusqu'au 2009-03-01 (Shonen Jump Vol. 7, Issue 3).

Source : API YGOPRODeck (`cardsets.php`, relevé du 2026-12-23), nombre de cartes entre parenthèses. Prix et règles : `CLAUDE.md`, règle 16.
Avant une ligne, vérifier qu'elle n'est pas déjà importée sous un autre nom ou un autre code. Plusieurs petites lignes voisines = un seul lot.
Liste finie : relever les produits suivants de la même façon et continuer.

## Liste

- [ ] 2009-03-03 · CRMS · Crimson Crisis (100)
- [ ] 2009-03-10 · RGBT · Duelist Pack Collection Tin 2009 (7)
- [ ] 2009-03-31 · SDSC · Spellcaster's Command Structure Deck (38)
- [ ] 2009-03-31 · SDSC · Spellcaster's Command Structure Deck: Special Edition (1)
- [ ] 2009-04-07 · CRMS · Crimson Crisis: Special Edition (2)
- [ ] 2009-04-21 · GLD2 · Gold Series 2009 (50)
- [ ] 2009-04-26 · SJCS · Shonen Jump Championship 2009 Prize Card (1)
- [ ] 2009-05-02 · RGBT · Raging Battle Sneak Peek Participation Card (1)
- [ ] 2009-05-12 · RGBT · Raging Battle (100)
- [ ] 2009-05-19 · WC09 · Yu-Gi-Oh! 5D's Stardust Accelerator promotional cards (2)
- [ ] 2009-05-19 · WB01 · Yu-Gi-Oh! 5D's Wheelie Breakers Promotional Cards (3)
- [ ] 2009-05-19 · WC09 · Yu-Gi-Oh! 5D's World Championship 2009: Stardust Accelerator promotional cards (1)
- [ ] 2009-06-01 · JUMP · Shonen Jump Vol. 7, Issue 6 promotional card (1)
- [ ] 2009-06-02 · YG03 · Yu-Gi-Oh! GX Volume 3 promotional card (1)
- [ ] 2009-06-09 · 5DS2 · Starter Deck: Yu-Gi-Oh! 5D's 2009 (43)
- [ ] 2009-06-10 · YR01 · Yu-Gi-Oh! R Volume 1 promotional card (1)
- [ ] 2009-06-20 · DTP1 · Duel Terminal - Preview Wave 2 (18)
- [ ] 2009-06-23 · RGBT · Raging Battle: Special Edition (2)
- [ ] 2009-07-07 · DPYG · Duelist Pack: Yugi (30)
- [ ] 2009-07-28 · RP02 · Retro Pack 2 (101)

Synchros : une procédure « "X" + 1 or more non-Tuner monsters » est lue dans le texte (`MaterialRules.synchro`) ; toute autre
condition de matériels (Type, Attribut, 2+ non-Syntoniseurs, Syntoniseur d'archétype) est à y ajouter avec son test.

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : voir la liste, 2006-01-01, code JMP.
