# Retour lot G

## Fait
Les 28 cartes (`CrmsScriptsG`, `RgbtScriptsG`), tests `CrmsGTest` / `RgbtGTest`, 250 duels de bots sur le lot.

## Pas fait
Rien côté cartes.

## Raccourcis pris
- Twin-Sword Marauder : la 2e attaque n'est pas forcée « à la suite » ; « une fois par Battle Phase » compté par tour.
- Prime Material Falcon : les effets de monstre ne déclarent pas tous `destroysSpellTraps` ; sinon reconnu par le texte et les cibles.
- Greed Quasar : prend le Niveau imprimé de la victime.
- Desert Protector : après une modification du duel on ne peut plus demander, il est alors détruit d'office à la place.
- Natural Tune : « Syntoniseur » ne compte que pour l'Invocation Synchro (pas pour les effets qui cherchent un Syntoniseur).
- King of the Beasts : Invocation faite comme effet d'Ignition (le texte n'a pas de « ; »).

## Fichiers communs modifiés
`DuelEngine`, `EffectContext` (compteurs de Niveau / Syntoniseur / protection, `sentFromFieldByEffect`), `EffectParts`
(`OPTIONAL_DESTROYED_INSTEAD`, `NEGATES_EFFECTS`, `CANNOT_RETURN_TO_DECK`, `PROCEDURE_SENDS_OPPONENT_CARDS`),
`EffectDefinition` (`alsoSendingProcedure`), `CardInstance` (`turnedToDefenseThisTurn`), `MaterialRules` (Debris Dragon), langues.

## Défauts vus, hors de mon lot
- Les `lot-*.md` coupent les textes à la première ligne (Hardened Armed Dragon avait 2 phrases en plus) : relire les textes dans `cards/*.json`.
- Un déclencheur ajouté à la End Phase est perdu si le joueur du tour doit ensuite défausser (limite de main) : vu avec
  Vengeful Servant au retour du contrôle.

## À essayer à la main
- Turret Warrior : Sacrifier un Guerrier depuis le menu de la carte en main ; son ATK doit augmenter.
- Trap Eater : avec un Piège adverse face recto, l'Invoquer et choisir ce Piège.
- Hardened Armed Dragon : envoyer un monstre de Niveau 8+ de la main pour l'Invoquer.
- Gigastone Omega : bannir 2 TERRE du Cimetière.
- Desert Protector : quand un autre Insecte va être détruit, la question doit permettre de refuser.
- Level Retuner : choisir 1 ou 2 Niveaux ; vérifier le Niveau affiché.
- Dark Tinker : voir la carte du dessus puis choisir dessus / dessous.
- King of the Beasts : bouton « Sacrifier Moja » en main et au Cimetière.
- Prevention Star : passer un monstre en Défense puis choisir ce monstre et un monstre adverse.

## Idée pour la suite
`ScriptWorklist` devrait écrire le texte complet (toutes les lignes) dans les listes de lots.
