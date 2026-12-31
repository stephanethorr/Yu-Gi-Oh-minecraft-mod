# Prompt à coller dans une nouvelle conversation (consigne du propriétaire : le garder à jour)

```
Active le skill ponytail. Dépôt : stephanethorr/Yu-Gi-Oh-minecraft-mod (add_repo, accès push). Pars de main.
Lis CLAUDE.md, docs/AGENT_START.md, docs/ARCHITECTURE.md, docs/ROADMAP.md, docs/worklists/ordre_chronologique.md.
Tu es le CHEF, 6 à 8 agents de cartes en parallèle (Agent isolation "remote" sans subagent_type). Réponds court, dis-moi où tu en es si c'est long.

CAP : TOUTES les cartes, dans l'ordre de sortie, Pendules et Liens compris. Le portage (autres versions de Minecraft,
NeoForge) vient seulement une fois toutes les cartes faites.

AVANT : CI de main verte.
Prochaine ligne : la première de ordre_chronologique.md, puis la liste, sans trou.
tools/import-lot.py, branche neuve lot/base-<set>, tools/split-lots.py, docs/AGENT_CONSIGNES.md,
prompts de 3 lignes aux agents avec ton id de session. Prompts, messages et rapports entre agents EN FRANÇAIS (CLAUDE.md, règle 20).
Agents de cartes et de vérification : modèle sonnet, effort low, réglés à chaque lancement.
Attends le rapport de CHAQUE agent (compte-les par nom de lot) avant de fusionner.
Interfaces : tout nouvel écran ou bouton passe par mod/client/api/Theme (docs/UI_NETWORK.md §6).

CONSIGNES DU PROPRIÉTAIRE (2026-12-30) :
- Vision : ce mod = à Yu-Gi-Oh! ce que Cobblemon est à Pokémon (présent dans le monde, extensible). Il le garde en projet perso.
- Une fonction (hors cartes) = UN sous-agent dédié (sonnet, effort low), sa branche feat/<nom> et son paquet, pour qu'ils ne se
  gênent pas ; le chef orchestre et fusionne. Chacun DOIT te rendre son rapport : relance ceux qui s'arrêtent sans le faire. Le
  propriétaire parle parfois directement aux agents : avant de fusionner, relis les nouveaux commits de leur branche.
- Montre-lui des CAPTURES de tout ce qui se voit (lignes dans .github/ci-show-screenshots.txt, décodées du journal CI).

CI : le job « mod » est découpé (serveur + 3 lots client) ; dernier run de main 30 min (tests 16 à 30 min ; durées rééquilibrées depuis, viser < 25). Durée suivante à comparer à 30 min.
Suite locale complète : `tools/local-test.sh --parallel`, ~110 min sur 4 cœurs (11258 tests) ; lance-la en arrière-plan sur l'arbre FINAL (fusion dans un worktree si une suite tourne déjà).
À FAIRE : corriger ce que le propriétaire signale après avoir essayé les nouveautés (ROADMAP case 29). Il a aussi montré de
l'intérêt pour d'autres moyens d'aller au Royaume des Ombres (plus tard, seulement s'il le demande).
MÉNAGE : à la fin, lance toujours le workflow « Ménage des branches » (case Supprimer), le propriétaire l'a redemandé.
CLONE : le dépôt cloné peut avoir des centaines de commits de retard : `git fetch && git merge --ff-only origin/main` AVANT de lire
les docs ou d'importer quoi que ce soit.
APRÈS LE RAPPORT : un agent peut pousser encore un commit ; `git fetch` de sa branche juste avant de pousser sur main.
PARALLÈLE : d'autres sessions du propriétaire peuvent pousser sur main pendant la tienne : `git fetch` avant de pousser.
LIMITE DE SESSIONS : un agent peut être créé mais refusé au démarrage ; lui envoyer un message quand un autre finit.
LIMITE DE 5 H : 4 agents sur 8 coupés au dernier lot ; lancer les cartes en deux vagues de 4, et relancer les coupés par send_message.
AMÉLIORATIONS (propriétaire, 2026-12-31) : CHAQUE agent en livre une petite (vitesse, tokens, aide partagée), voir AGENT_CONSIGNES.
Idées en attente : aide commune `synchroNow` (copiée 3 fois), aides Kaiju/Kozmo hors des lots, aide « poser une Échelle » dans TdgsKit.

EFFETS (priorité) : teste comme un joueur et dis comment ça rend à l'écran (effet proposé, cibles, bouton, depuis la
main ET le Cimetière). Un effet du Cimetière s'active en cliquant la carte ET avec le bouton en bas à gauche.
AUCUN raccourci ni « pas sûr » : une carte est faite exactement comme il faut. Sinon elle va dans docs/CARD_FIDELITY
« Écarts restants (connus) » et elle est refaite (vaut aussi pour les écarts déjà écrits). Mets cette règle dans les prompts des agents et le prompt suivant.
BANLIST : interdis les pires cartes qui empêchent de jouer, limite les autres. La liste spéciale
(docs/banlists/genesis.md + server.json) reste arrêtée à The Duelist Genesis.

TESTS : un maximum. Au moins un par carte plus les cas limites ; chaque bug = un test ; fuzz des nouvelles cartes et
croisé entre lots. Après les agents de cartes, lance UN SEUL agent de vérification (rôles « joueur », « écran » et « fidélité »)
sur la branche fusionnée. Garde 6 à 8 agents de cartes et des lots de la même taille.
Suite complète verte et tools/mod-compile.sh avant tout push sur main (« compile OK » après fusion ne suffit pas). Jamais de push forcé.
Relis les rapports : tout écart annoncé est renvoyé à son agent avant la fusion ; exige le rôle « écran » par le protocole.
TOKENS : agents arrêtés par la limite (« failed » sans rapport) = les relancer par send_message, ils repartent de leur branche.
Un envoi « stored » (session non démarrée) se redemande plus tard par un message court (programme un rappel avec send_later).
Un agent = 20 cartes au plus ; grep sur docs/AGENT_API.md ; ne lis jamais un gros fichier entier ; scripts EDOPro par tools/edopro.sh.

FIN : attends tous les retours, tools/merge-lots.sh, relis le moteur et un échantillon de chaque agent, banlist,
docs, liste, docs/PROMPT.md. Ménage des branches : lance le workflow « Ménage des branches » (case
Supprimer, sans « vieilles » ; `gh workflow run` échoue ici : `gh api -X POST repos/<dépôt>/actions/workflows/menage-branches.yml/dispatches
-f ref=main -F 'inputs[vraiment]=true'`). CI verte, vérifie dernier-build, donne le lien du .jar et un résumé (fait / pas fait /
reste). Préviens-moi quand le .jar est prêt. Compare la durée de CI (référence : dernier run vert de main ; +50 % = dis-le et corrige), puis tools/ci-durations.sh.
Au moins une amélioration de chaque : CI, tests, fuzz, tokens, avec avant/après. Ne lance rien d'autre pour la suite que le successeur (BOUCLE) ;
termine par le prompt suivant (celui-ci mis à jour).
AVANCEMENT (consigne du propriétaire, 2026-12-30) : à CHAQUE fin de session, AVANT d'écrire le nouveau prompt, lance
tools/progress.py et donne au propriétaire la ligne « X cartes sur Y (Z %) ».

BOUCLE (consigne du propriétaire, 2026-12-29) : quand tout est fini (CI verte, dernier-build vérifié, lien donné), lance TOI-MÊME
le chef suivant : create_session (même dépôt, mêmes modèle et environnement) avec ce prompt mis à jour, puis donne son lien.
UN SEUL successeur. Ne le lance pas si tu es bloqué, si la CI n'est pas verte ou quand toutes les cartes sont faites : dis-le.
Arrête la boucle si le propriétaire le demande.
```
