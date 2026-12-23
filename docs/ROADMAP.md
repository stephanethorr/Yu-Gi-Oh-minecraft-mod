# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)

L'agent « chef » est le seul à pousser sur `main` ; les autres travaillent sur des branches `agent/*`.

PRIORITÉ (consigne du propriétaire, 2026-12-17) : AUCUNE nouvelle extension tant qu'une carte d'une extension déjà importée n'a pas de
script (Extra Deck compris). Les tests `<Set>ScriptCoverageTest` comptent maintenant les Fusions à effet (`CardData.needsScript`).

23. [ ] **Produits spéciaux (consigne du propriétaire, 2026-12-22 ; AVANT la case 24o)** : decks de démarrage et de
        structure, packs de tournoi, promos, boîtes… tout ce qui n'est pas une extension classique. Liste complète dans
        l'ordre de sortie : `docs/worklists/produits_speciaux.md` (27 produits restants jusqu'à CRV, 40 cartes manquantes).
        - [ ] 23b : rattrapage dans l'ordre chronologique (fait jusqu'aux Collectible Tins 2004 ; prochain : Dark Beginning 1, 2004-10-12), mêmes exigences qu'une extension
          (scripts, `ScriptCoverageTest`, audit, bots).
        - [ ] 23c : ensuite, ordre chronologique unique : un produit spécial sorti entre deux extensions se fait entre
          les deux (compléter la liste avec les produits sortis après CRV avant de continuer en 24q).

24. [ ] **Toutes les extensions, dans l'ordre de sortie** (une sous-case par extension : données via `tools/`,
        déblocage par date, scripts par lots avec tests, test « toutes les cartes à effet ont un script ») :
        - [ ] 24q : Enemy of Justice (EOJ)
        - [ ] 24r : Power of the Duelist (POTD)
        - [ ] 24s : Cyberdark Impact (CDIP)
        - [ ] 24t : Strike of Neos (STON)
        Outil : `gradle :tools:worklist --args="--set PSV [--scaffold]"` liste les cartes à scripter (texte exact, par
        lots) avec les scripts existants les plus proches (`fichier:ligne`) et le lien du script de référence EDOPro
        (ProjectIgnis, qui suit les décisions officielles : à LIRE pour timing, cibles, coûts, cas limites, jamais à
        copier) ; il ne génère aucune logique de carte : un générateur automatique ferait des cartes moins fiables.
        Quand la liste est finie : ajouter ici les 10 extensions suivantes (ordre de sortie, liste YGOPRODeck) et continuer.
        Une extension trop grosse pour une itération est découpée en sous-cases (données + lots de scripts).
        Pour CHAQUE extension : audit de fidélité carte par carte (texte affiché ↔ script : timing, cibles, coûts, OPT,
        positions), un test par interaction particulière, 50 duels de bots sans erreur moteur avec les extensions
        débloquées, docs/CARD_FIDELITY.md mis à jour (objectif : aucun écart connu).
        Quand TOUTE l'extension est finie (bilan, pas après un lot) : refaire la liste conseillée (voir AGENT_START §6 bis).

## Tests (comment tout vérifier)

- `./gradlew :engine:test :core:test` : tout (rapide, sans Minecraft).
- Duels de test avec les VRAIES données et les vrais scripts : `core/src/test/.../RealDuel.java` (activation seulement
  via ce que l'interface propose : `activatable` + cibles surlignées).
- Bout en bout comme dans le mod : `WireDuelTest` (chaque message passe par `ProtocolCodec`, chaque joueur ne décide qu'avec
  sa vue et son invite ; avec et sans « passer automatiquement »).
- Joueurs aléatoires : `FocusFuzzTest` (effet proposé ⇒ accepté, pas de blocage, pas d'information cachée visible, aucune
  carte perdue) ; plus long : `-Dygocraft.fuzz=600 -Dygocraft.fuzz.all=600`.
- Session cloud sans accès à Maven Central / Fabric : compiler `engine` + `core` avec `javac` (JDK 25 via apt) et lancer
  `junit-platform-console-standalone` (apt `junit5`), Gson pris dans une installation locale ; le module `mod` n'est
  compilé que par la CI GitHub.

## Journal
- 2026-12-23 : fidélité lots J à O fusionnés (cibles choisies à l'activation, « When … : you can » manqués, Damage Step, insensibles aux Magies) ; matériels de 5 Fusions corrigés (Dark Paladin, Dark Flare Knight, Gatling Dragon, Tempest, Rampart Blaster), vérifiés par `FidGapsGTest` ; règle 16 « Produits spéciaux » dans `CLAUDE.md`.
- 2026-12-23 : produits spéciaux de l'été 2004 (EP1K, EP1, WCS, MOV, CT1) : 21 cartes nouvelles ; `tools/local-test.sh --parallel` ; suite : DB1, DBT, JMP suédois, TP5, CMC…
- 2026-12-22 : fusionnés sur `main` : produits spéciaux (onglet « Spéciales », SDK, SDY), fidélité lots F à I, EEN (55/55), SOI (60/60) ; suite : produits spéciaux, dans l'ordre chronologique, avant EOJ.
- 2026-12-22 : consigne du propriétaire : produits spéciaux (case 23, avant EEN) ; `banlist.ban_rules` (bannissement par type, attribut, ATK/DEF/Niveau…, exemples dans `server.default.json`).
- 2026-12-17 : consigne du propriétaire : plus aucune extension tant qu'une carte importée n'a pas de script ; `CardData.needsScript` remet les Fusions à effet dans la worklist et les tests de couverture ; 20 Fusions scriptées (canons X-Y-Z par bannissement via `contactFusion`, Dark Paladin, TER, Reaper, Robos…) ; `NEGATE_FLIP_MONSTERS` sur monstre.
- 2026-12-17 : retours de jeu : Lightning Vortex ne se défausse plus lui-même (`DISCARD_1` = `discardOne`), Mystic Swordsman LV4 peut être Posé (client), Cyber Twin Dragon attaque 2 fois et Cyber End Dragon perce ; 20 Fusions à effet sans script trouvées (case 23 prioritaire ; `CardData.needsScript` les remet dans les tests de couverture et la worklist).
- 2026-12-17 : CI 6081506 verte ; CRV lot E (B.E.S. Crystal Core, Dark Catapulter, Batteryman C, Tyranno Infinity, Giant Kozaky, Doitsu, Ailin, Des Frog, T.A.D.P.O.L.E., Poison Draw Frog, UFOroid, D.D.M., Patroid) : 52/52 ; `Cost.chooseCount`, compteur visible `shown_counter`, `isSatisfiable` min..max, `MrlScripts.recruiter(id, filtre)` ; bilan CRV : Cyber Dragon semi-limitée.
- 2026-12-17 : CI ace0bb3 verte ; CRV lot D (Steamroid, Skyscraper, Drillroid, Gyroid, Goblin Elite, Lei Lei, Jetroid, Dimension Wall, Prepare to Strike Back, D.D. Trap Hole) : 39/52 ; primitives `ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE`, `TRAPS_FROM_HAND_WHEN_ATTACKED`, `ctx.reflectBattleDamageThisBattle`, `PsvScripts.restAfterAttacking`.
- 2026-12-17 : CI b186446 verte ; CRV lot C (Power Bond, Miracle Fusion, Dragon's Mirror, Fusion Recovery, Wroughtweiler, Bubble Shuffle, Transcendent Wings, Winged Kuriboh LV10, Spark Blaster) : 29/52 ; primitives `fusionSummonBanishingFromFieldOrGraveyard`, `Targeting.oneEach`, `CrvScriptsC.fuse`.
- 2026-12-17 : CI cbb6bce verte ; fidelity/travail fusionnée (CI e39d74f verte) ; CRV lot B (Spiritual Arts ×4, Rising Energy, Cybernetic Magician, Shien's Spy, A Rival Appears!, Conscription) : 20/52 ; primitive `ctx.giveControlUntilEndOfTurn`.
