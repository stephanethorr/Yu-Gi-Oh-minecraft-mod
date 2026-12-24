# Retour du lot D

**Fait** : les 29 cartes, `AnprLotDTest` (52 tests, fuzz du lot : 240 duels).

**Pas fait** : rien.

**Raccourcis et interprétations** (à corriger si le propriétaire voit autrement)
- « Quitte le Terrain par un effet de carte » (Lumina) = parti pendant la résolution d'un maillon ; une destruction hors chaîne (règle continue) ne compte pas.
- Magicienne Solitaire : demande une Demoiselle de Niveau 4 ou plus (on ne peut pas réduire de 3 sinon).
- Changement de Destinée : demande au moins un monstre face recto, tous des Demoiselles.
- Dragon des Étoiles Majestueux : les effets copiés ont tous le même bouton « Effet copié ».

**Fichiers communs modifiés** : `DuelEngine`, `EffectContext`, `EffectDefinition` (`withKey`), `EffectParts` (3 `RestrictionKind`),
`DuelEvent` (`LevelIncreased`, interne), `ProtocolCodec`, `MaterialRules` (« "A" + "B" + 1 non-Tuner », « Synchro d'un monstre "X" »),
`DuelScreen` (libellé des effets copiés), langues fr/en.

**À essayer à la main**
- Dragon des Étoiles Majestueux : utilise « Copier un effet » sur un monstre adverse, puis le bouton « Effet copié ».
- Néosphère des Ténèbres : quand l'adversaire attaque, envoie un Démon du Terrain et un de la main pour l'Invoquer.
- Simorgh des Ténèbres : essaie « Depuis la main » et « Du Cimetière », et vérifie que l'adversaire ne peut plus rien Poser.
- Absorption Spirituelle : une fois au Cimetière, reprends-la à la place de ta pioche.
- Fortune Familiale : choisis les 2 Demoiselles à la Standby Phase suivante.

**Idée pour la suite** : un helper de test `d.untilQuestion()` (avancer jusqu'au prochain choix), réécrit à la main dans plusieurs tests.
