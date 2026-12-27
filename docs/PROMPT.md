# Prompt à coller dans une nouvelle conversation (consigne du propriétaire : le garder à jour)

```
Active le skill ponytail. Dépôt : stephanethorr/Yu-Gi-Oh-minecraft-mod (add_repo, accès push). Pars de main.
Lis CLAUDE.md, docs/AGENT_START.md, docs/ARCHITECTURE.md, docs/ROADMAP.md, docs/worklists/ordre_chronologique.md.
Tu es le CHEF, 6 à 8 agents en parallèle (Agent isolation "remote" sans subagent_type). Réponds court, dis-moi où tu en es si c'est long.

CAP : tous les produits jusqu'à l'arrivée des Pendules (exclue), Xyz compris ; aucun Pendule ni Lien. Quand le cap est
atteint, on s'arrête là pour les cartes : le travail suivant est le portage (autres versions de Minecraft, Fabric et NeoForge).

AVANT : CI de main verte. D'ABORD refais l'écart de docs/CARD_FIDELITY « déclencheurs nés d'un combat après la Damage Step »
(moteur, un agent dédié ou toi, avant les lots). Prochaine ligne : la première de ordre_chronologique.md, puis la liste, sans trou.
tools/import-lot.py, branche neuve lot/base-<set>, tools/split-lots.py, docs/AGENT_CONSIGNES.md,
prompts de 3 lignes aux agents avec ton id de session. Prompts, messages et rapports entre agents EN FRANÇAIS (CLAUDE.md, règle 20).
Agents de cartes et de vérification : modèle sonnet, effort low, réglés à chaque lancement.

EFFETS (priorité) : teste comme un joueur et dis comment ça rend à l'écran (effet proposé, cibles, bouton, depuis la
main ET le Cimetière). Un effet du Cimetière s'active en cliquant la carte ET avec le bouton en bas à gauche.
AUCUN raccourci ni « pas sûr » : une carte est faite exactement comme il faut. Sinon elle va dans docs/CARD_FIDELITY
« Écarts restants (connus) » et elle est refaite (vaut aussi pour les écarts déjà écrits). Mets cette règle dans les prompts des agents et le prompt suivant.
BANLIST : interdis les pires cartes qui empêchent de jouer, limite les autres. La liste spéciale
(docs/banlists/genesis.md + server.json) reste arrêtée à The Duelist Genesis.

TESTS : un maximum. Au moins un par carte plus les cas limites ; chaque bug = un test ; fuzz des nouvelles cartes et
croisé entre lots. Après les agents de cartes, lance UN SEUL agent de vérification (rôles « joueur », « écran » et « fidélité »)
sur la branche fusionnée. Garde 6 à 8 agents de cartes et des lots de la même taille.
Suite complète verte et tools/mod-compile.sh avant tout push sur main. Jamais de push forcé.
TOKENS : un agent = 20 cartes au plus ; grep sur docs/AGENT_API.md ; ne lis jamais un gros fichier entier.

FIN : attends tous les retours, tools/merge-lots.sh, relis le moteur et un échantillon de chaque agent, banlist,
test_decks, docs, liste, docs/PROMPT.md. Ménage des branches : lance le workflow « Ménage des branches » (case
Supprimer, sans « vieilles »). CI verte, vérifie dernier-build, donne le lien du .jar et un résumé (fait / pas fait /
reste). Préviens-moi quand le .jar est prêt. Compare la durée de CI (référence 12 min 49 ; +50 % = dis-le et corrige).
Au moins une amélioration de chaque : CI, tests, fuzz, tokens, avec avant/après. Ne lance rien pour la suite ;
termine par le prompt suivant (celui-ci mis à jour).
```
