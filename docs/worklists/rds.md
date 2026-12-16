# Scripts à écrire : RDS

54 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (2)

- **Mokey Mokey Smackdown** `1965724L`
  > While a face-up "Mokey Mokey" is on your side of the field, if a Fairy-Type monster on your side of the field is destroyed, the ATK of each "Mokey Mokey" on your side of the field becomes 3000 until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1965724.lua
  - proche (48 %) : Rafflesia Seduction → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:106`
  - proche (48 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:687`
  - proche (46 %) : The Little Swordsman of Aile → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:192`

- **Lighten the Load** `37231841L`
  > Once per turn, you can add 1 Level 7 or higher monster from your hand to your Deck and shuffle it, then draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37231841.lua
  - proche (50 %) : Gather Your Mind → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:71`
  - proche (48 %) : Frontline Base → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:215`
  - proche (42 %) : Archfiend's Oath → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:303`

## Magies EQUIP (3)

- **Necklace of Command** `48576971L`
  > When a monster you control that's equipped with this card is destroyed by battle, and this card is sent to the Graveyard, you can either: ● Draw 1 card. OR ● Discard 1 random card from your opponent's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48576971.lua
  - proche (50 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`
  - proche (50 %) : Howling Insect → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:62`
  - proche (50 %) : Masked Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:66`

- **Flint** `75560629L`
  > The equipped monster loses 300 ATK and cannot change its battle position or declare an attack. If this card is destroyed because the equipped monster is destroyed: Target 1 monster on the field; equip this card to that monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75560629.lua
  - proche (46 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`
  - proche (45 %) : Kaiser Glider → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:88`
  - proche (41 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:456`

- **Ballista of Rampart Smashing** `242146L`
  > If the equipped monster attacks a face-down Defense Position monster, it gains 1500 ATK during damage calculation only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c242146.lua
  - proche (47 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:292`
  - proche (43 %) : 8-Claws Scorpion → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:686`
  - proche (40 %) : Penumbral Soldier Lady → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:75`

## Magies FIELD (1)

- **Harpies' Hunting Ground** `75782277L`
  > All Winged Beast monsters gain 200 ATK/DEF. If any "Harpie Lady" or "Harpie Lady Sisters" is Normal or Special Summoned: The player who conducted the Summon targets 1 Spell/Trap on the field; that player destroys that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75782277.lua
  - proche (33 %) : Mountain → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:115`
  - proche (31 %) : Sogen → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:116`
  - proche (29 %) : Forest → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:114`

## Magies NORMAL (4)

- **Triangle Ecstasy Spark** `12181376L`
  > Until the end of this turn, the ATK of all "Harpie Lady Sisters" currently on the field becomes 2700, your opponent cannot activate any Trap Cards, also negate all your opponent's Trap effects on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12181376.lua
  - proche (34 %) : Sonic Jammer → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:61`
  - proche (31 %) : Pyramid Energy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1325`
  - proche (31 %) : Curse of Aging → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:975`

- **Machine Duplication** `63995093L`
  > Target 1 Machine monster you control with 500 or less ATK; Special Summon up to 2 monsters from your Deck with the same name as that face-up monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63995093.lua
  - proche (45 %) : Gravekeeper's Spy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:502`
  - proche (42 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:826`
  - proche (41 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:685`

- **Back to Square One** `47453433L`
  > Discard 1 card, then target 1 monster on the field; place that target on the top of the Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47453433.lua
  - proche (64 %) : Dark Core → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1359`
  - proche (62 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:327`
  - proche (54 %) : Raigeki Break → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:984`

- **Monster Reincarnation** `74848038L`
  > Discard 1 card, then target 1 monster in your GY; add it to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74848038.lua
  - proche (50 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:327`
  - proche (46 %) : The Warrior Returning Alive → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:144`
  - proche (43 %) : Spell Reproduction → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:183`

## Magies QUICK_PLAY (2)

- **Serial Spell** `49398568L`
  > Activate only when you activate one of your Normal Spell Cards. Discard all the cards in your hand to the Graveyard. The effect of this card becomes the same as the Normal Spell Card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49398568.lua
  - proche (40 %) : Mystic Probe → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:532`
  - proche (38 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:649`
  - proche (35 %) : Forced Requisition → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:673`

- **Malice Dispersion** `13626450L`
  > Discard 1 card from your hand. Destroy all face-up Continuous Trap Cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c13626450.lua
  - proche (57 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:813`
  - proche (47 %) : Special Hurricane → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:80`
  - proche (45 %) : Tribe-Infecting Virus → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:661`

## Monstres FLIP (1)

- **Dekoichi the Battlechanted Locomotive** `87621407L` — Niv. 4, DARK MACHINE, 1400/1000
  > FLIP: Draw 1 card, then draw 1 additional card for each face-up "Bokoichi the Freightening Car" you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c87621407.lua
  - proche (35 %) : United We Stand → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:97`
  - proche (33 %) : Magical Plant Mandragola → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:466`
  - proche (30 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:100`

## Monstres à effet (29)

- **The Creator** `61505339L` — Niv. 8, LIGHT THUNDER, 2300/3000
  > Cannot be Special Summoned from the Graveyard. Once per turn: You can target 1 monster in your Graveyard; send 1 card from your hand to the Graveyard, and if you do, Special Summon that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c61505339.lua
  - proche (51 %) : Chaos Sorcerer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:73`
  - proche (50 %) : Frontline Base → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:215`
  - proche (47 %) : A Hero Emerges → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:200`

- **The Creator Incarnate** `97093037L` — Niv. 4, LIGHT WARRIOR, 1600/1500
  > You can Tribute this card; Special Summon 1 "The Creator" from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c97093037.lua
  - proche (56 %) : Pinch Hopper → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:99`
  - proche (56 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`
  - proche (55 %) : Black Dragon's Chick → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:70`

- **Ultimate Insect LV3** `34088136L` — Niv. 3, WIND INSECT, 1400/900
  > If this card was Special Summoned by the effect of "Ultimate Insect LV1", while it remains on the field all of your opponent's monsters lose 300 ATK. During your Standby Phase, by sending this face-up card to the Graveyard, Special Summon 1 "Ultimate Insect LV5" from your hand or Deck. (You cannot activate this effect the turn this card is Normal Summoned, Special Summoned, or flipped face-up.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34088136.lua
  - proche (73 %) : Ultimate Insect LV1 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:141`
  - proche (43 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`
  - proche (39 %) : Dark Dust Spirit → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:630`

- **Mystic Swordsman LV6** `60482781L` — Niv. 6, EARTH WARRIOR, 2300/1700
  > Cannot be Normal Summoned (but can be Normal Set). At the start of the Damage Step, if this card attacked a face-down Defense Position monster: Destroy that monster, and if you do, you can place it on top of your opponent's Deck instead of sending it to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c60482781.lua
  - proche (53 %) : Mystic Swordsman LV4 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:195`
  - proche (42 %) : Mystic Swordsman LV2 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:188`
  - proche (42 %) : Sasuke Samurai → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:619`

- **Silent Swordsman LV3** `1995985L` — Niv. 3, LIGHT WARRIOR, 1000/1000
  > Negate your opponent's Spell effects that target this card. During your Standby Phase: You can send this face-up card to the Graveyard; Special Summon 1 "Silent Swordsman LV5" from your hand or Deck. You cannot activate this effect the turn this card is Summoned or flipped face-up.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1995985.lua
  - proche (61 %) : Ultimate Insect LV1 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:141`
  - proche (50 %) : Horus the Black Flame Dragon LV6 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:156`
  - proche (49 %) : Armed Dragon LV3 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:207`

- **Nightmare Penguin** `81306586L` — Niv. 4, WATER AQUA, 900/1800
  > All face-up WATER monsters you control gain 200 ATK. When this card is flipped face-up: Target 1 card your opponent controls; return that target to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81306586.lua
  - proche (43 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:993`
  - proche (42 %) : Guardian Sphinx → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:694`
  - proche (41 %) : Night Assailant → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:85`

- **Heavy Mech Support Platform** `23265594L` — Niv. 3, DARK MACHINE, 500/500
  > Once per turn, you can either: Target 1 Machine monster you control; equip this card to that target, OR: Unequip this card and Special Summon it. A monster equipped with this card gains 500 ATK/DEF, also if the equipped monster would be destroyed by battle or card effect, destroy this card instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23265594.lua
  - proche (91 %) : Y-Dragon Head → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:96`
  - proche (89 %) : Z-Metal Tank → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:101`
  - proche (64 %) : Zombie Tiger → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:151`

- **Perfect Machine King** `18891691L` — Niv. 8, EARTH MACHINE, 2700/1500
  > This card gains 500 ATK for each other Machine-Type monster on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18891691.lua
  - proche (56 %) : Mudora → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:30`
  - proche (53 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:286`
  - proche (50 %) : Amazoness Paladin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:626`

- **Element Magician** `65260293L` — Niv. 4, LIGHT SPELLCASTER, 1500/1200
  > This monster gets the following effect(s) while there is a monster(s) with the following Attribute(s) on the field: ● WATER: Control of this card cannot switch. ● WIND: If this card destroyed your opponent's monster by battle, it can attack once again in a row.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c65260293.lua
  - proche (73 %) : Element Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:85`
  - proche (62 %) : Element Soldier → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:97`
  - proche (38 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:427`

- **Element Saurus** `92755808L` — Niv. 4, DARK DINOSAUR, 1500/1200
  > Gains the following effect(s) while there is a monster(s) with the following Attribute(s) on the field. ● FIRE: This card gains 500 ATK. ● EARTH: Negate the effects of Effect Monsters destroyed by battle with this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c92755808.lua
  - proche (57 %) : Element Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:85`
  - proche (56 %) : Element Soldier → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:97`
  - proche (45 %) : Wicked-Breaking Flamberge - Baou → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:119`

- **Roc from the Valley of Haze** `28143906L` — Niv. 6, WIND WINGED_BEAST, 2400/1400
  > When this card is sent directly from your hand to the Graveyard, add this card to the Deck and shuffle it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28143906.lua
  - proche (71 %) : Outstanding Dog Marron → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:76`
  - proche (53 %) : Regenerating Mummy → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:42`
  - proche (52 %) : Birdface → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:573`

- **Sasuke Samurai #4** `64538655L` — Niv. 4, WIND WARRIOR, 1200/1200
  > If this card battles a monster, toss a coin and call heads or tails before damage calculation. If you call it right, destroy the opponent's monster with this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64538655.lua
  - proche (41 %) : Kryuel → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:586`
  - proche (31 %) : Disc Fighter → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:101`
  - proche (31 %) : D.D. Warrior Lady → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:85`

- **Harpie Lady 1** `91932350L` — Niv. 4, WIND WINGED_BEAST, 1300/1400
  > (This card's name is always treated as "Harpie Lady".) All WIND monsters gain 300 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c91932350.lua
  - proche (42 %) : A Legendary Ocean → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1040`
  - proche (38 %) : Rising Air Current → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:791`
  - proche (29 %) : Gaia Power → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:788`

- **Harpie Lady 2** `27927359L` — Niv. 4, WIND WINGED_BEAST, 1300/1400
  > (This card's name is always treated as "Harpie Lady".) Negate the effects of Flip monsters this card destroys by battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c27927359.lua
  - proche (35 %) : Twin-Headed Wolf → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:727`

- **Harpie Lady 3** `54415063L` — Niv. 4, WIND WINGED_BEAST, 1300/1400
  > (This card's name is always treated as "Harpie Lady".) An opponent's monster that battles this card cannot declare an attack during your opponent's next 2 turns.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c54415063.lua
  - proche (32 %) : Dark Designator → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1190`
  - proche (29 %) : Cat's Ear Tribe → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:758`
  - proche (27 %) : Zombyra the Dark → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:265`

- **Raging Flame Sprite** `90810762L` — Niv. 3, FIRE PYRO, 100/200
  > This card can attack your opponent directly. If this card inflicts battle damage to your opponent by a direct attack: This card gains 1000 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90810762.lua
  - proche (50 %) : Zombyra the Dark → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:265`
  - proche (47 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:124`
  - proche (41 %) : Decayed Commander → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:563`

- **Thestalos the Firestorm Monarch** `26205777L` — Niv. 6, FIRE PYRO, 2400/1000
  > If this card is Tribute Summoned: Discard 1 random card from your opponent's hand, then, if it was a Monster Card, inflict damage to your opponent equal to its original Level x 100.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c26205777.lua
  - proche (40 %) : Elephant Statue of Disaster → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:38`
  - proche (38 %) : Gravekeeper's Curse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:220`
  - proche (38 %) : Type Zero Magic Crusher → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:352`

- **Eagle Eye** `53693416L` — Niv. 3, WIND WINGED_BEAST, 1300/1200
  > When this card is Normal Summoned successfully, no Trap Cards can be activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53693416.lua
  - proche (37 %) : Metal Detector → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:536`
  - proche (35 %) : Mobius the Frost Monarch → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:82`
  - proche (32 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`

- **Tactical Espionage Expert** `89698120L` — Niv. 3, EARTH WARRIOR, 1300/1200
  > When this card is Normal Summoned successfully, no Trap Cards can be activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89698120.lua
  - proche (37 %) : Metal Detector → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:536`
  - proche (35 %) : Mobius the Frost Monarch → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:82`
  - proche (32 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`

- **Invasion of Flames** `26082229L` — Niv. 3, FIRE PYRO, 1300/1200
  > When this card is Normal Summoned successfully, no Trap Cards can be activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c26082229.lua
  - proche (37 %) : Metal Detector → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:536`
  - proche (35 %) : Mobius the Frost Monarch → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:82`
  - proche (32 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`

- **Creeping Doom Manta** `52571838L` — Niv. 3, WATER FISH, 1300/1200
  > When this card is Normal Summoned successfully, no Trap Cards can be activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52571838.lua
  - proche (37 %) : Metal Detector → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:536`
  - proche (35 %) : Mobius the Frost Monarch → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:82`
  - proche (32 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`

- **Pitch-Black Warwolf** `88975532L` — Niv. 4, DARK BEAST_WARRIOR, 1600/600
  > Your opponent cannot activate Trap Cards during the Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88975532.lua
  - proche (41 %) : Sonic Jammer → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:61`
  - proche (39 %) : Trap Jammer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:112`
  - proche (38 %) : Protector of the Sanctuary → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsI.java:59`

- **Mirage Dragon** `15960641L` — Niv. 4, LIGHT DRAGON, 1600/600
  > Your opponent cannot activate Trap Cards during the Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c15960641.lua
  - proche (41 %) : Sonic Jammer → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:61`
  - proche (39 %) : Trap Jammer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:112`
  - proche (38 %) : Protector of the Sanctuary → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsI.java:59`

- **Gaia Soul the Combustible Collective** `51355346L` — Niv. 4, FIRE PYRO, 2000/0
  > Once per turn: You can Tribute up to 2 Pyro-Type monsters; this card gains 1000 ATK for each. If this card attacks a Defense Position monster, inflict piercing battle damage to your opponent. During the End Phase: Destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51355346.lua
  - proche (44 %) : Bazoo the Soul-Eater → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:390`
  - proche (44 %) : Big Bang Shot → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1313`
  - proche (44 %) : Little-Winguard → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:699`

- **Fox Fire** `88753985L` — Niv. 2, FIRE PYRO, 300/200
  > During the End Phase, if this card was destroyed by battle and sent to the Graveyard this turn and was face-up at the start of the Damage Step: Special Summon this card from the Graveyard. This face-up card cannot be Tributed for a Tribute Summon.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88753985.lua
  - proche (42 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:460`
  - proche (41 %) : Mystic Swordsman LV2 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:188`
  - proche (40 %) : D.D. Scout Plane → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:168`

- **B.E.S. Big Core** `14148099L` — Niv. 6, DARK MACHINE, 2300/1100
  > If this card is Normal Summoned: Place 3 counters on it. Cannot be destroyed by battle. At the end of the Damage Step, if this card battled: Remove 1 counter from this card. If you cannot, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14148099.lua
  - proche (38 %) : Breaker the Magical Warrior → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:296`
  - proche (34 %) : Mystic Swordsman LV4 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:195`
  - proche (32 %) : Ryu Kokki → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:89`

- **Fusilier Dragon, the Dual-Mode Beast** `51632798L` — Niv. 7, DARK MACHINE, 2800/2000
  > You can Normal Summon/Set this card without Tributing, but its original ATK and DEF become halved.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51632798.lua
  - proche (28 %) : Twin-Headed Behemoth → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:931`
  - proche (28 %) : Stray Lambs → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:207`
  - proche (26 %) : A Man with Wdjat → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:125`

- **A-Team: Trap Disposal Unit** `13026402L` — Niv. 2, FIRE MACHINE, 300/400
  > This effect can be used during either player's turn. When your opponent activates a Trap Card, Tribute this face-up card to negate the activation of the Trap Card and destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c13026402.lua
  - proche (64 %) : Maryokutai → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:274`
  - proche (53 %) : Gravekeeper's Watcher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:89`
  - proche (50 %) : Trap Jammer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:112`

- **Homunculus the Alchemic Being** `40410110L` — Niv. 4, LIGHT PLANT, 1800/1600
  > Once per turn: You can change the Attribute of this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40410110.lua
  - proche (56 %) : Little-Winguard → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:699`
  - proche (42 %) : Karate Man → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:403`
  - proche (42 %) : Des Lacooda → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:184`

## Pièges CONTINUOUS (4)

- **Xing Zhen Hu** `76515293L`
  > Activate by selecting 2 Set Spell or Trap Cards on the field. The selected Spell or Trap Cards cannot be activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76515293.lua
  - proche (35 %) : Tornado Bird → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:181`
  - proche (35 %) : Spell Canceller → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:599`
  - proche (35 %) : Jinzo → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:515`

- **Rare Metalmorph** `12503902L`
  > Activate this card by targeting 1 Machine-Type monster on the field; it gains 500 ATK. Once, negate a Spell effect that targets that monster. When that monster leaves the field, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12503902.lua
  - proche (43 %) : Chaos Command Magician → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:753`
  - proche (43 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:391`
  - proche (41 %) : Soul Resurrection → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:87`

- **Chain Burst** `48276469L`
  > Each time a player activates a Trap Card, they take 1000 damage immediately after it resolves.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48276469.lua
  - proche (50 %) : Curse of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:57`
  - proche (35 %) : Greed → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsD.java:63`
  - proche (25 %) : Tower of Babel → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:48`

- **Astral Barrier** `37053871L`
  > If your opponent's monster attacks a monster you control: You can make the attack a direct attack instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37053871.lua
  - proche (40 %) : Patrician of Darkness → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:890`
  - proche (35 %) : Jam Defender → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:250`
  - proche (31 %) : Mystic Lamp → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:51`

## Pièges COUNTER (1)

- **Divine Wrath** `49010598L`
  > When a monster effect is activated: Discard 1 card; negate the activation, and if you do, destroy that monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49010598.lua
  - proche (73 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:263`
  - proche (63 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:269`
  - proche (60 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:282`

## Pièges NORMAL (7)

- **Tragedy** `35686188L`
  > When a face-up Attack Position monster(s) your opponent controls is changed to face-up Defense Position: Destroy all Defense Position monsters your opponent controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c35686188.lua
  - proche (63 %) : Dark Mirror Force → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:157`
  - proche (58 %) : Dream Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:162`
  - proche (53 %) : Mirror Force → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:106`

- **Fruits of Kozaky's Studies** `49998907L`
  > Look at the top 3 cards of your Deck and return those cards to the top of the Deck in any order.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49998907.lua
  - proche (71 %) : Spellbook Organization → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1451`
  - proche (53 %) : Big Eye → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:366`
  - proche (35 %) : Soul Reversal → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:152`

- **Mind Haxorz** `75392615L`
  > Pay 500 Life Points. Look at your opponent's hand and all Set cards on their side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75392615.lua
  - proche (45 %) : Gryphon's Feather Duster → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:197`
  - proche (45 %) : Confiscation → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:702`
  - proche (41 %) : Dark Cat with White Tail → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:615`

- **Fuh-Rin-Ka-Zan** `1781310L`
  > When there are face-up WIND, WATER, FIRE and EARTH monster(s) on the field: Apply 1 of these effects. ● Destroy all monsters your opponent controls. ● Destroy all Spell and Trap Cards your opponent controls. ● Discard 2 random cards from your opponent's hand. ● Draw 2 cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1781310.lua
  - proche (39 %) : Lady Ninja Yae → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:42`
  - proche (37 %) : Tribe-Infecting Virus → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:661`
  - proche (36 %) : Light of Judgment → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsM.java:58`

- **Pikeru's Circle of Enchantment** `74270067L`
  > Damage to you from card effects becomes 0 until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74270067.lua
  - proche (45 %) : Hallowed Life Barrier → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsE.java:55`
  - proche (41 %) : Graverobber → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:797`
  - proche (38 %) : Bazoo the Soul-Eater → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:390`

- **Spell Purification** `1669772L`
  > Discard 1 card from your hand. Destroy all face-up Continuous Spell Cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1669772.lua
  - proche (57 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:813`
  - proche (47 %) : Special Hurricane → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:80`
  - proche (45 %) : Tribe-Infecting Virus → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:661`

- **Covering Fire** `74458486L`
  > During the Damage Step, while an opponent's monster is attacking a monster you control: Target 1 other face-up monster you control; your attacked monster gains ATK equal to that target's ATK during the Damage Step only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74458486.lua
  - proche (50 %) : Sanga of the Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:239`
  - proche (50 %) : Kazejin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:239`
  - proche (50 %) : Suijin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:239`
