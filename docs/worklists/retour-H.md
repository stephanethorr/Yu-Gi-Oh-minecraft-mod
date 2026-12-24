# Retour lot H

**Fait** : les 32 cartes, avec tests (`AnprLotHTest`, fuzz 170 parties + 30 en Équipe), Jetons Araignée / Âme / Fantôme, libellés fr/en.

**Pas fait** : rien. À brancher à la fusion (cartes du lot G) :
- « Clear World » doit ignorer un joueur qui a un monstre `IGNORES_CLEAR_WORLD` (Clear Vice Dragon) ;
- « Djinn Releaser of Rituals » : réutiliser `RITUAL_FROM_GRAVEYARD` + effet de clé `ritual_used` (modèle : Djinn Presider) ; ne pas garder
  une 2e mécanique si le lot G en a écrit une ;
- `AnprLotHTest` branche « Ritual of Grace » seulement si le lot G ne l'a pas fait.

**Raccourcis**
- Gemini Soldier détruit au combat (2e fois du tour) : pas d'Invocation (il est déjà redevenu Normal au Cimetière).
- Clear Vice Dragon : « ATK = 2 × la cible » est une aura ; d'autres auras sur lui s'ajoutent. Sa défausse, si le duel a déjà été
  modifié dans la résolution, prend d'office la 1re carte de la main.
- Armed Sea Hunter : un monstre détruit est annulé sans chaîne ; un survivant par l'effet en chaîne.
- Djinn Presider : la pioche est appliquée sans chaîne.
- Imperial Custom : tout Piège-Monstre compte comme Piège Continu.

**Fichiers communs modifiés** : `DuelEngine`, `EffectContext`, `EffectParts` (3 règles en fin d'enum), `LobScripts.fusionOptions`
(Polymerization ne propose plus Armityle ni les canons), `MrlScripts.tributePool`, `FocusFuzzTest` (exception Clear Vice), `GlasScriptsC` (Truckroid plantait sur un Piège-Monstre détruit, trouvé par le fuzz),
`ClientCardData`, langues. Aides des scripts H nommées `cardH`/`effectH`/`ruleH` : un helper `add`/`monsters` d'un fichier `anpr/`
change ce que lit `CardTextAuditTest` pour d'autres cartes.

**À essayer à la main**
- Card Blocker : attaque un de tes monstres, détourne l'attaque sur lui puis choisis 1, 2 ou 3.
- Gaia Plate : à ta Standby Phase, choisis un Rocher à bannir ou rien (la carte part au Cimetière).
- Skill Successor : au tour suivant, clique « Bannir : +800 » depuis le Cimetière.
- Depth Amulet : quand l'adversaire attaque, active-la puis clique « Bloquer » et défausse.
- Battle of the Elements : chaque joueur clique un monstre pour garder son Attribut.
- Tragoedia : « Prendre » (envoie un monstre du même Niveau) et « Copier Niveau ».
- Clear Vice Dragon : quand l'adversaire le détruit, choisis de défausser ou non.
- Level Eater : depuis le Cimetière, cible un monstre de Niveau 5+.

**Idée pour la session suivante** : une aide de test `ritualWith(sacrifices)` dans `TdgsKit` et un `setLifePoints` de test ; côté
moteur, mettre en cache `geminiAwakenedByRule` (vu à chaque échantillon du fuzz avec des Gemini : parties 3 fois plus lentes en Équipe).
