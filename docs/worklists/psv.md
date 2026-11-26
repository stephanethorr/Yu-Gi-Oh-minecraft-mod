# Scripts à écrire : PSV

79 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (5)

- **Inspection** `16227556L`
  > During your opponent's Standby Phase, you can pay 500 Life Points to randomly select 1 card in your opponent's hand and look at it.
  - proche (58 %) : Confiscation → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:673`
  - proche (36 %) : Blast Juggler → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:374`
  - proche (32 %) : Tremendous Fire → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:65`

- **Prohibition** `43711255L`
  > Activate by declaring 1 card name. Cards with that name, and their effects, cannot be used. Cards already on the field are not affected (including face-down cards).
  - proche (25 %) : Sangan → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:135`

- **Burning Land** `24294108L`
  > When this card is activated: If there are any Field Spell Cards on the field, destroy them. During each player's Standby Phase: The turn player takes 500 damage.
  - proche (28 %) : Mushroom Man #2 → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:391`
  - proche (26 %) : Hiro's Shadow Scout → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:410`
  - proche (25 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:261`

- **Ground Collapse** `90502999L`
  > Select 2 Main Monster Zones on the field. Neither player can use the selected zones. You cannot select a zone that is occupied by a Monster Card.
  - proche (25 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:90`

- **Insect Barrier** `23615409L`
  > Insect-Type monsters your opponent controls cannot declare an attack.
  - proche (36 %) : Raigeki → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:53`

## Magies EQUIP (3)

- **7 Completed** `86198326L`
  > Activate this card by choosing ATK or DEF; equip only to a Machine monster. It gains 700 ATK or DEF, depending on the choice.
  - proche (53 %) : Machine Conversion Factory → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:103`
  - proche (47 %) : Violet Crystal → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:109`
  - proche (44 %) : Legendary Sword → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:102`

- **Premature Burial** `70828912L`
  > Activate this card by paying 800 LP, then target 1 monster in your Graveyard; Special Summon that target in Attack Position and equip it with this card. When this card is destroyed, destroy the equipped monster.
  - proche (47 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:796`
  - proche (45 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:656`
  - proche (45 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:795`

- **Fairy Meteor Crush** `97687912L`
  > If the equipped monster attacks a Defense Position monster, inflict piercing battle damage to your opponent.
  - proche (32 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:632`
  - proche (31 %) : Cannon Soldier → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:185`
  - proche (31 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:42`

## Magies NORMAL (7)

- **Nobleman of Crossout** `71044499L`
  > Target 1 face-down monster on the field; destroy that target, and if you do, banish it, then, if it was a Flip monster, each player reveals their Main Deck, then banishes all cards from it with that monster's name.
  - proche (26 %) : Cyber Jar → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:58`
  - proche (26 %) : Spear Cretin → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:84`
  - proche (25 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:121`

- **Nobleman of Extermination** `17449108L`
  > Select, destroy, and remove from play 1 face-down Spell or Trap Card. If it was a Trap Card, both players must remove from play all copies of that card from their Decks.
  - proche (30 %) : Remove Trap → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:68`

- **The Shallow Grave** `43434803L`
  > Each player targets 1 monster in their own GY; each player Special Summons the target from their GY in face-down Defense Position.
  - proche (46 %) : Spear Cretin → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:84`
  - proche (30 %) : Darkness Approaches → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:704`
  - proche (27 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:74`

- **Cold Wave** `60682203L`
  > This card can only be activated at the start of Main Phase 1. Until your next turn, you and your opponent cannot play or Set any Spell or Trap Cards.
  - proche (33 %) : Curse of Fiend → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:314`
  - proche (27 %) : Dark Zebra → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:326`
  - proche (26 %) : Fake Trap → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:507`

- **Rain of Mercy** `66719324L`
  > Increases the Life Points of both players by 1000 points.
  - proche (33 %) : Red Medicine → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:46`
  - proche (33 %) : Goblin's Secret Remedy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:45`
  - proche (27 %) : Sparks → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:43`

- **Insect Imitation** `96965364L`
  > Tribute 1 monster. Special Summon 1 Insect-Type monster from your Deck whose Level is 1 higher than the Tributed monster's.
  - proche (32 %) : Magical Labyrinth → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:435`
  - proche (32 %) : Elegant Egotist → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:448`
  - proche (29 %) : Black Illusion Ritual → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:570`

- **Dimensionhole** `22959079L`
  > Select 1 monster on your side of the field and remove it from play until your next Standby Phase. While the monster is removed from play, the Monster Card Zone of the selected monster cannot be used.
  - proche (42 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:90`
  - proche (34 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:421`
  - proche (30 %) : Stop Defense → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:83`

## Magies QUICK_PLAY (2)

- **Limiter Removal** `23171610L`
  > Double the ATK of all Machine monsters you currently control, until the end of this turn. During the End Phase of this turn, destroy those monsters.
  - proche (42 %) : Karate Man → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:397`
  - proche (39 %) : Shield & Sword → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:424`
  - proche (29 %) : Jigen Bakudan → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:343`

- **Monster Recovery** `93108433L`
  > Target 1 monster you control that is owned by you; if that monster is still on the field, shuffle it and your entire hand into the Deck, also, after that, draw cards equal to the number of cards you shuffled from your hand into the Deck by this effect. (You cannot activate this card if you have a card in your hand that is owned by your opponent.)
  - proche (33 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:238`
  - proche (33 %) : Sangan → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:135`
  - proche (31 %) : Witch of the Black Forest → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:138`

## Monstres FLIP (6)

- **Parasite Paracide** `27911549L` — Niv. 2, EARTH INSECT, 500/300
  > FLIP: Put this card face-up in your opponent's Deck and shuffle it. When your opponent draws this card, it is Special Summoned to their side of the field in face-up Defense Position, and inflicts 1000 damage to them. Then, while this card is face-up on the field, all monsters your opponent controls become Insect-Type monsters.
  - proche (30 %) : Giant Germ → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:379`
  - proche (29 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:98`
  - proche (28 %) : Dream Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:159`

- **Morphing Jar #2** `79106360L` — Niv. 3, EARTH ROCK, 800/700
  > FLIP: Shuffle all monsters on the field into the Deck. Then, each player excavates cards from the top of their Deck, until they excavate the same number of monsters they shuffled into their Main Deck. Special Summon all excavated Level 4 or lower monsters in face-down Defense Position, also send the remaining cards to the Graveyard.
  - proche (43 %) : Cyber Jar → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:58`
  - proche (27 %) : Spear Cretin → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:84`

- **Bubonic Vermin** `6104968L` — Niv. 3, EARTH BEAST, 900/600
  > FLIP: You can Special Summon 1 "Bubonic Vermin" from your Deck in face-down Defense Position. Then shuffle your Deck.
  - proche (39 %) : Nimble Momonga → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:379`
  - proche (32 %) : Giant Germ → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:379`
  - proche (32 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:794`

- **Bite Shoes** `50122883L` — Niv. 2, DARK FIEND, 500/300
  > FLIP: Change the battle position of 1 face-up monster on the field.
  - proche (45 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:121`
  - proche (38 %) : Stop Defense → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:83`
  - proche (33 %) : Hane-Hane → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:123`

- **Bombardment Beetle** `57409948L` — Niv. 2, WIND INSECT, 400/900
  > FLIP: Pick up and see 1 face-down Defense Position Monster Card on your opponent's side of the field. If it is an Effect Monster, destroy it (its Flip Effect is not activated), and if the card is not, return it to its original position.
  - proche (45 %) : Reaper of the Cards → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:132`
  - proche (38 %) : Stop Defense → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:83`
  - proche (38 %) : Armed Ninja → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:127`

- **4-Starred Ladybug of Doom** `83994646L` — Niv. 3, WIND INSECT, 800/1200
  > FLIP: Destroy all Level 4 monsters your opponent controls.
  - proche (67 %) : Raigeki → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:53`
  - proche (40 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:150`
  - proche (33 %) : Boar Soldier → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:748`

## Monstres à effet (14)

- **Jinzo** `77585513L` — Niv. 6, DARK MACHINE, 2400/1500
  > Trap Cards, and their effects on the field, cannot be activated. Negate all Trap effects on the field.
  - proche (46 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:70`
  - proche (43 %) : Giant Trunade → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:779`
  - proche (28 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:267`

- **Kiseitai** `4266839L` — Niv. 2, DARK FIEND, 300/800
  > When your opponent's monster attacks this card in face-down Defense Position, this card becomes an Equip Spell Card equipped to the attacking monster (No damage calculation is conducted). During each of your opponent's Standby Phases, increase your Life Points by half of the ATK of the monster equipped with this card.
  - proche (32 %) : Snatch Steal → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:256`
  - proche (31 %) : Germ Infection → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:307`
  - proche (30 %) : Mushroom Man #2 → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:391`

- **Buster Blader** `78193831L` — Niv. 7, EARTH WARRIOR, 2600/2300
  > Gains 500 ATK for each Dragon monster your opponent controls or is in their GY.
  - proche (50 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:284`
  - proche (38 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:287`
  - proche (36 %) : Share the Pain → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:338`

- **The Legendary Fisherman** `3643300L` — Niv. 5, WATER WARRIOR, 1850/1600
  > While "Umi" is on the field, this card is unaffected by Spell effects and cannot be targeted for attacks, but does not prevent your opponent from attacking you directly.
  - proche (26 %) : Toon Mermaid → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:533`
  - proche (25 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:98`
  - proche (25 %) : Blue-Eyes Toon Dragon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:536`

- **Sword Hunter** `51345461L` — Niv. 7, EARTH WARRIOR, 2450/1700
  > At the end of the Battle Phase, if this card destroyed a monster(s) by battle and sent it to the Graveyard this Battle Phase: Equip all those monsters from the Graveyard to this card as an Equip Spell Card(s) with this effect. ● The equipped monster gains 200 ATK.
  - proche (41 %) : Horn of the Unicorn → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:636`
  - proche (38 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:796`
  - proche (38 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:632`

- **Drill Bug** `88733579L` — Niv. 2, EARTH INSECT, 1100/200
  > When this card inflicts Battle Damage to your opponent's Life Points, you can select 1 "Parasite Paracide" card from your Deck, shuffle the Deck, and place "Parasite Paracide" on top of the Deck.
  - proche (54 %) : Masked Sorcerer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:119`
  - proche (41 %) : White Magical Hat → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:117`
  - proche (39 %) : Malevolent Nuzzler → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:640`

- **Deepsea Warrior** `24128274L` — Niv. 5, WATER WARRIOR, 1600/1800
  > As long as "Umi" is face-up on the field, this card is unaffected by any Spell Cards.
  - proche (27 %) : Star Boy → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:57`
  - proche (27 %) : Milus Radiant → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:58`
  - proche (27 %) : Bladefly → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:60`

- **Invitation to a Dark Sleep** `52675689L` — Niv. 5, DARK SPELLCASTER, 1500/1800
  > When this monster is summoned (excluding Special Summon), select 1 of your opponent's monsters. As long as this card remains face-up on the field, the selected monster cannot attack.
  - proche (34 %) : Crass Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:151`
  - proche (33 %) : Ameba → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:251`
  - proche (32 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:794`

- **Hayabusa Knight** `21015833L` — Niv. 3, EARTH WARRIOR, 1000/700
  > This card can make a second attack during each Battle Phase.

- **Vampire Baby** `56387350L` — Niv. 3, DARK ZOMBIE, 700/1000
  > At the end of the Battle Phase, if this card destroyed a monster by battle and sent it to the Graveyard this turn: You can Special Summon that monster to your side of the field.
  - proche (47 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:796`
  - proche (45 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:656`
  - proche (45 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:795`

- **Mad Sword Beast** `79870141L` — Niv. 4, EARTH DINOSAUR, 1400/1200
  > If this card attacks a Defense Position monster, inflict piercing battle damage.
  - proche (28 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:290`
  - proche (27 %) : Kuriboh → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:230`
  - proche (25 %) : Tainted Wisdom → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:166`

- **Goblin Attack Force** `78658564L` — Niv. 4, EARTH WARRIOR, 2300/0
  > If this card attacks, it is changed to Defense Position at the end of the Battle Phase, and its battle position cannot be changed until the End Phase of your next turn.
  - proche (40 %) : Dark Zebra → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:326`
  - proche (32 %) : Curse of Fiend → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:314`
  - proche (29 %) : Tainted Wisdom → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:166`

- **The Fiend Megacyber** `66362965L` — Niv. 6, DARK WARRIOR, 2200/1200
  > If your opponent controls at least 2 more monsters than you do, you can Special Summon this card (from your hand).
  - proche (38 %) : Thunder Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:220`
  - proche (35 %) : Boar Soldier → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:748`
  - proche (35 %) : Black Illusion Ritual → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:570`

- **Gearfried the Iron Knight** `423705L` — Niv. 4, EARTH WARRIOR, 1800/1600
  > If either player equips an Equip Card(s) to this card: Destroy that Equip Card(s).

## Pièges CONTINUOUS (16)

- **The Eye of Truth** `34694160L`
  > Your opponent must keep their hand revealed. Once per turn, during your opponent's Standby Phase, if they have a Spell(s) in their hand: They gain 1000 LP if they have a Spell(s) in their hand at resolution.
  - proche (26 %) : Messenger of Peace → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:721`
  - proche (25 %) : Snatch Steal → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:256`

- **Call of the Haunted** `97077563L`
  > Activate this card by targeting 1 monster in your GY; Special Summon that target in Attack Position. When this card leaves the field, destroy that monster. When that monster is destroyed, destroy this card.
  - proche (52 %) : Spellbinding Circle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:296`
  - proche (39 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:796`
  - proche (39 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:794`

- **Mirror Wall** `22359980L`
  > Each of your opponent's monsters that conducted an attack while this card was face-up on the field has its ATK halved as long as this card remains on the field. During each of your Standby Phases, pay 2000 LP or destroy this card.
  - proche (35 %) : Castle of Dark Illusions → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:436`
  - proche (32 %) : Messenger of Peace → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:721`
  - proche (30 %) : Star Boy → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:57`

- **Appropriate** `48539234L`
  > Activate only when your opponent draws a card(s) outside of either Draw Phase. After that, each time your opponent draws a card(s) outside of either Draw Phase, immediately draw 2 cards.
  - proche (32 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`
  - proche (26 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:238`
  - proche (25 %) : Upstart Goblin → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:769`

- **Forced Requisition** `74923978L`
  > You can activate this card when you discard from your hand. After that, each time you discard from your hand, your opponent must also discard the same number of cards from his/her hand.
  - proche (33 %) : Yado Karu → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:169`
  - proche (30 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:238`
  - proche (29 %) : Thunder Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:220`

- **DNA Surgery** `74701381L`
  > Activate this card by declaring 1 Monster Type. All face-up monsters on the field become that Type.
  - proche (35 %) : Star Boy → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:57`
  - proche (35 %) : Milus Radiant → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:58`
  - proche (35 %) : Bladefly → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:60`

- **The Regulation of Tribe** `296499L`
  > Declare 1 Type of monster. Monsters of the declared Type cannot attack. Tribute 1 monster from your side of the field during each of your Standby Phases. If you do not, this card is destroyed.
  - proche (32 %) : Crass Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:151`
  - proche (31 %) : Messenger of Peace → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:721`
  - proche (31 %) : Castle of Dark Illusions → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:436`

- **Light of Intervention** `62867251L`
  > While this card is on the field, Monster Cards cannot be Set or flipped face-down. If a Monster Card would be Set, it must be Normal Summoned in face-up Defense Position.
  - proche (26 %) : Spear Cretin → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:84`

- **Respect Play** `8951260L`
  > During their respective turns, each player must show their opponent their hand.

- **Minor Goblin Official** `1918087L`
  > You can only activate this card when your opponent's Life Points are 3000 or less. Inflict 500 points of damage to your opponent's Life Points during each of his/her Standby Phases.
  - proche (38 %) : White Magical Hat → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:117`
  - proche (36 %) : Ameba → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:251`
  - proche (36 %) : Mushroom Man #2 → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:391`

- **Solemn Wishes** `35346968L`
  > Increase your Life Points by 500 points each time you draw a card (or cards).
  - proche (45 %) : Red Medicine → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:46`
  - proche (45 %) : Goblin's Secret Remedy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:45`
  - proche (35 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:144`

- **Skull Invitation** `98139712L`
  > Each time a card(s) is sent to the Graveyard, inflict 300 damage to its owner for each card sent.
  - proche (33 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:98`
  - proche (32 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:632`
  - proche (29 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:284`

- **Infinite Dismissal** `54109233L`
  > Level 3 or lower monsters are destroyed during the End Phase of the turn that they are Normal Summoned or Flip Summoned.

- **Gravity Bind** `85742772L`
  > Level 4 or higher monsters cannot attack.

- **Type Zero Magic Crusher** `21237481L`
  > Discard 1 Spell Card from your hand to inflict 500 points of damage to your opponent's Life Points.
  - proche (58 %) : Sparks → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:43`
  - proche (58 %) : Final Flame → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:44`
  - proche (54 %) : Tremendous Fire → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:65`

- **Imperial Order** `61740673L`
  > Negate all Spell effects on the field. Once per turn, during the Standby Phase, you must pay 700 LP (this is not optional), or this card is destroyed.
  - proche (33 %) : Messenger of Peace → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:721`
  - proche (31 %) : Karate Man → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:397`
  - proche (30 %) : Pumpking the King of Ghosts → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:493`

## Pièges COUNTER (1)

- **Magic Drain** `59344077L`
  > When your opponent activates a Spell Card: They can discard 1 Spell Card to negate this card's effect, otherwise negate the activation of their Spell Card, and if you do, destroy it.
  - proche (50 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:261`
  - proche (38 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:267`
  - proche (33 %) : Solemn Judgment → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:252`

## Pièges NORMAL (25)

- **Lightforce Sword** `49587034L`
  > Banish 1 random card from your opponent's hand, face-down. During your opponent's 4th Standby Phase after this card's activation, return that card to their hand.
  - proche (26 %) : Crass Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:151`

- **Chain Destruction** `1248895L`
  > When a monster(s) with 2000 or less ATK is Summoned: Target 1 of them; destroy all cards with that name in its controller's hand and Main Deck.
  - proche (31 %) : Trap Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:142`
  - proche (27 %) : Horn of Heaven → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:272`

- **Time Seal** `35316708L`
  > Skip the Draw Phase of your opponent's next turn.

- **Graverobber** `61705417L`
  > Select 1 Spell Card from your opponent's Graveyard. You can use it as your hand until the end of the turn. If you use it, you take 2000 points of damage.
  - proche (36 %) : Minar → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:241`
  - proche (35 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:90`
  - proche (30 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:144`

- **Gift of The Mystical Elf** `98299011L`
  > Increase your Life Points by 300 points for each monster on the field.
  - proche (50 %) : Red Medicine → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:46`
  - proche (50 %) : Goblin's Secret Remedy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:45`
  - proche (37 %) : The Little Swordsman of Aile → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:189`

- **Dust Tornado** `60082869L`
  > Target 1 Spell/Trap your opponent controls; destroy that target, then you can Set 1 Spell/Trap from your hand.
  - proche (35 %) : Mask of Darkness → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:93`
  - proche (35 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:88`
  - proche (35 %) : Mystical Space Typhoon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:774`

- **Solomon's Lawbook** `23471572L`
  > Skip your next Standby Phase.

- **Earthshaker** `60866277L`
  > Select 2 Monster Card Attributes. Your opponent then selects 1 of the 2 Attributes and destroys all face-up monsters with that Attribute on the field.
  - proche (33 %) : Remove Trap → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:68`
  - proche (30 %) : Painful Choice → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:452`
  - proche (29 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:408`

- **Enchanted Javelin** `96355986L`
  > Select 1 attacking monster. Gain Life Points equal to its ATK.
  - proche (26 %) : Beast Fangs → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:95`
  - proche (26 %) : Book of Secret Arts → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:96`
  - proche (26 %) : Vile Germs → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:108`

- **Gust** `73079365L`
  > You can activate this card when 1 or more of your Spell Cards are destroyed and sent from the field to the Graveyard by a card effect your opponent controls. Destroy 1 Spell or Trap Card on the field.
  - proche (42 %) : Fake Trap → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:507`
  - proche (38 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:144`
  - proche (38 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:238`

- **Driving Snow** `473469L`
  > You can only activate this card when 1 or more of your Trap Cards are destroyed and sent from the field to the Graveyard by a card effect your opponent controls. Destroy 1 Spell or Trap Card on the field.
  - proche (45 %) : Fake Trap → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:507`
  - proche (37 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:144`
  - proche (37 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:238`

- **Armored Glass** `36868108L`
  > You can only activate this card when a monster is equipped with an Equip Card. Negate the effects of all Equip Cards on the field during the turn this card is activated.
  - proche (36 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:408`
  - proche (33 %) : Sangan → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:135`
  - proche (33 %) : Curse of Fiend → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:314`

- **World Suppression** `12253117L`
  > You can only activate this card when a Field Spell Card is activated. Negate the Field Spell Card during the turn this card is activated.
  - proche (37 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:261`
  - proche (34 %) : Curse of Fiend → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:314`
  - proche (30 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:267`

- **Mystic Probe** `49251811L`
  > You can only activate this card when a Continuous Spell Card is activated. Negate all Continuous Spell Cards during the turn this card is activated.
  - proche (33 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:261`
  - proche (32 %) : Curse of Fiend → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:314`
  - proche (28 %) : Fake Trap → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:507`

- **Metal Detector** `75646520L`
  > You can only activate this card when a Continuous Trap Card is activated. Negate all Continuous Trap Cards during the turn this card is activated.
  - proche (33 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:267`
  - proche (32 %) : Curse of Fiend → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:314`
  - proche (28 %) : Fake Trap → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:507`

- **Numinous Healer** `2130625L`
  > You can only activate this card when you take damage to your Life Points. Increase your Life Points by 1000 points. Also, increase your Life Points by 500 points for each "Numinous Healer" card in your Graveyard.
  - proche (38 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:144`
  - proche (32 %) : Griggle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:253`
  - proche (31 %) : Horn of Light → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:645`

- **Backup Soldier** `36280194L`
  > While there are 5 or more monsters in your Graveyard: Target up to 3 non-Effect Monsters with 1500 or less ATK in your Graveyard; add them to your hand.
  - proche (25 %) : Mask of Darkness → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:93`
  - proche (25 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:88`

- **Major Riot** `9074847L`
  > You can activate this card when 1 or more of your monsters are returned from the field to your hand by your opponent's effect. Return all Monster Cards on the field to your respective hands. Both you and your opponent then Special Summon from your hand the same number of Monster Cards on the field in face-down Defense Position.
  - proche (38 %) : Nimble Momonga → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:379`
  - proche (36 %) : Giant Germ → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:379`
  - proche (35 %) : Crass Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:151`

- **Ceasefire** `36468556L`
  > If a face-down Defense Position monster or an Effect Monster is on the field: Change all face-down Defense Position monsters on the field to face-up Defense Position (Flip monsters' effects are not activated at this time), also inflict 500 damage to your opponent for each Effect Monster on the field.
  - proche (30 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:98`
  - proche (26 %) : Dragon Capture Jar → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:161`
  - proche (26 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:74`

- **Magical Hats** `81210420L`
  > During your opponent's Battle Phase: Choose 2 Spell/Trap Cards from your Deck and 1 monster in your Main Monster Zone. Special Summon them as Normal Monsters (ATK 0/DEF 0) in face-down Defense Position, Set the chosen monster if it is face-up, and shuffle them on the field. The 2 cards chosen from your Deck are destroyed at the end of the Battle Phase, and cannot remain on the field except during this Battle Phase.
  - proche (31 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:794`
  - proche (31 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:656`
  - proche (31 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:795`

- **Michizure** `37580756L`
  > When a monster is sent from the field to your GY, even during the Damage Step: Target 1 monster on the field; destroy it.
  - proche (41 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:632`
  - proche (40 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:121`
  - proche (35 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:325`

- **Gamble** `37313786L`
  > You can only activate this card when your opponent's hand is 6 or more cards and your hand is 2 or less. Toss a coin and call heads or tails. If you call it right, draw until your hand has 5 cards. If you call it wrong, skip your next turn.
  - proche (29 %) : Jirai Gumo → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:346`
  - proche (26 %) : Blast Juggler → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:374`

- **Attack and Receive** `63689843L`
  > You can only activate this card when you take damage to your Life Points. Inflict 700 points of damage to your opponent's Life Points. Also, inflict 300 points of damage to your opponent's Life Points for each "Attack and Receive" card in your Graveyard.
  - proche (37 %) : Minar → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:241`
  - proche (36 %) : Tremendous Fire → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:65`
  - proche (36 %) : Ameba → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:251`

- **Shift** `59560625L`
  > When your opponent targets exactly 1 monster you control (and no other cards) for an attack, or with a Spell/Trap effect: Target another monster you control that would be an appropriate target; that attack/Spell/Trap now targets the new target.
  - proche (66 %) : Fairy's Hand Mirror → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:120`
  - proche (29 %) : Solemn Judgment → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:252`
  - proche (27 %) : Fake Trap → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:507`

- **Shadow of Eyes** `58621589L`
  > When a monster(s) is Set on your opponent's field: Target 1 of those Set monsters; change that Set monster to face-up Attack Position. (Flip Effects are not activated.)
  - proche (39 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:74`
  - proche (32 %) : Stop Defense → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:83`
  - proche (30 %) : Mirror Force → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:103`
