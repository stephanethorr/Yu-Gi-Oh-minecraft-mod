# Retour lot B

**Fait** : les 27 cartes (`AnprScriptsB` : 13 ; `SovrScriptsB` : 14), 35 tests (`AnprLotBTest`, dont 250 duels de bots).

**Pas fait** : aucune carte. Pas de test dédié au Duel en Équipe, aux Jetons ni au contrôle volé.

**Raccourcis**
- Remplacements « you can » (Ghoulungulate, Iron Core Armor) : le joueur n'est interrogé que si le duel n'a pas encore été modifié ;
  après (2e monstre détruit par le même effet), le remplacement est utilisé d'office.
- Core Reinforcement : ATK des dommages = dernière ATK vue avant la destruction.
- « You can return 1 Iron Core » (Tornado, Hydro Barrier) traité comme un coût.

**Fichiers communs modifiés**
- `DuelEngine` : nouvelle règle `GRAVE_BANISH_SUBSTITUTE` ; Équipement « remplacement facultatif » (`OPTIONAL_DESTROYED_INSTEAD`) ;
  les prévisions de combat comptent les modificateurs « calcul des dommages seulement ».
- Bug corrigé dans `destroyAll` : un protecteur détruit en même temps (Energy Bravery et Dark Hole) protège quand même.
- `EffectParts` (1 valeur d'enum), `RgbtScriptsD` (`upkeep` rendu public), `SynchroTest.synchro` (visible dans le paquet), lang fr/en (2 clés).

**À essayer à la main**
- Koa'ki Meiru Maximus : le faire venir en bannissant un Noyau de la main, puis payer (ou non) en End Phase.
- Koa'ki Meiru Ghoulungulate : lancer Dark Hole avec des Koa'ki au Cimetière, on doit proposer d'en bannir un.
- Iron Core Armor : laisser l'entretien détruire le porteur, on doit proposer d'envoyer l'Armure à la place.
- Blizzard Warrior : détruire un monstre au combat, voir la carte du dessus adverse et la laisser dessus ou dessous.

**Idée** : une aide `RealDuel.endTurn()` (et `toUpkeep()`), réécrite ici et utile à tous les monstres à entretien.
