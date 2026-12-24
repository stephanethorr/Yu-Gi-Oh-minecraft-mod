# Retour du lot B

**Fait** : les 28 cartes de `lot-B.md` (13 dans `CrmsScriptsB`, 15 dans `RgbtScriptsB`), un test ou plus par carte
(`CrmsBTest`, `RgbtBTest`), 240 parties de bots, libellés fr/en, Jeton Kuriboh.
Suite complète : 343 lancements sur 344 verts ; le 344e (`CsocFTest`, Red Ogre) venait de ma modification, corrigée puis relancée seule (verte).

**Pas fait** : rien. Night Wing Sorceress n'a d'effet visible qu'avec Assault Mode Activate (lot A) : à revérifier après la fusion.

**Raccourcis**
- Retrait de Compteurs Magie à la place d'une destruction (Citadelle, Defender) : appliqué tout seul, sans demander ; au combat, carte par carte.
- La substitution de la Citadelle pour un coût ne vaut que pour « retirez N compteurs de cette carte » (`removeOwnCounters`).
- Fake Feather : seuls les Pièges Normaux sans coût sont copiables ; les dommages du Piège copié ne sont pas annoncés.
- Calming Magic : l'interdiction tombe à l'End Phase.

**Fichiers communs modifiés** : `DuelEngine`, `EffectContext`, `EffectParts` (RestrictionKind), `MaterialRules` (Syntoniseur d'un archétype),
`MfcScripts` (compteurs ; une carte ne compte plus sa propre activation), `ClientCardData`, `DuelScreen`, langues.

**Vu en passant, non corrigé** : Red Ogre (`CsocScriptsF`, 68722455) n'impose pas à la sélection « autant de cibles que de cartes envoyées ».

**À essayer à la main**
- Endymion : au Cimetière avec 6 compteurs sur la Citadelle, le bouton « Cimetière : Invoquer » doit apparaître.
- Citadelle : activer l'effet de Breaker doit proposer de retirer le compteur de Breaker ou de la Citadelle.
- Fake Feather : choisir ensemble 1 Aile Noire de la main et 1 Piège du Cimetière adverse, puis la cible du Piège.
- Corbeaux Delta : avec 3 Ailes Noires, activable depuis la main.
- Maître des Armures : après son attaque, placer le Compteur Cuirasse puis l'utiliser en Main Phase 2.

**Idée** : une aide de test partagée `answer(d, cartes…)` / `counters(d, carte)` dans `TdgsKit` (réécrites à chaque lot).
