# Fidélité des cartes (LOB + MRD)

Audit carte par carte du 2026-11-25 (étape 22d) : chaque script de `LobScripts` et `MrdScripts` a été relu face au
texte affiché par le mod (`cards/lob.json`, `cards/mrd.json`). Les corrections sont couvertes par
`engine/src/test/.../CardFidelityTest.java` ; 50 duels entre bots avec LOB + MRD se jouent sans erreur moteur
(`LobDataAndBotTest.fiftyBotDuelsWithLobAndMrdRunWithoutEngineErrors`).

## Écarts restants (connus)

- ABYR (toutes cartes) : après une chaîne activée en réponse à une déclaration d'attaque, le moteur ne rouvre pas de fenêtre avant le Damage Step (un 2e effet rapide de la même Battle Step n'est proposé qu'à l'étape de dégâts) ; seul Number 9: Dyson Sphere la redemande après avoir absorbé.
- ABYR : Cash Back ne voit que les LP payés comme coût de l'effet (pas les taxes d'activation : Chain Energy, Clear World, ni le coût d'une Magie/d'un Piège copié).
- ABYR / CBLZ lot B : Spellbook of the Master choisit la Magie copiée avec la carte révélée (coût), sans la « cibler » pour le
  moteur ; Tannhauser Gate ne passe pas devant un « le Niveau devient N ce tour » posé avant ; Madolche Ticket ignore un
  retour fait hors `returnToHand` / mélange au Deck (ex. Piège-Monstre redevenu Posé).
- ABYR / CBLZ, lot C : The Big Cattle Drive et Constellar Star Cradle gardent leur restriction même si leur activation est
  annulée ; Kickfire ne compte pas un Jeton FEU détruit ; Evilswarm Coppelia ne voit pas un retrait adverse hors chaîne autre
  qu'au combat (Sacrifice pour Lava Golem).
- ABYR lot D : Fire Formation - Tenken : « insensible » couvre les effets résolus, les restrictions, les auras et les ATK/DEF d’origine ; un effet continu qui passerait par une autre voie du moteur (aucun connu dans le pool) s’appliquerait encore.
- ABYR/CBLZ lot F : Dododo Bot ignore les autres cartes dès sa déclaration d'attaque, mais garde les modificateurs et règles
  déjà appliqués avant ; Heroic Advance redirige puis suit la Damage Step normale (des effets peuvent encore s'y activer).
- Star Drawing (lot H ABYR) : la pioche « gagnée » est portée par le Matériel, pas par le Xyz (une réponse qui vise « l'effet du Xyz » ne la voit pas), comme Gagaga Girl.
- Breakthrough Skill : un monstre remis face verso puis retourné le même tour reste annulé (EDOPro lève l'annulation).
- Pyrotech Mech - Shiryu : « Invoqué ainsi » = 1 seul monstre Sacrifié (un monstre comptant pour 2 Sacrifices passe aussi par là).
- ABYR / CBLZ lot G : Memory of an Adversary (position de retour choisie à la résolution, pas à la End Phase : un effet différé ne pose pas
  de question) ; Gishki Psychelone (la carte regardée est montrée à tous, spectateurs compris) ; Xyz Tribalrivals (ne s'active pas si le
  monstre adverse est déjà détruit par le combat : EDOPro l'active sans effet).
- TDGS : Nitro Warrior (la 2e attaque n'est pas imposée sur le monstre redressé), Psychic Commander (LP payés à la résolution).
- ABPF / TSHD / spéciaux : Djinn (effet greffé sur le Rituel, tombe si
  annulé) ; Worm Gulse ne compte pas son propre retournement ; Jeton Koa'ki Meiru d'id inventé ; Gravekeeper's Priestess ne donne que le
  nom Necrovalley ; Infernity Avenger lit le Niveau imprimé ; Drill Synchron juge la position à la déclaration ; Underground Arachnid
  détruit l'Équipement sans demander ; Machine Assembly Line ignore les Jetons Machine détruits ; Wattgiraffe / Wattfox ne bloquent pas
  les Pièges à Déclenchement ; Black Potan ne voit que les Syntoniseurs d'origine ; Magic Hole Golem fixe « seul à attaquer » à la résolution.
- Moteur (les détruits au combat partent au calcul des dommages, pas à la fin de la Damage Step) : Evigishki Merrowgeist détache et
  mélange sans maillon de chaîne ; Jurrac Ptera renvoie l'attaquant sans maillon ; Madolche Puddingcess détruite au combat active
  depuis le Cimetière ou le Deck (Skill Drain ne l'annule pas).
- Mine Mole ne voit que les retraits par un effet en chaîne. Les coûts « bannir depuis le Terrain » ne vérifient pas tous Chaos Hunter.
- Dragunity Javelin passe par le Cimetière puis s'équipe (pas de remplacement avec choix). La défausse de Dianaira n'est pas déclarée.
- Jetons Valse / Malus : fiche client fixe (ATK 0, Type). Les bots n'Invoquent jamais Naturia Exterio.
- Meklord Army of Wisel : perçant jusqu'à l'End Phase (comme EDOPro ; le texte dit « pendant ce combat »).
- Rebound reconnaît « renvoie en main » au texte et aux cibles (une carte à plusieurs effets peut le laisser répondre à tort).
- Mystical Refpanel : seulement les Magies qui déclarent dommages, soin ou pioche pour un seul joueur.

Aucun (étape 22f). Corrigés depuis l'audit :

- **Choix d'option** dans le duel (boutons) : position Attaque / Défense proposée pour toutes les Invocations
  Spéciales — par effet (Monster Reborn, Polymerization, Elegant Egotist) et par procédure (Gate Guardian, Moths,
  Synchro, Xyz ; Lien toujours en Attaque).
- **Pile ou face annoncé** par le joueur (Time Wizard, Jirai Gumo) avant le lancer.
- **Two-Pronged Attack** au texte actuel : cible 2 de vos monstres et 1 monstre adverse (ciblage vérifié).

# Spell Ruler / Magic Ruler (MRL) — étape 22h4

Audit carte par carte du 2026-11-26 : les 107 cartes à effet de MRL (dont 24 réimpressions LOB/MRD identiques) ont un
script qui gère TOUT le texte affiché (`MrlScriptCoverageTest`). Lots A à G testés dans `engine/src/test/.../MrlBatch*Test`
et `MrlToonTest` ; 50 duels entre bots avec LOB + MRD + MRL se jouent sans erreur moteur
(`LobDataAndBotTest.fiftyBotDuelsWithLobMrdAndMrlRunWithoutEngineErrors`, decks aléatoires différents à chaque exécution).

Mécaniques ajoutées au moteur pour MRL :

| Mécanique | Cartes |
|---|---|
| Matériels Synchro vus au Cimetière (`synchroMaterialsInGraveyard`) | De-Synchro, Sinister Sprocket, Beast of the Pharaoh, Counselor Lily, Nitro Synchron |
| Bannie quand elle quitte le Terrain, posé par un effet (`BANISHED_WHEN_IT_LEAVES` flottant) | Quillbolt Hedgehog, Kinka-byo |
| Invocation de la main en défaussant / en bannissant un Spirit ; monstre Posé comme Magie | The Tricky, Izanagi, Toy Magician |
| Garde qui paie 500 LP ; aucun coût en LP | Telekinetic Shocker, Telekinetic Charging Cell |
| Combat forcé (`forcedBattle`) ; traité comme Syntoniseur | Equip Shot, Lightwave Tuning |
| Règle des Toons (attaque directe sauf Toon adverse, Toon à viser), procédure depuis la main sans Sacrifice | Toon World, Toon Mermaid, Toon Summoned Skull, Manga Ryu-Ran, Blue-Eyes Toon Dragon |
| Taxe d'attaque d'une carte continue | Toll, Gravekeeper's Servant |
| Taxe sur les cartes jouées depuis la main | Chain Energy |
| Choix montré face recto (main / Deck regardés) | Confiscation, The Forceful Sentry, Painful Choice |
| Tirage aléatoire rejouable avant un choix | Delinquent Duo |
| « Envoyée par un effet adverse » depuis la main / le Deck | Electric Snake, Minar, Penguin Knight |
| Changement de contrôle (événement) | Ameba, Griggle, Snatch Steal, Invader of the Throne |
| Positions figées | Spellbinding Circle, Curse of Fiend, Dark Zebra |
| Bannir au lieu du Cimetière | Banisher of the Light |
| Mains révélées | Ceremonial Bell |
| Seconde Battle Phase | Weather Report |
| Déplacer une Carte d'Équipement / changer la cible d'une Magie | Tailor of the Fickle, Fairy's Hand Mirror |
| Monstre utilisé comme Carte d'Équipement, destruction de substitution, dommages renvoyés | Relinquished |
| Magies Rituelles (Sacrifices redemandés tant qu'ils sont invalides) | Black Illusion Ritual, Commencement Dance, Hamburger Recipe, Turtle Oath |
| Invocation Synchro (Niveaux actuels, Syntoniseur nommé), Niveau +1 / -1 sur le Terrain, « Posée de nouveau » | Junk Warrior, Synchro Boost, Miniaturize, Scrap-Iron Scarecrow |

Corrigé en chemin : un déclencheur optionnel dont le coût est impayable (ex. Axe of Despair sans monstre à Sacrifier)
n'est plus proposé.

## Écarts restants (connus)

- ABYR : Cash Back ne voit que les LP payés comme coût de l'effet (pas les taxes d'activation : Chain Energy, Clear World, ni le coût d'une Magie/d'un Piège copié).
- ABYR lot D : Fire Formation - Tenken : « insensible » couvre les effets résolus, les restrictions, les auras et les ATK/DEF d’origine ; un effet continu qui passerait par une autre voie du moteur (aucun connu dans le pool) s’appliquerait encore.
**Spear Cretin**, **The Shallow Grave**, **Soul Demolition** : chaque joueur choisit son monstre à la résolution (EDOPro : les deux le ciblent à l'activation).
**Tailor of the Fickle** choisit l'Équipement puis son nouveau monstre à la résolution (EDOPro : deux cibles dépendantes). **Kotodama** détruit sans chaîne (effet continu, comme EDOPro), par un observateur qui
voit tout un lot d'événements à la fois (`EffectParts.EventListener.batch`) ; `FidelityGapsTest`.

# Vocabulaire des cartes (audit du 2026-12-01, étape 24b-bis)

254 scripts (LOB, MRD, MRL, PSV) comparés au texte de leur carte : aucun effet « Target » ne s'applique sans cibler.
Les anciens textes « Select 1… » ciblent (règles officielles). Distinctions appliquées par le moteur et testées dans
`WordingRulesTest` (à utiliser dans TOUS les nouveaux scripts) :

| Texte | Script |
|---|---|
| destroy (Terrain) / destroy (main, Deck) | `destroy` / `destroyAnywhere` |
| send to the GY | `sendToGraveyard` (jamais une destruction, jamais une défausse) |
| Tribute | `tribute` (ni destruction ni effet : les immunités ne s'appliquent pas) |
| discard | `discard` (seule façon de déclencher « if discarded ») |
| banish | `banish` |
| cannot be targeted | `CANNOT_BE_TARGETED` / `…_BY_OPPONENT` : n'arrête QUE les effets qui ciblent |
| cannot be destroyed (by card effects / by battle) | `CANNOT_BE_DESTROYED_BY_EFFECT` / `…_BY_BATTLE` (l'envoi, le Sacrifice, le bannissement et les dommages de combat restent possibles) |
| unaffected by … | `UNAFFECTED_BY_SPELLS` (un coût n'est pas un effet) |
| When … : You can | `optional().canMissTiming()` (manque son moment si autre chose se passe après) |
| If … : You can | `optional()` (ne manque jamais son moment) |

Corrigé : coûts comptés comme des effets ; défausse confondue avec l'envoi depuis la main ; Chain Destruction, fin de
Swords of Revealing Light et Équipements sans monstre (détruits, plus seulement envoyés) ; « When … you can » appliqué
(recruteurs, Senju, Sonic Bird, Axe of Despair, Malevolent Nuzzler, Yado Karu, Drill Bug).

« A, then B » : `EffectContext.then()` marque la frontière d'étape ; B fait manquer son moment à un « When … : you can » déclenché par A
(« and » : pas d'appel). Branché sur Cyber Jar, Morphing Jar #2, Fiber Jar, Upstart Goblin, Dust Tornado, Nobleman of Crossout /
Extermination, De-Fusion, Mysterious Guard, Ring of Destruction, Disturbance Strategy, Dragged Down into the Grave ;
`WordingRulesTest.thenStepMakesAWhenTriggerMissItsTiming`.

# Pharaoh's Servant (PSV) — audit du 2026-12-01 (étape 24b)

Toutes les cartes à effet ont un script (`PsvScriptCoverageTest`) et des tests (`PsvBatchATest` à `PsvBatchJTest`).
50 duels de bots avec LOB + MRD + MRL + PSV passent sans erreur moteur (essai plus long : 1500 duels,
`-Dygocraft.duels=1500`).

| Règle particulière | Cartes testées |
|---|---|
| L'adversaire peut répondre juste après la résolution d'une chaîne (Main Phase, Battle Step) | Appropriate |
| Pioche par effet ≠ pioche normale ; « After that » ne compte pas l'événement d'activation | Appropriate |
| Bannir face verso, retour à la 4e Standby Phase adverse | Lightforce Sword |
| Début de la Main Phase 1 seulement ; verrou sur l'activation et la Pose des Magies/Pièges | Cold Wave |
| Attaque ou Magie détournée, seulement vers une cible correcte | Shift |
| ATK divisée seulement si l'attaque a eu lieu (ou a lieu) quand la carte était face recto | Mirror Wall |
| Type modifié pour les autres effets ; le dernier déclaré l'emporte | DNA Surgery, Parasite Paracide |
| Monstre Posé → Invoqué Normalement en Défense face recto | Light of Intervention |
| Nom déclaré parmi toutes les cartes du jeu ; cartes déjà sur le Terrain non concernées | Prohibition |
| Zones Monstre inutilisables, visibles par les deux joueurs | Ground Collapse, Dimensionhole |
| Carte dans la main ou le Deck d'un joueur qui n'en est pas propriétaire | Graverobber, Parasite Paracide |
| Monstre devenu Carte d'Équipement dans la zone de son contrôleur, sans calcul de dommages | Kiseitai |
| Magies/Pièges déguisés en Monstres Normaux sans Attribut, Type ni Niveau (`null` / 0), Invoqués (réponse possible) et montrés à l'adversaire, puis mélangés : nouveaux identifiants, l'adversaire ne peut pas suivre les cartes (`FidGapsDTest`) | Magical Hats |

Corrigé en chemin : Relinquished retient le montant des dommages à l'activation ; un Équipement dont le monstre
retourne dans le Deck ne fait plus planter le duel.

Écarts connus de PSV :

- **Parasite Paracide** : face recto dans le Deck adverse, montrée aux deux joueurs quand elle est sur le dessus
  (`shuffleFaceUpIntoDeckOf`, EDOPro : `ReverseInDeck`) ; son Invocation passe par un effet déclenché auquel on peut répondre, comme EDOPro.
- **Prohibition** : choix conforme — un monstre déjà sur le Terrain puis envoyé au Cimetière ne peut plus y activer
  d'effet portant ce nom (EDOPro : seules les cartes restées sur le Terrain depuis l'activation échappent à l'interdiction).

# Labyrinth of Nightmare (LON) — audit du 2026-12-01 (étape 24c)

Toutes les cartes à effet ont un script (`LonScriptCoverageTest`) et des tests (`LonBatchATest` à `LonBatchETest`).
50 duels de bots avec les 5 extensions passent sans erreur moteur (essai plus long : 3000 duels).

| Règle particulière | Cartes testées |
|---|---|
| Réponse à une Invocation faite par un effet | Torrential Tribute |
| Attaque annulée (elle reste utilisée) ; autre attaquant à la place | Magic Cylinder, Dark Spirit of the Silent |
| Sacrifices interdits partout (Invocation, Rituel, coût, effet) | Mask of Restrict |
| Effets des monstres FLIP / des Équipements annulés (l'Équipement reste attaché) | Royal Command, The Emperor's Holiday |
| Invocation en bannissant des cartes de son Cimetière, choisies par le joueur | Soul of Purity and Light, The Rock Spirit, Dark Necrofear (Spirit of Flames, Aqua Spirit et Garuda : même code) |
| Bonus seulement pendant une Battle Phase précise | Spirit of Flames, The Rock Spirit, Soul of Purity and Light |
| Matériels d'une Invocation Fusion retenus | Supply, De-Fusion |
| Interdictions d'Invoquer (la Pose reste possible) | The Last Warrior, Jowgen, Jam Breeding Machine |
| Monstre devenu Équipement qui prend le contrôle, rendu quand l'Équipement part | Dark Necrofear |
| Impossible à annuler | Spiritualism |
| Cartes liées : détruites (ou envoyées, sans destruction) quand leur lien disparaît | Mask of Dispel, Tornado Wall, Destiny Board |
| Victoire spéciale, messages placés dans l'ordre | Destiny Board et les 4 Spirit Messages |
| Attribut / Type modifié pour les autres effets | Scroll of Bewitchment, Dragonic Attack |
| Jetons : disparaissent en quittant le Terrain, jamais face verso | Jam Breeding Machine |
| Effet d'une carte adverse utilisable par le joueur du tour | Fusion Gate |
| Activation forcée d'un Piège, même Posé ce tour-ci | Bait Doll |

Corrigé en chemin : un déclencheur obligatoire dont la seule cible a disparu avant d'être placé bloquait le duel ; une
défausse au hasard payée comme coût ne compte plus comme un effet.

Écarts connus de LON : aucun. **Ekibyo Drakmord** corrigé le 2026-12-09 : les End Phases du contrôleur ACTUEL du
monstre équipé sont comptées une à une (changement de contrôle et tour sauté suivis, comme EDOPro) ; tours restants
affichés aux deux joueurs (☠2, ☠1).

Choix conformes (référence EDOPro relue) :

- **The Emperor's Holiday** : une Carte d'Équipement activée pendant qu'elle est face recto voit son effet annulé et va
  au Cimetière (EDOPro : `NegateEffect` de l'activation d'un Équipement).
- **Jam Defender** : activée pendant une attaque, elle ne protège qu'à partir de l'attaque suivante (déclencheur sur la
  déclaration d'attaque).
- **Blind Destruction** : seuls les monstres face recto sont concernés.

Corrigé le 2026-12-09 (priorité 1) : `FidelityGapsTest`, `ReportedLonCardsTest`.

- **Cartes d'Équipement réservées à un Type** (les 15 de LOB, Paralyzing Potion, Germ Infection, 7 Completed ; Murasame
  Blade et Cestus of Dagla l'étaient déjà) : détruites par la règle dès que le monstre équipé n'a plus le bon Type
  (`LobScripts.equipOnlyTo`).

# Legacy of Darkness (LOD) — terminée (étape 24d)

Lot A (24d-2, Magies) : 23 Magies scriptées et testées avec les vraies données (`LodBatchATest`, 41 scénarios ;
`LodEngineRulesTest` pour les règles ajoutées au moteur ; `WireDuelTest` pour le réseau). Spiritual Energy Settle
Machine est reportée aux monstres Spirit (24d-4/5).

| Règle particulière | Cartes testées |
|---|---|
| Plusieurs effets au choix à l'activation : un bouton par effet, libellé traduit | Dragon's Gunfire |
| Pas détruit par un effet qui le CIBLE (un effet qui ne cible pas le détruit) | Heart of Clear Water |
| Compteur qui remplace une destruction par effet, visible des deux joueurs | Magic Reflector |
| « A un effet qui annule les Pièges » = effet de type Jinzo actif (face recto, non annulé) | Double Snare |
| Effets différés à la fin de la Battle Phase / à l'End Phase de CE tour, sans chaîne | After the Struggle, Super Rejuvenation |
| Monstres passés par un calcul des dommages (attaquant et cible) | After the Struggle |
| Sacrifices et défausses du tour par Type (Type au moment du Sacrifice, Type imprimé pour une défausse) | Super Rejuvenation |
| Lancer de pièce rejoué à l'identique ; relancer toutes les pièces d'un lancer, une fois par tour | Second Coin Toss, Barrel Dragon |
| Nom toujours traité comme « Umi » | A Legendary Ocean (The Legendary Fisherman) |
| Niveau réduit en main et sur le Terrain : Sacrifices de l'Invocation Normale, Niveau envoyé au client | A Legendary Ocean |
| Decks retournés : ordre inversé, dessus visible par tous, remis à l'endroit si la carte part ou est annulée | Convulsion of Nature |
| Chaque joueur choisit son monstre, contrôle échangé pour de bon, positions bloquées ce tour-ci | Creature Swap |
| Équipement réservé à un Type : détruit si le monstre change de Type | Fusion Sword Murasame Blade |

Écarts connus (LOD, lot A) :

- **Spring of Rebirth** : choix conforme — détruite par le même effet qui renvoie un monstre (A Wingbeat of Giant
  Dragon), elle ne se déclenche pas : elle n'est plus sur le Terrain (EDOPro : déclencheur limité à la zone Magie/Piège).

Lot B (24d-3, Pièges) : 18 Pièges scriptés et testés (`LodBatchBTest`, 35 scénarios ; `LodEngineRulesTest`). Reportés :
Spirit's Invitation (monstres Spirit, 24d-4/5). Royal Oppression et Last Turn faits ensuite (24d-3b).

| Règle particulière | Cartes testées |
|---|---|
| 500 par monstre envoyé du Terrain au Cimetière, au propriétaire, un seul déclenchement par envoi simultané | Fatal Abacus |
| LP payés pendant VOTRE dernier tour (pas pendant celui de l'adversaire), moitié arrondie au supérieur | Life Absorbing Machine |
| Chaque joueur bannit un monstre de SON Cimetière (texte actuel / EDOPro), joueur du tour d'abord ; Démon face recto requis | Soul Demolition |
| Répond à un Piège dont une cible est un Dragon face recto (pas une Magie) ; coût : défausse | The Dragon's Bead |
| Perce-défense pour vos Dragons seulement | Dragon's Rage |
| Tout gain de LP adverse devient des dommages (Snatch Steal, Nutrient Z compris), pas les vôtres | Bad Reaction to Simochi |
| Carte aléatoire choisie, type annoncé, carte montrée aux deux joueurs ; seulement votre Standby Phase | Ominous Fortunetelling |
| Montant payé choisi par centaines (au plus vos LP, la plus haute ATK/DEF de la cible, 5000) ; Damage Step seulement | Bark of Dark Ruler |
| Retourné face verso : bonus perdus, Équipements détruits, attaque arrêtée, Invocation Flip possible ensuite | Ready for Intercepting |
| « Ce tour-ci » : ni attaque sur un monstre face verso ni attaque directe à cause d'eux ; fini au tour suivant | A Feint Plan |
| ATK du Dragon Sacrifié (face verso possible) contre la DEF des monstres face recto des deux camps | Burst Breath |
| Piège qui s'équipe et reste ; détruit par un effet → détruit 1 carte ; détruit par la règle → rien | Blast with Chain |
| Invocation Normale, Flip ou Spéciale adverse ; monstres retenus à l'activation, détruits puis bannis | Bottomless Trap Hole |
| Dommages de combat prévus ≥ 2000 pendant le calcul des dommages | Nutrient Z |
| Pioche normale de la Draw Phase seulement (pas une pioche d'effet) ; la carte piochée est défaussée | Drop Off |
| Les deux issues du lancer ; tout le Cimetière adverse (monstres ou non) ; Spirit Elimination adverse respectée | Fiend Comedian |
| Bubble Crash compte pour son contrôleur mais ne peut pas être choisie ; vous choisissez d'abord | Bubble Crash |
| Effet rapide utilisable par LES DEUX joueurs (800 LP payés par celui qui l'utilise) ; annule une Invocation Spéciale (procédure) ou un effet déclaré « Invoque Spécialement » ; activable directement en réponse | Royal Oppression |
| Tout le reste au Cimetière (mains comprises), monstre du Deck choisi par l'adversaire, combat immédiat sans dommages, victoire / match nul au début de l'End Phase | Last Turn |

Écarts connus (LOD, lot B) — **Fatal Abacus** corrigé le 2026-12-09 (effet continu sans chaîne, un montant par
propriétaire pour un envoi simultané, comme EDOPro ; `FidelityGapsTest`) ; **The Dragon's Bead** aussi : l'EFFET du Piège
est annulé (pas son activation), puis le Piège détruit (EDOPro : `NegateEffect`) :

- **Last Turn** : le combat a lieu sans fenêtre de réponse (EDOPro : `ForceAttack`, vraie attaque ; personne n'a plus de
  carte en main ni sur le Terrain, hormis les deux monstres).


Lot C (24d-4, Spirits, FLIP et 19 monstres à effet) : `LodBatchCTest` (35 scénarios), `LodEngineRulesTest`.

| Règle particulière | Cartes testées |
|---|---|
| Spirit : jamais Invoqué Spécialement ; retour en main à l'End Phase du tour d'Invocation Normale / Flip ou de retournement face recto ; un monstre Posé reste | Yata-Garasu |
| Les Spirits restent ; défausse ou destruction à votre End Phase ; quand elle quitte le Terrain, les Spirits face recto retournent en main | Spiritual Energy Settle Machine |
| Votre Spirit retourne en main → 1 monstre adverse en main ; 500 LP à chaque Standby Phase | Spirit's Invitation |
| 2e cible seulement avec un Guerrier face recto ; 1re au-dessus du Deck, 2e en main | Mysterious Guard |
| Contrôle d'un Dragon / Démon adverse jusqu'à l'End Phase | Dragon Manipulator, Shadow Tamer |
| Mains, Terrains et Cimetières mélangés dans les Decks, 5 cartes piochées chacun | Fiber Jar |
| Pas d'Invocation Spéciale depuis le Cimetière ; effets des monstres détruits au combat par vos Démons annulés (Sangan) | Dark Ruler Ha Des |
| Monstres détruits au combat bannis | Lesser Fiend |
| FLIP annulé d'un monstre retourné par l'attaque et détruit, seulement avec un autre Démon | Twin-Headed Wolf |
| Contrôle pour de bon des monstres adverses face recto de Niveau 3 ou moins | Possessed Dark Soul |
| +700 ATK/DEF à un Démon face recto (perdu s'il est retourné face verso) | Winged Minion |
| Sacrifié pour l'Invocation Sacrifice d'un Démon → un autre exemplaire depuis le Deck | Skull Knight #2 |
| Change la position d'un monstre face recto quand il est Invoqué | Ryu-Kishin Clown |
| Magie qui le cible annulée et détruite ; recherche AU LIEU de la pioche normale (avant la pioche) | Freed the Matchless General |
| Sacrifie un AUTRE Guerrier ; DEF ≤ son ATK | Throwstone Unit |
| L'adversaire ne peut pas attaquer vos autres Guerriers ; Invocation Spéciale d'un Niveau 4 ou moins de la main | Marauding Captain |
| Magie qui cible votre Guerrier annulée et détruite | Frontier Wiseman |
| +1000 ATK contre le Type déclaré, seulement pendant le calcul des dommages | The Hunter with 7 Weapons |
| 2e attaque si l'adversaire a encore un monstre ; Piège qui le cible annulé et détruit ; ressuscité contre 1 Dragon Sacrifié | Tyrant Dragon |
| Perce-défense puis passe en défense à la fin du Damage Step | Spear Dragon |
| Défausse d'un Dragon : +1000 ATK/DEF jusqu'à la fin de la Battle Phase | Spirit Ryu |
| Pas d'Invocation (ni de Pose) Normale si vous contrôlez un monstre ; attaque seulement avec un autre Dragon | Cave Dragon |

Écarts connus (LOD, lot C) :

- **Tyrant Dragon** : un effet qui modifie le duel avant de le ressusciter doit appeler `ctx.prepareSpecialSummon(cible, joueur)`
  avant la modification (fait : The Creator) ; sinon le Dragon Sacrifié est le premier de la liste.

Lot D (24d-5, 19 derniers monstres) : `LodBatchDTest` (19 scénarios), `LodEngineRulesTest`.

| Règle particulière | Cartes testées |
|---|---|
| Défausse en Main Phase 1 : 2 attaques ce tour-ci | Gray Wing |
| Détruit au combat → un autre exemplaire depuis le Deck | Troop Dragon |
| Renvoyée face recto du Terrain dans le Deck → Niveau 3 ou moins depuis le Deck | Serpentine Princess |
| Le joueur de Patrician choisit la cible de chaque attaque adverse (parmi les monstres attaquables) | Patrician of Darkness |
| Détruit dès que vous contrôlez un monstre face recto non-LUMIÈRE | Thunder Nyan Nyan |
| Invoquée en choisissant une Gradius face recto (qui reste) ; ATK/DEF = celles de la Gradius ; détruite si elle part | Gradius' Option |
| Envoie un Équipement équipé à elle : 500 dommages | Woodland Sprite |
| Perce-défense ; dommages de combat → pioche 1 | Airknight Parshath |
| End Phase du tour où il a été détruit sur le Terrain : revient à 1000/1000, une fois par Duel | Twin-Headed Behemoth |
| 2000 LP pendant le calcul des dommages : +3000 ATK pour ce calcul seulement, une fois par combat | Injection Fairy Lily |
| Attaque directe | Inaba White Rabbit |
| Dommages de combat divisés par 2 | Susa Soldier |
| Pioche jusqu'à 5 cartes | Yamata Dragon |
| Gagne les dommages infligés | Fushi No Tori |
| Saute la prochaine Battle Phase adverse | Great Long Nose |
| Attaque chaque monstre adverse une fois, pas d'attaque directe ensuite | Asura Priest |
| Change la position d'un monstre adverse (optionnel, cible) quand il est Invoqué Normalement ou retourné | Otohime |
| Au début de la prochaine Draw Phase adverse, avant la pioche : toute la main défaussée (sans chaîne) | Hino-Kagu-Tsuchi |
| Au début de votre prochaine Draw Phase : regarde la carte du dessus, la laisse ou la met en dessous (sans chaîne, deux questions posées hors maillon : `beforeNextDraw` + `runPreDrawHooks` ; acquis même si la carte part) | Maharaghi |

Bilan LOD (24d-6) : toutes les cartes à effet ont un script (`LodScriptCoverageTest`) ; chaque script reprend le texte
de la carte en commentaire, et les tableaux ci-dessus listent ce qui est vérifié par un scénario. 50 duels de bots avec
les 6 extensions et 1 550 duels aléatoires (fuzz) sans anomalie.
# Pharaonic Guardian (PGD) — terminée (étape 24e)

Bilan (24e-6) : les 101 cartes à effet de PGD ont un script (`PgdScriptCoverageTest`) ; PGD n'est donc plus verrouillée
par `SetCompleteness` et se débloque à sa date comme les autres extensions. Chaque script reprend le texte de la carte
en commentaire ; les tableaux ci-dessous listent ce qui est vérifié par un scénario `RealDuel` (`PgdBatchATest` à
`PgdBatchDBisTest`, 140 scénarios). 50 duels de bots avec les 7 extensions et 1 200 duels aléatoires (fuzz : decks PGD
et toutes cartes) se jouent sans anomalie ; le fuzz vérifie aussi les catégories déclarées (Invocation Spéciale,
dommages, défausse). Liste de cartes interdites conseillée : `docs/banlists/recommandee.md` (reprise dans la config par
défaut du serveur).

Lot A (24e-2, les 23 Magies) : `PgdBatchATest` (27 scénarios). Mécaniques ajoutées : règle Necrovalley (aucun effet ne
cible, déplace ni bannit une carte du Cimetière), limite de main par joueur (Hieroglyph Lithograph), échange de LP
(Reversal Quiz), restrictions flottantes jusqu'à un tour donné (Timidity), « peut être Invoqué Normalement / Posé »
(Reasoning).

Lot B (24e-3, les 25 Pièges) : `PgdBatchBTest` (41 scénarios).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Catégorie « effet qui inflige des dommages » (`inflictsDamage`, et `recoversLp` pour un gain de LP inversé par Bad Reaction to Simochi), déclarée par les scripts et vérifiée par le fuzz | Barrel Behind the Door, Trap of Board Eraser (+ toutes les cartes de LOB à PGD qui infligent des dommages ou font gagner des LP) |
| Dommages d'un maillon renvoyés à l'adversaire / annulés pour un joueur | Barrel Behind the Door, Trap of Board Eraser |
| Catégorie « effet qui détruit ses cibles » (`destroysTargets`) | Curse of Royal (MST, Dust Tornado, Remove Trap, Stamping Destruction, Nobleman of Extermination, Gust, Driving Snow, Bait Doll, Raigeki Break) |
| Comptes de tours avançables d'un tour (choix s'il y en a plusieurs) | Pyro Clock of Destiny (Swords of Revealing Light, Lightforce Sword, Steel Scorpion) |
| Plusieurs Draw Phases sautées d'affilée | Reckless Greed |
| Invocations Normales comptées par joueur ; Invocation Normale interdite (Pose permise) | Narrow Pass |
| Ni Invocation Normale, ni Pose, ni Invocation Spéciale pendant le prochain tour d'un joueur (Invocation Flip permise) | Non Aggression Area |
| Type changé jusqu'à la fin du tour (perdu face verso / hors du Terrain) | D. Tribe |
| Activation et effet non affectés par Necrovalley | Rite of Spirit |
| Carte remise face recto dans le Deck, effet quand elle est piochée | Pharaoh's Treasure |
| « Quand cette carte face verso est détruite et envoyée au Cimetière » | Statue of the Wicked (Jeton Wicked), Dark Coffin |

Choix suivant la référence EDOPro (cas limites) :

- **Barrel Behind the Door / Trap of Board Eraser** : répondent à un effet de monstre ou à l'activation d'une Magie /
  d'un Piège, pas à l'effet d'une Magie / d'un Piège déjà face recto (Coffin Seller, Dark Room of Nightmare…). Contre
  Ring of Destruction, Barrel renvoie les dommages qui vous visent : le joueur de Ring subit les deux.
- **Curse of Royal** : une Magie / un Piège qui cible exactement 1 Magie / Piège sur le Terrain pour le détruire.
- **Ordeal of a Traveler** : effet obligatoire (pas de « you can ») ; rien si votre main est vide.
- **Narrow Pass** : compte les Invocations Normales (par Sacrifice comprises) faites après sa résolution ; les Poses
  ne comptent pas et restent permises.
- **Needle Wall** : la zone n compte depuis votre droite, c'est-à-dire la n-ième zone de l'adversaire depuis sa gauche.
- **Pyro Clock of Destiny** : ne s'active que s'il y a un compte de tours en cours (Swords of Revealing Light,
  Lightforce Sword, Steel Scorpion) ; un compte qui arrive au bout s'applique tout de suite.
- **D. Tribe** : les monstres face recto au moment de la résolution.

Lot C (24e-4, les 8 monstres FLIP et 17 monstres à effet) : `PgdBatchCTest` (28 scénarios).

| Règle particulière | Cartes testées |
|---|---|
| Contrôle jusqu'à la fin du tour + attaque directe du monstre pris | Jowls of Dark Demise |
| Un dé par joueur, relancés en cas d'égalité ; 6000 si le gagnant a fait 6 | Dice Jar |
| Carte du Deck mise au-dessus, ou ajoutée à la main sous Necrovalley | A Cat of Ill Omen, An Owl of Luck |
| Effet « détruit au combat » posé sur un Jeton, sans chaîne | Cobra Jar |
| Monstres de 1400 ATK ou moins Invoqués (Normale / Spéciale), retenus à l'activation ; Wanghu Invoqué en même temps ne les voit pas | King Tiger Wanghu |
| Main Phase 1 sautée : Battle Phase directement (End Phase au 1er tour) | Timeater |
| Comparaison ATK ≥ 1900 continue (bonus compris) | Gora Turtle |
| Début du Damage Step contre un monstre face verso en défense | Sasuke Samurai |
| Spirit (retour en main) + destruction des autres monstres face recto | Dark Dust Spirit |
| Retourné face verso 1 fois par tour ; bonus de retournement après le calcul des dommages s'il est attaqué | Royal Keeper, Swarm of Scarabs, Swarm of Locusts, Guardian Sphinx, Giant Axe Mummy, 8-Claws Scorpion |
| Effet « Invoqué par Flip » ≠ retourné par une attaque | Swarm of Scarabs |
| Attaquant plus faible détruit seulement si la cible était face verso au moment de l'attaque | Giant Axe Mummy |
| ATK = 2400 pendant le calcul des dommages contre un monstre face verso | 8-Claws Scorpion |
| L'adversaire choisit la Magie de son Deck (montrée aux deux joueurs) | Dark Scorpion Burglars |

Écarts connus (PGD, lot C) :

- **Cobra Jar** : choix conforme — les 500 dommages s'appliquent sans chaîne (comme la référence EDOPro).
Lot C' (24e-4-bis, les cartes qui demandaient une mécanique nouvelle) : `PgdBatchCBisTest` (15 scénarios).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Terrain traité comme « Umi » tant qu'aucune Magie de Terrain n'est face recto, sans le bonus d'Umi (`EffectContext.umiOnField`, utilisé par toutes les cartes qui parlent d'« Umi ») | Maiden of the Aqua (Tornado Wall, Deepsea Warrior, The Legendary Fisherman) |
| Observateur d'événements sans chaîne (`EffectDefinition.listener`), compteurs perdus si la carte quitte le Terrain ou est retournée face verso | Mucus Yolk, Great Dezard |
| Invocation par Sacrifice avec 3 monstres au lieu de 2 ; nombre de Sacrifices retenu (interface : 2 ou 3 au choix) | Moisture Creature |
| Monstres face verso mélangés entre leurs zones, nouveaux identifiants (l'adversaire ne peut pas les suivre) | Wandering Mummy |
| « Must be Special Summoned by … » : jamais Invoqué Spécialement autrement, même après (pas de résurrection) | Fushioh Richie (par Great Dezard) |
| Maillon obligatoire qui annule et détruit une Magie / un Piège qui le cible (`PgdScripts.negatesCardsTargetingIt`) ; Great Dezard dès 1 victoire au combat | Great Dezard, Fushioh Richie |

Écarts connus (PGD, lot C') — **Mucus Yolk** corrigé le 2026-12-09 : la hausse d'ATK passe par un déclencheur
obligatoire de votre Standby Phase (chaîne), comme EDOPro ; `FidelityGapsTest` :

- **Wandering Mummy** : choix conforme — les monstres sont mélangés au hasard (EDOPro : `ShuffleSetCard`).
Lot D (24e-5, 15 monstres à effet) : `PgdBatchDTest` (16 scénarios).

| Règle particulière | Cartes testées |
|---|---|
| Dommages de combat infligés → au choix : 1 carte au hasard défaussée ou 2 cartes du Deck au Cimetière | Don Zaloog |
| « If this card is Summoned » : Normale, par Sacrifice, Flip ou Spéciale, pas une Pose | Dark Jeroid, Gravekeeper's Curse, Byser Shock |
| Détruit au combat → détruit une cible / le monstre qui l'a détruit | Newdoria, Yomi Ship |
| Au Cimetière parce que détruit au combat (retenu par le moteur, avec la position pendant le combat) : à chaque fin de Battle Phase adverse | Helpoemer |
| Victime du combat remise sur le Deck ; seulement si elle était en Attaque face recto | Mystical Knight of Jackal, Winged Sage Falcos |
| Coût : Sacrifier un « Gravekeeper's » autre que Cannonholder | Gravekeeper's Cannonholder |
| Déclaration d'attaque sous Necrovalley | Gravekeeper's Assailant |
| Effet rapide depuis la main (défausse) : « Gravekeeper's » indestructibles au combat ce tour-ci | Charm of Shabti |
| Perce-défense, attaque directe, Flip qui pioche | Gravekeeper's Spear Soldier, Nightmare Horse, Des Lacooda |

Écarts connus (PGD, lot D) : aucun. **Don Zaloog** corrigé le 2026-12-09 : l'effet est choisi à l'activation, parmi ceux
qui peuvent faire quelque chose, et montré à l'adversaire (EDOPro : `SelectEffect`) ; `FidelityGapsTest`.
Lot D' (24e-5-bis, 7 monstres à mécanique nouvelle) : `PgdBatchDBisTest` (13 scénarios).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Dommages de combat infligés traités comme des dommages d'effet (`BATTLE_DAMAGE_IS_EFFECT_DAMAGE`) : déclenchent Dark Room of Nightmare, pas les effets « inflige des dommages de combat » | Gravekeeper's Vassal |
| Catégorie « effet qui fait défausser » (`makesDiscard`), déclarée par toutes les cartes de LOB à PGD qui font défausser à leur résolution et vérifiée par le fuzz | Gravekeeper's Watcher (Confiscation, Delinquent Duo, White Magical Hat, Robbin' Goblin, Hiro's Shadow Scout, The Cheerful Coffin, Smoke Grenade of the Thief, The Secret of the Bandit, Drop Off, Fengsheng Mirror, Spiritual Energy Settle Machine, Hino-Kagu-Tsuchi, Magic Drain, Forced Requisition, Trap of Board Eraser, Dark Coffin, Mirage of Nightmare, Royal Tribute, Don Zaloog, Helpoemer, Spirit Reaper) |
| « Vous ne pouvez contrôler qu'1 X face recto » : Invocation / Invocation Flip / Invocation Spéciale refusées, un 2e exemplaire retourné face recto est détruit (la Pose reste permise) | Gravekeeper's Chief |
| Cimetière du contrôleur insensible à Necrovalley (celui de l'adversaire reste protégé) | Gravekeeper's Chief |
| Carte Posée regardée par son seul joueur (`selectRevealed`), remise face verso | A Man with Wdjat, Cobraman Sakuzy |
| Détruit après la résolution d'un effet qui le ciblait face recto (sans chaîne) | Spirit Reaper |
| Procédure depuis la main vers le Terrain ADVERSE en Sacrifiant 2 monstres adverses ; pas d'Invocation Normale ce tour-là (ni avant) ; l'écran propose les monstres adverses | Lava Golem |

Choix faits sans pouvoir relire la référence EDOPro (non accessible pendant cette exécution) :

- **Gravekeeper's Watcher** : répond à l'activation d'une carte Magie / Piège ou d'un effet de monstre de l'adversaire
  qui fait défausser N'IMPORTE QUEL joueur (y compris lui-même : Cheerful Coffin) ; pas à l'effet d'une Magie / d'un
  Piège déjà face recto.
- **A Man with Wdjat** : le texte « select » cible (règle des anciens textes) ; rien ne se passe sans carte Posée adverse.
- **Spirit Reaper** : retourné face verso par l'effet qui le ciblait (Book of Moon), il n'est pas détruit.

# Magician's Force (MFC) — terminée (étape 24f)

Bilan (24f-7) : les cartes à effet de MFC ont toutes un script (`MfcScriptCoverageTest`) ; MFC n'est donc plus
verrouillée par `SetCompleteness` et se débloque à sa date comme les autres extensions. Scripts : `MfcScripts` (texte de
la carte en commentaire) ; scripts de référence EDOPro relus pour les cas limites, jamais copiés. 50 duels de bots avec
les 8 extensions (`LobDataAndBotTest.fiftyBotDuelsWithMfcRunWithoutEngineErrors`) et les fuzz ciblés (Unions, compteurs
de Magie, lot E : 100 duels chacun) se jouent sans anomalie. Liste de cartes interdites conseillée :
`docs/banlists/recommandee.md` (reprise dans la config par défaut du serveur).

Lot A (24f-2, 19 Magies + White Dragon Ritual et Paladin of White Dragon) : `MfcBatchATest` (23 scénarios `RealDuel`).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Niveau −2 (minimum 1) pour le monstre équipé (`LEVEL_MINUS_TWO`) | Demotion |
| Aucun autre monstre (Terrain, Cimetières, bannis face recto, des deux joueurs) ne peut être ciblé par les effets de l'adversaire du contrôleur de la carte, tant qu'il contrôle le monstre équipé (`CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT`, référence EDOPro) | Metalsilver Armor |
| Attaquant adverse détruit à la fin du Damage Step, sans chaîne, si la DEF du monstre attaqué en Défense est supérieure à son ATK (`DESTROYS_WEAKER_ATTACKERS`) | Continuous Destruction Punch |
| Annuler l'EFFET d'un maillon sans annuler son activation (`EffectContext.negateEffect`) : la carte va au Cimetière normalement | Jar Robber |
| Remettre les cartes du dessus du Deck dans un ordre choisi, sans les faire changer de zone (`EffectContext.reorderDeckTop`) | Spellbook Organization |
| Choix de l'effet à l'activation : un bouton par effet (deux effets d'activation sur la même carte) | Poison of the Old Man |

| Règle particulière | Cartes testées |
|---|---|
| Monstre non détruit au combat si les ATK des deux monstres sont égales (référence EDOPro : quelle que soit sa position) | Kishido Spirit |
| Standby Phases de son contrôleur comptées sans chaîne depuis l'activation ; coût : envoyer la carte au Cimetière ; inutilisable avant la 1re | Wave-Motion Cannon |
| Effet d'Ignition répétable, coût : Sacrifier 1 monstre | Mass Driver |
| Déclencheur optionnel 1 fois par tour, coût 100 LP, carte du dessus du Deck adverse montrée à vous seul | Senri Eye |
| Monstre de l'adversaire Invoqué en Attaque de votre côté, équipé ; détruit quand la carte quitte le Terrain (déclencheur obligatoire, comme Premature Burial) ; la carte ne peut pas être déplacée sur un autre monstre | Autonomous Action Unit |
| Les attaques adverses doivent viser le monstre équipé (ni un autre monstre, ni directement) | Raregold Armor |
| +400 ATK, dommages perçants ; banni quand la carte quitte le Terrain (le monstre qu'elle équipe à ce moment, même si elle a été déplacée) | Big Bang Shot |
| Chaque joueur choisit la carte qu'il révèle ; Magie / Piège = Niveau 0 ; égalité : rien | Ante |
| Coût : défausser 1 carte ; cible face recto bannie | Dark Core |
| Sacrifice (zone principale libérée si le Terrain est plein), monstre de Niveau 7 Invocable Normalement, sans attaque ce tour-ci | Tribute Doll |
| ATK d'origine échangées jusqu'à la fin du tour (1 « Amazoness » à vous + 1 monstre adverse face recto) | Amazoness Spellcaster |
| 1 seule activation par tour (même annulée) | Gather Your Mind |
| Depuis le Deck ou le Cimetière ; sous Necrovalley, seulement le Deck | Emblem of Dragon Destroyer |
| Seulement en réponse à l'activation de Pot of Greed | Jar Robber |
| Rituel (Niveaux ≥ 4) ; détruit un monstre face verso en Défense qu'il attaque au début du Damage Step ; se Sacrifie pour Invoquer un Blue-Eyes de la main ou du Deck, et aucun « Blue-Eyes White Dragon » du Terrain ne peut attaquer ce tour-ci (même si l'Invocation échoue, référence EDOPro) | White Dragon Ritual, Paladin of White Dragon |

Choix et écarts connus (MFC, lot A) :

- **Autonomous Action Unit** : choix conforme — si le monstre est retourné face verso, il n'est plus considéré comme le
  même (il ne sera pas détruit quand la carte quittera le Terrain) : le cœur d'EDOPro (`clear_card_target` à la remise
  face verso) coupe aussi le lien.

Lot A' (24f-2-bis, Kaiser Colosseum, Double Spell, Diffusion Wave-Motion) : `MfcBatchABisTest` (13 scénarios `RealDuel`).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Nombre de monstres de l'adversaire limité à celui du contrôleur de la carte (s'il en a au moins 1) : `PlayerState.roomForMonster` / `freeMonsterZone`, vérifié par l'Invocation Normale / la Pose (Sacrifices comptés), l'Invocation Spéciale (effets, procédures, Extra Deck, Jetons, Pendule) et Magical Hats ; les monstres déjà là restent (`LIMITS_OPPONENT_MONSTERS`) | Kaiser Colosseum |
| Magie du Cimetière adverse utilisée comme la sienne (`EffectContext.canUseAsOwnSpell` / `useAsOwnSpell`) : effet (un bouton par effet), cibles et coût choisis à la résolution, carte placée de votre côté du Terrain, puis son effet se résout juste après le maillon, sans nouvelle chaîne ; elle va ensuite au Cimetière de son propriétaire (ou reste, si c'est une Magie Continue / d'Équipement / de Terrain) | Double Spell |
| Attaque obligatoire (`MUST_ATTACK`) : tant que le monstre a une cible, « Phase suivante » demande la cible de l'attaque au lieu de finir la Battle Phase ; sans monstre attaquable, l'attaque directe est déclarée (EDOPro) | Diffusion Wave-Motion |

| Règle particulière | Cartes testées |
|---|---|
| Prendre le contrôle d'un monstre n'est pas limité, ni un monstre que le contrôleur de la carte place chez l'adversaire (Lava Golem) — référence EDOPro | Kaiser Colosseum |
| Seulement une Magie dont l'activation serait possible maintenant (condition, coût, cibles ; une zone libre de plus que la sienne pour une Magie Continue / d'Équipement) ; coût : défausser 1 Magie | Double Spell |
| Les autres monstres ne peuvent pas attaquer ; le Magicien attaque chaque monstre adverse une fois ; les effets des monstres qu'il détruit ne s'activent pas et sont annulés | Diffusion Wave-Motion |

Choix et écarts connus (MFC, lot A') :

- **Double Spell** : faute de zone Magie-Piège libre, une Magie Normale / Jeu-Rapide / Rituelle s'applique depuis le
  Cimetière adverse (comme EDOPro) ; le « 1 par tour » éventuel de la Magie copiée n'est pas compté.

My Body as a Shield (24f-2-ter) : `MfcBatchATerTest` (6 scénarios `RealDuel`).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Catégorie « effet qui détruirait un monstre du Terrain » (`threatensMonsters`, `EffectContext.threatensMonsters(link)`), déclarée par toutes les cartes de LOB à MFC qui détruisent un monstre et vérifiée par le fuzz (un maillon qui détruit un monstre du Terrain doit la déclarer ; pas les monstres détruits par leur propre règle). Trois formes : des monstres non ciblés s'il y en a (Dark Hole, Mirror Force, Time Wizard…), un monstre parmi les cibles (Raigeki Break, Blast with Chain, Man-Eater Bug…), ou l'annulation qui détruit un monstre (Solemn Judgment, Horn of Heaven, Royal Oppression, Gravekeeper's Watcher, My Body as a Shield) | My Body as a Shield (et 68 effets déclarés) |

| Règle particulière | Cartes testées |
|---|---|
| Seulement contre l'activation d'une Magie / d'un Piège ou un effet de monstre de l'adversaire (pas l'effet d'une carte déjà face recto) ; coût 1500 LP ; la carte annulée est détruite, monstre compris (effet FLIP de Man-Eater Bug) ; Raigeki Break ne l'ouvre que s'il vise un monstre | My Body as a Shield |

Toute nouvelle carte qui détruit un monstre doit déclarer `threatensMonsters` (le fuzz le vérifie pour les effets que
les duels aléatoires utilisent).

Lot B (24f-3, 13 Pièges) : `MfcBatchBTest` (23 scénarios `RealDuel`) ; `MfcEngineRulesTest` pour la règle ajoutée au moteur.

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Tour sans Battle Phase (`EffectContext.noBattlePhaseThisTurn`) ; une Battle Phase à sauter (Great Long Nose) reste à sauter | Thunder of Ruler |

| Règle particulière | Cartes testées |
|---|---|
| Deux effets au choix (un bouton par effet) : Magie qui cible exactement 1 monstre du Terrain, ou toute Magie contre l'envoi (pas la défausse) d'1 Magie de la main | Spell Shield Type-8 |
| Seulement pendant votre Main Phase, les 3 « People » face recto ; main adverse envoyée (pas défaussée) et Terrain adverse détruit | Huge Revolution |
| Seulement pendant la Standby Phase adverse | Thunder of Ruler |
| Dommages perçants pour tous vos monstres jusqu'à la fin du tour | Meteorain |
| Après VOTRE Invocation Normale (Sacrifice compris ; ni Pose ni Flip) ; l'adversaire choisit les monstres détruits, nombres comptés à la résolution | Pineapple Blast |
| 200 par carte de la main et du Terrain adverses | Secret Barrel |
| Tour adverse seulement ; Jeton aux Niveau, Type, Attribut, ATK et DEF actuels de la cible ; détruit à l'End Phase | Physical Double |
| Invocation Normale, Flip ou Spéciale adverse ; monstres notés à l'activation, sans cibler | Adhesion Trap Hole |
| Monstre « Amazoness » face recto ; monstres adverses en Attaque face recto sans effet FLIP, −500 ATK, attaque obligatoire ce tour-ci | Amazoness Archers |
| « Amazoness » ciblé renvoyé en main, autre monstre de la main Invoqué Spécialement | Dramatic Rescue |
| Seulement pendant votre tour ; 2 Magies de votre Cimetière mélangées dans le Deck | Hidden Spellbook |
| Toutes les Cartes d'Équipement (Magies, monstres ou Pièges devenus Équipements) | Disarmament |
| Monstres face verso retournés sans effet FLIP, puis 400 LP par Monstre à Effet face recto | The Spell Absorbing Life |

Référence EDOPro relue (`FidGapsCTest`) : **Dramatic Rescue** renvoie TOUS les « Amazoness » ciblés, ne s'active que si un
monstre de la main peut être Invoqué, et n'Invoque que si un monstre est revenu dans la main.

Écarts connus (MFC, lot B) — **Adhesion Trap Hole** corrigé le 2026-12-09 : l'ATK d'origine elle-même est remplacée
(EDOPro : `EFFECT_SET_BASE_ATTACK`, `EffectContext.setOriginalAtk` / `originalAtk`), vue par Amazoness Spellcaster, Shield
& Sword, Karate Man, Megamorph, Ring of Destruction ; une 2e Adhesion Trap Hole divise encore par 2 (`FidelityGapsTest`) :

- **Physical Double** : le Mirage Token est connu du client ; ses Niveau, Type, Attribut, ATK et DEF actuels arrivent par
  `CardView` (`attribute`/`race` effectifs des monstres face recto, aussi DNA Surgery).


Lot B' (24f-3-bis, Rivalry of Warlords et Remove Brainwashing) : `MfcBatchBBisTest` (9 scénarios `RealDuel`) ;
`MfcEngineRulesTest` pour les deux règles ajoutées au moteur.

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Un seul Type de monstre face recto par joueur (`ONE_TYPE_PER_PLAYER`), sans chaîne : les autres sont envoyés au Cimetière (pas détruits) ; le joueur choisit le Type gardé s'il en a plusieurs (joueur du tour d'abord), puis ce Type reste gardé sans nouvelle question ; Invocations face recto d'un autre Type refusées (Normale, Flip, Spéciale, procédures, Pendule), Pose et Invocation Spéciale face verso permises (EDOPro, The Shallow Grave) | Rivalry of Warlords |
| Contrôle des monstres rendu aux propriétaires (`CONTROL_TO_OWNERS`), sans chaîne ; plus aucun changement de contrôle (`EffectContext.controlCanChange`, `Filters.controlCanChange` : Change of Heart, Snatch Steal, Creature Swap, Jowls of Dark Demise, Dragon Manipulator, Shadow Tamer, Possessed Dark Soul, Dark Necrofear, Invader of the Throne, Mushroom Man #2 ne s'activent plus) ; quand la carte disparaît, le contrôle repart au joueur qui l'avait si son effet s'applique encore (Change of Heart avant l'End Phase, Snatch Steal encore là, échange permanent) | Remove Brainwashing |

| Règle particulière | Cartes testées |
|---|---|
| Un monstre retourné face recto par une attaque est envoyé après le calcul des dommages (le combat a lieu) | Rivalry of Warlords |
| Activée en réponse à Change of Heart : le contrôle ne change pas | Remove Brainwashing |
| Effet de contrôle terminé pendant qu'elle s'applique (Snatch Steal détruite) : le monstre reste à son propriétaire | Remove Brainwashing |

Choix faits sans pouvoir relire la référence EDOPro (non accessible pendant cette exécution) :

- **Rivalry of Warlords** : la vérification d'une Invocation se fait avant les Sacrifices (Sacrifier son dernier Guerrier
  ne permet pas d'Invoquer un Dragon) ; un monstre face verso n'a pas de Type connu et reste ; les monstres en trop sont
  envoyés après la résolution de la chaîne, jamais entre le début du Damage Step et le calcul des dommages.
- **Remove Brainwashing** : sans zone libre, le propriétaire choisit les monstres rendus envoyés au Cimetière (EDOPro) ;
  deux Terrains pleins échangent leurs monstres ; un monstre placé chez l'adversaire (Lava Golem) revient à son propriétaire, puis repart quand
  elle disparaît.

Écarts connus (MFC, lot B') : aucun (Rivalry of Warlords et Remove Brainwashing corrigés le 2026-12-09).

Monstres Union (24f-4) : `MfcUnionTest` (12 scénarios `RealDuel`) ; fuzz `randomPlayersWithUnionMonstersNeverBreakTheEngine`
(100 duels avec les Unions de MFC et leurs partenaires).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Union : « Once per turn, you can either » s'équiper à un monstre précis que vous contrôlez (cible) OU se libérer et être Invoquée Spécialement en Attaque face recto ; « once per turn » partagé entre les deux effets, même après le changement de zone (`EffectContext.usedThisTurn`) ; aide `MfcScripts.union(…)` | Y-Dragon Head, Z-Metal Tank, Kiryu, Burning Beast, Freezing Beast, Pitch-Dark Dragon, Zombie Tiger, Second Goblin, Des Dendle, Koitsu |
| Union équipée « par son effet » (`unionEquip`, `isUnionEquipped`, `unionHolder`) : ses effets d'Union (bonus = aura, annulable) ne s'appliquent que dans cet état ; détruite si le monstre quitte le Terrain | toutes |
| Destruction à la place du monstre équipé, sans chaîne : au combat (`DESTROYED_INSTEAD_IN_BATTLE`) ou aussi par un effet (`DESTROYED_INSTEAD`, texte actuel) | Y-Dragon Head, Z-Metal Tank (combat et effet) ; les autres (combat) |
| « 1 monster can only be equipped with 1 Union Monster at a time » (`ONE_UNION_PER_MONSTER`) : une Union de l'ancien texte ne s'équipe pas à un monstre qui a déjà une Union, et aucune autre ne rejoint la sienne ; les Unions au texte actuel (Y-Dragon Head, Z-Metal Tank) peuvent se cumuler | Kiryu, Pitch-Dark Dragon, Z-Metal Tank |
| Boutons « S'équiper » / « Se libérer » dans l'écran de duel (un bouton par effet) | toutes |

| Règle particulière | Cartes testées |
|---|---|
| +400 ATK/DEF ; détruite à la place contre Dark Hole et au combat (les dommages de combat restent) | Y-Dragon Head, Z-Metal Tank |
| « destroyed as a result of battle » : pas contre un effet ; détruite quand Dark Blade quitte le Terrain | Kiryu |
| Sacrifiée (coût) : le monstre équipé peut attaquer directement ce tour-ci (bonus perdu) | Kiryu |
| Dommages perçants du monstre équipé ; Koitsu : +3000 ATK seulement | Pitch-Dark Dragon, Koitsu |
| Dommages de combat infligés à l'adversaire → 1 carte face recto / face verso des zones Magie-Piège ou de Terrain détruite, choisie à la résolution (le texte ne cible pas), une Union équipée comptant comme Magie d'Équipement | Burning Beast, Freezing Beast |
| Le monstre équipé détruit un monstre adverse au combat → 1 carte au hasard défaussée | Zombie Tiger |
| Change la position du monstre équipé, 1 fois par tour | Second Goblin |
| Le monstre équipé détruit un monstre adverse au combat → « Wicked Plant Token » (position au choix) | Des Dendle |
| Invoquée Normalement → Des Dendle de la main (optionnel, peut manquer le moment) | Vampiric Orchis |

Unions (`FidGapsBTest`) : plusieurs Unions qui protègent le même monstre → son contrôleur choisit celle détruite à la place
(`equipSubstitutes`, question avant le calcul de dommages ou au début de la résolution) ; une Union équipée est une « Carte
Magie » pour les filtres (`EffectContext.isSpellCard`, utilisé par `Filters.setOrFaceUpSpell`, Armed Ninja, Mask of Dispel,
Magic Reflector). Question : les Cimetières sont masqués dans `viewFor` du joueur qui répond.

Cartes autour des Unions (24f-4-bis) : `MfcUnionBisTest` (9 scénarios `RealDuel`) ; fuzz Union élargi à ces 4 cartes.
Scripts de référence EDOPro relus.

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Attaquer encore ce tour-ci : autant d'attaques en plus que d'attaques déjà faites, sans cumul avec « attaquer deux fois » (`EffectContext.allowAttackAgain`) | Combination Attack |
| Monstre « approprié » d'une Union = cible correcte de son effet d'Union (`canEquipTo` sur un monstre Union) | Formation Union |

| Règle particulière | Cartes testées |
|---|---|
| Ignition 1 fois par tour, seulement sans Union déjà prise ; cible une Union adverse face recto (contrôle changeable) ; l'Union n'est pas équipée « par son effet » (ni bonus, ni « se libérer ») ; Union Rider parti : l'Union va au Cimetière de son propriétaire | Union Rider |
| 1 fois par tour, Union de Niveau 4 ou moins de la main, face recto en position au choix | Frontline Base |
| Un bouton par effet ; équiper : l'Union et le monstre approprié sont ciblés (dans n'importe quel ordre), l'Union est équipée « par son effet » sans utiliser son « once per turn » ; si les deux peuvent s'équiper l'une à l'autre (Burning / Freezing Beast), le joueur choisit ; libérer : Union équipée ciblée, Invoquée en Attaque | Formation Union |
| Pendant une Battle Phase ; monstre (de l'un ou l'autre Terrain) qui a attaqué et porte une Union équipée « par son effet » ; ses Unions Invoquées Spécialement par leur contrôleur en Attaque ou en Défense ; bonus perdu | Combination Attack |

Compteurs de Magie (24f-5) : `MfcSpellCounterTest` (14 scénarios `RealDuel`) ; fuzz `randomPlayersWithSpellCountersNeverBreakTheEngine`
(100 duels).

| Mécanique ajoutée | Cartes |
|---|---|
| Compteur de Magie montré aux deux joueurs (`shown_spell`), perdu si la carte change de zone ou passe face verso ; maximum par carte (`MfcScripts.SPELL_COUNTER_CAP`) ; seules les cartes face recto qui ont un maximum peuvent en recevoir | toutes |
| « Each time a Spell Card is activated, place 1 Spell Counter … when that Spell resolves » : sans chaîne, carte face recto sur le Terrain à l'activation et à la résolution ; rien si l'activation est annulée ; l'effet d'une Magie déjà face recto ne compte pas (`EffectContext.isSpellCardActivation`) | Skilled White / Dark Magician, Royal Magical Library (max. 3), Magical Marionette (sans maximum) |
| Coût « Remove N Spell Counters on your side of the field » : avec plusieurs cartes, le joueur choisit celles à vider d'abord | Mega Ton Magical Cannon, Anti-Spell, Miracle Restoring (et Armor Exe à la Standby Phase) |
| Détruite quand son dernier compteur est retiré (par n'importe quelle carte) | Pitch-Black Power Stone |

| Règle particulière | Cartes testées |
|---|---|
| Un Piège ou une Magie annulée ne charge pas ; une carte retournée face verso perd ses compteurs | Royal Magical Library, Anti-Spell |
| Sacrifie la carte à 3 compteurs ; Buster Blader / Dark Magician de la main, du Deck ou du Cimetière (pas du Cimetière sous Necrovalley) | Skilled White Magician, Skilled Dark Magician |
| 3 compteurs retirés : pioche 1 | Royal Magical Library |
| +200 / +300 ATK par compteur ; 2 / 1 compteur(s) retirés : détruit un monstre / une Magie-Piège ciblé | Magical Marionette, Breaker the Magical Warrior |
| Invoqué (pas Posé) : 1 compteur sur une carte ciblée qui peut en recevoir ; détruit au combat : Niveau 2 ou moins Magicien du Deck face verso en Défense | Apprentice Magician |
| FLIP : 1 compteur sur chaque carte face recto qui peut en recevoir, des deux côtés | Magical Plant Mandragola |
| Pas d'attaque le tour de son Invocation ; à chaque Standby Phase, retirer 1 compteur de votre côté (au choix) ou être détruit | Armor Exe |
| 10 compteurs retirés : toutes les cartes adverses détruites ; la Magie elle-même charge ensuite | Mega Ton Magical Cannon |
| 3 compteurs à l'activation ; pendant votre tour (effet rapide), 1 fois par tour, passe 1 compteur à une autre carte | Pitch-Black Power Stone |
| Contre l'activation d'une Magie ; 2 compteurs retirés | Anti-Spell |
| Tous les compteurs retirés, des deux côtés (seulement s'il y en a) | Exhausting Spell |
| 2 compteurs retirés ; Dark Magician / Buster Blader du Cimetière ciblé | Miracle Restoring |

Référence EDOPro relue : Armor Exe (retirer un compteur ou être détruite), Breaker (compteur par déclencheur) conformes ;
**Pitch-Black Power Stone** = effet rapide pendant votre tour (Piège Continu), compteur retiré seulement si la cible peut le recevoir (`FidGapsCTest`).

Écarts connus (MFC, compteurs de Magie) :

- Les compteurs de Magie ne sont pas des « cartes » : un effet d'une autre extension qui placerait des compteurs sur une
  carte absente de `SPELL_COUNTER_CAP` devra l'y ajouter.

Lot E (24f-6, 19 monstres à effet et FLIP) : `MfcBatchETest` (17 scénarios `RealDuel`).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Magies non activables et effets des Magies face recto annulés (`NO_SPELLS`) | Spell Canceller |
| Bannir depuis le Cimetière vérifié pour chaque joueur (`canBanishFromGraveyard(joueur)` : Necrovalley, Kycoo) | Dimension Jar |

| Règle particulière | Cartes testées |
|---|---|
| +300 ATK par « Dark Magician » / « Magician of Black Chaos » dans les deux Cimetières | Dark Magician Girl |
| Invoqué Normalement : Zombie Tiger de la main (optionnel) ; dommages d'une attaque directe : 1 carte au hasard défaussée | Decayed Commander |
| A attaqué : en Défense à la fin de la Battle Phase, position bloquée jusqu'à la fin de votre prochain tour | Giant Orc |
| Monstres détruits au combat bannis | D.D. Crazy Beast |
| FLIP : monstre adverse ciblé détruit ; 400 par carte de la main adverse ; 2 monstres adverses + 1 à vous ciblés renvoyés en main | Old Vindictive Magician, Des Koala, Dark Cat with White Tail |
| +100 / +400 ATK par « Amazoness » face recto que vous contrôlez ; 1 seul Amazoness Tiger face recto ; vos autres « Amazoness » face recto ne peuvent pas être attaqués | Amazoness Paladin, Amazoness Tiger |
| À chacune de vos Standby Phases : −500 ATK jusqu'à la fin du tour à un monstre adverse ciblé | Amazoness Blowpiper |
| Attaque seulement seul sur votre Terrain, main vide ; effets des monstres qu'il détruit au combat annulés | Ultimate Obedient Fiend |
| Coût : défausser 1 carte ; Type déclaré, tous les monstres face recto de ce Type détruits | Tribe-Infecting Virus |
| FLIP : cartes du Deck révélées jusqu'à une Magie / un Piège, ajouté à la main, les autres au Cimetière | Magical Merchant |
| FLIP : chaque joueur bannit jusqu'à 3 monstres du Cimetière de l'autre (le contrôleur d'abord) | Dimension Jar |
| Dommages de combat : nom déclaré, main adverse regardée, tous les exemplaires défaussés | Great Phantom Thief |
| Détruit au combat : l'adversaire choisit une Magie de votre Cimetière, placée sur votre Deck | Pixie Knight |
| Dommages de combat : 1 des 2 effets (Magie/Piège ciblé détruit, ou 2 cartes du Deck adverse au Cimetière) | Dark Scorpion - Cliff the Trap Remover |

Choix et écarts connus (MFC, lot E) :

- **Spell Canceller** : sa règle s'arrête quand Skill Drain annule son effet (`DcrBatchBBisTest`), comme EDOPro ; Jinzo
  l'emporte sur Skill Drain (un Piège).

Lot E' (24f-6-bis, 8 monstres à mécanique nouvelle) : `MfcBatchEBisTest` (7 scénarios `RealDuel`) ; fuzz
`randomPlayersWithMfcBatchEMonstersNeverBreakTheEngine` (100 duels avec tout le lot E).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| « A, then B » dont B demande un choix qui dépend de A : B est résolu juste après, comme la suite du même maillon (`EffectContext.andThen`) | Helping Robo for Combat, Roulette Barrel |
| End Phase dès la fin de la chaîne (attaque et Battle Phase terminées, Main Phase 2 sautée) (`EffectContext.endPhaseNow`) | Neko Mane King |
| Pas de dommages de combat pour le contrôleur dans les combats du monstre (`NO_BATTLE_DAMAGE_IN_ITS_BATTLES`) ; dommages renvoyés à l'adversaire (`REFLECT_BATTLE_DAMAGE`) ; aussi dans les dommages prévus (Nutrient Z…) | Amazoness Fighter, Amazoness Swords Woman |
| Effet de monstre qui cible seulement ce monstre : annulé (`NEGATE_TARGETING_MONSTER_EFFECTS`) | Chaos Command Magician |
| Pendant le tour adverse, ATK d'origine 200 pour le monstre qui le combat, pendant le Damage Step (`BATTLER_ORIGINAL_ATK_200`) | Cat's Ear Tribe |

| Règle particulière | Cartes testées |
|---|---|
| Envoyé au Cimetière par un effet adverse pendant le tour adverse (détruit ou envoyé) : pas de Battle Phase ensuite | Neko Mane King |
| 1000 LP : Fusion de Niveau 6 ou moins de l'Extra Deck (sans Invocation Fusion), position au choix, pas d'attaque directe, renvoyée dans l'Extra Deck à la fin du tour | Magical Scientist |
| Détruit un monstre adverse au combat : pioche 1, puis une carte de la main (la piochée comprise) en dessous du Deck | Helping Robo for Combat |
| 1 fois par tour : deux dés, un résultat choisi, un monstre face recto de ce Niveau détruit (choisi après les lancers) | Roulette Barrel |

Choix et écarts connus (MFC, lot E') :

- **Magical Scientist** : choix conforme — la Fusion n'est pas « Invoquée correctement » (elle ne pourra pas être
  ressuscitée) : EDOPro l'Invoque Spécialement sans procédure.

# Dark Crisis (DCR) — terminée (étape 24g, bilan 24g-6)

Lot A (24g-2, 13 Magies) : `DcrBatchATest` (14 scénarios `RealDuel`) ; `DcrEngineRulesTest` pour les règles ajoutées au
moteur. Scripts : `DcrScripts` (texte de la carte en commentaire).

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Carte qui ne peut pas être activée (`CANNOT_BE_ACTIVATED`), ici jusqu'à la fin du tour | Fairy of the Spring |
| Dommages de combat infligés à l'adversaire par le monstre ramenés ou portés à 1000, aussi dans les dommages prévus (`BATTLE_DAMAGE_DEALT_IS_1000`) | Rod of the Mind's Eye |
| Positions figées (`CANNOT_CHANGE_POSITION`) : l'Invocation Flip est aussi refusée (référence EDOPro) | Gravity Axe - Grarl (Spellbinding Circle, Nightmare Wheel) |

| Règle particulière | Cartes testées |
|---|---|
| Invocation par Sacrifice (pas une Pose) avec 2 Sacrifices ou plus : pioche 2 ; 1 Sacrifice : rien | Precious Cards from Beyond |
| +300 ATK ; détruite pendant qu'elle équipe : retour en main au choix ; détruite parce que le monstre est parti : rien | Butterfly Dagger - Elma |
| −1000 ATK et attaque directe | Shooting Star Bow - Ceal |
| +500 ATK ; monstres adverses : ni changement de position ni Invocation Flip ; les vôtres changent | Gravity Axe - Grarl |
| Coût : envoyer (pas défausser) 1 carte de la main ; +500 ATK ; effets des monstres détruits au combat annulés | Wicked-Breaking Flamberge - Baou |
| +500 DEF ; Magie qui cible le monstre équipé annulée et détruite | Rod of Silence - Kay'est |
| Coût : envoyer 1 carte de la main ; −500 ATK, deux attaques | Twin Swords of Flashing Light - Tryce |
| Dommages de combat infligés = 1000 (1100 → 1000, 800 → 1000) | Rod of the Mind's Eye |
| Elfe seulement ; +500 ATK ; gagne les dommages de combat infligés | Cestus of Dagla |
| Magie d'Équipement de votre Cimetière en main, pas activable ce tour-ci | Fairy of the Spring |
| Tous les Jetons des deux Terrains détruits, 800 LP par Jeton détruit ; pas activable sans Jeton | Token Thanksgiving |
| Coût : 2 Magies de la main envoyées ; Magie de votre Cimetière ciblée en main | Spell Reproduction |
| Mains révélées ; vous choisissez d'abord dans la main adverse, puis l'adversaire dans la vôtre ; les deux défaussées ; chacun pioche 1 | Dragged Down into the Grave |

Choix et écarts connus (DCR, lot A) (Elma détruite en même temps que son monstre revient : `leftTheFieldEquipped`, `FidGapsCTest`) :

- **Dragged Down into the Grave** : choix conforme — activable seulement si les deux mains ont une carte (en plus
  d'elle-même), comme la condition d'EDOPro.

Lot A' (24g-2-bis, Magies Rituelles et leurs monstres, Mustering of the Dark Scorpions, Archfiend's Oath) :
`DcrBatchABisTest` (7 scénarios `RealDuel`). Scripts de référence EDOPro relus.

| Mécanique ajoutée | Cartes |
|---|---|
| Magie Rituelle pour tout Monstre Rituel d'un Attribut, total des Niveaux EXACTEMENT égal (`MrlScripts.ritualSpell(id, filtre, exact)`) : activable seulement si une partie des Sacrifices possibles fait le Niveau exact (avec un Sacrifice du Terrain s'il n'y a pas de zone libre) | Contract with the Abyss |

| Règle particulière | Cartes testées |
|---|---|
| Niveaux ≥ celui du Monstre Rituel, Sacrifices de la main ou du Terrain, position au choix | Shinato's Ark, Incandescent Ordeal, Contract with the Dark Master |
| Seulement un Monstre Rituel DARK (pas Shinato) ; choix redemandé tant que le total n'est pas exact | Contract with the Abyss |
| Monstre en Défense (face recto ou verso) détruit au combat : dommages = son ATK d'origine ; en Attaque : rien de plus | Shinato, King of a Higher Plane |
| Compteur à chaque Magie activée par l'un ou l'autre joueur, sans maximum ; 3 retirés : tous les autres monstres détruits | Legendary Flame Lord |
| 1 fois par tour, dé : 1-2 tous les monstres adverses, 3-5 un monstre adverse choisi après le lancer, 6 tous les vôtres | Dark Master - Zorc |
| Don Zaloog face recto ; « Dark Scorpion » de la main (Don Zaloog compris, référence EDOPro), 1 exemplaire par nom, autant que de zones ; positions choisies | Mustering of the Dark Scorpions |
| 1 fois par tour, 500 LP ; carte du dessus montrée ; en main si c'est le nom déclaré, sinon au Cimetière | Archfiend's Oath |

Choix et écarts connus (DCR, lot A') :

- **Shinato** : choix conforme — l'ATK d'origine du monstre détruit est lue au Cimetière, donc l'ATK imprimée (EDOPro :
  `GetBaseAttack` après l'envoi ; Altar for Tribute : `GetTextAttack`).

24g-2-ter (Morale Boost, Non-Spellcasting Area, Different Dimension Gate, Cost Down, Final Countdown) : `DcrBatchATerTest`
(6 scénarios `RealDuel`) ; `DcrEngineRulesTest` pour les règles ajoutées au moteur. Scripts de référence EDOPro relus.

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Événement « carte équipée » (`DuelEvent.Equipped`, transmis aux clients : protocole 38) ; contrôleur d'une carte qui a quitté le Terrain en étant équipée (`equipControllerWhenItLeftTheField`) | Morale Boost |
| Monstre insensible aux Magies : le bonus d'une Magie d'Équipement ne s'applique plus (Deepsea Warrior aussi) | Non-Spellcasting Area |
| Monstre banni remis sur le Terrain dans une position donnée, sans Invocation ; sans zone libre, au Cimetière (`returnToField`) | Different Dimension Gate |
| Effet différé à la fin d'un tour donné (après son End Phase), même si la carte a quitté le Terrain (`atEndOfTurn`) | Final Countdown |

| Règle particulière | Cartes testées |
|---|---|
| +1000 au contrôleur de la Magie d'Équipement équipée (l'adversaire aussi) ; −1000 quand elle part en équipant un monstre ; une Magie d'Équipement Posée ne compte pas | Morale Boost |
| Monstres face recto non à Effet : ni bonus d'Équipement, ni Dark Hole ; les Monstres à Effet restent concernés | Non-Spellcasting Area |
| 1 monstre ciblé de chaque côté, banni ; détruite et envoyée au Cimetière : chacun revient chez son joueur, dans sa position (face verso comprise) ; renvoyée sans destruction : rien | Different Dimension Gate |
| Coût : défausser 1 carte ; Niveaux −2 en main ce tour-ci (cartes ajoutées ensuite comprises), gardés après l'Invocation, Niveau normal au tour suivant | Cost Down |
| 2000 LP ; victoire à la fin du 20e tour (le tour de l'activation compte) | Final Countdown |

Choix et écarts connus (DCR, 24g-2-ter) :

- **Morale Boost** : déclencheurs (chaîne), comme EDOPro ; déplacer un Équipement (Tailor of the Fickle) compte comme
  équiper ; plusieurs Équipements qui partent ensemble : 1000 par joueur concerné, pas par carte (référence EDOPro). Si
  Morale Boost part en même temps, rien.
- **Non-Spellcasting Area** : une Magie d'Équipement reste attachée sans donner son bonus ; une modification d'ATK faite
  par une Magie AVANT que la carte soit face recto (Rush Recklessly…) reste.

Lot B (24g-3, 8 Pièges) : `DcrBatchBTest` (8 scénarios `RealDuel`) ; `DcrEngineRulesTest` pour la règle ajoutée au
moteur. Scripts de référence EDOPro relus.

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| Attaque imposée (`FORCED_ATTACK`) : monstres face recto concernés mis et gardés en Attaque ; une Défense imposée (Dragon Capture Jar) l'emporte | Final Attack Orders |

| Règle particulière | Cartes testées |
|---|---|
| Monstres face recto en Attaque ; ni changement de position ni Invocation Flip ; la Pose reste possible | Final Attack Orders |
| Contre une déclaration d'attaque adverse : l'attaquant ciblé et détruit | Sakuretsu Armor |
| 2 monstres LUMIÈRE de votre Cimetière ciblés, mélangés dans le Deck | Ray of Hope |
| Seulement les monstres équipés (pas activable sans) | Really Eternal Rest |
| Coût : envoyer 1 de vos monstres ; LP = son ATK d'origine | Altar for Tribute |
| L'adversaire choisit 1 de ses Magies d'Équipement du Deck | Arsenal Robber |
| Votre monstre face recto ciblé, banni, revient à l'End Phase dans la même position | Interdimensional Matter Transporter |
| Seulement avec au moins 2000 LP de moins ; prochaine Battle Phase adverse sautée | Frozen Soul |

Choix et écarts connus (DCR, lot B) :

- **Altar for Tribute** : l'envoi au Cimetière est un coût (texte actuel / EDOPro), pas une cible.

### Dark Crisis — lot B-bis (24g-3-bis)

| Règle particulière | Cartes testées |
|---|---|
| Coût 1000 LP ; effets des monstres face recto annulés, mais encore activables (annulés à la résolution) ; Jinzo l'emporte | Skill Drain |
| 3 Jetons en Défense chez l'adversaire (3 zones libres) ; pas de Sacrifice pour une Invocation Sacrifice ; 300 dommages quand l'un est détruit | Ojama Trio |
| Quand l'adversaire déclare une attaque : seul le monstre choisi peut être attaqué, et tous ses monstres face recto doivent l'attaquer | Staunch Defender |
| Les 5 cartes face recto : attaque directe ce tour-ci, 400 dommages chacune | Dark Scorpion Combination |
| Une fois ce tour-ci : le dé que vous lancez peut être relancé (le résultat est montré) | Dice Re-Roll |
| Coût 500 LP ; un « Archfiend » du Cimetière Invoqué en Attaque, ne peut pas être Sacrifié, détruit à l'End Phase | Archfiend's Roar |
| Coût 2 cartes ; annule une Magie ; Main et Deck adverses montrés, Magies du même nom envoyées au Cimetière, Deck mélangé | Spell Vanishing |
| Contre une Magie adverse qui détruirait une Magie/Piège (`destroysSpellTraps`) ; coût 1 carte ; puis 0-1 monstre face recto adverse détruit, dommages = son ATK | Judgment of Anubis |

Choix et écarts connus (DCR, lot B-bis) :

- **Judgment of Anubis** : ne répond qu'aux Magies déclarées `destroysSpellTraps` ; le fuzz (`UNDECLARED_SPELLTRAP_DESTRUCTION`) vérifie qu'une Magie qui détruit une Magie/un Piège le déclare (Final Destiny ajoutée).

### Dark Crisis — lot C (24g-4a)

| Règle particulière | Cartes testées |
|---|---|
| « Cannot be Summoned unless you control a face-up … » : ni Invocation Normale, ni Flip, ni Spéciale (même par effet) ; la Pose reste permise (EDOPro) ; l'Équipement doit être face recto sur VOTRE Terrain | Guardian Elma, Ceal, Grarl, Baou, Kay'est, Tryce |
| Invoquée Normalement ou Spécialement : une Magie d'Équipement de votre Cimetière lui est équipée sans être activée | Guardian Elma |
| Coût : une Magie d'Équipement équipée à cette carte ; 1 monstre adverse ciblé détruit | Guardian Ceal |
| Invocation Spéciale depuis la main si c'est la seule carte en main (sans chaîne) | Guardian Grarl |
| +1000 ATK après avoir détruit un monstre adverse au combat ; effets de ses victimes annulés | Guardian Baou |
| Insensible aux Magies ; ne peut pas être attaqué, l'attaque directe reste possible | Guardian Kay'est |
| Détruit et envoyé au Cimetière : le monstre Sacrifié pour elle revient | Guardian Tryce |
| FLIP : recherche d'un « Guardian » sauf les 5 cartes nommées / ciblage d'une carte du Cimetière / recherche d'une Magie d'Équipement | Arsenal Summoner, Des Feral Imp, Iron Blacksmith Kotetsu |
| Une fois par tour, pendant votre End Phase : change sa position | Little-Winguard |

### Dark Crisis — lot D (24g-4b-1)

| Règle particulière | Cartes testées |
|---|---|
| +500 ATK par monstre adverse ; perforation | Gyaku-Gire Panda |
| Face recto sur le Terrain : son contrôle ne peut pas changer (Change of Heart, etc.) | Blindly Loyal Goblin |
| Envoyée de la main ou du Deck au Cimetière par un effet adverse : Invoquée Spécialement (position au choix) | Despair from the Dark, Fear from the Dark |

Choix et écarts connus (DCR, 24g-4b-2, lots E à H) :

| Règle particulière | Cartes testées |
|---|---|
| Maju Garzett : l'ATK d'origine est fixée à l'Invocation par Sacrifice (somme des ATK d'origine des 2 Sacrifiés ; Great Maju : le double de l'ATK d'origine du Sacrifié) | Maju Garzett, Great Maju Garzett |
| Different Dimension Dragon : indestructible par les effets de Magie/Piège qui ne le ciblent pas, et au combat contre un monstre d'ATK ≤ 1900 (ATK actuelle) | Different Dimension Dragon |
| Un déclencheur « Activate 1 of these effects » = un déclencheur par option (clé `groupe#nom`) ; en activer un retire les autres de la carte ; sans `.optional()`, le dernier restant est obligatoire (Cyber Raider) | Dark Scorpion x3, Cyber Raider |
| Cyber Raider : « Equip Card » = Magie d'Équipement face recto équipée à un monstre, ou Union équipée (`FidUnionTest`) | Cyber Raider |
| D.D. Warrior Lady : le moteur détruit les monstres du combat avant de relever les déclencheurs ; le monstre adverse est retenu à la déclaration d'attaque et banni même s'il est déjà au Cimetière (Lady aussi si elle y est). Les effets « envoyé au Cimetière par le combat » du monstre adverse se déclenchent aussi (règle : il y est déjà quand Lady se déclenche, les deux vont dans la même chaîne) | D.D. Warrior Lady |
| Reflect Bounder : déclencheur avant le calcul des dommages (monstre face recto en Attaque au moment de l'attaque), puis destruction après le calcul | Reflect Bounder |
| Sasuke Samurai #2 : aucune Magie/Piège ne peut être activée (carte ou effet) jusqu'à l'End Phase ; les effets déjà sur le Terrain continuent | Sasuke Samurai #2 |
| Goblin of Greed : bloque les coûts « défausser » déclarés par `Cost.choose("ygocraft.select.discard_cost")` et les 3 monstres qui se défaussent eux-mêmes ; un nouveau coût de défausse doit passer par là | Goblin of Greed |
| Archfiends : LP payés à CHAQUE Standby Phase de leur contrôleur, obligatoire (aucun choix, la perte de LP peut faire perdre) ; supprimé par Pandemonium ; Skull Archfiend : payer 500 ou être détruit | 7 Archfiends, Pandemonium |
| Dé de protection : lancé par le contrôleur de l'Archfiend à la résolution d'un effet adverse qui le CIBLE (une fois par maillon) ; sur le bon résultat l'effet est annulé et la carte adverse détruite | Archfiends |
| Battle-Scarred : l'adversaire paie la même somme (table par nom) à la Standby Phase du contrôleur du monstre choisi | Battle-Scarred |
| Checkmate : tous vos « Terrorking Archfiend » face recto peuvent attaquer directement ce tour-ci | Checkmate |
| Vampire Lord : renaît à votre prochaine Standby Phase s'il a été détruit par un effet adverse (pas au combat) | Vampire Lord |
| Dark Flare Knight / Mirage Knight, Berserk Dragon, Exodia Necross : Invocation Spéciale seulement par la carte « contrat » (jamais ressuscités) | Mirage Knight, Berserk Dragon, Exodia Necross |
| Lunatite : Union sur n'importe quel monstre face recto ; le monstre équipé ignore les Magies de l'adversaire seulement | Metallizing Parasite - Lunatite |
| Blast Held by a Tribute : seulement si l'attaquant a été Invoqué par Sacrifice (pas Posé puis retourné) | Blast Held by a Tribute |

Bilan DCR (24g-6) : `DcrScriptCoverageTest` (toutes les cartes à effet ont un script) ; 50 duels de bots avec les 9 extensions
(`LobDataAndBotTest`) et 150 duels aléatoires avec des decks 100 % DCR (`FocusFuzzTest`) sans erreur moteur. Deux bugs
moteur trouvés et corrigés : une question posée par un effet adverse après le dé de protection d'un Archfiend (Bark of Dark
Ruler), et un monstre déjà parti du Terrain pendant le combat (calcul de dommages). Liste conseillée : Skill Drain et
Sasuke Samurai #2 limitées, Ojama Trio semi-limitée. Plus d'écart DCR connu sur D.D. Warrior Lady ni Cyber Raider.

### Invasion of Chaos — lots D', E, F et bilan (24h-5 à 24h-7)

Les 102 cartes à effet d'IOC ont un script (`IocScriptCoverageTest`). Primitives ajoutées : `RestrictionKind.NO_BATTLE_PHASE`
(D.D. Borderline : filtre évalué avec la carte source, vrai = aucun joueur ne fait sa Battle Phase), `MAX_FIVE_CARDS_ON_FIELD`
(Spatial Collapse : `PlayerState.setFieldCap`, bloque Invocations et pose de Magie/Piège au 6e), restriction flottante
`CONTROLLER_CANNOT_SUMMON` (Stray Lambs : Poser reste permis), aides `IocScripts` (`spell`, `tributeCost`, `banishFromGraveyardCost`).

| Règle particulière | Cartes testées |
|---|---|
| Coût « Sacrifier / bannir N du Cimetière » avec choix (`IocScripts.tributeCost`, `banishFromGraveyardCost`) | Anti-Aircraft Flower, Orca Mega-Fortress, Lekunga, Freed, Strike Ninja |
| « Banni jusqu'à l'End Phase » : `banish` puis `atEndPhase(returnToField)` ; banni ce tour → Invocation à l'End Phase | Strike Ninja, D.D. Scout Plane |
| Compteurs sur la carte (`setCardCounter`) lus après sa destruction avec `previousCardCounter` | Balloon Lizard |
| Écoute de chaîne (`onEvent` : joueur retenu à `ChainLinkAdded`, effet à `ChainLinkResolved` non annulé) | Tower of Babel, Curse of Darkness, Spirit of the Pot of Greed |

| Joueur dont la carte a détruit celle-ci (`ctx.destroyedBy`) | Balloon Lizard |
| Bannie où qu'elle aille en quittant le Terrain (`BANISHED_WHEN_IT_LEAVES`) ; envoyée au Cimetière ce tour, d'où que ce soit (`ctx.sentToGraveyardThisTurn`) | Dark Magician of Chaos ; Manticore of Darkness |
| Magies/Pièges de l'adversaire seulement (`NEGATE_TARGETING_OPPONENT_SPELL_TRAPS`) | Gora Turtle of Illusion |
| Position choisie par un autre joueur (`ctx.choosePosition(joueur, c)`) | Dimension Fusion |

Écarts connus (IOC) : aucun (`FidGapsGTest`).

### Ancient Sanctuary — lots J à M et bilan (24i)

Les 101 cartes à effet d'AST ont un script (`AstScriptCoverageTest`). Primitives ajoutées : `EffectContext.excavate / excavateUntil`,
`RestrictionKind.DOUBLE_TRIBUTE`, `BATTLE_VICTIMS_SHUFFLED_INTO_DECK`, `NEGATE_GRAVEYARD_EFFECTS` (lieu d'ACTIVATION retenu avant le coût),
`DOES_NOT_NEGATE_OWN_TRAPS`, `MaterialRules.substitute / fusionPossible` (substitut de Fusion d'après le texte).

| Règle particulière | Cartes testées |
|---|---|
| Invocation Spéciale en Sacrifiant « Warrior of Zera » tant qu'une carte de Terrain est là ; effet lié au côté du Terrain | Archlord Zerato, Mazera DeVille |
| Aura proportionnelle à l'écart de LP, conditionnée par « The Sanctuary in the Sky » | The Agent of Force - Mars, The Agent of Judgment - Saturn (coût : Sacrifice + pas de Battle Phase) |
| Compteur posé à la End Phase adverse, lu au Standby suivant | The Agent of Wisdom - Mercury |
| Excavation (jusqu'au 1er monstre / 4 cartes), rejet au Cimetière, mélange | Monster Gate, Enchanting Fitting Room, Human-Wave Tactics |
| Lien « ce monstre meurt quand cette carte part » par compteur (`uid + 1`) | Ninjitsu Art of Transformation, Amplifier |
| Option à la résolution (`chooseOption`), main adverse vue puis défausse | Light of Judgment |
| Effet qui attend un événement sans la carte, sans chaîne (`ctx.watchEvents`) | Dora of Fate |

Choix (AST) : **Mazera DeVille** suit le texte, « Pandemonium sur votre côté » (EDOPro regarde n'importe quel côté).

### Soul of the Duelist — terminée (24j)

53 cartes sur 53. Primitives : `SodScriptsA.lvUp` (évolution LV, Standby ou End Phase après
un kill), `startOfDamageStepDestroy`, `quotedNames` (cartes « listées dans le texte ») ; moteur : `NO_NORMAL_SUMMON` porté par la carte
elle-même = « Cannot be Normal Summoned (but can be Normal Set) ».

| Mécanique | Cartes |
|---|---|
| Évolution LV au Standby / à l'End Phase après destruction au combat (Invocation correcte depuis main ou Deck) | Armed Dragon LV3/LV5, Horus LV4/LV6, Mystic Swordsman LV2/LV4, Dark Mimic LV1, Ultimate Insect LV1 |
| « Must be Special Summoned by … » (`SPECIAL_SUMMONED_ONLY_PROPERLY`) ; Level Up! ignore les conditions | Horus LV8, Armed Dragon LV7 |
| Coût « envoyer 1 monstre de la main », valeur = ATK + 1 (0 = pas encore payé), cible après le coût | Armed Dragon LV5/LV7 |
| Mémoire après changement de zone (`previousCardCounter`) | Dark Mimic LV3 (2 cartes si Invoqué par LV1) |
| Début de Damage Step : détruire le défenseur face verso / face recto | Mystic Swordsman LV2/LV4, Ninja Grandmaster Sasuke |
| Recruteur par Type (≤ 1500 ATK, `SodScriptsB.raceRecruiter`) | Masked Dragon, Howling Insect |
| FLIP qui cible à l'activation (destruction, retour en main, contrôle jusqu'à la fin du tour) | Nobleman-Eater Bug, Hade-Hane, Rafflesia Seduction |
| Plus haute ATK en Attaque (égalité : au choix) | Hammer Shot |
| Plusieurs déclarations à l'activation : `Cost.declaring` imbriqués, `costValue` = 1re + nb d'options × 2e | Abyssal Designator |
| « X cannot attack the turn you activate » = `restrictUntilEndOfTurn(CANNOT_ATTACK, …)` | Inferno Fire Blast |
| Effet tant qu'un Attribut est sur le Terrain (`SodScriptsC.attributeOnField`) ; `scalingAura` en Damage Step | Element Dragon, Element Soldier, Ultimate Baseball Kid, Penumbral Soldier Lady |
| « Equip only to a Level 6 or lower X » + `DESTROYED_UNLESS` | Fusion Weapon, Ritual Weapon |
| Piège Continu qui marque sa cible (`uid + 1`) puis la protège | Ninjitsu Art of Decoy |
| Mélanger la main adverse puis repiocher (`SodScriptsD.reshuffleHand`) | Mind Wipe, Heavy Slump |
| Pioches par effet du tour (`cardsDrawnByEffectThisTurn`, base retenue à l'activation) | Greed |
| Limite de main adverse à 5 (`OPPONENT_HAND_LIMIT_FIVE`) ; main révélée (`HANDS_REVEALED`) | Enervating Mist, Mind on Air |
| Dommages annulés pour le contrôleur, filtre sur la carte qui inflige (`CONTROLLER_TAKES_NO_BATTLE_DAMAGE`, `CONTROLLER_TAKES_NO_DAMAGE_FROM` via `restrictThisTurn`) | Spirit Barrier, Hallowed Life Barrier |
| Carte dont l'effet a envoyé ce monstre du Terrain au Cimetière (`sentToGraveyardBy`) | Malice Doll of Demise |
| « The turn player can/must » : maillon du contrôleur, choix par `select(joueurDuTour, …)` (Ectoplasmer) ; déclencheur activé par le joueur du tour (`TriggerWhen.by`, Two-Man Cell Battle) | Two-Man Cell Battle, Ectoplasmer |
| `DOUBLE_TRIBUTE` filtré par Attribut | Unshaven Angler, The Trojan Horse |
| Attaque imposée / attaques directes ce tour (`MUST_BE_ATTACKED`, `CANNOT_BE_ATTACKED` via `restrictThisTurn`) | Taunt, Absolute End |
| Annulation « ce tour » filtrée (`NEGATE_EFFECTS_THIS_TURN`, comme Skill Drain) | Gorgon's Eye |
| Protection d'un nom contre le ciblage adverse (`CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT`) | Horus' Servant |
| Catégorie « effet qui fait piocher » (`drawsCards`, vérifiée par le fuzz) ; pioches d'un maillon défaussées (`discardDrawsOf(link)`, comme `redirectDamage`) | Muko |

### Rise of Destiny — 54/54 (24k)

54 cartes sur 54 (lots A-G). Primitives des lots A-D : `EffectContext.beingNormalSummoned` (fenêtre de réponse à une Invocation Normale),
`Filters.hasName` (« This card's name is always treated as "X" »), `RdsScriptsB.DISCARD_1` (coût « Discard 1 card ») ;
aides SOD rendues publiques (`SodScriptsA.lvUp`/`faceUp`, `SodScriptsC.attributeOnField`).

| Mécanique | Cartes |
|---|---|
| Aucune carte Piège activée en réponse à l'Invocation Normale, jusqu'à la fin de la chaîne (`CARD_CANNOT_BE_ACTIVATED` + `beingNormalSummoned` ; les effets des Pièges face recto restent permis) | Eagle Eye, Tactical Espionage Expert, Invasion of Flames, Creeping Doom Manta |
| Pas de Piège adverse pendant la Battle Phase (`CANNOT_BE_ACTIVATED` filtré par phase) | Pitch-Black Warwolf, Mirage Dragon |
| Piège Continu qui retient 2 cibles (`uid + 1` / `incarnation + 1` sur lui-même) et les empêche d'être activées | Xing Zhen Hu |
| Coût « Discard 1 card » puis destruction de masse / retour au Deck / récupération | Malice Dispersion, Spell Purification, Back to Square One, Monster Reincarnation |
| Annuler l'activation (`negateActivation`) : effet de monstre (coût défausse) ; Piège adverse (Sacrifice de soi, effet rapide) | Divine Wrath, A-Team: Trap Disposal Unit |
| Auras (`scalingAura`) par Attribut / Type / compteur « Invoqué par LV1 » | Harpie Lady 1, Perfect Machine King, Nightmare Penguin, Ultimate Insect LV3 |
| Patrons Element (SOD) ; effets des victimes annulés (`NEGATE_BATTLE_VICTIMS`, `NEGATE_FLIP_BATTLE_VICTIMS`) | Element Magician, Element Saurus, Harpie Lady 2 |
| Changer d'Attribut (`declareAttribute` + `BECOMES_DECLARED_ATTRIBUTE`) | Homunculus the Alchemic Being |
| Bonus pendant le calcul des dommages contre un défenseur face verso (modèle 8-Claws Scorpion) | Ballista of Rampart Smashing |
| « When flipped face-up » (Invocation Flip ou `PositionChanged` face verso → face recto, `RdsScriptsC.flippedFaceUp`) | Nightmare Penguin |
| Pioche / Deck : FLIP qui compte un nom, réordonner le dessus (modèle Spellbook Organization), mélanger une carte de la main puis piocher (`ctx.then()`) | Dekoichi, Fruits of Kozaky's Studies, Lighten the Load |
| Défausse au hasard choisie par `randomIndex`, dommages selon la carte défaussée | Thestalos the Firestorm Monarch |
| Envoyée de la main au Cimetière (`CardMoved HAND → GRAVEYARD`) : retour au Deck | Roc from the Valley of Haze |
| Regarder la main / les cartes posées adverses (`reveal` : ce sont ses propres cartes) | Mind Haxorz |
| Magie qui cible annulée SANS être détruite (`NEGATE_TARGETING_SPELLS_KEEP` ; Magie = `ctx.resolvingLink()` ; compteur « spell_negated » pour « Once ») | Silent Swordsman LV3, Rare Metalmorph |
| Détruit puis placé sur le dessus du Deck (`ctx.destroyToDeckTop`) | Mystic Swordsman LV6 |
| Attaque rendue directe (`ctx.makeAttackDirect`) ; bonus « pendant la Damage Step » (`modifyStatsUntil … END_OF_DAMAGE_STEP`) | Astral Barrier, Covering Fire |
| Invocation / Pose Normale sans Sacrifice (`MAY_SUMMON_WITHOUT_TRIBUTES`, compteur `DuelEngine.NO_TRIBUTE_KEY`) | Fusilier Dragon, the Dual-Mode Beast |
| Combat retenu à la déclaration d'attaque, relu après le calcul (`IocScriptsB.afterBattle`, ou compteur posé sur `AttackDeclared`) | Harpie Lady 3, B.E.S. Big Core |
| Interdiction d'attaquer sur plusieurs tours (`restrictUntilEndOfTurn(CANNOT_ATTACK, filtre uid+incarnation, dernier tour)`) | Harpie Lady 3 |
| Retour du Cimetière en End Phase après une destruction au combat ; non Sacrifiable (`forbidTribute`) | Fox Fire |
| Pièges « When » sur un changement de position (fenêtre de réponse ouverte après un changement manuel) | Tragedy |
| Équipement qui retient son monstre (`Equipped`/`EquipMoved` → compteur, relu par `previousCardCounter`) puis se rééquipe / pioche | Flint, Necklace of Command |
| Dommages d'effet à 0 ce tour (`CONTROLLER_TAKES_NO_EFFECT_DAMAGE`) ; dommages après chaque Piège (`isTrapCardActivation`, modèle Curse of Darkness) | Pikeru's Circle of Enchantment, Chain Burst |
| Copie de la Magie Normale en dessous (`ctx.copyResolution(link)`, sans le coût ; ses propres cibles : `Targeting.copying`) | Serial Spell |
| Pièges adverses verrouillés et annulés ce tour (`CANNOT_BE_ACTIVATED` + `NEGATE_EFFECTS_THIS_TURN`, filtre sur le Piège) ; « ATK devient X » (`setOriginalAtk`) | Triangle Ecstasy Spark, Mokey Mokey Smackdown |
| Union (`MfcScripts.union`), coût « Tribute this card » (`EffectParts.Cost.tributeSelf()`) | Heavy Mech Support Platform, The Creator Incarnate |
| Déclencheur activé et ciblé par un autre joueur que le contrôleur (`EffectParts.TriggerWhen.by(when, joueur)`, EDOPro EVENT_PLAYER / BOTH_SIDE) | Harpies' Hunting Ground, Two-Man Cell Battle |
| « Apply 1 of these effects » sur une activation : une définition par option (`fuh#…`, libellés dans les langues) | Fuh-Rin-Ka-Zan |

Écarts connus (RDS) :

- **Mokey Mokey Smackdown** : effet continu sans chaîne (`FidGapsDTest`) ; reste : les modificateurs d'ATK posés AVANT que la
  carte soit face recto restent ajoutés à 3000 (EDOPro : `SET_ATTACK` de terrain les efface) ; le moteur additionne les
  modificateurs sans date, il faudrait des modificateurs horodatés.

### Flaming Eternity — 54/54 (24l)

54 cartes sur 54 (lots A-F, `FetBatchA…FTest`). Primitives : `Cost.chooseSet` (coût = un ensemble qui respecte une règle,
vérifiée par `Cost.chosenAllowed`), `EXTRA_ATTACK_PER_EQUIP`, `MAY_TRIBUTE_ONE`, `ctx.watchDraws` (cartes piochées pendant N tours),
substitut de Fusion « substitute this card » (`MaterialRules`), `MfcScripts.removeSpellCounters` public.

| Mécanique | Cartes |
|---|---|
| Coût « Send 1 face-up X of each Attribute » (`Cost.chooseSet`) | Elemental Burst |
| Pioche sautée / Magies-Pièges bloquées un tour (une définition par option, `beforeNextDraw` + `skipNormalDraw`) | Penalty Game! |
| « Each time … is destroyed / a Spell resolves » (`FetScriptsC.gains500WhenDestroyed`, `afterEachSpellResolves`) | Maji-Gire Panda, Firebird, Spell Absorption, Poison Fangs |
| Compteurs de Magie sans maximum | Blast Magician |
| Équipement qui réanime une Fusion / un Rituel (`FetScriptsD.reviveAndEquip`) | Re-Fusion, Fulfillment of the Contract |
| Attaques supplémentaires selon les Équipements ; déclencheur sur `Equipped` | Armed Samurai - Ben Kei, Gearfried the Swordmaster |
| Invocation avec 1 seul Sacrifice ; doubles Sacrifices par Attribut | Behemoth, Whirlwind Prodigy, Flame Ruler |
| Retour à la Standby suivante après une destruction (compteur `phoenix`) | Sacred Phoenix of Nephthys |
| Fusion par Sacrifices du Terrain (substitut de tous les matériels), en coût (`FetScriptsE.hexCost`) | Hex-Sealed Fusion (×3) |
| Surveillance des pioches pendant 3 tours (`watchDraws`) | Deck Devastation Virus |
| Monstre à ATK la plus haute non affecté par les Magies (garde-fou de récursion) | Pole Position |
| Patrons Element (FET) | Element Valkyrie, Element Doom |

### The Lost Millennium — 54/54

Lot A (`TlmBatchATest`) : uniquement des primitives existantes ; `TlmScriptsA.hide()` = « Once per turn, flip this card
into face-down Defense Position » (Moai, Guardian Statue, Medusa Worm ; à réutiliser pour Mid Shield Gardna).

| Mécanique | Cartes |
|---|---|
| Contre-Piège sur l'activation d'une carte Continue adverse (`TlmScriptsA.counterContinuous`) | Spell-Stopping Statute, Royal Surrender |
| Aucun dommage de combat le reste du tour après destruction (`restrictThisTurn(CONTROLLER_TAKES_NO_BATTLE_DAMAGE)`) | Winged Kuriboh |
| Invocation Spéciale seulement par Sacrifice d'un monstre nommé (`summonProcedure`) | Master Monk |

Lot B (`TlmBatchBTest`) :

| Mécanique | Cartes |
|---|---|
| Contrôle tant que la source est face recto sur le Terrain (`ctx.takeControlWhileFaceUp`, rendu par `checkStateBased`) | Aussa, Wynn, Eria, Hiita |
| « If this card attacks », pas de Magie/Piège adverse jusqu'à la fin du Damage Step (`TlmScriptsB.gearLock`) | Ancient Gear Soldier, Ancient Gear Beast, Ancient Gear Golem |
| Contrôle jusqu'à la End Phase (`takeControl(…, END_OF_TURN)`) ; cible « qui peut être Invoquée Normalement » (`ctx.canBeNormalSummonedOrSet`) | Brain Control, Reshef the Dark Being (coût : défausser 1 Magie) |
| Effets annulés d'un monstre détruit par lui au combat (`NEGATE_BATTLE_VICTIMS`) | Ancient Gear Beast |

Lots C-D (`TlmBatchCTest`, `TlmBatchDTest`) :

| Mécanique | Cartes |
|---|---|
| Insensible aux effets des monstres adverses (`UNAFFECTED_BY_OPPONENT_MONSTER_EFFECTS`, lu par `shielded`) ; Piège Continu lié à 1 monstre (`RdsScriptsE.bind/bound`) | Lone Wolf |
| Fin de chaque Damage Step : détruit ce qui a combattu les monstres concernés (`restrictThisTurn(DESTROYS_BATTLE_OPPONENTS)`) | Kaminote Blow |
| Équipement « Equip only to » (`MrdScripts.equipActivation` + `LobScripts.equipOnlyTo`) ; dommages = DEF de la victime au Cimetière | Legendary Black Belt |
| Invocation en bannissant N ou plus du Cimetière (`banishingAtLeastProcedure`, nombre lu par `ctx.banishedForSummon`) | Megarock Dragon |
| « The original ATK/DEF is … » continue (`Builder.originalStats`) ; fixée à l'Invocation, perdue si annulée (`RdsScriptsE.originalStatsSetBySummon`) | Lost Guardian, King of the Skull Servants, Tyranno Infinity ; Megarock Dragon, Behemoth, Fusilier Dragon, UFOroid Fighter |
| « ATK/DEF devient N ce tour » : efface seulement ce qui s'appliquait avant (`ctx.setFinalAtkThisTurn` / `setFinalDefThisTurn`) | Cybernetic Magician, Triangle Ecstasy Spark ; Micro Ray, Catnipped Kitty |
| Échange de contrôle choisi par l'adversaire (`giveControl` ×2) | Dummy Golem |
| Monstre renvoyé du Terrain en main : son propriétaire défausse (2 déclencheurs, 1 par propriétaire) | Criosphinx |
| Pas ciblable par une attaque sous condition (`CANNOT_BE_ATTACKED`) ; 300 par Invocation Flip | Grave Ohja |

Lots E-I (`TlmBatchETest` … `TlmBatchITest`) :

| Mécanique | Cartes |
|---|---|
| Coût choisi qui fixe la cible (`Cost.choose` + `setCostValue`, cible `chosenAfterCost`) | Double Attack (Niveau défaussé), Gift of the Martyr (ATK imprimée envoyée) |
| Niveau qui devient N jusqu'à la fin du tour, en main puis Invoqué (`ctx.setLevelThisTurn`) ; dé | Level Conversion Lab |
| Coût « bannir tout le reste » (`Cost.of`) puis pioche jusqu'à 2 | Card of Sanctity |
| Piège sur un événement récent (`recentEvents` : destruction au combat, Invocation Spéciale de Fusion / de Jeton) | Hero Signal, Mispolymerization, Token Feastevil |
| Détruite face verso → dommages à celui qui l'a détruite (`CardDestroyed` + `destroyedBy`) | Kozaky's Self-Destruct Button |
| Équipement qui retient son monstre (`setCardCounter` → `previousCardCounter`) et brûle à sa mort au combat | Nitro Unit |
| Bonus si tous les exemplaires sont dans la même position (`scalingAura`) | Batteryman AA |
| ATK d'origine = Cimetière × 1000 (`originalStats`) ; relance en bannissant un autre du Cimetière (coût `banishableGraveyardMonsters`) | King of the Skull Servants |
| Magie Continue liée à 1 monstre (`RdsScriptsE.bind/bound`), détruite quand il part | Impenetrable Formation |
| Attributs en plus (`ALSO_BASIC_ATTRIBUTES`, lu par `ctx.hasAttribute` : tout test d'Attribut doit passer par lui) | Elemental Mistress Doriado |
| Pioche adverse surveillée (`ctx.watchDraws`) ; carte face recto dans le Deck (`ctx.turnFaceUpInDeck`) | Grave Lure, Pikeru's Second Sight |
| Face verso, annule la Magie qui le cible seul et se retourne (`FACE_DOWN_NEGATES_TARGETING_SPELL`, décidé à l'activation de la Magie) | Mid Shield Gardna |
| Mélange des monstres face verso (`shuffleFaceDownMonsters`) | Shifting Shadows |
| Banni face recto → revient en End Phase (`atEndPhase`) | D.D. Survivor |

### Cybernetic Revolution — 52/52 (24n)

| Mécanique | Cartes |
|---|---|
| Invocation Spéciale depuis la main sous condition (`handSpecialSummon`) | Cyber Dragon, Elemental HERO Bubbleman |
| « Main vide » (`CrvScriptsA.emptyHand`) : aura, restriction `CARD_CANNOT_BE_ACTIVATED`, condition d'activation | Cybernetic Cyclopean, Mechanical Hound, Fire Darts, Magical Explosion |
| Déclencheur au début de la Draw Phase, avant la pioche normale (`PhaseChanged(DRAW)`) | Cyber Archfiend |
| Coût `payLp` + bannissement de masse (face recto seulement sur le Terrain) | System Down |
| Sacrifice d'un Attribut en coût (`CrvScriptsB.tributeAttribute`, voit le monstre avant : `setCostValue` / marque exclue par `previousCardCounter`) | Spiritual Arts ×4 (Kurogane, Aoi, Kurenai, Miyabi) |
| Défausse en coût puis ATK jusqu'à la End Phase (`modifyStatsUntil`, « devient N » = N − ATK actuelle) | Rising Energy, Cybernetic Magician |
| Contrôle donné à l'adversaire jusqu'à la End Phase (`ctx.giveControlUntilEndOfTurn`) | Shien's Spy |
| Excavation du Deck adverse (`excavate`) / même Niveau depuis la main | Conscription, A Rival Appears! |
| Fusion d'un Type/archétype (`CrvScriptsC.fuse(ctx, filtre, terrainOuCimetière)`) ; bannie depuis Terrain + Cimetière : `ctx.fusionSummonBanishingFromFieldOrGraveyard` | Power Bond, Miracle Fusion, Dragon's Mirror |
| « Target 1 X and 1 Y » (`Targeting.oneEach`) | Fusion Recovery, Wroughtweiler, Bubble Shuffle |
| Coût « 1 sur le Terrain + 2 de la main » (`Cost.chooseSet`), Invocation correcte (`specialSummonProperly`) | Transcendent Wings, Winged Kuriboh LV10 |
| Effet Rapide pendant la Battle Phase adverse, Sacrifice de soi ; Équipement à usages comptés (`setCardCounter`) | Winged Kuriboh LV10, Spark Blaster |
| ATK pendant le Damage Step / le calcul (`scalingAura` + `battleStep()`/`damageTiming()` ; comparaison d'ATK sous garde `ThreadLocal`) | Steamroid, Skyscraper |
| Déclencheur « avant le calcul » (`BEFORE_CALCULATION`) qui détruit le défenseur | Drillroid |
| Une fois par tour non détruit au combat (`ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE`, usé seulement s'il sert) | Gyroid |
| Défense en fin de Battle Phase + position figée (`PsvScripts.restAfterAttacking`) | Goblin Elite Attack Force, Indomitable Fighter Lei Lei |
| Pièges depuis la main quand il est la cible d'une attaque adverse (`TRAPS_FROM_HAND_WHEN_ATTACKED`) | Jetroid |
| Dommages de combat renvoyés pour ce combat (`ctx.reflectBattleDamageThisBattle`) ; pile ou face à chaque attaque sur un défenseur | Dimension Wall, Prepare to Strike Back |
| 1 seul monstre Posé, retourné (`ctx.turnedFaceDownBy`) ou Invoqué face verso par l'adversaire (`CrvScriptsD.justHidden`) + `destroyAndBanish` | D.D. Trap Hole |
| Compteurs visibles (`CrvScriptsE.COUNTER` = `shown_counter`, « Compteurs : N ») ; coût au nombre variable (`Cost.chooseCount`) ; exactement N cibles (`withSetRule`, `isSatisfiable` teste les tailles min..max) | B.E.S. Crystal Core, Dark Catapulter |
| Aura sur un Type si tous les exemplaires partagent une position (chaque exemplaire applique la sienne, comme EDOPro) ; ATK = bannis × 1000 | Batteryman C, Tyranno Infinity |
| `DESTROYED_UNLESS` sans « Kozaky » face recto + dommages au contrôleur d'avant (`controllerWhenItLeftTheField`) | Giant Kozaky |
| Unions (`MfcScripts.union`, `MfcScripts.unionPositionChange`) | Doitsu, Protective Soul Ailin |
| Invocation par Sacrifice → Invoque autant de « Des Frog » que de T.A.D.P.O.L.E. ; recherche de toutes les copies ; pioche si face recto (sauf retournée par l'attaque puis détruite : `PositionChanged` récent) | Des Frog, T.A.D.P.O.L.E., Poison Draw Frog |
| Recruteur par filtre (`MrlScripts.recruiter(id, filtre)`) ; défausse d'une Magie → monstre banni ciblé ; regarder une carte face verso (`selectRevealed`) | UFOroid, D.D.M., Patroid |

### Fusions à effet oubliées (case 23) — 20/20

`engine/.../cards/fusion/FusionScripts.java`, tests `FusionEffectsTest`. Primitives : Invocation « en bannissant les cartes
ci-dessus que vous contrôlez » depuis l'Extra Deck (`DuelEngine.contactFusion`, script = `summonProcedure` ; Polymerization
refusée pour ces Fusions) ; `NEGATE_FLIP_MONSTERS` lu aussi sur un monstre face recto ; `MrlScripts.absorb()` / `copyEquipped()`.

| Mécanique | Cartes |
|---|---|
| Invocation sans Polymerization en bannissant ses matériels ; défausser 1 pour détruire (`FusionScripts.cannon`) | XY-Dragon Cannon, YZ-Tank Dragon, XZ-Tank Cannon, XYZ-Dragon Cannon |
| Payer 1000 LP : annuler l'effet d'une Magie / d'un Piège Normal (`negateEffectFor1000`) | Dark Balter the Terrible, Ryu Senshi |
| Équiper un monstre adverse, copier ses ATK/DEF (`MrlScripts.absorb/copyEquipped`) | Thousand-Eyes Restrict |
| Se renvoyer dans l'Extra Deck pour Invoquer l'autre (`swapTo`) | Super Robolady, Super Roboyarou |

## Produits spéciaux : Starter Deck Kaiba (SDK) et Yugi (SDY)

22 cartes scriptées (`cards/special/SpecialScriptsA.java`), un test par carte dans `SpecialBatchATest`. Écarts connus :

- **Last Will** : si aucun monstre n'est encore allé au Cimetière (ou si vous refusez), l'Invocation est proposée à chaque nouvel
  envoi du tour, sous forme de déclencheur (l'adversaire peut répondre), et non à n'importe quel moment.
- **Soul Exchange** : le monstre ciblé est imposé pour les Invocations par Sacrifice, les coûts de Sacrifice au choix et les Rituels.
  Il ne l'est pas pour les Sacrifices faits pendant la résolution d'un effet, ni pour un coût « autant de Sacrifices que vous voulez ».
  Deux Soul Exchange le même tour : seul le dernier monstre ciblé compte.
- **Ultimate Offering** : l'Invocation ne peut être annulée que si l'effet est le maillon 1 de la chaîne.
- **The Stern Mystic** : les cartes face verso sont montrées aux deux joueurs.

### Elemental Energy (EEN, case 24o) — 55 cartes, Extra Deck compris

`engine/.../cards/een/EenScriptsA/B/C.java`, tests `EenBatchATest`, `EenBatchBTest`, `EenBatchCTest`. Référence : textes de la
base et scripts EDOPro.

| Mécanique ajoutée au moteur | Cartes |
|---|---|
| `UNAFFECTED_BY_TRAPS` (effets, auras, Skill Drain, annulation d'attaque) | Elemental HERO Wildheart |
| `PROCEDURE_ALSO_FROM_DECK`, `ProcedureSummon.FROM_DECK` : matériels ENVOYÉS (pas un Sacrifice), depuis la main ou le Deck ; le serveur demande le monstre puis les 2 matériels | Familiar-Possessed ×4 |
| `NORMAL_SUMMON_DISCARDS_HAND` : 1 Sacrifice de 2000+ ATK et le reste de la main | Infernal Incinerator |
| `ATK_BECOMES_ZERO`, `DOUBLE_ATK` | Water Dragon ; Cyber Blader |
| `NEGATE_OPPONENT_ACTIVATIONS` : effets activés annulés à leur résolution | Cyber Blader |
| `CAN_ATTACK_IN_DEFENSE` (attaque directe seulement) | Elemental HERO Rampart Blaster |
| `NO_FUSION_SUMMONS` (les Fusions sans Polymerization restent permises) | Non-Fusion Area |
| `CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET` | Boss Rush |
| `MONSTER_EFFECTS_CANNOT_BE_ACTIVATED` | Level Modulation |
| `replaceEffect` (l'effet d'un maillon est remplacé) | Dark Deal |
| `negateNextAttackThisTurn` ; `allowAttacks` ; `hasSummonedThisTurn` ; `wasFusionMaterialOf` ; `unionAccepts` et `unionEquip` depuis le Cimetière | Hero Barrier ; Feather Shot ; Gateway to Dark World ; Branch! ; Roll Out! |

Corrigé au passage pour d'anciennes cartes : un substitut de Matériel (King of the Swamp…) est refusé par les Fusions dont le texte
dit « can only be conducted / done with the above Fusion Materials » (Dark Balter, Ryu Senshi, Fiend Skull Dragon, Cyber Twin/End
Dragon, UFOroid Fighter, Cyber Blader) ; une Union équipée compte comme matériel d'une Fusion « by banishing the above cards you
control ».

Écarts connus (EEN) :

- **Monstres « Dark World »** : « discarded by a card effect » = envoyée de la main au Cimetière par un effet (convention des autres extensions).
- **Cyber Blader** (3 monstres adverses) : annule les effets ACTIVÉS de l'adversaire à leur résolution ; ses effets continus restent actifs.
- **Feather Shot** : l'attaque directe n'est interdite à Avian que s'il gagne des attaques (2 monstres ou plus), comme EDOPro ; jouable seulement en Main Phase 1.
- **Boss Rush** : seul un B.E.S. / Big Core que vous contrôliez compte, comme EDOPro.
- **Roll Out!** : l'Union équipée peut se déséquiper le même tour.

### Shadow of Infinity — 60/60 (24p)

`engine/.../cards/soi/SoiScriptsA.java` (32 cartes) et `SoiScriptsB.java` (28), tests `SoiBatchATest`, `SoiBatchBTest`,
`SoiScriptCoverageTest`, fuzz `FocusFuzzTest.randomPlayersWithSoiCardsOnlyNeverBreakTheEngine`. Règles relues sur EDOPro (sans copie).

| Mécanique | Cartes |
|---|---|
| Invocation « en envoyant » des cartes du Terrain ou de la main (`sendingEachProcedure`, une carte par filtre) | Uria, Hamon, Elemental HERO Neo Bubbleman, Anteatereatingant |
| Nom donné par le texte sur le Terrain (`Filters.nameOf`) | Proto-Cyber Dragon, Elemental HERO Neo Bubbleman |
| « …with the above Fusion Materials » : aucun substitut (`MaterialRules.exactMaterials`) | D.3.S. Frog (et Cyber Twin/End Dragon, UFOroid Fighter, Dark Balter, Ryu Senshi, Fiend Skull Dragon) |
| Invoqué seulement par une carte (`SoiScriptsA.onlyProperly`, `summonsProperly`) | Princess Pikeru / Curran, Cyber Laser Dragon, Cyber Barrier Dragon |
| Aucune Carte Magie/Piège en réponse (`NO_CARD_ACTIVATIONS_IN_RESPONSE`) | Uria |
| Insensible aux Pièges, restrictions et Skill Drain compris (`UNAFFECTED_BY_TRAPS`) ; pour les Magies, `ignoresSpellRule` (Swords of Revealing Light, Messenger of Peace, Level Limit - Area B…) | Tenkabito Shien ; Horus, The Legendary Fisherman, Non-Spellcasting Area… |
| Magies et Pièges Continus annulés (`NEGATE_CONTINUOUS_SPELLS_TRAPS`) | Silent Insect |
| Attaque suivante annulée sans chaîne (`NEGATES_NEXT_ATTACK`) ; attaques en plus par copie (`EXTRA_ATTACK_PER_COPY_IN_GRAVEYARD`) | Cyber Barrier Dragon ; Chain Thrasher |
| Carte sacrifiée à la place des Sacrifices (`TRIBUTED_INSTEAD`) ; Invocation Normale sans Sacrifice ce tour (`NORMAL_SUMMONED_WITHOUT_TRIBUTES`, marqueur `no_tribute` pour le joueur seul) | Ancient Gear Castle ; Ancient Gear Factory |
| Sacrifices de Rituel mélangés dans le Deck (`RITUAL_TRIBUTES_TO_DECK`) | Samsara |
| Activation annulée sans destruction (`negateActivationOnly`, `activatedFromHand`, `setFaceDownAgain`) | Goblin Out of the Frying Pan, Malfunction |
| Combat imposé entre deux monstres, puis fin de la Battle Phase (`battleInsteadThenEndBattlePhase`) | Super Junior Confrontation |
| Pose d'une Magie du Deck (`setFromHand` accepte le Deck) ; Invocation de la main en Attaque seulement (`handSpecialSummonInAttack`) | Ancient Gear Drill ; Ancient Gear |
| A combattu dans le dernier calcul (`foughtInLastBattle`) | B.E.S. Covered Core |

Écarts connus (SOI) :

- **Super Junior Confrontation** : combat calculé sans réponse possible, mais à la fin de la chaîne (EDOPro : pendant la résolution du Piège).
- **D.D. Guide** : l'effet de l'End Phase est ciblé ET activé par l'adversaire de son contrôleur (EDOPro : ciblé par lui, activé par le contrôleur).
- **Disciple of the Forbidden Spell** : les Attributs déclarés ne sont pas affichés en permanence sur la carte.
- **Silent Insect** l'emporte toujours sur Skill Drain, comme Jinzo ici ; EDOPro dépend de l'ordre d'arrivée.
- **Monstres insensibles aux Magies** : une annulation d'effets « ce tour » venue d'une Magie (Level Modulation) les touche encore.
- **Hero Kid** : une seule position pour toutes les copies Invoquées.
- **Cyclone Boomerang** : « Elemental HERO Wildheart » n'est pas dans les cartes du mod ; testée avec une carte de même nom.

- **Dark Sage** (DOD) : déclencheur juste après un Time Wizard réussi, porté par Time Wizard (qui doit être encore sur le Terrain) ; la Magie est ajoutée dans le même maillon (EDOPro : déclencheur séparé).

### Produits spéciaux de l'été 2004 (EP1K, EP1, WCS, MOV, CT1)

`engine/.../cards/special/SpecialScriptsJ.java`, tests `SpecialBatchJTest`.

| Mécanique | Cartes |
|---|---|
| Attaque en sacrifiant un monstre choisi (`attackTribute`) | Insect Queen |
| Invocation depuis la main en payant des LP (`handSpecialSummonPaying`) | Andro Sphinx, Sphinx Teleia |
| Trois Sacrifices obligatoires (`MUST_TRIBUTE_THREE`) | Ulevo, Meteo the Matchless |
| Invocation Normale sans Sacrifice sous condition, propre à la carte (`MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF`) | Swift Gaia the Fierce Knight |
| Déclencheur depuis le Deck (`TRIGGERS_FROM_DECK`) | Theinen the Great Sphinx |
| Invocable Spécialement par une autre carte malgré sa procédure (`FREELY_SPECIAL_SUMMONABLE`) | Rare Metal Dragon |
| Attaque en Défense, monstres compris (`CAN_ATTACK_IN_DEFENSE`, marqueur `attacks_in_defense`) | Total Defense Shogun |

- **Ulevo, Meteo the Matchless** : « gagne le Match » = gagne le duel (le mod n'a pas de Match).

### Produits spéciaux d'octobre 2004 à août 2005 (DB1 à WCS5, SP1C)

`engine/.../cards/special/SpecialScriptsK.java`, `L`, `M`, `N`, tests `SpecialBatchKTest`, `L`, `M`, `N`.

| Mécanique | Cartes |
|---|---|
| 1 Piège activable de la main ce tour (`ctx.allowTrapFromHandThisTurn`) | Makyura the Destructor |
| Procédure qui bannit des monstres du Terrain (`banishingProcedure` + `PROCEDURE_BANISHES_FROM_FIELD`) | Vampire Genesis |
| Monstre qui ne peut pas être Sacrifié ce tour (`ctx.forbidTributeThisTurn`) | Mind Control |
| Toon Invocable normalement (`SpecialScriptsK.toon(effet)`) | Toon Gemini Elf, Toon Goblin Attack Force, Toon Cannon Soldier, Toon Masked Sorcerer |
| Magies annulées par un monstre (`NEGATE_SPELLS`) | Silent Swordsman LV7 |
| Piège-Monstre (`ctx.specialSummonAsTrapMonster(monstre, position)`) : `isMonster()` ET `isTrap()` (`CardInstance.isTrapMonster()`), dans `monsters()` ET `spellTraps()` | Embodiment of Apophis |

Écarts connus :

- **Piège-Monstre** : jamais mis face verso (Book of Moon) ; il n'occupe que la Zone Monstre, donc un script qui teste `zone() == SPELL_TRAP_ZONE` ne le voit pas.
- **Makyura the Destructor** : un seul Piège de la main par tour, consommé même si son activation est annulée.
- **Big Shield Gardna** annule sans maillon visible, comme Mid Shield Gardna.
- **King of Destruction - Xexex, Queen of Fate - Eternia** : « gagne le Match » = gagne le duel, comme Ulevo.
- Decks de démarrage et de structure : un exemplaire de chaque carte (l'API ne donne pas les doubles).

| Mécanique | Cartes |
|---|---|
| Modifie ATK/DEF en Damage Step (`.allowedInDamageStep()` + condition `EffectContext::damageNotYetCalculated`) | Shadow Spell, Aqua Chorus, Metalmorph |
| Détruit à l'Invocation Flip, sans Chaîne, effets tus (`DESTROYED_WHEN_FLIP_SUMMONED`) | Goblin Fan |
| Procédure depuis le Deck seulement (`PROCEDURE_ONLY_FROM_DECK` + `handSpecialSummon`, `ctx.isEquippedWith`) ; bouton client = `ClientCardData.charmer` | Red-Eyes Black Metal Dragon, Metalzoa |

### Enemy of Justice — 60/60 (24q)

| Mécanique | Primitive | Carte |
|---|---|---|
| Fixer les Life Points sans gain ni dommages | `ctx.setLifePoints(player, value)` | Life Equalizer |
| Annuler une Invocation et renvoyer le monstre en main | `ctx.negateSummonToHand(monster)` | Forced Back |
| L'adversaire ne peut pas Invoquer Spécialement / Poser ce tour | `OPPONENT_CANNOT_SPECIAL_SUMMON`, `OPPONENT_CANNOT_SET` (`restrictThisTurn`) | Guard Dog, Searchlightman |
| Annuler un Piège qui cible, sans le détruire | `NEGATE_TARGETING_TRAPS_KEEP` | Cyber Phoenix, Voltech Dragon |
| Moins de Sacrifices pour l'Invocation mais pas pour la Pose | `FEWER_TRIBUTES_NOT_FOR_SET` | Majestic Mech - Ohka, Goryu |
| Question posée hors chaîne par un observateur | `ctx.applyOutsideChain(r)` | Layard the Liberator |
| Jeton qui copie en continu un monstre | compteur `DuelEngine.MIRROR_KEY` | Victory Viper XX03, Power Capsule |
| Victimes au combat renvoyées sous le Deck | `BATTLE_VICTIMS_TO_DECK_BOTTOM` | Amazoness Trainee |
| Procédure qui bannit depuis l'Extra Deck | `PROCEDURE_BANISHES_FROM_EXTRA` | Malefic Stardust Dragon |
| « Pas de Battle Phase » au prochain tour d'un joueur | `ctx.restrictUntilEndOfTurn(NO_BATTLE_PHASE, …)` | Wattlemur |
| Effet d'une Magie du Cimetière au tour suivant, sans coût | compteur `DuelEngine.USABLE_FROM_GRAVE_KEY` | Diamond Dude |
| Après chaque Contre-Piège | `EojScriptsB.afterEachCounterTrapResolves` | Bountiful Artemis, Layard |
| Monstre lié à la présence d'une autre carte | `ctx.watchEvents(Integer.MAX_VALUE, …)` | Aussa, Eria, Hiita, Wynn |

Écarts ouverts :

- Bountiful Artemis, Layard : l'effet s'applique à la fin de la chaîne entière, pas entre deux maillons (comme Spell Absorption).
- Victory Viper XX03 : l'effet est choisi à l'activation, mais la Magie / le Piège à détruire l'est à la résolution, sans ciblage (comme EDOPro).
- Diamond Dude : une Magie dont l'effet dépend d'une valeur choisie en payant son coût (carte défaussée, LP payés) lit 0, puisque le coût n'est pas payé.
- Elemental HERO Necroid Shaman : « Elemental HERO Necroshade » n'est pas dans le mod, il faut un substitut (King of the Swamp).
- Macro Cosmos : « Helios - The Primordial Sun » n'est pas dans le mod, l'Invocation facultative est sans effet.

### Power of the Duelist — 58/58 (24r)

| Mécanique | Primitive | Carte |
|---|---|---|
| Compteurs A : −300 ATK / DEF chacun, au calcul des dommages contre un « Alien » (appliqué par le moteur) | `EffectContext.A_COUNTER` | Alien Grey, Skull, Warrior, Hunter, Mother, Gangi'el, Brainwashing Beam |
| Fusion contact dont les Matériels retournent dans le Deck | `CONTACT_MATERIALS_TO_DECK`, `PotdScriptsC.neos` | Aqua Neos, Flare Neos, Dark Neos |
| Fusion à nombre de Matériels libre (« 1+ monstres Machine ») | `MaterialRules.openEnded`, `ctx.fusionMaterialCount`, `ATTACKS_MONSTERS_PER_FUSION_MATERIAL` | Chimeratech Overdragon |
| Invocation Fusion avec des Matériels déjà envoyés | `ctx.fusionSummonWithSent` | Future Fusion |
| Nom et effets d'un autre monstre jusqu'à la End Phase | `ctx.copyUntilEndPhase` | Neo-Spacian Dark Panther |
| Invocation Normale sans Sacrifice, contre un coût | `ctx.normalSummonWithoutTributes(n)` | Mausoleum of the Emperor |
| 1 seul Sacrifice s'il passe un filtre | `MAY_TRIBUTE_ONE_IF` | Cosmic Horror Gangi'el |
| Invocation chez l'adversaire, sans interdire l'Invocation Normale | `opponentFieldSpecialSummon` | Alien Skull |
| Ne peut pas être bannie / effets impossibles à annuler | `CANNOT_BE_BANISHED`, `EFFECTS_CANNOT_BE_NEGATED` | Miracle Jurassic Egg, Vehicroid Connection Zone |
| Attaque directe aux dommages égaux à l'ATK d'origine | `DIRECT_ATTACK_DAMAGE_IS_ORIGINAL_ATK` | Submarineroid |
| Ce monstre peut encore attaquer | `ctx.canAttackNow` | Ultimate Tyranno |
| Carte et monstre liés (« when this card leaves the field, destroy it ») | `PotdScriptsB.link`, `leftDestroysLinked`, `linkedDestroysThis` | Fossil Excavation, Future Fusion, Common Soul |

Écarts ouverts :

- Synthetic Seraphim : le Jeton arrive toujours en Défense (pas de choix de position).
- Contact : le monstre est demandé avant d'envoyer les « Chrysalis ». Mausoleum of the Emperor : le coût est payé avant de choisir le monstre.
- Future Fusion : Matériels pris dans le Deck sans substitut ; ils ne comptent pas pour De-Fusion.
- Royal Writ of Taxation : une carte n'est « activée » que par l'activation d'une Magie ou d'un Piège.
- Neo-Spacian Dark Panther : pendant la copie, l'image et le texte affichés sont ceux du monstre copié, avec les stats de Dark Panther.

### Produits spéciaux GX02 à GX03 (novembre 2006 à janvier 2007 ; DR3 = réimpressions)

| Mécanique | Primitive | Carte |
|---|---|---|
| Aura qui s'applique depuis le Cimetière | `AURA_FROM_GRAVEYARD` | Phantom Beast Cross-Wing |
| Un autre monstre est détruit à sa place | `DESTROYS_INSTEAD_OF_SELF` | The Six Samurai - Zanji |
| Détruit : posé en Zone Magie/Piège au lieu du Cimetière | `PLACED_AS_SPELL_WHEN_DESTROYED` | Crystal Beast Ruby Carbuncle |

Écarts ouverts :

- Ruby Carbuncle et Zanji : le remplacement est appliqué d'office (le « you can » n'est pas demandé).
- Thunder-Pegasus : seul le monstre attaqué est protégé, pas celui qui attaque.
- Zone Eater : le compte à rebours part à la déclaration d'attaque, même si l'attaque est annulée ensuite.
- Victory Dragon : « gagne le Match » n'a pas d'effet (un duel du mod se joue seul).

### Cyberdark Impact — 60/60

| Mécanique | Primitive | Carte |
|---|---|---|
| Colonnes (terrains en miroir) et déplacement vers une zone voisine | `CdipScripts.column`, `ctx.adjacentFreeZones`, `ctx.moveToAdjacentZone` | Rampaging Rhynos, Storm Shooter, Alien Infiltrator, Senet Switch, Blasting Fuse |
| Interdiction d'Invocation Spéciale selon le monstre, ou pour l'adversaire | `SPECIAL_SUMMON_BLOCKED`, `OPPONENT_SPECIAL_SUMMON_BLOCKED` | 6 Statues-Barrières, Vanity's Ruler |
| Fin de chaîne (longueur, noms répétés) ; chaîne en Main Phase 1 | `DuelEvent.ChainResolved(links, repeatedName)`, `ctx.chainedInMainPhase1` | Iris, Lightning Punisher, Man Beast of Ares, Combo Fighter, Combo Master |
| Effets annulés par les Compteurs A | `NEGATE_A_COUNTER_MONSTERS` | Alien Mars |
| Retirer tous les compteurs | `ctx.removeAllCounters` | Counter Cleaner |
| Retour en main remplacé par le bannissement | `BANISH_INSTEAD_OF_HAND` | Degenerate Circuit |
| Bannie par un effet de l'adversaire | `ctx.banishedByOpponent` | Dimensional Inversion |
| Piège-Monstre qui garde ses effets et se Pose à nouveau | `ctx.returnTrapMonsterToSet` | Cyber Shadow Gardna |

Écarts ouverts :

- Ritual Foregone : le monstre est ensuite considéré comme Invoqué correctement (un effet pourrait le ressusciter).
- Cyber Shadow Gardna : l'ATK/DEF copiée reste jusqu'à son départ ou sa prochaine copie (repart à 0 quand elle se Pose).
- Blast Asmodian : 500 dommages par Magie/Piège enchaînée, au moment de l'activation.
- Un Piège-Monstre banni temporairement reste banni au lieu de revenir.

### Strike of Neos (STON, avec Sneak Peek et Special Edition)

| Mécanique | Primitive | Carte |
|---|---|---|
| Un autre « Six Samurai » détruit à sa place | `DESTROYS_INSTEAD_OF_SELF` | les Six Samurai, Great Shogun Shien |
| L'équipement détruit à la place du porteur | `DESTROYED_INSTEAD` | Legendary Ebon Steed |
| 1 seule Magie/Piège par tour pour l'adversaire | `CARD_CANNOT_BE_ACTIVATED` + compteur sur `ChainLinkAdded` | Great Shogun Shien |
| Interdiction au tour suivant | `restrictUntilEndOfTurn` + test du numéro de tour | Sage of Silence / Stillness |
| « Détruit au combat » retenu au Cimetière | compteur moteur `destroyed_by_battle` | Skyscraper 2 - Hero City |
| Fusion contact de Neos | `PotdScriptsC.neos` | Air / Grand / Glow Neos |
| Après chaque Contre-Piège résolu | `EojScriptsB.afterEachCounterTrapResolves` | Meltiel |
| Rituel payé depuis le Deck | `specialSummonProperly` après envoi des Normaux | Advanced Ritual Art |

Écarts ouverts :

- Great Shogun Shien : une Magie/Piège activée avant que Shien soit face recto n'est pas comptée.
- Six Samurai : le remplacement est appliqué d'office (comme Zanji).
- Flashbang : activable juste après le combat (le moteur n'ouvre pas de fenêtre après le calcul des dommages).
- Alien Psychic, Cu Chulainn, "A" Cell Scatter Burst : comportement du texte, pas de cas de rulings particuliers vérifiés.
### Force of the Breaker (FOTB, Sneak Peek, Special Edition)

| Mécanique | Primitive | Carte |
|---|---|---|
| Monstre mis en Magie Continue (main, Deck, Cimetière, Terrain) | `ctx.placeAsSpell` ; prédicats `FotbScripts.continuousSpell` / `continuous` | Sapphire Pegasus, Crystal Blessing |
| Activer une Magie de Terrain depuis le Deck | `ctx.activateFieldSpell` | Last Resort |
| Dommages de combat divisés par deux pour ce combat | `ctx.halveBattleDamage` | Ancient City - Rainbow Ruins |
| Ne peut pas être Sacrifié par un effet | `CANNOT_BE_TRIBUTED_BY_EFFECTS` | Diabolos, King of the Abyss |
| « A été Sacrifié » (par un effet seulement, ou de toute façon) | `ctx.tributedThisTurn` | Lich Lord, Sword of Dark Rites |
| Invoqué en envoyant une Magie du Terrain | `sendingEachProcedure` | Volcanic Doomfire |
| Envoyé par « Blaze Accelerator » | compteur `blazed` posé par l'Accélérateur | Volcanic Scattershot |

Écarts ouverts :

- Crystal Beast : « you can place it » est appliqué d'office (comme Ruby Carbuncle).
- Crystal Abundance : les monstres à ramener sont choisis avant que le Terrain parte au Cimetière.

## Primitives ajoutées avec PTDN (mécanique → cartes)

| Mécanique | Cartes |
|---|---|
| `CANNOT_BE_TARGETED_BY_OPPONENT_SPELLS_TRAPS` | Belial |
| `PROCEDURE_DISTINCT_NAMES` / `TRIBUTABLE_ONLY_FOR` | Rainbow Dark Dragon / Jetons Doomsday, The Immortal Bushi |
| `EFFECT_DAMAGE_TO_RECOVERY` / `DAMAGE_BECOMES_LP` (ce tour) | Prime Material Dragon / Rainbow Life |
| `DEPARTED_BANISH` / `GRAVEYARD_TO_DECK_BANISHED` / `SHUFFLE_ON_LEAVE` (compteur) | Destiny HERO - Departed / Transmigration Break / Gladiator Beast Darius |
| `RETURNS_TO_HAND_AS_SUBSTITUTE` | Vicious Claw |
| `fusionSummonFromEitherField` / `CHAIN_MATERIAL` / `allowNormalSummonsThisTurn` | Super Polymerization / Chain Material / Chain Summoning |

### Tactical Evolution (TAEV, Sneak Peek) et produits de juillet-août 2007 (PP01, WCPS07, HL04 D)

| Mécanique | Cartes / primitive |
|---|---|
| Gemini (Monstre Normal tant qu'il n'est pas Invoqué une 2e fois) | `CardInstance.isNormalMonster/isDormantGemini`, `NormalSummon` sur le Terrain ; `summonGemini`, `unlockGemini` ; effets « linger_… » pour ce qui survit |
| Compteurs Venin (−500 ATK) | `EffectContext.VENOM_COUNTER`, `RestrictionKind.VENOM_SAPS` (Venom Swamp) |
| 2e Invocation Normale | `allowSecondNormalSummon` (Double Summon), `normalSummonNow(filtre)` (Gemini Summoner) |
| Dommages d'effet nuls pour un joueur ce tour | `preventEffectDamageThisTurn` (Cocoon Veil) |
| Contrôles échangés pendant un combat | `swapForThisBattle` (Mirror Gate) |
| Résiste 1 fois par tour à un effet non ciblant | `ONCE_PER_TURN_UNTARGETED_INDESTRUCTIBLE` (Abyssal Kingshark) |
| Sacrifice Rituel à lui seul | `RITUAL_WHOLE_TRIBUTE` (Ritual Raven) |
| Pas d'Invocation Spéciale par un effet de monstre | `NOT_SPECIAL_SUMMONED_BY_MONSTER_EFFECTS` (Vennominon) |
| Effet rapide depuis le Cimetière | `QUICK` à clé `grave_…` (Necro Gardna) |
| Deux monstres du même archétype en Matériels | `MaterialRules` « 1 "X" monster + 1 "X" monster » (Ojama Knight) |

### Gladiator's Assault (GLAS, 95 cartes, Sneak Peek et Special Edition)

| Mécanique | Primitive | Cartes |
|---|---|---|
| Gemini (2e Invocation Normale) | moteur Gemini de TAEV + `GEMINI_MONSTERS_HAVE_EFFECTS` | Infinity Dark, Slime, Ancient Gear Knight, Alien Hypno, Raptinus, Super Double Summon |
| Sacrifices en plus / Jetons réservés | `MAY_TRIBUTE_ANY_NUMBER_OF`, `restrictTributeToArchetype` | Nimbusman, Sheep Cloud |
| Compteurs Brouillard | `FOG_COUNTER` | « Cloudian », Fog Control, Updraft, Diamond-Dust Cyclone |
| Invoqué par un Gladiator Beast, échange en fin de BP | compteur `by_gladiator`, `GlasScriptsB.swap` | tous les « Gladiator Beast » |
| Effets activés annulés | `NEGATE_ACTIVATED_MONSTER_EFFECTS` | Light/Shadow-Imprisoning Mirror |
| Dommages absorbés | `absorbDamage` | Energy-Absorbing Monolith |
| Retrait de Compteurs A | `GAINS_A_COUNTER_ON_REMOVAL` | "A" Cell Incubator |
| Protection par défausse d'une copie | `DISCARD_COPY_TO_SURVIVE` | Colosseum |
| Fusions génériques / Dark Fusion | `MaterialRules` (texte), `darkFusionOnly` | Raptinus, Evil HERO |

Écarts ouverts : Colosseum défausse sa copie sans demander ; Soul Devouring Bamboo Sword n'a encore aucune « Bamboo Sword » à viser ;
Over Limit rend chaque monstre à son propriétaire ; Phantom of Chaos vérifie « Effect Monster » hors Extra Deck seulement ; les monstres
Gemini au Cimetière ne comptent comme Normaux que pour les cartes GLAS.

## Lot 01 : Starter Decks Jaden / Syrus (YSDJ, YSDS), Jump 2007 (JUMP07)

| Mécanique | Primitive | Carte |
|---|---|---|
| Récupérer 2 monstres « roid » quand Invoquée | `Targeting.exactly(2, …)` sur le Cimetière | Expressroid |
| Revenir de la main / du Cimetière quand un de vos Bêtes est détruit (pas avec elle) | `triggerEvents` + `destroyedOnFieldThisTurn`, `Cost.payLp` | Green Baboon |

Écart ouvert :

- Green Baboon : le Type de la Bête détruite est lu au Cimetière (Type imprimé), pas celui qu'elle avait sur le Terrain (DNA Surgery).

### Produits spéciaux d'août à novembre 2007 (lot 3)

| Mécanique | Primitive | Carte |
|---|---|---|
| 3 Sacrifices obligatoires, Pose comprise | `NEEDS_THREE_TRIBUTES` | The Wicked Eraser, The Wicked Avatar |
| ATK/DEF calculées qui écrasent les autres modifications | `STATS_FIXED` + `originalStats` | The Wicked Avatar |
| Condition propre à l'Invocation Spéciale seulement | `SPECIAL_SUMMON_REQUIRES` | Felgrand Dragon |
| Effets des monstres face recto adverses annulés (Jinzo compris) | `NEGATES_OPPONENT_MONSTERS` | Destiny HERO - Plasma |
| Une carte non Équipement devient Équipement et change le contrôle | `ctx.equipSwitchingControl` | The Mask of Remnants |

### Jump Vol. 6, Limited Edition 1, CP05, DP06, DP07

| Mécanique | Primitive | Carte |
|---|---|---|
| Fusion « Dark Fusion » seulement (ni Polymerization) | `MaterialRules.darkOnly` (d'après le texte), `ctx.darkFusionSummon` | Evil HERO, Dark Calling |
| « 1 nommé + 1 Démon de Niveau 6 ou plus » | `MaterialRules` (motif LEVELED) | Evil HERO Malicious Fiend |
| DEF divisée par 2 | `HALVE_DEF` | The Wicked Dreadroot |
| Non détruit par les Magies seulement | `CANNOT_BE_DESTROYED_BY_SPELLS` | Evil HERO Infernal Sniper |

Écart : une « Bête Cristalline » détruite est rangée d'office en Zone Magie/Piège (pas de choix « Cimetière ») ; Crystal Pair vaut ce
choix en l'envoyant au Cimetière comme coût.

## Promos fin 2007 (lot 05)

| Mécanique | Primitive | Carte |
|---|---|---|
| Effet Rapide obligatoire, ajouté tout seul sur le maillon activé (1 fois par chaîne ; des déclencheurs simultanés : seul le dernier est annulé) | `MANDATORY_CHAIN_RESPONSE` | Light and Darkness Dragon |
| Aussi d'Attribut TÉNÈBRES | `ALSO_DARK` | Light and Darkness Dragon |
| Compteur retiré à la place de la destruction (compteur affiché `CrvScriptsE.COUNTER`) | `COUNTER_INSTEAD_OF_BATTLE_DESTRUCTION` / `_EFFECT_` | Des Mosquito, Metal Shooter |
| Gains de LP adverses changés en dommages | `REVERSE_RECOVERY` | Darklord Nurse Reficule |

### SJCS 2008, DPCT, GLD1, SDDE, promos Jump 2008 (lot 08)

| Mécanique | Primitive | Carte |
|---|---|---|
| Procédure qui mélange tous les monstres du Cimetière | `PROCEDURE_SHUFFLES_GRAVEYARD_MONSTERS` | Exodius the Ultimate Forbidden Lord |
| Nom changé jusqu'à la End Phase | `ctx.renameThisTurn` | Elemental HERO Prisma |
| Effet déclenché par une Invocation Normale | `ctx.activatedOnNormalSummon(link)` | By Order of the Emperor |

Écarts ouverts :

- By Order of the Emperor : la pioche suit toujours l'annulation.


### Tactical Evolution (TAEV, Sneak Peek) et produits de juillet-août 2007 (PP01, WCPS07, HL04 D)

| Mécanique | Cartes / primitive |
|---|---|
| Gemini (Monstre Normal tant qu'il n'est pas Invoqué une 2e fois) | `CardInstance.isNormalMonster/isDormantGemini`, `NormalSummon` sur le Terrain ; `summonGemini`, `unlockGemini` ; effets « linger_… » pour ce qui survit |
| Compteurs Venin (−500 ATK) | `EffectContext.VENOM_COUNTER`, `RestrictionKind.VENOM_SAPS` (Venom Swamp) |
| 2e Invocation Normale | `allowSecondNormalSummon` (Double Summon), `normalSummonNow(filtre)` (Gemini Summoner) |
| Dommages d'effet nuls pour un joueur ce tour | `preventEffectDamageThisTurn` (Cocoon Veil) |
| Contrôles échangés pendant un combat | `swapForThisBattle` (Mirror Gate) |
| Résiste 1 fois par tour à un effet non ciblant | `ONCE_PER_TURN_UNTARGETED_INDESTRUCTIBLE` (Abyssal Kingshark) |
| Sacrifice Rituel à lui seul | `RITUAL_WHOLE_TRIBUTE` (Ritual Raven) |
| Pas d'Invocation Spéciale par un effet de monstre | `NOT_SPECIAL_SUMMONED_BY_MONSTER_EFFECTS` (Vennominon) |
| Effet rapide depuis le Cimetière | `QUICK` à clé `grave_…` (Necro Gardna) |
| Deux monstres du même archétype en Matériels | `MaterialRules` « 1 "X" monster + 1 "X" monster » (Ojama Knight) |

### Light of Destruction (LODT et Sneak Peek) — 100/100

| Mécanique | Primitive | Cartes |
|---|---|---|
| Pièce à effet permanent, repris par un autre | compteurs « coin » / « form » (`LodtScriptsA.coinEffects`) | Arcana Force, Arcana Call, Reversal of Fate, Light Barrier |
| Envois du Deck par un « Lightsworn » | `LodtScriptsB.mill` (compteur « ls_by ») | Garoth, Light Spiral, les End Phases |
| Matériels « "X" + N "Archétype" » | `MaterialRules` (lu dans le texte) | Ultimate Ancient Gear Golem, Gyzarus |
| Nom imposé jusqu'à la End Phase | `ctx.renameThisTurn` | Hero Mask |
| Interdiction d'Invocation / Pose / Flip à un tour donné | `ctx.banNormalSummons` | Spell Gear, Tour of Doom |
| Règles à drapeau | `ONE_FEWER_TRIBUTE`, `SUMMON_LIMIT_TWO`, `DECK_LOCKED`, `UNAFFECTED_BY_TRAPS_AURA`, `SHINE_COUNTERS_INSTEAD`, `NEGATE_OWN_/OPPONENT_EFFECTS_TARGETING`, `CONTROLLER_CANNOT_TRIBUTE_SUMMON` | Simorgh, Summon Limit, Deck Lockdown, Lady in Wight, Realm of Light, The Fool, The Lovers |

Écarts ouverts : Gyzarus n'a pas son Matériel « Bestiari » avant GLAS ; Rainbow Gravity et Golden Bamboo Sword attendent leurs
cartes cibles ; Raging Cloudian reste activable jusqu'à la fin du tour de la destruction ; Tualatin vérifie « Terrain vide » au
lieu des monstres présents au début de la Battle Phase.

### Lot 10 (CP06, LODT Special Edition, Retro Pack, PP02)

| Mécanique | Primitive | Carte |
|---|---|---|
| Attaquants forcés de viser un monstre précis | `LURE` / `LURED` + `MUST_ATTACK` | Terra Firma Gravity |
| Bannir TOUS les monstres acceptés du Terrain et du Cimetière | `PROCEDURE_BANISHES_ALL_FIELD_AND_GRAVEYARD` | Evil Dragon Ananta |
| « Ramené par Monster Reborn » | compteur `LobScripts.RESTORED_BY_REBORN` | Call of Darkness |


## Crossroads of Chaos et produits jusqu'à mars 2009 (CSOC, SDZW, DLG1, DP08, promos)

| Mécanique | Primitive | Carte |
|---|---|---|
| Un seul Type / Attribut par joueur | `ONE_TYPE_PER_PLAYER` / `ONE_ATTRIBUTE_PER_PLAYER` | Rivalry of Warlords, Gozen Match |
| Victime de combat placée au-dessus du Deck | `BATTLE_VICTIMS_MAY_GO_TO_DECK_TOP` | Storm Caller |
| N'attaque que le monstre à la plus haute ATK | `ONLY_ATTACKS_HIGHEST_ATK` | Morphtronic |
| « Peut être traité comme Niveau 2 » (Synchro) | `MAY_BE_LEVEL_2_FOR_SYNCHRO` | Tuningware |
| Contact Fusion depuis les deux Terrains | `CONTACT_SENDS_FROM_EITHER_FIELD` | Chimeratech Fortress Dragon |
| Unique sur tout le Terrain / pas d'ajout Deck→main | `UNIQUE_ON_FIELD` / `NO_SEARCH` | Rai-Jin, Thunder King Rai-Oh |

Écarts ouverts :
- Morphtronic Engine ajoute l'ATK d'origine au lieu de fixer l'ATK au double (diffère s'il y a d'autres modificateurs).
- Iron Chain Coil : le bonus reste si la cible est retournée face verso puis recto.
- Nettles se remplace sans poser la question (« you can »).
- Turbo Synchron peut proposer son 2e effet sans monstre assez faible en main.
- Thunder King Rai-Oh : les cartes de recherche restent activables (sans effet).
- Confusion Chaff : les fenêtres du Damage Step sont sautées, les déclencheurs obligatoires non bloqués.
- Colossal Fighter/Assault Mode : ininvocable tant que « Assault Mode Activate » (CRMS) n'est pas dans le mod.

## CRMS → DTP1 vague 2 (mars à juin 2009) : primitives (mécanique → cartes)

| Mécanique | Primitive | Cartes |
|---|---|---|
| Forme /Assault Mode | `CrmsScriptsA.assaultOnly`, `BANISH_ON_LEAVE` | les 5 formes, Assault Revival |
| Compteurs Magie à la place d'une destruction / comme coût d'Invocation | `SPELL_COUNTER_INSTEAD_OF_DESTRUCTION`, `SPELLCASTERS_SAVED_BY_SPELL_COUNTERS`, `PROCEDURE_REMOVES_SIX_SPELL_COUNTERS` | Citadelle, Defender, Endymion |
| Remplacement « you can » | `MAY_DESTROY_INSTEAD`, `OPTIONAL_DESTROYED_INSTEAD`, `DESTROYS_EQUIP_INSTEAD` | Slingen, Power Tool Dragon, Desert Protector, Mermaid Archer |
| Niveau modifié | `LEVEL_FIXED_KEY`, `LEVEL_COUNTER` (tant que face recto), `changeLevelThisTurn`, `lowerLevelOnField` | Level Warrior, Level Retuner, Star Blast, Descending Lost Star |
| Copie d'un Piège du Cimetière | `canCopyTrap`, `trapTargeting`, `copyTrap` | Fake Feather |
| Cible « autant que le coût » | `Cost.chooseUpTo` + `withSetRule` sur `costValue()` + `chosenAfterCost()` | Red Ogre |
| Matériels Synchro restreints (lus dans le texte) | `MaterialRules.synchro` | Debris Dragon, Royal Swamp Eel, Torapart, « 1 Level 3 non-Tuner » |
| Attribut / Type ajouté, Syntoniseur temporaire | `ALSO_LIGHT`, `TREATED_AS_PLANT`, `TUNER_COUNTER` | Sphere of Chaos, Ivy Shackles, Natural Tune |
| Protection d'un combat, après le calcul | `surviveThisBattle`, `protectBattlersThisBattle`, `afterThisDamageCalculation` | Hedge Guard, Fake Explosion |

Écarts connus : retrait de Compteurs Magie (Citadelle, Defender) appliqué sans demander ; Natural Tune ne fait un Syntoniseur que pour
l'Invocation Synchro ; Fake Feather ne copie que les Pièges Normaux sans coût ; après une modification du duel, un substitut « you can »
est utilisé d'office.

## Lot A (DLDI → TF04) : primitives (mécanique → cartes)

| Mécanique | Primitive | Cartes |
|---|---|---|
| Invocation Normale en plus / Compteur au lieu de LP | `EXTRA_NORMAL_SUMMON`, `COUNTER_INSTEAD_OF_LP` | Brain Research Lab |
| Taxe d'activation des Magies | `SPELL_ACTIVATION_COSTS_500` | Clear World |
| Sacrifice « à la place » au combat (au choix) | `TRIBUTE_INSTEAD_IN_BATTLE` | Cusillu |
| Retour en Attaque à la Standby de son joueur | `banishUntilStandbyInAttack` | Future Visions |
| Magie de Terrain qui copie une autre | `copyUntilEndPhase` (Terrain compris) | Pseudo Space |
| Immortels liés à la terre | `RgbtScriptsF.immortal()` | tous les « Earthbound Immortal » |

## ABPF / TSHD / spéciaux 2009-2010 : primitives (mécanique → cartes)

| Mécanique | Primitive | Cartes |
|---|---|---|
| Effet donné par un Matériel au Synchro obtenu | `SYNCHRO_BONUS_ATK_300`, `SYNCHRO_GUARD`, `SYNCHRO_HAND_PARTNER` | Flare Resonator, Trust Guardian, Eccentric Boy |
| Interdictions de Synchro | `forbidSynchroMaterial`, `NO_SYNCHRO_COUNTER`, `forbidSynchroSummonThisTurn` | Cherry Inmato, lot E |
| Bannie en quittant le Terrain / quand elle est détruite | `banishWhenItLeaves`, `banishWhenDestroyed` | lot E |
| Procédure qui juge les cartes choisies (aucune de trop) | `PROCEDURE_CHECKS_CHOSEN`, `SummonProcedure.discardingLevels` | Machina Fortress |
| Regarder la main avant de résoudre un effet qui la cible | `LOOKS_AT_HAND_WHEN_TARGETED` | Machina Fortress |
| Deux survies au combat par tour | `TWICE_PER_TURN_BATTLE_INDESTRUCTIBLE` | Shield Wing |
| Jusqu'au prochain combat de ce monstre | `Until.END_OF_NEXT_BATTLE` | Gauntlet Warrior |
| Effets / nom donnés tant qu'il reste sur le Terrain | `gainEffectsWhileOnField`, `rename` | The Tyrant Neptune, Djinn |
