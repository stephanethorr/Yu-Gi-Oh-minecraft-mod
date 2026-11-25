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

- **Invocations par procédure** (Gate Guardian, Larvae Moth, Great Moth, Synchro, Xyz) : toujours en position
  d'Attaque — le choix de position n'est proposé que pour les Invocations Spéciales faites par un effet.
- **Pile ou face « annoncé »** (Time Wizard, Jirai Gumo) : le résultat est tiré au hasard sans annonce du joueur ;
  les probabilités sont identiques (1 chance sur 2).
- **Two-Pronged Attack** suit le texte affiché par le mod (ancien texte « Select », sans ciblage).
