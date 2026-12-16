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
0a. [ ] **écart : « A, then B » dans un même effet** (CARD_FIDELITY, Vocabulaire) : le moteur traite « then » comme
        « and » (simultanés) ; B devrait pouvoir faire manquer son moment à un « When … : you can » déclenché par A.
        - [ ] `EffectContext.then()` : frontière d'étape dans les événements d'une résolution ;
        - [ ] « manque son moment » calculé sur la dernière étape seulement (« and » : toutes) ;
        - [ ] scripts dont le texte dit « then » passés à `then()`, vérifiés par `CardTextAuditTest`, tests RealDuel.
0b. [ ] **écart : priorité du joueur du tour après sa propre déclaration d'attaque** (Spirit Ryu, LOD lot C) : la
        réponse s'ouvre seulement à l'adversaire, d'où Spirit Ryu utilisable au début du Damage Step.
        - [ ] fenêtre de réponse au joueur du tour d'abord après la déclaration d'attaque (Battle Step) ;
        - [ ] Spirit Ryu sans `allowedInDamageStep` (EDOPro : effet rapide hors Damage Step), tests RealDuel + fuzz.
1. [x] **Illustrations** : brancher `CardImageCache` dans l'écran (miniatures sur les cartes, grande image dans le détail),
       texture GPU via `DynamicTexture`, repli immédiat sur le cadre coloré.
2. [x] **Profils joueurs persistants** : `ProfileManager` (JSON par joueur, sauvegarde asynchrone atomique),
       monnaie de départ, collection de départ (booster d'accueil).
3. [x] **Config serveur** `config/ygocraft/server.json` : chargement, valeurs par défaut, déblocages/banlist/économie.
4. [x] **Classeur** (item lié au joueur) + écran collection paginé (filtres, recherche).
4b. [x] **Classeur : tri et filtres combinables** (demande utilisateur, PRIORITAIRE) : tri par nom / niveau / ATK / DEF / nombre / type,
       croissant ou décroissant ; filtres cumulables : type de carte (Monstre/Magie/Piège), attribut, niveau, type de monstre,
       sous-type de Magie/Piège ; recherche par nom en plus. Filtre partagé côté core (CollectionQuery) + protocole + écran.
5. [x] **Gestionnaire de decks** dans le Classeur : créer / renommer / supprimer / éditer, erreurs de `DeckValidator` affichées ;
       `/ygo duel` utilise le deck actif validé au lieu d'un deck aléatoire.
6. [x] **Boutique de boosters classiques** (écran, probabilités affichées, ouverture animée).
7. [x] **Duel Disk** (item offert, défi au clic droit sur un joueur à 10-20 blocs, bouton [Accepter], avertissement puis abandon si on s'éloigne).
7b. [x] **Table de duel** (bloc à poser, deux places, lancement du duel à proximité, spectateurs dans le rayon `spectator_range`). — fait : clic droit = s’asseoir, 2 places = duel, clic pendant un duel = observer, Maj+clic seul = entraînement contre le bot ; offerte à la bienvenue.
8. [x] **Échanges** entre joueurs (écran, verrou anti-arnaque, réconciliation des decks). — fait : `/ygo trade <joueur>` + [Accepter], écran d’échange (cartes + pièces), Prêt puis Confirmer avec verrou de 3 s, échange atomique, decks réconciliés.
9. [x] Moteur : fenêtres de réponse dans toutes les (sous-)étapes, SEGOC, rejeu d'attaque, limite de main (6). — fait : fenêtres ouvertes seulement si quelqu’un peut répondre (comme Master Duel), rejeu, SEGOC (tour d’abord, obligatoires avant optionnels), défausse au choix en End Phase.
9b. [x] **Toutes les mécaniques d'invocation** (demande utilisateur : à prévoir dès maintenant dans le moteur, même si les
        extensions qui les utilisent viendront plus tard) :
        - données de carte : Rang (Xyz), Note Lien + flèches (Lien), Échelle Pendule, matériels requis (texte → script) ;
        - zones : 2 zones Monstre Extra (règles Lien), zones Pendule (dans les zones Magie/Piège 1 et 5) ;
        - **Fusion** (Polymerization + matériels de la main/du terrain, Fusion de contact), **Rituel** (Magie Rituelle +
          sacrifices dont le total des Niveaux convient), **Synchro** (1 Syntoniseur + non-Syntoniseurs, somme des Niveaux),
          **Xyz** (monstres de même Niveau superposés, Rang, unités de matériel détachables), **Pendule** (zones Pendule,
          échelles, Invocation Pendule depuis la main / l'Extra Deck face recto), **Lien** (matériels = Note Lien, flèches,
          zones pointées, pas de DEF ni de position défense) ;
        - actions + décisions moteur pour chaque procédure, tests JUnit par mécanique, et UI (choix des matériels dans l'écran de duel).
        Découpage (une sous-étape par itération) :
        - [x] 9b-1 : données (Rang, Note Lien + flèches, Échelle, matériels nommés, nombre de matériels ; JSON + FORMATS),
              règles pures de matériels pour les 6 mécaniques (`MaterialRules`), procédures moteur **Fusion** et **Rituel**
              (`EffectContext.fusionSummon/ritualSummon`), règle « Invoqué correctement » avant résurrection, matériels des
              10 Fusions du LOB.
        - [x] 9b-2 : choix pendant la résolution (décision moteur « choisir des cartes » + écran) — requis par Polymerization.
              Fait : `EffectContext.select` (résolution suspendue puis rejouée), cartes cachées montrées de dos, panneau de choix.
        - [x] 9b-3 : zones Monstre Extra + zones Pendule (Master Rule 5), placement depuis l'Extra Deck.
              Fait : zones Extra partagées (une par joueur), `ExtraDeckZones` (révision 2020, flèches Lien des deux joueurs),
              Échelles Pendule (glisser sur la zone), Pendule détruit → Extra Deck, rangée centrale à l'écran.
        - [x] 9b-4 : procédures Synchro / Xyz (unités de matériel, détachement) / Lien (flèches, zones pointées) /
              Pendule (Échelles posées, Invocation Pendule une fois par tour) : actions + tests + UI.
              Fait : `Action.ProcedureSummon` (Synchro / Xyz / Lien, mécanique selon le cadre, zones Master Rule 5 en
              comptant les zones libérées), unités de matériel Xyz (zone OVERLAY, détachement, Cimetière avec le Xyz),
              Lien toujours en attaque, `Action.PendulumSummon` (une fois par tour, main + Pendules face recto de l'Extra
              Deck) ; écran : clic sur l'Extra Deck → panneau → matériels ; bouton « Invocation Pendule ».
10. [x] Scripts restants du LOB : Polymerization (+ Fusion), Swords of Revealing Light, Dragon Capture Jar,
        Two-Pronged Attack, Exodia (victoire spéciale). — fait : toutes les cartes à effet du LOB sont scriptées ; nouvelles briques moteur : restrictions continues (attaque interdite, défense forcée), cartes qui restent N tours adverses, conditions de victoire spéciale (vérifiées dès la pioche).
11. [x] Handshake de version client/serveur (message clair + lien de téléchargement). — fait : phase de configuration, canal gelé `ygocraft:handshake`, refus clair avec lien (repli anglais pour les clients sans le mod), option `client_requirement.required`.
12. [x] Réglages client (`config/ygocraft/client.json`) : aides visuelles désactivables, langue des cartes. — fait : bouton « Réglages » du Classeur, écran dédié, enregistrement atomique en arrière-plan, langue Auto / forcée appliquée à tous les écrans.
13. [x] Importeur Java d'extensions (`tools/`) pour le set suivant. — fait : module `tools` (`gradle :tools:run --args="--set MRD"`), conversion testée hors ligne, essai réel sur Metal Raiders (144 cartes, 15 Fusions avec matériels) ; l'ajout de MRD au mod attendra ses scripts.
14. [x] **Économie complète** : récompenses de victoire / défaite / connexion quotidienne (config `economy`), solde plafonné,
        affichage du solde ; événements API `YgoEvents` réellement déclenchés (duel, booster, carte obtenue, échange, deck). — fait : `EconomyRules` (plafond, débit tout-ou-rien, rien contre le bot, rien avant le tour 3, rien pour le perdant qui abandonne, quotidienne mémorisée dans le profil ; premier jour = cadeau de bienvenue), message avec le nouveau solde ; les 8 événements sont déclenchés ; `YgoApi` publiée au démarrage.
15. [x] **Validation avant duel partout** (commande, Table, Duel Disk) : banlist, déblocages, possession, taille ;
        message clair listant chaque problème et quoi corriger ; deck actif choisi dans le Classeur. — fait : `DuelReadiness` (une seule décision, testée) appelée au défi (commande et Duel Disk : le défieur est prévenu avant l'envoi, le défié averti s'il devra corriger), à l'acceptation, à la Table et contre le bot ; problèmes détaillés ; option `duel.allow_loaner_decks`.
16. [x] **Spectateurs depuis la Table de duel** (rayon `spectator_range`) et liste des duels en cours. — fait : Table (7b) + rayon `spectator_range` appliqué partout (pour commencer ET pour continuer à observer : un spectateur qui s'éloigne cesse d'observer), `/ygo duels` avec bouton [Regarder].


## Phase 2 (après la feuille de route initiale, toute cochée le 2026-11-25)

Tirée des TODO restants du code et de la demande d'origine (10 000+ cartes, datapacks, fluidité en serveur) :

17. [x] **Données de cartes des datapacks envoyées aux clients** (extensions ajoutées côté serveur : le client n'a
        aujourd'hui que les cartes embarquées) + URLs d'images de la config serveur transmises au handshake. — fait : annonce des fichiers (SHA-256) à la connexion, envoi gzip en morceaux de 256 Ko des seuls fichiers manquants, empreinte vérifiée, cache disque `config/ygocraft/cache/cards` ; URLs d'images du serveur (https + {id}) appliquées.
18. [x] **Reconnexion** : délai de grâce (60 s) avant l'abandon d'un joueur déconnecté pendant un duel ; il retrouve
        son duel en revenant. — fait : duel en pause (le moteur n'agit pas à sa place), `duel.reconnect_grace_seconds` (60 par défaut), resynchronisation complète au retour (écran, état filtré, invite), adversaire prévenu ; abandon à l'expiration.
19. [x] **Fidélité** : identité « nouvelle carte » complète pour les cibles (une carte qui a quitté puis retrouvé le
        terrain n'est plus la même cible) ; Fissure : choix du joueur en cas d'égalité d'ATK. — fait : « incarnation » de chaque carte (change à chaque changement de zone ou remise face verso), relevée à l'activation et vérifiée à la résolution ; Fissure demande au joueur en cas d'égalité.
20. [x] **Metal Raiders (MRD)** : scripts des 93 cartes à effet (par lots), puis ajout des données importées par
        `tools/` (débloquées par date comme le LOB).
        Découpage (78 cartes à scripter, les 15 Fusions n'en ont pas besoin) :
        - [x] 20a : données MRD dans le mod (verrouillées par date : sortie 2002-06-26) + lot A (20 cartes : attaquants
              directs, auras d'Attribut, Tremendous Fire, Heavy Storm, Block Attack, Soul Release, Magician of Faith,
              Mask of Darkness, Princess of Tsurugi, Mirror Force) ; capacité moteur « peut attaquer directement ».
        - [x] 20b : déclencheurs génériques (dommages de combat infligés, envoyé au Cimetière, changement de position…) +
              les cartes qui en dépendent (White Magical Hat, Masked Sorcerer, Sangan, Witch of the Black Forest, Crass / Dream
              Clown, The Unhappy Maiden, Robbin' Goblin, The Bistro Butcher, The Immortal of Thunder…).
        - [x] 20c : effets d'ignition / rapides des monstres (Catapult Turtle, Cannon Soldier, Time Wizard, Barrel Dragon,
              Thunder Dragon, Kuriboh, Sanga / Kazejin / Suijin…) et Contre-Pièges avec négation (Solemn Judgment, Magic
              Jammer, Seven Tools of the Bandit, Horn of Heaven).
        - [x] 20d : stats variables (Swamp / Lava Battleguard, Shadow Ghoul, Muka Muka, Insect Soldiers of the Sky),
              Équipements à effet continu (Stim-Pack, Germ Infection, Paralyzing Potion, Sword of Deep-Seated),
              Tribute to the Doomed, The Cheerful Coffin, Share the Pain, Jirai Gumo, Dragon Piper, Big Eye.
        - [x] 20e : contrôle et effets différés (Blast Juggler — en Standby Phase, Change of Heart, Mushroom Man #2,
              Dark Elf — coût d'attaque, Ring of Magnetism — attaque forcée, Electric Lizard, Steel Scorpion,
              Shield & Sword) ; les déclencheurs de Standby / End Phase s'évaluent pendant la phase concernée.
        - [x] 20f : le reste (Invocations spéciales sous condition : Gate Guardian, Harpie Lady Sisters + Elegant Egotist,
              Moths + Cocoon of Evolution ; Castle of Dark Illusions, Pumpking, Fake Trap) + test « toutes les cartes à
              effet de MRD ont un script ».

## Phase 3 (demandée le 2026-11-25 : corrections, filtres, duellistes errants, puis toutes les extensions)

21. [x] **Image des boosters** : la boutique et l'ouverture montrent la vraie image du paquet (et non une carte qu'il
        contient) — champ `image_url` des boosters/extensions (rempli par l'importeur depuis l'image d'extension de
        YGOPRODeck, téléchargée à l'exécution comme les cartes), repli : un paquet dessiné (couleur de l'extension, nom,
        code). + **Aperçu du contenu** : bouton « Contenu » dans la boutique → liste paginée des cartes du paquet avec
        leur rareté (et le nombre déjà possédé), survol = détail de la carte. Capture de la boutique et de l'aperçu.
21b. [x] **Boosters scellés dans les coffres** : objet « Booster scellé » (un par booster défini + un « Booster
        aléatoire » qui tire dans le pool de toutes les extensions débloquées, mêmes taux), clic droit = même écran
        d'ouverture animée que la boutique, cartes ajoutées à la collection. Ajout à TOUTES les tables de loot de
        coffres (vanilla, autres mods, datapacks : toute table `chests/…`), 55 % de chances d'y trouver un booster, tiré
        parmi les boosters dont l'extension est débloquée sur le serveur (jamais une extension future) — le choix se
        fait à l'ouverture du coffre côté serveur. Tests (tirage, déblocage, booster aléatoire) + capture.
21c. [x] **Détail des cartes dans l'éditeur de deck et la boutique** : survoler une carte de la collection (le clic l'ajoute
        toujours) affiche son détail dans une bulle, du côté opposé au curseur (le deck reste visible) : grande image, nom, type/attribut/niveau, ATK/DEF, texte
        d'effet complet (défilable), extension et rareté, nombre possédé / dans le deck. Capture vérifiée.
        Idem dans la boutique (ouverture et aperçu du contenu) : survol = détail, clic = détail épinglé.
22. [x] **Filtres du Classeur et de l'éditeur de deck** : ATK min/max, DEF min/max, cadre (Normal, Effet, Fusion,
        Rituel, Synchro, Xyz, Lien, Pendule, Jeton), capacités (Syntoniseur, Flip, Toon, Spirit, Union, Gémeau),
        Note Lien, Échelle Pendule, extension, rareté, doublons (×2, ×3+). Tous présents même si aucune carte ne les
        utilise encore. Tests de CollectionQuery + captures.
22b. [x] **Modèles 3D du Classeur et du Duel Disk** (demandés le 2026-11-25) : modèles d'objets en 3D détaillés mais
        dans le style Minecraft (cubes alignés sur la grille 16×16, textures pixel 16 px/bloc, pas de lissage) :
        Classeur = livre-classeur épais avec couverture en cuir, coins et fermoir métalliques, tranche de pages, œil
        doré gravé ; Duel Disk = bracelet + plateau en éventail à 5 emplacements de cartes, compteur de LP, deck
        inséré. Positions d'affichage soignées (main droite/gauche, 1re/3e personne, GUI, sol, cadre). Captures.
22c. [x] **Duel Disk : 16 couleurs, porté au bras, touche de défi** (demandé le 2026-11-25) :
        - [x] 22c-1 : le Duel Disk existe dans les 16 couleurs de teinture de Minecraft (même modèle, seules les couleurs
              du plateau changent ; couleur de base = actuelle) ; teinture par recette (Duel Disk + colorant) ; captures.
        - [x] 22c-2 : un joueur qui a un Duel Disk dans son inventaire le porte visiblement à l'avant-bras gauche (couche
              de rendu du joueur, visible par les autres), avec la couleur de son disque ; capture 3e personne.
        - [x] 22c-3 : touche « Défier » (R par défaut, modifiable dans les Contrôles) : en visant un joueur proche qui a
              aussi un Duel Disk, ouvre un petit écran « Duel » / « Échange » ; l'autre reçoit un ÉCRAN de proposition
              (pas un message de chat) : qui le défie, quoi, [Accepter] / [Refuser], expiration après 30 s. La Table de duel
              et les échanges par commande restent disponibles.
22d. [x] **Interactions des cartes exactes — PRIORITÉ** (demandé le 2026-11-25 : « c'est le plus important ») :
        corriger les approximations connues, puis relire carte par carte LOB + MRD (texte officiel ↔ script) et
        ajouter un test par interaction corrigée :
        - [x] 22d-1 : Blast Juggler = effet d'Ignition activable pendant VOTRE Standby Phase (pas un déclencheur) ;
              Dark Elf = coût de 1000 LP payé à la déclaration d'attaque (pas un effet en chaîne).
        - [x] 22d-2 : Electric Lizard / Steel Scorpion : effet appliqué après le combat (le monstre a été attaqué et le
              combat a eu lieu), pas dès la déclaration ; Fake Trap : seulement contre un effet qui détruirait un Piège.
        - [x] 22d-3 : audit complet LOB + MRD (texte ↔ script, timing, cibles, coûts, OPT) + corrections + tests ;
              bots en duel 50 parties sans erreur moteur ; liste des écarts restants (s'il y en a) documentée.
              → fait : voir docs/CARD_FIDELITY.md.
22e. [x] **Onglet créatif + recettes simples** (demandé le 2026-11-25) : onglet « YGOCraft » avec tous les objets (Classeur,
        Duel Disk dans les 16 couleurs, boosters scellés, Table de duel, Table d'échange) ; recettes simples : Duel Disk
        (lingots de fer, barres de fer, cuir, redstone), recoloration (Duel Disk + colorant), Classeur (livre + cuir + or),
        Table de duel (planches + laine verte + lingot d'or) ; nouvelle **Table d'échange** (bloc : deux joueurs s'y
        installent → écran d'échange, alternative au Duel Disk et à /ygo trade) ; beaux modèles 3D (style Minecraft) pour
        la Table de duel (refaite) et la Table d'échange ; tests des recettes + captures.
22f. [x] **Écarts restants des cartes** (docs/CARD_FIDELITY.md, demandé le 2026-11-25) :
        - [x] 22f-1 : vrai choix d'option dans le duel (décision « ChooseOption » : moteur, protocole, panneau client) ;
              position Attaque / Défense proposée avec deux boutons (remplace le choix « cliquer la carte »).
        - [x] 22f-2 : position au choix aussi pour les Invocations par procédure (Gate Guardian, Moths, Synchro, Xyz ;
              Lien toujours en Attaque) ; pile ou face annoncé par le joueur (Time Wizard, Jirai Gumo).
        - [x] 22f-3 : Two-Pronged Attack au texte actuel (« Target 2 monsters you control and 1 monster your opponent
              controls; destroy them. ») + mise à jour de CARD_FIDELITY.md (plus aucun écart connu).
22g. [x] **Decks en cases + pochettes (sleeves)** (demandé le 2026-11-25, avant les extensions) :
        - [x] 22g-1 : onglet Decks en GRILLE de cases (pas une liste) : une case par deck avec sa carte de couverture
              (au choix du joueur, sinon une carte du deck au hasard), son nom, Main/Extra/Side et sa validité ; une case
              « + Nouveau deck » ; clic = ouvrir le deck dans l'éditeur ; bouton « Choisir la couverture » dans l'éditeur.
        - [x] 22g-2 : pochettes (dos des cartes) au choix dans les Réglages : dos de base, dos de base décliné en
              plusieurs couleurs, dos unis de couleur ; aperçu ; la pochette choisie est synchronisée par le serveur et
              visible par l'adversaire pendant le duel.
        - [x] 22g-3 : pochette personnalisée : image du fichier (config/ygocraft/card_back.png) avec un bouton « Ouvrir le
              dossier », ou image depuis une URL https (téléchargée, mise en cache) ; visible par soi (les autres voient
              la pochette prédéfinie choisie).
22h. [x] **Monnaie : symbole, affichage dans l'inventaire, sacs d'argent** (demandé le 2026-11-25) : la monnaie est
        représentée par un symbole original « œil dans une pyramide » (pièce dorée, pas de reproduction d'un objet
        officiel) partout (boutique, Classeur, échanges, récompenses) ; solde affiché à droite de l'inventaire (symbole +
        quantité) ; sacs d'argent NON craftables trouvés dans les coffres (petit / moyen / gros : plus il rapporte, plus il
        est rare ; ex. 25–50 / 100–200 / 400–800, probabilités 20 % / 7 % / 2 % par coffre, réglables) ; clic droit =
        crédité ; échange de monnaie dans l'écran d'échange (existe déjà) vérifié et affiché avec le nouveau symbole ;
        tests + captures.
22h2. [x] **Classeur : vendre les exemplaires en trop (au-delà de 3)** (demandé le 2026-11-25) : une carte possédée
        en x3 sert dans tous les decks (inchangé) ; au-delà de 3 exemplaires, le joueur PEUT (jamais automatique)
        échanger chaque exemplaire en trop contre 1 point de monnaie : bouton « vendre 1 » sur la carte (un par un) et
        bouton « vendre tout le surplus » (toutes les cartes, ne garde que 3 de chaque) avec confirmation ; impossible
        sous 4 exemplaires ; revalidé côté serveur sous le verrou du profil (cartes proposées dans un échange
        exclues) ; tests + captures.
22h2b. [x] **Recherche des cartes en français** (demandé le 2026-11-25) : la recherche du Classeur et de l'éditeur de
        deck trouve le nom d'une carte dans toutes les langues des fichiers de cartes (anglais, français…), sans tenir
        compte des majuscules, des accents ni des ligatures (« dragon a trois cornes » → Dragon à Trois Cornes) ;
        test JUnit.
22i. [x] **Duel : Cimetières consultables, carte du dessus, cartes révélées** (demandé le 2026-11-25) : clic sur un
        Cimetière (le sien ou celui de l'adversaire) → panneau avec toutes ses cartes (détail au survol) ; la carte du
        dessus du Cimetière est affichée sur la zone (= la dernière carte envoyée) ; quand un effet ajoute une carte du
        Deck (ou d'une autre zone cachée) à la main, elle est révélée à l'adversaire (panneau « Carte révélée ») comme
        dans le vrai jeu ; tests moteur (révélation) + captures.
22h3. [x] **Duel : compteurs et tours restants affichés sur les cartes** (demandé le 2026-11-25) : sur le Terrain,
        un badge sur la carte montre ses compteurs (ex. compteurs de Magie) et le nombre de tours restants des effets
        à durée (Swords of Revealing Light : « 3 tours », etc.) ; aussi dans le panneau de détail au survol ; données
        envoyées par la vue filtrée (`viewFor`), jamais d'information cachée ; tests moteur + capture.
22h4. [x] **Extension Spell Ruler (MRL), avancée avant le Marchand et les bots** (demandé le 2026-11-25 : « une seule
        autre extension avant les dresseurs ») : données via `tools/` (cartes + extension + booster, débloquée par
        date), scripts par lots avec tests, test « toutes les cartes à effet ont un script », audit de fidélité carte
        par carte, 50 duels de bots sans erreur moteur, docs/CARD_FIDELITY.md mis à jour. Le Marchand (22j) attend sur
        la branche `wip/marchand`.
22j. [x] **PNJ Marchand de boosters** (demandé le 2026-11-25) : PNJ invincible (aucun dégât, ni feu, ni chute, ni
        poussée), sans IA (immobile, ne disparaît pas), clic droit = même écran que la boutique ; seuls les OP le font
        apparaître (œuf d'apparition réservé aux opérateurs / commande /ygo merchant), retiré par un OP accroupi ;
        modèle humanoïde avec tenue de marchand originale ; captures.
23. [x] **Duellistes errants (bots)** : des PNJ duellistes apparaissent dans le monde et se promènent ; clic droit =
        défi. Découpage :
        - [x] 23a : entité « Duelliste » (modèle humanoïde, apparition naturelle réglable dans server.json, nom et
              tenue au hasard parmi des personnages ORIGINAUX inspirés des archétypes de duellistes — pas de copie de
              personnages existants), clic droit → duel contre le bot.
              Apparition (demandé le 2026-11-25) : chaque village de PNJ a TOUJOURS quelques duellistes (2 à 4, pas
              plus), et des duellistes apparaissent aussi au hasard un peu partout, dans TOUTES les dimensions (Overworld,
              Nether, End, dimensions de mods), en quantité raisonnable (plafond par zone, réglable dans server.json).
        - [x] 23b : niveaux de difficulté de l'IA (Débutant, Confirmé, Expert, Maître : choix des cibles, des
              attaques, de l'ordre des effets, gestion des Pièges) — tests : l'Expert bat le Débutant la plupart du temps.
        - [x] 23c : decks de qualité variable (aléatoire faible → deck construit à thème), difficulté inconnue avant le
              duel et révélée au début ; récompenses selon la difficulté (Points de duel, parfois un booster), anti-farm
              commun avec l'économie.
        - [x] 23d : duellistes dans un VRAI village, vérifiés en jeu (test client : village placé par commande, 2 à 4
              duellistes y apparaissent et y restent, pas plus de 4 même après plusieurs passages) ; niveau du bot
              affiché sur l'écran de duel (pas seulement dans le chat).
        - [x] 23e : **boutique — achat groupé** (demandé le 2026-11-26) : boutons x1, x5, x10 et x Max (autant que le
              solde le permet, 50 au plus) ; boutons grisés si l'argent manque ; tout le lot revérifié par le serveur
              (tout ou rien) ; ouverture groupée lisible (cartes identiques regroupées « ×N », les plus rares d'abord) ;
              booster scellé en main : clic droit = en ouvrir 1, Maj + clic droit = ouvrir toute la pile ; tests + captures.
24. [ ] **Toutes les extensions, dans l'ordre de sortie** (une sous-case par extension : données via `tools/`,
        déblocage par date, scripts par lots avec tests, test « toutes les cartes à effet ont un script ») :
        - [x] 24a : Spell Ruler (MRL) — fait à l'étape 22h4
        - [x] 24b : Pharaoh's Servant (PSV)
        - [x] 24b-bis : **Corrections prioritaires du duel** (demandé le 2026-12-01, juste après PSV et avant LON ;
              en cours dans la session locale) : (1) cibles dans un Cimetière / parmi les bannies (Monster Reborn,
              Magician of Faith…) : on clique la pile (la sienne ou celle de l'adversaire, quand elle contient une cible)
              et un panneau permet de choisir n'importe quelle carte valide, jamais de blocage ; (2) cartes du Cimetière
              toujours face recto ; (3) attaques directes utilisables en jeu ; (4) audit des termes : détruire ≠ envoyer
              au Cimetière ≠ Sacrifier ≠ défausser ≠ bannir, « ne peut pas être ciblé » n'arrête pas un effet qui ne
              cible pas, etc. ; tests + captures.
        - [x] 24c : Labyrinth of Nightmare (LON)
        - [x] 24c-bis : **7 cartes LON signalées** (demandé le 2026-12-01, branche `claude/tests-cartes-lon-et-extensions`) :
              Spirit Elimination, The Emperor's Holiday, Fairy Guardian, Jam Defender, Blind Destruction, Ekibyo
              Drakmord, Bait Doll — vérifiées au moteur, à travers le réseau et par des joueurs aléatoires ; 3 corrigées
              (voir docs/CARD_FIDELITY.md, fin du fichier).
        **Consigne du 2026-12-02** : une tâche planifiée avance d'UNE case par exécution (toutes les heures), sur `main`
        une fois tout vérifié. Une extension à la fois, découpée en petites cases ; la DERNIÈRE case de chaque extension
        est son bilan (ce qui est fait, ce qui marche, les écarts), à résumer au propriétaire. Beaucoup de tests à
        chaque case (voir « Tests » ci-dessous) : un test par interaction, et les cartes jouées avec `RealDuel`.
        - 24d : Legacy of Darkness (LOD) — 101 cartes, 86 à scripter (liste : `docs/worklists/lod.md`), découpée :
            - [x] 24d-1 : données importées (workflow « Import d'extension », branche `import/lod-2`) ; serveur : 688 cartes
            - [x] 24d-2 : lot A — les 24 Magies (23 faites ; Spiritual Energy Settle Machine reportée aux Spirits, 24d-4/5) (Continues, Équipement, Terrain, Normales, Jeu-Rapide) : `LodScripts`
                  (enregistré comme les autres extensions) + tests JUnit (un par interaction) + scénarios `RealDuel`
            - [x] 24d-3 : lot B — les 21 Pièges (18 faits : `LodBatchBTest`, 35 scénarios ; Spirit's Invitation reportée aux
                  Spirits, 24d-4/5 ; Royal Oppression et Last Turn → 24d-3b) + tests + scénarios `RealDuel`
            - [x] 24d-3b : Royal Oppression (catégorie « effet qui Invoque Spécialement » sur les effets existants,
                  vérifiée par un invariant du fuzz ; activable par les deux joueurs) et Last Turn (combat immédiat hors
                  Battle Phase sans dommages, victoire / match nul à l'End Phase) + tests
            - [x] 24d-4 : lot C — les 3 monstres FLIP et les 19 premiers monstres à effet de la liste + tests ; règle des
                  monstres Spirit (retour en main à l'End Phase, pas d'Invocation Spéciale) et Spiritual Energy Settle
                  Machine (Magie reportée du lot A)
            - [x] 24d-5 : lot D — les 19 derniers monstres à effet + tests
            - [x] 24d-6 : bilan LOD — `LodScriptCoverageTest` (toutes les cartes à effet ont un script), « lod » ajouté à
                  `RealDuel.SETS` et au test des 50 duels de bots, `FocusFuzzTest` vert, audit de fidélité carte par
                  carte (texte ↔ script) dans docs/CARD_FIDELITY.md, pré-version, résumé au propriétaire
        - 24d-bis : **Duels en 2 contre 2** (demandé le 2026-12-02 : après LOD, AVANT de reprendre les extensions).
              Table de duel : clic droit → écran qui propose 1v1 ou 2v2 ; en 2v2, chacun choisit son équipe, bouton
              « Prêt », le duel part quand les 4 sont prêts. Duel Disk : il propose désormais la liste des joueurs qui
              ont un Duel Disk dans un périmètre autour de celui qui lance le duel (rayon réglable dans server.json) ;
              en 1v1 rien d'autre ne change ; en 2v2, même système d'équipes et de « Prêt » que la table. Découpage :
            - [x] 24d-bis-1 : règles du 2v2 = Tag Duel officiel (PV, terrain, Cimetière, ordre des tours, main du
                  partenaire, cartes qui ciblent « l'adversaire »…) vérifiées sur des sources fiables et écrites dans
                  docs/TAG_DUEL.md avec la conception (moteur, protocole, session, salon d'attente, Disk, Table) ;
                  découper ensuite les cases suivantes si besoin
            - [x] 24d-bis-2 : moteur — duel à 4 joueurs en 2 équipes selon docs/TAG_DUEL.md, 1v1 inchangé ; tests JUnit
                  (ordre des tours, PV, information cachée par joueur, fin du duel) + parties `RealDuel` en 2v2
            - [x] 24d-bis-3 : serveur — `DuelSession` à 4 sièges, vues filtrées par joueur (`viewFor`), salon d'attente
                  (équipes, « Prêt », annulation, déconnexion) ; tests JUnit (le protocole du salon va avec l'écran, 24d-bis-4)
            - [x] 24d-bis-4 : Table de duel — protocole du salon (`DuelLobby`), écran de choix 1v1 / 2v2, choix d'équipe,
                  bouton « Prêt », lancement d'une `DuelSession` 2v2 par le mod ; test du vrai client avec captures
            - [x] 24d-bis-5 : Duel Disk — liste des joueurs équipés d'un Duel Disk dans le périmètre, 1v1 et 2v2 ; test
                  du vrai client avec captures
            - [x] 24d-bis-6 : écran de duel en 2v2 (partenaire, deux adversaires, à qui est le tour) ; captures ;
                  pré-version ; bilan au propriétaire
        - [x] 24d-ter : demandes du propriétaire avant les extensions (2026-12-02, session interactive) :
              cartes pixellisées « style Minecraft » (réglage client, activé par défaut) ; boosters verrouillés visibles
              dans la boutique, grisés avec un cadenas ; `/ygo admin cards <joueurs> [extension]` et
              `/ygo admin points <joueurs> <montant>` (opérateurs, auto-complétion) ; toutes les recettes dans le livre de
              recettes dès l'arrivée ; villageois « Marchand de boosters » (bloc de métier : Table d'échange, clic droit
              = boutique, mortel). (Feu vert pour 24e donné le 2026-12-02 à 14 h 13.)
        - [x] 24d-quater : 2e série de demandes du propriétaire (2026-12-02 après-midi, session interactive) :
              fin de duel animée (titre plus gros et coloré, sons) ; ouverture de booster animée, sons selon la rareté
              (Super / Ultra / Secret Rare seulement), effet visuel des très rares ; réglage « Sons et animations » ;
              Booster aléatoire en boutique à moitié prix (seulement l'extension débloquée, suit la date du serveur) ;
              tous les boosters dans l'onglet créatif ; boutique seulement via PNJ ou Boutique portable (émeraude
              + 8 boosters) ; banlist rétroactive (joueur prévenu, duel refusé) ; partage de decks (code / .ydk,
              cartes possédées vérifiées) ; fond du duel transparent (réglage) ; touche « retour à la réalité »
              (bandeau + mini-terrain, le duel continue) ; aucun défi pendant un duel.
              (Feu vert pour 24e donné par le propriétaire le 2026-12-02 à 14 h 13.)
        - [x] 24e : Pharaonic Guardian (PGD) — 105 cartes, 101 à scripter (liste : `docs/worklists/pgd.md`), découpée.
              Feu vert du propriétaire donné le 2026-12-02 (14 h 13) ; à la fin : bilan + liste de cartes interdites /
              limitées conseillée (`docs/banlists/`), puis on enchaîne sur 24f sans pause (demande du propriétaire, 14 h 50).
            - [x] 24e-1 : données importées (workflow « Import d'extension », branche `import/pgd-3`) ; serveur : 796 cartes
            - [x] 24e-2 : lot A — les 23 Magies (dont Necrovalley : règle « Cimetière intouchable ») + tests (`PgdBatchATest`, 27)
            - [x] 24e-ui-1 : (demande du propriétaire, 2026-12-02 18 h, À FAIRE AVANT la suite de PGD) icônes de la
                  liste de cartes interdites / limitées comme dans le vrai jeu : petit logo en haut à droite de la
                  carte (rond rouge barré = interdite, « 1 » = limitée, « 2 » = semi-limitée) partout où l'on voit des
                  cartes du joueur — Classeur (collection) et constructeur de deck, avec la liste du serveur (à envoyer
                  au client avec la collection / l'état du deck si elle n'y est pas déjà) ; test client + capture.
            - [x] 24e-ui-2 : écran du Duel Disk (« players in range » : 1 vs 1 / 2 vs 2, liste des joueurs, Challenge /
                  Cancel) : le texte « Choose 1 opponent (within 15 blocks) » chevauche le bouton du joueur et les
                  éléments débordent → refaire la mise en page proprement (rien ne se chevauche à toutes les tailles
                  d'interface, liste des joueurs défilable) et l'embellir : style mi-Minecraft, mi-Yu-Gi-Oh (cadre
                  façon Duel Disk, couleurs or / violet). Revoir de même l'écran du salon de la Table (LobbyScreen) et
                  l'écran de proposition de défi. Test client + captures à plusieurs tailles d'interface.
            - [x] 24e-ui-3 : boutique — la liste des paquets doit défiler (molette + barre de défilement) : selon la
                  taille de l'interface, des paquets sont inaccessibles ou débordent. Test client à petite taille
                  d'interface (capture, vérifier que le dernier paquet est atteignable).
            - [x] 24e-ui-4 : constructeur de deck (panneau de droite) : la liste des cartes du deck est TRIÉE par type
                  (Monstres ensemble, puis Magies, puis Pièges ; Extra Deck et Side à part), avec un en-tête par
                  groupe qui donne son nombre de cartes (« Monstres : 18 », « Magies : 14 », « Pièges : 8 ») et le
                  total du deck (« Main Deck : 40 »). Test client + capture.
            - [x] 24e-ui-5 : touche R (Défier) hors duel = exactement ce que fait le clic droit dans le vide avec le Duel
                  Disk (liste des joueurs à portée, 1 vs 1 / 2 vs 2), même si on ne vise personne ; viser un joueur garde
                  le comportement actuel si c'est ce que fait le Disk ; pendant un duel, R reste le « retour à la
                  réalité ». Test client.
            - [x] 24e-3 : lot B — les 25 Pièges + tests (`PgdBatchBTest`, 41)
            - [x] 24e-4 : lot C — les 8 monstres FLIP et 17 des 22 premiers monstres à effet + tests (redécoupé le
                  2026-12-02 : les 5 cartes qui demandent une mécanique nouvelle passent en 24e-4-bis)
            - [x] 24e-4-bis : lot C' — Maiden of the Aqua (le Terrain compte comme « Umi »), Mucus Yolk (ATK qui monte à
                  chaque Standby après des dommages), Moisture Creature (Invocation par Sacrifice de 3 monstres, interface
                  comprise), Wandering Mummy (monstres face verso mélangés), Great Dezard (victoires au combat comptées,
                  Fushioh Richie) + tests
            - [x] 24e-5 : lot D — 15 monstres à effet sans mécanique nouvelle (Don Zaloog, Des Lacooda, Dark Jeroid,
                  Newdoria, Helpoemer, Gravekeeper's Curse / Spear Soldier / Cannonholder / Assailant, Mystical Knight of
                  Jackal, Yomi Ship, Winged Sage Falcos, Charm of Shabti, Nightmare Horse, Byser Shock) + tests
                  (redécoupé le 2026-12-02 à 23 h : Fushioh Richie fait avec Great Dezard en 24e-4-bis, et les 7 cartes
                  qui demandent une mécanique nouvelle passent en 24e-5-bis)
            - [x] 24e-5-bis : lot D' — Gravekeeper's Vassal (dommages de combat traités comme des dommages d'effet),
                  Gravekeeper's Watcher (catégorie « effet qui fait défausser »), Gravekeeper's Chief (1 seul face recto,
                  Cimetière insensible à Necrovalley), A Man with Wdjat et Cobraman Sakuzy (regarder des cartes Posées),
                  Spirit Reaper (détruit après un effet qui le cible), Lava Golem (Invoqué sur le Terrain adverse en
                  Sacrifiant 2 monstres adverses) + tests
            - [x] 24e-6 : bilan PGD — `PgdScriptCoverageTest` (toutes les cartes à effet ont un script), « pgd » dans les
                  50 duels de bots, fuzz, CARD_FIDELITY, liste de cartes interdites conseillée (`docs/banlists/after-pgd.md`
                  + config serveur), pré-version
        - [x] 24f : Magician's Force (MFC) — 108 cartes, 94 à scripter (liste : `docs/worklists/mfc.md`), découpée :
            - [x] 24f-1 : données importées (workflow « Import d'extension », branche `import/mfc-4`, fusion en avance
                  rapide) ; booster dans `SealedBoosters.BUNDLED` ; MFC reste verrouillée (`SetCompleteness`)
            - [x] 24f-2 : lot A — les 27 Magies (Continues, Équipement, Normales, Jeu-Rapide, Rituelle White Dragon Ritual
                  avec Paladin of White Dragon) + tests ; celles qui dépendent des Unions ou des compteurs de Magie passent
                  avec leur mécanique (24f-4 / 24f-5) ; redécoupé le 2026-12-03 : les 4 Magies qui demandent une mécanique
                  nouvelle passent en 24f-2-bis
            - [x] 24f-2-bis : lot A' — Kaiser Colosseum (nombre de monstres de l'adversaire limité au vôtre), Double Spell
                  (placer une Magie du Cimetière adverse et résoudre son effet comme le sien), Diffusion Wave-Motion
                  (attaque obligatoire de chaque monstre adverse) + tests
            - [x] 24f-2-ter : My Body as a Shield — catégorie « effet qui détruirait un monstre du Terrain » (comme
                  `makesDiscard`), déclarée par toutes les cartes de LOB à MFC qui détruisent un monstre et vérifiée par un
                  invariant du fuzz ; puis la carte + tests
            - [x] 24f-3 : lot B — les 20 Pièges + tests ; redécoupé le 2026-12-09 : 13 Pièges ici (Spell Shield Type-8, Huge
                  Revolution, Thunder of Ruler, Meteorain, Pineapple Blast, Secret Barrel, Physical Double, Adhesion Trap
                  Hole, Amazoness Archers, Dramatic Rescue, Hidden Spellbook, Disarmament, The Spell Absorbing Life) ;
                  Formation Union passe en 24f-4, Pitch-Black Power Stone / Anti-Spell / Exhausting Spell / Miracle
                  Restoring en 24f-5 (My Body as a Shield : 24f-2-ter)
            - [x] 24f-3-bis : Rivalry of Warlords (1 seul Type de monstre par joueur : choix à l'activation, Invocations
                  refusées, monstres en trop envoyés au Cimetière sans chaîne) et Remove Brainwashing (contrôle rendu aux
                  propriétaires tant qu'elle est face recto, changements de contrôle impossibles) + tests
            - [x] 24f-4 : règle des monstres Union (s'équiper / se libérer, 1 Union par monstre, destruction de
                  substitution) + Y-Dragon Head, Z-Metal Tank, Kiryu, Burning Beast, Freezing Beast, Pitch-Dark Dragon,
                  Zombie Tiger, Second Goblin, Des Dendle (et Vampiric Orchis), Koitsu + tests ; interface (bouton
                  « S'équiper » / « Se libérer ») ; redécoupé le 2026-12-09 : Union Rider, Frontline Base, Formation Union,
                  Combination Attack passent en 24f-4-bis
            - [x] 24f-4-bis : Union Rider (prend une Union adverse et s'en équipe), Frontline Base, Formation Union,
                  Combination Attack (l'Union redevient un monstre, le monstre peut attaquer encore) + tests
            - [x] 24f-5 : compteurs de Magie (posés quand une Magie se résout, visibles sur la carte, retirés comme coût)
                  + Skilled White / Dark Magician, Apprentice Magician, Breaker the Magical Warrior, Royal Magical Library,
                  Magical Marionette, Magical Plant Mandragola, Armor Exe, Mega Ton Magical Cannon, Pitch-Black Power
                  Stone, Anti-Spell, Exhausting Spell, Miracle Restoring + tests
            - [x] 24f-6 : lot E — les autres monstres à effet et FLIP + tests ; redécoupé le 2026-12-09 : 19 cartes ici
                  (Dark Magician Girl, Decayed Commander, Giant Orc, D.D. Crazy Beast, Spell Canceller, Old Vindictive
                  Magician, Des Koala, Dark Cat with White Tail, Amazoness Paladin / Tiger / Blowpiper, Ultimate Obedient
                  Fiend, Tribe-Infecting Virus, Magical Merchant, Dimension Jar, Great Phantom Thief, Pixie Knight, Dark
                  Scorpion - Cliff the Trap Remover) ; les 8 qui demandent une mécanique nouvelle passent en 24f-6-bis
            - [x] 24f-6-bis : Neko Mane King (fin du tour), Chaos Command Magician (effet de monstre qui le cible
                  annulé), Cat's Ear Tribe (ATK d'origine 200), Magical Scientist (Fusion renvoyée à la fin du tour),
                  Helping Robo for Combat (pioche puis choix), Amazoness Fighter / Swords Woman (dommages de combat annulés
                  / renvoyés), Roulette Barrel (choix après un lancer de dé) + tests
            - [x] 24f-7 : bilan MFC — couverture, 50 duels de bots, fuzz, CARD_FIDELITY, liste de cartes interdites
                  conseillée (`docs/banlists/after-mfc.md` + config serveur), pré-version
        - [ ] 24g : Dark Crisis (DCR) — 106 cartes, 98 à scripter (liste : `docs/worklists/dcr.md`), découpée :
            - [x] 24g-1 : données importées (workflow « Import d'extension », branche `import/dcr-5`) ; booster dans
                  `SealedBoosters.BUNDLED` ; DCR reste verrouillée (`SetCompleteness`)
            - [x] 24g-2 : lot A — Magies + tests ; redécoupé le 2026-12-09 : 13 Magies ici (Precious Cards from Beyond,
                  Butterfly Dagger - Elma, Shooting Star Bow - Ceal, Gravity Axe - Grarl, Wicked-Breaking Flamberge - Baou,
                  Rod of Silence - Kay'est, Twin Swords of Flashing Light - Tryce, Rod of the Mind's Eye, Cestus of Dagla,
                  Fairy of the Spring, Token Thanksgiving, Spell Reproduction, Dragged Down into the Grave)
            - [x] 24g-2-bis : Magies Rituelles et leurs monstres (Shinato's Ark, Incandescent Ordeal, Contract with the
                  Dark Master, Contract with the Abyss ; Shinato, King of a Higher Plane, Legendary Flame Lord, Dark Master -
                  Zorc), Mustering of the Dark Scorpions, Archfiend's Oath + tests ; redécoupé le 2026-12-09 : les autres
                  Magies → 24g-2-ter
            - [x] 24g-2-ter : Morale Boost, Non-Spellcasting Area, Different Dimension Gate, Cost Down, Final Countdown +
                  tests ; celles qui dépendent d'un monstre de DCR (Falling Down, Pandemonium, Checkmate : Archfiends ;
                  Contract with Exodia : Exodia Necross ; A Deal with Dark Ruler : Berserk Dragon) vont avec ce monstre
            - [x] 24g-3 : lot B — Pièges + tests ; redécoupé le 2026-12-09 : 8 Pièges ici (Final Attack Orders, Sakuretsu
                  Armor, Ray of Hope, Really Eternal Rest, Altar for Tribute, Arsenal Robber, Interdimensional Matter
                  Transporter, Frozen Soul)
            - [x] 24g-3-bis : les autres Pièges — Skill Drain, Ojama Trio, Staunch Defender, Spell Vanishing, Judgment of
                  Anubis, Dark Scorpion Combination, Dice Re-Roll, Archfiend's Roar + tests ; Battle-Scarred va avec les
                  Archfiends (monstres)
            - [ ] 24g-4 : (EN COURS dans une session de chat avec le propriétaire : NE PAS PRENDRE, passer à la case suivante libre) lot C — les monstres FLIP et la 1re moitié des monstres à effet + tests ; redécoupé le 2026-12-15 :
                - [x] 24g-4a : Arsenal Summoner, Des Feral Imp, Iron Blacksmith Kotetsu, les 6 Guardians (moteur : condition
                      d'Invocation SUMMON_REQUIRES, équiper une Magie d'Équipement sans l'activer), Little-Winguard
                - [x] 24g-4b-1 : Gyaku-Gire Panda, Blindly Loyal Goblin (moteur : CONTROL_LOCKED), Despair from the Dark,
                      Fear from the Dark
                - [x] 24g-4b-2 : les 41 cartes DCR restantes + Dark Flare Knight, en 5 lots (E à H, sessions de chat, CI à vérifier
                      par l'exécution suivante) : E = Mudora, Keldo, Kelbek, Zolga, Agido, Marron, Kaiser Glider, Different
                      Dimension Dragon, Thousand Needles, Maju Garzett x2 ; F = Goblin of Greed, Sasuke Samurai #2, Tsukuyomi,
                      Reflect Bounder, D.D. Warrior Lady, Cyber Raider, Dark Scorpion x3, Mefist, Vampire Lord ; G = Contract with
                      Exodia / Exodia Necross, A Deal with Dark Ruler / Berserk Dragon, Dark Flare Knight / Mirage Knight, Lunatite,
                      Blast Held by a Tribute (branche `lot-H` fusionnée) ; H = les 7 Archfiends, Pandemonium, Watchbear,
                      Battle-Scarred, Falling Down, Checkmate. Il ne reste AUCUNE carte DCR non scriptée (voir le journal).
            - [x] 24g-5 : lot D — les autres monstres à effet + tests (déjà tous faits : 24g-4b-2 a vidé la liste)
            - [ ] REPRISE (2026-12-16) : vérifier d'abord la CI du push de 24g-4b-2 (corriger si rouge). Puis 24g-6 ci-dessous.
            - [ ] 24g-6 : bilan DCR — couverture, 50 duels de bots, fuzz, CARD_FIDELITY, liste de cartes interdites
                  conseillée (`docs/banlists/after-dcr.md` + config serveur), pré-version
        - [ ] 24h : Invasion of Chaos (IOC)
        - [ ] 24i : Ancient Sanctuary (AST)
        - [ ] 24j : Soul of the Duelist (SOD)
        Outil : `gradle :tools:worklist --args="--set PSV [--scaffold]"` liste les cartes à scripter (texte exact, par
        lots) avec les scripts existants les plus proches (`fichier:ligne`) et le lien du script de référence EDOPro
        (ProjectIgnis, qui suit les décisions officielles : à LIRE pour timing, cibles, coûts, cas limites, jamais à
        copier) ; il ne génère aucune logique de carte : un générateur automatique ferait des cartes moins fiables.
        Quand la liste est finie : ajouter ici les 10 extensions suivantes (ordre de sortie, liste YGOPRODeck) et continuer.
        Une extension trop grosse pour une itération est découpée en sous-cases (données + lots de scripts).
        Pour CHAQUE extension : audit de fidélité carte par carte (texte affiché ↔ script : timing, cibles, coûts, OPT,
        positions), un test par interaction particulière, 50 duels de bots sans erreur moteur avec les extensions
        débloquées, docs/CARD_FIDELITY.md mis à jour (objectif : aucun écart connu).
## Tests (comment tout vérifier)

- `./gradlew :engine:test :core:test` : tout (rapide, sans Minecraft).
- Duels de test avec les VRAIES données et les vrais scripts : `core/src/test/.../RealDuel.java` (activation seulement
  via ce que l'interface propose : `activatable` + cibles surlignées).
- Bout en bout comme dans le mod : `WireDuelTest` (chaque message passe par `ProtocolCodec`, chaque joueur ne décide qu'avec
  sa vue et son invite ; avec et sans « passer automatiquement »).
- Joueurs aléatoires : `FocusFuzzTest` (effet proposé ⇒ accepté, pas de blocage, pas d'information cachée visible, aucune
  carte perdue) ; plus long : `-Dygocraft.fuzz=600 -Dygocraft.fuzz.all=600`.
- Session cloud sans accès à Maven Central / Fabric : compiler `engine` + `core` avec `javac` (JDK 25 via apt) et lancer
  `junit-platform-console-standalone` (apt `junit5`), Gson pris dans une installation locale ; le module `mod` n'est
  compilé que par la CI GitHub.

## Journal

- 2026-12-02 : 7 cartes LON signalées vérifiées et 3 corrigées (24c-bis). 401 tests verts (+ 600 duels aléatoires
  ciblés et 600 duels aléatoires toutes cartes sans anomalie). 24d (LOD) pas commencée : l'import des données passe
  par l'API YGOPRODeck (inaccessible depuis la session cloud) → lancer le workflow « Import d'extension » (set LOD) ou
  importer en local.
- 2026-12-02 (5 h) : corrections fusionnées sur `main` (PR #1), données LOD importées (24d-1), 24d découpée en 6 cases ;
  tâche planifiée horaire créée (prompt du propriétaire : une case par exécution, CI verte, captures vérifiées).
  Ajout demandé : duels 2v2 (24d-bis) entre LOD et PGD. Les sessions Claude ne peuvent pas créer de tag (refusé) :
  les pré-versions doivent être publiées par le propriétaire (tag `v0.1.0-alpha.N` poussé à la main) ; v0.1.0-alpha.53
  (corrections des 7 cartes LON + données LOD, commit 80ae55b) est prête à taguer.
- 2026-12-02 (6 h) : 24d-2 commencée en session interactive (le propriétaire a demandé de ne pas attendre la tâche
  planifiée). Spiritual Energy Settle Machine dépend des monstres Spirit : à faire avec eux (24d-4/5).
- 2026-12-02 (6 h 30) : 24d-2 terminée — 23 Magies LOD + mécaniques moteur (voir CARD_FIDELITY), boutons par effet,
  protocole 27 (Niveau actuel dans CardView, dessus des Decks retournés). 450+ tests verts en local.
  Les captures du test client ne peuvent pas être téléchargées depuis les sessions Claude (hôte d'artefacts bloqué) :
  seules les assertions du test client sont vérifiées.
- 2026-12-02 (7 h) : 24d-3 — 18 Pièges LOD. Moteur : restriction flottante « ce tour-ci » (A Feint Plan,
  CANNOT_BE_ATTACK_TARGET qui bloque aussi l'attaque directe), gains de LP inversés (Simochi), monstre retourné face
  verso (modificateurs perdus, Invocation Flip permise), « détruit puis banni », cartes du dessus du Deck au Cimetière,
  dommages de combat prévus (Nutrient Z), LP payés pendant votre dernier tour, Piège Normal qui s'équipe reste sur le
  Terrain, Spirit Elimination par joueur. Options « number:N » (montant) affichées par le client. Test : toute clé
  `ygocraft.select/option` littérale du moteur est traduite. 493 tests verts. L'échec CI de 34481b0 (test client) ne
  s'est pas reproduit ; la CI recopie désormais la cause d'un échec du test client dans le journal.
- 2026-12-02 (7 h 30) : 24d-3b — Royal Oppression et Last Turn. Catégorie `specialSummons()` déclarée sur les ~30
  effets qui Invoquent Spécialement ; le fuzz vérifie qu'aucun maillon n'Invoque Spécialement sans la déclarer.
  Corrigé au passage : après une Invocation par procédure suivie du choix de la position, la fenêtre de réponse ne
  voyait plus l'Invocation (Solemn Judgment / Horn of Heaven / Royal Oppression ne pouvaient pas l'annuler). Combat
  immédiat sans dommages, effet à la prochaine End Phase, duel décidé par un effet (le tour s'arrête). 501 tests verts.
- 2026-12-02 (8 h 30) : 24d-4 — règle des monstres Spirit, Spiritual Energy Settle Machine, Spirit's Invitation, 3 FLIP et
  19 monstres à effet (`LodBatchCTest`, 35 scénarios). Moteur : moment « avant la pioche normale » (Freed ; servira à
  Maharaghi / Hino-Kagu-Tsuchi), monstres retournés face recto ce tour-ci, Sacrifiés pour quelle Invocation, effets des
  monstres détruits au combat annulés / bannis, Magies / Pièges qui ciblent une carte protégée annulés et détruits,
  passage en défense après l'attaque, Invocation Spéciale interdite / depuis le Cimetière / contre 1 Dragon, Invocation
  Normale seulement sans monstre. 539 tests verts.
- 2026-12-02 (9 h 30) : 24d-5 et 24d-6 — 19 derniers monstres LOD (`LodBatchDTest`, 19 scénarios) ; moteur : cibles
  d'attaque choisies par l'adversaire (Patrician), attaques sur chaque monstre (Asura Priest), dommages de combat
  divisés par 2, Battle Phase sautée, effets différés à la prochaine Draw Phase avant la pioche (chaîne), Invocation
  par procédure qui CHOISIT un monstre sans le Sacrifier (Gradius' Option), déclencheurs d'une carte qui vient d'être
  renvoyée dans le Deck, « une fois par Duel ». Bilan : `LodScriptCoverageTest` vert (toutes les cartes à effet LOD
  ont un script), 50 duels de bots avec les 6 extensions, fuzz LOD (600 duels) + toutes cartes (800) sans anomalie.
  563 tests verts. **LOD terminée** ; pré-version à taguer par le propriétaire. Correctif au passage : les duellistes
  errants ne comptent plus dans le nombre d'habitants d'un village (échec intermittent du test client).
  Collision : la tâche planifiée a fait 24d-5 en parallèle (668d534, 77f1d9d, test client rouge) ; fusion qui garde la
  version de la session interactive (aucun historique réécrit).
- 2026-12-02 (10 h) : 24d-bis-1 — docs/TAG_DUEL.md : règle OCG officielle retenue (Terrain, LP 8000, Cimetière par
  équipe ; un joueur actif par équipe ; ordre A → C → B → D), comparée à la règle TCG, et conception (sièges dans
  `PlayerState`, `DuelSession` à 4, salon d'attente, Table, Disk, écran).
- 2026-12-02 (10 h 30) : 24d-bis-2 — moteur 2v2 : `PlayerState` = un camp avec 1 ou 2 sièges (main, Deck, Extra Deck
  par Duelliste ; `hand()/deck()` = siège actif, aucun script modifié), `CardInstance.seat()` (retour chez le bon
  Duelliste), `DuelEngine.startTag`, rotation A → C → B → D. `TagDuelTest` (9 tests) + fuzz 2v2 (500 duels, toutes
  cartes, information cachée vérifiée). 573 tests verts. Reste pour l'écran : la vue ne donne encore que la taille de
  la main / du Deck du siège actif (24d-bis-3/6).
- 2026-12-02 (11 h) : 24d-bis-3 — `DuelSession` à 4 Duellistes (seul le joueur actif de chaque équipe agit, le
  partenaire reçoit la vue de son camp et WAIT ; abandon d'un partenaire = défaite de l'équipe) et `DuelLobby` (1v1 /
  2v2, équipes, « Prêt », tout changement annule les « Prêt »). `TagSessionAndLobbyTest` (6 tests).
- 2026-12-02 (11 h 30) : 24d-bis-4 — Table de duel : clic droit = salon (`LobbyScreen`, protocole 28 : `LobbyAction` /
  `LobbyState`), 1v1 ↔ 2v2, équipes, « Prêt », départ automatique (1v1 : `startBetween`, 2v2 : `DuelManager.startTag`,
  récompenses aux 4) ; quitter l'écran / s'éloigner / se déconnecter = quitter le salon. Maj + clic sur une table vide :
  toujours le duel contre le bot. L'ancienne `DuelTable` (2 places) est remplacée par `DuelLobby`. Test du vrai client :
  captures 00d / 00e.
- 2026-12-02 (12 h) : 24d-bis-5 — Duel Disk utilisé dans le vide : liste des joueurs à portée équipés d'un Duel Disk
  (`DiskScreen`, protocole 29 : `DiskPlayers` / `DiskInvite`). 1v1 : un joueur → le défi habituel. 2v2 : 3 invités
  (`ChallengeKind.TAG_DUEL`) → salon de l'hôte (même écran que la Table), tout le monde à portée de l'hôte ; pendant le
  duel, la règle de portée s'applique aux 4 (le plus éloigné fait perdre son équipe). Viser un joueur avec le Disk
  marche toujours comme avant. Test client : capture 00f. **Le propriétaire veut donner son feu vert avant de reprendre
  les extensions (24e…)** : ne pas commencer 24e sans ce feu vert.
- 2026-12-02 (12 h 30) : 24d-bis-6 — écran de duel en 2v2 : nom « Duelliste actif & partenaire » pour chaque équipe,
  main du partenaire à part (lecture seule) et taille de celle du partenaire adverse, jamais mêlée à la main active
  (vue : `activeSeats`, `partnerHandSizes`, `CardView.PARTNER_HAND` ; `DuelOpened.memberNames` ; protocole 30).
  Test du vrai client : une vraie `DuelSession` 2v2 affichée (captures 17 / 17b). **24d-bis terminée.**
- 2026-12-02 (11 h) : 24d-ter — demandes du propriétaire avant les extensions. Cartes pixellisées (`PixelArt` dans
  core : réduction par moyenne de blocs, 64 px de large pour les scans, 96 px pour l'illustration, 24 niveaux par canal ;
  réglage `pixel_art`, activé par défaut, appliqué hors du thread de rendu, bascule sans retéléchargement). Boutique :
  `ShopItem.locked` (protocole 31), booster d'une extension pas encore sortie montré grisé avec un cadenas dessiné, sans
  boutons ; le serveur refuse l'achat (`E_LOCKED`). `/ygo admin cards` complète chaque carte (tout le catalogue ou une
  extension, débloquée ou non) à 3 exemplaires, `/ygo admin points` crédite la monnaie (solde plafonné) ; réservés aux
  opérateurs. Advancement `recipes/all_ygocraft_recipes` (déclencheur `tick`) : recettes dans le livre dès l'arrivée.
  Métier de villageois `ygocraft:booster_merchant` (POI = Table d'échange, aucun troc, clic droit = boutique via
  `UseEntityCallback`, texture robe violette et or). Tests : `AdminGrantsTest`, `ShopTest`, `ClientSettingsTest` ;
  test du vrai client : captures 00b2 / 00b3 (pixellisé / net), 20a (cadenas), 42 / 43 (villageois), commandes admin.
- 2026-12-02 (après-midi) : 24d-quater. Boutique : `ShopAccess` (PNJ à 8 blocs ou Boutique portable dans
  l'inventaire, revérifié à chaque requête ; plus de bouton dans le Classeur ni de `/ygo shop`), Booster aléatoire
  en tête de la boutique à moitié prix (`ShopListing.randomBooster`, recalculé à chaque fois, tirage refiltré),
  `SealedBoosters.BUNDLED` (onglet créatif, test qui compare aux fichiers de boosters). `BanlistNotice` (connexion,
  `/ygo reloadconfig`) + `DuelReadiness.banlistProblems`. `DeckCode` (`YGOC1:` ou .ydk), `DeckEditor.importDeck`
  (tout ou rien, cartes manquantes listées), `DeckOp.IMPORT`, `/ygo deck share|accept|import`, boutons Exporter /
  Importer du Classeur. Client : `ClientFx` (sons d'interface, rayons, étincelles, confettis), fin de duel animée,
  intro du paquet + `RevealTier`, réglages `effects` et `transparent_duel`, `DuelAwayHud` (élément HUD Fabric).
  Défis et échanges refusés par le serveur si l'un des deux est en duel (messages distincts). Tests :
  `RandomBoosterShopTest`, `DeckShareTest`, `DeckEditorTest`, `ClientSettingsTest` ; test du vrai client : accès à la
  boutique, Booster aléatoire, partage de decks, captures 04b (fond transparent) et 04c (retour à la réalité).
- 2026-12-02 (15 h 30) : 24e-2 — PGD lot A, les 23 Magies (`PgdScripts`). Moteur : règle NECROVALLEY (pas de ciblage,
  de déplacement ni de bannissement d'une carte du Cimetière par un effet), limite de main par joueur
  (Hieroglyph Lithograph), échange de LP (Reversal Quiz), restrictions flottantes jusqu'à un tour donné (Timidity),
  `canBeNormalSummonedOrSet` (Reasoning). Extension incomplète verrouillée (`SetCompleteness`) : PGD reste fermée tant
  que toutes ses cartes ne sont pas scriptées. Écart connu : Question ne cache pas le Cimetière pendant la réponse.
- 2026-12-02 (19 h) : 24e-ui-1 — icônes de la liste de cartes interdites / limitées, comme dans le vrai jeu : rond
  rouge barré (interdite), rond rouge « 1 » (limitée), rond orange « 2 » (semi-limitée), en haut à droite des cartes
  du Classeur, sur les lignes du deck (ligne en rouge s'il y a trop d'exemplaires) et dans l'écran d'échange ; statut
  écrit dans le détail de la carte. Protocole 32 : `BanlistState` (liste réellement appliquée, vide si
  `enforce_in_duels` est faux), envoyé à la connexion, au `/ygo reloadconfig` et à l'ouverture du Classeur.
  `ServerConfigLoader.set` (config en mémoire, API / tests). Tests : `BanlistIconsTest` ; test du vrai client
  (icônes 0 / 1 / 2 sur la grille et dans le deck, refus FORBIDDEN du serveur, captures 00b4 / 00h1).
- 2026-12-02 (20 h) : 24e-ui-2 à 24e-ui-5, à la demande du propriétaire (présent) : enchaînées dans la même session,
  du plus court au plus long. Touche R hors duel sans viser personne = Duel Disk utilisé dans le vide
  (`DiskPlayersRequest`, protocole 33, Disk revérifié par le serveur). Boutique : liste des paquets défilante (molette
  + barre glissable, seuls les boutons à l'écran sont cliquables). Constructeur de deck : liste triée par type
  (`DeckListGroups` dans core : Monstres par Niveau puis nom, Magies, Pièges ; « Monstres : n » sous « Main Deck : n »),
  les problèmes laissent toujours 6 lignes à la liste. Écrans Duel Disk / salon / proposition / choix de défi refaits
  avec un cadre commun `DiskFrame` (violet et or, losanges aux coins), mise en page en flux, liste des joueurs
  défilante ; test du vrai client à 640×360, 854×480, 1280×720 et 1920×1080 sans chevauchement (captures 00f2-00f5,
  20b, 36a, 00h0). Tests : `DeckListGroupsTest`, codec.
- 2026-12-02 (21 h) : 24e-3 — PGD lot B, les 25 Pièges (`PgdScripts.registerBatchB`). Moteur : catégories d'effet
  déclarées par les scripts (`inflictsDamage`, `recoversLp`, `destroysTargets`) — toutes les cartes concernées de LOB à
  PSV déclarées, nouvel invariant du fuzz « dommages non déclarés » ; dommages d'un maillon renvoyés (Barrel Behind the
  Door) ou annulés (Trap of Board Eraser) ; comptes de tours avançables (Pyro Clock of Destiny : Swords, Lightforce
  Sword, Steel Scorpion) ; plusieurs Draw Phases sautées (Reckless Greed) ; Invocations Normales comptées et interdites
  (Narrow Pass) ; aucune Invocation / Pose au prochain tour adverse (Non Aggression Area) ; Type changé jusqu'à la fin
  du tour (D. Tribe) ; immunité à Necrovalley (Rite of Spirit) ; carte remise face recto dans le Deck (Pharaoh's
  Treasure). Tests : `PgdBatchBTest` (41) ; 590 tests moteur/core passés en local avec un petit lanceur JUnit (pas de
  Maven Central dans la session). CI : le test du vrai client échouait (SIGPIPE de « grep | head -80 » avec pipefail,
  sortie devenue trop longue) alors que ses tests passaient — corrigé (`awk 'NR <= 150'`). 24e-4 redécoupée (24e-4-bis).
- 2026-12-02 (21 h 30) : 24e-4 — PGD lot C, 8 FLIP et 17 monstres à effet (`PgdScripts.registerBatchC`, commit 93b5a5c,
  CI verte). Moteur : Main Phase 1 sautée (Timeater), effet « détruit au combat » posé sur une autre carte sans chaîne
  (Cobra Jar), cible d'attaque face verso retenue (8-Claws Scorpion, Giant Axe Mummy), un dé par joueur (Dice Jar).
  Tests : `PgdBatchCTest` (28). Case cochée par l'exécution suivante (23 h) qui a vérifié la CI.
- 2026-12-02 (23 h) : 24e-4-bis — PGD lot C' (commit f8f78b4, CI verte) : Maiden of the Aqua (Terrain traité comme
  « Umi », `EffectContext.umiOnField` pour toutes les cartes « Umi »), Mucus Yolk et Great Dezard (observateurs
  d'événements sans chaîne : `EffectDefinition.listener`), Moisture Creature (3 Sacrifices, l'écran propose 2 ou 3),
  Wandering Mummy (monstres face verso mélangés, nouveaux identifiants), Fushioh Richie (« Must be Special Summoned by »).
  Tests : `PgdBatchCBisTest` (15), test du vrai client. Les scripts de référence EDOPro n'ont pas pu être lus par cette
  exécution (accès à github.com pour la lecture web non approuvé dans une tâche planifiée) : choix faits d'après le
  texte et les règles connues. 24e-5 redécoupée (24e-5-bis, 24e-6).
- 2026-12-02 (23 h 30) : 24e-5 — PGD lot D (commit b213d68, CI verte) : 15 monstres à effet (`PgdScripts.registerBatchD`).
  Moteur : `battleDestructionPosition` (monstre au Cimetière à cause d'une destruction au combat, avec sa position pendant
  ce combat : Helpoemer à chaque Battle Phase adverse, Winged Sage Falcos). Tests : `PgdBatchDTest` (16).
- 2026-12-02 (23 h 30) : 24e-5-bis — PGD lot D' (commit ba95a20, CI verte) : Gravekeeper's Vassal (dommages de combat
  traités comme des dommages d'effet), Gravekeeper's Watcher (catégorie `makesDiscard`, déclarée par les 21 cartes de LOB
  à PGD qui font défausser, nouvel invariant du fuzz), Gravekeeper's Chief (un seul face recto, Cimetière insensible à
  Necrovalley), A Man with Wdjat et Cobraman Sakuzy (cartes Posées regardées par leur seul joueur), Spirit Reaper
  (détruit après un effet qui le ciblait), Lava Golem (procédure vers le Terrain adverse ; l'écran propose les monstres
  adverses). Tests : `PgdBatchDBisTest` (13), test du vrai client.
- 2026-12-02 (23 h 45) : 24e-6 — bilan PGD (commit a2d4c26, CI verte). **PGD terminée** : les 101 cartes à effet ont un
  script (`PgdScriptCoverageTest`), PGD se débloque donc à sa date ; 50 duels de bots avec les 7 extensions ; fuzz PGD
  (nouveau) et toutes cartes : 600 + 600 duels sans anomalie en local (le fuzz « toutes cartes » faisait trop peu
  d'essais pour Book of Life : corrigé). 140 scénarios `RealDuel` pour PGD (`PgdBatchATest` à `PgdBatchDBisTest`).
  Liste conseillée `docs/banlists/after-pgd.md`, reprise dans la config par défaut et l'exemple : Mirage of Nightmare
  interdite (pioche gratuite avec Emergency Provisions) ; Ring of Destruction, Reckless Greed, Metamorphosis, Spirit
  Reaper, Trap Dustshoot, Lava Golem limitées ; Book of Moon, Reasoning, Don Zaloog, Gravekeeper's Spy, Different
  Dimension Capsule, Dice Jar semi-limitées. Prochaine étape : 24f (MFC), à découper (import des données d'abord).
- 2026-12-03 (0 h 15) : 24f-1 — données MFC importées (workflow « Import d'extension », branche `import/mfc-4` fusionnée
  en avance rapide : 108 cartes, 94 à scripter), booster dans `SealedBoosters.BUNDLED` (commit b48161d, CI verte) ; 24f
  découpée en 7 cases (Magies, Pièges, Unions, compteurs de Magie, autres monstres, bilan). MFC reste verrouillée en jeu
  (`SetCompleteness`). Pré-version : la session ne peut pas pousser de tag (refusé) ; v0.1.0-alpha.53 (PGD terminée,
  commit 061705d) est à taguer par le propriétaire.
- 2026-12-03 (1 h 10) : 24f-2 — MFC lot A (commit 44d3e7f, CI verte) : 19 Magies + White Dragon Ritual et Paladin of
  White Dragon (`MfcScripts`, enregistré dans le mod). Moteur : Niveau −2 (Demotion), monstres non ciblables par
  l'adversaire du contrôleur de la carte, Terrain / Cimetières / bannis compris (Metalsilver Armor), attaquant plus
  faible détruit à la fin du Damage Step (Continuous Destruction Punch), annulation de l'EFFET d'un maillon sans annuler
  l'activation (Jar Robber), dessus du Deck remis en ordre sans changer de zone (Spellbook Organization) ; Poison of the
  Old Man : un bouton par effet (choix à l'activation). Tests : `MfcBatchATest` (23) ; 771 tests verts en local (JDK 25
  et JUnit installés par apt). Cette exécution a pu lire les scripts de référence EDOPro (raw.githubusercontent.com).
  24f-2 redécoupée : Kaiser Colosseum, Double Spell, Diffusion Wave-Motion → 24f-2-bis ; My Body as a Shield → 24f-2-ter
  (catégorie à déclarer sur toutes les cartes qui détruisent un monstre).
- 2026-12-08 (22 h) : 24f-2-bis — MFC lot A' (commit 030c493, CI verte) : Kaiser Colosseum, Double Spell, Diffusion
  Wave-Motion. Moteur : nombre de monstres de l'adversaire limité (`PlayerState.roomForMonster`, Sacrifices comptés,
  Invocations Spéciales, Extra Deck, Jetons ; contrôle pris et Lava Golem non limités, référence EDOPro), attaque
  obligatoire (« Phase suivante » demande la cible), Magie du Cimetière adverse résolue comme la sienne juste après le
  maillon, sans nouvelle chaîne (`EffectContext.useAsOwnSpell`). Tests : `MfcBatchABisTest` (13) ; 788 tests verts en
  local (JDK 25 et JUnit installés par apt) ; le fuzz attribue les catégories d'une Magie copiée à la carte copiée.
  Le dépôt de skills du propriétaire (Claude-skills) n'était pas accessible à cette exécution.
- 2026-12-08 (22 h 25) : 24f-2-ter — My Body as a Shield (commit 3bf302e, CI verte, vérifiée le 2026-12-09) : catégorie
  « effet qui détruirait un monstre du Terrain » (`threatensMonsters`) déclarée par 68 effets de LOB à MFC et vérifiée
  par le fuzz ; `MfcBatchATerTest` (6).
- 2026-12-09 (1 h) : 24f-3 — MFC lot B, 13 Pièges (CI à vérifier par l'exécution suivante) : Spell Shield Type-8 (un
  bouton par effet), Huge Revolution, Thunder of Ruler (moteur : tour sans Battle Phase, `noBattlePhaseThisTurn`),
  Meteorain, Pineapple Blast, Secret Barrel, Physical Double (Jeton aux valeurs actuelles de la cible), Adhesion Trap
  Hole, Amazoness Archers, Dramatic Rescue, Hidden Spellbook, Disarmament, The Spell Absorbing Life. Tests :
  `MfcBatchBTest` (23), `MfcEngineRulesTest` (1) ; 818 tests verts en local (JDK 25 et JUnit installés par apt, script `ygotest.sh` recréé).
  Rivalry of Warlords et Remove Brainwashing → 24f-3-bis. Ni le dépôt de skills (Claude-skills) ni les scripts de
  référence EDOPro n'étaient accessibles à cette exécution : choix notés dans CARD_FIDELITY.
- 2026-12-09 (2 h 30) : 24f-3 cochée (commit 7d9e8de, CI verte). 24f-3-bis — Rivalry of Warlords et Remove Brainwashing
  (CI à vérifier par l'exécution suivante). Moteur : un seul Type de monstre face recto par joueur (`ONE_TYPE_PER_PLAYER` :
  Invocations face recto d'un autre Type refusées, monstres en trop envoyés au Cimetière sans chaîne, Type gardé choisi
  par le joueur s'il en a plusieurs), contrôle rendu aux propriétaires (`CONTROL_TO_OWNERS`, `controlCanChange` : les
  10 cartes qui changent le contrôle ne s'activent plus ; le contrôle repart ensuite si son effet s'applique encore).
  Tests : `MfcBatchBBisTest` (9), `MfcEngineRulesTest` (+2) ; 829 tests verts en local (JDK 25, JUnit et Gson installés
  par apt, `ygotest.sh` recréé). Ni le dépôt de skills (Claude-skills) ni les scripts EDOPro n'étaient accessibles.
- 2026-12-09 (3 h 15) : 24f-3-bis cochée (commit 7b4efb0, CI verte). 24f-4 — règle des monstres Union et 11 cartes
  (CI à vérifier par l'exécution suivante). Moteur : `unionEquip` / `unionUnequip` / `isUnionEquipped` /
  `canUnionEquipTo` (Union devenue Carte d'Équipement « par son effet », 1 Union par monstre pour les anciens textes),
  destruction à la place du monstre équipé (`DESTROYED_INSTEAD_IN_BATTLE`, `DESTROYED_INSTEAD`, au combat et par
  effet), « once per turn » partagé entre deux effets (`usedThisTurn`). Aide `MfcScripts.union(…)` ; cartes :
  Y-Dragon Head, Z-Metal Tank, Kiryu, Burning Beast, Freezing Beast, Pitch-Dark Dragon, Zombie Tiger, Second Goblin,
  Des Dendle (Jeton Plante Maléfique, connu du client), Koitsu, Vampiric Orchis ; boutons « S'équiper » / « Se
  libérer ». Tests : `MfcUnionTest` (12), fuzz `randomPlayersWithUnionMonstersNeverBreakTheEngine` (100 duels) ; 842
  tests verts en local (JDK 25, JUnit et Gson installés par apt, `ygotest.sh` recréé). 24f-4 redécoupée : Union Rider,
  Frontline Base, Formation Union, Combination Attack → 24f-4-bis. Ni le dépôt de skills (Claude-skills) ni les scripts
  EDOPro n'étaient accessibles.
- 2026-12-09 (6 h 30) : 24f-4 cochée (commit afd5ba5, CI verte). 24f-4-bis — Union Rider, Frontline Base, Formation
  Union, Combination Attack (CI à vérifier par l'exécution suivante). Moteur : `EffectContext.allowAttackAgain`
  (Combination Attack : autant d'attaques en plus que d'attaques déjà faites, sans cumul avec « attaquer deux fois »),
  `canEquipTo` reconnaît le monstre « approprié » d'une Union (filtre de son effet d'Union). Union Rider : Union adverse
  face recto prise et équipée sans être « équipée par son effet » (ni bonus ni « se libérer »). Formation Union : les deux
  monstres ciblés, Union équipée « par son effet » sans utiliser son « once per turn » ; Burning / Freezing Beast : le
  joueur choisit laquelle s'équipe. Tests : `MfcUnionBisTest` (9), fuzz Union élargi aux 4 cartes ; 851 tests verts en local. Scripts EDOPro relus
  (via la page web) ; dépôt de skills cloné, « ponytail » chargé. Exécution lancée à la main par le propriétaire malgré
  une autre session active (Orichalque).
- 2026-12-09 (7 h 15) : 24f-5 — compteurs de Magie et 13 cartes (CI à vérifier par l'exécution suivante ; demande
  du propriétaire : « continue et fais tout »). Compteur montré aux deux joueurs (`shown_spell`), perdu quand la carte
  change de zone ou passe face verso ; maximum par carte (`MfcScripts.SPELL_COUNTER_CAP`) ; chargement sans chaîne à la
  résolution d'une carte Magie activée (pas d'une Magie annulée, pas de l'effet d'une Magie déjà face recto :
  `EffectContext.isSpellCardActivation`) ; coût « retirez N compteurs de votre côté » avec choix des cartes à vider
  d'abord. Cartes : Skilled White / Dark Magician, Apprentice Magician, Breaker the Magical Warrior, Royal Magical
  Library, Magical Marionette, Magical Plant Mandragola, Armor Exe, Mega Ton Magical Cannon, Pitch-Black Power Stone,
  Anti-Spell, Exhausting Spell, Miracle Restoring. Tests : `MfcSpellCounterTest` (14), fuzz
  `randomPlayersWithSpellCountersNeverBreakTheEngine` (100 duels).
- 2026-12-09 (8 h 10) : 24f-4-bis cochée (commit af8f044, CI verte). 24f-6 — lot E, 19 monstres (CI à vérifier).
  Moteur : `NO_SPELLS` (Spell Canceller : Magies non activables, effets face recto annulés),
  `canBanishFromGraveyard(joueur)` (Dimension Jar : chaque joueur bannit). Cliff the Trap Remover : deux déclencheurs
  dont le premier activé empêche l'autre (cible choisie à l'activation). Tests : `MfcBatchETest` (17).
- 2026-12-09 (8 h 45) : 24f-6-bis — les 8 derniers monstres de MFC (CI à vérifier). Moteur : `EffectContext.andThen`
  (« A, then B » : la suite est résolue juste après, avec ses propres choix — Helping Robo for Combat pioche puis remet
  une carte, Roulette Barrel lance deux dés puis fait choisir), `endPhaseNow` (Neko Mane King : End Phase dès la fin de
  la chaîne), règles `NO_BATTLE_DAMAGE_IN_ITS_BATTLES` / `REFLECT_BATTLE_DAMAGE` (Amazoness Fighter / Swords Woman, aussi
  dans les dommages prévus), `NEGATE_TARGETING_MONSTER_EFFECTS` (Chaos Command Magician), `BATTLER_ORIGINAL_ATK_200`
  (Cat's Ear Tribe). Magical Scientist : Fusion de Niveau 6 ou moins de l'Extra Deck, sans attaque directe, renvoyée à
  la fin du tour. Tests : `MfcBatchEBisTest` (7), fuzz `randomPlayersWithMfcBatchEMonstersNeverBreakTheEngine` (100 duels).
  Toutes les cartes à effet de MFC ont maintenant un script : MFC n'est plus verrouillée par `SetCompleteness`.
- 2026-12-09 (9 h) : 24f-7 — bilan MFC (CI à vérifier) : `MfcScriptCoverageTest`, 50 duels de bots avec les 8
  extensions, liste conseillée `docs/banlists/after-mfc.md` (Magical Scientist interdite ; Breaker the Magical Warrior
  et Tribe-Infecting Virus limitées) reprise dans `server.default.json` et `server.example.json` (`ServerConfigTest`).
  Le tag de pré-version sera poussé quand la CI de ce commit sera verte.
- 2026-12-09 (9 h 55) : 24f-5, 24f-6, 24f-6-bis, 24f-7 cochées : MFC terminée (commit d8d39c4 ; son run n'a échoué que
  sur le test client « Images de secours » d'une autre session, corrigé par 445d7e1 dont la CI, qui contient d8d39c4, est
  verte). Tag de pré-version v0.1.0-alpha.53 NON poussé : l'envoi de tags est refusé depuis cette session (à pousser par
  le propriétaire sur e3e0d1e ou plus récent). Liste conseillée : `docs/banlists/after-mfc.md`. Prochaine étape : 24g (DCR) ;
  ses données ont déjà été importées dans la branche `import/dcr-5` (workflow lancé par une autre session).
- 2026-12-09 (10 h 05) : 24g-1 — données DCR importées (workflow « Import d'extension », branche `import/dcr-5`,
  reprise sur main : 106 cartes, 98 à scripter), booster dans `SealedBoosters.BUNDLED` (CI à vérifier) ; 24g découpée
  en 6 cases. DCR reste verrouillée tant que ses cartes ne sont pas toutes scriptées.
- 2026-12-09 (11 h 45) : 24g-1 cochée (commit 4cd2e81, CI verte). 24g-2 — DCR lot A, 13 Magies (CI à vérifier par
  l'exécution suivante) : Precious Cards from Beyond, Butterfly Dagger - Elma (retour en main seulement si détruite
  pendant qu'elle équipe), Shooting Star Bow - Ceal, Gravity Axe - Grarl, Wicked-Breaking Flamberge - Baou, Rod of
  Silence - Kay'est, Twin Swords of Flashing Light - Tryce, Rod of the Mind's Eye, Cestus of Dagla, Fairy of the Spring,
  Token Thanksgiving, Spell Reproduction, Dragged Down into the Grave. Moteur : carte non activable
  (`CANNOT_BE_ACTIVATED`), dommages de combat infligés ramenés à 1000 (`BATTLE_DAMAGE_DEALT_IS_1000`), positions figées
  qui interdisent aussi l'Invocation Flip. Tests : `DcrBatchATest` (14), `DcrEngineRulesTest` (3). 24g-2 redécoupée :
  les 16 autres Magies → 24g-2-bis (ou avec leur monstre). JDK 25, JUnit et Gson installés par apt, `ygotest.sh` recréé.
- 2026-12-09 (14 h 41) : 24g-2 cochée (commit e56c89e : son run n'a échoué que sur la compilation client des Objets du
  Millénium d'une autre session, corrigée par f08fa17 dont la CI, qui contient e56c89e, est verte). 24g-2-bis — DCR lot A',
  9 cartes (CI à vérifier par l'exécution suivante) : Shinato's Ark, Incandescent Ordeal, Contract with the Dark Master,
  Contract with the Abyss (tout Monstre Rituel DARK, Niveaux exactement égaux : `MrlScripts.ritualSpell` généralisé),
  Shinato (dommages = ATK d'origine d'un monstre en Défense détruit au combat), Legendary Flame Lord (compteurs de Magie
  de MFC), Dark Master - Zorc (dé, choix après le lancer par `andThen`), Mustering of the Dark Scorpions, Archfiend's Oath.
  Tests : `DcrBatchABisTest` (7). Relecture : exception ajoutée pour Blue-Eyes Toon Dragon (procédure Toon, comme les
  autres Toons ; elle passait jusque-là par hasard). 24g-2-bis redécoupée : 5 Magies → 24g-2-ter. Scripts de référence
  EDOPro accessibles cette fois et relus.
- 2026-12-09 (15 h 06) : 24g-2-ter — DCR, 5 Magies (CI à vérifier par l'exécution suivante). 24g-2-bis cochée (run
  de c69e779 vert) : Morale Boost, Non-Spellcasting Area, Different Dimension Gate, Cost Down, Final Countdown.
  Moteur : événement `Equipped` (codec réseau, protocole 38), contrôleur d'un Équipement parti du Terrain, bonus de Magie
  d'Équipement ignoré par un monstre insensible aux Magies, `returnToField`, effets différés de fin de tour
  (`atEndOfTurn`). Tests : `DcrBatchATerTest` (6), `DcrEngineRulesTest` (+4).
- 2026-12-09 (15 h 21) : 24g-3 — DCR lot B, 8 Pièges (CI à vérifier par l'exécution suivante). 24g-2-ter cochée (run de
  577e8ac vert) : Final Attack Orders (règle moteur FORCED_ATTACK : Attaque imposée, Défense imposée prioritaire),
  Sakuretsu Armor, Ray of Hope, Really Eternal Rest, Altar for Tribute, Arsenal Robber, Interdimensional Matter
  Transporter, Frozen Soul. Tests : `DcrBatchBTest` (8), `DcrEngineRulesTest` (+1). 24g-3 redécoupée : 8 Pièges →
  24g-3-bis, Battle-Scarred avec les Archfiends.
- 2026-12-09 (17 h) : 24g-3 cochée (run de bfbe27d vert). Priorité 1 (écarts de CARD_FIDELITY, cartes LON signalées
  par le propriétaire d'abord) — CI à vérifier par l'exécution suivante : Spirit Elimination vaut aussi pour les effets
  qui bannissent des monstres d'un Cimetière (Soul Release, Dimension Jar ; `Filters.monsterInGraveyardOrSubstitute`) ;
  le Piège forcé par Bait Doll se résout pendant sa résolution, sans chaîne ; Cartes d'Équipement réservées à un Type
  détruites si le Type change (`LobScripts.equipOnlyTo`) ; The Emperor's Holiday, Jam Defender, Blind Destruction marqués
  « choix conforme » (EDOPro relu). Reste dans LON : Ekibyo Drakmord (tours comptés à l'activation). CI : pré-versions
  « dernier-build » / « build-precedent » (lien fixe du .jar), ménage automatique des anciens artefacts et des Releases
  v* au-delà des 2 dernières (demande du propriétaire). Tests : `FidelityGapsTest` (2), `ReportedLonCardsTest` (+2).
- 2026-12-09 (18 h) : priorité 1, suite (CI à vérifier par l'exécution suivante ; celle de 873ba69 est verte et le
  lien fixe du .jar marche) : Kotodama et Fatal Abacus agissent sans chaîne (observateur d'un lot d'événements,
  `EventListener.batch`) ; Mucus Yolk grandit par un déclencheur obligatoire de Standby Phase ; déclaration à
  l'activation, visible par les deux joueurs (`Cost.declaring`, événement `Declared`, protocole 39) pour Tribe-Infecting
  Virus, Great Phantom Thief et Archfiend's Oath ; Cobra Jar et Ominous Fortunetelling marqués « choix conforme ».
  Tests : `FidelityGapsTest` (+6).
- 2026-12-09 (18 h 20) : Ekibyo Drakmord compte les End Phases du contrôleur actuel du monstre équipé (dernier écart
  des cartes LON signalées) ; marqueur « tours restants » (☠N). Tests : `ReportedLonCardsTest` (+1), `WireDuelTest`.
- 2026-12-09 (19 h) : priorité 1, suite (CI de de9d955 verte ; celle-ci à vérifier par l'exécution suivante), références
  EDOPro relues : The Dragon's Bead annule l'EFFET du Piège (pas l'activation) ; Kryuel choisit le monstre après le
  lancer ; Don Zaloog choisit son effet à l'activation (montré à l'adversaire) ; Wave-Motion Cannon compte les Standby
  Phases même annulée (`EventListener.evenIfNegated`) ; Hino-Kagu-Tsuchi défausse sans chaîne, où que soit la carte
  (`EffectContext.beforeNextDraw`) ; Super Rejuvenation activée pendant l'End Phase fait piocher à sa fin ; Pyro Clock of
  Destiny avance Final Countdown. Wandering Mummy et Magical Scientist marqués « choix conforme ». Tests :
  `FidelityGapsTest` (+7).
- 2026-12-09 (19 h 15) : priorité 1, suite (CI de 4a86c49 verte ; celle-ci à vérifier par l'exécution suivante), références
  EDOPro relues : ATK d'origine remplaçable (`EffectContext.setOriginalAtk` / `originalAtk`, EDOPro
  `EFFECT_SET_BASE_ATTACK`) — Adhesion Trap Hole se cumule et est vue par Amazoness Spellcaster, Shield & Sword, Karate
  Man, Megamorph, Ring of Destruction ; Cat's Ear Tribe fixe 200 même après elle. Different Dimension Gate rend les
  monstres sans chaîne (`EventListener.alsoJustSentToGraveyard`) ; Cost Down perdu par un monstre passé face verso
  (`arrivedFrom` par incarnation) ; tour de victoire de Final Countdown montré (marqueur ⌛T). Shinato et Dragged Down
  into the Grave marqués « choix conforme ». Tests : `FidelityGapsTest` (+5).
- 2026-12-09 (19 h 40) : Spell Reproduction choisit sa cible après le coût, comme EDOPro (`Targeting.chosenAfterCost` :
  une Magie envoyée par le coût peut être reprise ; activation seulement s'il y a déjà une Magie au Cimetière). Tests :
  `FidelityGapsTest` (+1), `DcrBatchATest`.
- 2026-12-09 (21 h 30) : Rivalry of Warlords laisse Invoquer Spécialement face verso un autre Type (EDOPro :
  `EffectContext.canBeSpecialSummoned(c, position)`) ; Graverobber : Poser la Magie empruntée ne l'utilise pas (dommages
  à son activation, au Cimetière en End Phase si elle n'est pas jouée), pas de dommages si l'activation est annulée.
  Tests : `FidelityGapsTest` (+3).
- 2026-12-09 (21 h 30) : Remove Brainwashing sans zone libre : le propriétaire choisit les monstres rendus envoyés au
  Cimetière (EDOPro) ; deux Terrains pleins échangent leurs monstres (`DuelState.swapControl`). Tests : `MfcBatchBBisTest` (+2).
- 2026-12-09 (22 h 20) : Magical Merchant sans Magie ni Piège : tout le Deck est montré puis mélangé (EDOPro) ;
  Interdimensional Matter Transporter activé pendant l'End Phase : retour à la fin de celle-ci. Tests : `MfcBatchETest` (+1),
  `FidelityGapsTest` (+1).
- 2026-12-09 (23 h 50) : 24g-3-bis — DCR lot B-bis, 8 Pièges (session de chat ; run de 5c67233 vert, FocusFuzzTest ralenti puis corrigé). Moteur : annulation
  des effets de monstres (Skill Drain, Jinzo l'emporte), « ne peut pas être Sacrifié », surveillance de destruction (Jetons
  compris), relance de dé, déclaration `destroysSpellTraps`, attaque directe à 400. Tests : `DcrBatchBBisTest` (11).
- 2026-12-10 (0 h 15) : écarts de fidélité (CI de 74f7c2a verte ; celle-ci à vérifier par l'exécution suivante),
  EDOPro relu (`proc_union.lua`, Formation Union) : une Union dont la cible est partie va au Cimetière ; une Union au texte actuel
  (Y-Dragon Head, Z-Metal Tank) choisit sa position en se libérant ; « once per turn » retrouvé par une carte qui quitte
  le Terrain puis revient ; Formation Union envoie l'Union au Cimetière (monstre parti, face verso, plus de zone) ; cartes
  détruites ensemble (`EffectContext.destroyAll` : Huge Revolution, Mega Ton Magical Cannon, Final Destiny) : l'Union
  ne protège plus son monstre détruit en même temps. A Legendary Ocean (et Demotion, Cost Down) vue par tous les scripts :
  Rituels (`MaterialRules.ritual` aux Niveaux actuels), Gravity Bind, 4-Starred Ladybug of Doom, Insect Imitation, Skull
  Lair, Blind Destruction, Marauding Captain. Combination Attack demande toutes les positions avant d'Invoquer (2 Unions :
  erreur moteur trouvée par le fuzz). Tests : `MfcUnionTest` (+3, 1 réécrit), `MfcUnionBisTest` (+1), `FidelityGapsTest` (+2).
  Tous les autres tests passent ; `CardTextAuditTest` échoue déjà sur b2bcb78 seul (24g-3-bis : la liste `SCORPION_FIVE`
  est lue comme les scripts de Chick the Yellow et Gorg the Strong, « inflict ») — laissé à la session de chat.
- 2026-12-10 (3 h) : écarts de fidélité (CI de 095da6d verte ; celle-ci à vérifier par l'exécution suivante), EDOPro
  relu : Archfiend's Roar voit les cartes « always treated as an "Archfiend" card » (`Filters.isArchetype` : Summoned
  Skull, Lesser Fiend, Shadow Tamer…) ; Ojama Trio inflige les 300 au contrôleur du Jeton détruit
  (`EffectContext.controllerWhenItLeftTheField`) ; un monstre qui ne peut pas être Sacrifié n'est plus proposé pour un
  coût ou un effet de Sacrifice (`EffectContext.canBeTributed`, `Cost.choose` / `Cost.tributing`). Prohibition et
  Autonomous Action Unit marqués « choix conforme » (cœur EDOPro relu : lien coupé à la remise face verso). Deux gros
  chantiers notés en tête de « À faire » : « A, then B » (0a), priorité après sa déclaration d'attaque (0b).
  Tests : `FidelityGapsTest` (+3).
- 2026-12-10 (3 h 30) : Patrician of Darkness décide aussi d'une attaque directe possible (Oui / Non, puis le monstre ;
  cœur EDOPro relu), clé `ygocraft.select.patrician_direct` (CI de 9ab5844 à vérifier par l'exécution suivante).
  Tests : `FidelityGapsTest` (+1).
- 2026-12-15 (21 h) : signalé par le propriétaire — Nobleman of Crossout / of Extermination détruisent et bannissent
  directement (`destroyAndBanish`) : la carte ne passe plus par le Cimetière, Witch of the Black Forest et Sangan ne se
  déclenchent plus. Mirror Wall, Solemn Judgment et The Warrior Returning Alive revérifiés (posés par la vraie action, sièges
  0 et 1) : conformes dans le moteur. Tests : `OwnerReportsDec15Test` (16).
- 2026-12-15 (22 h) : 24g-4a — DCR, 3 monstres FLIP, 6 Guardians, Little-Winguard (session de chat ; run de 01f87fa vert).
  Moteur : règle SUMMON_REQUIRES (« Cannot be Summoned unless… » : Normale, Flip et Spéciale ; la Pose reste permise,
  référence EDOPro), `equipWithoutActivating` (Magie d'Équipement équipée sans activation, via sa propre résolution).
  Audit de texte : « détruire, et si vous le faites, bannir » doit utiliser `destroyAndBanish`. Tests : `DcrBatchCTest` (13).
- 2026-12-16 (6 h) : 24g-4b-1 — DCR, Gyaku-Gire Panda, Blindly Loyal Goblin, Despair / Fear from the Dark (session de chat).
  Moteur : règle CONTROL_LOCKED (contrôle impossible à changer, face recto sur le Terrain). Tests : `DcrBatchDTest` (6).
  Duel Disk : nouveau modèle 3D d'après les références du propriétaire (lame à plat courbée, boîtier en relief, anneau au
  poignet), 16 variantes de couleur ; tenu en main, il reste dessiné au poignet.
- 2026-12-16 (session de chat) : 24g-4b-2 — les 41 dernières cartes DCR (+ Dark Flare Knight) en 5 lots d'affilée, une seule CI.
  Moteur : `CANNOT_BE_DESTROYED_BY_UNTARGETED_SPELL_TRAP` / `_BY_SPELL_TRAP` / `_BY_OPPONENT_EFFECT`, `NO_DISCARD_COSTS`
  (Goblin of Greed, via `Cost.choose("ygocraft.select.discard_cost")`), `CANNOT_BE_ACTIVATED` étendu aux effets des Magies/Pièges
  (Sasuke Samurai #2), `NORMAL_OR_FLIP_SUMMON_REQUIRES` (Terrorking), `DICE_NEGATES_3 / _2_5 / _1_3_6` (dé lancé à la résolution d'un
  effet adverse qui cible un Archfiend), groupe d'effets exclusifs `groupe#nom` (« Activate 1 of these effects » des déclencheurs :
  Dark Scorpion, Cyber Raider), `EffectContext.tributesOf`, `monstersSentToGraveyardThisTurn`, `payLifePointsOf` ; lot-H fusionnée
  (Union sur filtre, `UNAFFECTED_BY_OPPONENT_SPELLS`, `wasTributeSummoned`). Tests : `DcrBatchETest` (17), `DcrBatchFTest` (22),
  `DcrBatchGTest` (15), `DcrBatchHTest` (21). Écarts connus : voir CARD_FIDELITY (D.D. Warrior Lady, Cyber Raider).

Référence : la demande d'origine (moteur fidèle aux règles, 10 000+ cartes, déblocages, boosters, collection, Classeur,
decks, monnaie, échanges, datapacks/API, Table de duel, Duel Disks, interface dédiée, aides style Master Duel)
— chaque point doit être couvert par au moins une case ci-dessus.
