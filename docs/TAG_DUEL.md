# Duels en 2 contre 2 (Tag Duel) — règles et conception

Demande du propriétaire (2026-12-02) : duels 2v2 lancés depuis la Table de duel (écran 1v1 / 2v2, choix d'équipe, bouton
« Prêt ») ou depuis le Duel Disk (liste des joueurs équipés d'un Duel Disk dans un périmètre). Feuille de route : 24d-bis.

## 1. Quelle règle officielle ?

Konami publie deux règles de Tag Duel différentes :

| | **OCG** (Japon / Asie) | **TCG** (Europe / Amérique) |
|---|---|---|
| Terrain | **un Terrain par équipe** (5 zones Monstre, 5 Magie/Piège, 1 Terrain) | un Terrain par Duelliste |
| Points de vie | **8000 par équipe** | 16 000 par équipe |
| Cimetière / bannies | un par équipe (deux piles, toutes deux « votre » Cimetière) | un par Duelliste, comptés ensemble pour les conditions |
| Main, Deck, Extra Deck | à chaque Duelliste | à chaque Duelliste |
| Qui agit | **un seul joueur actif par équipe** à la fois | les 4 Duellistes peuvent répondre |
| Ordre des tours | A → C → B → D (équipe 1 = A, B ; équipe 2 = C, D) | 1A → 2A → 1B → 2B |
| Battle Phase | (non précisé : règle normale) | interdite aux 3 premiers Duellistes |

Sources : règles TCG de Konami Europe, https://www.yugioh-card.com/eu/play/tag-dueling/ (en vigueur depuis le
5 décembre 2019) ; règles OCG de Konami résumées par YGOrganization, https://ygorganization.com/ocg-tag-dueling/.

**Choix : la règle OCG.** Elle est officielle, elle correspond aux époques des extensions du mod (Terrain partagé, comme
les anciens Tag Duels) et, surtout, elle garde le moteur à **deux camps** : chaque camp est une équipe, et à chaque
instant un seul joueur par équipe agit. Le moteur, ses 690 scripts et leurs ~560 tests restent valables tels quels ; la
règle TCG (4 Terrains, 4 joueurs qui répondent, « choisir un adversaire » pour chaque effet) obligerait à réécrire
presque tous les scripts. Les extensions suivantes ne sont pas concernées.

## 2. Règles retenues (OCG)

1. Deux équipes de deux : équipe 1 = A et B, équipe 2 = C et D. Chacun a sa main, son Deck et son Extra Deck.
2. Chaque équipe a **un** Terrain, **8000 LP** (valeur de `server.json`, comme en 1v1), **un** Cimetière et **une** zone
   bannie (dans le mod : une seule pile par équipe ; chaque carte garde son propriétaire).
3. Ordre des tours : si l'équipe 1 commence, A → C → B → D → A… ; si l'équipe 2 commence, C → A → D → B → C…
   (le premier joueur est tiré au sort comme en 1v1).
4. Joueur **actif** : un joueur devient actif au début de son tour et le reste jusqu'au début du tour de son
   partenaire. Pendant un tour, seuls les deux joueurs actifs agissent (le joueur du tour et l'adversaire qui a joué le
   tour précédent) ; au tout premier tour, l'adversaire actif est celui qui précède le joueur du tour dans la boucle.
5. Le partenaire non actif (**conseiller**) voit la main de son partenaire et le Terrain comme lui ; il ne joue pas.
6. « Vous » = le joueur actif et son équipe ; « votre adversaire » = le joueur actif de l'autre équipe. « Votre main /
   votre Deck » = ceux du joueur actif ; « votre Cimetière / vos cartes bannies / vos monstres » = ceux de l'équipe.
7. Une carte renvoyée en main ou dans le Deck va chez son **propriétaire** (le Duelliste dont le Deck la contenait),
   même s'il n'est pas actif. Les effets du type Sangan (« ajoutez depuis votre Deck ») utilisent le Deck du joueur actif.
8. Premier tour : pas de pioche ni d'attaque (règle normale du mod). Ensuite, chaque joueur pioche dans son propre Deck.
9. Défaite : LP de l'équipe à 0, ou un joueur qui doit piocher avec un Deck vide. Victoire spéciale (Exodia, Destiny
   Board…) : son équipe gagne. Abandon : l'équipe abandonne.

## 3. Conception

### Moteur (`engine/`, 24d-bis-2 — fait)

- `PlayerState` reste « un camp » : Terrain, Cimetière, bannies, LP partagés. Il reçoit **deux sièges** (`Seat`) : main,
  Deck, Extra Deck par Duelliste, et l'indice du siège actif. `hand()`, `deck()`, `extraDeck()` renvoient ceux du siège
  actif : tous les scripts continuent de marcher sans changement.
- `CardInstance` reçoit `ownerSeat` (0 ou 1 dans son camp) : retour en main / dans le Deck chez le bon Duelliste.
- `DuelEngine.start(...)` accepte une configuration Tag (`DuelDeck` par siège, 4 au total) ; au début du tour d'une
  équipe, son siège actif passe au suivant (sauf au tout premier tour de chaque équipe).
- `viewFor` reste par camp ; la vue d'un camp contient en plus la main du siège non actif (visible par l'équipe), et
  pour l'adversaire le nombre de cartes de chaque main / Deck. Un nouveau champ du protocole indique le siège actif de
  chaque camp.
- 1v1 = un seul siège par camp : comportement identique (tous les tests existants doivent rester verts).

### Serveur (`core/` + `mod/`, 24d-bis-3 — fait)

- `DuelSession` reçoit une liste de **4 participants** (UUID → camp + siège). Les actions ne sont acceptées que du joueur
  actif de chaque camp ; les 4 reçoivent la vue de leur camp (`viewFor(camp)`), les spectateurs une vue sans mains.
- Salon d'attente (`TagLobby`, testable en JUnit) : 4 places, choix d'équipe, « Prêt » ; départ quand les 4 sont prêts
  et que chaque équipe a 2 joueurs ; annulation si un joueur part, se déconnecte ou s'éloigne ; deck valide vérifié
  comme en 1v1 (`DuelReadiness`).
- Fin du duel : récompenses / statistiques par joueur, comme en 1v1 (à chacun des 4).

### Table de duel et Duel Disk (24d-bis-4, 24d-bis-5 — fait)

- Table : clic droit → écran « 1v1 / 2v2 ». En 2v2 : deux colonnes (équipe 1, équipe 2), chaque joueur clique sur
  l'équipe qu'il rejoint, bouton « Prêt » ; le duel démarre quand les 4 sont prêts.
- Duel Disk : la liste des joueurs à portée qui ont un Duel Disk (rayon `duel.duel_disk_max_range` de `server.json`, 10 à 20 blocs, déjà utilisé en 1v1). En 1v1, on
  choisit un adversaire (seul changement). En 2v2, on invite 3 joueurs de la liste ; même écran d'équipes et de « Prêt ».

### Écran de duel (24d-bis-6 — fait)

- Votre Terrain (partagé avec votre partenaire), la main du joueur actif de votre équipe (la vôtre ou celle de votre
  partenaire, visible), le nom des 4 joueurs, qui est actif dans chaque équipe et à qui est le tour.

## 4. Limites connues

- Une partie à 4 vrais joueurs n'est testée que par morceaux (moteur, session, salon, écran) : le test du vrai client
  n'a qu'un joueur. À vérifier en jeu à 4.
- Le partenaire conseiller voit la main de son partenaire mais ne peut pas lui suggérer un coup dans l'interface (chat).
- Les effets « regardez la main de votre adversaire » ne voient que la main du joueur actif adverse (règle OCG : c'est
  lui « l'adversaire »).
