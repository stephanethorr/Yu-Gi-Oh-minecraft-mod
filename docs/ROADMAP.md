# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)

UN SEUL agent travaille (consigne du propriétaire, 2026-12-23) : plus d'agent chef ni de branches `agent/*`, il pousse sur `main`.

PRIORITÉ (consigne du propriétaire, 2026-12-17) : AUCUNE nouvelle extension tant qu'une carte d'une extension déjà importée n'a pas de
script (Extra Deck compris). Les tests `<Set>ScriptCoverageTest` comptent maintenant les Fusions à effet (`CardData.needsScript`).

23. [ ] **Écarts restants des produits spéciaux** : `.allowedInDamageStep()` sur Shadow Spell (`SpecialScriptsH`) et Aqua Chorus
        (`SpecialScriptsI`), Goblin Fan (`SpecialScriptsG`), Metalmorph (`SpecialScriptsD`) ; voir CARD_FIDELITY.

25. [ ] **Illustrations alternatives (consigne du propriétaire, 2026-12-23 ; AVANT de continuer la case 24)** : champ facultatif `alias` dans
        `cards/<set>.json` = `id` de la carte d'origine. Aujourd'hui `SetImporter` remplace une autre illustration par la carte d'origine
        et l'image est perdue. À faire :
        - données : `CardJsonParser` / catalogue prennent texte, stats et script de l'origine ; `SetImporter` écrit `alias` au lieu de remplacer ;
        - compter par carte d'origine (main + extra + side) : `DeckValidator`, `DeckEditor` (ajout et import), `DeckReconciler`, `BotDecks`,
          `TestDecks` ; `Banlist` et son icône lisent aussi l'origine ; les exemplaires POSSÉDÉS restent comptés par version ;
        - moteur : script, Matériels de Fusion et comparaisons par `id` passent par l'origine ;
        - tests : 2 + 2 Dark Magician d'illustrations différentes refusés, 2 + 1 acceptés, version alternative d'une carte interdite refusée,
          Fusion avec la version alternative ; deux `id` pour un même nom sans `alias` = test rouge ; `docs/FORMATS.md` ;
        - puis reprendre les illustrations alternatives des produits déjà importés.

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

## Jamais essayé à la main en jeu (compilé et couvert par la CI seulement)

Bouton « Cimetière : <Magie> » (Diamond Dude), Jeton Option, Sacrifices demandés pour Ohka, Goryu et Gangi'el, Fusions contact de Neos,
Alien Skull, Mausoleum of the Emperor (1000 / 2000 LP), copie de Dark Panther, « Depuis le Deck » (Familiar-Possessed), W-Wing Catapult équipée.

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
- 2026-12-23 : POTD fusionnée (58/58, 24r), Future Fusion limitée ; plus qu'un seul agent, liste unique `ordre_chronologique.md`, à partir du 2005-08-20.
- 2026-12-23 : EOJ fusionnée (60/60, 24q) ; `CardTextAuditTest` lit maintenant tous les fichiers `XxxScriptsA/B/C…` (la plupart étaient ignorés)
- 2026-12-23 : produits spéciaux DB1 à SP1C et exemplaire SDY fusionnés (27 produits, 34 cartes), Piège-Monstre ; Dark Beginning et Dark Revelation à 100, 9 cartes ; `SpecialSetsTest` vérifie les prix de la règle 16.
- 2026-12-23 : fidélité lots J à P fusionnés (cibles choisies à l'activation, « When … : you can » manqués, Damage Step, insensibles aux Magies) ; matériels de 5 Fusions corrigés (Dark Paladin, Dark Flare Knight, Gatling Dragon, Tempest, Rampart Blaster), vérifiés par `FidGapsGTest` ; règle 16 « Produits spéciaux » dans `CLAUDE.md`.
- 2026-12-23 : produits spéciaux de l'été 2004 (EP1K, EP1, WCS, MOV, CT1) : 21 cartes nouvelles ; `tools/local-test.sh --parallel` ; suite : DB1, DBT, JMP suédois, TP5, CMC…
- 2026-12-22 : fusionnés sur `main` : produits spéciaux (onglet « Spéciales », SDK, SDY), fidélité lots F à I, EEN (55/55), SOI (60/60) ; suite : produits spéciaux, dans l'ordre chronologique, avant EOJ.
- 2026-12-22 : consigne du propriétaire : produits spéciaux (case 23, avant EEN) ; `banlist.ban_rules` (bannissement par type, attribut, ATK/DEF/Niveau…, exemples dans `server.default.json`).
- 2026-12-17 : consigne du propriétaire : plus aucune extension tant qu'une carte importée n'a pas de script ; `CardData.needsScript` remet les Fusions à effet dans la worklist et les tests de couverture ; 20 Fusions scriptées (canons X-Y-Z par bannissement via `contactFusion`, Dark Paladin, TER, Reaper, Robos…) ; `NEGATE_FLIP_MONSTERS` sur monstre.
- 2026-12-17 : retours de jeu : Lightning Vortex ne se défausse plus lui-même (`DISCARD_1` = `discardOne`), Mystic Swordsman LV4 peut être Posé (client), Cyber Twin Dragon attaque 2 fois et Cyber End Dragon perce ; 20 Fusions à effet sans script trouvées (case 23 prioritaire ; `CardData.needsScript` les remet dans les tests de couverture et la worklist).
- 2026-12-17 : CI 6081506 verte ; CRV lot E (B.E.S. Crystal Core, Dark Catapulter, Batteryman C, Tyranno Infinity, Giant Kozaky, Doitsu, Ailin, Des Frog, T.A.D.P.O.L.E., Poison Draw Frog, UFOroid, D.D.M., Patroid) : 52/52 ; `Cost.chooseCount`, compteur visible `shown_counter`, `isSatisfiable` min..max, `MrlScripts.recruiter(id, filtre)` ; bilan CRV : Cyber Dragon semi-limitée.
