# Faire un add-on YGOCraft

Trois niveaux, du plus simple au plus puissant. Tout ce qui suit est montré par l'add-on [`examples/addon`](../examples/addon),
chargé par les serveurs de test de la CI. (Les plugins Bukkit/Paper ne sont pas possibles : YGOCraft est un mod Fabric.)

## 1. Datapack (aucun code)

Fichiers dans `data/<votre_namespace>/…`, formats détaillés dans [FORMATS.md](FORMATS.md).

| Dossier | Ajoute |
|---|---|
| `ygocraft/cards/`, `ygocraft/sets/` | des cartes et des extensions |
| `ygocraft/boosters/`, `ygocraft/rarities/` | des boosters et des produits, des raretés |
| `ygocraft/banlists/` | des cartes interdites ou limitées |
| `ygocraft/biomes/` | les thèmes de deck par biome |
| `function/` | des fonctions qui utilisent les commandes `/ygo` |

À savoir :
- **ID de carte** : unique dans tout le jeu. Pour une carte inventée, prenez au-delà de 900 000 000.
- **Monstres Normaux** : jouables sans code. **Toute carte à effet a besoin d'un script Java** (niveau 2), sinon son
  extension reste verrouillée.
- Une extension datée dans le passé entre dans tout ce qui tire des cartes débloquées : boutique, coffres, bots (pas le cadeau de bienvenue, réservé
  aux boosters de YGOCraft).
- `banlists/*.json` : `{ "forbidden": [id], "limited": [id], "semi_limited": [id] }`. S'ajoute à server.json (le statut le
  plus strict l'emporte), suit `banlist.enforce_in_duels`, prend effet à `/reload`.
- Image d'une carte inventée : champ `image: { "url": "https://…" }` ; sans image, un cadre de secours est dessiné.

## 2. Commandes pour les fonctions

Une fonction de datapack a les droits d'opérateur. Ces commandes visent des joueurs par sélecteur :

```
ygo admin points @a 50
ygo admin card @p 89631139
ygo admin cards @a LOB
ygo admin booster @a 2 ygocraft:lob_classic
ygo admin duel @p bot expert          # beginner, confirmed, expert, master, legend
ygo admin duel Alice Bob              # decks actifs, sans récompense ordinaire
ygo admin shadow send @p              # et « return »
ygo binder @a
unduel @p
```

Les commandes « pour soi » passent par `execute` : `execute as @a run ygo daily` (aussi `ygo career`, `ygo tutorial <leçon>`,
`ygo duel bot`, `ygo me`).

## 3. Mod Fabric (Java)

`fabric.mod.json` :

```json
"entrypoints": {
  "main": ["com.example.MonAddon"],
  "ygocraft:card_scripts": ["com.example.MesScripts"]
},
"depends": { "ygocraft": "*" }
```

Compiler contre le .jar publié (`releases/download/dernier-build/ygocraft.jar`) ; `engine` et `core` sont dans son
`META-INF/jars/` (`compileOnly`).

- **Scripts de cartes** : `CardScriptProvider` enregistre des `CardScript` (exemple : `ExampleCardScripts`). Les aides sont
  listées dans [AGENT_API.md](AGENT_API.md).
- **API serveur** `com.ygocraft.mod.api.YgoApi.get()` (à partir de `SERVER_STARTED`, thread serveur) : cartes, profils, argent,
  dons, boosters, decks, duels 1v1 et 2v2, spectateurs. Chaque méthode est commentée dans l'interface.
- **API client** `com.ygocraft.mod.client.api.YgoClientApi` : dessiner une carte, sa fiche, son nom ; `Theme`.
- **Événements** `com.ygocraft.mod.api.YgoEvents` (thread serveur) :

| Événement | Quand |
|---|---|
| `PROFILE_READY` | le profil d'un joueur qui se connecte est chargé |
| `DUEL_STARTED`, `DUEL_ENDED` | début et fin d'un duel |
| `DUEL_ACTION` | chaque lot d'événements du moteur (`DuelEvent`) : invocations, attaques, LP, **chaînes** (`ChainLinkAdded`, `ChainLinkResolved`, `ChainResolved`). Contient des informations cachées : ne pas les renvoyer telles quelles aux joueurs |
| `BOOSTER_OPENED`, `CARD_GRANTED` | booster ouvert, carte reçue |
| `CURRENCY_CHANGED` | solde d'un joueur connecté modifié (vérifié 2 fois par seconde) |
| `TRADE_PRE` (annulable), `TRADE_POST` | échange |
| `DECK_VALIDATE` | ajouter ses règles de deck |
| `DAILY_QUEST_COMPLETED` | défi quotidien terminé |
| `CAREER_STEP_WON` | palier de carrière franchi |
| `TUTORIAL_COMPLETED` | leçon réussie |
| `SHADOW_SENT` | joueur envoyé au Royaume des ombres |

Le duel guidé du tutoriel ne déclenche pas les événements de duel.

## Pas encore ouvert

Duellistes errants, carrière, défis quotidiens et leçons sont définis en Java (le client les affiche : les ouvrir en JSON
demande de les synchroniser). Pas d'événement pour les replays.
