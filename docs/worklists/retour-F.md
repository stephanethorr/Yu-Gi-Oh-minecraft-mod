# Retour lot F

**Fait** : les 27 cartes (`AnprScriptsF`, `SovrScriptsF`), tests `AnprLotFTest` (dont 220 parties de bots lancées une fois, 40 gardées dans le test).
Matériels de tous les Synchros d'ANPR et SOVR testés ; corrigés dans `MaterialRules` : « 2 or more » (minimum réellement vérifié),
« 2+ non-Tuner Zombie monsters », « non-Tuner Gemini », « 1 or more EARTH monsters », Majestic Star Dragon (2 noms + 1).

**Pas fait** : aucune carte.

**Raccourcis** : Armored Axon Kicker lit l'ATK imprimée du monstre détruit (pas son ATK au moment du combat).

**Fichiers communs modifiés** : `MaterialRules`, `DuelEngine` (Compteurs de Garde, `NO_SYNCHRO_SUMMONS`), `EffectContext` (2 constantes),
`EffectParts` (1 `RestrictionKind`), `ClientCardData` (Multi Token 35514097), langues (`ui.marker.shown_guard`).

**Hors lot, à signaler** : « This face-up card on the field cannot be used as a Synchro Material » (Blackwing Vayu) n'est pas lu par `MaterialRules` :
vérifier que son script le bloque.

**À essayer à la main**
- Card Guard : l'Invoquer (+300), donner son compteur à une autre carte, voir « Compteurs de Garde : 1 » puis la carte survivre à une destruction.
- Lord British : détruire un monstre au combat et choisir entre attaque, destruction d'une carte Posée et Jeton Multi.
- Quickdraw Synchron : l'Invoquer en envoyant un monstre de la main, puis Junk Warrior avec lui.
- Discord : l'activer et voir qu'aucun Synchro n'est proposé.

**Idée d'amélioration** : mettre en cache `ruleActive` par état du duel (il balaie toutes les cartes à chaque appel) : les fuzz,
donc la CI, seraient bien plus rapides.
