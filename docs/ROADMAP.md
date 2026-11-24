# Feuille de route (ordre de travail)

Chaque étape : code + tests (JUnit et/ou test client avec captures), build GitHub vert, commit poussé,
case cochée ici. Une pré-version `v0.1.0-alpha.N` est publiée après chaque étape visible en jeu.

## Fait
- [x] Moteur de duel, parseur PSCT, 39 scripts LOB
- [x] Core : decks, banlist, déblocages, boosters, échanges atomiques
- [x] Protocole réseau, session de duel, canal Fabric
- [x] Chargement des cartes depuis les datapacks
- [x] Écran de duel jouable + `/ygo duel bot|<joueur>`, `/ygo accept`, `/ygo spectate`
- [x] CI : démarrage d'un vrai serveur + test du vrai client avec captures d'écran
- [x] Retours de test (alpha.6-7) : attaque / Sacrifice / ciblage réparés, main visible, LP stylés, réponses auto, zone Bannies,
      dos de carte (+ image perso), survol, défilement du texte, glisser-déposer, animations

## À faire (dans l'ordre)
1. [x] **Illustrations** : brancher `CardImageCache` dans l'écran (miniatures sur les cartes, grande image dans le détail),
       texture GPU via `DynamicTexture`, repli immédiat sur le cadre coloré.
2. [x] **Profils joueurs persistants** : `ProfileManager` (JSON par joueur, sauvegarde asynchrone atomique),
       monnaie de départ, collection de départ (booster d'accueil).
3. [x] **Config serveur** `config/ygocraft/server.json` : chargement, valeurs par défaut, déblocages/banlist/économie.
4. [ ] **Classeur** (item lié au joueur) + écran collection paginé (filtres, recherche).
5. [ ] **Gestionnaire de decks** dans le Classeur : créer / renommer / supprimer / éditer, erreurs de `DeckValidator` affichées ;
       `/ygo duel` utilise le deck actif validé au lieu d'un deck aléatoire.
6. [ ] **Boutique de boosters classiques** (écran, probabilités affichées, ouverture animée).
7. [ ] **Duel Disk** (item, défi à 10-20 blocs, abandon si on s'éloigne) et **Table de duel** (bloc, places, spectateurs).
8. [ ] **Échanges** entre joueurs (écran, verrou anti-arnaque, réconciliation des decks).
9. [ ] Moteur : fenêtres de réponse dans toutes les (sous-)étapes, SEGOC, rejeu d'attaque, limite de main (6).
10. [ ] Scripts restants du LOB : Polymerization (+ Fusion), Swords of Revealing Light, Dragon Capture Jar,
        Two-Pronged Attack, Exodia (victoire spéciale).
11. [ ] Handshake de version client/serveur (message clair + lien de téléchargement).
12. [ ] Réglages client (`config/ygocraft/client.json`) : aides visuelles désactivables, langue des cartes.
13. [ ] Importeur Java d'extensions (`tools/`) pour le set suivant.
