# Scripts à écrire : CRV

52 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Classement par mécanique (lots ; ★ = primitive probablement à créer)

| Lot | Mécanique | Cartes | Nb |
|---|---|---|---|
| A | Main vide / condition simple (primitives existantes) | Cyber Dragon, Elemental HERO Bubbleman, Cybernetic Cyclopean, Mechanical Hound (★ « l'adversaire ne peut pas activer de Magies »), Cyber Archfiend, Fire Darts, Magical Explosion, Pot of Generosity, System Down, Des Croaking, Ebon Magician Curran | 11 |
| B | Coût Sacrifice/défausse + effet direct | Spiritual Arts ×4 (Kurogane, Aoi, Kurenai, Miyabi ★ bas du Deck), Rising Energy, Cybernetic Magician (★ ATK devient N jusqu'à la End Phase), Shien's Spy, A Rival Appears!, Conscription | 9 |
| C | Fusion (`fusionSummon`, `fusionSummonBanishing`, `fusionMaterialsInGraveyard`) | Power Bond, Miracle Fusion, Dragon's Mirror, Fusion Recovery, Wroughtweiler, Bubble Shuffle, Transcendent Wings, Winged Kuriboh LV10, Spark Blaster | 9 |
| D | Combat / Damage Step | Steamroid, Skyscraper, Drillroid, Gyroid (★ 1 fois par tour non détruit au combat), Goblin Elite Attack Force, Indomitable Fighter Lei Lei (★ position verrouillée après attaque), Dimension Wall, Prepare to Strike Back, Jetroid (★ Pièges depuis la main), D.D. Trap Hole (★ « Pose exactement 1 monstre ») | 10 |
| E | Compteurs, Unions, auras, Cimetière | B.E.S. Crystal Core, Dark Catapulter, Batteryman C, Tyranno Infinity, Giant Kozaky, Doitsu, Protective Soul Ailin (`MfcScripts.union`), Des Frog, T.A.D.P.O.L.E., Poison Draw Frog, UFOroid, D.D.M., Patroid (★ regarder une carte face verso) | 13 |

Fuzz CRV (`FocusFuzzTest`) à ajouter avec le lot A (il faut au moins une carte scriptée).

## Magies EQUIP (1)

- **Spark Blaster** `97362768L`
  > Equip only to "Elemental HERO Sparkman". During your Main Phase: You can target 1 face-up monster; change the battle position of that target. After you use this effect 3 times, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c97362768.lua
  - proche (40 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:993`
  - proche (39 %) : Gravekeeper's Assailant → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:241`
  - proche (38 %) : Wandering Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:393`

## Magies FIELD (1)

- **Skyscraper** `63035430L`
  > If an "Elemental HERO" monster attacks a monster that has a higher ATK, the attacking monster gains 1000 ATK during damage calculation only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63035430.lua
  - proche (48 %) : Ballista of Rampart Smashing → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsC.java:105`
  - proche (45 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:292`
  - proche (38 %) : Penumbral Soldier Lady → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:75`

## Magies NORMAL (8)

- **Power Bond** `37630732L`
  > Fusion Summon 1 Machine Fusion Monster from your Extra Deck, using monsters from your hand or field as Fusion Material, and it gains ATK equal to its original ATK. During the End Phase of the turn this card is activated, you take damage equal to the amount of ATK gained from this effect at the time of the Summon.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37630732.lua
  - proche (39 %) : Summoner of Illusions → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:426`
  - proche (37 %) : Polymerization → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:186`
  - proche (35 %) : Super Rejuvenation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:319`

- **Fusion Recovery** `18511384L`
  > Target 1 "Polymerization" in your GY, and 1 monster in your GY that was used as material for a Fusion Summon; add them to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18511384.lua
  - proche (37 %) : The Warrior Returning Alive → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:144`
  - proche (33 %) : De-Fusion → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:444`
  - proche (33 %) : Mask of Darkness → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:96`

- **Miracle Fusion** `45906428L`
  > Fusion Summon 1 "Elemental HERO" Fusion Monster from your Extra Deck, by banishing Fusion Materials listed on it from your field or your GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45906428.lua
  - proche (50 %) : Polymerization → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:186`
  - proche (48 %) : Fusion Gate → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:648`
  - proche (38 %) : Metamorphosis → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1266`

- **Dragon's Mirror** `71490127L`
  > Fusion Summon 1 Dragon Fusion Monster from your Extra Deck, by banishing Fusion Materials listed on it from your field or GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71490127.lua
  - proche (53 %) : Polymerization → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:186`
  - proche (50 %) : Fusion Gate → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:648`
  - proche (40 %) : Metamorphosis → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1266`

- **System Down** `18895832L`
  > Pay 1000 LP; banish all Machine-Type monsters your opponent controls and in their Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18895832.lua
  - proche (38 %) : 4-Starred Ladybug of Doom → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:95`
  - proche (36 %) : Raigeki → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:54`
  - proche (35 %) : Lightning Vortex → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:46`

- **Des Croaking** `44883830L`
  > Activate only while you control 3 face-up "Des Frogs". Destroy all cards your opponent controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44883830.lua
  - proche (39 %) : Lightning Vortex → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:46`
  - proche (35 %) : Dark Magic Attack → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:88`
  - proche (35 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:152`

- **Pot of Generosity** `70278545L`
  > Return 2 cards from your hand to your Deck. Then shuffle your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70278545.lua
  - proche (42 %) : Terraforming → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1257`
  - proche (40 %) : Avatar of The Pot → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:34`
  - proche (40 %) : Spellbook Organization → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1452`

- **Shien's Spy** `7672244L`
  > Select 1 face-up monster you control to activate this card. Give control of the selected monster to your opponent until the End Phase of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7672244.lua
  - proche (46 %) : Energy Drain → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:163`
  - proche (44 %) : Amazoness Spellcaster → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1383`
  - proche (44 %) : Amazoness Blowpiper → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:642`

## Magies QUICK_PLAY (2)

- **Transcendent Wings** `25573054L`
  > Send 1 face-up or face-down "Winged Kuriboh" you control and 2 cards from your hand to the GY; Special Summon 1 "Winged Kuriboh LV10" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25573054.lua
  - proche (44 %) : Black Dragon's Chick → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:70`
  - proche (43 %) : Level Up! → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:237`
  - proche (42 %) : Armed Dragon LV3 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:208`

- **Bubble Shuffle** `61968753L`
  > Target 1 face-up Attack Position "Elemental HERO Bubbleman" you control and 1 face-up Attack Position monster your opponent controls; change both those targets to Defense Position, then Tribute that "Elemental HERO Bubbleman", then Special Summon 1 "Elemental HERO" monster from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c61968753.lua
  - proche (44 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:76`
  - proche (35 %) : Order to Charge → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:130`
  - proche (35 %) : Enemy Controller → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:99`

## Monstres à effet (28)

- **Winged Kuriboh LV10** `98585345L` — Niv. 10, LIGHT FAIRY, 300/200
  > Cannot be Normal Summoned/Set. Must be Special Summoned with "Transcendent Wings". During your opponent's Battle Phase (Quick Effect): You can Tribute this face-up card; destroy as many Attack Position monsters your opponent controls as possible, and if you do, inflict damage to your opponent equal to the combined original ATK of those destroyed monster(s).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98585345.lua
  - proche (38 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:351`
  - proche (35 %) : Blast Held by a Tribute → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:135`
  - proche (35 %) : Jigen Bakudan → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:349`

- **Patroid** `71930383L` — Niv. 4, EARTH MACHINE, 1200/1200
  > Once per turn, during your Main Phase, you can look at 1 face-down card your opponent controls, then return it to its original position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71930383.lua
  - proche (45 %) : Senri Eye → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1252`
  - proche (44 %) : Gear Golem the Moving Fortress → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:86`
  - proche (44 %) : Wandering Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:393`

- **Gyroid** `18325492L` — Niv. 3, WIND MACHINE, 1000/1000
  > Once per turn, this card cannot be destroyed by battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18325492.lua
  - proche (38 %) : Homunculus the Alchemic Being → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsC.java:90`
  - proche (35 %) : Little-Winguard → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:699`
  - proche (31 %) : Moai Interceptor Cannons → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:166`

- **Steamroid** `44729197L` — Niv. 4, EARTH MACHINE, 1800/1800
  > If this card attacks an opponent's monster, this card gains 500 ATK during the Damage Step only. If this card is attacked by an opponent's monster, this card loses 500 ATK during the Damage Step only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44729197.lua
  - proche (75 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:292`
  - proche (65 %) : Penumbral Soldier Lady → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:75`
  - proche (43 %) : Ballista of Rampart Smashing → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsC.java:105`

- **Drillroid** `71218746L` — Niv. 4, EARTH MACHINE, 1600/1600
  > Before damage calculation, if this card attacks a Defense Position monster: Destroy that monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71218746.lua
  - proche (60 %) : Ninja Grandmaster Sasuke → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:204`
  - proche (56 %) : Sasuke Samurai → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:619`
  - proche (53 %) : Kangaroo Champ → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:165`

- **UFOroid** `7602840L` — Niv. 6, LIGHT MACHINE, 1200/1200
  > When this card is destroyed by battle and sent to the Graveyard, you can Special Summon 1 Machine-Type monster with 1500 or less ATK from your Deck in face-up Attack Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7602840.lua
  - proche (89 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:685`
  - proche (89 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:827`
  - proche (89 %) : Mother Grizzly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:829`

- **Jetroid** `43697559L` — Niv. 4, WIND MACHINE, 1200/1800
  > At the time this card is selected as an attack target by an opponent's monster, you can activate Trap Card(s) from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43697559.lua
  - proche (38 %) : The Creator Incarnate → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:99`
  - proche (38 %) : Gray Wing → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:851`
  - proche (38 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:373`

- **Wroughtweiler** `6480253L` — Niv. 3, EARTH MACHINE, 800/1200
  > When this card is destroyed by battle and sent to the Graveyard: Target 1 "Elemental HERO" card and 1 "Polymerization" in your Graveyard; add both those targets to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6480253.lua
  - proche (48 %) : Mine Golem → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:100`
  - proche (46 %) : Mecha-Dog Marron → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:131`
  - proche (46 %) : Birdface → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:573`

- **Dark Catapulter** `33875961L` — Niv. 4, EARTH MACHINE, 1000/1500
  > During your Standby Phase, if this card is in Defense Position, put 1 counter on this card. You can remove from play a number of card(s) in your Graveyard equal to the number of counters on this card to destroy that many Spell or Trap Card(s) on the field. Then remove all counter(s) from this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c33875961.lua
  - proche (39 %) : Breaker the Magical Warrior → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:296`
  - proche (39 %) : Blast Magician → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:77`
  - proche (38 %) : Pitch-Black Power Stone → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:291`

- **Elemental HERO Bubbleman** `79979666L` — Niv. 4, WATER WARRIOR, 800/1200
  > If this is the only card in your hand, you can Special Summon it (from your hand). When this card is Summoned: You can draw 2 cards. You must control no other cards and have no cards in your hand to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c79979666.lua
  - proche (50 %) : Call of the Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1075`
  - proche (48 %) : Jar Robber → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1438`
  - proche (46 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:373`

- **Cyber Dragon** `70095154L` — Niv. 5, LIGHT MACHINE, 2100/1600
  > If only your opponent controls a monster, you can Special Summon this card (from your hand).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70095154.lua
  - proche (61 %) : The Fiend Megacyber → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:433`
  - proche (58 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:373`
  - proche (56 %) : Pinch Hopper → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:99`

- **Cybernetic Magician** `59023523L` — Niv. 6, LIGHT SPELLCASTER, 2400/1000
  > You can discard 1 card to target 1 face-up monster on the field; that target's ATK becomes 2000 until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c59023523.lua
  - proche (55 %) : Micro Ray → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:102`
  - proche (53 %) : Interdimensional Matter Transporter → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:472`
  - proche (47 %) : Dark Core → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1360`

- **Cybernetic Cyclopean** `96428622L` — Niv. 4, EARTH BEAST_WARRIOR, 1400/200
  > While you have no cards in your hand, this card gains 1000 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c96428622.lua
  - proche (60 %) : Theban Nightmare → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:51`
  - proche (47 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:289`
  - proche (47 %) : Enraged Muka Muka → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:56`

- **Mechanical Hound** `22512237L` — Niv. 7, EARTH MACHINE, 2800/1500
  > While you have no cards in your hand, your opponent cannot activate Spell Cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c22512237.lua
  - proche (50 %) : Invader of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:81`
  - proche (44 %) : Theban Nightmare → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:51`
  - proche (33 %) : Sonic Jammer → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:61`

- **Cyber Archfiend** `59907935L` — Niv. 4, DARK FIEND, 1000/2000
  > At the beginning of your Draw Phase, if you have no cards in your hand, draw 1 more card in addition to your normal draw. During your End Phase, if you have 1 or more card(s) in your hand, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c59907935.lua
  - proche (48 %) : The Agent of Wisdom - Mercury → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsJ.java:81`
  - proche (43 %) : Bottomless Shifting Sand → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:752`
  - proche (42 %) : Yamata Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:985`

- **Goblin Elite Attack Force** `85306040L` — Niv. 4, EARTH FIEND, 2200/1500
  > If this card attacks, it is changed to Defense Position at the end of the Battle Phase, and its battle position cannot be changed until the end of your next turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c85306040.lua
  - proche (100 %) : Goblin Attack Force → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:163`
  - proche (79 %) : Giant Orc → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:583`
  - proche (40 %) : Dark Zebra → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:332`

- **B.E.S. Crystal Core** `22790789L` — Niv. 5, WATER MACHINE, 2100/1000
  > When this card is Normal Summoned, put 3 counters on it. This card cannot be destroyed by battle. If this card attacks or is attacked, remove 1 counter from this card at the end of the Damage Step. If you cannot, destroy it. Once per turn, during your Main Phase, you can change 1 face-up Attack Position monster your opponent controls to face-up Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c22790789.lua
  - proche (49 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:993`
  - proche (48 %) : Mystic Swordsman LV4 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:196`
  - proche (45 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:646`

- **Giant Kozaky** `58185394L` — Niv. 4, DARK FIEND, 2500/2400
  > If there is no face-up "Kozaky" on the field, destroy this card. If this face-up card is destroyed, inflict damage equal to the original ATK of this card to its current controller.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c58185394.lua
  - proche (32 %) : Thunder Nyan Nyan → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:895`
  - proche (29 %) : Inferno Fire Blast → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:132`
  - proche (29 %) : Throwstone Unit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:754`

- **Indomitable Fighter Lei Lei** `84173492L` — Niv. 4, EARTH BEAST_WARRIOR, 2300/0
  > If this card attacks, it is changed to Defense Position at the end of the Battle Phase. This card's battle position cannot be changed until the end of your next turn, except with a card effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84173492.lua
  - proche (71 %) : Giant Orc → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:583`
  - proche (71 %) : Goblin Attack Force → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:163`
  - proche (37 %) : Dark Zebra → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:332`

- **Protective Soul Ailin** `11678191L` — Niv. 1, LIGHT FAIRY, 0/0
  > Once per turn, you can equip this card to an "Indomitable Fighter Lei Lei" you control, OR unequip it to Special Summon this card in face-up Attack Position. When equipped to a monster by this card's effect, you can change that monster's battle position once per turn. (A monster can only be equipped with 1 Union Monster at a time. If the equipped monster would be destroyed by battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11678191.lua
  - proche (63 %) : Second Goblin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:160`
  - proche (56 %) : Metallizing Parasite - Lunatite → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:128`
  - proche (55 %) : Zombie Tiger → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:151`

- **Doitsu** `57062206L` — Niv. 4, EARTH FAIRY, 100/200
  > Once per turn, you can equip this card to a "Soitsu" you control, OR unequip it to Special Summon this card in face-up Attack Position. When equipped to a monster by this card's effect, that monster gains 2500 ATK. (A monster can only be equipped with 1 Union Monster at a time. If the equipped monster would be destroyed by battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c57062206.lua
  - proche (63 %) : Heavy Mech Support Platform → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:113`
  - proche (63 %) : Zombie Tiger → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:151`
  - proche (62 %) : Y-Dragon Head → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:96`

- **Des Frog** `84451804L` — Niv. 5, WATER AQUA, 1900/0
  > When this card is Tribute Summoned, you can Special Summon "Des Frog"(s) from your hand or Deck up to the number of "T.A.D.P.O.L.E."(s) in your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84451804.lua
  - proche (57 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`
  - proche (55 %) : The Creator Incarnate → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:99`
  - proche (54 %) : Hyena → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:141`

- **T.A.D.P.O.L.E.** `10456559L` — Niv. 1, WATER AQUA, 0/0
  > When this card you control is destroyed by battle and sent to your Graveyard, you can add any "T.A.D.P.O.L.E."(s) from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10456559.lua
  - proche (67 %) : Birdface → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:573`
  - proche (64 %) : Hyena → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:141`
  - proche (55 %) : Roc from the Valley of Haze → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsD.java:76`

- **Poison Draw Frog** `56840658L` — Niv. 2, WATER AQUA, 100/100
  > When this face-up card on the field is sent to the Graveyard (unless it was attacked while face-down and destroyed by battle), you can draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56840658.lua
  - proche (46 %) : Butterfly Dagger - Elma → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:89`
  - proche (43 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`
  - proche (42 %) : Mine Golem → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:100`

- **Tyranno Infinity** `83235263L` — Niv. 4, EARTH DINOSAUR, -1/0
  > The original ATK of this card is the number of your banished Dinosaur-Type monsters x 1000.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c83235263.lua
  - proche (67 %) : Lost Guardian → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsD.java:47`
  - proche (47 %) : Chaos Necromancer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:75`
  - proche (39 %) : Gren Maju Da Eiza → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:80`

- **Batteryman C** `19733961L` — Niv. 2, LIGHT THUNDER, 0/0
  > If all "Batteryman C"(s) you control are in Attack Position, all Machine-Type monsters you control gain 500 ATK for each "Batteryman C" you control. If all "Batteryman C"(s) you control are in Defense Position, all Machine-Type monsters you control gain 500 DEF for each "Batteryman C" you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c19733961.lua
  - proche (65 %) : Batteryman AA → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsG.java:43`
  - proche (50 %) : The A. Forces → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:70`
  - proche (32 %) : United We Stand → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:97`

- **Ebon Magician Curran** `46128076L` — Niv. 2, DARK SPELLCASTER, 1200/0
  > During your Standby Phase, inflict 300 damage to your opponent for each monster they control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46128076.lua
  - proche (53 %) : Secret Barrel → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1048`
  - proche (50 %) : Bowganian → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:50`
  - proche (47 %) : Thunder Crash → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:179`

- **D.D.M. - Different Dimension Master** `82112775L` — Niv. 5, LIGHT SPELLCASTER, 1700/1500
  > Once per turn, you can discard 1 Spell Card to Special Summon 1 of your removed from play monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82112775.lua
  - proche (48 %) : Frontline Base → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:215`
  - proche (43 %) : Chiron the Mage → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:120`
  - proche (42 %) : Call of the Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1075`

## Pièges CONTINUOUS (1)

- **Prepare to Strike Back** `4483989L`
  > Each time your opponent declares a face-up Defense Position monster as an attack target, toss a coin and call it. If you call it right, change the targeted monster to Attack Position. If you call it wrong, the controller of this card takes damage equal to the amount that the ATK of the attacking monster is higher than the DEF of the attack target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4483989.lua
  - proche (33 %) : Thousand Needles → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:108`
  - proche (33 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:106`
  - proche (33 %) : Reflect Bounder → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:62`

## Pièges NORMAL (11)

- **Fire Darts** `43061293L`
  > Activate only while you have no cards in your hand. Roll a six-sided die 3 times, and inflict damage to your opponent equal to the sum of the die rolls × 100.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43061293.lua
  - proche (31 %) : Level Conversion Lab → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsE.java:69`
  - proche (30 %) : Spatial Collapse → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:82`
  - proche (29 %) : Backfire → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:37`

- **Spiritual Earth Art - Kurogane** `70156997L`
  > Tribute 1 EARTH monster. Special Summon 1 Level 4 or lower EARTH monster from your Graveyard, except the Tributed monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70156997.lua
  - proche (53 %) : Metamorphosis → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1266`
  - proche (50 %) : Spirit Caller → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:75`
  - proche (48 %) : Insect Imitation → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:132`

- **Spiritual Water Art - Aoi** `6540606L`
  > Tribute 1 WATER monster; look at your opponent's hand, then send 1 card from their hand to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6540606.lua
  - proche (42 %) : Light of Judgment → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsM.java:58`
  - proche (42 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:92`
  - proche (41 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:334`

- **Spiritual Fire Art - Kurenai** `42945701L`
  > Tribute 1 FIRE monster; inflict damage to your opponent equal to that monster's original ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c42945701.lua
  - proche (47 %) : Cannon Soldier → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:188`
  - proche (45 %) : Catapult Turtle → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:184`
  - proche (39 %) : Gravekeeper's Cannonholder → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:231`

- **Spiritual Wind Art - Miyabi** `79333300L`
  > Tribute 1 WIND monster, then target 1 card your opponent controls; place that card on the bottom of the Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c79333300.lua
  - proche (65 %) : Phoenix Wing Wind Blast → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:65`
  - proche (50 %) : Back to Square One → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsB.java:59`
  - proche (44 %) : A Feather of the Phoenix → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:60`

- **A Rival Appears!** `5728014L`
  > Select 1 face-up monster your opponent controls. Special Summon 1 monster from your hand that has the same Level as the selected monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c5728014.lua
  - proche (41 %) : Smashing Ground → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:216`
  - proche (41 %) : Fissure → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:57`
  - proche (41 %) : Beast Soul Swap → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:138`

- **Magical Explosion** `32723153L`
  > Activate only while you have no cards in your hand. Inflict 200 damage to your opponent for each Spell Card in your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32723153.lua
  - proche (50 %) : Cemetary Bomb → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:127`
  - proche (47 %) : Des Koala → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:610`
  - proche (43 %) : Secret Barrel → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1048`

- **Rising Energy** `78211862L`
  > Discard 1 card, then target 1 face-up monster on the field; that target gains 1500 ATK until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78211862.lua
  - proche (63 %) : Dark Core → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1360`
  - proche (59 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:687`
  - proche (50 %) : Interdimensional Matter Transporter → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:472`

- **D.D. Trap Hole** `5606466L`
  > When your opponent Sets exactly 1 monster (and no other cards): Target that Set monster and 1 monster you control; destroy those targets, and if you do, banish them.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c5606466.lua
  - proche (45 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:152`
  - proche (44 %) : Shift → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:708`
  - proche (42 %) : Bottomless Trap Hole → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:501`

- **Conscription** `31000575L`
  > Excavate the top card of your opponent's Deck, and if it is a monster that can be Normal Summoned/Set, Special Summon it to your field. Otherwise, add that card to your opponent's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31000575.lua
  - proche (43 %) : Monster Gate → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsK.java:35`
  - proche (39 %) : A Hero Emerges → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:200`
  - proche (38 %) : Dark Designator → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1190`

- **Dimension Wall** `67095270L`
  > Activate only when an opponent's monster declares an attack. Instead of you, your opponent takes the Battle Damage you would have taken from this battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67095270.lua
  - proche (50 %) : Amazoness Swords Woman → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:768`
  - proche (44 %) : Barrel Behind the Door → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:849`
  - proche (39 %) : Stone Statue of the Aztecs → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:106`
