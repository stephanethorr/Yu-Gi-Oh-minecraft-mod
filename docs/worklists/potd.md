# Scripts à écrire : POTD

58 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Lots

- **A** (primitives existantes) : Magies et Pièges simples, roids, dinosaures, Destiny HERO simples.
- **B** : Compteurs A et monstres Alien, Neo-Spacians et Fusions Neos (retour dans l'Extra Deck), Neo Space.
- **C** : règles propres (Future Fusion, Mausoleum, Chimeratech Overdragon, Dark Panther, Common Soul, Royal Writ, Rallis, Muusik'i…).

## Magies CONTINUOUS (2)

- **Future Fusion** `77565204L`
  > During your 1st Standby Phase after this card's activation: Show 1 Fusion Monster in your Extra Deck and send the Fusion Materials listed on it from your Main Deck to the GY. During your 2nd Standby Phase after this card's activation: Fusion Summon 1 Fusion Monster from your Extra Deck with the same name as the monster you showed, and target it with this card. When this card leaves the field, destroy that target. When that target is destroyed, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77565204.lua
  - proche (36 %) : Generation Shift → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:426`
  - proche (34 %) : Summoner of Illusions → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:426`
  - proche (33 %) : Different Dimension Capsule → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1226`

- **Common Soul** `14772491L`
  > Select 1 face-up monster on the field. Special Summon 1 "Neo-Spacian" monster from your hand to the same side of the field as the selected monster. The selected monster gains ATK equal to the ATK of the monster that was Special Summoned by this effect. When this card is removed from the field, return the Special Summoned monster to its owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14772491.lua
  - proche (39 %) : Gradius' Option → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:905`
  - proche (38 %) : A Rival Appears! → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsB.java:106`
  - proche (38 %) : Invitation to a Dark Sleep → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:321`

## Magies EQUIP (1)

- **Cyclone Blade** `22147147L`
  > Equip only to a "Destiny HERO" monster. At the end of the Damage Step, if the equipped monster attacked: Target 1 Spell/Trap Card on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c22147147.lua
  - proche (42 %) : Mystical Space Typhoon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:829`
  - proche (38 %) : Stamping Destruction → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:178`
  - proche (37 %) : Collected Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:533`

## Magies FIELD (3)

- **Neo Space** `42015635L`
  > "Elemental HERO Neos" and all Fusion Monsters that specifically list "Elemental HERO Neos" as a Fusion Material gain 500 ATK. Fusion Monsters that specifically list "Elemental HERO Neos" as a Fusion Material do not have to activate their effects during the End Phase that shuffle them into the Extra Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c42015635.lua

- **Mausoleum of the Emperor** `80921533L`
  > During any Main Phase: The turn player can pay 1000 LP x the number of monsters normally needed for the Tribute Summon of a monster (max. 2000); that player Normal Summons/Sets that monster without Tributing. (This is their one Normal Summon/Set for that turn. This is not a Tribute Summon.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80921533.lua
  - proche (30 %) : Two-Man Cell Battle → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsE.java:76`
  - proche (28 %) : Ultimate Offering → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsA.java:165`
  - proche (26 %) : Tribute Doll → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1380`

- **Dark City** `53527835L`
  > When a "Destiny HERO" monster attacks, if its ATK is lower than the ATK of the attack target, the attacking monster gains 1000 ATK during damage calculation only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53527835.lua
  - proche (52 %) : Skyscraper → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsD.java:70`
  - proche (43 %) : Metalmorph → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsD.java:29`
  - proche (42 %) : Ballista of Rampart Smashing → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsC.java:105`

## Magies NORMAL (6)

- **Contact** `16616620L`
  > Send all "Chrysalis" monsters you control to the Graveyard, and Special Summon 1 monster from your hand or Deck that is written in the card text of those cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16616620.lua
  - proche (47 %) : The Creator → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:75`
  - proche (46 %) : Transcendent Wings → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsC.java:150`
  - proche (45 %) : Level Up! → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:237`

- **Fake Hero** `78387742L`
  > Special Summon 1 "Elemental HERO" monster from your hand. That monster cannot attack, and returns to the hand during the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78387742.lua
  - proche (45 %) : Boss Rush → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsB.java:285`
  - proche (39 %) : The Creator → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:75`
  - proche (39 %) : Hero Signal → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsF.java:52`

- **Spell Calling** `41160595L`
  > When this face-down card is destroyed and sent to the Graveyard by the effect of a Spell or Trap Card controlled by your opponent, select 1 Quick-Play Spell Card from your Deck and Set it after showing it to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41160595.lua
  - proche (44 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:637`
  - proche (43 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:640`
  - proche (42 %) : Pixie Knight → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:710`

- **Vehicroid Connection Zone** `23299957L`
  > Fusion Summon 1 "Vehicroid" Fusion Monster from your Extra Deck, using monsters from your hand or field as Fusion Materials, and if you do, it cannot be destroyed by card effects, and its effects cannot be negated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23299957.lua
  - proche (52 %) : Polymerization → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:186`
  - proche (40 %) : Dragon's Mirror → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsC.java:109`
  - proche (39 %) : Power Bond → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsC.java:93`

- **D - Spirit** `89899996L`
  > Special Summon 1 Level 4 or lower "Destiny HERO" monster from your hand. You must not control any face-up "Destiny HERO" monsters to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89899996.lua
  - proche (57 %) : Call of the Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1075`
  - proche (48 %) : The Flute of Summoning Dragon → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsA.java:58`
  - proche (42 %) : Elemental HERO Bubbleman → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsA.java:78`

- **Overload Fusion** `3659803L`
  > Fusion Summon 1 DARK Machine Fusion Monster from your Extra Deck, by banishing Fusion Materials listed on it from your field or GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3659803.lua
  - proche (80 %) : Dragon's Mirror → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsC.java:109`
  - proche (75 %) : Miracle Fusion → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsC.java:106`
  - proche (50 %) : Polymerization → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:186`

## Monstres FLIP (1)

- **Alien Grey** `62437709L` — Niv. 2, LIGHT REPTILE, 300/800
  > FLIP: Place 1 A-Counter on 1 face-up monster on your opponent's side of the field. (If a monster with an A-Counter battles an "Alien" monster, it loses 300 ATK and DEF for each A-Counter during damage calculation only.) After this card has been flipped face-up, when it is destroyed by battle and sent to the Graveyard, draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62437709.lua
  - proche (37 %) : Nitro Unit → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsF.java:96`
  - proche (36 %) : Gyaku-Gire Panda → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:750`
  - proche (35 %) : Millennium Scorpion → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:159`

## Monstres d'Extra Deck (FUSION) (6)

- **Elemental HERO Aqua Neos** `55171412L` — Niv. 7, WATER WARRIOR, 2500/2000
  > "Elemental HERO Neos" + "Neo-Spacian Aqua Dolphin" Must first be Special Summoned (from your Extra Deck) by shuffling the above cards you control into the Deck. (You do not use "Polymerization".) Once per turn: You can discard 1 card; destroy 1 random card in your opponent's hand. During the End Phase: Shuffle this card into the Extra Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55171412.lua
  - proche (38 %) : VWXYZ-Dragon Catapult Cannon → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:140`
  - proche (37 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`
  - proche (33 %) : VW-Tiger Catapult → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:133`

- **Elemental HERO Flare Neos** `81566151L` — Niv. 7, FIRE WARRIOR, 2500/2000
  > "Elemental HERO Neos" + "Neo-Spacian Flare Scarab" Must first be Special Summoned (from your Extra Deck) by shuffling the above cards you control into the Deck. (You do not use "Polymerization".) This card gains 400 ATK for each Spell/Trap Card on the field. During the End Phase: Shuffle this card into the Extra Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81566151.lua
  - proche (30 %) : VW-Tiger Catapult → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:133`
  - proche (29 %) : Breaker the Magical Warrior → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:290`
  - proche (28 %) : VWXYZ-Dragon Catapult Cannon → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:140`

- **Elemental HERO Dark Neos** `28677304L` — Niv. 7, DARK WARRIOR, 2500/2000
  > "Elemental HERO Neos" + "Neo-Spacian Dark Panther" Must first be Special Summoned (from your Extra Deck) by shuffling the above cards you control into the Deck. (You do not use "Polymerization".) If this card is not already targeting a monster with its effect: You can target 1 face-up Effect Monster on the field; while you control this face-up card, that target's effect on the field is negated. During the End Phase: Shuffle this card into the Extra Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28677304.lua
  - proche (37 %) : VW-Tiger Catapult → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:133`
  - proche (35 %) : VWXYZ-Dragon Catapult Cannon → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:140`
  - proche (32 %) : Chaos Sorcerer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:73`

- **Chimeratech Overdragon** `64599569L` — Niv. 9, DARK MACHINE, -1/-1
  > "Cyber Dragon" + 1+ Machine monsters
 Must be Fusion Summoned. If this card is Fusion Summoned: Send all other cards you control to the GY. The original ATK/DEF of this card each become equal to the number of Fusion Materials used for its Fusion Summon x 800. Each turn, this card can attack your opponent's monsters a number of times equal to the number of Fusion Materials used for its Fusion Summon.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64599569.lua
  - proche (32 %) : Raviel, Lord of Phantasms → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsB.java:184`
  - proche (30 %) : Bazoo the Soul-Eater → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:390`
  - proche (29 %) : Ancient Gear Castle → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsB.java:242`

- **Ambulance Rescueroid** `98927491L` — Niv. 6, FIRE MACHINE, 2300/1800
  > "Rescueroid" + "Ambulanceroid" This monster cannot be Special Summoned except by Fusion Summon. Once per turn, when a monster on your side of the field is destroyed by battle and sent to the Graveyard, you can Special Summon that monster in Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98927491.lua
  - proche (56 %) : Ghost Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:53`
  - proche (55 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:451`
  - proche (44 %) : The Creator → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:75`

- **Super Vehicroid Jumbo Drill** `36256625L` — Niv. 8, EARTH MACHINE, 3000/2000
  > "Steamroid" + "Drillroid" + "Submarineroid" A Fusion Summon of this card can only be conducted with the above Fusion Material Monsters. During battle between this attacking card and a Defense Position monster whose DEF is lower than the ATK of this card, inflict the difference as Battle Damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36256625.lua
  - proche (64 %) : Saber Beetle → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:182`
  - proche (57 %) : Spear Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:822`
  - proche (39 %) : Meteorain → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1035`

## Monstres à effet (27)

- **Neo-Spacian Aqua Dolphin** `17955766L` — Niv. 3, WATER WARRIOR, 600/800
  > Once per turn: You can discard 1 card; look at your opponent's hand and choose 1 monster. If you control a monster with ATK greater than or equal to the ATK of the chosen card, destroy the chosen card, and if you do, inflict 500 damage to your opponent. Otherwise, take 500 damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c17955766.lua
  - proche (41 %) : Catapult Turtle → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:184`
  - proche (40 %) : Ring of Destruction → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:872`
  - proche (35 %) : Abare Ushioni → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:88`

- **Neo-Spacian Flare Scarab** `89621922L` — Niv. 3, FIRE INSECT, 500/500
  > Gains 400 ATK for each Spell/Trap your opponent controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89621922.lua
  - proche (62 %) : Buster Blader → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:70`
  - proche (46 %) : Beelze Frog → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:159`
  - proche (43 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:287`

- **Neo-Spacian Dark Panther** `43237273L` — Niv. 3, DARK BEAST, 1000/500
  > Once per turn: You can target 1 face-up monster your opponent controls; until the End Phase, this card's name becomes that monster's original name, also replace this effect with that monster's original effects (if any).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43237273.lua
  - proche (39 %) : Amazoness Spellcaster → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1394`
  - proche (38 %) : Golem Sentry → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:79`
  - proche (37 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:646`

- **Chrysalis Dolphin** `42682609L` — Niv. 2, WATER FISH, 400/600
  > By Tributing this card while "Neo Space" is on the field, Special Summon 1 "Neo-Spacian Aqua Dolphin" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c42682609.lua
  - proche (43 %) : Elegant Egotist → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:455`
  - proche (41 %) : The Creator Incarnate → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:96`
  - proche (38 %) : Despair from the Dark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:759`

- **Rallis the Star Bird** `41382147L` — Niv. 3, WIND WINGED_BEAST, 800/800
  > This card gains ATK equal to the Level of the monster that it battles x 200 during the Damage Step only. If this card attacks, it is removed from play at the end of the Damage Step and returned to your side of the field in face-up Attack Position at the beginning of your next turn's Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41382147.lua
  - proche (42 %) : Metalmorph → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsD.java:29`
  - proche (35 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:293`
  - proche (35 %) : Penumbral Soldier Lady → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:75`

- **Submarineroid** `99861526L` — Niv. 4, WATER MACHINE, 800/1800
  > This card can attack your opponent directly, but when it does so using this effect, the battle damage inflicted to your opponent is the original ATK of this card. At the end of the Damage Step, if this card attacked or was attacked: You can change this card to Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99861526.lua
  - proche (38 %) : Prickle Fairy → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:101`
  - proche (36 %) : B.E.S. Crystal Core → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:97`
  - proche (36 %) : Chainsaw Insect → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:293`

- **Ambulanceroid** `36378213L` — Niv. 3, EARTH MACHINE, 300/1200
  > When a "roid" monster is added from your Graveyard to your hand, you can Special Summon that monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36378213.lua
  - proche (47 %) : Pinch Hopper → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:99`
  - proche (47 %) : Card of Safe Return → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:258`
  - proche (47 %) : Watapon → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsJ.java:160`

- **Decoyroid** `25034083L` — Niv. 2, WIND MACHINE, 300/500
  > While this card is face-up on your side of the field, your opponent cannot select a face-up monster as an attack target except "Decoyroid".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25034083.lua
  - proche (52 %) : Emissary of the Oasis → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:94`
  - proche (45 %) : Grave Ohja → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsD.java:68`
  - proche (43 %) : Eria the Water Charmer → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsB.java:73`

- **Rescueroid** `24311595L` — Niv. 6, FIRE MACHINE, 1600/1800
  > When a "roid" monster you control is destroyed by battle and sent to the Graveyard, you can return that monster to its owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24311595.lua
  - proche (46 %) : Butterfly Dagger - Elma → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:89`
  - proche (42 %) : T.A.D.P.O.L.E. → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:182`
  - proche (41 %) : Hero Signal → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsF.java:52`

- **Destiny HERO - Double Dude** `28355718L` — Niv. 6, DARK WARRIOR, 1000/1000
  > Cannot be Special Summoned. This card can attack twice during each Battle Phase. During your Standby Phase, if this card was destroyed since your last Standby Phase: You can Special Summon 2 "Double Dude Tokens" (Warrior-Type/DARK/Level 4/ATK 1000/DEF 1000). This card must be in your Graveyard to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28355718.lua
  - proche (36 %) : Helpoemer → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:207`
  - proche (35 %) : Treeborn Frog → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:220`
  - proche (34 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:169`

- **Destiny HERO - Defender** `54749427L` — Niv. 4, DARK WARRIOR, 100/2700
  > During each of your opponent's Standby Phases: Your opponent draws 1 card. This card must be in face-up Defense Position to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c54749427.lua
  - proche (41 %) : Dancing Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:165`
  - proche (41 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:169`
  - proche (36 %) : Spirit of the Breeze → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:164`

- **Destiny HERO - Dogma** `17132130L` — Niv. 8, DARK WARRIOR, 3400/2400
  > Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by Tributing 3 monsters, including at least 1 "Destiny HERO" monster. Once per turn, if you still control this face-up card during your opponent's next Standby Phase after you Special Summoned it this way: Halve your opponent's LP.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c17132130.lua
  - proche (56 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`
  - proche (38 %) : Chaos Sorcerer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:73`
  - proche (37 %) : Aqua Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:339`

- **Destiny HERO - Blade Master** `55461064L` — Niv. 3, DARK WARRIOR, 300/600
  > During your opponent's Battle Phase: You can discard this card; all face-up "Destiny HERO" monsters you control gain 800 ATK until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55461064.lua
  - proche (48 %) : Banner of Courage → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1118`
  - proche (47 %) : Spirit Ryu → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:829`
  - proche (46 %) : Charm of Shabti → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:281`

- **Destiny HERO - Fear Monger** `80744121L` — Niv. 4, DARK WARRIOR, 1000/1000
  > During your Standby Phase, if this card is in your Graveyard because it was destroyed by battle and sent there since your last Standby Phase: Target 1 "Destiny HERO" monster in your Graveyard, except a "Destiny HERO - Fear Monger"; Special Summon that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80744121.lua
  - proche (47 %) : Lord Poison → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:86`
  - proche (38 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:451`
  - proche (37 %) : Branch! → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsB.java:272`

- **Destiny HERO - Dasher** `81866673L` — Niv. 6, DARK WARRIOR, 2100/1000
  > Once per turn: You can Tribute 1 other monster; this card gains 1000 ATK until the End Phase. If this card attacks, change it to Defense Position at the end of the Battle Phase. One time only, when you draw a Monster Card during your Draw Phase while this card is in your Graveyard: You can reveal it; Special Summon it. This card must be in the Graveyard to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81866673.lua
  - proche (43 %) : Gaia Soul the Combustible Collective → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:165`
  - proche (41 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:169`
  - proche (40 %) : Elemental HERO Bubbleman → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsA.java:78`

- **Black Ptera** `90654356L` — Niv. 3, WIND DINOSAUR, 1000/500
  > If this card is sent from the field to the GY, except by being destroyed by battle: Return it to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90654356.lua
  - proche (41 %) : Regenerating Mummy → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:42`
  - proche (39 %) : Kaiser Glider → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:88`
  - proche (39 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:205`

- **Black Stego** `79409334L` — Niv. 4, EARTH DINOSAUR, 1200/2000
  > If this Attack Position card is targeted for an attack: Change this card to Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c79409334.lua
  - proche (42 %) : Berserk Gorilla → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:67`
  - proche (38 %) : Tainted Wisdom → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:169`
  - proche (33 %) : Batteryman AA → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsG.java:43`

- **Ultimate Tyranno** `15894048L` — Niv. 8, EARTH DINOSAUR, 3000/2200
  > This card can attack all monsters your opponent controls, once each. During your Battle Phase, if you control an "Ultimate Tyranno" that can attack, monsters other than "Ultimate Tyranno" cannot attack.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c15894048.lua
  - proche (44 %) : Asura Priest → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1015`
  - proche (41 %) : Raregold Armor → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1304`
  - proche (37 %) : Berserk Dragon → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:77`

- **Miracle Jurassic Egg** `63259351L` — Niv. 4, EARTH DINOSAUR, 0/2000
  > While face-up on the field, this card cannot be banished. Each time a Dinosaur-Type monster(s) is sent to your Graveyard, place 2 counters on this card. You can Tribute this card; Special Summon 1 Dinosaur-Type monster from your Deck whose Level is less than or equal to the number of counters that were on this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63259351.lua
  - proche (40 %) : Blast Magician → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:77`
  - proche (40 %) : UFOroid → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:203`
  - proche (39 %) : Ninjitsu Art of Transformation → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsK.java:92`

- **Babycerasaurus** `36042004L` — Niv. 2, EARTH DINOSAUR, 500/500
  > If this card is destroyed by a card effect and sent to the Graveyard: Special Summon 1 Level 4 or lower Dinosaur-Type monster from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36042004.lua
  - proche (56 %) : Scarr, Scout of Dark World → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsA.java:163`
  - proche (56 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`
  - proche (56 %) : Howling Insect → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:62`

- **Bitelon** `44702857L` — Niv. 6, WATER REPTILE, 2400/1000
  > During battle between this attacking card and a Defense Position monster whose DEF is lower than the ATK of this card, inflict the difference as Battle Damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44702857.lua
  - proche (100 %) : Saber Beetle → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:182`
  - proche (84 %) : Spear Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:822`
  - proche (50 %) : Two Thousand Needles → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:93`

- **Alien Skull** `25920413L` — Niv. 4, WIND REPTILE, 1600/1800
  > You can Tribute 1 face-up Level 3 or lower monster on your opponent's side of the field to Special Summon this card to your opponent's side of the field. If you Special Summon this monster this way, place 1 A-Counter on this card, and you cannot Normal Summon or Set the same turn. (If a monster with an A-Counter battles an "Alien" monster, it loses 300 ATK and DEF for each A-Counter during damage calculation only.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25920413.lua
  - proche (41 %) : Gradius' Option → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:905`
  - proche (41 %) : Dora of Fate → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsM.java:75`
  - proche (38 %) : Armor Exe → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:469`

- **Alien Hunter** `62315111L` — Niv. 4, WATER REPTILE, 1600/800
  > If this card destroys a monster with an A-Counter by battle, it can attack once again in a row.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62315111.lua
  - proche (37 %) : Element Doom → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:173`
  - proche (36 %) : Ruin, Queen of Oblivion → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:319`
  - proche (36 %) : Element Magician → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsC.java:72`

- **Alien Warrior** `98719226L` — Niv. 4, EARTH REPTILE, 1800/1000
  > When this card is destroyed by battle and sent to the Graveyard, place 2 A-Counters on the monster that destroyed it. (If a monster with an A-Counter battles an "Alien" monster, it loses 300 ATK and DEF for each A-Counter during damage calculation only.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98719226.lua
  - proche (43 %) : Cipher Soldier → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsG.java:45`
  - proche (41 %) : Slate Warrior → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsG.java:48`
  - proche (40 %) : Oxygeddon → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsA.java:136`

- **Alien Mother** `24104865L` — Niv. 6, DARK REPTILE, 2300/1500
  > If this card destroys a monster with an A-Counter by battle and sends it to the Graveyard, Special Summon the destroyed monster to your side of the field at the end of the Battle Phase. When this card is removed from the field, all monsters that were Special Summoned by this card's effect are destroyed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24104865.lua
  - proche (47 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:451`
  - proche (39 %) : Sword Hunter → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:464`
  - proche (37 %) : Ghost Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:53`

- **Cosmic Horror Gangi'el** `51192573L` — Niv. 7, LIGHT REPTILE, 2600/2000
  > If you're Tributing a monster on your side of the field that is owned by your opponent, this card can be Normal Summoned with 1 Tribute. Once per turn, you can place 1 A-Counter on a monster on your opponent's side of the field. (If a monster with an A-Counter battles an "Alien" monster, it loses 300 ATK and DEF for each A-Counter during damage calculation only.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51192573.lua
  - proche (39 %) : Infernal Incinerator → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:85`
  - proche (38 %) : Sanga of the Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:240`
  - proche (38 %) : Kazejin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:240`

- **Flying Saucer Muusik'i** `97697678L` — Niv. 5, LIGHT MACHINE, 1000/2000
  > While this card is face-up on the field, you can select and add 1 "Alien" card from your Deck to your hand instead of conducting your normal draw during your Draw Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c97697678.lua
  - proche (51 %) : Freed the Matchless General → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:738`
  - proche (50 %) : Coach Goblin → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:143`
  - proche (48 %) : An Owl of Luck → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:524`

## Pièges CONTINUOUS (4)

- **Cyber Summon Blaster** `63477921L`
  > Each time a Machine monster(s) is Special Summoned, while this card is already face-up in your Spell & Trap Zone: Inflict 300 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63477921.lua
  - proche (42 %) : Gravekeeper's Curse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:220`
  - proche (41 %) : Rapid-Fire Magician → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsB.java:123`
  - proche (41 %) : Grave Ohja → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsD.java:68`

- **Fossil Excavation** `23869735L`
  > Activate this card by discarding 1 card, then target 1 Dinosaur-Type monster in your Graveyard; Special Summon that target. Negate the effects of that monster on the field. When this card leaves the field, destroy that monster. When that monster is destroyed, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23869735.lua
  - proche (62 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:382`
  - proche (59 %) : Soul Resurrection → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:87`
  - proche (53 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:367`

- **Synthetic Seraphim** `16946849L`
  > Each time a Counter Trap Card is activated, immediately after it resolves, Special Summon 1 "Synthetic Seraphim Token" (Fairy/LIGHT/Level 1/ATK 300/DEF 300).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16946849.lua
  - proche (36 %) : Spell Absorption → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:70`
  - proche (32 %) : Chain Burst → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsF.java:26`
  - proche (31 %) : Curse of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:57`

- **Brainwashing Beam** `59258334L`
  > Select 1 monster with at least 1 A-Counter on your opponent's side of the field and take control of that monster. During each of your End Phases, remove 1 A-Counter from that controlled monster. If all A-Counters are removed from that monster, or that monster is destroyed, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c59258334.lua
  - proche (38 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:435`
  - proche (38 %) : Brain Jacker → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsD.java:69`
  - proche (36 %) : Armor Exe → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:469`

## Pièges NORMAL (8)

- **Destiny Mirage** `15294090L`
  > When a "Destiny HERO" monster you control is destroyed and sent to the Graveyard by an opponent's card effect: Special Summon, to your side of the field, all "Destiny HERO" monsters that were destroyed and sent to either Graveyard this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c15294090.lua
  - proche (53 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:451`
  - proche (50 %) : Ghost Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:53`
  - proche (44 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`

- **D - Chain** `43405287L`
  > Target a "Destiny HERO" monster you control; equip this card to that target. It gains 500 ATK. When it destroys a monster your opponent controls by battle and sends it to the Graveyard: Inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43405287.lua
  - proche (47 %) : Fuhma Shuriken → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:110`
  - proche (45 %) : Elemental HERO Shining Flare Wingman → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:184`
  - proche (45 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:686`

- **Crop Circles** `24082387L`
  > Send any number of monsters from your side of the field to the Graveyard to activate this card. Select from your Deck 1 "Alien" monster whose Level is equal to the total Levels of the sent monsters, and Special Summon it. If you fail to find a monster to Special Summon, you take 2000 damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24082387.lua
  - proche (44 %) : The Puppet Magic of Dark Ruler → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:234`
  - proche (41 %) : Dimension Distortion → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:187`
  - proche (41 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:879`

- **The Paths of Destiny** `50470982L`
  > Both players toss a coin once. If a player's result is Heads, they gain 2000 Life Points, and if their result is Tails, they take 2000 damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50470982.lua
  - proche (25 %) : Abare Ushioni → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:88`
  - proche (25 %) : Rain of Mercy → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:71`

- **Orbital Bombardment** `96875080L`
  > Send 1 "Alien" monster from your side of the field to the Graveyard to activate this card. Destroy 1 Spell or Trap Card on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c96875080.lua
  - proche (48 %) : Arcane Archer of the Forest → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:66`
  - proche (45 %) : Orca Mega-Fortress of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:53`
  - proche (43 %) : Blade Rabbit → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:156`

- **Royal Writ of Taxation** `86742443L`
  > Activate only during your opponent's Standby Phase. Select 1 random card from your opponent's hand and look at it. Unless the selected card or a card with the same name is Normal Summoned or activated by the end of your next turn, inflict 1000 damage to your opponent. If the selected card or a card with the same name is Normal Summoned or activated by the end of your next turn, you take 1000 damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c86742443.lua
  - proche (39 %) : Non Aggression Area → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1020`
  - proche (37 %) : Ominous Fortunetelling → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:397`
  - proche (35 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`

- **Wonder Garage** `50684552L`
  > When this face-down card is destroyed and sent to the Graveyard, you can Special Summon 1 Level 4 or lower Machine-Type "roid" monster from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50684552.lua
  - proche (69 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`
  - proche (61 %) : UFOroid → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:203`
  - proche (57 %) : Familiar Knight → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsJ.java:68`

- **Supercharge** `97705809L`
  > When your opponent declares an attack while the only monsters you control are Machine-Type "roid" monster(s): Draw 2 cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c97705809.lua
  - proche (32 %) : Drillago → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:47`
  - proche (31 %) : Gravekeeper's Assailant → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:241`
  - proche (31 %) : Des Croaking → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsA.java:134`
