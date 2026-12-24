# Retour lot E

**Fait** : les 29 cartes (`AnprScriptsE` : [anpr] ; `SovrScriptsE` : anprsp, ha01, sovr), tests `AnprLotETest` (un par carte au moins + fuzz 200 duels).

**Pas fait** : rien.

**Raccourcis**
- XX-Saber Ragigura : cible le monstre à reprendre (comme EDOPro), le texte des données ne dit pas « cibler ».
- Vayu reste interdit comme Matériel Synchro même si ses effets sont annulés.
- Sword of Sparkles : la carte à détruire est choisie à la résolution (pas ciblée), comme le texte.

**Fichiers communs modifiés**
- `MaterialRules` : « Tuner + 1 or more EARTH monsters », « 2 or more non-Tuner », « cannot be used as a Synchro Material » (face recto).
- `EffectParts` : `FIRST_BATTLE_VICTIM_SAVED_PER_OPPONENT_TURN`, `ONLY_WITH_ONE_MATCHING_TRIBUTE` (en fin d'énum).
- `EffectContext` / `DuelEngine` : `reduceNextBattleDamageToZero`, les deux règles ci-dessus.
- `en_us.json` / `fr_fr.json` : `ygocraft.ui.action.activate.grave_return`. `SynchroTest.synchro` n'est plus privé.

**À essayer à la main**
- Sword of Sparkles au Cimetière : le bouton « Sur le Deck » demande un Sacrifice puis remet la carte sur le Deck.
- Flamvell Commando : il ne doit pouvoir être Invoqué ou Posé qu'en Sacrifiant un monstre « Cloche de Feu ».
- Brionac : défausser 2 cartes doit obliger à cibler exactement 2 cartes adverses.
- Vayu au Cimetière : choisir un non-Syntoniseur « Aile Noire » doit faire venir le Synchro du bon Niveau.

**Idée pour la suite** : `CardTextAuditTest` prend environ 4 min à lui seul ; le profiler raccourcirait la CI.
