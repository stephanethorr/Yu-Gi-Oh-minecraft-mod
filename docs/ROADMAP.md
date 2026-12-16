# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)

Deux agents en parallèle (`docs/FIDELITY_AGENT.md`) : les cases 0a, 0b et les écarts sont à l'agent « fidélité » (branche `fidelity/travail`) ; la case 24 à l'agent « extensions » (`main`).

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
        - [ ] REPRISE (2026-12-16) : IOC lots A à D poussés (CI à vérifier : `gh run list`, corriger si rouge). Prochain : D', puis E (Magies) et F (Pièges).
              Méthode et recettes : `docs/AGENT_START.md` §3 bis ; agent « fidélité » en parallèle : `docs/FIDELITY_AGENT.md`.
        - [ ] 24h : Invasion of Chaos (IOC) — 112 cartes, 102 à scripter (`docs/worklists/ioc.md`), données importées ; lots :
            - [x] A (poussé, CI à vérifier) : 7 monstres « Invocation Spéciale en bannissant du Cimetière » (`IocScriptsA`, `IocBatchATest`)
            - [x] B (poussé, CI à vérifier ; `IocScriptsB`, `IocBatchBTest`) : combat / restrictions de monstres (perforation, attaque directe, 2e attaque, Umi : Enraged Battle Ox, Dark Driceratops,
                  Black Tyranno, Drillago, Amphibious Bugroth, Torpedo Fish, Cannonball Spear Shellfish, Mataza, Berserk Gorilla,
                  Des Kangaroo, Getsu Fuhma, Ryu Kokki, Prickle Fairy, Insect Princess, Invader of Darkness, Hyper Hammerhead)
            - [x] C (poussé, CI à vérifier ; `IocScriptsC`, `IocBatchCTest`) : 11 monstres LP / Cimetière / comptes, dont Pinch Hopper, Thing in the Crater, Lord Poison.
            - [ ] C' : restent Balloon Lizard (compteurs ; le destructeur est inconnu), Strike Ninja (quick, bannie jusqu'à l'End Phase),
                  Freed the Brave Wanderer et Chaosrider Gustaph (coûts « bannir du Cimetière » avec choix), Insect Princess (force l'Attaque)
            - [x] D (poussé, CI à vérifier ; `IocScriptsD`, `IocBatchDTest`) : Sacred Crane, Crimson Ninja, Gale Lizard, Witch Doctor of Chaos, Don Turtle, Manju, Levia-Dragon.
            - [ ] D' : restent Chopman the Desperate Outlaw, D.D. Scout Plane, Lekunga, Coach Goblin, Orca Mega-Fortress, Anti-Aircraft Flower, Spirit of the Pot of Greed,
                  Molten Zombie et les autres monstres des lignes 56-60 du worklist non listées ci-dessus (relire `docs/worklists/ioc.md`, chercher les ids absents de `cards/ioc/`)
            - [ ] E : Magies (continues, équipement, normales, Rituel, Jeu-Rapide : liste dans le worklist, grouper par mécanique)
            - [ ] F : Pièges (continus, contre, normaux) ; puis bilan 24h-6 (couverture `IocScriptCoverageTest`, 50 duels, fuzz, CARD_FIDELITY, banlist)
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
- 2026-12-16 : DCR lots E à H + bilan 24g-6 (couverture, 50 duels, fuzz DCR, banlist after-dcr) ; CI du push précédent : test client corrigé.
