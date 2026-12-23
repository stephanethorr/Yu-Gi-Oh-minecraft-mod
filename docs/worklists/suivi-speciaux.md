PRÊT À FUSIONNER : b972e3e, SP1C et SDYS (SpecialScriptsN), mécanique Piège-Monstre, prix DB1/DB2/DR1 100 pour 9 cartes ; client : stats d'un Piège-Monstre (DuelScreen, non compilé ici), tests passés : SpecialBatchNTest 6/6, M 9/9, L 12/12, K 18/18, J 20/20, SpecialSetsTest 5/5, LobDataAndBotTest 14/14, CardTextAuditTest 1/1, RarityDataTest 1/1, EffectLabelsTest 2/2

PRÊT À FUSIONNER : cbef67f, produits TP6, DL8, DB2, TYL, WCS5 (SpecialScriptsM) ; client : 3 Sacrifices pour Xexex et Eternia (non compilé ici), tests passés : SpecialBatchMTest 9/9, L 12/12, K 18/18, J 20/20, SpecialSetsTest 5/5, LobDataAndBotTest 14/14, CardTextAuditTest 1/1, RarityDataTest 1/1, EffectLabelsTest 2/2

PRÊT À FUSIONNER : 41cbdf4, produits SDDE, SD1, SD2, WC5, SP1F, DR1, DL7, SD3, SD4, SP1L (10 cartes nouvelles, SpecialScriptsL ; + PROCEDURE_BANISHES_FROM_FIELD, forbidTributeThisTurn, NEGATE_SPELLS porté par un monstre), tests passés : SpecialBatchLTest 12/12, SpecialBatchKTest 18/18, SpecialSetsTest 5/5, LobDataAndBotTest 14/14, CardTextAuditTest 1/1

PRÊT À FUSIONNER : 24926e0, produits DB1, DBT, JMPS, TP5, CMC, DL6, MC1, SJC, HL1C, JMP3 (13 cartes nouvelles, SpecialScriptsK), tests passés : SpecialBatchKTest 18/18, SpecialSetsTest 5/5, LobDataAndBotTest 14/14, CardTextAuditTest 1/1

# Suivi — agent « spéciaux » (case 23, branche `agent/speciaux`)

| Morceau | État |
|---|---|
| 23a socle (onglets, vente, contenu fixe, import) | **prêt à fusionner** (3f15885 après rebase, CI verte sur 058a306 : run 51154726840) |
| 23b SDK + SDY (22 cartes, boutique triée par date, prix du propriétaire) | **prêt à fusionner** (CI verte : run 51161180421) |
| 23b suite : tous les produits jusqu'à CRV | voir les lignes PRÊT À FUSIONNER |

## Choix faits (à confirmer par le propriétaire)

- Onglet « Spéciales » : tri par date de sortie, cadenas avant la sortie, aperçu du contenu avant achat.
- Un produit spécial ne sort ni des coffres ni du Booster aléatoire ; `boosters.disabled` le retire de la vente.
- Decks de structure : un exemplaire de chaque carte pour l'instant (l'API ne donne pas les doubles).

- Prix (règle du propriétaire du 2026-12-23) : deck de démarrage ou de structure 1000 (deck entier) ; pack de tournoi et petit pack 80 ;
  promo, tin ou carte de championnat 150 (1 carte) ; gros booster de réimpression (DB1, DB2, DR1) 100 (9 cartes : 8 communes + 1 rare
  ou mieux). Type nouveau = prix du type le plus proche, noté ici.
- Codes uniques : JMPS (JMP suédois), HL1C, JMP3, SDDE (Structure Deck Deluxe), SP1F (FET), SP1L (TLM), SP1C (CRV), SDYS (exemplaire Summoned Skull), WCS5.
- Prix par le type le plus proche : exemplaire SDY et avant-premières = promo (150).

## Notes pour les fichiers du chef

- ROADMAP : case 23 finie, tous les produits jusqu'à CRV sont importés.
- CARD_FIDELITY, mécaniques : Piège-Monstre = `ctx.specialSummonAsTrapMonster(monstre, position)` (Embodiment of Apophis) : la carte est
  `isMonster()` ET `isTrap()` (`CardInstance.isTrapMonster()`), listée dans `spellTraps()` et par `Filters.spellTrapOnField()`.
- CARD_FIDELITY, écarts : un Piège-Monstre ne peut pas être mis face verso (Book of Moon) ; il n'occupe que la zone Monstre. Il est dans
  `monsters()` ET `spellTraps()` : un script qui additionne les deux le compte deux fois (Chaos Emperor Dragon : +300, Secret Barrel : +200) :
  ajouter `.distinct()` dans IocScriptsA, MfcScripts (hors de mes fichiers). Un script qui teste `zone() == SPELL_TRAP_ZONE` ne le voit pas.
- CARD_FIDELITY, écarts : Makyura = un seul Piège de la main par tour, consommé même si l'activation est annulée ; « wins the
  Match » (Xexex, Eternia) = duel gagné, comme Ulevo ; Big Shield Gardna annule sans maillon visible, comme Mid Shield Gardna.
- CARD_FIDELITY, mécaniques : 1 Piège de la main ce tour = `ctx.allowTrapFromHandThisTurn()` (Makyura) ; procédure qui bannit du
  Terrain = `banishingProcedure` + `PROCEDURE_BANISHES_FROM_FIELD` (Vampire Genesis) ; pas de Sacrifice ce tour =
  `ctx.forbidTributeThisTurn` (Mind Control) ; Toon Invocable normalement = `SpecialScriptsK.toon(effet)`.
- AGENT_START : `NEGATE_SPELLS` marche aussi sur un monstre (Silent Swordsman LV7) ; un Toon adverse est reconnu par sa capacité TOON.
- Banlist : aucune modification. Cartes nouvelles à vérifier selon les dates : Cyber-Stein, Makyura, Mind Control.

## Améliorations de méthode

- Fuzz ciblé d'un lot (~5 s) : `FocusFuzzTest.run(60, graine, decks)` avec les noms du lot, dans le test du lot (modèle :
  `SpecialBatchKTest`) : il trouve les `threatensMonsters` oubliés sans attendre le long fuzz.

- Un produit spécial n'a presque pas de câblage : `SetImporter --special …`, une ligne dans `SealedBoosters.BUNDLED`, et les
  scripts dans `cards/special`. `RealDuel`, les bots, l'audit et `SpecialSetsTest` (scripts complets, produit ouvrable) prennent
  tout seuls chaque `sets/*.json` de catégorie `special`.
- `CardTextAuditTest` et les fuzz prennent plusieurs minutes : compiler une fois, puis une JVM par classe en parallèle (4) au lieu
  d'une seule JVM pour tout.
- Une réimpression doit avoir exactement le même texte que dans son extension (sinon « Card id conflict ») : Two-Pronged Attack est
  corrigé à la main dans `lob.json`, à recopier à chaque import.
- `markUsedThisTurn` est oublié quand la carte change de zone ; pour un effet « plus tard ce tour » d'une Magie, utiliser
  `markUsedOncePerDuel` avec le numéro du tour (Last Will).
