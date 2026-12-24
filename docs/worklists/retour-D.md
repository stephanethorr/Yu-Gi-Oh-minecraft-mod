# Retour lot D

**Fait** : les 28 cartes (`CrmsScriptsD`, `RgbtScriptsD`), un test ou plus par carte (`CrmsDTest`, `RgbtDTest`), 240 duels de bots.

**Raccourcis** (texte ambigu, lu au mot près de la fiche) :
- Iron Core : deux déclencheurs de Draw Phase (« à la place de la pioche » et « en envoyant 1 Koa'ki » en gardant la pioche).
- Master Gig : ne cible pas, détruit exactement autant de monstres que de Psychiques (au plus ceux en face).
- Bone Crusher : détruit à l'End Phase de toute Invocation Spéciale, pas seulement par un Zombie.
- Zeta Reticulant : un Jeton adverse banni ne donne pas d'Eva Token (le Jeton disparaît avant le déclencheur).

**Fichiers communs modifiés** : `DuelEngine` (annulations Powerhand/Doom, procédure à Compteurs A, « 1 seul » aussi en procédure depuis la main,
substituts de combat multiples, `specialSummonedByEffectOf`), `EffectContext`, `EffectParts` (3 `RestrictionKind`, `BattleSubstitute.others`),
`MaterialRules` (Royal Swamp Eel), `ClientCardData` (Jeton Eva, boutons), `DuelScreen` (matériels des deux côtés), langues,
`CardTextAuditTest` (1 exception).

**À essayer à la main** :
- Alien Overlord : avec des Compteurs A en face, « Invoquer » depuis la main et choisir 1 ou 2 monstres adverses.
- Zeta Reticulant : avec un Jeton Eva sur le Terrain, l'Invoquer depuis la main en le choisissant.
- Koa'ki Meiru Guardian : à votre End Phase, la question propose Noyau / montrer / détruire.
- Iron Core au Cimetière : à votre Draw Phase, les deux propositions apparaissent.

**Idée** : mettre `upkeep`, `on`/`rule`/`add` dans une classe commune de scripts au lieu de les recopier dans chaque lot.
