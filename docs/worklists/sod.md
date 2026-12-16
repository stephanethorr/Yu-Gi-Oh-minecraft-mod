# Scripts à écrire : SOD

53 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (2)

- **Ectoplasmer** `97342942L`
  > Once per turn, during each player's End Phase: The turn player must Tribute 1 face-up monster, and if they do, inflict damage to their opponent equal to half the original ATK of the Tributed monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c97342942.lua
  - proche (45 %) : Catapult Turtle → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:184`
  - proche (34 %) : Labyrinth of Nightmare → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:78`
  - proche (33 %) : Ring of Destruction → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:872`

- **Two-Man Cell Battle** `25578802L`
  > During each player's End Phase, the turn player can Special Summon 1 Level 4 Normal Monster from their hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25578802.lua
  - proche (38 %) : Tribute Doll → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1368`
  - proche (38 %) : Manticore of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:131`
  - proche (38 %) : Frontline Base → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:215`

## Magies EQUIP (2)

- **Fusion Weapon** `27967615L`
  > Equip only to a Level 6 or lower Fusion Monster. The equipped monster gains 1500 ATK and DEF.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c27967615.lua
  - proche (50 %) : Legendary Sword → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:104`
  - proche (50 %) : Power of Kaishin → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:107`
  - proche (50 %) : Laser Cannon Armor → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:103`

- **Ritual Weapon** `54351224L`
  > Equip only to a Level 6 or lower Ritual Monster. It gains 1500 ATK and DEF.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c54351224.lua
  - proche (58 %) : Legendary Sword → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:104`
  - proche (58 %) : Power of Kaishin → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:107`
  - proche (58 %) : Laser Cannon Armor → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:103`

## Magies NORMAL (7)

- **Dark Factory of Mass Production** `90928333L`
  > Target 2 Normal Monsters in your GY; add them to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90928333.lua
  - proche (45 %) : Mask of Darkness → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:96`
  - proche (45 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:91`
  - proche (40 %) : Salvage → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:236`

- **Hammer Shot** `26412047L`
  > Destroy 1 face-up Attack Position monster with the highest ATK. (If it is a tie, you get to choose.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c26412047.lua
  - proche (33 %) : Book of Taiyou → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1168`
  - proche (31 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:825`
  - proche (30 %) : United We Stand → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:97`

- **Abyssal Designator** `89801755L`
  > Pay 1000 Life Points. Declare a Type and an Attribute. Your opponent must send 1 monster with both the declared Type and Attribute from their hand or Deck to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89801755.lua
  - proche (44 %) : Gravekeeper's Servant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:474`
  - proche (38 %) : Archfiend's Oath → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:303`
  - proche (34 %) : Tribe-Infecting Virus → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:661`

- **Level Up!** `25290459L`
  > Send 1 face-up "LV" monster you control to the GY; Special Summon 1 monster from your hand or Deck that is listed in the sent monster's text, ignoring its Summoning conditions.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25290459.lua
  - proche (37 %) : Pinch Hopper → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:96`
  - proche (32 %) : Monster Gate → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsK.java:35`
  - proche (31 %) : A Deal with Dark Ruler → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:63`

- **Inferno Fire Blast** `52684508L`
  > Target 1 "Red-Eyes B. Dragon" in your Monster Zone; inflict damage to your opponent equal to its original ATK. "Red-Eyes B. Dragon" cannot attack the turn you activate this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52684508.lua
  - proche (41 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:106`
  - proche (40 %) : Burst Stream of Destruction → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:94`
  - proche (36 %) : Ring of Destruction → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:872`

- **The Graveyard in the Fourth Dimension** `88089103L`
  > Add 2 "LV" monsters from your Graveyard to your Deck and shuffle it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88089103.lua
  - proche (90 %) : Ray of Hope → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:437`
  - proche (50 %) : Emblem of Dragon Destroyer → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1414`
  - proche (46 %) : Outstanding Dog Marron → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:76`

- **Big Wave Small Wave** `51562916L`
  > Destroy all face-up WATER monsters you control, then you can Special Summon WATER monsters from your hand, up to the number of monsters destroyed by this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51562916.lua
  - proche (41 %) : Guardian Grarl → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:668`
  - proche (39 %) : Jowgen the Spiritualist → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:409`
  - proche (38 %) : Mustering of the Dark Scorpions → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:281`

## Magies QUICK_PLAY (1)

- **Mind Wipe** `52817046L`
  > Activate only if your opponent has 3 or less cards in their hand. Your opponent adds their hand to the Deck and shuffles it, then draws the same number of cards they added to the Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52817046.lua
  - proche (52 %) : Disturbance Strategy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:990`
  - proche (37 %) : Reload → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:275`
  - proche (36 %) : Chain Disappearance → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:137`

## Monstres FLIP (4)

- **Dark Mimic LV1** `74713516L` — Niv. 1, DARK FIEND, 100/1000
  > FLIP: Draw 1 card. Once per turn, during your Standby Phase: You can send this card to the GY; Special Summon 1 "Dark Mimic LV3" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74713516.lua
  - proche (44 %) : Coach Goblin → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:146`
  - proche (43 %) : Manticore of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:131`
  - proche (42 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`

- **Rafflesia Seduction** `31440542L` — Niv. 2, EARTH PLANT, 300/900
  > FLIP: Take control of 1 face-up monster on your opponent's side of the field until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31440542.lua
  - proche (72 %) : Dragon Manipulator → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:643`
  - proche (52 %) : Jowls of Dark Demise → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:473`
  - proche (50 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:687`

- **Nobleman-Eater Bug** `65878864L` — Niv. 5, EARTH INSECT, 900/1200
  > FLIP: Destroy 2 monsters on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c65878864.lua
  - proche (63 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:123`
  - proche (57 %) : Dark Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:51`
  - proche (42 %) : Needle Ceiling → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:891`

- **Hade-Hane** `28357177L` — Niv. 5, EARTH BEAST, 900/1000
  > FLIP: You can return up to 3 monsters on the field to the owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28357177.lua
  - proche (50 %) : Hane-Hane → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:125`
  - proche (41 %) : Spring of Rebirth → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:81`
  - proche (38 %) : Compulsory Evacuation Device → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:194`

## Monstres à effet (25)

- **Ultimate Insect LV1** `49441499L` — Niv. 1, WIND INSECT, 0/0
  > While this card is on the field, it is unaffected by the effects of Spell Cards. During your Standby Phase, by sending this face-up card to the Graveyard, Special Summon 1 "Ultimate Insect LV3" from your hand or Deck. (You cannot activate this effect the turn this card is Normal Summoned, Special Summoned, or flipped face-up.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49441499.lua
  - proche (40 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`
  - proche (39 %) : Coach Goblin → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:146`
  - proche (38 %) : Mazera DeVille → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsJ.java:51`

- **Horus the Black Flame Dragon LV4** `75830094L` — Niv. 4, FIRE DRAGON, 1600/1000
  > Control of this face-up card cannot switch. During the End Phase, if this card destroyed a monster by battle this turn: You can send this face-up card to the Graveyard; Special Summon 1 "Horus the Black Flame Dragon LV6" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75830094.lua
  - proche (47 %) : Manticore of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:131`
  - proche (43 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:460`
  - proche (41 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:685`

- **Horus the Black Flame Dragon LV6** `11224103L` — Niv. 6, FIRE DRAGON, 2300/1600
  > This card is unaffected by Spell effects. During the End Phase, if this card destroyed a monster by battle this turn: You can send this face-up card to the Graveyard; Special Summon 1 "Horus the Black Flame Dragon LV8" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11224103.lua
  - proche (47 %) : Manticore of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:131`
  - proche (43 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:460`
  - proche (41 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:685`

- **Horus the Black Flame Dragon LV8** `48229808L` — Niv. 8, FIRE DRAGON, 3000/1800
  > Cannot be Normal Summoned/Set. Must be Special Summoned by "Horus the Black Flame Dragon LV6", and cannot be Special Summoned by other ways. During either player's turn, when a Spell Card is activated: You can negate the activation, and if you do, destroy it. You must control this face-up card to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48229808.lua
  - proche (35 %) : Maryokutai → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:274`
  - proche (33 %) : King Tiger Wanghu → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:546`
  - proche (33 %) : World Suppression → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:540`

- **Dark Mimic LV3** `1102515L` — Niv. 3, DARK FIEND, 1000/1000
  > If this card is destroyed by battle and sent to the GY: Draw 1 card, but if this card was Special Summoned by the effect of "Dark Mimic LV1", draw 2 cards instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1102515.lua
  - proche (36 %) : Troop Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:863`
  - proche (33 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`
  - proche (33 %) : Helpoemer → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:207`

- **Mystic Swordsman LV2** `47507260L` — Niv. 2, EARTH WARRIOR, 900/0
  > At the start of the Damage Step, if this card attacked a face-down Defense Position monster: Destroy that monster. During the End Phase, if this card destroyed a monster by battle this turn: You can send this face-up card to the Graveyard; Special Summon 1 "Mystic Swordsman LV4" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47507260.lua
  - proche (48 %) : Paladin of White Dragon → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:71`
  - proche (44 %) : Apprentice Magician → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:447`
  - proche (43 %) : Manticore of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:131`

- **Mystic Swordsman LV4** `74591968L` — Niv. 4, EARTH WARRIOR, 1900/1600
  > Cannot be Normal Summoned (but can be Normal Set). At the start of the Damage Step, if this card attacked a face-down Defense Position monster: Destroy that monster. During the End Phase, if this card destroyed a monster by battle this turn: You can send this face-up card to the Graveyard; Special Summon 1 "Mystic Swordsman LV6" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74591968.lua
  - proche (49 %) : Paladin of White Dragon → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:71`
  - proche (45 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:994`
  - proche (43 %) : Apprentice Magician → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:447`

- **Armed Dragon LV3** `980973L` — Niv. 3, WIND DRAGON, 1200/900
  > During your Standby Phase: You can send this card to the GY; Special Summon 1 "Armed Dragon LV5" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c980973.lua
  - proche (45 %) : Thunder Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:222`
  - proche (45 %) : Manticore of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:131`
  - proche (42 %) : Non Aggression Area → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1020`

- **Armed Dragon LV5** `46384672L` — Niv. 5, WIND DRAGON, 2400/1700
  > You can send 1 monster from your hand to the GY, then target 1 monster your opponent controls with ATK less than or equal to the sent monster's ATK; destroy that target. During the End Phase, if this card destroyed a monster by battle this turn: You can send this card to the GY; Special Summon 1 "Armed Dragon LV7" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46384672.lua
  - proche (43 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:827`
  - proche (43 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:825`
  - proche (43 %) : Pyramid Turtle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:700`

- **Armed Dragon LV7** `73879377L` — Niv. 7, WIND DRAGON, 2800/1000
  > Cannot be Normal Summoned/Set. Must be Special Summoned by "Armed Dragon LV5". You can send 1 monster from your hand to the GY; destroy all monsters your opponent controls with ATK less than or equal to that sent monster's ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73879377.lua
  - proche (36 %) : Gigantes → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:93`
  - proche (33 %) : Blue-Eyes Toon Dragon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:543`
  - proche (33 %) : Berserk Dragon → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:77`

- **Horus' Servant** `9264485L` — Niv. 1, FIRE BEAST_WARRIOR, 100/100
  > Your opponent cannot target face-up "Horus the Black Flame Dragon" monsters with Spells, Traps, or card effects.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9264485.lua
  - proche (28 %) : Raregold Armor → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1292`
  - proche (26 %) : Drillago → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:47`
  - proche (25 %) : Burst Stream of Destruction → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:94`

- **Black Dragon's Chick** `36262024L` — Niv. 1, DARK DRAGON, 800/500
  > You can send this face-up card you control to the Graveyard; Special Summon 1 "Red-Eyes B. Dragon" from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36262024.lua
  - proche (50 %) : Pinch Hopper → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:96`
  - proche (48 %) : Guardian Grarl → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:668`
  - proche (46 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:100`

- **Malice Doll of Demise** `72657739L` — Niv. 4, DARK FIEND, 1600/1700
  > During your next Standby Phase after this card was sent from the field to the Graveyard by the effect of a Continuous Spell Card: Special Summon this card from the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c72657739.lua
  - proche (41 %) : Vampire Lord → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:172`
  - proche (41 %) : Manticore of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:131`
  - proche (39 %) : Fear from the Dark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:764`

- **Ninja Grandmaster Sasuke** `4041838L` — Niv. 4, LIGHT WARRIOR, 1800/1000
  > At the start of the Damage Step, if this card attacks a face-up Defense Position monster: Destroy that monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4041838.lua
  - proche (93 %) : Sasuke Samurai → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:619`
  - proche (50 %) : Legendary Jujitsu Master → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:112`
  - proche (48 %) : Des Kangaroo → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:74`

- **Ultimate Baseball Kid** `67934141L` — Niv. 3, FIRE WARRIOR, 500/1000
  > This card gains 1000 ATK for each face-up FIRE monster on the field, except this card. You can send 1 other face-up FIRE monster you control to the Graveyard; inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67934141.lua
  - proche (48 %) : Amazoness Tiger → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:631`
  - proche (48 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:661`
  - proche (45 %) : Fuhma Shuriken → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:110`

- **Mobius the Frost Monarch** `4929256L` — Niv. 6, WATER AQUA, 2400/1000
  > When this card is Tribute Summoned: You can target up to 2 Spell/Trap Cards on the field; destroy those targets.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4929256.lua
  - proche (53 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:788`
  - proche (47 %) : Zaborg the Thunder Monarch → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:86`
  - proche (42 %) : Tutan Mask → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:832`

- **Element Dragon** `30314994L` — Niv. 4, LIGHT DRAGON, 1500/1200
  > This monster gets the following effect(s) while there is a monster(s) with the following Attribute(s) on the field: ● FIRE: This card gains 500 ATK. ● WIND: If this card destroyed your opponent's monster by battle, it can attack once again in a row.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c30314994.lua
  - proche (35 %) : Wicked-Breaking Flamberge - Baou → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:119`
  - proche (34 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:685`
  - proche (34 %) : Flying Kamakiri #1 → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:829`

- **Element Soldier** `66712593L` — Niv. 4, DARK FIEND, 1500/1200
  > This monster gets the following effect(s) while there is a monster(s) with the following Attribute(s) on the field: ● WATER: Control of this card cannot switch. ● EARTH: Negate the effect of an Effect Monster that this card destroyed by battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c66712593.lua
  - proche (37 %) : Twin-Headed Wolf → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:727`
  - proche (35 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:427`
  - proche (35 %) : The Unhappy Girl → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsL.java:49`

- **Howling Insect** `93107608L` — Niv. 3, EARTH INSECT, 1200/1300
  > When this card is destroyed by battle and sent to the Graveyard: You can Special Summon 1 Insect-Type monster with 1500 or less ATK from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93107608.lua
  - proche (81 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:827`
  - proche (78 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:685`
  - proche (78 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:826`

- **Masked Dragon** `39191307L` — Niv. 3, FIRE DRAGON, 1400/1100
  > When this card is destroyed by battle and sent to the Graveyard: You can Special Summon 1 Dragon-Type monster with 1500 or less ATK from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39191307.lua
  - proche (81 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:827`
  - proche (78 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:685`
  - proche (78 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:826`

- **Mind on Air** `66690411L` — Niv. 6, DARK SPELLCASTER, 1000/1600
  > Your opponent must play with their hand revealed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c66690411.lua
  - proche (29 %) : Respect Play → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:616`
  - proche (27 %) : The Eye of Truth → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:623`
  - proche (27 %) : Des Koala → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:609`

- **Unshaven Angler** `92084010L` — Niv. 4, WATER FISH, 1500/1600
  > When Tribute Summoning a WATER monster, you can treat this 1 monster as 2 Tributes.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c92084010.lua
  - proche (38 %) : Precious Cards from Beyond → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:77`
  - proche (35 %) : Double Coston → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsL.java:43`
  - proche (35 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:788`

- **The Trojan Horse** `38479725L` — Niv. 4, EARTH BEAST, 1600/1200
  > When Tribute Summoning an EARTH monster, you can treat this 1 monster as 2 Tributes.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38479725.lua
  - proche (38 %) : Precious Cards from Beyond → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:77`
  - proche (35 %) : Double Coston → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsL.java:43`
  - proche (35 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:788`

- **Enraged Muka Muka** `91862578L` — Niv. 5, EARTH ROCK, 1200/600
  > This card gains 400 ATK and DEF for each card in your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c91862578.lua
  - proche (100 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:289`
  - proche (71 %) : Flash Assailant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:769`
  - proche (62 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:286`

- **Penumbral Soldier Lady** `64751286L` — Niv. 6, DARK WARRIOR, 2100/1400
  > If this card battles a LIGHT monster, this card gains 1000 ATK during the Damage Step only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64751286.lua
  - proche (73 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:292`
  - proche (43 %) : Cat's Ear Tribe → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:758`
  - proche (40 %) : Spirit Ryu → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:826`

## Pièges CONTINUOUS (4)

- **Spirit Barrier** `53239672L`
  > While you control a monster, you take no battle damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53239672.lua
  - proche (33 %) : Amazoness Fighter → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:762`
  - proche (31 %) : Robbin' Goblin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:127`
  - proche (29 %) : Dragon's Rage → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:383`

- **Ninjitsu Art of Decoy** `89628781L`
  > Target 1 face-up "Ninja" monster you control; it cannot be destroyed by battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89628781.lua
  - proche (38 %) : Interdimensional Matter Transporter → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:472`
  - proche (33 %) : Backfire → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:37`
  - proche (32 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:456`

- **Enervating Mist** `26022485L`
  > Your opponent's hand size limit becomes 5.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c26022485.lua
  - proche (43 %) : Hieroglyph Lithograph → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1253`
  - proche (27 %) : Sparks → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:44`
  - proche (27 %) : Final Flame → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:45`

- **Greed** `89405199L`
  > Each time a player draws cards because of a card effect, they take 500 damage during the End Phase for each card drawn by the card effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89405199.lua
  - proche (30 %) : Skull Invitation → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:243`
  - proche (28 %) : Burning Land → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:218`
  - proche (28 %) : Curse of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:57`

## Pièges NORMAL (8)

- **Taunt** `90740329L`
  > Activate only during your opponent's Main Phase 1; select 1 monster on your side of the field. While the selected card remains on the field, if your opponent attacks with a monster(s) this turn, they must select the selected monster as the attack target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90740329.lua
  - proche (54 %) : Staunch Defender → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:533`
  - proche (43 %) : Secret Pass to the Treasures → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1174`
  - proche (42 %) : The Secret of the Bandit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:291`

- **Absolute End** `27744077L`
  > Activate only during your opponent's turn. This turn, the attacks from your opponent's monsters become direct attacks.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c27744077.lua
  - proche (30 %) : Thunder of Ruler → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1021`
  - proche (29 %) : World Suppression → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:540`
  - proche (28 %) : Sand Gambler → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:76`

- **Heavy Slump** `52417194L`
  > If your opponent has 8 or more cards in their hand: They shuffle their entire hand into the Deck, then draw 2 cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52417194.lua
  - proche (50 %) : Disturbance Strategy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:990`
  - proche (33 %) : Avatar of The Pot → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:34`
  - proche (33 %) : Reload → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:275`

- **Mind Crush** `15800838L`
  > Declare 1 card name; if that card is in your opponent's hand, they must discard all copies of it, otherwise you discard 1 random card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c15800838.lua
  - proche (42 %) : Great Phantom Thief → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:699`
  - proche (38 %) : D.D. Designator → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:158`
  - proche (38 %) : Dark Designator → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1190`

- **Muko** `80863132L`
  > Activate only when an effect of drawing card(s) is activated. Both players see the cards drawn by the effect and discard them all to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80863132.lua
  - proche (31 %) : Mystic Probe → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:532`
  - proche (31 %) : Metal Detector → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:536`
  - proche (30 %) : Hiro's Shadow Scout → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:416`

- **Gorgon's Eye** `52648457L`
  > Until the end of this turn, all effects of Defense Position monsters are negated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52648457.lua
  - proche (42 %) : D. Tribe → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1027`
  - proche (35 %) : Desert Sunlight → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:59`
  - proche (35 %) : Shield & Sword → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:429`

- **Cemetary Bomb** `51394546L`
  > Inflict 100 damage to your opponent for each card in their Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51394546.lua
  - proche (75 %) : Des Koala → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:609`
  - proche (64 %) : Secret Barrel → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1047`
  - proche (50 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:43`

- **Hallowed Life Barrier** `88789641L`
  > Discard 1 card from your hand. This turn, any damage you take from your opponent's cards and effects becomes 0.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88789641.lua
  - proche (41 %) : Great Phantom Thief → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:699`
  - proche (38 %) : Graverobber → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:797`
  - proche (38 %) : Type Zero Magic Crusher → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:352`
