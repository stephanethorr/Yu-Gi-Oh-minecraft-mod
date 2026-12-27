# Feuille de route (ordre de travail)

Ne garde ici QUE le travail ouvert. Une case finie et validée (CI verte) est SUPPRIMÉE, pas cochée : l'historique est
dans git (`git log`). Le journal garde ses 10 dernières lignes.

## À faire (dans l'ordre)

CAP (consigne du propriétaire, 2026-12-27) : TOUTES les cartes, dans l'ordre de sortie, Pendules et Liens compris. Le portage (autres versions de
Minecraft, NeoForge) vient seulement après.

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
- 2026-12-27 : 7 agents cloud (135 cartes) + 1 vérificateur : LVAL → PGLD (LVAL, SDCR, AP04, LVAL DE, PGLD) ; non créés (règle 16) : SP14, JUMP 03/2014 ; Hidden Temples of Necrovalley et Gravekeeper's Shaman limitées ; CI rééquilibrée. REPRISE : première ligne de `ordre_chronologique.md` (FFSE).
- 2026-12-27 : 6 agents cloud (102 cartes) + vérification + écarts + refonte graphique « Tombeau du Pharaon » + types interdits (`/ygo config`) : SHSP → LVAL Sneak Peek ; non créés (règle 16) : CT10 vague 2, YSKR, YSYR, DL17, WGRT, BPW2 ; cap étendu à toutes les cartes. REPRISE : première ligne de `ordre_chronologique.md` (LVAL).
- 2026-12-26 : 6 agents cloud (116 cartes) + 1 vérificateur : JOTL → promo JUMP 09/2013 (SDBE, AP03, LC04, LCJW) ; non créé (règle 16) : CT10 vague 1 ; Flying "C" limitée ; 1 écart de moteur nouveau (déclencheurs de combat). REPRISE : première ligne de `ordre_chronologique.md` (SHSP), après l'écart de la Damage Step.
- 2026-12-26 : 8 agents cloud (165 cartes) + joueur / écran / fidélité : YF04 → Number Hunters (LTGY, HA07, AP02, YS13) ; non créés (règle 16) : BP02, DL16 ; Dragons Dirigeants (4 grands) et Spellbook of Judgment interdits, petits Dirigeants et Mind Drain limités ; attaque par glisser depuis la Main Phase 1 ; Duel Terminal / Duelist Pack / Hidden Arsenal hors des coffres. REPRISE : première ligne de `ordre_chronologique.md` (JOTL).
- 2026-12-26 : 8 agents cloud (270 cartes) + joueur ×2 / écran / fidélité + écarts : ABYR → Cosmo Blazer (AP01, DT07b, SDOK, ZTIN, promos) ; non créés (règle 16) : ABYR SE, DL15, CT09 vague 2.5, SP13, CBLZ SE ; Ophion interdit, Abyss Dweller / Spellbook of Fate / Tiger King / Unification limités ; CI sur 5 machines. REPRISE : première ligne de `ordre_chronologique.md` (YF04).
- 2026-12-26 : 8 agents cloud (172 cartes) + 4 agents tests joueur / écran / fidélité : BP01 → CT09 vague 2 (REDU, HA06, DT07) ; non créés (règle 16) : BATT, DL14, TU08, GLD5, RYMP, REDU SE, DT07 (1 carte), CT09 vague 2 ; Shock Master et Orichalcos interdits, Lavalval Chain et Soul Drain limités ; liste spéciale Duelist Genesis ; CI sur 4 machines. REPRISE : première ligne de `ordre_chronologique.md` (ABYR).
- 2026-12-25 : 8 agents cloud (265 cartes) : HA05 → GAOV (DL13 → ORCS, SDDC, DT06, YS12, PRC1) ; non créés (règle 16) : DL13, SAAS, TU07, RYMP, ORCS SE, HA05 SE ; 59 cartes de blocage interdites ou limitées ; clic sur le Cimetière ; audit des cartes depuis LODT (8 agents). REPRISE : première ligne de `ordre_chronologique.md` (BP01).
- 2026-12-25 : Xyz (moteur, écran, bots) et 6 agents (244 cartes) : YS11 → PHSW ; spéciaux sans carte nouvelle retirés de la boutique même si l'extension est postérieure ; non créés (règle 16) : HASE, MOV2, WP11, TU06, CT08-1, GENF SE ; Rescue Rabbit limité ; CI 8 min 09 → 6 min 54 ; `--code` accepté sur un produit classique. REPRISE : première ligne de `ordre_chronologique.md` (DL13).
- 2026-12-25 : 8 agents cloud (146 cartes) : TU05 → YF01 (HA04, EXVC, DT05, DP11, SDLS, GLD4 et promos) ; non créés (règle 16) : JUMP 9-4, TU05, DT05 (2), DL12, JUMP 6/11 et 9-6 ; T.G. Hyper Librarian limité ; CI en 3 paquets ; fuzz plus rapide. REPRISE : YS11 (Xyz d'abord).
- 2026-12-25 : 8 agents cloud (282 cartes) : STBL → DPC5 (STBL, DP10, DT04, STOR, SDDL et promos) ; non créés (règle 16) : TU04, XSPU, DL11, HA03, DEM1, MOV2, STOR SE ; Trishula, Maxx "C", Vanity's Emptiness limités ; objets du Millénium libres ; historique de duel ; `/ygo admin cards` limité au débloqué. REPRISE : première ligne de `ordre_chronologique.md` (JUMP Vol. 9 Issue 4).
