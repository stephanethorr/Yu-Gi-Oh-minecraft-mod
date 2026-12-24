# Retour du lot G

## Fait
32 cartes scriptées (`AnprScriptsG`, `SovrScriptsG`), tests `AnprLotGTest` (comportement, cas limites, 240 duels de bots), libellés fr/en.

## Pas fait
Rien. Aucun bouton client nouveau (les libellés suffisent), mod non recompilé.

## Raccourcis
- Swap Frog : les bots n'utilisent pas l'Invocation Normale en plus.
- Max Warrior : la moitié d'ATK/DEF passe devant les autres changements d'ATK d'origine.
- Gateway of the Six : les Compteurs Bushido ne viennent que des Portails (aucune autre carte n'en porte dans le mod).
- Jester Confit : « prochaine End Phase adverse » = celle du tour suivant (approximatif en Duel en Équipe).
- Zero Gardna : pas activable pendant la Damage Step.

## Fichiers communs modifiés
`DuelEngine`, `EffectContext`, `EffectParts` (6 `RestrictionKind`), `CardInstance`, `MaterialRules` (Fishborg Blaster), `MrlScripts`
(Sacrifices de Rituel depuis le Cimetière), `en_us.json`, `fr_fr.json`.
Bugs corrigés au passage : Sacrifier pour une Invocation Normale un monstre qui retourne sur le Deck (Kristya) plantait le moteur ;
« un de vos monstres est allé au Cimetière ce tour » (Last Will) plantait si la carte avait disparu (vu par le fuzz).

## À essayer à la main
- Gateway of the Six : Invoquez des Six Samurai, puis vérifiez les trois boutons 2 / 4 / 6 compteurs.
- Swap Frog : renvoyez un monstre en main, puis Invoquez un autre « Frog » alors que l'Invocation Normale est déjà faite.
- Djinn Releaser of Rituals : au Cimetière, il doit apparaître parmi les Sacrifices d'un Rituel.
- Silver Wing : face à un effet de destruction, le jeu doit demander si l'Aile est détruite à la place.
- White Night Dragon : quand un autre de vos monstres est attaqué, envoyez une Magie/un Piège pour détourner l'attaque.
- Gaap : les monstres face verso passent en Attaque ; le bouton « révéler » demande les Démons en main.

## Idée pour la prochaine session
Une aide de test `TdgsKit.activateAndPick(d, carte, choix…)` (activer, passer les fenêtres, répondre aux questions dans l'ordre) : la moitié
des allers-retours sur les tests venait de là.
