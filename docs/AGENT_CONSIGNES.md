# Consignes des agents (lots parallèles ; `<set>` = code du lot, donné dans le prompt)

Branche `lot/<lettre>-<set>` partie de `origin/lot/base-<set>`. Lis CLAUDE.md, docs/AGENT_START.md (§3, §5, recettes),
docs/ARCHITECTURE.md, ton `docs/worklists/lot-<lettre>.md`. Active le skill ponytail. PAS d'autres agents.

- Scripts : UNIQUEMENT dans tes fichiers `*Scripts<lettre>.java` de `engine/.../cards/<sets importés>` (le paquet ne
  compte pas : une carte de produit spécial va dans un des tiens).
- Tests (`core/src/test/.../<Set><lettre>*Test.java`) : AU MOINS un test de comportement par carte, plusieurs dès qu'il y a
  des cas limites (chaîne, ciblage, coûts, timing, activation impossible, carte annulée ou partie avant la résolution,
  Jetons, contrôle volé, Duel en Équipe). Chaque phrase du texte est vérifiée. Chaque bug trouvé = un test qui le reproduit.
- Fuzz de bots sur tes cartes (modèle `FocusFuzzTest.run(…)`, plusieurs centaines de parties), audit du texte, libellés fr/en,
  Jetons, boutons client. Decks de test : ne les modifie pas, cite les cartes à essayer.
- Fusions/Synchros : une condition de matériels non lue (`MaterialRules`, `materials`) est à ajouter avec son test
  (`FidGapsGTest` les signale).
- Moteur : primitive générique, hunks petits, ajoutée près de ses voisines (pas en fin de fichier) ; test dans `engine/src/test` ou core.
  Aides de test utiles à ajouter si tu répètes une mise en place (dis-le dans le rapport).
- AUCUN raccourci ni « pas sûr » : en cas de doute, lis le script EDOPro (ProjectIgnis) et les rulings, puis fais la carte
  exactement. Ce qui reste vraiment impossible ou incertain = une ligne (carte : écart, pourquoi) sous « Écarts restants
  (connus) » au début de `docs/CARD_FIDELITY.md`, ET dans ton rapport. Un écart non écrit est un bug.
- Tests côté joueur : effet proposé seulement quand il faut, cibles, texte du bouton et des questions (fr/en), main ET
  Cimetière, rien de caché visible (modèle : `WireDuelTest`).
- Avant de pousser : suite complète `tools/local-test.sh --parallel` (seule, en arrière-plan, timeout 7200000) verte, hormis
  les cartes des autres lots tolérées par pending-scripts ; `tools/mod-compile.sh` si `mod/` change.
  PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin (apt-get install openjdk-25-jdk-headless junit5 si absent). Commit avant une longue suite.
- Ne touche PAS : ROADMAP, ordre_chronologique, banlist, test_decks.json, pending-scripts.txt. Ne pousse JAMAIS sur main,
  jamais de push forcé.
- Fin : envoie au chef, par `send_message`, un rapport de 20 lignes max : fait, pas fait, raccourcis, fichiers communs
  touchés, cartes à essayer, une idée.

Pièges : balayage de `state.allCards()` = `anyDeclares(kind)` puis `mayDeclare()` avant `effectsOf()`/`effectsNegated()` ;
pas de recherche linéaire sur le catalogue ; un FLIP se résout après la Damage Step (`ctx.attacker()` vide) ; NPE du fuzz :
Jetons et Pièges-Monstres disparus, cartes sans ATK/DEF, limites de zone ; textes de cartes sur plusieurs lignes ;
`deck()` renvoie une copie ; restrictions « ce tour » : réutilise un genre existant paramétré par joueur.

Xyz (recette : docs/AGENT_START.md) : des « "X" monsters » nommés en Matériels ne sont pas encore lus (`MaterialRules.xyzLine`) :
étends-le avec un test qui Invoque chacun de tes Xyz. « Niveau N ou moins » = `ctx.levelAtMost(c, N)`, jamais `level() <= N`
(un Xyz a le Niveau 0). « Special Summoned » par types : ne pas oublier XYZ. Teste les effets annulés APRÈS détachement.
