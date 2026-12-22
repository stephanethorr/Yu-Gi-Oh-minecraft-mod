# Suivi de l'agent « fidélité » (branche `agent/fidelite`)

Tâche : supprimer les écarts connus de `docs/CARD_FIDELITY.md`, de LOB à CRV. Un lot = une famille + un test par carte.

## Prêt à fusionner

- **Lot F** (`FidGapsFTest`) : vraies ATK/DEF d'origine (Lost Guardian, Megarock Dragon, King of the Skull Servants, Tyranno Infinity,
  Behemoth, UFOroid Fighter ; Shield & Sword échange aussi une DEF d'origine remplacée) et « devient N ce tour » (Cybernetic Magician,
  Micro Ray, Catnipped Kitty, Triangle Ecstasy Spark).
- **Lot G** (`FidGapsGTest`) : écarts IOC (Dark Magician of Chaos, Manticore, Gora Turtle, Dimension Fusion, Balloon Lizard, Spirit of the
  Pot of Greed). Bug trouvé en chemin : **UFOroid Fighter et King Dragun ne pouvaient pas être Invoqués par Fusion** (`materials` absent).
- **Lot H** (`FidGapsHTest`) : écarts TLM et CRV (Ancient Gear ×3, Criosphinx, Lone Wolf, Grave Lure, Mid Shield Gardna, Kozaky's
  Self-Destruct Button, Mechanical Hound, Kurogane, D.D. Trap Hole, Jetroid, Dimension Wall, Des Frog). Déjà conforme : Spark Blaster.
- **Lot I** (`FidGapsITest`) : écarts AST, FET et Fusions (Human-Wave Tactics, Dora of Fate, Centrifugal Field, Hex-Sealed Fusion ×3,
  Spiral Spear Strike, Ojama King). L'écran de duel propose 1 seul Sacrifice pour Double Coston et les cartes du même genre (à vérifier
  en jeu). Déjà conformes : The Unhappy Girl, King of the Swamp, Blast Magician, Kangaroo Champ, canons X-Y-Z, Gatling Dragon.
- **Reste** : Mokey Mokey Smackdown (modificateurs d'ATK posés avant la carte ; rare).

Amélioration : `CardTextAuditTest` garde ses recherches en mémoire (6 min → moins de 30 s).

## Pour les autres agents

- Import d'une extension : une Fusion sans `materials` dans `cards/<set>.json` est impossible à Invoquer ; `FidGapsGTest` le signale.
  « "X" + 1 <Type>-Type monster » : mettre seulement l'identifiant de X. King Dragun attend « Lord of D. » (17985575, SDK).
