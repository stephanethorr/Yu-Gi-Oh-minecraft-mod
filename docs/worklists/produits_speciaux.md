# Produits spéciaux à rattraper (case 23)

Tous les produits TCG hors extensions principales jusqu'à CRV (2005-08-17), dans l'ordre de sortie (liste et cartes :
API YGOPRODeck, relevé du 2026-12-22). « Nouvelles » = cartes absentes des extensions du mod et des produits
précédents. Une ligne traitée et validée (CI verte) est SUPPRIMÉE. Les codes en double (JMP, SP1, BPT, PCY, HL1,
EP1, WCS, SD1) devront recevoir un code unique dans le mod.

| Date | Code | Produit | Cartes | Nouvelles | Cartes nouvelles |
|---|---|---|---|---|---|
| 2001-01-01 | SDY | Summoned Skull Sample promotional card | 1 | 0 |  |
| 2005-08-06 | SP1 | Cybernetic Revolution Sneak Peek Participation Card | 1 | 1 | Embodiment of Apophis |

Total : 1 produit, 1 carte nouvelle (plus l'exemplaire SDY du 2001-01-01).

## Import des codes en double

Préciser le produit : `SetImporter --set EP1 --name "Exclusive Pack" --date 2004-07-25 --code EP1 --special 8`
(Kids WB : `--code EP1K`). Pour ROD : `--name "Yu-Gi-Oh! Reshef of Destruction promotional cards"`, sinon l'API rend le
« Double Pack ». Recompiler `build/tools-local` après chaque changement de `tools/`.

Reste SP1 du 2005-08-06 (`--code SP1C`) : Embodiment of Apophis est un Piège qui devient un monstre, mécanique absente du
moteur (`c.data.monster()` est null pour un Piège en Zone Monstre). À faire comme primitive « Piège-Monstre », avant l'import.

Blue-Eyes Shining Dragon (MOV) reste sans Fusion à sacrifier tant que « Blue-Eyes Ultimate Dragon » (promo Shonen Jump
Vol. 4, Issue 1, 2006) n'est pas importé : à prendre en case 23c.
