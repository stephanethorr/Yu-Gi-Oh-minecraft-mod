# Fidélité des cartes (LOB + MRD)

Audit carte par carte du 2026-11-25 (étape 22d) : chaque script de `LobScripts` et `MrdScripts` a été relu face au
texte affiché par le mod (`cards/lob.json`, `cards/mrd.json`). Les corrections sont couvertes par
`engine/src/test/.../CardFidelityTest.java` ; 50 duels entre bots avec LOB + MRD se jouent sans erreur moteur
(`LobDataAndBotTest.fiftyBotDuelsWithLobAndMrdRunWithoutEngineErrors`).

## Corrigé

| Carte(s) | Avant | Maintenant |
|---|---|---|
| Blast Juggler | déclencheur au début de la Standby Phase | effet d'Ignition activable pendant **votre** Standby Phase |
| Dark Elf | 1000 LP payés par un effet en chaîne | coût payé à la déclaration d'attaque, sans chaîne |
| Electric Lizard, Steel Scorpion | appliqués à la déclaration d'attaque | appliqués après le combat (même si la carte est détruite) |
| Fake Trap | répondait à n'importe quel effet adverse | seulement à un effet qui détruirait un de vos Pièges |
| Monster Reborn | ressuscitait aussi Gate Guardian, Moths, Harpie Lady Sisters non Invoqués correctement ; toujours en Attaque | règle de résurrection respectée ; position Attaque ou Défense au choix |
| Polymerization, Elegant Egotist | toujours en Attaque | position au choix ; Egotist = procédure correcte de Harpie Lady Sisters |
| Heavy Storm | exigeait une autre Magie/Piège sur le Terrain | activable même seule |
| The Immortal of Thunder | 5000 « dommages » | « perdez » 5000 LP |

## Écarts restants (connus)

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

Corrigé en chemin : un déclencheur optionnel dont le coût est impayable (ex. Axe of Despair sans monstre à Sacrifier)
n'est plus proposé.

## Écarts restants (connus)

- **Kotodama** : la destruction passe par un effet déclenché (l'adversaire pourrait y répondre), alors que la carte agit
  sans chaîne. Le résultat (quels monstres sont détruits) est le bon.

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

Écart connu : à l'intérieur d'UN même effet, le moteur ne distingue pas « A, then B » (B peut faire manquer le moment
de A) de « A, and B » (simultanés) ; il les traite comme simultanés. Même limite si la chaîne s'arrête pour un choix.
