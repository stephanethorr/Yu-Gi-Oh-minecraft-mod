# Scripts à écrire : PGD

101 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (6)

- **Mirage of Nightmare** `41482598L`
  > Once per turn, during your opponent's Standby Phase: Draw cards until you have 4 cards in your hand. If you do, during your next Standby Phase after that: Randomly discard the same number of cards you drew (or your entire hand, if you do not have enough cards).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41482598.lua
  - proche (31 %) : The Eye of Truth → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:611`
  - proche (28 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:168`
  - proche (27 %) : Yamata Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:978`

- **Call of the Mummy** `4861205L`
  > Once per turn: You can Special Summon 1 Zombie monster from your hand. You must control no monsters to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4861205.lua
  - proche (46 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`
  - proche (43 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:168`
  - proche (37 %) : The Fiend Megacyber → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:425`

- **Card Shuffle** `12183332L`
  > Pay 300 Life Points to use this card's effect. Shuffle either your or your opponent's Deck. You can only use this effect during your turn, once per turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12183332.lua
  - proche (42 %) : Ominous Fortunetelling → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:389`
  - proche (37 %) : Injection Fairy Lily → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:938`
  - proche (33 %) : Soul Demolition → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:349`

- **Dark Room of Nightmare** `85562745L`
  > Each time your opponent takes damage from a card effect, except "Dark Room of Nightmare", inflict 300 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c85562745.lua
  - proche (37 %) : Fire Princess → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:141`
  - proche (33 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:42`
  - proche (33 %) : Ookazi → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:771`

- **Dark Snake Syndrome** `47233801L`
  > During each of your Standby Phases: Inflict damage to both players. This damage begins at 200 and is doubled during each of your following Standby Phases.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47233801.lua
  - proche (32 %) : Minor Goblin Official → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:209`
  - proche (32 %) : Mask of Brutality → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:90`
  - proche (31 %) : Graverobber's Retribution → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:187`

- **Banner of Courage** `10012614L`
  > All monsters you control gain 200 ATK during your Battle Phase only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10012614.lua
  - proche (39 %) : The A. Forces → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:69`
  - proche (32 %) : Blast Juggler → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:373`
  - proche (32 %) : Limiter Removal → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:113`

## Magies EQUIP (1)

- **Buster Rancher** `84740193L`
  > Only a monster with an ATK of 1000 points or less can be equipped with this card. During damage calculation, increase the ATK of the monster equipped with this card by 2500 points if the opponent's monster that battles it is in Attack Position and its ATK is 2500 or more, OR if the opponent's monster that battles it is in Defense Position and its DEF is 2500 or more.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84740193.lua
  - proche (47 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:308`
  - proche (43 %) : Dark Energy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:97`
  - proche (43 %) : Electro-Whip → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:99`

## Magies FIELD (1)

- **Necrovalley** `47355498L`
  > All "Gravekeeper's" monsters gain 500 ATK and DEF. Cards in the Graveyard cannot be banished. Negate any card effect that would move a card in the Graveyard to a different place. Negate any card effect that changes Types or Attributes in the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47355498.lua
  - proche (29 %) : Sogen → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:114`
  - proche (28 %) : Wasteland → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:115`
  - proche (27 %) : Forest → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:112`

## Magies NORMAL (13)

- **Book of Life** `2204140L`
  > Target 1 Zombie monster in your GY and 1 monster in your opponent's GY; Special Summon the first target, also banish the second target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2204140.lua
  - proche (33 %) : Monster Reborn → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:74`
  - proche (29 %) : Dreamsprite → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:521`
  - proche (29 %) : Stop Defense → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:83`

- **Book of Taiyou** `38699854L`
  > Flip 1 face-down monster on the field into face-up Attack Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38699854.lua
  - proche (58 %) : Bite Shoes → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:98`
  - proche (44 %) : Ready for Intercepting → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:424`
  - proche (42 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:121`

- **Secret Pass to the Treasures** `77876207L`
  > Select 1 face-up monster with an ATK equal to 1000 points or less on your side of the field. During the turn this card is activated, the selected monster can attack your opponent's Life Points directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77876207.lua
  - proche (49 %) : The Secret of the Bandit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:288`
  - proche (45 %) : Deal of Phantom → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:287`
  - proche (41 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:425`

- **Timidity** `40350910L`
  > Neither player can destroy Set Spell and Trap Cards on the field until your opponent's next End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40350910.lua
  - proche (39 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:70`
  - proche (37 %) : Cold Wave → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:692`
  - proche (30 %) : Giant Trunade → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:783`

- **Dark Designator** `78053598L`
  > Declare 1 Monster Card name. If the declared card is in your opponent's Deck, add 1 of that card to your opponent's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78053598.lua
  - proche (35 %) : Reinforcement of the Army → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:135`
  - proche (35 %) : The Warrior Returning Alive → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:143`
  - proche (32 %) : Painful Choice → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:456`

- **Reasoning** `58577036L`
  > Your opponent declares a monster Level from 1 to 12. Excavate cards from the top of your Deck until you excavate a monster that can be Normal Summoned/Set, then, if that monster is the same Level as the one declared by your opponent, send all excavated cards to the GY. If not, Special Summon the excavated monster, also send the remaining cards to the GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c58577036.lua
  - proche (36 %) : Morphing Jar #2 → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:477`
  - proche (32 %) : Chosen One → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:468`
  - proche (30 %) : Marauding Captain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:757`

- **Different Dimension Capsule** `11961740L`
  > Select 1 card from your Deck and remove it from play face-down. During your 2nd Standby Phase after activation, destroy this card and add the removed card to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11961740.lua
  - proche (42 %) : Lightforce Sword → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:644`
  - proche (36 %) : Mask of Dispel → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:481`
  - proche (36 %) : Dimensionhole → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:761`

- **Hieroglyph Lithograph** `10248192L`
  > Pay 1000 Life Points. During the current Duel, your hand size limit becomes 7.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10248192.lua
  - proche (30 %) : Inspection → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:620`
  - proche (30 %) : Confiscation → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:677`
  - proche (29 %) : Red Medicine → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:46`

- **Terraforming** `73628505L`
  > Add 1 Field Spell from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73628505.lua
  - proche (50 %) : Reinforcement of the Army → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:135`
  - proche (45 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:88`
  - proche (43 %) : Elegant Egotist → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:447`

- **Metamorphosis** `46411259L`
  > Tribute 1 monster. Special Summon 1 Fusion Monster from your Extra Deck with the same Level as the Tributed monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46411259.lua
  - proche (52 %) : Insect Imitation → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:131`
  - proche (42 %) : Summoner of Illusions → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:425`
  - proche (40 %) : Polymerization → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:184`

- **Royal Tribute** `72405967L`
  > If you control "Necrovalley": Both players discard any monsters in their hands.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c72405967.lua
  - proche (31 %) : Ceremonial Bell → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:343`

- **Reversal Quiz** `5990062L`
  > Send all cards in your hand and on your side of the field to the Graveyard. Call the type of card (Spell, Trap, or Monster) on top of your Deck. If you call it right, exchange your current Life Points with your opponent's current ones.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c5990062.lua
  - proche (32 %) : Fiend Comedian → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:521`
  - proche (32 %) : Horn of Light → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:649`
  - proche (32 %) : A Wingbeat of Giant Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:150`

- **Question** `38723936L`
  > When activating this card, your opponent cannot check cards in the Graveyard. Your opponent calls the name of the first monster found at the bottom of your Graveyard. If he/she calls it right, the monster is removed from play. If he/she calls it wrong, the monster is Special Summoned to your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38723936.lua
  - proche (29 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:636`
  - proche (29 %) : Gradius' Option → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:894`
  - proche (28 %) : Spirit Elimination → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:661`

## Magies QUICK_PLAY (2)

- **Book of Moon** `14087893L`
  > Target 1 face-up monster on the field; change that target to face-down Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14087893.lua
  - proche (85 %) : Ready for Intercepting → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:424`
  - proche (54 %) : Bite Shoes → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:98`
  - proche (53 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:74`

- **Pyramid Energy** `76754619L`
  > You can select and activate 1 of the following effects: ● Increase the ATK of all face-up monsters on your side of the field by 200 points until the End Phase of the turn this card is activated. ● Increase the DEF of all face-up monsters on your side of the field by 500 points until the End Phase of the turn this card is activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76754619.lua
  - proche (42 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:407`
  - proche (41 %) : Shield & Sword → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:423`
  - proche (40 %) : The Little Swordsman of Aile → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:189`

## Monstres FLIP (8)

- **Jowls of Dark Demise** `5257687L` — Niv. 2, WATER FIEND, 200/100
  > FLIP: Take control of 1 monster on your opponent's side of the field until the end of the turn that this card's effect is activated. When the controlled monster attacks, it can attack your opponent's Life Points directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c5257687.lua
  - proche (40 %) : Dragon Manipulator → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:635`
  - proche (35 %) : The Little Swordsman of Aile → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:189`
  - proche (35 %) : Mystic Lamp → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:50`

- **Poison Mummy** `43716289L` — Niv. 4, EARTH ZOMBIE, 1000/1800
  > FLIP: Inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43716289.lua
  - proche (83 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:42`
  - proche (83 %) : Ookazi → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:771`
  - proche (55 %) : Lady Assailant of Flames → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:146`

- **Dice Jar** `3549275L` — Niv. 3, LIGHT ROCK, 200/300
  > FLIP: Both players roll a six-sided die. The player with the lower result takes damage equal to their opponent's roll x 500. However, if the winner rolled a 6, the loser takes 6000 damage. If the rolls are the same, both players roll again.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3549275.lua

- **Gravekeeper's Spy** `24317029L` — Niv. 4, DARK SPELLCASTER, 1200/2000
  > FLIP: Special Summon 1 "Gravekeeper's" monster with 1500 or less ATK from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24317029.lua
  - proche (39 %) : Eatgaboon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:392`
  - proche (38 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:800`
  - proche (38 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`

- **Gravekeeper's Guard** `37101832L` — Niv. 4, DARK SPELLCASTER, 1000/1900
  > FLIP: Target 1 monster your opponent controls; return that target to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37101832.lua
  - proche (46 %) : Mask of Darkness → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:93`
  - proche (46 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:88`
  - proche (44 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:385`

- **A Cat of Ill Omen** `24140059L` — Niv. 2, DARK BEAST, 500/300
  > FLIP: Choose 1 Trap from your Deck and place it on top of your Deck, or, if "Necrovalley" is on the field, you can add that Trap to your hand instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24140059.lua
  - proche (35 %) : Mask of Darkness → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:93`
  - proche (35 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:741`
  - proche (35 %) : Sonic Bird → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`

- **An Owl of Luck** `23927567L` — Niv. 2, WIND WINGED_BEAST, 300/500
  > FLIP: Select 1 Field Spell Card from your Deck and place it on top of your Deck. If "Necrovalley" is on the field, you can add the selected Field Spell Card to your hand instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23927567.lua
  - proche (44 %) : Sonic Bird → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`
  - proche (39 %) : Drill Bug → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:180`
  - proche (38 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:741`

- **Cobra Jar** `86801871L` — Niv. 2, EARTH REPTILE, 600/300
  > FLIP: Special Summon 1 "Poisonous Snake Token" (Reptile-Type/EARTH/3 Stars/ATK 1200/DEF 1200). When the "Poisonous Snake Token" is destroyed as a result of battle, inflict 500 points of damage to your opponent's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c86801871.lua
  - proche (29 %) : Sparks → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:43`
  - proche (29 %) : Final Flame → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:44`
  - proche (29 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:308`

## Monstres à effet (45)

- **King Tiger Wanghu** `83986578L` — Niv. 4, EARTH BEAST, 1700/1000
  > When a monster(s) with 1400 or less ATK is Normal Summoned or Special Summoned: Destroy those monsters with 1400 or less ATK. This card must be face-up on the field to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c83986578.lua
  - proche (39 %) : Blast Juggler → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:373`
  - proche (37 %) : Ryu-Kishin Clown → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:705`
  - proche (36 %) : Gradius' Option → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:894`

- **Birdface** `45547649L` — Niv. 4, WIND WINGED_BEAST, 1600/1600
  > When this card is destroyed by battle and sent to the GY: You can add 1 "Harpie Lady" from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45547649.lua
  - proche (50 %) : Troop Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:855`
  - proche (50 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:800`
  - proche (50 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`

- **Kryuel** `82642348L` — Niv. 4, DARK FIEND, 1000/1700
  > When this card is sent to the Graveyard as a result of battle, toss a coin and call it. If you call it right, destroy 1 monster on your opponent's side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82642348.lua
  - proche (43 %) : Fairy Box → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:228`
  - proche (41 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:452`
  - proche (37 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:144`

- **Arsenal Bug** `42364374L` — Niv. 3, EARTH INSECT, 2000/2000
  > If you control no other Insect-Type monsters, this card's ATK and DEF become 1000.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c42364374.lua
  - proche (30 %) : Forest → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:112`
  - proche (30 %) : The A. Forces → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:69`
  - proche (29 %) : Gaia Power → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:763`

- **Maiden of the Aqua** `17214465L` — Niv. 4, WATER AQUA, 700/2000
  > As long as this card remains face-up on the field, the field is treated as "Umi" (however there is no increasing or decreasing of ATK/DEF due to "Umi"'s effect). If there is an active Field Spell Card on the field, this effect is not applied.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c17214465.lua
  - proche (33 %) : Deepsea Warrior → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:430`
  - proche (30 %) : Winged Minion → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:680`
  - proche (29 %) : Bad Reaction to Simochi → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:382`

- **Timeater** `44913552L` — Niv. 6, DARK MACHINE, 1900/1700
  > If this card destroys an opponent's monster by battle: Your opponent skips their next Main Phase 1.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44913552.lua
  - proche (42 %) : Zombyra the Dark → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:264`
  - proche (35 %) : Gray Wing → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:843`
  - proche (32 %) : Airknight Parshath → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:915`

- **Mucus Yolk** `70307656L` — Niv. 3, DARK AQUA, 0/100
  > This card can attack your opponent's Life Points directly. Each time this card inflicts Battle Damage to your opponent's Life Points, increase the ATK of this card by 1000 points during your next Standby Phase. The ATK increase lasts as long as this card remains face-up on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70307656.lua
  - proche (53 %) : Spirit of the Breeze → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:163`
  - proche (52 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:165`
  - proche (49 %) : The Secret of the Bandit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:288`

- **Servant of Catabolism** `2792265L` — Niv. 3, LIGHT AQUA, 700/500
  > This monster may attack your opponent's Life Points directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2792265.lua
  - proche (100 %) : Leghul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:50`
  - proche (100 %) : Ooguchi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:50`
  - proche (100 %) : Rainbow Flower → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:51`

- **Moisture Creature** `75285069L` — Niv. 9, LIGHT FAIRY, 2800/2900
  > If you Tribute Summon this monster by Tributing 3 monsters on the field, destroy all Spell and Trap Cards on your opponent's side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75285069.lua
  - proche (42 %) : A Wingbeat of Giant Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:150`
  - proche (42 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:70`
  - proche (38 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:407`

- **Gora Turtle** `80233946L` — Niv. 3, WATER AQUA, 1100/1100
  > As long as this card remains face-up on the field, monsters with an ATK equal to 1900 or more cannot declare an attack.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80233946.lua
  - proche (43 %) : Star Boy → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:57`
  - proche (43 %) : Milus Radiant → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:58`
  - proche (43 %) : Bladefly → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:60`

- **Sasuke Samurai** `16222645L` — Niv. 2, WIND WARRIOR, 500/800
  > At the start of the Damage Step, if this card attacks a face-down Defense Position monster: Destroy that face-down monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16222645.lua
  - proche (41 %) : Mad Sword Beast → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:150`
  - proche (35 %) : Ready for Intercepting → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:424`
  - proche (35 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:289`

- **Dark Dust Spirit** `89111398L` — Niv. 6, EARTH ZOMBIE, 2200/1800
  > Cannot be Special Summoned. During the End Phase of the turn this card is Normal Summoned or flipped face-up: Return it to the hand. When this card is Normal Summoned or flipped face-up: Destroy all other face-up monsters on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89111398.lua
  - proche (61 %) : Asura Priest → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1004`
  - proche (47 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:986`
  - proche (45 %) : Inaba White Rabbit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:970`

- **Royal Keeper** `16509093L` — Niv. 4, EARTH ZOMBIE, 1600/1700
  > Once per turn, you can flip this card into face-down Defense Position. When this card is flipped face-up, it gains 300 ATK and DEF until the end of the turn. (If attacked, this effect resolves after damage calculation.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16509093.lua
  - proche (35 %) : Injection Fairy Lily → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:938`
  - proche (35 %) : Bazoo the Soul-Eater → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:389`
  - proche (32 %) : Sanga of the Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:236`

- **Wandering Mummy** `42994702L` — Niv. 4, EARTH ZOMBIE, 1500/1500
  > You can flip this card into face-down Defense Position once per turn during your Main Phase. After you use this effect, rearrange the face-down Defense Position monsters in your Main Monster Zones, then return them in face-down Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c42994702.lua
  - proche (32 %) : Karate Man → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:401`
  - proche (31 %) : Dark Zebra → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:330`
  - proche (31 %) : Ominous Fortunetelling → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:389`

- **Great Dezard** `88989706L` — Niv. 6, DARK SPELLCASTER, 1900/2300
  > When this monster destroys the following number of monsters as a result of battle, the following effects are activated in order: One: As long as this card remains face-up on the field, negate the activation and effects of all Spell and Trap Cards that target this card and destroy them. Two: You can Special Summon 1 "Fushioh Richie" from your hand or your Deck by Tributing this card during your Main Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88989706.lua
  - proche (36 %) : Freed the Matchless General → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:725`
  - proche (34 %) : Tyrant Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:799`
  - proche (34 %) : Magical Hats → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:829`

- **Swarm of Scarabs** `15383415L` — Niv. 3, DARK INSECT, 500/1000
  > Once per turn: You can change this card to face-down Defense Position. When this card is Flip Summoned: Target 1 monster your opponent controls; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c15383415.lua
  - proche (49 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:986`
  - proche (46 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:74`
  - proche (43 %) : Dream Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:159`

- **Swarm of Locusts** `41872150L` — Niv. 3, DARK INSECT, 1000/500
  > Once per turn: You can change this card to face-down Defense Position. When this card is Flip Summoned: Target 1 Spell/Trap Card your opponent controls; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41872150.lua
  - proche (43 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:986`
  - proche (39 %) : Dust Tornado → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:354`
  - proche (38 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:74`

- **Giant Axe Mummy** `78266168L` — Niv. 5, EARTH ZOMBIE, 1700/2000
  > You can flip this card into face-down Defense Position once per turn during your Main Phase. If the ATK of a monster on your opponent's side of the field that attacks this card in face-down Defense Position is lower than the DEF of this monster, the attacking monster is destroyed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78266168.lua
  - proche (37 %) : Sanga of the Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:236`
  - proche (37 %) : Kazejin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:236`
  - proche (37 %) : Suijin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:236`

- **8-Claws Scorpion** `14261867L` — Niv. 2, DARK INSECT, 300/200
  > Once per turn, you can flip this card into face-down Defense Position. When this card attacks an opponent's face-down Defense Position monster, this card's ATK becomes 2400 during damage calculation only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14261867.lua
  - proche (44 %) : Injection Fairy Lily → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:938`
  - proche (38 %) : Sanga of the Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:236`
  - proche (38 %) : Kazejin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:236`

- **Guardian Sphinx** `40659562L` — Niv. 5, EARTH ROCK, 1700/2400
  > Once per turn: You can change this card to face-down Defense Position. When this card is Flip Summoned: Return all monsters your opponent controls to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40659562.lua
  - proche (47 %) : Asura Priest → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1004`
  - proche (44 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:986`
  - proche (37 %) : Major Riot → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:809`

- **Pyramid Turtle** `77044671L` — Niv. 4, EARTH ZOMBIE, 1200/1400
  > When this card is destroyed by battle and sent to the GY: You can Special Summon 1 Zombie monster with 2000 or less DEF from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77044671.lua
  - proche (73 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:800`
  - proche (73 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (70 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`

- **Dark Scorpion Burglars** `40933924L` — Niv. 4, DARK WARRIOR, 1000/1000
  > When this card inflicts Battle Damage to your opponent: Your opponent sends 1 Spell Card from their Deck to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40933924.lua
  - proche (50 %) : Masked Sorcerer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:119`
  - proche (50 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`
  - proche (45 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:242`

- **Don Zaloog** `76922029L` — Niv. 4, DARK WARRIOR, 1400/1500
  > When this card inflicts battle damage to your opponent: You can activate 1 of these effects; ● Discard 1 random card from their hand. ● Send the top 2 cards of their Deck to the GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76922029.lua
  - proche (42 %) : Kycoo the Ghost Destroyer → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:398`
  - proche (42 %) : Drill Bug → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:180`
  - proche (40 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`

- **Des Lacooda** `2326738L` — Niv. 3, EARTH ZOMBIE, 500/600
  > Once per turn: You can change this card to face-down Defense Position. When this card is Flip Summoned: Draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2326738.lua
  - proche (33 %) : Ryu-Kishin Clown → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:705`
  - proche (32 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:741`
  - proche (32 %) : Sonic Bird → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`

- **Fushioh Richie** `39711336L` — Niv. 7, DARK ZOMBIE, 2600/2900
  > This card cannot be Normal Summoned or Set. This card can only be Special Summoned from your hand or your Deck by Tributing 1 "Great Dezard" that has fulfilled the condition. You can flip this card into face-down Defense Position once per turn during your Main Phase. As long as this monster remains face-up on the field, negate the activation and effects of all Spell and Trap Cards that target this card and destroy them. When this card is flipped face-up, you can Special Summon 1 Zombie-Type monster from your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39711336.lua
  - proche (36 %) : Magical Hats → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:829`
  - proche (35 %) : Freed the Matchless General → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:725`
  - proche (35 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:986`

- **Cobraman Sakuzy** `75109441L` — Niv. 3, EARTH REPTILE, 800/1400
  > You can flip this card into face-down Defense Position once per turn during your Main Phase. When this card is flipped face-up, look at all Set Spell and Trap Cards on your opponent's side of the field and then return them to their original position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75109441.lua
  - proche (34 %) : Major Riot → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:809`
  - proche (33 %) : Parasite Paracide → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:145`
  - proche (32 %) : Magical Hats → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:829`

- **Dark Jeroid** `90980792L` — Niv. 4, DARK FIEND, 1200/1500
  > If this card is Summoned: Target 1 face-up monster on the field; it loses 800 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90980792.lua
  - proche (53 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:662`
  - proche (44 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:778`
  - proche (44 %) : Mask of Weakness → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:73`

- **Newdoria** `4335645L` — Niv. 4, DARK FIEND, 1200/800
  > If this card is destroyed by battle and sent to the GY: Target 1 monster on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4335645.lua
  - proche (56 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:778`
  - proche (47 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:324`
  - proche (45 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:449`

- **Helpoemer** `76052811L` — Niv. 5, DARK FIEND, 2000/1400
  > Cannot be Special Summoned from the GY. At the end of your opponent's Battle Phase, if this card is in the GY because it was destroyed by battle: Make your opponent discard 1 random card. This card must be in the GY to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76052811.lua
  - proche (40 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`
  - proche (33 %) : Troop Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:855`
  - proche (33 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:168`

- **Gravekeeper's Curse** `50712728L` — Niv. 3, DARK SPELLCASTER, 800/800
  > If this card is Summoned: Inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50712728.lua
  - proche (63 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:42`
  - proche (63 %) : Ookazi → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:771`
  - proche (46 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`

- **Gravekeeper's Spear Soldier** `63695531L` — Niv. 4, DARK SPELLCASTER, 1500/1000
  > If this card attacks a Defense Position monster, inflict piercing Battle Damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63695531.lua
  - proche (83 %) : Mad Sword Beast → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:150`
  - proche (80 %) : Airknight Parshath → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:915`
  - proche (71 %) : Fairy Meteor Crush → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:154`

- **Gravekeeper's Vassal** `99690140L` — Niv. 3, DARK SPELLCASTER, 700/500
  > Any battle damage this card inflicts to your opponent is treated as effect damage instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99690140.lua
  - proche (47 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`
  - proche (37 %) : Airknight Parshath → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:915`
  - proche (32 %) : White Magical Hat → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:117`

- **Gravekeeper's Watcher** `26084285L` — Niv. 4, DARK SPELLCASTER, 1000/1000
  > During either player's turn, when your opponent activates a Spell/Trap Card or monster effect that could make them discard when it resolves: You can send this card from your hand to the Graveyard; negate the activation, and if you do, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c26084285.lua
  - proche (50 %) : Maryokutai → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:273`
  - proche (44 %) : Magic Drain → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:539`
  - proche (38 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:634`

- **Gravekeeper's Chief** `62473983L` — Niv. 5, DARK SPELLCASTER, 1900/1200
  > You can only control 1 face-up "Gravekeeper's Chief". Your GY is unaffected by "Necrovalley". When this card is Tribute Summoned: You can target 1 "Gravekeeper's" monster in your GY; Special Summon that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62473983.lua
  - proche (38 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:778`
  - proche (38 %) : Card of Safe Return → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:257`
  - proche (36 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`

- **Gravekeeper's Cannonholder** `99877698L` — Niv. 4, DARK SPELLCASTER, 1400/1200
  > You can Tribute 1 "Gravekeeper's" monster, except "Gravekeeper's Cannonholder"; inflict 700 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99877698.lua
  - proche (75 %) : Cannon Soldier → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:185`
  - proche (62 %) : Amazoness Archer → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:135`
  - proche (42 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:42`

- **Gravekeeper's Assailant** `25262697L` — Niv. 4, DARK SPELLCASTER, 1500/1500
  > When this card declares an attack while "Necrovalley" is on the field: You can target 1 face-up monster your opponent controls; change that target's battle position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25262697.lua
  - proche (53 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:986`
  - proche (46 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:74`
  - proche (45 %) : Spellbinding Circle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:300`

- **A Man with Wdjat** `51351302L` — Niv. 4, DARK SPELLCASTER, 1600/1600
  > When you Normal Summon this card, and during each of your Standby Phases, select 1 Set card on your opponent's side of the field. Pick it up and look at it, then return it to its original position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51351302.lua
  - proche (46 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:605`
  - proche (36 %) : Reaper of the Cards → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:132`
  - proche (36 %) : Spirit of the Breeze → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:163`

- **Mystical Knight of Jackal** `98745000L` — Niv. 7, LIGHT BEAST_WARRIOR, 2700/1200
  > When this card destroys 1 monster on your opponent's side of the field and sends it to your opponent's Graveyard as a result of battle, you can then return the card to the top of your opponent's Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98745000.lua
  - proche (45 %) : Malevolent Nuzzler → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:644`
  - proche (43 %) : Horn of the Unicorn → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:640`
  - proche (41 %) : Axe of Despair → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:654`

- **Yomi Ship** `51534754L` — Niv. 3, WATER AQUA, 800/1400
  > If this card is destroyed by battle and sent to the GY: Destroy the monster that destroyed this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51534754.lua
  - proche (43 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:452`
  - proche (39 %) : Troop Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:855`
  - proche (38 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:778`

- **Winged Sage Falcos** `87523462L` — Niv. 4, WIND WINGED_BEAST, 1700/1200
  > When this card destroys an opponent's face-up Attack Position monster by battle and sends it to their Graveyard: You can place that monster on top of their Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c87523462.lua
  - proche (41 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`
  - proche (41 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:799`
  - proche (41 %) : Mother Grizzly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:801`

- **Charm of Shabti** `50412166L` — Niv. 1, EARTH ROCK, 100/100
  > During either player's turn: You can discard this card; until the End Phase, "Gravekeeper's" monsters you control cannot be destroyed by battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50412166.lua
  - proche (38 %) : Limiter Removal → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:113`
  - proche (37 %) : Spirit Ryu → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:818`
  - proche (34 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:204`

- **Spirit Reaper** `23205979L` — Niv. 3, DARK ZOMBIE, 300/200
  > Cannot be destroyed by battle. After resolving a card effect that targets this face-up card, destroy this card. When this card inflicts battle damage to your opponent by a direct attack: Discard 1 random card from their hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23205979.lua
  - proche (38 %) : Spellbinding Circle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:300`
  - proche (37 %) : Kycoo the Ghost Destroyer → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:398`
  - proche (35 %) : Smoke Grenade of the Thief → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:116`

- **Nightmare Horse** `59290628L` — Niv. 2, DARK ZOMBIE, 500/400
  > This card can attack your opponent's Life Points directly even if there is a monster on your opponent's side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c59290628.lua
  - proche (60 %) : Mystic Lamp → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:50`
  - proche (60 %) : Jinzo #7 → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:51`
  - proche (50 %) : Leghul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:50`

- **Byser Shock** `17597059L` — Niv. 5, DARK FIEND, 800/600
  > If this card is Summoned: Return all Set cards on the field to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c17597059.lua
  - proche (46 %) : Giant Trunade → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:783`
  - proche (33 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:786`
  - proche (33 %) : Light of Intervention → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:743`

- **Lava Golem** `102380L` — Niv. 8, FIRE FIEND, 3000/2500
  > Cannot be Normal Summoned/Set. Must first be Special Summoned (from your hand) to your opponent's field by Tributing 2 monsters they control. You cannot Normal Summon/Set the turn you Special Summon this card. Once per turn, during your Standby Phase: Take 1000 damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c102380.lua
  - proche (42 %) : Dark Necrofear → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:359`
  - proche (42 %) : Blue-Eyes Toon Dragon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:540`
  - proche (40 %) : Manga Ryu-Ran → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:539`

## Pièges CONTINUOUS (6)

- **Ordeal of a Traveler** `39537362L`
  > When an opponent's monster declares an attack: Your opponent chooses 1 random card in your hand and calls the type of the card (Monster, Spell, or Trap), and if they call it wrong, return the attacking monster to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39537362.lua
  - proche (33 %) : Spiritualism → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:312`
  - proche (32 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:105`
  - proche (32 %) : Crass Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:151`

- **Bottomless Shifting Sand** `76532077L`
  > At the end of your opponent's turn, destroy the face-up monster(s) with the highest ATK on the field. During your own Standby Phase, if you have 4 or less cards in your hand, this card is destroyed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76532077.lua
  - proche (39 %) : Blast Juggler → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:373`
  - proche (35 %) : The Unfriendly Amazon → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:125`
  - proche (35 %) : Yamata Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:978`

- **Needle Wall** `38299233L`
  > Once per turn, during your Standby Phase: Roll a six-sided die. Treat your opponent's Main Monster Zones as numbers 1-5, counting from your right, and destroy the monster that is in the same Main Monster Zone as the result. If the result is 6, roll again.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38299233.lua
  - proche (46 %) : Blind Destruction → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:560`
  - proche (29 %) : Mask of the Accursed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:81`
  - proche (28 %) : Ominous Fortunetelling → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:389`

- **Coffin Seller** `65830223L`
  > Each time a monster(s) is sent to your opponent's GY: Inflict 300 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c65830223.lua
  - proche (50 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:42`
  - proche (50 %) : Fire Princess → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:141`
  - proche (50 %) : Ookazi → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:771`

- **Narrow Pass** `40172183L`
  > This card can only be activated when both players have 2 monsters or less on their respective sides of the field. Both players can only Normal Summon up to 2 additional monsters on their sides of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40172183.lua
  - proche (35 %) : After the Struggle → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:309`
  - proche (32 %) : Bubble Crash → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:479`
  - proche (31 %) : World Suppression → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:531`

- **Nightmare Wheel** `54704216L`
  > Activate this card by targeting 1 monster your opponent controls; it cannot attack or change its battle position. When it leaves the field, destroy this card. Once per turn, during your Standby Phase: Inflict 500 damage to your opponent. That monster must be on the field to activate and to resolve this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c54704216.lua
  - proche (53 %) : Spellbinding Circle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:300`
  - proche (44 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:168`
  - proche (41 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:383`

## Pièges COUNTER (4)

- **Tutan Mask** `3149764L`
  > When a Spell/Trap Card is activated that targets exactly 1 Zombie monster on the field (and no other cards): Negate the activation, and if you do, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3149764.lua
  - proche (90 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`
  - proche (52 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:260`
  - proche (52 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:266`

- **Curse of Royal** `2926176L`
  > Negate the activation and the effect of a Spell or Trap Card that includes the effect of destroying 1 Spell or Trap Card and destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2926176.lua
  - proche (47 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:260`
  - proche (47 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:266`
  - proche (41 %) : The Dragon's Bead → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:367`

- **Barrel Behind the Door** `78783370L`
  > Activate only when a card's effect that would inflict damage to you is activated. Your opponent takes the damage instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78783370.lua
  - proche (31 %) : Fake Trap → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:506`
  - proche (26 %) : Dragon's Gunfire → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:164`
  - proche (26 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:105`

- **Trap of Board Eraser** `3055837L`
  > You can only activate this card when an effect that inflicts damage to your Life Points is activated (except Battle Damage). Negate the Effect Damage you receive and your opponent then selects 1 card from his/her hand and discards it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3055837.lua
  - proche (50 %) : White Magical Hat → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:117`
  - proche (39 %) : Drill Bug → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:180`
  - proche (37 %) : Minor Goblin Official → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:209`

## Pièges NORMAL (15)

- **Ring of Destruction** `83555666L`
  > During your opponent's turn: Target 1 face-up monster your opponent controls whose ATK is less than or equal to their LP; destroy that face-up monster, and if you do, take damage equal to its original ATK, then inflict damage to your opponent, equal to the damage you took. You can only activate 1 "Ring of Destruction" per turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c83555666.lua
  - proche (33 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:105`
  - proche (33 %) : Catapult Turtle → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:181`
  - proche (31 %) : Sanga of the Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:236`

- **Needle Ceiling** `38411870L`
  > When there are 4 or more monsters on the field: Destroy all face-up monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38411870.lua
  - proche (46 %) : Torrential Tribute → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:101`
  - proche (45 %) : Dark Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:50`
  - proche (33 %) : Remove Trap → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:68`

- **Statue of the Wicked** `65810489L`
  > When this face-down card is destroyed and sent to the Graveyard, Special Summon 1 "Wicked Token" (Fiend-Type/DARK/Level 4/ATK 1000/DEF 1000) on your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c65810489.lua
  - proche (41 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (40 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`
  - proche (40 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:799`

- **Dark Coffin** `1804528L`
  > When this face-down card is destroyed and sent to the Graveyard, your opponent selects and executes 1 of the following effects: ● Discard 1 random card in their hand. ● Select 1 monster on their side of the field and destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1804528.lua
  - proche (35 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:204`
  - proche (35 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:634`
  - proche (34 %) : Smoke Grenade of the Thief → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:116`

- **Trap Dustshoot** `64697231L`
  > Activate only if your opponent has 4 or more cards in their hand. Look at your opponent's hand, select 1 Monster Card in it, and return that card to its owner's Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64697231.lua
  - proche (36 %) : Confiscation → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:677`
  - proche (36 %) : The Forceful Sentry → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:701`
  - proche (33 %) : Hane-Hane → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:123`

- **Pyro Clock of Destiny** `1082946L`
  > Move the turn count forward by 1 turn. The turn in which this card is activated continues as normal.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1082946.lua
  - proche (33 %) : Snake Fang → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:672`

- **Reckless Greed** `37576645L`
  > Draw 2 cards and skip your next 2 Draw Phases.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37576645.lua
  - proche (38 %) : Pot of Greed → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:40`
  - proche (33 %) : Time Seal → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:293`
  - proche (30 %) : Solomon's Lawbook → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:296`

- **Pharaoh's Treasure** `63571750L`
  > Shuffle this card face-up into your Deck. If you draw this face-up card that was added to the Deck by this effect: Send it to the GY, then target 1 card in your GY, except this card; add that target to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63571750.lua
  - proche (36 %) : Monster Recovery → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:405`
  - proche (33 %) : Freed the Matchless General → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:725`
  - proche (32 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:242`

- **Curse of Aging** `41398771L`
  > Discard 1 card from your hand. Decrease the ATK and DEF of all monsters on your opponent's side of the field by 500 points until the end of the turn this card is activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41398771.lua
  - proche (47 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:407`
  - proche (46 %) : Flash Assailant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:744`
  - proche (42 %) : Shield & Sword → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:423`

- **Raigeki Break** `4178474L`
  > Discard 1 card, then target 1 card on the field; destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4178474.lua
  - proche (89 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:324`
  - proche (50 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:121`
  - proche (45 %) : Mystical Space Typhoon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:778`

- **Disturbance Strategy** `77561728L`
  > Your opponent shuffles their entire hand into the Deck, then draws the same number of cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77561728.lua
  - proche (39 %) : Fiber Jar → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:642`
  - proche (25 %) : Lady Assailant of Flames → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:146`
  - proche (25 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:242`

- **Rite of Spirit** `30450531L`
  > Target 1 "Gravekeeper's" monster in your GY; Special Summon that target. This card's activation and effect are unaffected by "Necrovalley".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c30450531.lua
  - proche (30 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:368`
  - proche (30 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:383`
  - proche (29 %) : Monster Reborn → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:74`

- **Non Aggression Area** `76848240L`
  > You can only activate this card during your Standby Phase. Discard 1 card from your hand. Your opponent cannot Normal Summon, Set and/or Special Summon during his/her next turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76848240.lua
  - proche (40 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:350`
  - proche (40 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`
  - proche (40 %) : Cold Wave → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:692`

- **D. Tribe** `2833249L`
  > All monsters on your side of the field are treated as Dragon-Type until the End Phase of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2833249.lua
  - proche (41 %) : Dragon Manipulator → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:635`
  - proche (36 %) : Shield & Sword → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:423`
  - proche (36 %) : Spirit Elimination → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:661`

- **Rope of Life** `93382620L`
  > When a monster(s) is destroyed by battle and sent to your GY: Discard your entire hand (min.1), then target 1 of those monsters; Special Summon it, and if you do, it gains 800 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93382620.lua
  - proche (36 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:800`
  - proche (36 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (35 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`
