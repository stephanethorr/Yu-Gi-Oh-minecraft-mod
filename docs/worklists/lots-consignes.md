# Consignes communes des 8 lots (session du 2026-12-24, J801 → The Shining Darkness)

Lis CLAUDE.md, docs/AGENT_START.md (tout : recettes et pièges), docs/ARCHITECTURE.md §2, puis ton fichier
`docs/worklists/lot-<X>.md`. Active le skill `ponytail`. N'utilise PAS d'autres agents.

- Branche : `lot10/<x>` créée depuis `origin/lot10/base`. Ne pousse QUE cette branche, jamais main, jamais de push forcé.
- Scripts : cartes `[abpf]` dans `cards/abpf/AbpfScripts<X>.java`, `[tshd]` dans `cards/tshd/TshdScripts<X>.java`, toutes les
  autres dans `cards/special/SpecialScripts10<X>.java` (déjà créés et branchés). Une mécanique manquante = une primitive dans
  EffectContext / Filters / RestrictionKind avec son test, nommée clairement (d'autres lots modifient ces fichiers : ajoute en
  fin de bloc, ne reformate rien).
- TESTS, LE PLUS POSSIBLE, dans `core/src/test/java/com/ygocraft/core/Lot10<X>Test.java` (aides de TdgsKit) : au moins un test de
  comportement par carte, et plusieurs dès qu'il y a des cas limites (ordre de chaîne, ciblage, coûts, timing, activation
  impossible, carte annulée ou partie avant la résolution, Jetons, contrôle volé, Duel en Équipe). CHAQUE phrase du texte est
  vérifiée par un test. Chaque bug trouvé = un test qui le reproduit, puis la correction. Fuzz des bots sur tes cartes
  (`FocusFuzzTest.run`, modèle SpecialBatchKTest), au moins 100 parties ; `CardTextAuditTest`, `EffectLabelsTest` verts.
- Libellés fr_fr.json ET en_us.json, fiches des Jetons, boutons client si l'interface l'exige (puis `tools/mod-compile.sh`).
- `core/src/test/resources/pending-scripts.txt` : n'y touche pas.
- Suite complète à la fin : `tools/local-test.sh --parallel`, seule, en arrière-plan (timeout 7200000), sans rien changer pendant.
- Ne touche pas à docs/ROADMAP.md, docs/worklists/ordre_chronologique.md, la banlist ni test_decks.json.
- Ton dernier message ET un `send_message` à la session du chef : fait, pas fait, raccourcis pris (`shortcut:`), fichiers
  communs modifiés (et pourquoi), cartes à essayer à la main (une phrase chacune), une idée d'amélioration (aide de test,
  primitive, outil, piège, ou CI plus courte).
