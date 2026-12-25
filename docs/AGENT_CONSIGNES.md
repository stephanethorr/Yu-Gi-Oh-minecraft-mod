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

## Lot G (tests et fuzz plus rapides) et lot H (CI et moteur) — pas de cartes

G : profil JFR d'abord (StblHTest ~150 s, les `*FuzzTest` de lots 60-110 s, FocusFuzz1-6). Accélère sans retirer de vérification
ni de parties ; donne avant/après par classe (`build/local-test/durations.txt`) et total.
H : rééquilibrer `tools/durations.txt` d'après les lignes « LENT » du dernier run CI (2 tâches : 10 min contre 6 min 30) et toute
autre accélération de la CI ; puis : lieu d'activation retenu dans `ChainLink` (Naturia Sunflower) ; test qui refuse tout effet
IGNITION du Cimetière sans clé `grave_` ; test : chaque marqueur `DuelView` a glyphe et ligne de langue ; aides de test (équiper,
choisir à travers un PlaceTrigger, Synchro « proprement Invoqué », répondre dans la fenêtre).
