# Démarrage rapide pour l'agent (à lire en premier)

Ce fichier remplace la lecture complète des documents à chaque session. ROADMAP, CARD_FIDELITY et
ARCHITECTURE pèsent ensemble plus de 120 Ko : ne lis que les parties indiquées ici.

## 1. Règles

Lis `CLAUDE.md` en entier (court).

## 2. Où est le travail

- Prochaine case : `grep -n '^- \[ \]' docs/ROADMAP.md | head -5` (première case non cochée).
  Lis seulement la section « À faire (dans l'ordre) » (environ lignes 16 à 70), pas le reste.
- Journal : ne lis que les 20 dernières lignes (`tail -20 docs/ROADMAP.md`).
- Worklist du set en cours : `docs/worklists/<set>.md` (liste des cartes à scripter).
- Fidélité d'une carte : `grep -n '<nom de la carte>' docs/CARD_FIDELITY.md` ; ne lis pas le fichier entier.
- Architecture : ne lis que la section concernée (`grep -n '^## ' docs/ARCHITECTURE.md`).

## 3. Pour chaque nouvelle carte

1. Cherche une carte voisine déjà scriptée (même mécanique) dans `engine/src/main/java/com/ygocraft/cards/` et réutilise son style et ses aides.
2. Écris le script, puis un test de comportement par interaction (RealDuel).
3. Relecture : `CardTextAuditTest` doit passer. Une exception `EXCEPTIONS` doit avoir une raison en une ligne.
4. Ne relis pas les anciennes cartes : la relecture les couvre déjà à chaque lancement des tests.

## 4. Vérifier avant de pousser

- Tests locaux : `/home/claude/bin/ygotest.sh`.
- Ne boucle pas sur l'attente de la CI (environ 12 minutes). Pousse, mets à jour la case et le journal,
  puis termine. La prochaine exécution vérifie le résultat de la CI avant de continuer.
- Une case ne se coche que si sa CI est verte.

## 5. Pièges déjà rencontrés (ne pas les refaire)

- `destroy` détruit ; il n'annule pas. Une Magie Normale ou Jeu-Rapide détruite en chaîne se résout quand même.
- « When a monster is Summoned » ne répond qu'à une Invocation, pas à une Magie activée ensuite.
- Une carte qui reste sur le Terrain jusqu'à ce que son script la retire utilise `keepOnFieldWithCount` (compteur affiché juste), jamais un faux nombre de tours.
- Les tests qui parcourent des fichiers doivent être indépendants de l'ordre de lecture (la CI ne lit pas dans le même ordre).
- Les noms d'API Minecraft 26.3 ne se devinent pas : vérifie dans le dépôt.
- Une ligne de texte de lang trop longue fait échouer `EffectLabelsTest` (16 caractères max pour un libellé multi-effets).
- Le quota d'artefacts GitHub peut être plein : son échec seul n'est pas un échec du mod (la CI ignore désormais ces étapes).
- Un test client (`DuelScreenClientTest`) vérifie les débordements : un texte qui peut être long doit être raccourci.

## 6. Fin de session

Une case finie = code poussé, case cochée, ligne ajoutée au journal, `CARD_FIDELITY.md` mis à jour pour les
cartes concernées. Termine par un petit résumé en français : fait / pas fait / reste à faire.
