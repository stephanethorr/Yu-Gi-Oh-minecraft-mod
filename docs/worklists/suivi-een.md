# Suivi EEN (case 24o, branche `agent/een`)

## État

- [x] Import (`import-set.yml`) et câblage (`tools/wire-set.sh`)
- [x] Lot A : 21 cartes, primitives existantes
- [x] Lot B : Monde Ténébreux, Water Dragon, Boss Rush, Magies / Pièges
- [x] Lot C : Wildheart, Familiar-Possessed, Infernal Incinerator, Dark Deal… et les 7 Fusions
- [x] `CARD_FIDELITY.md` (section à la fin), liste conseillée relue (Pot of Avarice semi-limitée)
- [x] CI verte sur `agent/een` (commit 217e1d1, run 51162966164)

**PRÊT À FUSIONNER** : 55 cartes sur 55, CI verte (seul ce fichier a changé depuis).

## À faire par l'agent chef à la fusion

- Cocher 24o dans `ROADMAP.md`, ajouter la ligne au journal, compter EEN dans `AGENT_START.md`.
- Conflits probables avec les autres branches : `RestrictionKind` (EffectParts), `EffectContext`, fin des fichiers de langue,
  `banlist.recommended.json`, fin de `CARD_FIDELITY.md`, `FocusFuzzTest`. Garder les deux côtés.
- Vérifier en jeu (pas fait ici) : le bouton « Depuis le Deck » sur une Charmeuse (Familiar-Possessed) et le choix de W-Wing
  Catapult équipée comme matériel de VW-Tiger Catapult.

## Améliorations de méthode

- Compiler une fois avec `tools/local-test.sh`, puis lancer une JVM par classe de test en parallèle sur `build/local-test/{main,test}` :
  10 classes en ~1 min. `CardTextAuditTest` (~5 min) tourne à part.
- Ne pas lancer `FocusFuzzTest` en entier : `--select-method …FocusFuzzTest#randomPlayersWithXxxCardsOnlyNeverBreakTheEngine` (~1 à 2 min).
- Si aucun joueur ne peut répondre, tout un combat arrive en UN lot d'événements : un déclencheur « détruit au combat » ne peut pas lire
  `ctx.attacker()` (déjà nul). Lire `turnPlayer()`, et pour un montant, un observateur `alsoJustSentToGraveyard` (Chthonian Soldier).
- Lire toutes les cartes de l'extension avant d'écrire, puis ajouter toutes les primitives en une fois : une seule relecture du moteur.
