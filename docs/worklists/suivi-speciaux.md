PRÊT À FUSIONNER : 41cbdf4, produits SDDE, SD1, SD2, WC5, SP1F, DR1, DL7, SD3, SD4, SP1L (10 cartes nouvelles, SpecialScriptsL ; + PROCEDURE_BANISHES_FROM_FIELD, forbidTributeThisTurn, NEGATE_SPELLS porté par un monstre), tests passés : SpecialBatchLTest 12/12, SpecialBatchKTest 18/18, SpecialSetsTest 5/5, LobDataAndBotTest 14/14, CardTextAuditTest 1/1

PRÊT À FUSIONNER : 24926e0, produits DB1, DBT, JMPS, TP5, CMC, DL6, MC1, SJC, HL1C, JMP3 (13 cartes nouvelles, SpecialScriptsK), tests passés : SpecialBatchKTest 18/18, SpecialSetsTest 5/5, LobDataAndBotTest 14/14, CardTextAuditTest 1/1

# Suivi — agent « spéciaux » (case 23, branche `agent/speciaux`)

| Morceau | État |
|---|---|
| 23a socle (onglets, vente, contenu fixe, import) | **prêt à fusionner** (3f15885 après rebase, CI verte sur 058a306 : run 51154726840) |
| 23b SDK + SDY (22 cartes, boutique triée par date, prix du propriétaire) | **prêt à fusionner** (CI verte : run 51161180421) |
| 23b suite : DDS (2002-03-19), exemplaire SDY du 2001-01-01, puis TP1, SRL, TP2… | à faire |

## Choix faits (à confirmer par le propriétaire)

- Prix (décidés par le propriétaire le 2026-12-22, `price` dans `boosters/*_special.json`) : deck de démarrage ou de structure
  1000 (contenu fixe, deck entier), pack de tournoi 80 (3 cartes au hasard), promo 150 (1 carte au hasard du lot).
- Onglet « Spéciales » : tri par date de sortie, cadenas avant la sortie, aperçu du contenu avant achat.
- Un produit spécial ne sort ni des coffres ni du Booster aléatoire ; `boosters.disabled` le retire de la vente.
- Decks de structure : un exemplaire de chaque carte pour l'instant (l'API ne donne pas les doubles).

## Améliorations de méthode

- Un produit spécial n'a presque pas de câblage : `SetImporter --special …`, une ligne dans `SealedBoosters.BUNDLED`, et les
  scripts dans `cards/special`. `RealDuel`, les bots, l'audit et `SpecialSetsTest` (scripts complets, produit ouvrable) prennent
  tout seuls chaque `sets/*.json` de catégorie `special`.
- `CardTextAuditTest` et les fuzz prennent plusieurs minutes : compiler une fois, puis une JVM par classe en parallèle (4) au lieu
  d'une seule JVM pour tout.
- Une réimpression doit avoir exactement le même texte que dans son extension (sinon « Card id conflict ») : Two-Pronged Attack est
  corrigé à la main dans `lob.json`, à recopier à chaque import.
- `markUsedThisTurn` est oublié quand la carte change de zone ; pour un effet « plus tard ce tour » d'une Magie, utiliser
  `markUsedOncePerDuel` avec le numéro du tour (Last Will).
