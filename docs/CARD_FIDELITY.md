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

## Spell Ruler (MRL) — en cours (étape 22h4)

Lots A et B scriptés (`MrlScripts`, tests `MrlBatchATest` / `MrlBatchBTest`). Choix d'implémentation à revoir lors
de l'audit final de l'extension :

- **Karate Man** : « l'ATK d'origine devient le double » est appliqué comme un bonus égal à l'ATK d'origine jusqu'à la
  fin du tour (même résultat, sauf avec un effet qui lirait l'ATK d'origine, ex. Megamorph sur ce monstre).
- **Megamorph** : « l'ATK devient le double / la moitié de l'ATK d'origine » est appliqué comme un modificateur
  continu (écart avec l'ATK d'origine) ; les autres bonus s'y ajoutent.
- **Messenger of Peace** : l'entretien (payer 100 LP ou détruire la carte) passe par un déclencheur en Standby Phase.
- **Giant Germ / Nimble Momonga** : les exemplaires à Invoquer sont choisis juste avant les dommages / le gain de LP
  (le résultat est le même, l'ordre d'application suit le texte).
