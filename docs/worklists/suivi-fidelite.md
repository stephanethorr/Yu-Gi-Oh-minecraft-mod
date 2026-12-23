# Suivi de l'agent « fidélité » (branche `agent/fidelite-2`)

**PRÊT À FUSIONNER : 9df17d0**, lot P (`FidGapsPTest`) : Serial Spell choisit ses propres cibles, Cyber Raider obligatoire, Desrook Archfiend et
Fiend's Hand Mirror ciblent à l'activation, Great Dezard et Fushioh Richie annulent par un maillon. Moteur : `Targeting.copying`, dernière
option d'un groupe `#` obligatoire. Tests passés : toute la suite sauf fuzz et duels de bots (2023), plus le fuzz RDS, IOC, PGD, DCR et toutes cartes.
(Lots J à O : déjà dans `main`.)

**Pour l'agent « spéciaux »** (`cards/special`, interdit ici) : Goblin Fan (`SpecialScriptsG`, l'effet FLIP du monstre détruit se
déclenche encore) et Metalmorph (`SpecialScriptsD`, Invocation depuis le Deck par un effet au lieu d'une procédure) restent ouverts.
Shadow Spell (`SpecialScriptsH`) et Aqua Chorus (`SpecialScriptsI`) : ajouter `.allowedInDamageStep()` à leur activation, comme Metalmorph (EDOPro).

Tâche : supprimer les écarts connus de `docs/CARD_FIDELITY.md`, de LOB à SOI. Un lot = une famille + un test par carte.

## Comparaison avec EDOPro (LOB à SOI)

- Écarts voulus, le texte de la carte prime : Necklace of Command et Spirit of the Pot of Greed restent facultatifs, Ordeal of a Traveler obligatoire.
- Méthode : comparer type, cible, moment manqué, Damage Step et limite par tour de chaque effet avec `c<ID>.lua` (lire, ne pas copier).

## Pour les autres agents

- Import d'une extension : une Fusion sans `materials` dans `cards/<set>.json` est impossible à Invoquer ; `FidGapsGTest` le signale.
  « "X" + 1 <Type>-Type monster » : mettre seulement l'identifiant de X. King Dragun attend « Lord of D. » (17985575, SDK).
