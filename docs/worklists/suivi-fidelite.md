# Suivi de l'agent « fidélité » (branche `agent/fidelite`)

Tâche : supprimer les écarts connus de `docs/CARD_FIDELITY.md`. Un lot = une famille + un test par carte.

## Prêt à fusionner (CI 51201895778 verte)

- **Lot J** (`FidGapsJTest`) : Mokey Mokey Smackdown (« devient 3000 », les modificateurs d'avant sont effacés) ; les Magies Continues
  (Swords of Revealing Light…) n'arrêtent plus un monstre insensible aux Magies (Horus LV6, Ultimate Insect LV1…).

## Pour les autres agents

- Import d'une extension : une Fusion sans `materials` dans `cards/<set>.json` est impossible à Invoquer ; `FidGapsGTest` le signale.
  « "X" + 1 <Type>-Type monster » : mettre seulement l'identifiant de X.
