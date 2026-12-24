# Retour du lot C

**Fait** : les 32 cartes (`SovrScriptsC`, `AnprScriptsC`), Jetons Ver et Reptilia (moteur + fiche client), tests `AnprLotCTest` (dont fuzz de 220 Duels).
Suite complète : 363 lancements, 3824 tests réussis, 0 échec ; `tools/mod-compile.sh` OK.

**Pas fait** : pas de test dédié par carte pour le Duel en Équipe et le contrôle volé (seulement les fuzz généraux).

**Raccourcis**
- Gorgone Reptilia retient sa cible à la déclaration d'attaque : un combat forcé sans déclaration n'est pas couvert.
- Appât à Ver : « déjà Invoqué ce tour un Niveau 3/4 » se juge sur le propriétaire du monstre, pas sur celui qui l'a Invoqué.

**Fichiers communs modifiés**
- `DuelEngine` / `EffectContext` : `setFinalAtk` (« l'ATK devient N » tant que face recto ; oublié si retourné face verso).
- `EffectParts.RestrictionKind.PROCEDURE_BANISHES_HAND_FIELD_GRAVEYARD`, `EffectDefinition.alsoBanishingEachProcedure`.
- `ClientCardData` (2 Jetons), `SynchroTest.synchro` rendu visible aux autres tests.

**À essayer à la main**
- Ür Barbarosaure : Invoquez-le en bannissant 1 Machine et 1 Bête-Guerrier pris dans la main, le Terrain et le Cimetière.
- Araignée Matriarche : avec seulement des Insectes au Cimetière, envoyez 2 monstres adverses en Défense pour l'Invoquer.
- Appât à Ver / Créatures Reptilia : choisissez la position des 2 Jetons et vérifiez leur nom et leur image.
- Gorgone Reptilia : attaquez un monstre plus fort, son ATK doit quand même tomber à 0.
- Kuribon : quand il est attaqué, activez-le ; pas de dommage, l'adversaire gagne des LP, Kuribon revient en main.

**Idée** : `CardTextAuditTest` prend ~5 min à lui seul et RgbtETest ~8 min ; profiler les deux raccourcirait nettement la suite.
