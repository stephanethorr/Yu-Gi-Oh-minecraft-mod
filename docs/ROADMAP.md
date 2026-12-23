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

- Invocation Synchro (comme Normale ou Spéciale) d'un monstre à déclencheur OBLIGATOIRE : le déclencheur est placé avant la
  fenêtre de réponse, l'Invocation ne peut alors plus être annulée (Solemn Judgment contre Junk Warrior).

## Jamais essayé à la main en jeu (compilé et couvert par la CI seulement)

La liste est dans `mod/src/main/resources/ygocraft/test_decks.json` (commande `/decktest give <joueur>`, CLAUDE.md règle 18).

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
- 2026-12-23 : Synchros au moteur, DTP1 (80, 3 cartes, produit de type nouveau) et 5DS1. REPRISE : première ligne de `ordre_chronologique.md` (TDGS Sneak Peek).
- 2026-12-23 : SD10 → FOTB Special Edition (dont STON et FOTB ; 5 sessions), banlist relue jusqu'à FOTB. REPRISE : première ligne de `ordre_chronologique.md` (JUMP 2007-07-15).
- 2026-12-23 : CT03, SD9, PT02, JUMP, CDIPP, CP01, UE02, CDIP (60/60), GX02→GX03 fusionnés (5 sessions) ; règle 19 (Tyler interdite). REPRISE : première ligne de `ordre_chronologique.md` (SD10, confié à un 2e chef).
- 2026-12-23 : JUMP06, SJC06, SP2E, SD7, WCPS06, SD8, UBP1, SP02P (3 sessions en parallèle puis fusion ; TKN1 = jetons seuls, non ajouté) ; fiches client des Jetons. REPRISE : première ligne de `ordre_chronologique.md` (CT03).
- 2026-12-23 : produits spéciaux SD6, DP1, DP2 puis SP2→TP8 (28 scripts, `SpecialScriptsR/S`) ; REPRISE : première ligne de `ordre_chronologique.md` (JUMP mai 2006).
- 2026-12-23 : POTD fusionnée (58/58, 24r), Future Fusion limitée ; plus qu'un seul agent, liste unique `ordre_chronologique.md`, à partir du 2005-08-20.
- 2026-12-23 : EOJ fusionnée (60/60, 24q) ; `CardTextAuditTest` lit maintenant tous les fichiers `XxxScriptsA/B/C…` (la plupart étaient ignorés)
- 2026-12-23 : produits spéciaux DB1 à SP1C et exemplaire SDY fusionnés (27 produits, 34 cartes), Piège-Monstre ; Dark Beginning et Dark Revelation à 100, 9 cartes ; `SpecialSetsTest` vérifie les prix de la règle 16.
- 2026-12-23 : fidélité lots J à P fusionnés (cibles choisies à l'activation, « When … : you can » manqués, Damage Step, insensibles aux Magies) ; matériels de 5 Fusions corrigés (Dark Paladin, Dark Flare Knight, Gatling Dragon, Tempest, Rampart Blaster), vérifiés par `FidGapsGTest` ; règle 16 « Produits spéciaux » dans `CLAUDE.md`.
- 2026-12-23 : produits spéciaux de l'été 2004 (EP1K, EP1, WCS, MOV, CT1) : 21 cartes nouvelles ; `tools/local-test.sh --parallel` ; suite : DB1, DBT, JMP suédois, TP5, CMC…
