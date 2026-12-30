# Interface de duel & synchronisation réseau

Complète `ARCHITECTURE.md` §8-9. Tout ce qui est décrit ici est découpé en deux couches :

| Couche | Où | Dépend de Minecraft ? | Testée en JUnit ? |
|---|---|---|---|
| Protocole (messages + codec binaire) | `core/…/protocol` | Non | Oui |
| Session de duel serveur (diffusion, filtrage, timeouts) | `core/…/duel` | Non | Oui |
| Modèles client (état, invite de réponse, mise en page) | `mod/src/client/…/duel` | Non | Compilés en CI |
| Transport Fabric (payload unique `ygocraft:main`) + `DuelScreen` (rendu) | `mod/` | Oui | — |

Garder le maximum hors de Minecraft rend le code testable et le rend résistant aux changements d'API entre versions.

---

## 1. Transport

* **Un seul canal** Fabric `ygocraft:main` dans chaque sens, transportant un `byte[]`.
  Le premier varint est l'identifiant de message (`MessageType`), le reste est encodé par `ProtocolCodec`.
* Avantages : un seul payload Fabric à enregistrer, codec 100 % Java testé, versionné par `protocol_version`.
* Taille : un instantané de duel complet ≈ 1-2 Ko (≤ 80 cartes visibles × ~15 octets). On envoie donc
  **l'instantané filtré complet** à chaque changement (+ la liste des événements pour les animations) :
  pas de diff à resynchroniser, pas de dérive possible entre client et serveur.
* Limites anti-abus : message entrant > 8 Ko → rejeté ; > 20 actions/s par joueur → ignorées.

## 2. Messages

### Client → Serveur
| Message | Contenu | Règle |
|---|---|---|
| `DuelAction` | `duelId`, `expectedSeq`, `Action` | refusé si le joueur n'est pas duelliste, ou si `expectedSeq ≠ seq` (double clic, action périmée) |
| `CollectionRequest` | `page`, `CollectionQuery.Filter` | page du Classeur calculée par le serveur |
| `DeckEdit` | `op` (OPEN / CREATE / RENAME / DUPLICATE / DELETE / SET_ACTIVE / ADD_CARD / REMOVE_CARD), `deckId`, `name`, `cardId`, `section` | appliqué par `DeckEditor` sous le verrou du profil ; refus = clé `ygocraft.deck.error.…` |

### Serveur → Client
| Message | Contenu |
|---|---|
| `CollectionPage` | page de la collection (entrées, filtre, attributs/types/niveaux présents) |
| `DeckState` | résumés des decks (nom, tailles, valide ?), deck actif, deck affiché (Main/Extra/Side), `DeckProblem` du validateur, erreur éventuelle |
| `DuelOpened` | `duelId`, `seat` (0, 1 ou -1 = spectateur), noms des duellistes → ouvre `DuelScreen` |
| `DuelSnapshot` | `duelId`, `seq`, `DuelView` **filtrée pour ce destinataire**, `events` (pour animer) |
| `DuelPrompt` | `duelId`, `seq`, `kind` (OPEN / RESPOND / TRIGGER / WAIT), `actingPlayer`, `trigger`, effets activables + cibles légales, `deadlineSeconds` |
| `ActionRejected` | `duelId`, `seq`, clé d'erreur traduisible |
| `DuelClosed` | `duelId`, vainqueur, clé de raison |

Le joueur qui n'a pas la main reçoit `WAIT` **sans** liste d'effets : l'adversaire ne sait jamais si vous
avez une carte activable. Les spectateurs reçoivent la vue `SPECTATOR` (aucune main, aucune carte face verso).

### Information cachée — règles strictes
1. Seul `viewFor(seat)` produit une vue envoyable ; `CardInstance` n'est jamais sérialisé.
2. Les événements ne contiennent que des `uid`, jamais d'ID de carte.
3. Une carte qui retourne dans le Deck reçoit un **nouvel uid** (`DuelState.moveCard`) : sinon l'adversaire
   pourrait la reconnaître quand elle est piochée plus tard.
4. Les cartes du Deck ne sont jamais envoyées, sauf la carte du dessus de chaque Deck quand les Decks sont retournés
   (Convulsion of Nature, `DuelState.decksFaceUp`) : `CardView` en zone `DECK`, visible par tous.
5. `CardView.level` (protocole 27) : Niveau ACTUEL d'un monstre visible par ce joueur (A Legendary Ocean le réduit) ;
   0 = inconnu, le client prend alors le Niveau imprimé. Le client s'en sert pour le nombre de Sacrifices.

## 3. Session de duel (serveur)

`DuelSession` enveloppe un `DuelEngine` et renvoie une liste de `Outbound(destinataire, message)` ;
le mod se contente de les envoyer. Elle gère :
* **`seq`** incrémenté à chaque changement d'état ;
* **timeouts** (en ticks serveur, pas de thread) : fenêtre de réponse expirée → *Passer* automatiquement ;
  déclencheur optionnel → *Ne pas activer* ; tour expiré → phase suivante ; 3 expirations → abandon ;
* **spectateurs** : ajout/retrait à tout moment, reçoivent immédiatement l'instantané courant.

Le mod ajoute autour : portée du Duel Disk (distance vérifiée toutes les 20 ticks, avertissement puis
abandon après `leave_grace_seconds`), déconnexion = abandon après 60 s, récompenses de fin de duel.

## 4. Écran de duel (`DuelScreen`, client)

```
┌──────────────────────────────────────────────────────────────────────────────┐
│ [Adversaire  LP 8000]        ▢ ▢ ▢ ▢ ▢  (main adverse, dos)          [Phase] │
│ ┌──────────┐   GY Deck   ▢ ▢ ▢ ▢ ▢   Terrain                       ┌───────┐ │
│ │ Détail   │   Ban Extra ▢ ▢ ▢ ▢ ▢                                 │ Chaîne│ │
│ │ carte    │   ───────────────── Barre de phase ─────────────────   │  CL3  │ │
│ │ (illus.  │   Terrain   ▢ ▢ ▢ ▢ ▢   Ban Extra                     │  CL2  │ │
│ │ + texte) │             ▢ ▢ ▢ ▢ ▢   GY  Deck                      │  CL1  │ │
│ └──────────┘                                                       └───────┘ │
│ [Vous  LP 8000]            ▣ ▣ ▣ ▣ ▣ ▣  (votre main)                         │
│        ┌───────────── Voulez-vous répondre à cette action ? ─────────────┐   │
│        │        [ Choisir une carte ]            [ Passer ]               │   │
│        └─────────────────────────────────────────────────────────────────┘   │
└──────────────────────────────────────────────────────────────────────────────┘
```
* Positions calculées par `DuelLayout` (proportionnelles, cartes au ratio 59:86) → s'adapte à toute
  taille de fenêtre et à l'échelle d'interface.
* **Panneau de détail** : illustration via `CardImageCache` (cadre coloré + texte immédiatement si l'image n'est
  pas encore là), nom, type, ATK/DEF, et texte d'effet coloré selon la ponctuation PSCT :
  condition (avant `:`) en orange, coût/cible (avant `;`) en bleu, résolution en blanc.
* **Monstres** : Recto DEF / Verso DEF dessinés tournés de 90° ; ATK/DEF effectives sous la carte
  (vert si augmentées, rouge si diminuées).
* **Chaîne** : pile verticale à droite, CL1 en bas ; le maillon en cours de résolution clignote.
* **Animations** : pilotées par `events` (pioche, invocation, destruction, dégâts flottants) ; l'état affiché
  est toujours celui de l'instantané → une animation sautée ne désynchronise jamais rien.

## 5. Aides « style Master Duel » (`ResponsePrompt`)

| Situation (`kind`) | Invite affichée | Surbrillance |
|---|---|---|
| `RESPOND` avec effets activables | « Voulez-vous répondre à cette action ? » + description du déclencheur — **[Choisir une carte] / [Passer]** | cartes activables (contour doré pulsé) |
| `RESPOND` sans effet activable | « Aucune réponse possible » — **[Passer]** (ou passage auto si activé) | — |
| `TRIGGER` | « Activer l'effet de X ? » — **[Activer] / [Ne pas activer]** (2e bouton seulement si optionnel) | la carte + ses cibles légales |
| `OPEN` | barre discrète « À vous de jouer » + bouton **[Phase suivante]** | cartes jouables |
| `WAIT` | « L'adversaire réfléchit… » + compte à rebours | — |

Après « Choisir une carte » → clic sur une carte en surbrillance → si l'effet cible, les cibles légales
s'allument et un compteur « 1/2 cibles » s'affiche → **[Confirmer]**.

Réglages client (`ClientSettings`) : `responsePrompts`, `highlightPlayable` désactivables ;
`autoPassWhenNone` passe tout seul après un délai **aléatoire** (0,6-1,5 s) pour ne pas révéler
à l'adversaire qu'on n'avait rien. Ces réglages ne changent jamais les règles côté serveur.

## 6. Autres écrans (mêmes principes)
* **Style commun** « Tombeau du Pharaon » : `client.api.Theme` (couleurs, murs, panneaux, boutons, champs, textes qui rétrécissent), textures
  `gui/sprites/tomb/`. Tout écran, aussi ceux de YGO Academy, passe par lui ; aucune couleur ni cadre à part. `ThemeClientTest`
  capture chaque écran en fr et en, de 320×240 à 1920×1080 (CI : 320×240 seulement), et clique dans le Classeur avec la vraie souris.
* `CareerScreen` (bouton à la coupe à droite du livre de recettes, inventaire de survie, ou `/ygo career` ; facultatif) : carrière solo (`core/career/Career`, progression `career` du profil) ; messages
  `CareerChallenge` (C2S 30) / `CareerState` (S2C 140).
* `BinderScreen` (clic droit sur le Classeur) : grille paginée (le serveur envoie 40 cartes/page). Filtres cumulables
  calculés par le serveur (`CollectionQuery.Filter`, transmis tel quel dans `CollectionRequest`, masques de bits) :
  type de carte, attribut, niveau, type de monstre, sous-type de Magie/Piège + recherche par nom — OU à l'intérieur d'un
  critère, ET entre critères. Tri par type / nom / niveau / ATK / DEF / nombre, croissant ou décroissant (Magies/Pièges
  toujours en fin pour niveau/ATK/DEF). La page renvoie aussi les attributs / types / niveaux présents dans la collection
  pour ne proposer que des choix utiles. Panneau « Filtres » : une liste déroulante par critère (`drawField` / `drawMenu`).
  Onglet **Decks** (même écran) : le panneau de droite devient le gestionnaire (nom modifiable, Utiliser en duel, menu « Actions » :
  Renommer / Dupliquer / Couverture / Exporter / Importer / Supprimer avec confirmation ; Ajout au Main ou au Side), problèmes du
  `DeckValidator`, cartes en images à la suite dans l'ordre Monstres, Magies, Pièges (survol = fiche complète au milieu, ou en bulle sous 470 de large ; clic = retirer un exemplaire). Clic sur une carte de la collection = l'ajouter
  (refus immédiat si plus d'exemplaires que possédés, > 3 copies ou section pleine). `/ygo duel` utilise le deck actif,
  revalidé à chaque duel (refus détaillé dans le chat s'il est invalide) ; sans deck actif → deck de prêt aléatoire.
* `TradeScreen` (`/ygo trade <joueur>` puis [Accepter]) : collection à gauche (clic = offrir), mon offre / son offre + pièces à droite ; double confirmation « Prêt » puis « Confirmer », verrou de 3 s après toute modification ou mise en Prêt ; messages `TradeAction` (C2S 6) / `TradeState` (S2C 109). Fermer l’écran = annuler.
* `ShopScreen` : boosters `classic` débloqués, prix, probabilités affichées (`BoosterOpener.slotOdds`), ouverture animée.

## Handshake de version (étape 11)

Canal dédié `ygocraft:handshake`, pendant la phase de **configuration** (avant l'entrée dans le monde) :
serveur → `ServerHello` (protocole, version, lien de téléchargement, URLs d'images) ; client → `ClientHello`
(protocole, version, langue). Protocole différent, ou client sans le mod (si `client_requirement.required`) :
déconnexion avec un message traduit (repli anglais pour un client sans le mod) contenant le lien de téléchargement.
Le format de ces deux messages est **gelé** (`core/protocol/Handshake`) : on ne peut qu'ajouter des champs à la fin.
