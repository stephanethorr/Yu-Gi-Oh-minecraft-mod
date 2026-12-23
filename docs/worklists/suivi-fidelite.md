# Suivi de l'agent « fidélité » (branche `agent/fidelite-2`)

**PRÊT À FUSIONNER : fefb0e1**, lot O (`FidGapsOTest`) : Strike Ninja (une fois par tour par nom), Agido (dé obligatoire), Howling Insect,
Masked Dragon, Horn of Light et Spirit of the Pharaoh (moment manqué). Tests passés : toute la suite sauf fuzz et duels de bots (2014),
plus le fuzz IOC, AST et SOD.

**PRÊT À FUSIONNER : 9b2c742**, lot N (`FidGapsNTest`) : 15 cartes de plus ciblent à l'activation (Bite Shoes, Miracle Dig, Destruction Ring,
Pixie Knight, Battery Charger, Aussa, Wynn…) ; 7 anciens tests adaptés, ils activaient la carte sans cible. Tests passés : toute la
suite sauf fuzz et duels de bots (2008), plus le fuzz LOD, IOC, AST, SOD, TLM et RDS.

**PRÊT À FUSIONNER : 747f723**, lot M (`FidGapsMTest`) : 11 cartes qui modifient ATK/DEF s'activent en Damage Step avant le calcul (Rush
Recklessly, Limiter Removal, Rising Energy, Rare Metalmorph…). Tests passés : toute la suite sauf fuzz et duels de bots (1993), plus le
fuzz CRV, IOC, FET, RDS, SOI et AST.

**PRÊT À FUSIONNER : 12489f0**, lot L (`FidGapsLTest`) : 18 « When … : you can » manquent leur moment (Marauding Captain, Manju,
Pinch Hopper, Mobius, Bubbleman…). Tests passés : toute la suite sauf fuzz et duels de bots (1980), plus le fuzz LOD, CRV et TLM.

**PRÊT À FUSIONNER : 2e925fe**, lot K (`FidGapsKTest`) : 25 cartes ciblent à l'activation au lieu de choisir à la résolution (Crass Clown,
Tornado Bird, Orca Mega-Fortress, Hade-Hane…) ; 9 anciens tests adaptés, ils supposaient le choix à la résolution.
Tests passés : toute la suite sauf fuzz et duels de bots (1960), plus le fuzz LOD, DCR, IOC, AST, SOD et FET.

**PRÊT À FUSIONNER : 02cbaad**, lot J (`FidGapsJTest`) : monstres insensibles aux Magies (Messenger of Peace, Swords of Revealing Light,
Level Limit - Area B…), Cyber Barrier Dragon, Super Junior Confrontation, D.D. Guide, Dark Sage. Tests passés : toute la suite sauf
fuzz et duels de bots, plus le fuzz SOI et SOD (40 duels chacun, avant rebase).

**Pour l'agent « spéciaux »** (`cards/special`, interdit ici) : Goblin Fan (`SpecialScriptsG`, l'effet FLIP du monstre détruit se
déclenche encore) et Metalmorph (`SpecialScriptsD`, Invocation depuis le Deck par un effet au lieu d'une procédure) restent ouverts.
Shadow Spell (`SpecialScriptsH`) et Aqua Chorus (`SpecialScriptsI`) : ajouter `.allowedInDamageStep()` à leur activation, comme Metalmorph (EDOPro).

Tâche : supprimer les écarts connus de `docs/CARD_FIDELITY.md`, de LOB à SOI. Un lot = une famille + un test par carte.

## Pistes à vérifier (comparaison des scripts avec EDOPro, LOB à SOI)

- Cible choisie à la résolution : Riryoku Field, Tutan Mask, Great Dezard, Serial Spell, Fiend's Hand Mirror, Desrook Archfiend.
- Déclencheur facultatif ici, obligatoire dans EDOPro : Cyber Raider, Necklace of Command, Spirit of the Pot of Greed. L'inverse : Ordeal of a Traveler.
- Méthode : comparer type, cible, moment manqué, Damage Step et limite par tour de chaque effet avec `c<ID>.lua` (lire, ne pas copier).

## Pour les autres agents

- Import d'une extension : une Fusion sans `materials` dans `cards/<set>.json` est impossible à Invoquer ; `FidGapsGTest` le signale.
  « "X" + 1 <Type>-Type monster » : mettre seulement l'identifiant de X. King Dragun attend « Lord of D. » (17985575, SDK).
