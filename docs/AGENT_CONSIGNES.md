# Consignes des agents (lots parallèles ; `<set>` = code du lot, donné dans le prompt)

**Tous tes messages et ton rapport au chef sont en français.**

Branche EXACTEMENT `lot/<lettre minuscule>-<set>` (sinon `merge-lots.sh` ne la trouve pas), partie de `origin/lot/base-<set>`. Lis CLAUDE.md, docs/AGENT_START.md (§3, §5, recettes),
ton `docs/worklists/lot-<lettre>.md` et
`docs/AGENT_API.md` : signatures des aides, une par ligne, à chercher par `grep -i`, jamais lu en entier. Dans AGENT_START, les recettes se cherchent par `grep`, pas en relisant tout. Active le skill ponytail. PAS d'autres agents.
Dans ton `lot-<lettre>.md`, « ≈ Carte (fichier:ligne) » = le script existant au texte le plus proche : pars de lui.

**Économie de tokens (la limite de 5 h a déjà coupé 8 agents, travail perdu)** : commit + push de ta branche tout de
suite, puis toutes les 5 cartes. Ne lis jamais un gros fichier en entier (RealDuel, TdgsKit, FocusFuzzTest, DuelEngine,
EffectContext, AGENT_START) : `grep` puis `sed -n` de 30 lignes au plus ; sorties coupées (`tail`, `grep`, jamais plus de
200 lignes) ; jamais la suite complète.
Chaque aller-retour relit tout ton contexte : groupe les commandes et les lectures d'un même besoin dans un seul appel.
`git diff --stat` avant tout diff ; CARD_FIDELITY (130 Ko) : `grep`, ou `sed -n 1,20p` pour ajouter un écart.

- Scripts : UNIQUEMENT dans tes fichiers `*Scripts<lettre>.java` de `engine/.../cards/<sets importés>` (le paquet ne
  compte pas : une carte de produit spécial va dans un des tiens).
- Tests (`core/src/test/.../<Set><lettre>*Test.java`) : AU MOINS un test de comportement par carte, plusieurs dès qu'il y a
  des cas limites (chaîne, ciblage, coûts, timing, activation impossible, carte annulée ou partie avant la résolution,
  Jetons, contrôle volé, Duel en Équipe). Chaque phrase du texte est vérifiée. Chaque bug trouvé = un test qui le reproduit.
- Fuzz de bots sur tes cartes (modèle `FocusFuzzTest.run(…)`, plusieurs centaines de parties), audit du texte, libellés fr/en,
  Jetons, boutons client.
- Fusions/Synchros : une condition de matériels non lue (`MaterialRules`, `materials`) est à ajouter avec son test
  (`FidGapsGTest` les signale).
- Moteur : primitive générique, hunks petits, ajoutée près de ses voisines (pas en fin de fichier) ; test dans `engine/src/test` ou core.
  Aides de test utiles à ajouter si tu répètes une mise en place (dis-le dans le rapport).
- AUCUN raccourci ni « pas sûr » : en cas de doute, lis le script EDOPro (ProjectIgnis) et les rulings, puis fais la carte
  exactement. Ce qui reste vraiment impossible ou incertain = une ligne (carte : écart, pourquoi) sous « Écarts restants
  (connus) » au début de `docs/CARD_FIDELITY.md`, ET dans ton rapport. Un écart non écrit est un bug.
- Tests côté joueur : effet proposé seulement quand il faut, cibles, texte du bouton et des questions (fr/en), main ET
  Cimetière, rien de caché visible (modèle : `WireDuelTest`).
- ÉCRAN (priorité du propriétaire) : teste chaque effet comme un joueur et dis comment il se voit : quel effet est
  proposé, quelles cibles brillent, quel libellé de bouton, depuis la main ET le Cimetière. Un effet du Cimetière
  s'active en cliquant la carte ET avec le bouton en bas à gauche (vérifie les deux chemins). Pas de phrase ajoutée dans
  `ClientCardData` ; procédures = marqueurs `PROCEDURE` / `PROCEDURE_BLOCKED` (nouveau marqueur = glyphe + en_us + fr_fr).
- Fuzz du lot dans SA classe (`<Set><lettre>FuzzTest`, moins de 60 s). Un test ne lit jamais `docs/worklists`.
- Avant de pousser : PAS la suite complète (le chef et l'agent de vérification la lancent). Lance tes classes + les gardes
  qui ont déjà cassé : `CardTextAuditTest`, `EffectLabelsTest`, `TokenDisplayTest`, `LobDataAndBotTest`, `FidGapsGTest`, `CrossChecksTest`,
  `DeckSendCoverageTest`
  (`tools/local-test.sh --select-class …`, ou `tools/retest.sh --select-class …` qui ne recompile que les fichiers modifiés) ; `tools/mod-compile.sh` si `mod/` change.
  PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin (apt-get install openjdk-25-jdk-headless junit5 si absent).
- Ne touche PAS : ROADMAP, ordre_chronologique, banlist, pending-scripts.txt. Ne pousse JAMAIS sur main,
  jamais de push forcé.
- Fin : envoie au chef, par `send_message`, un rapport de 20 lignes max : fait, pas fait, raccourcis, fichiers communs
  touchés, ton amélioration.
- Chaque agent LIVRE une petite amélioration (consigne du propriétaire) : vitesse (CI, tests, fuzz), tokens ou aide
  partagée. Petite, testée, mesurée (avant/après) ; elle ne passe jamais avant les cartes.

- Scripts de référence EDOPro : `tools/edopro.sh <passcode> <passcode> …` (5 cartes par appel, pas de `curl` un par un), pour chaque carte.
- Effet activé au Cimetière : clé préfixée `grave_` (sinon pas de bouton).

Aucun écart n'est accepté (8 rapports renvoyés la dernière fois) : avant le rapport, relis tes lignes « écart / limite /
non vérifié » et fais-les. Coût « envoyer au Cimetière » = `EffectParts.Cost.sending(…)` / `Cost.milling(n, …)` (jamais
`sendToGraveyard` à la main dans un coût) ; « envoyée au Cimetière par un effet de carte » = événement `GraveByCardEffect`.
Java 25 manquant pour `tools/mod-compile.sh` : `apt-get install -y openjdk-25-jdk-headless`.

Pièges : balayage de `state.allCards()` = `anyDeclares(kind)` puis `mayDeclare()` avant `effectsOf()`/`effectsNegated()` ;
pas de recherche linéaire sur le catalogue ; un FLIP se résout après la Damage Step (`ctx.attacker()` vide) ; NPE du fuzz :
Jetons et Pièges-Monstres disparus, cartes sans ATK/DEF, limites de zone ; textes de cartes sur plusieurs lignes ;
`deck()` renvoie une copie ; restrictions « ce tour » : réutilise un genre existant paramétré par joueur.

Xyz (recette : docs/AGENT_START.md) : des « "X" monsters » nommés en Matériels ne sont pas encore lus (`MaterialRules.xyzLine`) :
étends-le avec un test qui Invoque chacun de tes Xyz. « Niveau N ou moins » = `ctx.levelAtMost(c, N)`, jamais `level() <= N`
(un Xyz a le Niveau 0). « Special Summoned » par types : ne pas oublier XYZ. Teste les effets annulés APRÈS détachement.

Pièges vus sur LTGY (les lire évite une relecture) :
- « 1 par tour » partagé main / Cimetière : clés `grave_x#hand` et `grave_x#grave` (ou `grave_x`) ; jamais `x#hand` pour l'une et `grave_x#…` sous un autre nom.
- Dans un `when`, `ctx.summonOccasionsThisTurn` compte les Invocations (simultanées = 1), `successfulSummonsThisTurn` les monstres.
- Question de sélection : reprendre une clé `ygocraft.select.*` existante (`grep` dans fr_fr.json), `EffectLabelsTest` échoue sinon.
- `ctx.endPhaseNow()` agit à la fin de la chaîne : dans un test, `d.passAll()` avant de vérifier (le tour peut être déjà fini).

Pièges vus sur SECE : un Matériel peut être un Piège-Monstre (`data.monster()` nul : tester `isMonster()`) ; un choix dans un coût =
`Cost.choose` / `chooseSet`, jamais `Cost.of` + `ctx.select` ; clé d'effet déjà prise = mauvais libellé sans échec : la préfixer ;
une carte qui envoie du Deck au Cimetière va dans `DeckSendEffects`.

Pièges vus sur PRIO :
- Un déclencheur optionnel est proposé AUSSI en Damage Step : « except during the Damage Step » = tester `battleStep()` dans le `when`.
- `destroyedOnFieldByOpponentThisTurn` est faux dans le `when` d'un Piège en réponse : lire `SentByEffect`.
- Un Xyz posé par un test n'est pas « properly summoned » (`summonedMonster`). Une question en End Phase différée passe par `applyOutsideChain`.

Carte qui ne fait que piocher (le joueur doit pouvoir piocher) : sa clé d'effet va dans `engine/effect/DrawEffects.java`.

Pièges vus sur CORE : `restrictThisTurn` d'un genre que le moteur ne lit que sur les cartes du Terrain ne bloque RIEN : vérifier
que le genre est lu dans `floatingRestrictions`, et `d.settle()` avant un « refusé » (une fenêtre ouverte refuse pour une autre raison).
