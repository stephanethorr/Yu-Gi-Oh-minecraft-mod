# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)

Lots parallèles (consigne du propriétaire, 2026-12-23) : un chef, jusqu'à 10 sessions, une branche/des fichiers/des codes par lot ; le chef fusionne, reteste tout et pousse sur `main`.

PRIORITÉ (consigne du propriétaire, 2026-12-17) : AUCUNE nouvelle extension tant qu'une carte d'une extension déjà importée n'a pas de
script (Extra Deck compris). Les tests `<Set>ScriptCoverageTest` comptent maintenant les Fusions à effet (`CardData.needsScript`).

25. [ ] **Illustrations alternatives : reprendre les produits déjà importés.** Le champ `alias` est en place (`docs/FORMATS.md`,
        `AlternateArtTest`). L'API ne dit PAS quelle illustration un produit a imprimée (`SetImporter` signale « illustration à
        vérifier » sans créer d'alias) : il faut une autre source (Yugipedia…) ou la liste du propriétaire ; ensuite, une entrée
        par version dans `cards/<set>.json` (nouvel `id`, `alias`).

24. [ ] **Suite chronologique unique, extensions classiques ET produits spéciaux mélangés** : prendre la première ligne de
        `docs/worklists/ordre_chronologique.md`. D'abord les produits spéciaux sortis entre CRV et POTD, puis tout dans l'ordre
        de sortie (CDIP, STON… à leur date, parmi les produits spéciaux). Pour chaque ligne : données via `tools/`, déblocage
        par date, scripts par lots avec tests, test « toutes les cartes à effet ont un script ».
        Outil : `gradle :tools:worklist --args="--set PSV [--scaffold]"` liste les cartes à scripter (texte exact, par
        lots) avec les scripts existants les plus proches (`fichier:ligne`) et le lien du script de référence EDOPro
        (ProjectIgnis, qui suit les décisions officielles : à LIRE pour timing, cibles, coûts, cas limites, jamais à
        copier) ; il ne génère aucune logique de carte : un générateur automatique ferait des cartes moins fiables.
        Une extension trop grosse pour une itération est découpée en sous-cases (données + lots de scripts).
        Pour CHAQUE extension : audit de fidélité carte par carte (texte affiché ↔ script : timing, cibles, coûts, OPT,
        positions), un test par interaction particulière, 50 duels de bots sans erreur moteur avec les extensions
        débloquées, docs/CARD_FIDELITY.md mis à jour (objectif : aucun écart connu).
        Quand TOUTE l'extension est finie (bilan, pas après un lot) : refaire la liste conseillée (voir AGENT_START §6 bis).

## Écarts ouverts du moteur

- Desperate Tag : proposé pendant le calcul, la destruction est prédite d'après les ATK. Rhinotaurus compte les destructions au combat du tour entier.
- Jurrac Ptera renvoie l'attaquant sans maillon de chaîne. Mine Mole ne voit que les retraits par un effet en chaîne.
- Mist Valley Apex Avian ne cible que du face recto.
- Psi-Blocker ne bloque pas les effets continus déjà sur le Terrain. Boost Warrior / Barrier Resonator ignorent les « traités comme Syntoniseur ».
- Chaos Hunter ne bloque pas les bannissements liés à une destruction ; les coûts « bannir depuis le Terrain » des autres cartes ne le vérifient pas.
- Dragunity Javelin passe par le Cimetière puis s'équipe. Brisote ne compte que les Blackwing détruits encore au Cimetière.
- Jetons Valse / Malus : fiche client fixe (ATK 0, Type). Les bots n'Invoquent jamais Naturia Exterio. La défausse de Dianaira n'est pas déclarée.
- Out of the Blue se détruit après la chaîne. Le perçant de Meklord Army of Wisel vaut aussi pour une 2e attaque.
- Mystical Refpanel : seulement les Magies qui déclarent dommages, soin ou pioche pour un seul joueur.

## Jamais essayé à la main en jeu (compilé et couvert par la CI seulement)

La liste est dans `mod/src/main/resources/ygocraft/test_decks.json` (commande `/decktest give <joueur>`, CLAUDE.md règle 18).

## Tests (comment tout vérifier)

- `./gradlew :engine:test :core:test` : tout (rapide, sans Minecraft).
- Duels de test avec les VRAIES données et les vrais scripts : `core/src/test/.../RealDuel.java` (activation seulement
  via ce que l'interface propose : `activatable` + cibles surlignées).
- Bout en bout comme dans le mod : `WireDuelTest` (chaque message passe par `ProtocolCodec`, chaque joueur ne décide qu'avec
  sa vue et son invite ; avec et sans « passer automatiquement »).
- Joueurs aléatoires : `FocusFuzzTest` (aides) et `FocusFuzz1-6Test` (une JVM chacune) (effet proposé ⇒ accepté, pas de blocage, pas d'information cachée visible, aucune
  carte perdue) ; plus long : `-Dygocraft.fuzz=600 -Dygocraft.fuzz.all=600`.
- Session cloud sans accès à Maven Central / Fabric : compiler `engine` + `core` avec `javac` (JDK 25 via apt) et lancer
  `junit-platform-console-standalone` (apt `junit5`), Gson pris dans une installation locale ; le module `mod` n'est
  compilé que par la CI GitHub.

## Journal
- 2026-12-25 : 8 agents cloud (265 cartes) : HA05 → GAOV (DL13 → ORCS, SDDC, DT06, YS12, PRC1) ; non créés (règle 16) : DL13, SAAS, TU07, RYMP, ORCS SE, HA05 SE ; 59 cartes de blocage interdites ou limitées ; clic sur le Cimetière ; audit des cartes depuis LODT (8 agents). REPRISE : première ligne de `ordre_chronologique.md` (BP01).
- 2026-12-25 : Xyz (moteur, écran, bots) et 6 agents (244 cartes) : YS11 → PHSW ; spéciaux sans carte nouvelle retirés de la boutique même si l'extension est postérieure ; non créés (règle 16) : HASE, MOV2, WP11, TU06, CT08-1, GENF SE ; Rescue Rabbit limité ; CI 8 min 09 → 6 min 54 ; `--code` accepté sur un produit classique. REPRISE : première ligne de `ordre_chronologique.md` (DL13).
- 2026-12-25 : 8 agents cloud (146 cartes) : TU05 → YF01 (HA04, EXVC, DT05, DP11, SDLS, GLD4 et promos) ; non créés (règle 16) : JUMP 9-4, TU05, DT05 (2), DL12, JUMP 6/11 et 9-6 ; T.G. Hyper Librarian limité ; CI en 3 paquets ; fuzz plus rapide. REPRISE : YS11 (Xyz d'abord).
- 2026-12-25 : 8 agents cloud (282 cartes) : STBL → DPC5 (STBL, DP10, DT04, STOR, SDDL et promos) ; non créés (règle 16) : TU04, XSPU, DL11, HA03, DEM1, MOV2, STOR SE ; Trishula, Maxx "C", Vanity's Emptiness limités ; objets du Millénium libres ; historique de duel ; `/ygo admin cards` limité au débloqué. REPRISE : première ligne de `ordre_chronologique.md` (JUMP Vol. 9 Issue 4).
- 2026-12-25 : 8 agents cloud (236 cartes) : YCSW → CT07 vague 2 (DREV, DT02, DT03, 5DS3, SDMA et promos) ; non créés (règle 16) : GLD3, TU03, HA02, DREV SE, LC01, CT07 vague 1, JUMP 8-11. REPRISE : première ligne de `ordre_chronologique.md` (STBL).
- 2026-12-24 : 8 agents cloud (247 cartes) : J801 → The Shining Darkness (ABPF, TSHD, DT01, SDMM) ; non créés (règle 16) : TWED, JMP Ultimate, TU02, YR01, ABPF SE, YR04 ; Infernity Launcher limité ; duels de bots 4 fois plus rapides. REPRISE : première ligne de `ordre_chronologique.md` (YCSW).
- 2026-12-24 : 8 agents cloud (236 cartes) : ANPR, SOVR, HA01, SDWS et promos jusqu'au 2009-12-11 ; non créés (règle 16) : DLDI, DL09, TU01, CT06 Exclusive, ANPR/SOVR SE ; Djinn Releaser of Rituals limité ; FocusFuzzTest découpé en 6 classes. REPRISE : première ligne de `ordre_chronologique.md`.
- 2026-12-24 : 8 lots en sessions cloud (224 cartes) : CRMS, RGBT, DPCT09, SDSC, SJCS, WC09, WB01, J706, YG03, 5DS2, DTP1 vague 2 ; non créés (règle 16) : SDSC SE, CRMS SE, RGBT SE, GLD2, YR01, DPYG, RP02 ; Dark Strike Fighter interdit. REPRISE : première ligne de `ordre_chronologique.md` (DLDI).
- 2026-12-24 : 8 lots en sessions cloud : CSOC (100), SDZW, DLG1, DP08, CP08 et promos jusqu'à JUMP Vol. 7 Issue 3 ; non créés (règle 16) : CT05 Exclusive 2008, TDGS et CSOC Special Edition ; Gorz limité. REPRISE : première ligne de `ordre_chronologique.md`.
- 2026-12-23 : annulation d'Invocation avant les déclencheurs obligatoires ; TDGS (100) + Sneak Peek, CT05 vague 1, CP07, JUMP 6-9 ; banlist relue (TDGS). REPRISE : première ligne de `ordre_chronologique.md` (CT05 Exclusive 2008).
