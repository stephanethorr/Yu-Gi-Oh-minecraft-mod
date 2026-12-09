# YGOCraft — Yu-Gi-Oh! pour Minecraft (Fabric)

Mod Fabric pour Minecraft Java **26.3** (Java 25) : duels de cartes fidèles aux règles officielles,
collection virtuelle, boosters, échanges sécurisés, Table de duel et Duel Disks. 100 % Java.

> Projet de fan non officiel, sans lien avec Konami. Les illustrations ne sont pas incluses dans le mod :
> elles sont téléchargées et mises en cache localement depuis une source configurée par le serveur.

## Structure
| Module | Rôle | Dépend de Minecraft ? |
|---|---|---|
| `engine/` | Moteur de duel (règles, phases, Damage Step, chaîne, Spell Speeds, invocations, PSCT) + scripts LOB | Non |
| `core/` | Collection, decks, validation, banlist, déblocages par date, boosters, monnaie, échanges atomiques | Non |
| `mod/` | Mod Fabric : `src/main` (commun/serveur), `src/client` (écrans, cache d'images) | Oui |

Documentation : [Architecture](docs/ARCHITECTURE.md) · [Formats JSON](docs/FORMATS.md) ·
[Config serveur d'exemple](docs/config/server.example.json) · [Règles pour l'IA](CLAUDE.md)

## État (v0.1.0-dev)
- ✅ Moteur : phases, positions, Invocations Normale/Pose/Sacrifice/Flip/Spéciale, Magies & Pièges, chaîne LIFO,
  priorités, Spell Speeds, combat + Damage Step, vues filtrées (spectateurs), parseur PSCT `.` `:` `;`
- ✅ 39 scripts de cartes LOB sur 44 cartes à effet (les 72 Monstres Normaux et 10 Fusions sans effet n'en ont pas besoin) —
  restent Polymerization, Swords of Revealing Light, Dragon Capture Jar, Two-Pronged Attack, Exodia
- ✅ Core : validation de deck détaillée, réconciliation des decks après échange, échanges atomiques, boosters pondérés
- ✅ Données : les 126 cartes de *Legend of Blue Eyes White Dragon* (EN + FR), raretés, booster classique
- ✅ Synchro réseau ([détails](docs/UI_NETWORK.md)) : protocole binaire testé, session de duel serveur
  (instantanés filtrés, anti double-clic, délais, spectateurs), canal Fabric `ygocraft:main`, modèles client
  (état, invites « Voulez-vous répondre ? », mise en page)
- ⏳ À venir : chargement des datapacks, Classeur / Table de duel / Duel Disk, rendu de l'écran de duel

## Télécharger le mod
Dernière version de `main` (remplacée à chaque build vert) :
[ygocraft.jar](https://github.com/stephanethorr/Yu-Gi-Oh-minecraft-mod/releases/download/dernier-build/ygocraft.jar)
(pré-version « dernier-build » des [Releases](https://github.com/stephanethorr/Yu-Gi-Oh-minecraft-mod/releases)) ;
la version d'avant reste dans la pré-version « build-precedent ». Les anciens artefacts et les Releases numérotées
au-delà des 2 dernières sont supprimés automatiquement. Versions numérotées : publiées pour chaque tag `v*` :
```
git tag v0.1.0-alpha.2 && git push origin v0.1.0-alpha.2
```
Installer : le `.jar` + [Fabric API](https://modrinth.com/mod/fabric-api) dans `mods/`, côté client **et** serveur.

## Construire en local
Le wrapper Gradle n'est pas encore versionné : générez-le une fois avec une installation Gradle (`gradle wrapper`)
ou copiez-le depuis le [générateur de template Fabric](https://fabricmc.net/develop/template/).
```
./gradlew :engine:test :core:test   # tests rapides, sans Minecraft
./gradlew :mod:build                # JAR du mod (client + serveur)
```
