# Suivi SOI (case 24p, branche `agent/soi`)

## Avancement

- [x] Import (`import-set.yml`, 60 cartes à script) et câblage (`tools/wire-set.sh`)
- [x] Lot A : 32 cartes sur des primitives existantes (`SoiScriptsA`, `SoiBatchATest`, 28 tests)
- [x] Lot B : les 28 dernières et leurs primitives (`SoiScriptsB`, `SoiBatchBTest`, 26 tests)
- [x] Extra Deck : D.3.S. Frog (seule Fusion à effet de l'extension)
- [x] Interface : procédures « en envoyant », Castle, Factory, jetons Phantasm et Phantasmal Martyr
- [x] Banlist conseillée relue : Treeborn Frog limitée
- [x] `CARD_FIDELITY.md` : section à la fin
- [ ] CI verte sur `agent/soi` après le rebase sur 5d117d6 (la précédente, 51166272847, était verte avant)

**État : PAS ENCORE prêt à fusionner (CI en attente).**

## Pour la fusion

Conflits attendus avec `agent/een` (les deux extensions ajoutent une ligne au même endroit ; garder les deux) :
`RealDuel`, `SealedBoostersTest`, `LobDataAndBotTest`, `BuiltinCardScripts`, et peut-être `FocusFuzzTest`, `CardTextAuditTest`,
`EffectParts.RestrictionKind` (fin de l'énumération), les fichiers de langue, `CARD_FIDELITY.md` et la banlist conseillée.
Changement d'un test de `main` : `FidGapsGTest` attendait que King of the Swamp remplace UFOroid pour UFOroid Fighter ; son texte
(« only (…) with the above Fusion Material Monsters ») et EDOPro (`sub=false`) l'interdisent, l'attente est inversée.

À cocher par l'agent chef : case 24p de `ROADMAP.md`.

Pas vérifié en jeu : l'interface (boutons d'Invocation Spéciale, Sacrifice du Castle) compile en CI mais n'a pas été essayée à la main.

## Améliorations de méthode proposées

- `gh workflow run` marche depuis Windows avec `-R stephanethorr/Yu-Gi-Oh-minecraft-mod` (AGENT_START dit le contraire).
- `CardTextAuditTest` : recherche des aides mémorisée, de plus de 2 min à 7 s. Il ne lit pas encore les fichiers `*ScriptsX.java` par
  lots des anciennes extensions, seulement ceux de SOI : à étendre.
- Long fuzz en morceaux parallèles, mêmes graines : `-Dygocraft.fuzz.soi=30 -Dygocraft.fuzz.skip=0`, puis 30, 60… dans plusieurs JVM
  (150 duels en 45 s au lieu de plus de 2 min).
- `tools/local-test.sh` recompile tout à chaque fois et efface son dossier : une compilation seulement si un fichier a changé, puis une
  JVM par groupe de classes en parallèle, divise l'attente par 3 ou 4.
