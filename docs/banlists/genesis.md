# Liste spéciale — jusqu'à The Duelist Genesis (2008-09-02)

Pour jouer avec TOUTES les cartes sorties jusqu'à The Duelist Genesis inclus (les premiers Synchros), et rien après.
Elle n'est **pas** appliquée par le mod : la liste conseillée ([recommandee.md](recommandee.md)) reste celle du jeu.
Pour s'en servir : copier le bloc `banlist` de [genesis.json](genesis.json) dans `config/ygocraft/server.json` avec
`use_recommended` à `false` (voir `docs/config/server.example.json`), et bloquer les extensions suivantes avec `/ygo config`.

Elle interdit ou limite : les cartes trop fortes de base, celles déjà jugées trop fortes à l'époque, celles dont la force
n'a été comprise qu'après, et surtout celles qui empêchent l'adversaire de jouer.

## Interdites (0 exemplaire) — 50

| Carte | Pourquoi |
|---|---|
| Change of Heart | Vol gratuit d'un monstre pour une attaque ou un Sacrifice : interdite dès 2004. |
| Raigeki | Détruit tout le Terrain adverse sans contrepartie. |
| Snatch Steal | Vol permanent pour 1000 LP par tour, que l'adversaire paie à peine. |
| The Forceful Sentry | Retire la meilleure carte de la main adverse et montre toute sa main, sans coût. |
| Confiscation | Même idée pour 1000 LP. |
| Painful Choice | Pioche 1 parmi 5 et remplit le Cimetière : il y a assez de cartes à faire revenir pour en abuser. |
| Delinquent Duo | Pour 1000 LP, l'adversaire perd 2 cartes de sa main contre 1 seule de la vôtre. |
| Yata-Garasu | Avec ce pool de cartes, attaquer quand la main et le Terrain adverses sont vides bloque l'adversaire à vie : il ne pioche plus. |
| Cyber Jar | Détruit tout le Terrain des deux joueurs et donne jusqu'à 5 monstres gratuits. Interdite en 2005. |
| Fiber Jar | Remet tout à zéro, y compris les LP perdues ; jouée en boucle, elle permet de gagner sans risque. |
| Last Turn | Gagner sur un seul combat avec une carte qui verrouille tout le reste. |
| Card of Safe Return | Avec Monster Reborn, Call of the Haunted, Premature Burial et les Jars, elle fait piocher en boucle. |
| Thousand-Eyes Restrict | Fusion facile qui vole et immobilise tout le Terrain adverse. |
| Imperial Order | Annule toutes les Magies, alors que ce pool repose presque entièrement sur elles. Interdite en 2005. |
| Mirage of Nightmare | Remplit la main à 4 cartes à chaque tour adverse ; avec Emergency Provisions (LOD), on l'envoie au Cimetière avant de devoir défausser : pioche gratuite chaque tour. |
| Magical Scientist | Pour 1000 LP chacune, autant de Fusions que voulu depuis l'Extra Deck, sans matériel : avec Catapult Turtle, elle brûle l'adversaire en un tour. Interdite en 2005. |
| Chaos Emperor Dragon - Envoy of the End | Sans Sacrifice (un LUMIÈRE et un TÉNÈBRES bannis du Cimetière) ; pour 1000 LP, envoie toutes les cartes des mains et du Terrain au Cimetière et inflige 300 par carte envoyée chez l'adversaire : une remise à zéro qui gagne souvent la partie. Interdite en 2005. |
| Black Luster Soldier - Envoy of the Beginning | 3000 d'ATK sans Sacrifice (un LUMIÈRE et un TÉNÈBRES bannis du Cimetière) ; chaque tour, il bannit un monstre ciblé ou attaque une 2e fois après avoir détruit un monstre. Interdit en 2005. |
| Self-Destruct Button | Quand on a 7000 LP de retard ou plus, les LP des deux joueurs tombent à 0 : un match nul qui sert seulement à priver l'adversaire de sa victoire et de sa récompense. Interdite plus tard pour cette raison. |
| Butterfly Dagger - Elma | Avec Gearfried the Iron Knight, elle revient en main à chaque fois ; avec Royal Magical Library, on pioche tout son Deck en un tour (vérifié dans le moteur), donc Exodia. Un seul exemplaire suffit. |
| Cyber-Stein | 5000 LP pour n'importe quelle Fusion sans Matériel ; avec les LP ainsi perdus, Megamorph double son ATK d'origine : victoire en une attaque. |
| Tyler the Great Warrior | Jamais autorisée en vrai : exemplaire unique offert par Make-A-Wish (CLAUDE.md, règle 19). |
| Chimaera, the Master of Beasts | Carte de prix du World Championship 2007, donnée à une personne : jamais jouable en tournoi (règle 19). |
| Emperor of Lightning | Même raison. |
| Get Your Game On! | Son texte la réserve aux joueurs présents au World Championship 2007 (règle 19). |
| Level Limit - Area B | Blocage : Met en Défense tous les monstres de Niveau 4 ou plus : on ne peut plus attaquer. |
| Gravity Bind | Blocage : Aucun monstre de Niveau 4 ou plus ne peut attaquer. |
| Ordeal of a Traveler | Blocage : À chaque attaque, l'adversaire doit deviner une carte au hasard ou son monstre repart en main. |
| Messenger of Peace | Blocage : Plus aucune attaque à 1500 ATK ou plus, sans carte pour l'enlever facilement. |
| Wall of Revealing Light | Blocage : Avec assez de LP payés, plus aucun monstre adverse ne peut attaquer. |
| D.D. Borderline | Blocage : Sans Magie au Cimetière, plus de Battle Phase pour personne. |
| The Regulation of Tribe | Blocage : Un Type entier ne peut plus attaquer. |
| Royal Oppression | Blocage : Bloque toutes les Invocations Spéciales pour 800 LP. |
| Summon Limit | Blocage : Deux Invocations par tour au maximum : les decks à combos ne jouent plus. |
| Deck Lockdown | Blocage : Plus de recherche dans le Deck ni d'Invocation Spéciale depuis le Deck. |
| Anti-Spell Fragrance | Blocage : Les Magies doivent être Posées un tour avant de servir. |
| Skill Drain | Blocage : Annule les effets de tous les monstres face recto. |
| Time Seal | Blocage : L'adversaire saute sa pioche ; plusieurs à la suite l'empêchent de jouer. |
| Drop Off | Blocage : Défausse la carte que l'adversaire vient de piocher. |
| Mask of Restrict | Blocage : Interdit tous les Sacrifices : les decks de gros monstres ne jouent plus. |
| Pot of Greed | Deux cartes gratuites : va dans tous les Decks. Il y a trop peu de cartes avant les Synchros pour la laisser. |
| Graceful Charity | Pioche 3, défausse 2 : remplit le Cimetière et trie la main. Interdite à l'époque. |
| Harpie's Feather Duster | Balaye toutes les Magies et Pièges adverses sans contrepartie : interdite depuis les débuts. |
| Dark Armed Dragon | A dominé les tournois de 2008 : détruit plusieurs cartes par tour, très facile à sortir. |
| Dark Magician of Chaos | Récupère une Magie à chaque Invocation : boucles avec Dimension Fusion. |
| Dimension Fusion | Ramène tous les monstres bannis pour 2000 LP : victoire en un tour. |
| Metamorphosis | Change n'importe quel monstre en Fusion de même Niveau, gratuitement. |
| Makyura the Destructor | Permet d'activer des Pièges depuis la main : boucles en un tour. |
| Victory Dragon | Fait gagner le match entier sur un seul coup : n'a pas sa place. |
| Destiny HERO - Disk Commander | Pioche 2 à chaque fois qu'il revient du Cimetière. Sa force n'a été vue qu'après. |

## Limitées (1 exemplaire) — 100

| Carte | Pourquoi |
|---|---|
| Allure of Darkness | Pioche 2 pour 1 TÉNÈBRES banni : presque une Pot of Greed dans un deck TÉNÈBRES. Limitée plus tard pour cette raison. |
| Dark Hole | Vide tout le Terrain des deux joueurs. |
| Monster Reborn | Fait revenir le meilleur monstre de n'importe quel Cimetière. |
| Mirror Force | Retourne une attaque contre tout le Terrain adverse. |
| Call of the Haunted | Fait revenir un monstre de votre Cimetière ; limitée comme à l'époque. |
| Premature Burial | Fait revenir un monstre pour 800 LP ; limitée comme à l'époque. |
| Heavy Storm | Détruit toutes les Magies et Pièges. |
| Mystical Space Typhoon | Retire une Magie ou un Piège sans perdre de carte (elle remplace celle visée). |
| Swords of Revealing Light | Empêche l'adversaire d'attaquer pendant 3 tours. |
| Jinzo | Annule tous les Pièges : avec ce pool, les Pièges sont la principale défense. |
| Torrential Tribute | Détruit tous les monstres dès une Invocation. |
| Magic Cylinder | Annule une attaque et renvoie ses dégâts à l'adversaire. |
| Solemn Judgment | Annule n'importe quelle carte pour la moitié des LP. |
| Ceasefire | Inflige beaucoup de dégâts et retourne les monstres face recto. |
| Witch of the Black Forest | Va chercher n'importe quel gros monstre (DEF 1500 ou moins). |
| Sangan | Va chercher n'importe quel petit monstre (ATK 1500 ou moins). |
| Magician of Faith | Récupère une Magie forte (Pot of Greed, Dark Hole…) en boucle. |
| Exiled Force | Détruit un monstre en n'utilisant qu'une carte. |
| Injection Fairy Lily | +3000 d'ATK, assez pour battre n'importe quel monstre du pool. |
| Upstart Goblin | Fait maigrir le Deck, surtout pour Exodia. |
| Morphing Jar #2 | Remet à zéro tous les monstres sur le Terrain. |
| Cannon Soldier | Brûle les LP en sacrifiant des monstres, la base des boucles avec Scapegoat. |
| Ring of Destruction | Détruit le meilleur monstre adverse pendant son tour et inflige ses ATK aux deux joueurs : c'est aussi une carte de victoire. Limitée en 2004. |
| Reckless Greed | +2 cartes tout de suite, sans coût réel quand la partie se joue en peu de tours. |
| Spirit Reaper | Indestructible au combat, il bloque les attaques à l'infini et vide la main adverse à chaque attaque directe. |
| Trap Dustshoot | Retire le meilleur monstre de la main adverse en la regardant entièrement. |
| Lava Golem | Retire 2 monstres adverses avec une seule carte de la main ; il ne coûte presque rien à celui qui le joue. |
| Breaker the Magical Warrior | 1900 d'ATK sans Sacrifice et détruit une Magie ou un Piège en prime : limitée en 2005. |
| Tribe-Infecting Virus | Détruit tous les monstres d'un Type contre une seule carte, autant de fois que l'on a de cartes à défausser. Limitée en 2005. |
| Sasuke Samurai #2 | Plus aucune Magie ni aucun Piège jusqu'à l'End Phase : à lui seul il coupe tout ce sur quoi ce pool repose. |
| Chaos Sorcerer | 2300 d'ATK sans Sacrifice (un LUMIÈRE et un TÉNÈBRES bannis) ; chaque tour, il bannit un monstre face recto ciblé (sans attaquer ce tour-là). Limité en 2005. |
| Brain Control | Pour 800 LP, prend le meilleur monstre adverse face recto pour attaquer ou Sacrifier : Change of Heart est interdite et Enemy Controller semi-limitée, il reste le seul vol simple. Limitée à l'époque. |
| Treeborn Frog | Revient du Cimetière gratuitement à chaque Standby Phase si vous n'avez ni Magie ni Piège : un Sacrifice par tour pour toujours (Monarques, Jinzo) et un bloqueur sans fin. Limitée plus tard. |
| Future Fusion | Envoie d'un coup au Cimetière tous les Matériels voulus depuis le Deck, puis donne la Fusion gratuitement ; avec Overload Fusion et Chimeratech Overdragon, un seul exemplaire suffit à gagner. |
| Card Destruction | Renouvelle toute la main, casse celle de l'adversaire et accélère Exodia ; limitée comme à l'époque. |
| Limiter Removal | Double l'ATK des Machines : Cyber Twin Dragon, Cyber End Dragon ou Chimeratech Overdragon gagnent en une attaque. |
| Last Will | Invoque depuis le Deck n'importe quel monstre de 1500 ATK ou moins, sans coût. |
| Exodia the Forbidden One | Victoire immédiate : 3 exemplaires de chaque pièce rendaient la main gagnante trop facile. Les 5 pièces sont limitées, comme à l'époque. |
| Right Leg of the Forbidden One | Pièce d'Exodia. |
| Left Leg of the Forbidden One | Pièce d'Exodia. |
| Right Arm of the Forbidden One | Pièce d'Exodia. |
| Left Arm of the Forbidden One | Pièce d'Exodia. |
| Crush Card Virus | En Sacrifiant un petit monstre TÉNÈBRES, détruit tous les gros monstres de la main et du Terrain adverses, et ceux qu'il pioche ensuite. |
| Elemental HERO Stratos | Va chercher n'importe quel HERO à son Invocation : la carte qui fait tourner tous les decks HERO, ou retire des Magies et Pièges. |
| Judgment Dragon | Sans Sacrifice (4 « Lightsworn » de noms différents au Cimetière) ; pour 1000 LP, détruit toutes les autres cartes, autant de fois que les LP le permettent. |
| Nightmare's Steelcage | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Swords of Concealing Light | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Nightmare Wheel | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Spellbinding Circle | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Shadow Spell | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Array of Revealing Light | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Threatening Roar | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Scrap-Iron Scarecrow | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Ground Collapse | Blocage : Empêche un monstre ou l'adversaire d'attaquer : un seul exemplaire. |
| Rivalry of Warlords | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Non-Fusion Area | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Power Filter | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Tour of Doom | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Vanity's Fiend | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Vanity's Ruler | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Fossil Dyna Pachycephalo | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Barrier Statue of the Abyss | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Barrier Statue of the Drought | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Barrier Statue of the Heavens | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Barrier Statue of the Inferno | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Barrier Statue of the Stormwinds | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Barrier Statue of the Torrent | Blocage : Interdit des Invocations, des Types ou des Attributs : un seul exemplaire. |
| Dimensional Fissure | Blocage : Coupe des effets, des Magies, des Pièges, la recherche ou le Cimetière : un seul exemplaire. |
| Macro Cosmos | Blocage : Coupe des effets, des Magies, des Pièges, la recherche ou le Cimetière : un seul exemplaire. |
| Light-Imprisoning Mirror | Blocage : Coupe des effets, des Magies, des Pièges, la recherche ou le Cimetière : un seul exemplaire. |
| Shadow-Imprisoning Mirror | Blocage : Coupe des effets, des Magies, des Pièges, la recherche ou le Cimetière : un seul exemplaire. |
| Royal Command | Blocage : Coupe des effets, des Magies, des Pièges, la recherche ou le Cimetière : un seul exemplaire. |
| Sanguine Swamp | Blocage : Coupe des effets, des Magies, des Pièges, la recherche ou le Cimetière : un seul exemplaire. |
| Spell Canceller | Blocage : Coupe des effets, des Magies, des Pièges, la recherche ou le Cimetière : un seul exemplaire. |
| Cold Wave | Blocage : Coupe des effets, des Magies, des Pièges, la recherche ou le Cimetière : un seul exemplaire. |
| Sinister Serpent | Revient dans la main à chaque tour : coût de défausse toujours payé. |
| Tsukuyomi | Remet un monstre face verso chaque tour et rejoue les effets Flip : verrouille. |
| Mind Control | Emprunte un monstre pour un Sacrifice : retrait presque gratuit. |
| Mass Driver | Transforme chaque monstre en dommages : sert surtout aux victoires en un tour. |
| Catapult Turtle | Même chose avec l'ATK entière : victoire en un tour. |
| Magical Explosion | Victoire d'un coup depuis un Cimetière plein de Magies. |
| Chain Strike | Dommages directs en fin de longue chaîne : sert aux victoires en un tour. |
| Final Countdown | Gagne après 20 tours sans combattre : pousse à bloquer la partie. |
| Reversal Quiz | Échange les LP : sert aux victoires en un tour. |
| Rescue Cat | Sort 2 monstres du Deck : très forte, surtout avec les Synchros. Pas vu à l'époque. |
| Goyo Guardian | Synchro facile qui vole le monstre détruit : trop fort parmi les premiers Synchros. |
| Substitoad | Vide les grenouilles du Deck en un tour. Découvert après. |
| Gold Sarcophagus | Va chercher n'importe quelle carte du Deck : rendait possibles les combos, sous-estimé à l'époque. |
| Foolish Burial | Met la carte voulue au Cimetière : moteur de combos, sous-estimé à l'époque. |
| Instant Fusion | Monstre gratuit d'Extra Deck : matériel de Synchro immédiat. |
| Return from the Different Dimension | Ramène plusieurs monstres bannis d'un coup : victoire en un tour. |
| Overload Fusion | Fusion énorme en une carte depuis le Cimetière : victoire en un tour. |
| Night Assailant | Retrait ou carte récupérée à répétition. |
| Light and Darkness Dragon | Annule tout ce que l'adversaire active : empêche de jouer. |
| Horus the Black Flame Dragon LV8 | Annule toutes les Magies : empêche de jouer. |
| Royal Decree | Éteint tous les Pièges de la partie : empêche de jouer. |
| Necrovalley | Bloque tout ce qui touche au Cimetière : des Decks entiers ne jouent plus. |
| Marshmallon | Impossible à détruire au combat et blesse l'attaquant : bloque les attaques. |
| Deck Devastation Virus | Détruit les petits monstres de la main et du Deck adverses. |
| Eradicator Epidemic Virus | Détruit toutes les Magies ou Pièges adverses en main : empêche de jouer. |

## Semi-limitées (2 exemplaires) — 24

| Carte | Pourquoi |
|---|---|
| Nobleman of Crossout | Retire un monstre face verso. |
| Reinforcement of the Army | Va chercher un Guerrier et accélère les decks Guerriers. |
| Marauding Captain | Pose un 2e monstre gratuitement et protège les autres Guerriers. |
| Giant Trunade | Renvoie toutes les Magies et Pièges dans la main. |
| Dust Tornado | Retire une Magie ou un Piège adverse, en réponse. |
| Twin-Headed Behemoth | Revient tout seul une fois par Duel. |
| Book of Moon | Magie Jeu-Rapide qui arrête une attaque, annule une Invocation par Sacrifice ou réutilise un FLIP. |
| Reasoning | Invoque gratuitement un gros monstre du Deck en remplissant le Cimetière. |
| Don Zaloog | Chaque attaque réussie retire une carte de la main ou du Deck adverse. |
| Gravekeeper's Spy | Remplace sa propre carte par un 2e monstre : le moteur des decks Gravekeeper's. |
| Different Dimension Capsule | Va chercher n'importe quelle carte du Deck, même avec deux tours de retard. |
| Dice Jar | Jusqu'à 6000 dommages sur un lancer de dé : laissée à 2 pour limiter les duels joués au hasard. |
| Ojama Trio | 3 Jetons gratuits chez l'adversaire : une bonne protection pour vous, mais 3 Sacrifices tout prêts pour lui, et laissée à 2 pour limiter les boucles. |
| Enemy Controller | Jeu-Rapide : change la position d'un monstre adverse, ou en Sacrifiant un de vos monstres, prend son contrôle jusqu'à l'End Phase (pour attaquer ou Sacrifier). Un Change of Heart utilisable en réponse : laissée à 2. |
| Cyber Dragon | 2100 d'ATK Invoqué gratuitement dès que l'adversaire a un monstre : un 2e monstre fort chaque tour sans perte de carte, et le matériel de Cyber Twin/End Dragon pour l'OTK de Power Bond. Limitée plus tard. |
| Pot of Avarice | +1 carte, et 5 monstres remis dans le Deck pour être réutilisés : facile à activer en milieu de partie, dans un pool où Pot of Greed est limitée. Laissée à 2. |
| Card Trooper | 1900 d'ATK pour un Niveau 3, remplit le Cimetière et fait piocher 1 carte en partant. |
| Honest | Depuis la main, gagne n'importe quel combat d'un monstre LUMIÈRE, et revient en main depuis le Terrain pour resservir. |
| Charge of the Light Brigade | Remplit le Cimetière de 3 cartes et cherche le « Lightsworn » qu'il faut : elle amène Judgment Dragon bien plus vite. Limitée plus tard. |
| Trade-In | Pioche 2 pour un monstre de Niveau 8 : très régulière dans les Decks prévus pour. |
| Destiny Draw | Pioche 2 avec les Destiny HERO : même chose. |
| Dark Grepher | Remplit le Cimetière des Decks TÉNÈBRES. |
| Mind Crush | Fait défausser la carte que l'adversaire vient de chercher. |
| The Dark Door | Une seule attaque par tour : ralentit beaucoup la partie. |
