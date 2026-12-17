# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)

Deux agents en parallèle (`docs/FIDELITY_AGENT.md`) : les écarts de `CARD_FIDELITY.md` sont à l'agent « fidélité » (branche `fidelity/travail`) ; la case 24 à l'agent « extensions » (`main`).

24. [ ] **Toutes les extensions, dans l'ordre de sortie** (une sous-case par extension : données via `tools/`,
        déblocage par date, scripts par lots avec tests, test « toutes les cartes à effet ont un script ») :
        - [ ] 24n : Cybernetic Revolution (CRV) — 52/52 (lots A-E), bilan fait (Cyber Dragon semi-limitée). À supprimer quand la CI du push du lot E est verte.
        - [ ] 24o : Elemental Energy (EEN) — suivant : import (`import-set.yml`) puis `tools/wire-set.sh`.
        - [ ] 24p : Shadow of Infinity (SOI)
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
25. [ ] **Fusions à effet jamais scriptées** (les tests `<Set>ScriptCoverageTest` ignorent les Fusions) : 20 restantes,
        liste exacte = `FusionEffectCoverageTest` (Dark Paladin, Thousand-Eyes Restrict, XYZ/XY/YZ/XZ, Ojama King,
        Gatling Dragon, King Dragun, Flame Wingman, Thunder Giant, Robolady/Roboyarou, Reaper on the Nightmare…).
        Une Fusion se branche avec `r.register` (pas `add` : SCRIPTED fournit les Decks principaux du fuzz).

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
- 2026-12-17 : retours de jeu : Lightning Vortex ne se défausse plus lui-même (`DISCARD_1` = `discardOne`), Mystic Swordsman LV4 peut être Posé (client), Cyber Twin Dragon attaque 2 fois et Cyber End Dragon perce ; 20 Fusions à effet sans script trouvées (case 25, `FusionEffectCoverageTest`).
- 2026-12-17 : CI 6081506 verte ; CRV lot E (B.E.S. Crystal Core, Dark Catapulter, Batteryman C, Tyranno Infinity, Giant Kozaky, Doitsu, Ailin, Des Frog, T.A.D.P.O.L.E., Poison Draw Frog, UFOroid, D.D.M., Patroid) : 52/52 ; `Cost.chooseCount`, compteur visible `shown_counter`, `isSatisfiable` min..max, `MrlScripts.recruiter(id, filtre)` ; bilan CRV : Cyber Dragon semi-limitée.
- 2026-12-17 : CI ace0bb3 verte ; CRV lot D (Steamroid, Skyscraper, Drillroid, Gyroid, Goblin Elite, Lei Lei, Jetroid, Dimension Wall, Prepare to Strike Back, D.D. Trap Hole) : 39/52 ; primitives `ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE`, `TRAPS_FROM_HAND_WHEN_ATTACKED`, `ctx.reflectBattleDamageThisBattle`, `PsvScripts.restAfterAttacking`.
- 2026-12-17 : CI b186446 verte ; CRV lot C (Power Bond, Miracle Fusion, Dragon's Mirror, Fusion Recovery, Wroughtweiler, Bubble Shuffle, Transcendent Wings, Winged Kuriboh LV10, Spark Blaster) : 29/52 ; primitives `fusionSummonBanishingFromFieldOrGraveyard`, `Targeting.oneEach`, `CrvScriptsC.fuse`.
- 2026-12-17 : CI cbb6bce verte ; fidelity/travail fusionnée (CI e39d74f verte) ; CRV lot B (Spiritual Arts ×4, Rising Energy, Cybernetic Magician, Shien's Spy, A Rival Appears!, Conscription) : 20/52 ; primitive `ctx.giveControlUntilEndOfTurn`.
- 2026-12-17 : CI c2a3613 (tests) verte ; CRV lot A (main vide, Cyber Dragon, Archfiend, System Down, Des Croaking…) : 11/52 sur primitives existantes, fuzz CRV.
- 2026-12-17 : CI 0bfc199 verte (TLM close, case 24m supprimée) ; CRV importée et câblée (`tools/wire-set.sh`), 52 cartes classées en 5 lots.
- 2026-12-17 : CI fe60799 verte ; TLM lots E (Magies à coût) F (Pièges déclenchés) G (auras, Doriado) H (pioche adverse) I (face verso, D.D.) : 54/54 ; primitives `ctx.setLevelThisTurn`, `ctx.hasAttribute` + `ALSO_BASIC_ATTRIBUTES`, `FACE_DOWN_NEGATES_TARGETING_SPELL`, `d.untilOffered` ; Brain Control limitée.
- 2026-12-17 : CI 58395b6 verte ; TLM lots C (Chu-Ske/Monk : Legendary Black Belt, Kaminote Blow, Lone Wolf) D (Rocks ×5) : 34/54 ; règles `UNAFFECTED_BY_OPPONENT_MONSTER_EFFECTS`, `DESTROYS_BATTLE_OPPONENTS`, `banishingAtLeastProcedure` + `ctx.banishedForSummon`.
- 2026-12-17 : CI 080a2af verte ; TLM lot B (Ancient Gear ×3, Charmers ×4, Brain Control, Reshef + Final Ritual) : 26/54 ; primitive `ctx.takeControlWhileFaceUp` ; NPE `startDamageStep` (attaquant renvoyé dans le Deck pendant la fenêtre, fuzz Tag) corrigé.
