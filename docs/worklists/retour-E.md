# Retour du lot E

**Fait** : les 28 cartes (`CrmsScriptsE`, `RgbtScriptsE`), tests `CrmsETest` / `RgbtETest`, fuzz de 250 parties.

**Pas fait** : rien.

**Raccourcis**
- Sirène Archère : le monstre équipé est détruit à sa place sans demander (comme les Unions).
- Sanctuaire Verdoyant : Type et Niveau lus au Cimetière (imprimés), pas ceux du Terrain.
- Épine Diabolique : le « et si vous le faites » ne vérifie pas que les 300 dommages ont bien été infligés.

**Fichiers communs modifiés**
- `EffectContext` : `surviveThisBattle(carte)`.
- `EffectParts.RestrictionKind` : `TREATED_AS_PLANT`, `DESTROYS_EQUIP_INSTEAD`.
- `DuelEngine` : les deux règles ci-dessus, `battleSurvivors`.
- Langues fr/en : `ygocraft.ui.action.activate.revive_alien`, `ygocraft.select.deck_shuffle_own`, `ygocraft.select.a_counter_remove`.

**À essayer à la main**
- Canon à Graines : invoquer des Plantes, voir le compteur monter (max 5), puis cliquer le bouton de tir.
- Absorption Super Solaire : sacrifier une petite Plante, choisir une Plante de la main ou du Deck.
- Haie de Défense : la jouer depuis la main pendant le calcul des dommages.
- Ruines Anciennes Code A : retirer 2 Compteurs A (sur 1 ou 2 cartes) pour ranimer un Alien.
- Grenouille Flip Flap : bouton pour la retourner face verso, puis flip pour renvoyer des monstres.
- Sirène Archère : équiper un petit monstre et voir +800 ATK.
- Prison de Lierre : les monstres adverses deviennent Plantes pendant votre tour (affichage du Type à vérifier).

**Idée pour la suite** : une aide de test commune `counters(carte)` et « poser puis activer une carte Continue » dans `TdgsKit`.
