# Retour du lot C

**Fait** : les 28 cartes (scripts `CrmsScriptsC` / `RgbtScriptsC`, tests `CrmsCTest` / `RgbtCTest`, 240 parties de bots ciblées, libellés fr/en).

**Pas fait** : rien.

**Raccourcis**
- Morphtronic Forcefield : un effet non ciblé qui peut détruire des monstres est considéré comme menaçant vos Morphtronic.
- Summon Reactor SK : brûle à la première Invocation vue par la carte, même si une autre a eu lieu avant son arrivée ce tour.
- Dimension Fortress Weapon : la carte reste dans le Deck, mais un coût qui l'enverrait n'est pas refusé à l'activation.

**Fichiers communs modifiés** : `DuelEngine`, `EffectContext` (`negateEffectsThisBattlePhase`), `EffectDefinition` (`attackTribute(filtre)`),
`EffectParts` (`NO_DECK_TO_GRAVEYARD`, `THIRD_ATTACK`, `MAY_DESTROY_INSTEAD`), `MaterialRules` (Torapart), `en_us.json`, `fr_fr.json`,
`SynchroTest` (`summonOf` visible). Nouvelle aide de test : `LotCFuzz`.

**À essayer à la main**
- Morphtronic Slingen en Défense : quand il va être détruit, une question propose un autre Morphtronic à sa place (on peut refuser).
- Power Tool Dragon équipé : quand il va être détruit, on peut envoyer une Magie d'Équipement à la place ; son bouton pioche 1 Équipement sur 3.
- Hydra Viper : chaque attaque demande un monstre Aqua à Sacrifier, jusqu'à 3 attaques.
- Scanner : cibler un monstre banni adverse, son nom et ses stats changent jusqu'à la End Phase.
- Flying Fortress SKY FIRE : au tour adverse, propose de détruire la carte Invoquée ou Posée.

**Idée pour la suite** : généraliser `LotCFuzz` (liste de noms + Extra Deck) dans `FocusFuzzTest` pour que chaque lot écrive son fuzz en une ligne.
