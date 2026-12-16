# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)

Deux agents en parallèle (`docs/FIDELITY_AGENT.md`) : les écarts de `CARD_FIDELITY.md` sont à l'agent « fidélité » (branche `fidelity/travail`) ; la case 24 à l'agent « extensions » (`main`).

24. [ ] **Toutes les extensions, dans l'ordre de sortie** (une sous-case par extension : données via `tools/`,
        déblocage par date, scripts par lots avec tests, test « toutes les cartes à effet ont un script ») :
        - [ ] REPRISE (2026-12-16) : RDS finie et poussée (lots E-G : 54/54, `STILL_TO_SCRIPT = 0`, fuzz RDS et 50 duels de bots
              verts en local ; liste conseillée déjà refaite jusqu'à RDS). Premier geste : vérifier la CI de main (dernier push).
              Verte → supprimer cette case et 24k, puis 24l FET : import (recette « Nouvelle extension » d'AGENT_START §3 bis),
              classer par mécanique, lots `FetScriptsA`…, `FetScriptCoverageTest`, fuzz FET.
              Rouge → corriger d'abord (le test client `DuelScreenClientTest` ne tourne qu'en CI : surveiller Fusilier Dragon,
              Sacrifices minimum 0 dans `DuelScreen.summon`).
              Local Windows : `YGO_GSON`/`YGO_JUNIT` (jars de `~/.m2`) puis `tools/local-test.sh`.
        - [ ] 24k : Rise of Destiny (RDS) — 54/54 (lots A-G) et bilan faits ; à supprimer quand la CI est verte
        - [ ] 24l : Flaming Eternity (FET)
        - [ ] 24m : The Lost Millennium (TLM)
        - [ ] 24n : Cybernetic Revolution (CRV)
        - [ ] 24o : Elemental Energy (EEN)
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
- 2026-12-16 : CI b3d4197 verte ; RDS lots E (combat) F (dommages) G (Invocations, divers) : 54/54 ; primitives `NEGATE_TARGETING_SPELLS_KEEP`, `makeAttackDirect`, `destroyToDeckTop`, `copyResolution`, `MAY_SUMMON_WITHOUT_TRIBUTES`, `CONTROLLER_TAKES_NO_EFFECT_DAMAGE`, `Cost.tributeSelf()`.
- 2026-12-16 : liste conseillée refaite jusqu'à RDS (+ CED, BLS, Self-Destruct Button interdits ; Chaos Sorcerer, DMoC, Dimension Fusion limités ; Enemy Controller semi), livrée dans le mod et appliquée seule (`use_recommended`) ; règle « fin d'extension » (AGENT_START §6 bis).
- 2026-12-16 : CI 682bd1c verte ; RDS lots A (Pièges interdits) B (défausse en coût, annulations) C (auras, Element, LV3) D (main/pioche) : 28/54, fuzz RDS ; `beingNormalSummoned`, `Filters.hasName`, `d.atk/d.onField`.
- 2026-12-16 : CI 8272d9d verte ; Muko (`drawsCards` sur ~40 effets de pioche + invariant fuzz, `discardDrawsOf`) : SOD 53/53 ; RDS importée (24k-1) ; aides `d.handSize/graveSize`.
- 2026-12-16 : CI de main rouge (NPE Guardian Angel Joan, fuzz Tag) corrigée ; SOD lots D (main/pioche) E (dommages, Invocations) F (divers) : 19 cartes, 5 règles moteur ; Muko reportée.
- 2026-12-16 : IOC lots D' à F + 6 dernières cartes + bilan 24h-6 (couverture, 50 duels, fuzz IOC) ; CI des lots A à D verte.
- 2026-12-16 : DCR lots E à H + bilan 24g-6 (couverture, 50 duels, fuzz DCR, banlist after-dcr) ; CI du push précédent : test client corrigé.
- 2026-12-16 : fusion de `fidelity/travail` dans main (1 conflit de doc). SOD importée ; lots A (LV, Sasuke, Level Up!, Graveyard 4th Dim.) B (recruteurs, FLIP, Hammer Shot…) et C (stats, Weapons, Decoy), fuzz et bots SOD ; pièce : Face = creeper du propriétaire.
- 2026-12-16 : AST lots I (CI verte) puis J à M : 22 dernières cartes, `AstScriptCoverageTest`, fuzz et bots AST ; nouvelles règles moteur (voir CARD_FIDELITY, section AST).
