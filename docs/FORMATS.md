# Formats de données (datapacks)

Tous les fichiers vivent dans `data/<namespace>/ygocraft/…` d'un datapack ou d'un mod.
`format` = version du format (refus explicite au chargement si inconnue).

## `cards/<set>.json` — une extension = un fichier
| Champ | Type | Notes |
|---|---|---|
| `id` | long | Passcode officiel (8 chiffres). **Clé globale unique** ; sert aussi à l'illustration. |
| `alias` | long | Facultatif. Illustration alternative : `id` de la carte d'origine. La version a son propre `id` (image, collection, boosters) et recopie texte et stats ; scripts, Matériels, « une fois par tour », limite de 3 et banlist voient la carte d'origine. Deux `id` pour un même nom sans `alias` = test rouge. |
| `set_number` | string | `LOB-001` |
| `rarity` | string | ID défini dans `rarities/*.json` (`common`, `short_print`, `rare`, `super_rare`, `ultra_rare`, `secret_rare`…) |
| `name` | {lang: string} | `en` obligatoire, autres langues optionnelles (repli sur `en`) |
| `kind` | `monster` \| `spell` \| `trap` | |
| `frame` | `normal` \| `effect` \| `ritual` \| `fusion` \| `synchro` \| `xyz` \| `pendulum` \| `link` | monstres |
| `abilities` | [string] | `flip`, `toon`, `spirit`, `union`, `gemini`, `tuner`, `pendulum` |
| `attribute`, `race`, `level`, `atk`, `def` | | monstres ; `atk/def = -1` pour « ? » |
| `rank` | int | monstres Xyz (leur `level` est absent ou 0) |
| `link_rating`, `link_arrows` | int, [string] | monstres Lien : `top_left`, `top`, `top_right`, `left`, `right`, `bottom_left`, `bottom`, `bottom_right` (autant de flèches que la Note) ; pas de `def` |
| `scale` | int | Échelle Pendule (cadre `pendulum` ou capacité `pendulum`) |
| `materials` | [long] | matériels nommés (un ID par exemplaire, ex. Fusion « A + B ») ; « "X" + 1 <Type>-Type monster » : seulement X, le Type est lu dans le texte ; absent = matériels génériques vérifiés par le script |
| `material_count` | int | nombre de matériels (Xyz « 2 monstres » → 2, Lien « 2+ » → 2) ; défaut selon la mécanique |
| `spell_type` | `normal` \| `quick_play` \| `continuous` \| `equip` \| `field` \| `ritual` | magies |
| `trap_type` | `normal` \| `continuous` \| `counter` | pièges |
| `text` | {lang: string} | Texte officiel. Parsé (PSCT) pour l'affichage ; le comportement est dans le script Java. |
| `image` | `{ "id": long }` ou `{ "url": "..." }` | `id` → URL construite avec le modèle configuré par le serveur |

Une carte réimprimée dans une autre extension : même `id`, même données, autre `set_number`/`rarity`.
Deux définitions **différentes** pour le même `id` = erreur de chargement.

## `sets/<set>.json`
`code`, `name`, `release_date` (`AAAA-MM-JJ`, sert au déblocage), `category` (`classic` / `special` / `event`),
`card_count`, `boosters`, `cover_card`.

## `rarities/<table>.json`
`sort` (ordre de rareté, sert au repli), `pull_as` (slot de tirage), `card_weight` (poids d'une carte dans son slot), `color`, `name`.

## `boosters/<id>.json`
`category` (`classic` = onglet « Extensions », vendu par défaut ; `special` = onglet « Spéciales », toujours vendu, sauf
`boosters.disabled`), `price`, `sets` (pool), `rarity_table`,
`slots: [{ count, weights: { rareté: poids } }]`. Plus un poids est petit, plus la rareté est rare.
Prix et contenu des produits spéciaux (règle 16 de `CLAUDE.md`) : deck 1000 (deck entier), pack de tournoi 80 (3 cartes),
promo ou tin 150 (1 carte), gros booster de réimpression 100 (9 cartes) ; `price` reste modifiable fichier par fichier.
`slots: []` = contenu fixe : on reçoit toute la liste (deck de démarrage ou de structure). Un produit spécial ne sort ni des
coffres ni du Booster aléatoire.

## `biomes/<nom>.json` — duellistes errants selon le lieu

`{"rules": [{"id": "water", "priority": 10, "biomes": ["#minecraft:is_ocean"], "dimension": "minecraft:overworld",
"night": false, "themes": ["attribute:WATER", "race:FISH"], "cards": ["89631139"]}]}`. Seuls `id` et `themes` sont
obligatoires ; une condition absente convient toujours. Les règles de tous les fichiers (et datapacks) s'additionnent,
les plus prioritaires du lieu sont tirées au sort. Le thème fait le deck du duelliste ; le battre donne (dans le plafond
quotidien) un monstre du thème commun ou rare, ou une des `cards`, débloqué et non interdit. Nom affiché :
`ygocraft.biome.<id>`.

## `banlists/<nom>.json`
`forbidden`, `limited`, `semi_limited` : listes d'`id`, ajoutées à la liste du serveur (voir [ADDONS.md](ADDONS.md)).

## Config serveur
Voir [`config/server.example.json`](config/server.example.json) → copiée dans `config/ygocraft/server.json`.

### Bannir un type de monstres : `banlist.banned_types`

Liste parmi `ritual`, `fusion`, `synchro`, `xyz`, `pendulum`, `link`. En jeu : `/ygo config ban <type>` / `unban <type>`,
ou les boutons de l'onglet Banlist. Suit `enforce_in_duels`.

### Bannir des catégories : `banlist.ban_rules`
Liste de règles ; une carte est interdite si elle remplit tous les critères d'une règle. Critères : `kind`, `frame`,
`ability`, `attribute`, `race`, `spell_type`, `trap_type`, `name_contains`, `ids`, `atk_min/max`, `def_min/max`,
`level_min/max`, `rank_min/max`, `link_min/max`. Un exemple de chacun : `_exemples_ban_rules` du fichier exemple.

## Importer une extension (`tools/`, étape 13)

Outil Java hors jeu qui interroge l'API publique YGOPRODeck v7 et écrit les trois fichiers du datapack :

```
gradle :tools:run --args="--set MRD"                       # nom + date lus dans cardsets.php
gradle :tools:run --args="--set MRD --langs fr,de --out mod/src/main/resources/data/ygocraft/ygocraft"
```

Produit spécial : `--special fixed` (toute la liste) ou `--special N` (N cartes tirées par paquet ; 1 = pochette surprise),
`--price`, et `--code` (code unique dans le mod) avec `--name` quand plusieurs produits partagent le même code (JMP, SP1…).
Le fichier s'appelle alors `boosters/<code>_special.json`.

* `cards/<set>.json` : une entrée par carte (la plus rare si plusieurs impressions dans l'extension), noms et textes
  dans chaque langue demandée, Rang / Note Lien + flèches / Échelle, matériels nommés des Fusions (y compris ceux
  d'autres extensions, cherchés par nom exact) ; Jetons et Skills ignorés.
* `sets/<set>.json` (catégorie `classic`, couverture = carte la plus rare) et `boosters/<set>_classic.json`
  (8 communes + 1 rare ou mieux, poids limités aux raretés présentes).
* Chaque carte produite est relue par `CardJsonParser` : un fichier invalide n'est jamais écrit. L'outil affiche le
  nombre de cartes à effet à scripter en Java (`cards/<set>/…Scripts`) avant d'ouvrir l'extension aux joueurs
  (sinon, la garder verrouillée avec `unlock.force_lock`).
