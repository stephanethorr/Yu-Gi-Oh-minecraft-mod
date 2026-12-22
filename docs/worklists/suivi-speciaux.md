# Suivi — agent « spéciaux » (case 23, branche `agent/speciaux`)

| Morceau | État |
|---|---|
| 23a socle (onglets, vente, contenu fixe, import) | codé, tests ciblés verts, CI à vérifier |
| 23b SDK + SDY | en cours |

## Choix faits (à confirmer par le propriétaire)

- Prix : deck de démarrage 300 (les 50 cartes, un exemplaire de chaque). Promos : « pochette surprise » d'une carte (100).
- Un produit spécial ne sort ni des coffres ni du Booster aléatoire ; `boosters.disabled` le retire de la vente.
- Decks de structure : un exemplaire de chaque carte pour l'instant (l'API ne donne pas les doubles).

## Améliorations de méthode

- Un produit spécial n'a presque pas de câblage : `SetImporter --special …`, une ligne dans `SealedBoosters.BUNDLED`, et les
  scripts dans `cards/special`. `RealDuel`, les bots, l'audit et `SpecialSetsTest` (scripts complets, produit ouvrable) prennent
  tout seuls chaque `sets/*.json` de catégorie `special`.
