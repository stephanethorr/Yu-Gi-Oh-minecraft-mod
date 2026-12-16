# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)
0a. [ ] **écart : « A, then B » dans un même effet** (CARD_FIDELITY, Vocabulaire) : le moteur traite « then » comme
        « and » (simultanés) ; B devrait pouvoir faire manquer son moment à un « When … : you can » déclenché par A.
        - [ ] `EffectContext.then()` : frontière d'étape dans les événements d'une résolution ;
        - [ ] « manque son moment » calculé sur la dernière étape seulement (« and » : toutes) ;
        - [ ] scripts dont le texte dit « then » passés à `then()`, vérifiés par `CardTextAuditTest`, tests RealDuel.
0b. [ ] **écart : priorité du joueur du tour après sa propre déclaration d'attaque** (Spirit Ryu, LOD lot C) : la
        réponse s'ouvre seulement à l'adversaire, d'où Spirit Ryu utilisable au début du Damage Step.
        - [ ] fenêtre de réponse au joueur du tour d'abord après la déclaration d'attaque (Battle Step) ;
        - [ ] Spirit Ryu sans `allowedInDamageStep` (EDOPro : effet rapide hors Damage Step), tests RealDuel + fuzz.
24. [ ] **Toutes les extensions, dans l'ordre de sortie** (une sous-case par extension : données via `tools/`,
        déblocage par date, scripts par lots avec tests, test « toutes les cartes à effet ont un script ») :
        - [ ] 24g : Dark Crisis (DCR) — 106 cartes, 98 à scripter (liste : `docs/worklists/dcr.md`), découpée :
            - [ ] 24g-4 : lot C — les monstres FLIP et la 1re moitié des monstres à effet + tests ; redécoupé le 2026-12-15 :
                - [ ] REPRISE (2026-12-16) : il reste 41 cartes DCR (+ Dark Flare Knight, non scripté, qui Invoque
                      Mirage Knight). Commence par l'étape 1 de la méthode (AGENT_START §3) : tableau par mécanique.
                      Travail moteur déjà fait pour Lunatite / Blast Held by a Tribute sur la branche `lot-H`
                      (non testé) : à reprendre avec `git merge origin/lot-H`.
                - [ ] 24g-4b-2 : Vampire Lord, Cyber Raider, Reflect Bounder, Different Dimension Dragon, Mirage Knight, Berserk
                      Dragon (+ A Deal with Dark Ruler), Exodia Necross (+ Contract with Exodia)
            - [ ] 24g-5 : lot D — les autres monstres à effet + tests
            - [ ] 24g-6 : bilan DCR — couverture, 50 duels de bots, fuzz, CARD_FIDELITY, liste de cartes interdites
                  conseillée (`docs/banlists/after-dcr.md` + config serveur), pré-version
        - [ ] 24h : Invasion of Chaos (IOC)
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
