**EN COURS : 60/60 cartes scriptées, CI complète en attente**

# Suivi EOJ (case 24q, branche `agent/eoj`)

- [x] Import (60 cartes, 5 Fusions à effet comprises) et câblage
- [x] Lot A : 23 cartes, Magies et Pièges (`EojScriptsA`, `EojBatchATest`)
- [x] Lot B : 28 cartes, monstres et Fusions (`EojScriptsB`, `EojBatchBTest`)
- [x] Lot C : 9 cartes à mécanique propre (`EojScriptsC`, `EojBatchCTest`)
- [ ] CI complète (`build.yml` lancé à la main sur la branche)

## Pour la fusion

- Conflits possibles (ajouts au même endroit qu'une autre extension, garder les deux) : `SealedBoosters`, `RealDuel`, `BuiltinCardScripts`,
  `LobDataAndBotTest`, `FocusFuzzTest`, `EffectParts.RestrictionKind` (fin de l'énumération), fichiers de langue.
- Pas essayé à la main en jeu : bouton « Cimetière : <Magie> » (Diamond Dude), Jeton Option, nombre de Sacrifices demandé pour Ohka et Goryu.
- Tests des règles ajoutées : dans `core` (`EojBatch*Test`, avec les vraies cartes), pas dans `engine/src/test`.

## Bug de données hors EOJ (à corriger par le chef)

Des Fusions citent des matériels dont l'identifiant n'existe pas dans le mod (autre illustration) : elles sont impossibles à Invoquer avec
les vrais matériels. À corriger dans `cards/<set>.json` : Rampart Blaster (een, 58932615 → 58932616), Tempest (een, 21844576 → 21844577),
Dark Flare Knight (dcr) et Dark Paladin (mfc) (46986414 → 36996508, Dark Magician), Gatling Dragon (fet, 81480461 → 81480460,
Barrel Dragon). Fait pour les Fusions EOJ. Un test « chaque `materials` existe dans le catalogue » empêcherait le retour du bug.

## Notes pour ROADMAP.md

- Case 24q à cocher ; suite : 24r, POTD.
- Cartes absentes des données du mod : « Elemental HERO Necroshade » (matériel de Necroid Shaman : substitut obligatoire, ex. King of the
  Swamp) et « Helios - The Primordial Sun » (Macro Cosmos : l'Invocation facultative est sans effet).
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
