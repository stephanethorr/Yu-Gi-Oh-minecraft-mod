# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)

Deux agents en parallèle (`docs/FIDELITY_AGENT.md`) : les écarts de `CARD_FIDELITY.md` sont à l'agent « fidélité » (branche `fidelity/travail`) ; la case 24 à l'agent « extensions » (`main`).

24. [ ] **Toutes les extensions, dans l'ordre de sortie** (une sous-case par extension : données via `tools/`,
        déblocage par date, scripts par lots avec tests, test « toutes les cartes à effet ont un script ») :
        - [ ] REPRISE (2026-12-16) : 24i AST en cours — 80/101 cartes scriptées (lots A–I : `engine/.../cards/ast/AstScripts{A..I}.java`,
              tests `AstBatch{A..I}Test`). Lot I (Talismans, Sanctuary in the Sky, Dust Barrier, Spell Economics, Protector) NON poussé
              avant la CI : vérifier la CI de main. Reste 21 cartes (`docs/worklists/ast.md` moins `cards/ast/`) : Weapon Change, Blessings of
              the Nile, « 7 », Amplifier, Monster Gate + Enchanting Fitting Room (excavation : primitive à créer), Ninjitsu Art of
              Transformation, Human-Wave Tactics, Dora of Fate, Light of Judgment, The End of Anubis, The Unhappy Girl, Grave Protector
              (primitive « détruit au combat → Deck »), Double Coston, King of the Swamp, The Kick Man, Agents Saturn/Mercury/Venus/Mars,
              Archlord Zerato, Mazera DeVille. Ensuite : `AstScriptCoverageTest` (modèle `IocScriptCoverageTest`), fuzz AST dans
              `FocusFuzzTest`, bots AST dans `LobDataAndBotTest`. Pièges : nouvelle clé de prompt/option/libellé multi-effet = ajouter
              en_us + fr_fr ; tout effet détruisant/défaussant doit déclarer `threatensMonsters/destroysSpellTraps/makesDiscard` ;
              un déclencheur de Magie/Piège teste `zone().isOnField()`. Méthode : `docs/AGENT_START.md` §3 bis.
        - [ ] 24i : Ancient Sanctuary (AST)
        - [ ] 24j : Soul of the Duelist (SOD)
        Outil : `gradle :tools:worklist --args="--set PSV [--scaffold]"` liste les cartes à scripter (texte exact, par
        lots) avec les scripts existants les plus proches (`fichier:ligne`) et le lien du script de référence EDOPro
        (ProjectIgnis, qui suit les décisions officielles : à LIRE pour timing, cibles, coûts, cas limites, jamais à
        copier) ; il ne génère aucune logique de carte : un générateur automatique ferait des cartes moins fiables.
        Quand la liste est finie : ajouter ici les 10 extensions suivantes (ordre de sortie, liste YGOPRODeck) et continuer.
        Une extension trop grosse pour une itération est découpée en sous-cases (données + lots de scripts).
        Pour CHAQUE extension : audit de fidélité carte par carte (texte affiché ↔ script : timing, cibles, coûts, OPT,
        positions), un test par interaction particulière, 50 duels de bots sans erreur moteur avec les extensions
        débloquées, docs/CARD_FIDELITY.md mis à jour (objectif : aucun écart connu).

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

- 2026-12-16 : DCR 24g-4a et 24g-4b-1 faits ; docs nettoyées (cases finies supprimées, historique dans git).
- 2026-12-16 : IOC lots D' à F + 6 dernières cartes + bilan 24h-6 (couverture, 50 duels, fuzz IOC) ; CI des lots A à D verte.
- 2026-12-16 : DCR lots E à H + bilan 24g-6 (couverture, 50 duels, fuzz DCR, banlist after-dcr) ; CI du push précédent : test client corrigé.
