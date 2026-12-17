# Agent « fidélité » (travail en parallèle de l'agent « extensions »)

Deux agents travaillent en même temps. Les règles ci-dessous évitent tout conflit ; la fusion se fait en une fois.

## Qui fait quoi

| | Agent « extensions » | Agent « fidélité » (toi) |
|---|---|---|
| Branche | `main` | `main` quand il travaille seul (consigne du propriétaire, 2026-12-17), sinon `fidelity/travail` |
| Cartes | extensions NON finies (IOC, puis AST, SOD…) | extensions finies : LOB, MRD, MRL, PSV, LON, LOD, PGD, MFC, DCR |
| Scripts | `engine/.../cards/ioc/**` (et les suivantes) | scripts des extensions finies (`cards/lob` … `cards/dcr`) |
| Tests | `Ioc*Test`, tests de la nouvelle extension | `Fid*Test` (nouveaux fichiers) + tests existants des extensions finies |
| ROADMAP | case 24 seulement | cases `0a`, `0b` et les « écarts » que tu ajoutes avant `24` |
| CARD_FIDELITY.md | ajoute SA section d'extension EN FIN de fichier | corrige EN PLACE les sections des extensions finies ; n'ajoute jamais en fin de fichier |

## Ton travail

1. Lis `CLAUDE.md`, `docs/AGENT_START.md` (méthode, pièges, recettes), `docs/ARCHITECTURE.md`.
2. Ordre : cases `0a` (« A, then B ») puis `0b` (priorité du joueur du tour) de `docs/ROADMAP.md`, puis chaque ligne « Écart » /
   « Choix et écarts connus » de `docs/CARD_FIDELITY.md` (D.D. Warrior Lady, Cyber Raider, Vocabulaire, etc.), de la plus
   répandue (le plus de cartes touchées) à la plus rare. Objectif : AUCUN écart connu par rapport aux textes officiels et à EDOPro.
3. Une famille d'écarts par lot : primitive moteur générique d'abord, cartes ensuite, un test par carte touchée (cas limites d'abord).
4. Quand un écart est corrigé et validé : supprime sa ligne d'écart de `CARD_FIDELITY.md` (CLAUDE.md règle 14).

## Règles anti-conflit (obligatoires)

- Seul agent (consigne du propriétaire) : travaille et pousse sur `main` (rebase sur `origin/main`, suite complète avant chaque push).
  Sinon : branche depuis `main` à jour (`git fetch origin main && git checkout -b fidelity/travail origin/main`), jamais `main`.
- Avant chaque push : `git fetch origin main && git rebase origin/main` ; résous les conflits tout de suite (petits et fréquents
  valent mieux qu'un gros à la fin). Pousse avec `git push -u origin fidelity/travail` (`--force-with-lease` après un rebase).
- Fichiers moteur partagés (`DuelEngine.java`, `EffectContext.java`, `EffectParts.java`, `EffectDefinition.java`, fichiers de
  langue) : hunks petits et locaux, JAMAIS de reformatage, de déplacement de code ni de renommage ; une nouvelle primitive =
  méthode ajoutée près de ses voisines, pas en fin de fichier (les deux agents ajoutent en fin de fichier : c'est là que ça casse).
- Fichiers de langue : ajoute tes lignes au milieu du bloc concerné, pas avant le `}` final (l'autre agent y ajoute les siennes).
- N'édite PAS : `cards/ioc/**`, `docs/worklists/**`, `RealDuel.SETS`, `SealedBoosters.BUNDLED`, `BuiltinCardScripts`, la case 24.
- Journal (fin de `ROADMAP.md`) : n'y touche pas ; mets ton résumé dans le message du commit et dans ta réponse finale.
- Une primitive existante qui passe ses tests ne se modifie pas : si tu dois changer un comportement, ajoute un test qui prouve l'ancien
  cas inchangé.
- CI : ouvre une PR draft `fidelity/travail` → `main` (`gh api repos/<o>/<r>/pulls -f title=… -f head=fidelity/travail -f base=main -F draft=true`) ;
  elle lance la CI. Ne la fusionne pas : la fusion est faite par l'agent « extensions » (ou le propriétaire) quand la CI est verte.
- Tests : `AGENT_START.md` §7 (javac + JUnit, `--select-class`) ; suite complète en arrière-plan avant chaque push.

## Fin de session

Réponse en français : fait / pas fait / reste à faire, + « Amélioration : … » (AGENT_START §3 bis, point 4) ajoutée dans
`AGENT_START.md` (section Recettes, une ligne).

## Fusion (agent « extensions » ou propriétaire)

`git fetch origin && git merge --no-ff origin/fidelity/travail` sur `main` à jour ; suite complète + CI verte, puis push. Si un
conflit apparaît, la version de `main` gagne pour `cards/ioc/**`, celle de `fidelity/travail` pour les extensions finies.
