# Scripts à écrire : LOD

86 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (5)

- **The A. Forces** `403847L`
  > All Warrior-Type monsters you control gain 200 ATK for each Warrior or Spellcaster-Type monster you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c403847.lua
  - proche (39 %) : Lightning Blade → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:92`
  - proche (39 %) : United We Stand → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:96`
  - proche (33 %) : Sogen → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:114`

- **Spring of Rebirth** `94425169L`
  > Increase your Life Points by 500 points every time monsters return from the field to the owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94425169.lua
  - proche (50 %) : Hysteric Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:138`
  - proche (41 %) : Gift of The Mystical Elf → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:75`
  - proche (36 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:144`

- **Spiritual Energy Settle Machine** `99173029L`
  > As long as this card remains face-up on the field, all Spirit monsters remain face-up on the field and do not return to their owners' hands during the End Phase even if they are Normal Summoned or flipped face-up. Discard 1 card from your hand during each of your End Phases. If you do not, destroy this card. When this card is removed from the field, all face-up Spirit monsters return to the owners' hands.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99173029.lua
  - proche (31 %) : Mask of Dispel → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:481`
  - proche (30 %) : Major Riot → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:809`
  - proche (30 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:204`

- **Second Coin Toss** `36562627L`
  > When a coin toss is performed, you can choose to redo the coin toss. (If the toss involved multiple coin flips, redo all of them.) You can only use the effect of "Second Coin Toss" once per turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36562627.lua

- **Convulsion of Nature** `62966332L`
  > As long as this card remains face-up on the field, both players must turn their respective Decks upside down and proceed with the current Duel.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62966332.lua
  - proche (27 %) : Nobleman of Extermination → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:569`
  - proche (27 %) : Star Boy → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:57`
  - proche (27 %) : Milus Radiant → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:58`

## Magies EQUIP (3)

- **Heart of Clear Water** `64801562L`
  > If the equipped monster's ATK is 1300 or higher, this card is destroyed. The monster equipped with this card is not destroyed as a result of battle or by the effect of a card that targets the monster. (Damage calculation is applied normally.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64801562.lua
  - proche (33 %) : Sword Hunter → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:465`
  - proche (31 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:308`
  - proche (30 %) : Dark Energy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:97`

- **Fusion Sword Murasame Blade** `37684215L`
  > Equip only to a Warrior-Type monster. It gains 800 ATK. While equipped to a monster, this card cannot be destroyed by card effects.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37684215.lua
  - proche (44 %) : Mystical Moon → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:104`
  - proche (44 %) : Legendary Sword → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:102`
  - proche (42 %) : Lightning Blade → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:92`

- **Smoke Grenade of the Thief** `63789924L`
  > When this card is destroyed by a card effect while equipped to a monster: Look at your opponent's hand and discard 1 card from their hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63789924.lua
  - proche (37 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:204`
  - proche (36 %) : Confiscation → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:677`
  - proche (36 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`

## Magies FIELD (2)

- **Array of Revealing Light** `69296555L`
  > Declare 1 Type of monster. Any monster of the declared Type cannot declare an attack during the turn it is Normal Summoned, Flip Summoned or Special Summoned.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69296555.lua
  - proche (31 %) : The Regulation of Tribe → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:674`
  - proche (29 %) : Mask of the Accursed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:81`
  - proche (29 %) : Infinite Dismissal → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:706`

- **A Legendary Ocean** `295517L`
  > (This card's name is always treated as "Umi".) All WATER monsters on the field gain 200 ATK/DEF. Reduce the Level of all WATER monsters in both players' hands and on the field by 1.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c295517.lua
  - proche (39 %) : Sogen → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:114`
  - proche (38 %) : Wasteland → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:115`
  - proche (36 %) : Forest → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:112`

## Magies NORMAL (12)

- **The Puppet Magic of Dark Ruler** `40703393L`
  > Select 1 Fiend-Type monster from your Graveyard. Remove from play monsters on your side of the field whose total Levels exactly equal the Level of the selected Fiend-Type monster. Then Special Summon the selected monster from your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40703393.lua
  - proche (39 %) : Skull Lair → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:545`
  - proche (38 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:90`
  - proche (32 %) : Insect Imitation → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:131`

- **Double Snare** `3682106L`
  > Destroy 1 face-up card on the field that has an effect that negates Trap Cards' effects.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3682106.lua
  - proche (47 %) : Remove Trap → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:68`
  - proche (40 %) : Mystical Space Typhoon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:778`
  - proche (29 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:325`

- **Reinforcement of the Army** `32807846L`
  > Add 1 Level 4 or lower Warrior monster from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32807846.lua
  - proche (37 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:741`
  - proche (36 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:332`
  - proche (35 %) : Polymerization → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:184`

- **The Warrior Returning Alive** `95281259L`
  > Target 1 Warrior-Type monster in your Graveyard; add that target to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c95281259.lua
  - proche (50 %) : Mask of Darkness → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:93`
  - proche (50 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:88`
  - proche (36 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:332`

- **A Wingbeat of Giant Dragon** `28596933L`
  > Return 1 Level 5 or higher Dragon-Type monster you control to the hand, and if you do, destroy all Spell and Trap Cards on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28596933.lua
  - proche (50 %) : Giant Trunade → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:783`
  - proche (44 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:70`
  - proche (33 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`

- **Dragon's Gunfire** `55991637L`
  > If you control a Dragon monster: Activate 1 of these effects; ● Inflict 800 damage to your opponent. ● Target 1 monster with 800 or less DEF; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55991637.lua
  - proche (36 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:150`
  - proche (35 %) : Cannon Soldier → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:185`
  - proche (33 %) : Trap Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:142`

- **Stamping Destruction** `81385346L`
  > If you control a Dragon monster: Target 1 Spell/Trap on the field; destroy that target, and if you do, inflict 500 damage to its controller.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81385346.lua
  - proche (47 %) : Mystical Space Typhoon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:778`
  - proche (36 %) : Armed Ninja → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:127`
  - proche (35 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`

- **Fengsheng Mirror** `37406863L`
  > Look at your opponent's hand. Select and discard 1 Spirit monster to the Graveyard if Spirit monsters exist in his/her hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37406863.lua
  - proche (43 %) : The Forceful Sentry → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:701`
  - proche (39 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:332`
  - proche (38 %) : Confiscation → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:677`

- **Creature Swap** `31036355L`
  > Each player chooses 1 monster they control and switches control of those monsters with each other. Those monsters cannot change their battle positions for the rest of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31036355.lua
  - proche (26 %) : Dragon Capture Jar → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:161`
  - proche (26 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:425`

- **The Secret of the Bandit** `99351431L`
  > This card can only be activated during Main Phase 1. Select 1 face-up monster on the field. Each time the selected monster inflicts Battle Damage to your opponent's Life Points this turn, your opponent discards 1 random card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99351431.lua
  - proche (41 %) : Deal of Phantom → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:287`
  - proche (40 %) : Robbin' Goblin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:124`
  - proche (38 %) : Ameba → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:255`

- **After the Struggle** `25345186L`
  > This card can only be activated during Main Phase 1. All monsters on both sides of the field that have been involved in damage calculation are destroyed during the End Step of the turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25345186.lua
  - proche (31 %) : Infinite Dismissal → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:706`
  - proche (29 %) : World Suppression → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:531`
  - proche (29 %) : Burning Land → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:217`

- **Magic Reflector** `61844784L`
  > Target 1 face-up Spell Card you control; place 1 counter on it. If it would ever be destroyed, remove the counter instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c61844784.lua
  - proche (25 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:99`
  - proche (25 %) : Fake Trap → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:507`

## Magies QUICK_PLAY (2)

- **Emergency Provisions** `53046408L`
  > Send any number of other Spell/Trap Cards you control to the Graveyard; gain 1000 LP for each card sent to the Graveyard this way.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53046408.lua
  - proche (36 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:99`
  - proche (30 %) : Swamp Battleguard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:281`
  - proche (30 %) : Lava Battleguard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:281`

- **Super Rejuvenation** `27770341L`
  > During the End Phase of the turn this card was activated, draw a number of cards equal to the combined number of Dragon monsters you discarded or Tributed from your hand or field this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c27770341.lua
  - proche (30 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:204`
  - proche (30 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:242`
  - proche (28 %) : Monster Recovery → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:405`

## Monstres FLIP (3)

- **Mysterious Guard** `1347977L` — Niv. 3, EARTH SPELLCASTER, 800/1200
  > FLIP: Target 1 face-up monster on the field, and if you control a face-up Warrior-Type monster, you can target 1 additional face-up monster on the field; return the first target to the top of the Deck, then return the additional target (if any) to the hand if you still control a face-up Warrior-Type monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1347977.lua
  - proche (32 %) : Hane-Hane → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:123`
  - proche (28 %) : Nobleman of Crossout → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:561`
  - proche (28 %) : De-Fusion → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:443`

- **Dragon Manipulator** `63018132L` — Niv. 3, EARTH WARRIOR, 700/800
  > FLIP: Take control of 1 face-up Dragon-Type monster on your opponent's side of the field until the end of the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63018132.lua
  - proche (47 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:386`
  - proche (37 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:425`
  - proche (33 %) : The Little Swordsman of Aile → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:189`

- **Fiber Jar** `78706415L` — Niv. 3, EARTH PLANT, 500/500
  > FLIP: Each player shuffles all cards from their hand, field, and Graveyard into the Deck, then draws 5 cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78706415.lua
  - proche (39 %) : Nobleman of Crossout → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:561`
  - proche (34 %) : Morphing Jar #2 → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:477`
  - proche (33 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:786`

## Monstres à effet (38)

- **Yata-Garasu** `3078576L` — Niv. 2, WIND FIEND, 200/100
  > This card cannot be Special Summoned. This card returns to its owner's hand during the End Phase of the turn it is Normal Summoned or flipped face-up. When this card inflicts Battle Damage to your opponent, they skip their next Draw Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3078576.lua
  - proche (32 %) : Goblin Attack Force → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:162`
  - proche (31 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`
  - proche (29 %) : Soul of Purity and Light → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:325`

- **Dark Ruler Ha Des** `53982768L` — Niv. 6, DARK FIEND, 2450/1600
  > Cannot be Special Summoned from the GY. Negate the effects of monsters destroyed by battle with Fiend monsters you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53982768.lua

- **Lesser Fiend** `16475472L` — Niv. 5, DARK FIEND, 2100/1000
  > (This card is always treated as an "Archfiend" card.) Banish any monster destroyed by battle with this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16475472.lua

- **Possessed Dark Soul** `52860176L` — Niv. 3, DARK FIEND, 1200/800
  > You can Tribute this face-up card; take control of all face-up Level 3 or lower monsters your opponent currently controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52860176.lua
  - proche (38 %) : The Fiend Megacyber → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:425`
  - proche (37 %) : Amazoness Archer → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:135`
  - proche (37 %) : 4-Starred Ladybug of Doom → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:94`

- **Winged Minion** `89258225L` — Niv. 2, DARK FIEND, 700/700
  > Tribute this face-up card. Select 1 face-up Fiend-Type monster on the field. Increase the ATK and DEF of the monster by 700 points as long as it remains face-up on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89258225.lua
  - proche (60 %) : Dark Energy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:97`
  - proche (52 %) : Electro-Whip → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:99`
  - proche (52 %) : Star Boy → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:57`

- **Skull Knight #2** `15653824L` — Niv. 3, DARK FIEND, 1000/1200
  > If you Tribute Summon a Fiend-Type monster by Tributing this monster, Special Summon 1 "Skull Knight #2" from your Deck. Then shuffle your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c15653824.lua
  - proche (36 %) : Bubonic Vermin → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:65`
  - proche (36 %) : Insect Imitation → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:131`
  - proche (34 %) : Summoner of Illusions → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:425`

- **Ryu-Kishin Clown** `42647539L` — Niv. 2, DARK FIEND, 800/500
  > When this card is Summoned (including Flip Summon and Special Summon), select 1 face-up monster on the field and change its battle position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c42647539.lua
  - proche (47 %) : Bite Shoes → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:98`
  - proche (43 %) : Invitation to a Dark Sleep → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:323`
  - proche (39 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`

- **Twin-Headed Wolf** `88132637L` — Niv. 4, DARK FIEND, 1500/1000
  > While you control another Fiend monster, negate the effects of Flip monsters destroyed by battle with this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88132637.lua
  - proche (29 %) : Armored Glass → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:535`
  - proche (28 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:425`
  - proche (27 %) : The Unfriendly Amazon → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:125`

- **Freed the Matchless General** `49681811L` — Niv. 5, EARTH WARRIOR, 2300/1700
  > Negate any Spell effects that target this card, and if you do, destroy that Spell Card. During your Draw Phase, instead of conducting your normal draw: You can add 1 Level 4 or lower Warrior-Type monster from your Deck to your hand. This card must be face-up on the field to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49681811.lua
  - proche (33 %) : Monster Recovery → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:405`
  - proche (33 %) : Sangan → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:135`
  - proche (31 %) : Witch of the Black Forest → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:138`

- **Throwstone Unit** `76075810L` — Niv. 4, EARTH WARRIOR, 900/2000
  > Tribute 1 Warrior-Type monster on your side of the field to destroy 1 face-up monster on the field whose DEF is equal to or less than the ATK of this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76075810.lua
  - proche (35 %) : The Little Swordsman of Aile → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:189`
  - proche (34 %) : Nuvia the Wicked → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:65`
  - proche (32 %) : Mask of Brutality → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:90`

- **Marauding Captain** `2460565L` — Niv. 3, EARTH WARRIOR, 1200/400
  > Your opponent cannot target Warrior monsters for attacks, except this one. When this card is Normal Summoned: You can Special Summon 1 Level 4 or lower monster from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2460565.lua
  - proche (45 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`
  - proche (41 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:741`
  - proche (41 %) : The Fiend Megacyber → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:425`

- **Frontier Wiseman** `38742075L` — Niv. 3, EARTH SPELLCASTER, 1600/800
  > Negate any Spell effects that target a Warrior-Type monster you control, and if you do, destroy that card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38742075.lua
  - proche (33 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`
  - proche (32 %) : Solemn Judgment → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:252`
  - proche (30 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:150`

- **Exiled Force** `74131780L` — Niv. 4, EARTH WARRIOR, 1000/1000
  > You can Tribute this card to target 1 monster on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74131780.lua
  - proche (50 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:325`
  - proche (46 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:121`
  - proche (43 %) : Mystical Space Typhoon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:778`

- **The Hunter with 7 Weapons** `1525329L` — Niv. 3, EARTH WARRIOR, 1000/600
  > When this card is Normal Summoned, declare 1 Type of monster. When battling that Type of monster, increase the ATK of this card by 1000 points during Damage Calculation.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1525329.lua
  - proche (39 %) : Dark Energy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:97`
  - proche (39 %) : Electro-Whip → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:99`
  - proche (38 %) : Follow Wind → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:100`

- **Shadow Tamer** `37620434L` — Niv. 3, EARTH WARRIOR, 800/700
  > (This card is always treated as an "Archfiend" card.) FLIP: Target 1 Fiend-Type monster your opponent controls; take control of that target until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37620434.lua
  - proche (57 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:386`
  - proche (32 %) : Mask of Weakness → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:73`
  - proche (32 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`

- **Tyrant Dragon** `94568601L` — Niv. 8, FIRE DRAGON, 2900/2500
  > During your Battle Phase, if your opponent controls a monster after this card's first attack, this card can make a second attack. Negate any Trap effects that target this card on the field, and if you do, destroy that Trap. This card cannot be Special Summoned from the GY, unless you Tribute 1 Dragon monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94568601.lua
  - proche (35 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`
  - proche (35 %) : Toon Mermaid → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:537`
  - proche (33 %) : Blue-Eyes Toon Dragon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:540`

- **Spear Dragon** `31553716L` — Niv. 4, WIND DRAGON, 1900/0
  > During battle between this attacking card and a Defense Position monster whose DEF is lower than the ATK of this card, inflict the difference as Battle Damage to your opponent. If this card attacks, it is changed to Defense Position at the end of the Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31553716.lua
  - proche (42 %) : Destruction Punch → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:554`
  - proche (38 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:308`
  - proche (37 %) : Fairy Meteor Crush → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:154`

- **Spirit Ryu** `67957315L` — Niv. 4, WIND DRAGON, 1000/1000
  > During your Battle Step, if this card battles (Quick Effect): You can discard 1 Dragon monster to the GY; this card gains 1000 ATK/DEF until the end of the Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67957315.lua
  - proche (38 %) : Kuriboh → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:230`
  - proche (35 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:290`
  - proche (34 %) : Karate Man → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:401`

- **Cave Dragon** `93220472L` — Niv. 4, WIND DRAGON, 2000/100
  > Cannot be Normal Summoned while you control a monster. This card cannot declare an attack unless you control another Dragon-Type monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93220472.lua
  - proche (32 %) : Paralyzing Potion → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:296`
  - proche (29 %) : Toon Mermaid → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:537`
  - proche (27 %) : Blue-Eyes Toon Dragon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:540`

- **Gray Wing** `29618570L` — Niv. 3, WIND DRAGON, 1300/700
  > Discard 1 card from your hand during your Main Phase 1. This monster can attack twice during the Battle Phase of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29618570.lua
  - proche (48 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:204`
  - proche (37 %) : The Dark Door → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:117`
  - proche (37 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:332`

- **Troop Dragon** `55013285L` — Niv. 2, WIND DRAGON, 700/800
  > If this card is destroyed by battle and sent to the GY: Special Summon 1 "Troop Dragon" from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55013285.lua
  - proche (50 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:800`
  - proche (50 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (48 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`

- **Serpentine Princess** `71829750L` — Niv. 4, WATER REPTILE, 1400/2000
  > If this face-up card is returned from the field to your Deck, select and Special Summon 1 Level 3 or lower monster from your Deck to your side of the field. Then shuffle your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71829750.lua
  - proche (38 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (37 %) : Invitation to a Dark Sleep → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:323`
  - proche (36 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`

- **Patrician of Darkness** `19153634L` — Niv. 5, DARK ZOMBIE, 2000/1400
  > You choose the attack targets for your opponent's attacks.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c19153634.lua

- **Thunder Nyan Nyan** `70797118L` — Niv. 4, LIGHT THUNDER, 1900/800
  > If there is a non-LIGHT monster on your side of the field, destroy this face-up card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70797118.lua
  - proche (33 %) : Nuvia the Wicked → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:65`
  - proche (32 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:165`
  - proche (31 %) : Remove Trap → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:68`

- **Gradius' Option** `14291024L` — Niv. 1, LIGHT MACHINE, -1/-1
  > This card cannot be Normal Summoned or Set. This monster can only be Special Summoned by selecting 1 face-up "Gradius" on your side of the field. The ATK and DEF of this card becomes the same as the ATK and DEF of the selected "Gradius". If the selected "Gradius" is removed from the field, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14291024.lua
  - proche (41 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:333`
  - proche (35 %) : Spirit of Flames → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:329`
  - proche (35 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`

- **Woodland Sprite** `6979239L` — Niv. 3, EARTH PLANT, 900/400
  > Send 1 Equip Card equipped to this card to the Graveyard. Inflict 500 points of damage to your opponent's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6979239.lua
  - proche (50 %) : Sparks → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:43`
  - proche (50 %) : Final Flame → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:44`
  - proche (50 %) : Minar → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:245`

- **Airknight Parshath** `18036057L` — Niv. 5, LIGHT FAIRY, 1900/1400
  > If this card attacks a Defense Position monster, inflict piercing battle damage. If this card inflicts battle damage to your opponent: Draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18036057.lua
  - proche (67 %) : Mad Sword Beast → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:150`
  - proche (59 %) : Fairy Meteor Crush → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:154`
  - proche (44 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`

- **Twin-Headed Behemoth** `43586926L` — Niv. 3, WIND DRAGON, 1500/1200
  > During the End Phase, if this card is in the GY because it was destroyed on the field and sent there this turn: You can Special Summon this card, but its ATK/DEF become 1000. You can only use this effect of "Twin-Headed Behemoth" once per Duel.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43586926.lua
  - proche (36 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:452`
  - proche (35 %) : Karate Man → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:401`
  - proche (32 %) : Sangan → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:135`

- **Maharaghi** `40695128L` — Niv. 4, EARTH ROCK, 1200/1700
  > This card cannot be Special Summoned. This card returns to the owner's hand during the End Phase of the turn that this card is Normal Summoned or flipped face-up. If this card is Normal Summoned or flipped face-up, look at 1 card on the top of your Deck during your next Draw Phase (before you draw), and return the card to the top or the bottom of your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40695128.lua
  - proche (32 %) : Lady Panther → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:214`
  - proche (32 %) : Crimson Sentry → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:215`
  - proche (32 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`

- **Inaba White Rabbit** `77084837L` — Niv. 3, EARTH BEAST, 700/500
  > This card cannot be Special Summoned. This card returns to the owner's hand during the End Phase of the turn that this card is Normal Summoned or flipped face-up. This monster attacks your opponent's Life Points directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77084837.lua
  - proche (36 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:333`
  - proche (35 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`
  - proche (31 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`

- **Susa Soldier** `40473581L` — Niv. 4, EARTH THUNDER, 2000/1600
  > This card cannot be Special Summoned. This card returns to the owner's hand during the End Phase of the turn that this card is Normal Summoned or flipped face-up. The Battle Damage this card inflicts to your opponent's Life Points is halved.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40473581.lua
  - proche (35 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:333`
  - proche (32 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`
  - proche (30 %) : White Magical Hat → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:117`

- **Yamata Dragon** `76862289L` — Niv. 7, FIRE DRAGON, 2600/3100
  > This card cannot be Special Summoned. This card returns to its owner's hand during the End Phase of the turn it is Normal Summoned or flipped face-up. When this card inflicts Battle Damage to your opponent, draw cards until you have 5 cards in your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76862289.lua
  - proche (36 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`
  - proche (33 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`
  - proche (31 %) : Goblin Attack Force → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:162`

- **Otohime** `39751093L` — Niv. 3, LIGHT SPELLCASTER, 0/100
  > Cannot be Special Summoned. During the End Phase of the turn this card is Normal Summoned or flipped face-up: Return it to the hand. When this card is Normal Summoned or flipped face-up: You can target 1 face-up monster your opponent controls; change that target's battle position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39751093.lua
  - proche (50 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`
  - proche (40 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`
  - proche (38 %) : Aqua Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:338`

- **Hino-Kagu-Tsuchi** `75745607L` — Niv. 8, FIRE PYRO, 2800/2900
  > This card cannot be Special Summoned. This card returns to its owner's hand during the End Phase of the turn it is Normal Summoned or flipped face-up. If this card inflicts Battle Damage to your opponent, they discard all cards in their hand during the next Draw Phase, before they draw.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75745607.lua
  - proche (31 %) : Goblin Attack Force → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:162`
  - proche (30 %) : Soul of Purity and Light → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:325`
  - proche (30 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`

- **Asura Priest** `2134346L` — Niv. 4, LIGHT FAIRY, 1700/1200
  > Cannot be Special Summoned. During the End Phase of the turn this card is Normal Summoned or flipped face-up: Return it to the hand. This card can attack all monsters your opponent controls once each.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2134346.lua
  - proche (39 %) : Soul of Purity and Light → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:325`
  - proche (35 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`
  - proche (34 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`

- **Fushi No Tori** `38538445L` — Niv. 4, FIRE WINGED_BEAST, 1200/0
  > This card cannot be Special Summoned. This card returns to the owner's hand during the End Phase of the turn that this card is Normal Summoned or flipped face-up. When this card inflicts Battle Damage to your opponent's Life Points, increase your Life Points by an amount equal to the Battle Damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38538445.lua
  - proche (36 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:333`
  - proche (31 %) : White Magical Hat → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:117`
  - proche (31 %) : Masked Sorcerer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:119`

- **Injection Fairy Lily** `79575620L` — Niv. 3, EARTH SPELLCASTER, 400/1500
  > If this card attacks or is attacked, during damage calculation (in either player's turn): You can pay 2000 LP once per battle; this card gains 3000 ATK during that damage calculation only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c79575620.lua
  - proche (39 %) : Sanga of the Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:237`
  - proche (39 %) : Kazejin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:237`
  - proche (39 %) : Suijin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:237`

- **Great Long Nose** `2356994L` — Niv. 5, DARK BEAST_WARRIOR, 1900/1700
  > This card cannot be Special Summoned. This card returns to the owner's hand during the End Phase of the turn that this card is Normal Summoned or flipped face-up. If this card inflicts Battle Damage to your opponent's Life Points, your opponent skips their next Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2356994.lua
  - proche (33 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`
  - proche (33 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:333`
  - proche (31 %) : White Magical Hat → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:117`

## Pièges CONTINUOUS (9)

- **Fatal Abacus** `77910045L`
  > Each time 1 monster is sent from the field to the Graveyard, inflict 500 points of damage per card to the respective card owner's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77910045.lua
  - proche (45 %) : Skull Invitation → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:236`
  - proche (42 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:636`
  - proche (38 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:144`

- **Life Absorbing Machine** `14318794L`
  > During your Standby Phase, gain Life Points equal to half of the total Life Points you paid during your last turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14318794.lua
  - proche (31 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:168`
  - proche (28 %) : Inspection → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:620`
  - proche (27 %) : Dark Zebra → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:330`

- **Soul Demolition** `76297408L`
  > You can only activate this card's effect when you have a Fiend-Type monster on your side of the field. Pay 500 Life Points to use this effect. Both players select 1 Monster Card from their opponent's Graveyard. Remove the selected cards from play.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76297408.lua
  - proche (36 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:90`
  - proche (35 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:637`
  - proche (34 %) : Horn of Light → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:649`

- **The Dragon's Bead** `92408984L`
  > Discard 1 card from your hand. Negate the effect of a Trap Card that targets 1 face-up Dragon-Type monster and destroy the Trap Card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c92408984.lua
  - proche (35 %) : Remove Trap → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:68`
  - proche (35 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:332`
  - proche (33 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`

- **Dragon's Rage** `54178050L`
  > Dragon-Type monsters you control inflict piercing Battle Damage when they attack a Defense Position monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c54178050.lua
  - proche (39 %) : Mad Sword Beast → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:150`
  - proche (35 %) : Fairy Meteor Crush → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:154`
  - proche (29 %) : Dragon Capture Jar → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:161`

- **Royal Oppression** `93016201L`
  > Either player can pay 800 Life Points to negate the Special Summon of a monster(s), and/or an effect that Special Summons a monster(s), and destroy those cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93016201.lua
  - proche (33 %) : Horn of Heaven → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:272`
  - proche (28 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`
  - proche (27 %) : Solemn Judgment → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:252`

- **Bad Reaction to Simochi** `40633297L`
  > As long as this card remains face-up on the field, any effect of increasing your opponent's Life Points is changed to inflict the same amount of points in damage to your opponent's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40633297.lua
  - proche (50 %) : Ameba → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:255`
  - proche (38 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:165`
  - proche (38 %) : Griggle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:257`

- **Ominous Fortunetelling** `56995655L`
  > During your Standby Phase, select 1 random card from your opponent's hand. Call the type of card (Monster, Spell, or Trap). If you call it right, inflict 700 points of damage to your opponent's Life Points. You can use this effect only once per turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56995655.lua
  - proche (43 %) : Graverobber → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:785`
  - proche (37 %) : Inspection → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:620`
  - proche (36 %) : Minor Goblin Official → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:209`

- **Spirit's Invitation** `92394653L`
  > Each time your Spirit monster returns to your hand, select 1 monster on your opponent's side of the field and return it to its owner's hand. Pay 500 Life Points during each of your Standby Phases. If you do not, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c92394653.lua
  - proche (41 %) : The Unfriendly Amazon → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:125`
  - proche (41 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:165`
  - proche (41 %) : Inspection → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:620`

## Pièges NORMAL (12)

- **Bark of Dark Ruler** `41925941L`
  > If a Fiend-Type monster you control battles, during the Damage Step: Pay LP (in multiples of 100 points), then target the opponent's battling monster; that opponent's monster loses that much ATK and DEF, until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41925941.lua
  - proche (38 %) : Mask of Weakness → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:73`
  - proche (31 %) : Dark Energy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:97`
  - proche (29 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:662`

- **Ready for Intercepting** `31785398L`
  > Target 1 Warrior or Spellcaster monster on the field; change that target to face-down Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31785398.lua
  - proche (47 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:74`
  - proche (47 %) : Bite Shoes → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:98`
  - proche (38 %) : The Shallow Grave → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:580`

- **A Feint Plan** `68170903L`
  > A player cannot attack face-down monsters during this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c68170903.lua
  - proche (31 %) : Vengeful Bog Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:119`
  - proche (28 %) : The Forgiving Maiden → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:216`
  - proche (27 %) : Messenger of Peace → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:725`

- **Burst Breath** `80163754L`
  > Tribute 1 Dragon-Type monster; destroy all face-up monsters on the field whose DEF is less than or equal to the ATK the Tributed monster had on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80163754.lua
  - proche (33 %) : Mountain → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:113`
  - proche (32 %) : DNA Surgery → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:734`
  - proche (30 %) : Sogen → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:114`

- **Blast with Chain** `98239899L`
  > Target 1 face-up monster you control; equip this card to that target. It gains 500 ATK. If this card is destroyed by a card effect while equipped: Target 1 card on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98239899.lua
  - proche (43 %) : Cocoon of Evolution → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:436`
  - proche (42 %) : Collected Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:531`
  - proche (41 %) : United We Stand → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:96`

- **Disappear** `24623598L`
  > Remove from play 1 card from your opponent's Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24623598.lua
  - proche (67 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:90`
  - proche (33 %) : Card of Safe Return → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:257`
  - proche (33 %) : Type Zero Magic Crusher → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:345`

- **Bubble Crash** `61622107L`
  > This card can only be activated when any player has 6 or more cards on the field and/or in their hand. The player(s) then select and send cards to their respective Graveyards until the amount remaining on the field and in their hand is 5.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c61622107.lua
  - proche (29 %) : Gamble → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:301`
  - proche (29 %) : Cold Wave → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:692`
  - proche (28 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:637`

- **Bottomless Trap Hole** `29401950L`
  > When your opponent Summons a monster(s) with 1500 or more ATK: Destroy that monster(s) with 1500 or more ATK, and if you do, banish it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29401950.lua
  - proche (65 %) : Trap Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:142`
  - proche (37 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:150`
  - proche (35 %) : Horn of Heaven → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:272`

- **Nutrient Z** `29389368L`
  > During damage calculation, when you are about to take 2000 or more battle damage: Gain 4000 LP first.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29389368.lua

- **Drop Off** `55773067L`
  > When your opponent draws for their normal draw in their Draw Phase: Your opponent discards 1 card they just drew.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55773067.lua
  - proche (32 %) : Appropriate → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:653`
  - proche (30 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`
  - proche (29 %) : Upstart Goblin → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:773`

- **Fiend Comedian** `81172176L`
  > Toss a coin and call it. If you call it right, all your opponent's cards in the Graveyard are removed from play immediately. If you call it wrong, send a number of cards equal to the cards in your opponent's Graveyard from your Deck to your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81172176.lua
  - proche (32 %) : Skull Lair → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:545`
  - proche (25 %) : Miracle Dig → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:193`
  - proche (25 %) : Time Wizard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:199`

- **Last Turn** `28566710L`
  > This card can only be activated during your opponent's turn when your Life Points are 1000 or less. Select 1 monster on your side of the field and send all other cards on the field and in their respective owners' hands to their respective Graveyards. After that, your opponent selects and Special Summons 1 monster from their Deck in face-up Attack Position and attacks your selected monster. (Any Battle Damage from this battle is treated as 0.) The player whose monster remains alone on the field at the End Phase of this turn wins the Duel. Any other case results in a DRAW.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28566710.lua
  - proche (29 %) : Major Riot → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:809`
  - proche (28 %) : Destiny Board → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:461`
  - proche (27 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`
