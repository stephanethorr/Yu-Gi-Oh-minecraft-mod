# Règles pour l'IA qui génère le code de YGOCraft

Lire `docs/ARCHITECTURE.md` avant toute modification. Résumé des règles non négociables :

1. **100 % Java** (Java 25). Pas de Lua, pas de scripts dans d'autres langages dans le projet.
2. **`engine/` et `core/` n'importent jamais `net.minecraft.*` ni `net.fabricmc.*`.** Ils doivent rester testables en JUnit pur.
3. **Le serveur fait autorité** : le client n'envoie que des `Action` / intentions ; tout est revalidé côté serveur.
4. **Information cachée** : seul `DuelState.viewFor` / `DuelEngine.viewFor` produit ce qui part vers un client.
   Ne jamais sérialiser `CardInstance` ni `DuelState`. Un filtre de *cible* ne doit pas dépendre de l'identité d'une carte face verso.
5. **Scripts de cartes** : seulement via `EffectContext` (jamais de mutation directe de `DuelState`).
   Un script = quelques lignes ; si une mécanique manque, l'ajouter à `EffectContext`/`Filters`, pas dans le script.
6. **Pas d'I/O ni de réseau sur le thread serveur ou de rendu** : exécuteurs dédiés, sauvegardes atomiques (`.tmp` + `ATOMIC_MOVE`).
7. **Profils joueurs** : toute mutation sous `PlayerProfile.lock()` ; deux profils = verrouillage dans l'ordre des UUID.
8. **Erreurs utilisateur** = clés de traduction (`ygocraft.…`), jamais de texte en dur côté serveur.
9. Chaque règle de jeu ajoutée au moteur vient avec un test JUnit (`engine/src/test`).
10. **Rendu GUI (26.3)** : dans une même couche, le TEXTE est toujours dessiné au-dessus des FONDS, quel que soit l'ordre.
    Pour qu'un panneau/superposition recouvre vraiment ce qui est derrière (textes compris), appeler `g.nextStratum()` avant.
11. Données de cartes = JSON (`docs/FORMATS.md`). Pas une carte par fichier : un fichier par extension.

Commandes : `./gradlew :engine:test :core:test` (rapide, sans Minecraft) ; `./gradlew :mod:runClient`.
12. **Longueur de conversation** : prévenir le propriétaire dès que la conversation devient longue (résumé automatique
    du contexte, beaucoup de lots ou de gros fichiers lus) : lui dire de changer de conversation, mettre à jour
    `docs/ROADMAP.md` (case « REPRISE ») et lui donner le message à coller dans la nouvelle conversation.
13. **Skills ponytail** : `.claude/skills/` (copie de github.com/stephanethorr/claude-skills) se charge tout seul.
    Active le skill `ponytail` au début de chaque conversation. S'il manque, ou pour le mettre à jour : cloner ce dépôt
    et recopier son dossier `.claude/skills/` ici.
14. **Docs courtes** : dès qu'un travail est fini et validé (CI verte), SUPPRIME-le des `.md` (cases, journal, rapports,
    « corrigé le … ») ; l'historique reste dans git. Garde : ces règles, l'architecture, les formats, les écarts encore
    ouverts et les tableaux « mécanique → cartes » de CARD_FIDELITY (ils servent à réutiliser les primitives).
15. **Livrable = le .jar** : le propriétaire ne compile pas. À la fin de chaque session, une fois la CI de `main` verte, donne-lui
    le lien direct https://github.com/stephanethorr/Yu-Gi-Oh-minecraft-mod/releases/download/dernier-build/ygocraft.jar
    (vérifie via `gh api repos/stephanethorr/Yu-Gi-Oh-minecraft-mod/releases/tags/dernier-build` que le commit cité = ton dernier push)
    et le texte à coller dans la prochaine conversation.
16. **Produits spéciaux** (decks de démarrage et de structure, packs de tournoi, promos, tins…) : on n'en crée un QUE s'il
    apporte au moins une carte introuvable ailleurs (autre illustration = même carte). Un produit dont TOUTES les cartes
    s'obtiennent dans une extension classique débloquée (même sortie après lui) ou un produit spécial sorti avant lui est
    retiré de la vente et des dons automatiquement (`BoosterOpener.isRetired`), pas supprimé. Un petit produit (6 cartes au plus :
    promo, tin) dont toutes les cartes existent dans une extension classique, même sortie plus tard, est caché à toute date. Sinon, mêmes exigences qu'une
    extension normale (tous les scripts, un test par carte, audit, bots, déblocage par date). Seuls changent le prix et le contenu :
    - deck de démarrage ou de structure : 1000, deck entier ;
    - pack de tournoi et petit pack du même genre : 80 (3 cartes au hasard pour un pack de tournoi) ;
    - promo, tin, carte de jeu vidéo ou de championnat : 150, 1 carte au hasard du lot ;
    - gros booster de réimpression (Dark Beginning, Dark Revelation) : 100, 9 cartes comme un booster normal.

    Duel Terminal, Duelist Pack et Hidden Arsenal ne sont pas non plus dans les coffres ni le Booster aléatoire (`SealedBoosters.inChests`).

    Onglet « Spéciales » ; jamais dans les coffres ni dans le Booster aléatoire ; code unique dans le mod ; une réimpression garde
    exactement le même texte que dans son extension. Produit d'un type nouveau : prends le prix du type le plus proche et
    signale-le au propriétaire.
17. **Réimpressions et illustrations différentes** : une carte déjà dans le mod n'est JAMAIS recodée. Même effet = même script, mêmes
    textes et mêmes données ; seuls changent le numéro, la rareté et, s'il y en a une, la nouvelle illustration.
    - Même illustration : même `id`, on ajoute seulement la ligne dans le nouveau produit.
    - Illustration différente : une version à part, avec sa propre image, liée à la carte d'origine (champ `alias`, ROADMAP case 25).
    - Toutes les versions d'une carte comptent ENSEMBLE : 3 exemplaires au total dans un deck (jamais 3 Dark Magician d'une illustration
      + 3 d'une autre), et la banlist, les Matériels et les « une fois par tour » les voient comme une seule et même carte.
18. **Decks de test** : `/decktest give <joueur>` (opérateurs) donne les decks de `mod/src/main/resources/ygocraft/test_decks.json`, avec
    dans le chat ce qu'il faut essayer. Ce fichier ne contient QUE ce qui reste à essayer à la main :
    - à chaque lot, ajoutes-y les cartes dont l'interface ou la mécanique est nouvelle (bouton, choix, façon d'Invoquer, affichage),
      avec une phrase simple en français qui dit quoi faire et quoi voir ; pas les cartes ordinaires déjà couvertes par les tests ;
    - retire une carte quand le propriétaire dit qu'elle marche, OU quand tu en es sûr toi-même (un test la couvre de bout en
      bout, écran compris : test client ou capture de la CI) ; il n'a pas à la confirmer. Dans le doute, ou si elle ne marche pas,
      corrige-la et laisse-la ;
    - 40 cartes par deck, peu de decks, avec de la pioche pour voir vite les cartes à tester (`ManualTestDecksTest` vérifie) ;
    - à la fin de la session, rappelle au propriétaire la commande et ce qui a changé dans la liste.
19. **Cartes non autorisées en vrai** (consigne du propriétaire) : une carte physique qu'on ne pouvait pas jouer en tournoi
    (exemplaire unique offert à une personne, carte non officielle ou « non légale ») reste dans le mod mais est INTERDITE dans la
    liste conseillée. À vérifier à chaque produit ajouté (`cardinfo.php?misc=yes`, champ `formats`, pas toujours fiable : Yugipedia
    « Not Legal » en cas de doute).
20. **Messages entre agents en français** (consigne du propriétaire) : tout prompt, message ou rapport échangé entre le chef et
    les agents (`Agent`, `send_message`) est écrit en français, réponses comprises. Le rappeler dans chaque prompt d'agent.
