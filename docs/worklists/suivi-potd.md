**PRÊT À FUSIONNER : 0d3f347, POTD complète (58/58 cartes à effet scriptées, Extra Deck compris, données, booster, câblage), tests passés : Potd* (58), PotdScriptCoverageTest, CardTextAuditTest, EffectLabelsTest, LobDataAndBotTest (14), fuzz POTD, et 76 classes voisines (CRV, FET, EEN, SOI, SOD, TLM, RDS, MRL, spéciaux, Fid*). Pas faits : suite complète, compilation du client Minecraft**

# Suivi POTD (case 24r, branche `agent/potd`)

- [x] Import (60 cartes, 6 Fusions à effet comprises) et câblage

## À savoir pour le chef (à lire avant de fusionner)

1. **Contenu** : POTD complète, 58/58 cartes à effet, un test par carte, Extra Deck compris. CDIP n'est pas commencée. Rien n'a été poussé sur `main`.
2. **Reste à faire par toi** : la suite complète, et la compilation du client par la CI (Fabric est bloqué par le réseau ici). Fichiers client modifiés : `ClientCardData` et une ligne de `DuelScreen`.
3. **Conflits avec `agent/eoj`** : 7 fichiers (`SealedBoosters`, `FocusFuzzTest`, `LobDataAndBotTest`, `RealDuel`, `BuiltinCardScripts`, `en_us.json`, `fr_fr.json`). Garde les lignes des deux côtés, EOJ avant POTD. `setLifePoints` existe dans les deux branches : garde un seul exemplaire.
4. **Historique réécrit** : `agent/potd` a été rebasée sur `main` puis poussée en force. Si tu avais une copie locale de la branche, refais un `git fetch` et repars de `origin/agent/potd`. Rien n'est perdu.
5. **À reporter dans les docs que je n'ai pas le droit de modifier** : la case 24r (`ROADMAP.md`), les écarts de règles (`CARD_FIDELITY.md`), les recettes (`AGENT_START.md`). Les textes sont dans les notes ci-dessous.
6. **Banlist** : conseil, Future Fusion limitée à 1 exemplaire.
7. **Après la fusion** : quand la CI de `main` est verte, donne au propriétaire le lien du `.jar` (règle 15 de `CLAUDE.md`).

## Notes détaillées

- `tools/wire-set.sh` n'ajoute plus la ligne de `SealedBoosters` (il cherche la fin de liste `));`, or les produits spéciaux suivent) : ajoutée à la main.
- Fusion avec EOJ : garder les deux lignes de câblage (`RealDuel`, `LobDataAndBotTest`, `BuiltinCardScripts`, `SealedBoosters`), EOJ avant POTD ; compteur d'extensions du commentaire = 20.
- Interactions EOJ/POTD à relire après fusion : Destiny Mirage et Dasher avec Dreadmaster ; Synthetic Seraphim avec les Contre-Pièges d'EOJ. Aucune carte POTD n'exige une carte EOJ.
- `CardTextAuditTest` ne lit que `*Scripts.java` et `SoiScripts*` : `PotdScripts` ajouté au filtre (à ajouter aussi pour EOJ).
- Repris d'EOJ à l'identique : `EffectContext.setLifePoints` (Dogma) ; à la fusion, garder un seul exemplaire.
- Primitives ajoutées : `canAttackNow`, `DIRECT_ATTACK_DAMAGE_IS_ORIGINAL_ATK`, `CANNOT_BE_BANISHED`, `EFFECTS_CANNOT_BE_NEGATED`, `EffectContext.A_COUNTER` (perte de 300 par Compteur A appliquée par le moteur), `MAY_TRIBUTE_ONE_IF`, `CONTACT_MATERIALS_TO_DECK`, `opponentFieldSpecialSummon`.
- Écart (CARD_FIDELITY) : Synthetic Seraphim : le Jeton arrive toujours en Défense (pas de choix de position).
- Autres primitives : `fusionSummonWithSent`, `fusionMaterialCount`, `ATTACKS_MONSTERS_PER_FUSION_MATERIAL`, `MaterialRules.openEnded` (« "X" + 1+ <Type> monsters »), `normalSummonWithoutTributes(n)`, `copyUntilEndPhase` (nom et effets d'un autre monstre).
- Fusion à nombre de Matériels libre : `fuse` (LOB, CRV, non modifiés) demande 2 Matériels, puis `fusionSummon*` demande les suivants (0 ou plus). Rien à changer dans les scripts de Fusion.
- Neo-Spacian Dark Panther : pendant la copie, les deux joueurs voient l'image et le texte du monstre copié, avec les stats de Dark Panther.
- Écarts (CARD_FIDELITY) : Contact demande le monstre avant d'envoyer les « Chrysalis » ; Mausoleum fait payer avant de choisir le monstre ; Future Fusion montre le monstre et paie depuis le Deck sans substitut ; les Matériels envoyés par Future Fusion ne comptent pas pour De-Fusion ; Royal Writ compte une carte « activée » seulement pour l'activation d'une Magie / d'un Piège.
- Client modifié sans compilation possible ici (Fabric bloqué par le réseau) : `ClientCardData` (Fusions contact au Deck, Alien Skull, Gangi'el) et une ligne de `DuelScreen`. À vérifier par la CI.
- Recette (AGENT_START, §3 bis) : pour vérifier un lot en moins d'une minute, compiler une fois avec `tools/local-test.sh`, puis lancer une JVM par classe en parallèle sur `build/local-test` (tests du lot, `CardTextAuditTest`, `EffectLabelsTest`, `LobDataAndBotTest`, fuzz de l'extension). Monstre lié à une carte (« when this card leaves the field, destroy it ») : `PotdScriptsB.link` + `leftDestroysLinked()` + `linkedDestroysThis()`.
- Banlist : à surveiller, Future Fusion et Chimeratech Overdragon (avec Overload Fusion) ; Future Fusion à 1 exemplaire est le choix prudent.
- Fusion avec `agent/eoj` : conflits attendus dans `SealedBoosters`, `FocusFuzzTest`, `LobDataAndBotTest`, `RealDuel`, `BuiltinCardScripts` et les deux fichiers de langue (lignes ajoutées au même endroit) : garder les deux côtés.
