# Retour du lot F

**Fait** : les 28 cartes (scripts dans `RgbtScriptsF`, tests dans `RgbtFTest`, fuzz du lot 250 parties), Jeton Guerrier de Pierre,
libellés fr/en.

**Pas fait** : rien du lot ; les cartes n'ont pas été essayées en jeu.

**Raccourcis**
- Level Warrior : le Niveau 2 est demandé juste après l'Invocation Normale (pas avant).
- Rockstone Warrior : « attaquant » = détruit au combat pendant le tour de son contrôleur.
- Pride of the Weak : le monstre qui détruit doit survivre au combat.
- Skull Flame : « pas de Battle Phase » = effet proposé seulement en Main Phase 1.

**Fichiers communs modifiés** : `DuelEngine` (Niveau fixé `LEVEL_FIXED_KEY`, unicité par archétype, échange ATK/DEF d'origine,
Niveau Synchro réduit, 3 Sacrifices interdits à la Pose, `leftByOwnRule`), `EffectContext`, `EffectParts` (3 `RestrictionKind`),
`MaterialRules` (« 2 or more non-Tuner »), `ClientCardData` (Jeton), `en_us.json`, `fr_fr.json`.

**À essayer à la main**
- Level Warrior : Invoque-le sur un Terrain vide et vérifie que la question « Niveau 2 ou 3 » s'affiche.
- Ojama Country : avec un Ojama face recto, vérifie que l'ATK et la DEF affichées des monstres sont échangées.
- Ojama Red : Invoque-le Normalement et choisis plusieurs Ojama de ta main.
- Winged Kuriboh LV9 : vérifie qu'il n'est proposé depuis la main qu'à partir du maillon 3.
- Road Warrior : vérifie que le menu Synchro propose Road Synchron + 2 non-Syntoniseurs.
- Beast King Barbaros : Sacrifie 3 monstres et vérifie que le Terrain adverse est détruit.
- Rockstone Warrior : attaque plus fort que lui et vérifie que les 2 Jetons apparaissent avec leur nom.

**Idée d'amélioration** : mettre les petites aides des lots (`on`, `rule`, `me`, recherche, Invocation d'une carte choisie) dans
une seule classe publique au lieu de les recopier dans chaque fichier de scripts.
