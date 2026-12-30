# YGOCraft — Architecture (v0, proposition)

> Mod Fabric (Minecraft Java **26.3**, Java **25**) inspiré de Yu-Gi-Oh!, 100 % Java.
> Ce document est la **référence** que l'IA (et les humains) doivent suivre pour générer
> et assembler le code. Toute nouvelle fonctionnalité doit respecter les frontières de
> modules décrites ici.

---

## 0. Principes directeurs

| Principe | Conséquence concrète |
|---|---|
| **Le serveur fait autorité** | Le client n'envoie que des *intentions* (« je veux activer la carte #12 »). Le serveur valide tout : duel, collection, échanges, monnaie. Le solo utilise le serveur intégré, donc **le même code**. |
| **Moteur de duel pur Java** | `engine/` ne dépend ni de Minecraft ni de Fabric. Testable en JUnit en millisecondes, réutilisable (IA, replays, outils). |
| **Data-driven** | Cartes, extensions, raretés, boosters = JSON dans des datapacks. Le comportement (effets) = Java, lié à la carte par son ID. |
| **Rien de lourd sur le thread serveur** | I/O disque, réseau HTTP, décodage d'images → exécuteurs dédiés. Le thread serveur ne fait que des mutations en mémoire (µs). |
| **Paresseux et borné** | Index léger toujours en RAM ; textes/illustrations chargés à la demande ; caches LRU bornés côté client. |
| **Information cachée filtrée côté serveur** | Un spectateur ou un adversaire ne **reçoit jamais** les octets d'une carte cachée (main, carte face verso). Pas de « cacher dans l'UI ». |

---

## 1. Modules Gradle

```
Yu-Gi-Oh-minecraft-mod/
├── engine/        Java pur — moteur de duel (règles, phases, chaîne, invocations, effets)
├── core/          Java pur — collection, decks, banlist, déblocages, boosters, monnaie, échanges
├── mod/           Fabric — un seul JAR, deux source sets :
│   ├── src/main/      commun + serveur (blocs, items, réseau, persistance, commandes, API)
│   └── src/client/    client uniquement (écrans, rendu, cache d'images, réglages)
└── docs/          architecture, formats, exemples de config
```

### Pourquoi « un JAR, deux source sets » plutôt que deux mods séparés ?
* Fabric Loom (`splitEnvironmentSourceSets`) **garantit à la compilation** que le code serveur ne
  référence jamais une classe client → le même JAR tourne sur un serveur dédié sans crash.
* Les amis téléchargent **un seul fichier**, impossible de mélanger « client 1.2 + serveur 1.3 ».
* On garde quand même la séparation logique « mod serveur / mod client » demandée.

### Vérification de compatibilité de version (handshake)
Pendant la **phase de configuration** de la connexion (Fabric Networking, `ServerConfigurationConnectionEvents`) :

1. Le serveur envoie `ygocraft:handshake { protocol: int, modVersion: "0.1.0", dataHash: long, downloadUrl }`.
2. Le client répond avec sa propre version.
3. Si le client **n'a pas le mod** (aucune réponse / canal inconnu) ou si `protocol` diffère → déconnexion
   avec un message clair : *« Ce serveur requiert YGOCraft 0.1.x — télécharge-le ici : <url> »*.
4. `dataHash` (hash des données de cartes du serveur) permet au client de savoir si son cache disque est à jour.

`protocol` n'augmente que quand le format réseau change ; `modVersion` est informatif.

---

## 2. Moteur de duel (`engine/`)

### 2.1 Paquets
```
engine/src/main/java/com/ygocraft/engine/
├── card/      CardData, CardKind, MonsterData, Attribute, MonsterRace, MonsterFrame,
│              MonsterAbility, SpellType, TrapType, SpellSpeed, CardRepository
├── state/     DuelState, PlayerState, CardInstance, ZoneType, BattlePosition
├── phase/     Phase, BattleStep, DamageStepTiming, TurnStructure
├── summon/    SummonType, SummonRules
├── effect/    EffectDefinition, EffectType, Condition, Cost, Targeting, Resolution,
│              CardScript, CardScriptRegistry
│   └── text/  EffectTextParser, ParsedEffect, EffectClause, ResolutionLink   (ponctuation PSCT)
├── chain/     Chain, ChainLink, ChainRules
├── action/    Action (sealed) : NormalSummon, TributeSummon, SetMonster, FlipSummon,
│              ChangePosition, SetSpellTrap, Activate, DeclareAttack, Pass, NextPhase …
├── event/     DuelEvent (sealed) + DuelListener
├── decision/  PendingDecision (fenêtre de réponse, choix de cibles…), LegalActions
└── DuelEngine (point d'entrée), DuelRandom (seedé → replays déterministes)
```

### 2.2 Modèle d'exécution
* **Machine à états pas-à-pas** : `DuelEngine.submit(playerId, Action)` → valide → mute l'état →
  émet des `DuelEvent` → calcule la prochaine `PendingDecision`. Aucun thread, aucun `sleep`,
  aucune attente bloquante : quand le moteur a besoin d'un joueur, il **s'arrête** et expose
  une décision. Le serveur Minecraft relaie la décision au client, attend le paquet, puis rappelle
  `submit`. → zéro blocage serveur, timeout de tour géré par le mod (ticks).
* **Déterminisme** : toute aléa passe par `DuelRandom(seed)`. Un duel = seed + liste d'actions → replay.
* **Visibilité** : `DuelState.viewFor(viewer)` produit une vue filtrée (joueur A, joueur B, spectateur).

### 2.3 Règles couvertes par le squelette
* **LP** 8000 (configurable), défaite à 0 LP / pioche impossible / effet de victoire.
* **Phases** : Draw → Standby → Main 1 → Battle (Start Step, Battle Step, Damage Step, End Step)
  → Main 2 → End. Pas de pioche au 1er tour du 1er joueur.
* **Damage Step** en 5 sous-étapes : Start of DS, Before damage calculation, During damage
  calculation, After damage calculation, End of DS — avec la restriction : seules les cartes à
  Spell Speed ≥ 2 *modifiant ATK/DEF* ou les Contre-Pièges peuvent être activées (drapeau
  `EffectDefinition.allowedInDamageStep`).
  Après le calcul, les détruits au combat restent sur le Terrain, intouchables, le temps des déclencheurs de ce moment ;
  ils partent au Cimetière à la fin de la Damage Step, et leurs déclencheurs se résolvent encore dedans.
* **Positions** : Recto ATK, Recto DEF, Verso DEF (+ Verso pour Magie/Piège posées).
* **Invocations** : Normale (1/tour), Pose, Sacrifice (Niv. 5-6 = 1, Niv. 7+ = 2), Flip (Invocation
  par retournement), Spéciale (par effet ou procédure intrinsèque : Fusion via *Polymerization*,
  Rituel via Magie Rituelle). Changement de position manuel 1/tour, interdit le tour de l'invocation.
* **Magies** : Normale, Jeu-Rapide, Continue, Équipement, Terrain, Rituelle. **Pièges** : Normal,
  Continu, Contre-Piège. Un Piège / une Magie Jeu-Rapide posé ne peut pas être activé le tour où il est posé.
* **Spell Speeds** : 1 (Magies non Jeu-Rapide, effets d'Ignition, Déclencheurs d'Ignition),
  2 (Jeu-Rapide, Pièges Normaux/Continus, effets Rapides), 3 (Contre-Pièges).
  Pour répondre à un maillon de vitesse *N*, il faut vitesse ≥ max(2, N).
* **Chaîne LIFO** + priorités : le joueur du tour a la priorité ; après chaque activation, l'adversaire
  reçoit une fenêtre de réponse ; la chaîne se résout quand **les deux joueurs passent consécutivement**.
  Les déclencheurs simultanés sont rangés selon SEGOC (joueur du tour d'abord, obligatoires avant optionnels).

### 2.4 Ponctuation des effets (PSCT) — modèle de données
Le texte est la *documentation* ; le comportement est en Java. Mais le texte est **parsé** pour
l'affichage (surlignage coût/cible/résolution) et pour **vérifier** que le script correspond au texte.

| Ponctuation | Sens | Champ du modèle |
|---|---|---|
| `.` | sépare des effets / phrases indépendants | `ParsedEffect.clauses[]` |
| `:` | ce qui précède = **condition d'activation / déclencheur / timing** | `EffectClause.activationCondition` |
| `;` | ce qui précède = **coût et/ou ciblage** (fait à l'activation) ; après = **résolution** | `EffectClause.costOrTarget`, `EffectClause.resolution` |
| « and if you do », « then », « also », « and » | liens de résolution (dépendant, séquentiel, indépendant, simultané) | `ResolutionLink` |
| « When … : you can » vs « If … : you can » | « When » optionnel peut **manquer le timing**, « If » non | `EffectClause.canMissTiming` |
| « Once per turn » / « You can only use this effect … once per turn » | OPT souple / dur | `EffectDefinition.oncePerTurn` |

Les vieux textes (LOB) n'utilisent pas encore le PSCT : le parseur les tolère (clause unique
« resolution ») et le script Java reste la vérité.

### 2.5 Scripts de cartes
```java
public final class MonsterRebornScript implements CardScript {
    public long cardId() { return 83764718L; }
    public List<EffectDefinition> effects() {
        return List.of(EffectDefinition.builder("monster_reborn")
            .type(EffectType.SPELL_ACTIVATION)
            .target(Targeting.oneCard(Filters.inAnyGraveyard().and(Filters.monster())))   // avant « ; »
            .resolve((ctx) -> ctx.specialSummon(ctx.target(0), ctx.controller()))          // après « ; »
            .build());
    }
}
```
* Les **Monstres Normaux** n'ont pas de script. Les cartes « vanilla » (≈ 60 % du LOB) sont donc gratuites.
* Enregistrement via l'entrypoint Fabric `ygocraft:card_scripts` → d'autres mods peuvent ajouter des scripts.
* Les briques communes (`Filters`, `ctx.destroy`, `ctx.draw`, `ctx.specialSummon`, `ctx.changeAtk`…)
  rendent la majorité des 10 000 cartes exprimables en 5-20 lignes.

---

## 3. Données de cartes & visuels pour 10 000+ cartes

### 3.1 Format sur disque (datapack)
```
data/<namespace>/ygocraft/
├── sets/<set>.json              métadonnées d'extension (code, nom, date, booster classique ?)
├── cards/<set>.json             **un fichier par extension** (pas un par carte → ~200 fichiers, pas 10 000)
├── rarities/<table>.json        poids de tirage par rareté
└── boosters/<booster>.json      composition d'un booster (slots, pool, prix)
```
Voir `docs/formats/` et `mod/src/main/resources/data/ygocraft/ygocraft/` pour les exemples réels.

### 3.2 Côté serveur
* Au `/reload` (ou démarrage), un `CardDataLoader` (Fabric `SimpleSynchronousResourceReloadListener`
  → remplacé par un reload **asynchrone** `IdentifiableResourceReloadListener`) lit les JSON **hors
  thread serveur** et construit :
  * `CardIndex` : `long id → CardData` compact (≈ 10 000 × ~1 Ko ≈ 10 Mo : acceptable côté serveur).
  * `SetIndex` : set → ids, date de sortie.
  * `dataHash` par extension (xxHash/CRC64 du JSON normalisé).
* Les textes multilingues sont gardés tels quels (String) ; le parse PSCT est **paresseux** (au premier affichage).

### 3.3 Côté client (le point critique)
1. **Index léger à la connexion** : le client ne reçoit que `{set → hash, nb cartes}` (~quelques Ko).
2. **Cache disque** : `.minecraft/ygocraft-cache/data/<set>-<hash>.json.gz`. Si le hash correspond →
   aucun transfert. Sinon → demande au serveur, envoi en **paquets fragmentés** (≤ 32 Ko, débit limité
   pour ne pas saturer la connexion), uniquement pour les extensions nécessaires (classeur ouvert,
   cartes du duel en cours).
3. **Illustrations** (`ImageCache`, client uniquement) :
   * Source configurable par le serveur (`image_source` du handshake) : miroir du serveur, CDN perso
     ou API publique (YGOPRODeck : `https://images.ygoprodeck.com/images/cards{_small}/{id}.jpg`).
     **Règle YGOPRODeck : télécharger une fois et stocker localement, pas de hotlink en boucle** → c'est
     exactement ce que fait le cache disque.
   * `HttpClient` + exécuteur borné (4 téléchargements simultanés, ~10 req/s max), **file à priorité**
     (carte affichée > page visible > préchargement), déduplication des requêtes en cours.
   * Cache disque `.minecraft/ygocraft-cache/images/{small|full}/{id}.jpg` (permanent, purge LRU au-delà
     d'un quota configurable, ex. 1 Go).
   * Décodage JPEG → `NativeImage` **hors thread de rendu** ; upload GPU (`DynamicTexture`) sur le thread
     de rendu en budget par frame (ex. 4 uploads/frame) → pas de saccades.
   * **Cache mémoire LRU borné** : ~256 miniatures + ~24 illustrations pleines ; à l'éviction, la texture
     GPU est libérée (`close()`).
   * **Secours par le serveur** (`images.server_fallback`) : si le site d'images ne répond pas (réseau, 5xx, 429),
     le client demande l'image au serveur Minecraft (`ImageRequest`), qui l'envoie en morceaux (`ImageChunk`, 128 Ko)
     depuis sa copie `ygocraft-images/`, ou la télécharge lui-même. Le site est ensuite sauté 5 min par le client.
     Le serveur ne télécharge que ses propres URL (modèles de la config, images de ses boosters), jamais une URL
     choisie par un client ; 16 demandes en cours au plus par joueur. `/ygo admin images download` remplit la copie
     à l'avance. Aucune image dans le .jar (`core/images/ImageMirror`, `mod/images/ServerImages`).
   * **Repli immédiat** : tant que l'image n'est pas prête, on dessine un cadre procédural (couleur selon
     type : Normal = jaune, Effet = orange, Fusion = violet, Rituel = bleu, Magie = vert, Piège = rose)
     + nom, niveau, ATK/DEF et texte. Le texte est donc **toujours lisible tout de suite**.

### 3.4 Solo
Serveur intégré = même chemin. Le transfert « serveur → client » des données est court-circuité
(même JVM : lecture directe de l'index), les images passent par le même `ImageCache`.

---

## 4. Déblocages, bannissements, boosters (serveur uniquement)

Fichier `config/ygocraft/server.json` (exemple complet : `docs/config/server.example.json`).

* **Déblocage par date** : une extension est disponible dans les boosters si `release_date <= unlock.current_date`.
  `current_date` peut être fixe (`"2002-06-01"`) ou `"auto"` avec une `start_date` + `days_per_set` pour simuler
  une progression du format.
* **Exceptions** : `force_unlock` / `force_lock` acceptent des **codes d'extension** (`"LOB"`) ou des **IDs** de carte.
  Ordre d'application : `force_lock` > `force_unlock` > règle de date.
* **Banlist** : `banlist.forbidden` / `limited` / `semi_limited` (IDs). Les cartes restent **possédables et
  obtenables** ; seules la validation de deck et l'entrée en duel les refusent.
  `banlist.use_recommended` (vrai par défaut) y ajoute la liste conseillée livrée avec le mod
  (`mod/src/main/resources/ygocraft/banlist.recommended.json`, raisons : `docs/banlists/recommandee.md`) ; le statut le plus strict l'emporte.
* **Boosters classiques** : seuls les fichiers `boosters/*.json` avec `"category": "classic"` sont achetables ;
  `special`/`event` sont exclus du magasin standard. Chaque slot tire une rareté selon les poids de la
  table de rareté (`rarities/*.json`), puis une carte uniforme parmi les cartes **débloquées** de cette
  rareté dans le pool. Si la rareté tirée n'a aucune carte débloquée → repli sur la rareté inférieure.

---

## 5. Collection, Classeur, Decks, Monnaie, Échanges (`core/` + `mod/`)

### 5.1 Profil joueur (serveur)
```
PlayerProfile { uuid, collection: Map<cardId, count>, decks: Map<deckId, Deck>, wallet: long, revision }
```
* Stocké dans `<world>/ygocraft/players/<uuid>.json`. Écriture **asynchrone** (exécuteur mono-thread),
  **atomique** (fichier `.tmp` puis `ATOMIC_MOVE`), sauvegarde marquée « sale » puis flush toutes les 30 s
  et à la déconnexion / arrêt.
* Aucune carte n'est un item physique. Seuls existent : l'item **Classeur**, l'item **Duel Disk**, le bloc
  **Table de duel** et éventuellement des items « Booster » scellés.

### 5.2 Classeur (item)
* Objet ordinaire, lié à personne : aucune carte dedans, il ouvre la collection de celui qui clique.
* Clic droit → le serveur envoie une **page** de la collection (ids + quantités, 60 cartes/page, filtres
  serveur : extension, type, rareté, recherche texte) → écran client `BinderScreen` qui affiche les
  miniatures via `ImageCache`.
* Onglet **Decks** dans le même écran : créer / renommer / dupliquer / supprimer / éditer (glisser depuis la collection).

### 5.3 Règles de deck (`DeckRules`, configurables)
Main 40-60, Extra 0-15, Side 0-15, max 3 exemplaires (main+extra+side), limites de la banlist
(0/1/2), cartes **débloquées** obligatoires si `require_unlocked_in_deck`, et **jamais plus
d'exemplaires que possédés**. `DeckValidator` renvoie une liste de `DeckProblem` (code + carte +
message traduisible), jamais une simple booléenne → l'UI explique *quoi* corriger.

### 5.4 Monnaie
`wallet` (entier, pas de flottants). Gains configurables (victoire, défaite, quotidien) ; dépense : boosters.
Toute modification passe par `EconomyService` (journalisée).

### 5.5 Échanges atomiques
1. A propose (cartes + quantités + monnaie éventuelle), B accepte → les deux confirment (verrou de 3 s
   anti-arnaque après la dernière modification de l'offre).
2. `TradeService.execute` : verrouille les deux profils **dans l'ordre des UUID** (pas d'interblocage),
   revérifie la possession, applique débit + crédit **en mémoire en une seule section critique**,
   incrémente `revision`, puis marque les deux profils à sauvegarder. Échec à n'importe quelle vérif → rien n'est modifié.
3. `DeckReconciler` : pour chaque deck de l'expéditeur, si le deck contient plus d'exemplaires que possédés,
   l'excédent est retiré (Side d'abord, puis Extra, puis Main) et le joueur reçoit un résumé.
4. Avant **tout** duel : `DeckValidator` est relancé (une banlist ou un déblocage a pu changer). Deck invalide →
   duel refusé avec le message détaillé (ex. *« Deck “Dragons” : 38/40 cartes en Main Deck — ajoutez 2 cartes ;
   Change of Heart est interdite (banlist) »*).

---

## 6. Extensibilité : datapacks & API Java

Guide pour les auteurs d'add-ons : [ADDONS.md](ADDONS.md) ; exemple testé en CI : `examples/addon`.

* **Datapacks** : n'importe quel datapack peut ajouter `cards/`, `sets/`, `rarities/`, `boosters/`
  sous son propre namespace. Les IDs de carte sont globaux (`long`) ; un conflit d'ID = erreur de chargement explicite.
* **API** (`com.ygocraft.api`, stable, versionnée) :
  * `YgoApi.cards()` (lecture de l'index), `YgoApi.profiles()`, `YgoApi.economy()`, `YgoApi.boosters()`, `YgoApi.duels()`.
  * Événements Fabric (`Event<T>`) : `YgoEvents.DUEL_STARTED`, `DUEL_ENDED`, `DUEL_ACTION`,
    `BOOSTER_OPENED`, `CARD_GRANTED`, `TRADE_PRE` (annulable), `TRADE_POST`, `DECK_VALIDATE`
    (ajout de règles de format perso).
  * Entrypoint `ygocraft:card_scripts` (interface `CardScriptProvider`) pour fournir des scripts d'effets.
* **Version 2** (`com.ygocraft.mod.api`, thread serveur) :
  * Duel organisé `startDuel(DuelRequest)` / `cancelDuel` / `isDueling` / `duelOf` ; `validateDeck`, `activeDeck`
    (`ignoreBanlist` : sans la banlist du serveur, pour un tournoi qui a la sienne).
    En 2v2 : `startTagDuel(TagDuelRequest)` ; `winner` = premier joueur de l'équipe gagnante.
    `spectate(viewer, duelist)` : observation sans limite de distance, arrêtée par Échap ou par un duel à jouer.
  * Boosters scellés `giveableBoosters` / `giveSealedBooster` ; événement `PROFILE_READY`.
  * `grantOnce` : le profil garde les numéros de don et le total de boosters dus ; le total déjà remis est une pièce
    jointe du joueur, écrite avec son inventaire (ni perte ni doublon après un arrêt).
  * Client : `com.ygocraft.mod.client.api.YgoClientApi` (`drawCard`, `cardName`).

---

## 7. Table de duel, Duel Disks, spectateurs

* **Table de duel** (bloc, 3 × 2 blocs quand un joueur la pose ; d'un seul bloc pour les anciennes) : deux places. Deux joueurs à côté qui cliquent → choix du deck →
  validation → duel. Les autres joueurs dans un rayon configurable peuvent cliquer pour **observer**.
* **Duel Disk** (item) : clic droit en visant un joueur à ≤ `duel_disk.max_range` blocs (défaut 15,
  borné 10-20) → demande de duel ; s'ils s'éloignent au-delà pendant le duel → avertissement, puis
  abandon après `leave_grace_seconds`.
* **Hologrammes** : les monstres apparaissent dans le monde. `HologramService` (serveur) envoie 2×/s aux joueurs proches
  une scène calculée par `core/hologram/HologramScene` depuis la seule vue spectateur (face verso = dos, sans
  identifiant, même pour son propriétaire) ; `HologramRenderer` (client) la dessine. Réglage joueur `holograms`.
* **Spectateurs** : reçoivent uniquement la `PublicView` (cartes face recto, nombre de cartes en main/deck,
  LP, chaîne). Le filtrage est fait **dans le moteur**, avant sérialisation.

---

## 7 bis. Lieux à découvrir (`places`)

Boutique de cartes (vendeur, coffre), arène (table de duel, duelliste, coffre, estrade du champion), ruines (table,
coffre) et zone de duel (plateforme à deux camps, table, duelliste, coffre) : structures de l'Overworld en datapack, sous `data/ygocraft/…/places`.

* **Rareté** : un datapack remplace `worldgen/structure_set/places_{shop,arena,ruins,zone}.json` (`spacing` / `separation`
  en chunks) ; **biomes** : `tags/worldgen/biome/has_structure/places/*.json` ; **butin** : `loot_table/chests/places/*.json`.
* **Dessin** : `tools/places/PlacesStructures.java` écrit `structure/places/*.nbt` (`java tools/places/PlacesStructures.java`).
* **Ancrage du champion** : chaque arène pose une entité `minecraft:marker` étiquetée `ygocraft.places.champion` sur son
  estrade (`Places.championAnchors(level, zone)`, ou `@e[type=marker,tag=ygocraft.places.champion]`).
* **Élévateur de duel** (`ygocraft:duel_lift`, états `height` 1-10, jamais au-delà de la limite du monde ; recette à l'orichalque et `up`) : poser le pied dessus le fait monter ou
  redescendre en travelling ; en haut sans personne autour, il redescend seul ; clic droit en bas = hauteur.
* **Duellistes d'un lieu** : étiquette `ygocraft.places.resident` = ne repart jamais et reste près de sa place.

---
## 7 bis. Royaume des ombres (`mod/shadow/`, `core/shadow/ShadowRules`)

* Un duel PERDU contre un duelliste errant envoie dans la dimension `ygocraft:shadow_realm` (inventaire jamais touché,
  retour à la position exacte, pas de mort là-bas). État par joueur sauvegardé avec le monde (`ShadowStore`).
* Sorties : une classe `ShadowExit` chacune (`ShadowRealm.EXITS`). Jamais d'envoi sans au moins une sortie activée.
* Réglages `shadow_realm` de server.json ; opérateurs : `/ygo admin shadow send|return [joueur]`.
* Monde : données dans `data/ygocraft/{dimension,worldgen}` ; éléments naturels `ShadowFeature`, ruines `ShadowRuin`
  (code, un coffre dans chacune), envoi par `ShadowRealm.sendToShadowRealm` seul (événement `SHADOW_SENT`), rivières et lacs d'eau noire (sang dans l'ossuaire), sans océan.
  Seul monstre : le spectre (`WraithEntity`, réglage `monsters`) ; duellistes errants en veste noire. En surface uniquement des blocs du mod ; le vanilla sombre n'apparaît que dans les ruines et le sous-sol.
* Textures : `tools/ShadowArt`. Ciel : `ShadowSkyMixin` (décor).

## 8 & 9. Interface de duel et aides (à détailler à l'étape suivante)

* `DuelScreen` (client, `Screen` dédié, pas de conteneur) : terrain 2×(5 monstres + 5 M/P + Terrain + Extra/GY/Deck/Bannies),
  LP animés, pile de chaîne visible à droite, panneau de détail de carte (illustration + texte PSCT colorisé).
* **Fenêtres de réponse** : le serveur envoie `PendingDecision.RespondWindow { trigger, activableCardIds }`.
  Le client affiche *« Voulez-vous répondre à cette action ? [Choisir une carte] / [Passer] »* et fait briller
  les cartes de `activableCardIds`. Réglage client `assist.responsePrompts` / `assist.highlight` (désactivables).
  Mode avancé : passage automatique si aucune carte activable (sans révéler qu'il y en a ou non → délai aléatoire court).
* **Réseau** : paquets `CustomPayload` (Fabric Networking) ; état initial complet filtré puis **événements
  incrémentaux** ; numéro de séquence pour resynchroniser.

---

## 10. Feuille de route
1. ✅ Architecture, formats, squelette moteur + core (ce commit).
2. Moteur : fenêtres de réponse dans toutes les (sous-)étapes, SEGOC, rejeu d'attaque, limite de main, Fusion ;
   les 5 derniers scripts LOB (Polymerization, Swords of Revealing Light, Dragon Capture Jar, Two-Pronged Attack, Exodia).
3. Mod : chargement datapack, profils, Classeur + écran collection, deck builder.
4. Boosters, monnaie, échanges, config serveur.
5. Table de duel, Duel Disk, réseau de duel, `DuelScreen`, aides de réponse.
6. Importeur Java (`tools/`) pour générer les extensions suivantes depuis une API publique.

## 11. Invocations spéciales de l'Extra Deck et autres (prévues)

Le moteur est conçu pour toutes les mécaniques, même si le premier set n'utilise que la Fusion et le Rituel :

| Mécanique | Données de carte | Zones / état | Procédure (action moteur) |
|---|---|---|---|
| Fusion | matériels listés (script) | Extra Deck | `FusionSummon` via Polymerization (main/terrain → GY), Fusion de contact |
| Rituel | Niveau | Main | Magie Rituelle + sacrifices dont le total des Niveaux est suffisant |
| Synchro | Niveau, capacité Syntoniseur | Extra Deck | 1 Syntoniseur + non-Syntoniseurs, somme des Niveaux = Niveau |
| Xyz | Rang (pas de Niveau) | Extra Deck ; matériels superposés | N monstres de même Niveau ; unités de matériel détachables (coûts) |
| Pendule | Échelle gauche/droite (« pend_scale4 » la modifie) | 2 zones Pendule à part (Master Rule 3, indices 5/6 des zones M/P) ; Extra Deck face recto, Invocable dans toute zone libre | Échelle = activation de Magie (chaînable) ; Effets Pendule = clés « pend_ » ; Invocation Pendule 1×/tour, Niveaux strictement entre les Échelles, Attaque ou Défense au choix |
| Lien | Note Lien, flèches | 2 zones Monstre Extra ; zones pointées | matériels dont la somme (Lien comptant pour sa note) = Note Lien |

Chaque procédure = une `Action` dédiée + une `PendingDecision` de choix des matériels (surbrillance dans l'UI).
