# Scripts à écrire : SOI

60 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (2)

- **Ancient Gear Castle** `92001300L`
  > All "Ancient Gear" monsters gain 300 ATK. Each time a monster is Normal Summoned/Set, place 1 counter on this card. If you Tribute Summon an "Ancient Gear" monster face-up, you can Tribute this card instead, if the number of its counters is equal to or greater than the number of required Tribute(s).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c92001300.lua
  - proche (37 %) : Blast Magician → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:77`
  - proche (30 %) : Behemoth the King of All Animals → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsE.java:93`
  - proche (30 %) : Magical Marionette → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:289`

- **Samsara** `44182827L`
  > Monster Cards Tributed for a Ritual Summon are returned to the owner's Deck instead of being sent to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44182827.lua

## Magies EQUIP (3)

- **Cyclone Boomerang** `29612557L`
  > Equip only to "Elemental HERO Wildheart". It gains 500 ATK. When the equipped monster is destroyed by a card effect and sent to the Graveyard: Destroy all Spell and Trap Cards on the field, then inflict 100 damage to your opponent for each Spell/Trap Card destroyed by this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29612557.lua
  - proche (50 %) : Fuhma Shuriken → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:110`
  - proche (48 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:669`
  - proche (46 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:640`

- **Symbol of Heritage** `45305419L`
  > Activate only while there are 3 Monster Cards with the same name in your Graveyard. Select 1 of those monsters, Special Summon it, and equip it with this card. When this card is destroyed, destroy the equipped monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45305419.lua
  - proche (52 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:367`
  - proche (47 %) : Dimension Distortion → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:187`
  - proche (47 %) : Fulfillment of the Contract → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsD.java:61`

- **Trial of the Princesses** `72709014L`
  > Equip only to "White Magician Pikeru" or "Ebon Magician Curran"; it gains 800 ATK. During a turn that the equipped monster destroyed a Level 5 or higher monster by battle, you can Tribute the equipped monster and this card to Special Summon from your hand or Deck: 1 "Princess Pikeru" if you Tributed "White Magician Pikeru", or 1 "Princess Curran" if you Tributed "Ebon Magician Curran".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c72709014.lua
  - proche (39 %) : Howling Insect → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:62`
  - proche (39 %) : Masked Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:66`
  - proche (38 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:836`

## Magies NORMAL (5)

- **Hero Heart** `67951831L`
  > Target 1 face-up "Elemental HERO" monster you control; halve its ATK until the end of this turn, but it can attack twice during this turn's Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67951831.lua
  - proche (38 %) : Interdimensional Matter Transporter → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:470`
  - proche (38 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:695`
  - proche (37 %) : Cybernetic Magician → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsB.java:85`

- **Magnet Circle LV2** `94940436L`
  > Special Summon 1 Level 2 or lower Machine-Type monster from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94940436.lua
  - proche (53 %) : Frontline Base → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:209`
  - proche (50 %) : Ultra Evolution Pill → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:241`
  - proche (50 %) : Reinforcement of the Army → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:136`

- **Ancient Gear Factory** `30435145L`
  > Reveal 1 Level 5 or higher "Ancient Gear" monster from your hand, then banish a number of "Ancient Gear" monsters from your Graveyard, whose combined Levels are double the revealed monster's, and if you do, if you Normal Summon the revealed monster this turn, you must Normal Smmon it without Tributing.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c30435145.lua
  - proche (29 %) : Shinato's Ark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:220`
  - proche (29 %) : Contract with the Abyss → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:229`
  - proche (29 %) : Earth Chant → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:299`

- **Ancient Gear Drill** `67829249L`
  > If you control an "Ancient Gear" monster: Discard 1 card; Set 1 Spell Card directly from your Deck. This turn, that Spell Card cannot be activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67829249.lua
  - proche (38 %) : Fairy of the Spring → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:156`
  - proche (34 %) : Metalsilver Armor → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1315`
  - proche (33 %) : Manju of the Ten Thousand Hands → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD.java:72`

- **Phantasmal Martyrs** `93224848L`
  > Activate only while you have 2 or more cards in your hand, and control a face-up "Uria, Lord of Searing Flames" or "Hamon, Lord of Striking Thunder". Send your entire hand to the Graveyard to Special Summon 3 "Phantasmal Martyr Tokens" (Fiend-Type/DARK/Level 1/ATK 0/DEF 0) in Attack Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93224848.lua
  - proche (30 %) : Statue of the Wicked → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:898`
  - proche (28 %) : Transcendent Wings → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsC.java:150`
  - proche (27 %) : Elemental HERO Bubbleman → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsA.java:78`

## Magies QUICK_PLAY (1)

- **Photon Generator Unit** `66607691L`
  > Tribute 2 "Cyber Dragons". Special Summon 1 "Cyber Laser Dragon" from your hand, Deck, or Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c66607691.lua
  - proche (56 %) : Dedication through Light and Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:285`
  - proche (44 %) : Release Restraint → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsD.java:86`
  - proche (44 %) : Ultra Evolution Pill → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:241`

## Magies RITUAL (1)

- **End of the World** `8198712L`
  > This card is used to Ritual Summon "Ruin, Queen of Oblivion" or "Demise, King of Armageddon". You must also Tribute monsters from your hand or field whose total Levels exactly equal the Level of the Ritual Monster you Ritual Summon.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c8198712.lua
  - proche (71 %) : Contract with the Abyss → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:229`
  - proche (71 %) : Earth Chant → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:299`
  - proche (61 %) : Shinato's Ark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:220`

## Monstres Rituels (2)

- **Ruin, Queen of Oblivion** `46427957L` — Niv. 8, LIGHT FAIRY, 2300/2000
  > You can Ritual Summon this card with "End of the World". When this attacking card destroys an opponent's monster by battle: You can activate this effect; this card can make a second attack in a row.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46427957.lua
  - proche (35 %) : Black Luster Soldier - Envoy of the Beginning → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:57`
  - proche (32 %) : The Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (31 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:836`

- **Demise, King of Armageddon** `72426662L` — Niv. 8, DARK FIEND, 2400/2000
  > You can Ritual Summon this card with "End of the World". You can pay 2000 LP; destroy all other cards on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c72426662.lua
  - proche (43 %) : Levia-Dragon - Daedalus → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD.java:83`
  - proche (40 %) : The Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (38 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:791`

## Monstres d'Extra Deck (FUSION) (1)

- **D.3.S. Frog** `9910360L` — Niv. 8, WATER AQUA, 2500/2000
  > "Des Frog" + "Des Frog" + "Des Frog" A Fusion Summon of this card can only be conducted with the above Fusion Material Monsters. This card gains 500 ATK for each "Treeborn Frog" in your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9910360.lua
  - proche (39 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:286`
  - proche (39 %) : Bazoo the Soul-Eater → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:390`
  - proche (36 %) : Mudora → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:30`

## Monstres à effet (33)

- **Uria, Lord of Searing Flames** `6007213L` — Niv. 10, FIRE PYRO, 0/0
  > Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by sending 3 face-up Traps you control to the GY. Gains 1000 ATK for each Continuous Trap in your GY. Once per turn: You can target 1 Set Spell/Trap your opponent controls; destroy that target. Neither player can activate Spell/Trap Cards in response to this effect's activation.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6007213.lua
  - proche (41 %) : Chaos Sorcerer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:73`
  - proche (36 %) : Breaker the Magical Warrior → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:290`
  - proche (36 %) : Swarm of Locusts → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:653`

- **Hamon, Lord of Striking Thunder** `32491822L` — Niv. 10, LIGHT THUNDER, 4000/4000
  > Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by sending 3 face-up Continuous Spell Cards you control to the Graveyard, and cannot be Special Summoned by other ways. If this card destroys an opponent's monster by battle and sends it to the Graveyard: Inflict 1000 damage to your opponent. While this card is in face-up Defense Position, monsters your opponent controls cannot target monsters for attacks, except this one.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32491822.lua
  - proche (49 %) : Inferno → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:80`
  - proche (40 %) : Marauding Captain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:770`
  - proche (38 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:360`

- **Raviel, Lord of Phantasms** `69890967L` — Niv. 10, DARK FIEND, 4000/4000
  > Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by Tributing 3 Fiend-Type monsters, and cannot be Special Summoned by other ways. If your opponent Normal Summons a monster(s): Special Summon 1 "Phantasm Token" (Fiend-Type/DARK/Level 1/ATK 1000/DEF 1000) for each monster Summoned, but it cannot declare an attack. Once per turn: You can Tribute 1 monster; this card gains ATK equal to the original ATK of the Tributed monster until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69890967.lua
  - proche (40 %) : Berserk Dragon → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:77`
  - proche (39 %) : Chaos Sorcerer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:73`
  - proche (37 %) : Chaos Emperor Dragon - Envoy of the End → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:34`

- **Elemental HERO Neo Bubbleman** `5285665L` — Niv. 4, WATER WARRIOR, 800/1200
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by sending an "Elemental Hero Bubbleman" you control and "Metamorphosis" in your hand to the Graveyard. This card's name is treated as "Elemental Hero Bubbleman" while it is face-up on the field. Destroy an opponent's monster that battles this card at the end of the Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c5285665.lua
  - proche (42 %) : Mystic Swordsman LV6 → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:84`
  - proche (37 %) : Archlord Zerato → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsJ.java:37`
  - proche (35 %) : Mystic Swordsman LV4 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:196`

- **Hero Kid** `32679370L` — Niv. 2, EARTH WARRIOR, 300/600
  > When this card is Special Summoned: You can Special Summon any number of "Hero Kid"(s) from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32679370.lua
  - proche (60 %) : Don Turtle → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD.java:56`
  - proche (57 %) : Des Frog → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:159`
  - proche (55 %) : Hyena → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:141`

- **Cyber Barrier Dragon** `68774379L` — Niv. 6, LIGHT MACHINE, 800/2800
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except with "Attack Reflector Unit". Once per turn, while this card is in Attack Position, your opponent's next attack is negated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c68774379.lua
  - proche (33 %) : Master Monk → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:94`
  - proche (31 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`
  - proche (30 %) : Tribute Doll → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1380`

- **Cyber Laser Dragon** `4162088L` — Niv. 7, LIGHT MACHINE, 2400/1800
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except with "Photon Generator Unit". Once per turn, you can destroy 1 monster with ATK or DEF equal to or higher than the ATK of this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4162088.lua
  - proche (42 %) : Freed the Brave Wanderer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:78`
  - proche (36 %) : Master Monk → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:94`
  - proche (36 %) : Gradius' Option → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:905`

- **Ancient Gear** `31557782L` — Niv. 2, EARTH MACHINE, 100/800
  > If you control an "Ancient Gear", you can Special Summon this card (from your hand) in face-up Attack Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31557782.lua
  - proche (50 %) : Pinch Hopper → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:99`
  - proche (50 %) : Black Dragon's Chick → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:70`
  - proche (48 %) : Guardian Grarl → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:666`

- **Ancient Gear Cannon** `80045583L` — Niv. 2, EARTH MACHINE, 500/500
  > You can Tribute this card; inflict 500 damage to your opponent, and if you do, neither player can activate Trap Cards during the Battle Phase of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80045583.lua
  - proche (42 %) : Thunder of Ruler → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1028`
  - proche (41 %) : Pitch-Black Warwolf → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsA.java:53`
  - proche (41 %) : Mirage Dragon → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsA.java:53`

- **Proto-Cyber Dragon** `26439287L` — Niv. 3, LIGHT MACHINE, 1100/600
  > This card's name becomes "Cyber Dragon" while on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c26439287.lua
  - proche (25 %) : Torpedo Fish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`
  - proche (25 %) : Cannonball Spear Shellfish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`

- **Adhesive Explosive** `53828396L` — Niv. 3, WIND MACHINE, 1000/1000
  > Before damage calculation, if this card was attacked by an opponent's monster and was in face-down Defense Position at the start of the Damage Step: Equip this card to the attacking monster. Then, during your opponent's next Standby Phase, destroy the monster this card is equipped to.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53828396.lua
  - proche (50 %) : Reflect Bounder → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:63`
  - proche (43 %) : Kiseitai → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:795`
  - proche (41 %) : Sasuke Samurai → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:619`

- **Machine King Prototype** `89222931L` — Niv. 3, EARTH MACHINE, 1600/1500
  > This card gains 100 ATK and DEF for each Machine-Type monster on the field, except this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89222931.lua
  - proche (75 %) : Perfect Machine King → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsC.java:56`
  - proche (56 %) : Maji-Gire Panda → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:55`
  - proche (53 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:289`

- **B.E.S. Covered Core** `15317640L` — Niv. 7, EARTH MACHINE, 2500/800
  > When this card is Normal Summoned, put 2 counters on it. This card cannot be destroyed by battle. If this card attacks or is attacked, at the end of the Damage Step toss a coin and call it. If you call it wrong, remove 1 counter. If this card battles without a counter, destroy it at the end of the Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c15317640.lua
  - proche (55 %) : B.E.S. Big Core → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:119`
  - proche (47 %) : B.E.S. Crystal Core → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:71`
  - proche (32 %) : Kryuel → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:586`

- **D.D. Guide** `52702748L` — Niv. 4, DARK WARRIOR, 1400/1000
  > When this card is Normal Summoned, give control of it to your opponent. During each player's End Phase, your opponent selects 1 card from the Graveyard of this card's controller and removes it from play.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52702748.lua
  - proche (34 %) : Pixie Knight → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:710`
  - proche (34 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:351`
  - proche (33 %) : Silpheed → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:102`

- **Chain Thrasher** `88190453L` — Niv. 4, WIND WARRIOR, 1000/600
  > This card can attack 1 additional time during the same Battle Phase for each "Chain Thrasher" in your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88190453.lua
  - proche (48 %) : Armed Samurai - Ben Kei → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsD.java:111`
  - proche (43 %) : Twin Swords of Flashing Light - Tryce → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:127`
  - proche (40 %) : Gray Wing → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:854`

- **Disciple of the Forbidden Spell** `15595052L` — Niv. 4, LIGHT WARRIOR, 1700/800
  > When this card is Summoned, declare different Monster Card Attributes equal to the number of "Disciple of the Forbidden Spell"(s) in your Graveyard. If this card attacks a monster that has a declared Attribute, destroy the monster with this card's effect without applying damage calculation.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c15595052.lua
  - proche (38 %) : Disc Fighter → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:101`
  - proche (28 %) : Vampire Lady → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:80`
  - proche (27 %) : The Hunter with 7 Weapons → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:797`

- **Tenkabito Shien** `41589166L` — Niv. 4, FIRE PYRO, 1500/1000
  > This card is unaffected by the effects of Trap Cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41589166.lua
  - proche (38 %) : Torpedo Fish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`
  - proche (38 %) : Cannonball Spear Shellfish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`
  - proche (38 %) : Deepsea Warrior → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:429`

- **Parasitic Ticky** `87978805L` — Niv. 1, EARTH INSECT, -1/-1
  > The ATK and DEF of this card are each equal to the number of tokens on the field x 500.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c87978805.lua
  - proche (53 %) : Gren Maju Da Eiza → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:80`
  - proche (50 %) : Goblin King → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:37`
  - proche (44 %) : Flash Assailant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:777`

- **Gokipon** `14472500L` — Niv. 2, EARTH INSECT, 800/800
  > When this card is destroyed by battle and sent to the GY: You can add 1 Insect monster with 1500 or less ATK from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14472500.lua
  - proche (76 %) : Howling Insect → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:62`
  - proche (70 %) : Birdface → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:573`
  - proche (69 %) : Masked Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:66`

- **Silent Insect** `40867519L` — Niv. 2, EARTH INSECT, 200/300
  > This card is changed to Defense Position when it is Normal Summoned or Flip Summoned. Negate the effects of all Continuous Spell Cards and Continuous Trap Cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40867519.lua
  - proche (36 %) : Mystic Probe → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:523`
  - proche (36 %) : Metal Detector → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:527`
  - proche (33 %) : Eagle Eye → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsA.java:50`

- **Chainsaw Insect** `77252217L` — Niv. 4, EARTH INSECT, 2400/0
  > At the end of the Damage Step, if this card attacked or was attacked: Your opponent draws 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77252217.lua
  - proche (44 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:124`
  - proche (43 %) : Gravekeeper's Curse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:220`
  - proche (40 %) : Ancient Gear Soldier → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsB.java:70`

- **Anteatereatingant** `13250922L` — Niv. 5, EARTH INSECT, 2000/500
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by sending 2 Spell or Trap Cards you control to the Graveyard. You can destroy 1 Spell or Trap Card your opponent controls. If you activate this effect, this card cannot attack during this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c13250922.lua
  - proche (46 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:637`
  - proche (44 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:640`
  - proche (44 %) : Master Monk → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:94`

- **Saber Beetle** `49645921L` — Niv. 6, EARTH INSECT, 2400/600
  > During battle between this attacking card and a Defense Position monster whose DEF is lower than the ATK of this card, inflict the difference as Battle Damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49645921.lua
  - proche (84 %) : Spear Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:822`
  - proche (50 %) : Two Thousand Needles → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:93`
  - proche (45 %) : Meteorain → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1035`

- **Doom Dozer** `76039636L` — Niv. 8, EARTH INSECT, 2800/2600
  > Cannot be Normal Summoned or Set. Must be Special Summoned (from your hand) by banishing 2 Insect-Type monsters from your Graveyard, and cannot be Special Summoned by other ways. When this card inflicts Battle Damage to your opponent: Send the top card of their Deck to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76039636.lua
  - proche (49 %) : Inferno → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:80`
  - proche (44 %) : Silpheed → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:102`
  - proche (44 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:714`

- **Treeborn Frog** `12538374L` — Niv. 1, WATER AQUA, 100/100
  > Once per turn, during your Standby Phase, if this card is in your Graveyard and you do not control "Treeborn Frog": You can Special Summon this card. You must control no Spell/Trap Cards to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12538374.lua
  - proche (55 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:169`
  - proche (47 %) : Call of the Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1075`
  - proche (39 %) : Elemental HERO Bubbleman → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsA.java:78`

- **Beelze Frog** `49522489L` — Niv. 3, WATER AQUA, 1200/800
  > This card gains 300 ATK for each "T.A.D.P.O.L.E." in your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49522489.lua
  - proche (90 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:286`
  - proche (75 %) : Mudora → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:30`
  - proche (67 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:289`

- **Princess Pikeru** `75917088L` — Niv. 4, LIGHT SPELLCASTER, 2000/0
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except with "Trial of the Princesses". During your Standby Phase, gain 800 Life Points for each monster you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75917088.lua
  - proche (39 %) : White Magician Pikeru → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:111`
  - proche (39 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:334`
  - proche (38 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`

- **Princess Curran** `2316186L` — Niv. 4, DARK SPELLCASTER, 2000/0
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except with "Trial of the Princesses". During your Standby Phase, inflict 600 damage to your opponent for each monster they control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2316186.lua
  - proche (52 %) : Ebon Magician Curran → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsA.java:142`
  - proche (41 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`
  - proche (39 %) : Inferno → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:80`

- **Memory Crusher** `48700891L` — Niv. 3, DARK FIEND, 1000/600
  > If this card successfully attacks directly, inflict 100 damage to your opponent for each card in their Extra Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48700891.lua
  - proche (56 %) : Cemetary Bomb → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:127`
  - proche (53 %) : Des Koala → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:606`
  - proche (47 %) : Secret Barrel → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1054`

- **Malice Ascendant** `14255590L` — Niv. 4, DARK ZOMBIE, 700/1000
  > During your opponent's Standby Phase, send 1 card from the top of their Deck to the Graveyard for each "Malice Ascendant" in your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14255590.lua
  - proche (45 %) : Gravekeeper's Servant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:482`
  - proche (38 %) : Spiritual Water Art - Aoi → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsB.java:52`
  - proche (37 %) : Armed Dragon LV3 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:208`

- **Grass Phantom** `41249545L` — Niv. 3, WATER PLANT, 1000/1000
  > This card gains 500 ATK for each "Grass Phantom" in your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41249545.lua
  - proche (75 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:286`
  - proche (64 %) : Mudora → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:30`
  - proche (57 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:289`

- **Sand Moth** `73648243L` — Niv. 4, EARTH ROCK, 1000/2000
  > When this face-down Defense Position card is destroyed and sent to the Graveyard, except by battle, switch the original ATK and DEF of this card and Special Summon it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73648243.lua
  - proche (47 %) : Statue of the Wicked → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:898`
  - proche (45 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:693`
  - proche (45 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:835`

- **Divine Dragon - Excelion** `10032958L` — Niv. 5, LIGHT DRAGON, 1500/900
  > When this card is Normal Summoned, it gets 1 of the following effects for each "Divine Dragon - Excelion" in your Graveyard when this effect resolves (your choice). These effects cannot accumulate. ● This card gains 1000 ATK. ● If this card destroys an opponent's monster by battle, it can attack once again in a row. ● When this card destroys a monster by battle and sends it to the Graveyard, inflict damage to your opponent equal to the ATK of the destroyed monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10032958.lua
  - proche (40 %) : Element Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:85`
  - proche (38 %) : KA-2 Des Scissors → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:34`
  - proche (38 %) : Needle Burrower → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:34`

## Pièges COUNTER (2)

- **Goblin Out of the Frying Pan** `69632396L`
  > Pay 500 Life Points. Negate the activation of a Spell Card and return it to the owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69632396.lua
  - proche (40 %) : Armor Break → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:107`
  - proche (39 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:263`
  - proche (39 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:269`

- **Malfunction** `6137095L`
  > Pay 500 Life Points. Negate the activation of a Trap Card and return it to its original position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6137095.lua
  - proche (44 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:269`
  - proche (41 %) : Crimson Ninja → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD.java:34`
  - proche (38 %) : Reaper of the Cards → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:134`

## Pièges NORMAL (10)

- **Super Junior Confrontation** `29590905L`
  > Activate only when an opponent's monster declares an attack. Negate the battle, and 1 monster with the lowest ATK in face-up Attack Position your opponent controls battles against 1 monster with the lowest DEF in face-up Defense Position you control. After that battle, end the Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29590905.lua
  - proche (46 %) : Dark Spirit of the Silent → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:541`
  - proche (36 %) : Enemy Controller → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:99`
  - proche (36 %) : Gravekeeper's Assailant → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:241`

- **Miracle Kids** `55985014L`
  > Target 1 monster your opponent controls; that target loses 400 ATK for each "Hero Kid" in your Graveyard, until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55985014.lua
  - proche (50 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:390`
  - proche (44 %) : Amazoness Blowpiper → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:638`
  - proche (43 %) : Mask of Weakness → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:74`

- **Attack Reflector Unit** `91989718L`
  > Tribute 1 "Cyber Dragon". Special Summon 1 "Cyber Barrier Dragon" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c91989718.lua
  - proche (53 %) : Dedication through Light and Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:285`
  - proche (50 %) : Release Restraint → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsD.java:86`
  - proche (50 %) : Ultra Evolution Pill → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:241`

- **Damage Condenser** `28378427L`
  > When you take battle damage: Discard 1 card; Special Summon 1 monster from your Deck with ATK less than or equal to the battle damage you took, in face-up Attack Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28378427.lua
  - proche (60 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:834`
  - proche (58 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:693`
  - proche (58 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:835`

- **Karma Cut** `71587526L`
  > Discard 1 card, then target 1 face-up monster your opponent controls; banish that target, then banish all cards with the same name as that monster from your opponent's Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71587526.lua
  - proche (50 %) : Chain Disappearance → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:137`
  - proche (45 %) : Dark Core → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1371`
  - proche (42 %) : Phoenix Wing Wind Blast → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:65`

- **Next to be Lost** `7076131L`
  > Select 1 face-up monster you control. Send 1 card from your Deck to the Graveyard with the same name as the selected card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7076131.lua
  - proche (48 %) : Machine Duplication → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:115`
  - proche (45 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:92`
  - proche (40 %) : Shien's Spy → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsB.java:95`

- **Generation Shift** `34460239L`
  > Target 1 face-up monster you control; destroy that target, then add 1 card with the same name as the destroyed card from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34460239.lua
  - proche (54 %) : Machine Duplication → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:115`
  - proche (46 %) : Assault on GHQ → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:80`
  - proche (43 %) : Dark Designator → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1190`

- **Full Salvo** `70865988L`
  > When this card resolves, send your entire hand to the Graveyard. Inflict 200 damage to your opponent for each card you sent to the Graveyard by this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70865988.lua
  - proche (57 %) : Elephant Statue of Disaster → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:38`
  - proche (50 %) : Mine Golem → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:100`
  - proche (46 %) : Minar → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:255`

- **Success Probability 0%** `6859683L`
  > Send 2 random Fusion Monsters from your opponent's Extra Deck to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6859683.lua
  - proche (40 %) : The Graveyard in the Fourth Dimension → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:250`
  - proche (39 %) : Polymerization → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:186`
  - proche (38 %) : Ray of Hope → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:435`

- **Option Hunter** `33248692L`
  > Activate only when a monster you control is destroyed by battle and sent to the Graveyard. Gain Life Points equal to the original ATK of the destroyed monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c33248692.lua
  - proche (57 %) : Guardian Angel Joan → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:57`
  - proche (41 %) : Nitro Unit → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsF.java:101`
  - proche (35 %) : Altar for Tribute → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:449`
