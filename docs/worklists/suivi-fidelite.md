# Suivi de l'agent « fidélité » (branche `agent/fidelite`)

Tâche : supprimer les écarts connus de `docs/CARD_FIDELITY.md`, de LOB à CRV. Un lot = une famille + un test par carte.

## Prêt à fusionner

- **Lot F** (`FidGapsFTest`) : vraies ATK/DEF d'origine (Lost Guardian, Megarock Dragon, King of the Skull Servants, Tyranno Infinity,
  Behemoth, UFOroid Fighter ; Shield & Sword échange aussi une DEF d'origine remplacée) et « devient N ce tour » (Cybernetic Magician,
  Micro Ray, Catnipped Kitty, Triangle Ecstasy Spark).
- **Lot G** (`FidGapsGTest`) : écarts IOC (Dark Magician of Chaos, Manticore, Gora Turtle, Dimension Fusion, Balloon Lizard, Spirit of the
  Pot of Greed). Bug trouvé en chemin : **UFOroid Fighter et King Dragun ne pouvaient pas être Invoqués par Fusion** (`materials` absent).

## Pour les autres agents

- Import d'une extension : une Fusion sans `materials` dans `cards/<set>.json` est impossible à Invoquer ; `FidGapsGTest` le signale.
  « "X" + 1 <Type>-Type monster » : mettre seulement l'identifiant de X. King Dragun attend « Lord of D. » (17985575, SDK).
