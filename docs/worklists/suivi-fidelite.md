# Suivi de l'agent « fidélité » (branche `agent/fidelite-2`)

**PRÊT À FUSIONNER : 02cbaad**, lot J (`FidGapsJTest`) : monstres insensibles aux Magies (Messenger of Peace, Swords of Revealing Light,
Level Limit - Area B…), Cyber Barrier Dragon, Super Junior Confrontation, D.D. Guide, Dark Sage. Tests passés : toute la suite sauf
fuzz et duels de bots, plus le fuzz SOI et SOD (40 duels chacun, avant rebase).

**Pour l'agent « spéciaux »** (`cards/special`, interdit ici) : Goblin Fan (`SpecialScriptsG`, l'effet FLIP du monstre détruit se
déclenche encore) et Metalmorph (`SpecialScriptsD`, Invocation depuis le Deck par un effet au lieu d'une procédure) restent ouverts.

Tâche : supprimer les écarts connus de `docs/CARD_FIDELITY.md`, de LOB à CRV. Un lot = une famille + un test par carte.

## Pour les autres agents

- Import d'une extension : une Fusion sans `materials` dans `cards/<set>.json` est impossible à Invoquer ; `FidGapsGTest` le signale.
  « "X" + 1 <Type>-Type monster » : mettre seulement l'identifiant de X. King Dragun attend « Lord of D. » (17985575, SDK).
