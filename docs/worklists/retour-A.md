# Retour lot A

**Fait** : les 28 cartes, scripts dans `anpr/AnprScriptsA` et `sovr/SovrScriptsA`, tests `AnprLotATest` (avec 240 Duels de bots).

**Pas fait** : rien.

**Raccourcis / choix**
- Earthbound Immortal Revival : les 2 cibles doivent être au Cimetière avant la défausse.
- Revival of the Immortals : « pas de dommages de combat » dure tant que le monstre reste (sinon la phrase ne servirait à rien).
- Brain Research Lab : le Compteur au lieu de LP est proposé aux monstres Psychiques dont le texte dit « pay N Life Points ».
  L'Invocation en plus est comptée sur la 2e Invocation, quel que soit l'ordre. Les bots ne s'en servent pas.

**Fichiers communs modifiés** : `DuelEngine`, `EffectContext` (`banishUntilStandbyInAttack`), `EffectParts` (4 `RestrictionKind`),
`CardInstance.copy` (Magies), `RgbtScriptsF` (`immortal()` public), `fr_fr.json`, `en_us.json`, `docs/CARD_FIDELITY.md`.

**À essayer à la main**
- Brain Research Lab : avec lui, Invoque un Psychique puis un autre monstre ; active Genetic Woman et choisis « Placer 1 Compteur ».
- Cusillu : fais-le détruire au combat et accepte (ou refuse) de Sacrifier un autre monstre.
- Pseudo Space : clique « Copier », bannis Umi et vérifie que la carte agit comme Umi jusqu'à la fin du tour.
- Clear World : vérifie la question « payer 500 ou détruire » à ta End Phase et la main adverse révélée avec un monstre LUMIÈRE.
- Ancient Fairy Dragon : vérifie ses deux boutons (Invoquer / Détruire Terrain).
- Future Visions : Invoque un monstre, il revient en Attaque à ta Standby Phase suivante.

**Idée pour la suite** : un `RealDuel.field(nom, joueur)` partagé (Magie de Terrain en place) et un `toQuestion()` qui passe fenêtres,
phases et déclencheurs obligatoires jusqu'à la prochaine question.
