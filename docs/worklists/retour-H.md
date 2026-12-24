# Retour lot H (31 Magies et Pièges)

**Fait** : les 31 cartes (`CrmsScriptsH` 9, `RgbtScriptsH` 22), un test de comportement au moins par carte (`CrmsHTest`, `RgbtHTest`),
fuzz de 240 parties sur le lot, libellés fr/en, Jeton Archdémon du Cauchemar (fiche client). **Pas fait** : rien du lot ;
cas Duel en Équipe et contrôle volé non testés carte par carte.

**Raccourcis**
- Fake Explosion est activable même sans Summon Reactor SK en main ni au Cimetière.
- Bone Temple Block exige un monstre de Niveau 4 ou moins dans les deux Cimetières avant la défausse.
- Wonder Clover, Ebon Arrow, Shining Silver Force, etc. : textes anciens « select » traités comme un ciblage ou un choix à la résolution.
- Tuner Capture ne cible pas (Syntoniseur choisi à la résolution).

**Fichiers communs modifiés** : `EffectContext`, `DuelEngine` (6 primitives : `changeLevelThisTurn`, `lowerLevelOnField`,
`redirectDoubleDamage`, `protectBattlersThisBattle`, `afterThisDamageCalculation`, `activatedOnSpecialSummon`),
`ClientCardData`, `en_us.json`, `fr_fr.json`.

**À essayer à la main**
- Star Blast : payez 1000 LP avec les boutons de montant, puis Invoquez sans Sacrifice un Niveau 6 de votre main.
- Attack of the Cornered Rat : quand votre petit Monstre Normal combat, choisissez un montant et voyez l'ATK adverse baisser.
- Half or Nothing : activez-la pendant l'attaque adverse ; l'adversaire doit voir les deux boutons.
- Nightmare Archfiends : les 3 Jetons s'affichent chez l'adversaire et lui coûtent 800 LP chacun quand ils sont détruits.
- Berserking : bouton « Furie », choisissez 2 Bêtes puis celle qui perd la moitié de son ATK.
- Fake Explosion : après le combat, choisissez le Réacteur puis sa position.

**Idée pour la suite** : mettre dans `RealDuel` les aides `option(i)` (question à boutons) et `emptyHand(joueur)` recopiées de test en test
(la main de départ est pleine de Beaver Warrior et fausse les conditions « depuis la main »).
