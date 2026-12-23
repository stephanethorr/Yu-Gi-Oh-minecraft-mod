**PRÊT À FUSIONNER : 0fd5505**, EOJ complète : 60/60 cartes scriptées, Extra Deck compris, rebasée sur `main` 5ab9a43.
Tests passés : CI complète 51256248318 (moteur, core, compilation du mod, vrai serveur, vrai client).

# Suivi EOJ (case 24q, branche `agent/eoj`)

- [x] Import (60 cartes, 5 Fusions à effet comprises) et câblage
- [x] Lot A : 23 cartes, Magies et Pièges (`EojScriptsA`, `EojBatchATest`)
- [x] Lot B : 28 cartes, monstres et Fusions (`EojScriptsB`, `EojBatchBTest`)
- [x] Lot C : 9 cartes à mécanique propre (`EojScriptsC`, `EojBatchCTest`)
- [x] CI complète

## Pour la fusion

- Conflits possibles (ajouts au même endroit qu'une autre extension, garder les deux) : `SealedBoosters`, `RealDuel`, `BuiltinCardScripts`,
  `LobDataAndBotTest`, `FocusFuzzTest`, `EffectParts.RestrictionKind` (fin de l'énumération), fichiers de langue.
- Pas essayé à la main en jeu : bouton « Cimetière : <Magie> » (Diamond Dude), Jeton Option, nombre de Sacrifices demandé pour Ohka et Goryu.
- Tests des règles ajoutées : dans `core` (`EojBatch*Test`, avec les vraies cartes), pas dans `engine/src/test`.

- Test de `main` modifié (accord du propriétaire) : `FidGapsGTest` accepte un matériel de Fusion pas encore dans le mod (Necroshade) ;
  la Fusion attend son ajout. Il refuse toujours un mauvais identifiant d'une carte présente.

## Notes pour ROADMAP.md

- Case 24q à cocher ; suite : 24r, POTD.
- Cartes citées mais pas encore dans le mod : « Elemental HERO Necroshade » (matériel de Necroid Shaman) et « Helios - The Primordial Sun »
  (Macro Cosmos). Textes et matériels laissés tels quels (décision du propriétaire) : tout marchera quand elles seront ajoutées.
- Banlist conseillée : fichiers partagés non modifiés. Proposition : pas d'ajout ; à surveiller : Destiny HERO - Diamond Dude (utilise une
  Magie Normale sans payer son coût) et Macro Cosmos / Dimensional Fissure (bloquent les decks Cimetière).

## Notes pour CARD_FIDELITY.md

Mécanique → cartes (primitives ajoutées) :

| Mécanique | Primitive | Carte |
|---|---|---|
| Fixer les Life Points sans gain ni dommages | `ctx.setLifePoints(player, value)` | Life Equalizer |
| Annuler une Invocation et renvoyer le monstre en main | `ctx.negateSummonToHand(monster)` | Forced Back |
| L'adversaire ne peut pas Invoquer Spécialement / Poser ce tour | `OPPONENT_CANNOT_SPECIAL_SUMMON`, `OPPONENT_CANNOT_SET` (`restrictThisTurn`) | Guard Dog, Searchlightman |
| Annuler un Piège qui cible, sans le détruire | `NEGATE_TARGETING_TRAPS_KEEP` | Cyber Phoenix, Voltech Dragon |
| Moins de Sacrifices pour l'Invocation mais pas pour la Pose | `FEWER_TRIBUTES_NOT_FOR_SET` | Majestic Mech - Ohka, Goryu |
| Question posée hors chaîne par un observateur | `ctx.applyOutsideChain(r)` | Layard the Liberator |
| Jeton qui copie en continu un monstre | compteur `DuelEngine.MIRROR_KEY` | Victory Viper XX03, Power Capsule |
| Effet d'une Magie du Cimetière au tour suivant, sans coût | compteur `DuelEngine.USABLE_FROM_GRAVE_KEY` | Diamond Dude |
| Après chaque Contre-Piège | `EojScriptsB.afterEachCounterTrapResolves` | Bountiful Artemis, Layard |
| Monstre lié à la présence d'une autre carte | `ctx.watchEvents(Integer.MAX_VALUE, …)` | Aussa, Eria, Hiita, Wynn |

Écarts ouverts :

- Bountiful Artemis, Layard : l'effet s'applique à la fin de la chaîne entière, pas entre deux maillons (comme Spell Absorption).
- Victory Viper XX03 : l'effet est choisi à l'activation, mais la Magie / le Piège à détruire l'est à la résolution, sans ciblage (comme EDOPro).
- Diamond Dude : une Magie dont l'effet dépend d'une valeur choisie en payant son coût (carte défaussée, LP payés) lit 0, puisque le coût n'est pas payé.

## Notes pour AGENT_START.md

- **Amélioration : vérifier par script les données importées avant de scripter** (chaque `materials` existe dans le catalogue, sinon prendre
  l'identifiant du mod). Le bug des Fusions n'a été vu qu'au lot B, par un test ; `tools/wire-set.sh` pourrait le signaler dès l'import.
- **Amélioration : compiler une fois, puis une JVM par groupe de tests en parallèle** (Eoj*, LobDataAndBotTest en 2 moitiés, fuzz en
  2 morceaux avec `fuzz.skip`) : la vérification d'avant push tient en 1 min.
- `tools/wire-set.sh` n'ajoute pas la ligne de `SealedBoosters` si celle de l'extension précédente n'est pas la dernière : la vérifier.
- `RealDuel.advanceTo(tour, DRAW)` n'aboutit jamais (pas de fenêtre) : viser MAIN1.
- `ctx.sendToDeckBottom` crée une nouvelle instance de la carte : dans un test, comparer le nom, pas l'uid.
