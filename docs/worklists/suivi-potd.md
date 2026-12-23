**EN COURS : 51/58 cartes**

# Suivi POTD (case 24r, branche `agent/potd`)

- [x] Import (60 cartes, 6 Fusions à effet comprises) et câblage

## Notes pour le chef

- `tools/wire-set.sh` n'ajoute plus la ligne de `SealedBoosters` (il cherche la fin de liste `));`, or les produits spéciaux suivent) : ajoutée à la main.
- Fusion avec EOJ : garder les deux lignes de câblage (`RealDuel`, `LobDataAndBotTest`, `BuiltinCardScripts`, `SealedBoosters`), EOJ avant POTD ; compteur d'extensions du commentaire = 20.
- Interactions EOJ/POTD à relire après fusion : Destiny Mirage et Dasher avec Dreadmaster ; Synthetic Seraphim avec les Contre-Pièges d'EOJ. Aucune carte POTD n'exige une carte EOJ.
- `CardTextAuditTest` ne lit que `*Scripts.java` et `SoiScripts*` : `PotdScripts` ajouté au filtre (à ajouter aussi pour EOJ).
- Repris d'EOJ à l'identique : `EffectContext.setLifePoints` (Dogma) ; à la fusion, garder un seul exemplaire.
- Primitives ajoutées : `canAttackNow`, `DIRECT_ATTACK_DAMAGE_IS_ORIGINAL_ATK`, `CANNOT_BE_BANISHED`, `EFFECTS_CANNOT_BE_NEGATED`., `EffectContext.A_COUNTER` (perte de 300 par Compteur A appliquée par le moteur), `MAY_TRIBUTE_ONE_IF`, `CONTACT_MATERIALS_TO_DECK`, `opponentFieldSpecialSummon`.
- Écart (CARD_FIDELITY) : Synthetic Seraphim : le Jeton arrive toujours en Défense (pas de choix de position).
