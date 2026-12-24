# Retour lot A (Assault Mode)

**Fait** : les 25 cartes (17 dans `CrmsScriptsA`, 8 dans `RgbtScriptsA`), tests `CrmsATest` / `RgbtATest` (bots compris, avec Colossal Fighter/Assault Mode).
**Pas fait** : rien.

**Raccourcis**
- Red Dragon Archfiend/Assault Mode : un monstre qui allait être détruit par ce combat est détruit par l'effet.
- Sphere of Chaos « aussi LUMIÈRE » : pris en compte par `hasAttribute` et les Matériels Synchro, pas par les autres lectures des données de carte.
- Stardust Dragon/Assault Mode : retour à la End Phase repéré par (carte, tour), comme Stardust Dragon.

**Fichiers communs modifiés** : `DuelEngine` (bannie en quittant le Terrain, attribut LUMIÈRE ajouté, matériels Synchro), `EffectContext` (`BANISH_ON_LEAVE`),
`EffectParts` (`ALSO_LIGHT`), `MaterialRules` (« Dragon-Type Tuner », « Monsters », « 1 Level 3 non-Tuner », « non-Tuner "Alien" »),
`MfcScripts` (compteurs de Magie des 2 Arcanite, `removeOwnSpellCounters` public), langues en/fr (3 libellés).

**À essayer à la main**
- Assault Mode Activate : Sacrifier un Synchro et voir la forme /Assault Mode sortir du Deck.
- Doomkaiser Dragon/Assault Mode : choisir les Zombies des deux Cimetières et la position de chacun.
- Cosmic Fortress Gol'gar : renvoyer des Magies/Pièges, répartir les Compteurs A, puis en retirer 2 pour détruire.
- Assault Armor : utiliser le bouton « Attaquer 2 fois » en Main Phase 1.
- Assault Revival : le monstre ramené doit être annulé, non Sacrifiable, puis banni en partant.

**Idée** : une aide `assaultForm(id, nom, effets…)` existe (`CrmsScriptsA.assaultOnly`) ; ajouter à `TdgsKit` un `synchro(d, extra, matériels…)` (recopié dans 3 tests).
