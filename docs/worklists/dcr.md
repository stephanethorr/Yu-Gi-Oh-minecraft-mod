# Scripts à écrire : DCR

98 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (5)

- **Precious Cards from Beyond** `68304813L`
  > When you Tribute Summon a monster using 2 or more Tributes: Draw 2 cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c68304813.lua
  - proche (33 %) : Horn of Heaven → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:272`
  - proche (28 %) : Card of Safe Return → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:258`
  - proche (27 %) : Pot of Greed → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:41`

- **Morale Boost** `93671934L`
  > Each time a player equips an Equip Spell Card, increase the Life Points of the controller of that Equip Spell Card by 1000 points. Each time an Equip Spell Card is removed from the field, the controller of that Equip Spell Card takes 1000 points of damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93671934.lua
  - proche (41 %) : Mask of Dispel → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:482`
  - proche (38 %) : Fatal Abacus → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:326`
  - proche (32 %) : Spring of Rebirth → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:81`

- **Non-Spellcasting Area** `20065549L`
  > All face-up monsters, except for Effect Monsters, are unaffected by other Spell effects.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c20065549.lua

- **Different Dimension Gate** `56460688L`
  > Activate this card by targeting 1 monster on each side of the field; banish those targets. When this card is destroyed and sent to the Graveyard: Return those banished monsters to the field in the same battle positions they were in.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56460688.lua
  - proche (35 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:205`
  - proche (34 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`
  - proche (34 %) : Kryuel → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:576`

- **Archfiend's Oath** `22796548L`
  > Once per turn: You can pay 500 Life Points, then declare 1 card name; excavate the top card of your Deck, and if it is the declared card, add it to your hand. Otherwise, send it to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c22796548.lua
  - proche (41 %) : Senri Eye → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1224`
  - proche (36 %) : Dark Designator → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1177`
  - proche (35 %) : Gather Your Mind → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:71`

## Magies EQUIP (9)

- **Butterfly Dagger - Elma** `69243953L`
  > The equipped monster gains 300 ATK. When this card is destroyed and sent to the Graveyard while equipped: You can return this card to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69243953.lua
  - proche (57 %) : Horn of the Unicorn → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:641`
  - proche (52 %) : Malevolent Nuzzler → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:645`
  - proche (46 %) : Axe of Despair → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:655`

- **Shooting Star Bow - Ceal** `95638658L`
  > The equipped monster loses 1000 ATK, but it can attack your opponent directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c95638658.lua
  - proche (47 %) : Zombyra the Dark → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:265`
  - proche (41 %) : Stim-Pack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:301`
  - proche (32 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:637`

- **Gravity Axe - Grarl** `32022366L`
  > The equipped monster gains 500 ATK. Monsters your opponent controls cannot change their battle positions.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32022366.lua
  - proche (44 %) : Buster Blader → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:70`
  - proche (35 %) : Stim-Pack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:301`
  - proche (33 %) : Zombyra the Dark → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:265`

- **Wicked-Breaking Flamberge - Baou** `68427465L`
  > Send 1 card from your hand to the GY, then target 1 monster on the field; equip this card to that target. It gains 500 ATK. Negate the effects of opponent's monsters destroyed by battle with the equipped monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c68427465.lua
  - proche (43 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:450`
  - proche (42 %) : Sword Hunter → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:466`
  - proche (38 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:369`

- **Rod of Silence - Kay'est** `95515060L`
  > The equipped monster gains 500 DEF. Negate other Spell effects that target the equipped monster, and if you do, destroy that Spell Card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c95515060.lua
  - proche (50 %) : Frontier Wiseman → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:776`
  - proche (48 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:282`
  - proche (48 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:100`

- **Twin Swords of Flashing Light - Tryce** `21900719L`
  > Send 1 card from your hand to the Graveyard; equip this card to a monster. It loses 500 ATK, but it can make a second attack during each Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c21900719.lua
  - proche (50 %) : Gray Wing → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:845`
  - proche (45 %) : Hayabusa Knight → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:159`
  - proche (38 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:334`

- **Rod of the Mind's Eye** `94793422L`
  > If a monster equipped with this card inflicts Battle Damage to your opponent, the damage becomes 1000 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94793422.lua
  - proche (47 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:122`
  - proche (45 %) : Airknight Parshath → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:917`
  - proche (44 %) : Demotion → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1238`

- **Falling Down** `32919136L`
  > Activate this card by targeting an opponent's monster; equip this card to it. Take control of it. Destroy this card unless you control an "Archfiend" card. During each of your opponent's Standby Phases: You take 800 damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32919136.lua
  - proche (40 %) : Minor Goblin Official → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:210`
  - proche (38 %) : Snatch Steal → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:261`
  - proche (37 %) : The Unfriendly Amazon → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:126`

- **Cestus of Dagla** `28106077L`
  > Equip only to a Fairy-Type monster. It gains 500 ATK. If it inflicts battle damage to your opponent: Gain LP equal to the damage inflicted.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28106077.lua
  - proche (33 %) : Mystical Moon → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:105`
  - proche (32 %) : Lightning Blade → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:93`
  - proche (32 %) : Legendary Sword → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:103`

## Magies FIELD (1)

- **Pandemonium** `94585852L`
  > Neither player has to pay Life Points during the Standby Phase for "Archfiend" monsters. Each time a player's "Archfiend" monster(s) is destroyed and sent to the Graveyard, except by battle, that player can add 1 "Archfiend" monster from their Deck to their hand that is a lower Level than the destroyed card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94585852.lua
  - proche (33 %) : Revival Jam → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:200`
  - proche (31 %) : Ante → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1311`
  - proche (31 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:205`

## Magies NORMAL (9)

- **Contract with Exodia** `33244944L`
  > If you have all 5 of "Exodia the Forbidden One", "Right Arm of the Forbidden One", "Left Arm of the Forbidden One", "Right Leg of the Forbidden One", and "Left Leg of the Forbidden One" in your Graveyard: Special Summon 1 "Exodia Necross" from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c33244944.lua
  - proche (48 %) : Exodia the Forbidden One → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:191`
  - proche (33 %) : Jowgen the Spiritualist → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:409`
  - proche (28 %) : Elegant Egotist → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:449`

- **Fairy of the Spring** `20188127L`
  > Target 1 Equip Spell Card in your Graveyard; add that target to your hand. That Equip Spell Card cannot be activated this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c20188127.lua
  - proche (47 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:89`
  - proche (41 %) : The Warrior Returning Alive → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:144`
  - proche (38 %) : Mask of Darkness → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:94`

- **Token Thanksgiving** `57182235L`
  > Destroy all tokens on the field. Increase your Life Points by the number of tokens destroyed x 800 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c57182235.lua
  - proche (47 %) : Hysteric Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:139`
  - proche (47 %) : Gift of The Mystical Elf → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:76`
  - proche (42 %) : Red Medicine → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:47`

- **Cost Down** `23265313L`
  > Discard 1 card; for the rest of this turn, reduce the Levels of all monsters in your hand by 2 (even after they are Summoned).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23265313.lua
  - proche (32 %) : Curse of Aging → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:963`
  - proche (30 %) : Spiritual Energy Settle Machine → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:579`
  - proche (30 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:205`

- **Spell Reproduction** `29228529L`
  > Send 2 Spells from your hand to the GY, then target 1 Spell in your GY; add it to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29228529.lua
  - proche (46 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:89`
  - proche (46 %) : Terraforming → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1244`
  - proche (37 %) : Dust Tornado → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:355`

- **Dragged Down into the Grave** `16435215L`
  > Both players reveal their hands, each chooses 1 card from their opponent's hand, then you discard the chosen cards from both players' hands, then both players draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16435215.lua
  - proche (29 %) : Helping Robo for Combat → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:772`
  - proche (27 %) : Fiber Jar → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:643`
  - proche (26 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:332`

- **Checkmate** `69313735L`
  > Tribute 1 Archfiend monster on your side of the field. During this turn, 1 "Terrorking Archfiend" on your side of the field can attack your opponent's Life Points directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69313735.lua
  - proche (57 %) : Nightmare Horse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:288`
  - proche (56 %) : Secret Pass to the Treasures → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1161`
  - proche (50 %) : Mass Driver → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1216`

- **Final Countdown** `95308449L`
  > Pay 2000 Life Points. After 20 turns have passed (counting the turn you activate this card as the 1st turn), you win the Duel.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c95308449.lua
  - proche (26 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:145`
  - proche (25 %) : Exodia the Forbidden One → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:191`
  - proche (25 %) : Horn of Light → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:650`

- **Mustering of the Dark Scorpions** `68191243L`
  > If you control a face-up "Don Zaloog": You can Special Summon any number of "Dark Scorpion" monsters from your hand, but only 1 copy of each.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c68191243.lua
  - proche (32 %) : The Fiend Megacyber → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:426`
  - proche (31 %) : Call of the Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1062`
  - proche (29 %) : Amazoness Tiger → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:621`

## Magies QUICK_PLAY (1)

- **A Deal with Dark Ruler** `6850209L`
  > (This card is always treated as an "Archfiend" card.) If a Level 8 or higher monster under your control was sent to the Graveyard this turn: Special Summon 1 "Berserk Dragon" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6850209.lua
  - proche (39 %) : Troop Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:857`
  - proche (38 %) : Axe of Despair → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:655`
  - proche (33 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:870`

## Magies RITUAL (4)

- **Shinato's Ark** `60365591L`
  > This card is used to Ritual Summon "Shinato, King of a Higher Plane". You must also Tribute monsters whose total Levels equal 8 or more from the field or your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c60365591.lua
  - proche (78 %) : Curse of the Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (71 %) : White Dragon Ritual → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1438`
  - proche (69 %) : Commencement Dance → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:576`

- **Incandescent Ordeal** `33031674L`
  > This card is used to Ritual Summon "Legendary Flame Lord". You must also Tribute monsters whose total Levels equal 7 or more from the field or your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c33031674.lua
  - proche (81 %) : Curse of the Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (74 %) : White Dragon Ritual → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1438`
  - proche (71 %) : Commencement Dance → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:576`

- **Contract with the Abyss** `69035382L`
  > This card can be used to Ritual Summon any DARK Ritual Monster. You must also Tribute monsters from your hand or field whose total Levels exactly equal the Level of the Ritual Monster you Ritual Summon.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69035382.lua
  - proche (66 %) : Curse of the Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (63 %) : Commencement Dance → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:576`
  - proche (63 %) : Hamburger Recipe → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:577`

- **Contract with the Dark Master** `96420087L`
  > This card is used to Ritual Summon "Dark Master - Zorc". You must also Tribute monsters from your hand or field whose total Levels equal 8 or more.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c96420087.lua
  - proche (77 %) : Curse of the Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (77 %) : White Dragon Ritual → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1438`
  - proche (68 %) : Commencement Dance → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:576`

## Monstres FLIP (3)

- **Arsenal Summoner** `85489096L` — Niv. 4, WIND SPELLCASTER, 1600/1600
  > FLIP: Add 1 "Guardian" card from your Deck to your hand, except "Celtic Guardian", "Winged Dragon, Guardian of the Fortress #1", "Winged Dragon, Guardian of the Fortress #2", "Guardian of the Labyrinth", or "The Reliable Guardian".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c85489096.lua
  - proche (36 %) : Thunder Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:220`
  - proche (32 %) : An Owl of Luck → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:514`
  - proche (32 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`

- **Des Feral Imp** `81985784L` — Niv. 4, DARK REPTILE, 1600/1800
  > FLIP: Target 1 card in your Graveyard; shuffle that target into the Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81985784.lua
  - proche (47 %) : Hidden Spellbook → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1094`
  - proche (39 %) : Pharaoh's Treasure → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:944`
  - proche (38 %) : Gravekeeper's Guard → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:503`

- **Iron Blacksmith Kotetsu** `73431236L` — Niv. 2, FIRE BEAST_WARRIOR, 500/500
  > FLIP: Add 1 Equip Spell from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73431236.lua
  - proche (70 %) : Terraforming → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1244`
  - proche (55 %) : Magician of Faith → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:89`
  - proche (50 %) : Emblem of Dragon Destroyer → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1387`

## Monstres Rituels (3)

- **Shinato, King of a Higher Plane** `86327225L` — Niv. 8, LIGHT FAIRY, 3300/3000
  > This card can only be Ritual Summoned with the Ritual Spell Card, "Shinato's Ark". You must also Tribute monsters whose total Levels equal 8 or more from the field or your hand. When this card destroys a Defense Position monster and sends it to the Graveyard as a result of battle, inflict damage to your opponent's Life Points equal to the original ATK of the destroyed monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c86327225.lua
  - proche (50 %) : Hungry Burger → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:577`
  - proche (49 %) : Performance of Sword → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:576`
  - proche (49 %) : Crab Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:578`

- **Legendary Flame Lord** `60258960L` — Niv. 7, FIRE SPELLCASTER, 2400/2000
  > This card can only be Ritual Summoned with the Ritual Spell Card, "Incandescent Ordeal". You must also Tribute monsters whose total Levels equal 7 or more from the field or your hand. Each time you or your opponent activates 1 Spell Card, put 1 Spell Counter on this card. Remove 3 Spell Counters from this card to destroy all monsters on the field except this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c60258960.lua
  - proche (55 %) : Hungry Burger → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:577`
  - proche (53 %) : Performance of Sword → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:576`
  - proche (53 %) : Crab Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:578`

- **Dark Master - Zorc** `97642679L` — Niv. 8, DARK FIEND, 2700/1500
  > You can Ritual Summon this card with "Contract with the Dark Master". Once per turn: You can roll a six-sided die, then destroy all monsters your opponent controls if you roll 1 or 2, destroy 1 monster your opponent controls if you roll 3, 4 or 5, or destroy all monsters you control if you roll 6.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c97642679.lua
  - proche (36 %) : Blind Destruction → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:561`
  - proche (35 %) : Roulette Barrel → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:787`
  - proche (34 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:635`

## Monstres à effet (45)

- **Vampire Lord** `53839837L` — Niv. 5, DARK ZOMBIE, 2000/1500
  > If this card inflicts battle damage to your opponent: Declare 1 type of card (Monster, Spell, or Trap); your opponent sends 1 card of that type from their Deck to the GY. Once per turn, during your next Standby Phase after this card in your possession was destroyed and sent to your GY by an opponent's card effect: Special Summon this card from the GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53839837.lua
  - proche (40 %) : Ominous Fortunetelling → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:390`
  - proche (37 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:703`
  - proche (37 %) : Burning Beast → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:128`

- **Guardian Elma** `74367458L` — Niv. 3, WIND FAIRY, 1300/1200
  > Cannot be Summoned unless you control a face-up "Butterfly Dagger - Elma". When this card is Normal or Special Summoned: You can target 1 appropriate Equip Spell Card in your Graveyard; equip that target to this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74367458.lua
  - proche (42 %) : Gravekeeper's Chief → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:101`
  - proche (37 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:988`
  - proche (36 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`

- **Guardian Ceal** `10755153L` — Niv. 4, FIRE PYRO, 1700/1400
  > Cannot be Summoned unless you control a face-up "Shooting Star Bow - Ceal". You can send 1 Equip Spell Card you control that is equipped to this card to the Graveyard to target 1 monster your opponent controls; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10755153.lua
  - proche (39 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:450`
  - proche (39 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:635`
  - proche (38 %) : Metalsilver Armor → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1276`

- **Guardian Grarl** `47150851L` — Niv. 5, EARTH DINOSAUR, 2500/1000
  > Cannot be Summoned unless you control a face-up "Gravity Axe - Grarl". If this is the only card in your hand, you can Special Summon it (from your hand).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47150851.lua
  - proche (42 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`
  - proche (38 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:373`
  - proche (38 %) : Gravekeeper's Chief → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:101`

- **Guardian Baou** `73544866L` — Niv. 4, DARK FIEND, 800/400
  > Cannot be Summoned unless you control a face-up "Wicked-Breaking Flamberge - Baou". When this card destroys an opponent's monster by battle and sends it to the Graveyard: It gains 1000 ATK. Negate the effects of monsters destroyed by battle with this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73544866.lua
  - proche (36 %) : Twin-Headed Wolf → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:719`
  - proche (35 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:661`
  - proche (35 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:800`

- **Guardian Kay'est** `9633505L` — Niv. 4, WATER SEA_SERPENT, 1000/1800
  > Cannot be Summoned unless you control a face-up "Rod of Silence - Kay'est". This card is unaffected by Spell effects and cannot be targeted for attacks, but does not prevent your opponent from attacking you directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9633505.lua
  - proche (65 %) : The Legendary Fisherman → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:435`

- **Guardian Tryce** `46037213L` — Niv. 5, LIGHT THUNDER, 1900/1700
  > Cannot be Summoned unless you control a face-up "Twin Swords of Flashing Light - Tryce". When this card is destroyed and sent to the Graveyard: Special Summon the monster from the Graveyard that was used for its Tribute Summon.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46037213.lua
  - proche (38 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:800`
  - proche (35 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:661`
  - proche (35 %) : Mother Grizzly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:802`

- **Cyber Raider** `39978267L` — Niv. 4, DARK MACHINE, 1400/1000
  > If this card is Summoned: Activate 1 of these effects. ● Target 1 Equip Card on the field; destroy that target. ● Target 1 Equip Card on the field; equip that target to this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39978267.lua
  - proche (47 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:780`
  - proche (44 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`
  - proche (41 %) : Dark Jeroid → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:189`

- **Reflect Bounder** `2851070L` — Niv. 4, LIGHT MACHINE, 1700/1000
  > Before damage calculation, if this card is being attacked by an opponent's monster, and was in face-up Attack Position at the start of the Damage Step: Inflict damage to your opponent equal to the attacking monster's ATK. If you do, after damage calculation: Destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2851070.lua
  - proche (41 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:106`
  - proche (36 %) : Destruction Punch → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:555`
  - proche (34 %) : Jigen Bakudan → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:348`

- **Little-Winguard** `90790253L` — Niv. 4, WIND WARRIOR, 1400/1800
  > Once per turn, during your End Phase: You can change the battle position of this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90790253.lua
  - proche (52 %) : Giant Orc → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:572`
  - proche (52 %) : Karate Man → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:402`
  - proche (47 %) : Thunder of Ruler → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:991`

- **Different Dimension Dragon** `50939127L` — Niv. 5, LIGHT DRAGON, 1200/1500
  > This card cannot be destroyed by Spell/Trap effects that do not target it. This card cannot be destroyed by battle with a monster that has 1900 or less ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50939127.lua
  - proche (36 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`
  - proche (36 %) : Heart of Clear Water → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:103`
  - proche (33 %) : Fusion Sword Murasame Blade → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:89`

- **Mirage Knight** `49217579L` — Niv. 8, LIGHT WARRIOR, 2800/2000
  > Cannot be Normal Summoned/Set. Must be Special Summoned by "Dark Flare Knight" and cannot be Special Summoned by other ways. During damage calculation only, this card gains ATK equal to the original ATK of the opponent's monster it is battling. During the End Phase of a turn this card attacked or was attacked: Banish this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49217579.lua
  - proche (34 %) : Spirit of Flames → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:330`
  - proche (33 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:334`
  - proche (30 %) : Fushi No Tori → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1011`

- **Berserk Dragon** `85605684L` — Niv. 8, DARK ZOMBIE, 3500/0
  > Cannot be Normal Summoned/Set. Must be Special Summoned with "A Deal with Dark Ruler" and cannot be Special Summoned by other ways. This card can attack all monsters your opponent controls once each. During each of your End Phases, this card loses 500 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c85605684.lua
  - proche (46 %) : Asura Priest → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1006`
  - proche (40 %) : Soul of Purity and Light → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:326`
  - proche (33 %) : Garuda the Wind Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:351`

- **Exodia Necross** `12600382L` — Niv. 4, DARK SPELLCASTER, 1800/0
  > Cannot be Normal Summoned/Set. Must be Special Summoned with "Contract with Exodia", and cannot be Special Summoned by other ways. Cannot be destroyed by battle or Spell/Trap effect. Once per turn, during your Standby Phase: This card gains 500 ATK. Destroy this card unless all 5 of these cards are in your Graveyard - "Exodia the Forbidden One", "Right Arm of the Forbidden One", "Left Arm of the Forbidden One", "Right Leg of the Forbidden One" and "Left Leg of the Forbidden One".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12600382.lua
  - proche (32 %) : Spirit of Flames → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:330`
  - proche (32 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:169`
  - proche (30 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`

- **Gyaku-Gire Panda** `9817927L` — Niv. 3, EARTH BEAST, 800/1600
  > Increase the ATK of this card by 500 points for each monster on your opponent's side of the field. When this card attacks with an ATK that is higher than the DEF of your opponent's Defense Position monster, inflict the difference as Battle Damage to your opponent's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9817927.lua
  - proche (71 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:309`
  - proche (63 %) : Meteorain → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:998`
  - proche (44 %) : Big Bang Shot → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1286`

- **Blindly Loyal Goblin** `35215622L` — Niv. 4, EARTH WARRIOR, 1800/1500
  > As long as this card remains face-up on the field, control of this card cannot switch.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c35215622.lua
  - proche (44 %) : Gora Turtle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:603`
  - proche (40 %) : Deepsea Warrior → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:431`
  - proche (35 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:166`

- **Despair from the Dark** `71200730L` — Niv. 8, DARK ZOMBIE, 2800/3000
  > If this card is sent from your hand or Deck to your GY by an opponent's card effect: Special Summon this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71200730.lua
  - proche (44 %) : Troop Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:857`
  - proche (40 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:373`
  - proche (37 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`

- **Maju Garzett** `8794435L` — Niv. 7, DARK FIEND, -1/0
  > The ATK of this card becomes equal to the combined original ATK of the 2 monsters you Tributed for the Tribute Summon of this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c8794435.lua
  - proche (31 %) : Curse of the Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (30 %) : Amazoness Paladin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:616`
  - proche (30 %) : Swamp Battleguard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:281`

- **Fear from the Dark** `34193084L` — Niv. 4, DARK ZOMBIE, 1700/1500
  > When this card is sent from your hand or Deck to your Graveyard by an opponent's card effect: Special Summon this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34193084.lua
  - proche (45 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:243`
  - proche (40 %) : Troop Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:857`
  - proche (40 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`

- **Dark Scorpion - Chick the Yellow** `61587183L` — Niv. 3, DARK WARRIOR, 1000/1000
  > When this card inflicts Battle Damage to your opponent, you can activate 1 of these effects: ● Target 1 card on the field; return that target to the hand. ● Look at the top card of their Deck, then return it to the top or bottom of the Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c61587183.lua
  - proche (66 %) : Dark Scorpion - Cliff the Trap Remover → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:712`
  - proche (61 %) : Don Zaloog → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:170`
  - proche (41 %) : Mystical Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:252`

- **D.D. Warrior Lady** `7572887L` — Niv. 4, LIGHT WARRIOR, 1500/1600
  > After damage calculation, when this card battles an opponent's monster: You can banish that monster, also banish this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7572887.lua
  - proche (39 %) : Kuriboh → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:230`
  - proche (31 %) : Winged Sage Falcos → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:270`
  - proche (30 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:780`

- **Thousand Needles** `33977496L` — Niv. 4, EARTH BEAST, 1000/1800
  > When this Defense Position card is attacked and if the DEF of this card is higher than the ATK of the attacking monster, destroy the attacking monster at the end of the Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c33977496.lua
  - proche (48 %) : Spear Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:811`
  - proche (48 %) : Destruction Punch → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:555`
  - proche (48 %) : Continuous Destruction Punch → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1210`

- **Kaiser Glider** `52824910L` — Niv. 6, LIGHT DRAGON, 2400/2200
  > Cannot be destroyed by battle with a monster that has the same ATK. If this card is destroyed and sent to the Graveyard: Target 1 monster on the field; return that target to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52824910.lua
  - proche (57 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`
  - proche (43 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:205`
  - proche (43 %) : Yomi Ship → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:262`

- **Pandemonium Watchbear** `75375465L` — Niv. 4, DARK BEAST, 1300/1800
  > As long as this card remains face-up on your side of the field, "Pandemonium" on your side of the field is not destroyed by your opponent's card effects.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75375465.lua
  - proche (41 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:166`
  - proche (38 %) : Bad Reaction to Simochi → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:383`
  - proche (38 %) : Spirit of the Breeze → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:164`

- **Sasuke Samurai #2** `11760174L` — Niv. 1, WIND WARRIOR, 200/300
  > Once per turn, during your Main Phase, you can pay 800 Life Points. If you do this, until the End Phase, Spell and Trap Cards cannot be activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11760174.lua
  - proche (52 %) : Cold Wave → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:693`
  - proche (39 %) : Senri Eye → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1224`
  - proche (39 %) : Card Shuffle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1074`

- **Dark Scorpion - Gorg the Strong** `48768179L` — Niv. 5, DARK WARRIOR, 1800/1500
  > When this card inflicts Battle Damage to your opponent, you can activate 1 of these effects: ● Target 1 monster your opponent controls; return that target to the top of the Deck. ● Send the top card of their Deck to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48768179.lua
  - proche (73 %) : Dark Scorpion - Cliff the Trap Remover → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:712`
  - proche (63 %) : Don Zaloog → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:170`
  - proche (46 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:703`

- **Dark Scorpion - Meanae the Thorn** `74153887L` — Niv. 4, DARK WARRIOR, 1000/1800
  > When this card inflicts Battle Damage to your opponent, you can activate 1 of these effects: ● Add 1 "Dark Scorpion" card from your Deck to your hand. ● Target 1 "Dark Scorpion" card in your Graveyard; add that target to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74153887.lua
  - proche (57 %) : Don Zaloog → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:170`
  - proche (56 %) : Dark Scorpion - Cliff the Trap Remover → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:712`
  - proche (44 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:703`

- **Outstanding Dog Marron** `11548522L` — Niv. 1, LIGHT BEAST, 100/100
  > When this card is sent to your Graveyard, add it to your Deck and shuffle it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11548522.lua
  - proche (41 %) : Penguin Knight → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:250`
  - proche (40 %) : Birdface → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:563`
  - proche (38 %) : Pixie Knight → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:697`

- **Great Maju Garzett** `47942531L` — Niv. 6, DARK FIEND, 0/0
  > The ATK of this card becomes twice the original ATK of 1 monster that you Tributed for the Tribute Summon of this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47942531.lua
  - proche (42 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:780`
  - proche (37 %) : Amazoness Paladin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:616`
  - proche (35 %) : Cat's Ear Tribe → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:742`

- **Goblin of Greed** `425934L` — Niv. 4, EARTH FIEND, 1000/1800
  > As long as this card remains face-up on your side of the field, neither player can activate an effect by discarding from his/her hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c425934.lua
  - proche (33 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:166`
  - proche (33 %) : Griggle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:258`
  - proche (31 %) : Ameba → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:256`

- **Mefist the Infernal General** `46820049L` — Niv. 5, DARK FIEND, 1800/1700
  > If this card attacks a Defense Position monster, inflict piercing battle damage. If this card inflicts battle damage to your opponent: Make your opponent discard 1 random card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46820049.lua
  - proche (78 %) : Airknight Parshath → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:917`
  - proche (71 %) : Gravekeeper's Spear Soldier → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:226`
  - proche (59 %) : Mad Sword Beast → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:151`

- **Vilepawn Archfiend** `73219648L` — Niv. 2, EARTH FIEND, 1200/200
  > The controller of this card pays 500 Life Points during each of his/her Standby Phases (this is not optional). When this card is targeted by the effect of a card controlled by your opponent, when resolving the effect, roll a six-sided die. If the result is 3, negate the effect and destroy the opponent's card. As long as this card remains on the field, your opponent cannot attack any Archfiend Monster Card on your side of the field except "Vilepawn Archfiend".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73219648.lua
  - proche (35 %) : Spirit of the Breeze → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:164`
  - proche (34 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:606`
  - proche (33 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:166`

- **Shadowknight Archfiend** `9603356L` — Niv. 4, WIND FIEND, 2000/1600
  > The controller of this card pays 900 Life Points during each of his/her Standby Phases (this is not optional). When this card is targeted by the effect of a card controlled by your opponent, when resolving the effect, roll a six-sided die. If the result is 3, negate the effect and destroy the opponent's card. The Battle Damage this card inflicts to your opponent is halved.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9603356.lua
  - proche (35 %) : White Magical Hat → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:118`
  - proche (35 %) : Minor Goblin Official → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:210`
  - proche (35 %) : Trap of Board Eraser → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:845`

- **Darkbishop Archfiend** `35798491L` — Niv. 3, WATER FIEND, 300/1400
  > The controller of this card pays 500 Life Points during each of his/her Standby Phases (this is not optional). When an Archfiend Monster Card on your side of the field is targeted by the effect of a card controlled by your opponent, when resolving the effect, roll a six-sided die. If the result is 1, 3, or 6, negate the effect and destroy the opponent's card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c35798491.lua
  - proche (39 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:606`
  - proche (37 %) : Mushroom Man #2 → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:391`
  - proche (33 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:166`

- **Desrook Archfiend** `72192100L` — Niv. 3, LIGHT FIEND, 1100/1800
  > The controller of this card pays 500 Life Points during each of his/her Standby Phases (this is not optional). When this card is targeted by the effect of a card controlled by your opponent, when resolving the effect, roll a six-sided die. If the result is 3, negate the effect and destroy the opponent's card. When a "Terrorking Archfiend" on your side of the field is destroyed and sent to the Graveyard, you can send this card from your hand to the Graveyard to Special Summon the "Terrorking Archfiend".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c72192100.lua
  - proche (35 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:606`
  - proche (33 %) : Revival Jam → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:200`
  - proche (32 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:635`

- **Infernalqueen Archfiend** `8581705L` — Niv. 4, FIRE FIEND, 900/1500
  > The controller of this card pays 500 Life Points during each of his/her Standby Phases (this is not optional). When this card is targeted by the effect of a card controlled by your opponent, when resolving the effect, roll a six-sided die. If the result is 2 or 5, negate the effect and destroy the opponent's card. As long as this card remains on the field, during each Standby Phase, increase the ATK of 1 Archfiend Monster Card by 1000 points until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c8581705.lua
  - proche (38 %) : Mushroom Man #2 → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:391`
  - proche (37 %) : Fairy Box → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:229`
  - proche (34 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:166`

- **Terrorking Archfiend** `35975813L` — Niv. 4, DARK FIEND, 2000/1500
  > This card cannot be Normal Summoned or Flip Summoned unless you have an Archfiend Monster Card on your side of the field. The controller of this card pays 800 Life Points during each of his/her Standby Phases (this is not optional). When this card is targeted by the effect of a card controlled by your opponent, when resolving the effect, roll a six-sided die. If the result is 2 or 5, negate the effect and destroy the opponent's card. The effects of an Effect Monster that this card destroyed as a result of battle are negated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c35975813.lua
  - proche (36 %) : Armor Exe → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:462`
  - proche (33 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:606`
  - proche (29 %) : Tyrant Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:801`

- **Skull Archfiend of Lightning** `61370518L` — Niv. 6, DARK FIEND, 2500/1200
  > During each of your Standby Phases, you must pay 500 Life Points (this is not optional), or this card is destroyed. Before resolving an opponent's card effect that targets this card, roll a six-sided die, negate the effect if you roll 1, 3, or 6, and if you do, destroy that card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c61370518.lua
  - proche (41 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:606`
  - proche (35 %) : Fairy Box → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:229`
  - proche (34 %) : The Unfriendly Amazon → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:126`

- **Metallizing Parasite - Lunatite** `7369217L` — Niv. 7, WATER AQUA, 1000/500
  > Once per turn, during your Main Phase, if you control this monster on the field, you can equip it to a face-up monster on your side of the field as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, that monster will be unaffected by the effects of Spell Cards controlled by your opponent. (1 monster can only be equipped with 1 Union Monster at a time. If the monster that this card is equipped to is destroyed as a result of battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7369217.lua
  - proche (76 %) : Second Goblin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:160`
  - proche (75 %) : Burning Beast → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:128`
  - proche (74 %) : Freezing Beast → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:131`

- **Tsukuyomi** `34853266L` — Niv. 4, DARK SPELLCASTER, 1100/1400
  > Cannot be Special Summoned. If this card is Normal Summoned or flipped face-up: Target 1 face-up monster on the field; change that target to face-down Defense Position. Once per turn, during the End Phase, if this card was Normal Summoned or flipped face-up this turn: Return it to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34853266.lua
  - proche (60 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:988`
  - proche (50 %) : Dark Dust Spirit → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:619`
  - proche (46 %) : Inaba White Rabbit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:972`

- **Mudora** `82108372L` — Niv. 4, EARTH FAIRY, 1500/1800
  > This card gains 200 ATK for each Fairy-Type monster in your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82108372.lua
  - proche (83 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:284`
  - proche (53 %) : Amazoness Paladin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:616`
  - proche (53 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:287`

- **Keldo** `80441106L` — Niv. 4, EARTH FAIRY, 1200/1600
  > When this card is destroyed and sent to the Graveyard as a result of battle, select 2 cards from your opponent's Graveyard, add them to your opponent's Deck and the Deck is then shuffled.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80441106.lua
  - proche (50 %) : Birdface → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:563`
  - proche (48 %) : Pixie Knight → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:697`
  - proche (44 %) : Troop Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:857`

- **Kelbek** `54878498L` — Niv. 4, EARTH FAIRY, 1500/1800
  > A monster that attacks this card returns to the hand. Damage calculation is applied normally.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c54878498.lua
  - proche (38 %) : Heart of Clear Water → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:103`
  - proche (37 %) : Sasuke Samurai → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:608`
  - proche (32 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:290`

- **Zolga** `16268841L` — Niv. 4, EARTH FAIRY, 1700/1200
  > When a monster is Tribute Summoned by Tributing this card: The owner of this card gains 2000 Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16268841.lua
  - proche (35 %) : The Hunter with 7 Weapons → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:786`
  - proche (33 %) : Dark Jeroid → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:189`
  - proche (32 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:145`

- **Agido** `16135253L` — Niv. 4, EARTH FAIRY, 1500/1300
  > When this card is destroyed and sent to the Graveyard as a result of battle, roll a six-sided die. You can Special Summon 1 Fairy-Type monster from your Graveyard whose Level is equal to the number rolled. (If the result is 6, you can Special Summon a Level 6 or higher monster.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16135253.lua
  - proche (46 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:801`
  - proche (46 %) : Pyramid Turtle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:689`
  - proche (45 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:661`

## Pièges CONTINUOUS (3)

- **Final Attack Orders** `52503575L`
  > All face-up monsters on the field are changed to Attack Position and their battle positions cannot be changed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52503575.lua
  - proche (50 %) : Dragon Capture Jar → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:162`
  - proche (32 %) : Spell Canceller → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:589`
  - proche (32 %) : Needle Ceiling → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:879`

- **Skill Drain** `82732705L`
  > Activate by paying 1000 LP. Negate the effects of all face-up monsters while they are face-up on the field (but their effects can still be activated).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82732705.lua
  - proche (32 %) : Spell Canceller → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:589`
  - proche (32 %) : Needle Ceiling → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:879`
  - proche (32 %) : Jinzo → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:507`

- **Battle-Scarred** `94463200L`
  > Select 1 Archfiend monster on your side of the field to activate this card. Your opponent also pays the same Life Points that you pay for the selected monster during the Standby Phase. If this card is removed from the field, destroy the selected monster. When the selected monster is removed from the field, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94463200.lua
  - proche (42 %) : Mask of Dispel → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:482`
  - proche (39 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:606`
  - proche (38 %) : Soul Demolition → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:350`

## Pièges COUNTER (2)

- **Spell Vanishing** `29735721L`
  > Discard 2 cards from your hand. Negate the activation of a Spell Card and destroy it. Also, look at your opponent's hand and Deck and if you find any Spell Cards of the same name as the destroyed Spell Card, send all of them to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29735721.lua
  - proche (38 %) : Spell Shield Type-8 → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:962`
  - proche (35 %) : Gravekeeper's Watcher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:89`
  - proche (34 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:261`

- **Judgment of Anubis** `55256016L`
  > When your opponent activates a Spell Card that would destroy a Spell/Trap Card(s) on the field: Discard 1 card; negate the activation, and if you do, destroy it, then you can destroy 1 face-up monster your opponent controls, and if you do that, inflict damage to your opponent equal to the destroyed monster's ATK on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55256016.lua
  - proche (58 %) : My Body as a Shield → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1123`
  - proche (43 %) : Magic Drain → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:540`
  - proche (41 %) : Solemn Judgment → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:252`

## Pièges NORMAL (13)

- **Staunch Defender** `92854392L`
  > You can only activate this card when your opponent declares an attack. Select 1 face-up monster on your side of the field. During this turn, your opponent can only designate the selected monster as an attack target and your opponent must attack the selected monster with all face-up monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c92854392.lua
  - proche (44 %) : Secret Pass to the Treasures → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1161`
  - proche (43 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:409`
  - proche (42 %) : Pyramid Energy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1312`

- **Ojama Trio** `29843091L`
  > Special Summon 3 "Ojama Tokens" (Beast-Type/LIGHT/Level 2/ATK 0/DEF 1000) to your opponent's field in Defense Position. They cannot be Tributed for a Tribute Summon, and each time 1 is destroyed, its controller takes 300 damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29843091.lua
  - proche (27 %) : Jam Breeding Machine → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:633`
  - proche (26 %) : Statue of the Wicked → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:886`

- **Arsenal Robber** `55348096L`
  > Your opponent selects 1 Equip Spell Card from his/her Deck and sends it to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55348096.lua
  - proche (48 %) : Pixie Knight → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:697`
  - proche (48 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:703`
  - proche (40 %) : Painful Choice → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:457`

- **Really Eternal Rest** `28121403L`
  > Destroy all monsters equipped with an Equip Card(s).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28121403.lua
  - proche (75 %) : Eternal Rest → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:718`
  - proche (33 %) : Dark Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:51`
  - proche (32 %) : Collected Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:532`

- **Interdimensional Matter Transporter** `36261276L`
  > Target 1 face-up monster you control; banish that target until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36261276.lua
  - proche (50 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:386`
  - proche (44 %) : Dark Core → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1332`
  - proche (41 %) : Mask of Weakness → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:74`

- **Altar for Tribute** `21070956L`
  > Select 1 monster on your side of the field and send it to the Graveyard. Increase your Life Points by an amount equal to the original ATK of the monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c21070956.lua
  - proche (42 %) : Hysteric Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:139`
  - proche (42 %) : Gift of The Mystical Elf → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:76`
  - proche (38 %) : Mass Driver → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1216`

- **Frozen Soul** `57069605L`
  > You can only activate this card when your Life Points are at least 2000 lower than your opponent's. Skip your opponent's next Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c57069605.lua
  - proche (45 %) : Minor Goblin Official → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:210`
  - proche (40 %) : Attack and Receive → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:194`
  - proche (38 %) : Numinous Healer → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:194`

- **Dark Scorpion Combination** `20858318L`
  > You can only activate this card when there are "Don Zaloog", "Cliff the Trap Remover", "Dark Scorpion - Chick the Yellow", "Dark Scorpion - Gorg the Strong", and "Dark Scorpion - Meanae the Thorn" face-up on your side of the field. During this turn, any of these 5 cards can attack your opponent's Life Points directly. In that case, the Battle Damage inflicted to your opponent by each of those cards becomes 400 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c20858318.lua
  - proche (33 %) : Last Turn → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:552`
  - proche (31 %) : The Secret of the Bandit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:289`
  - proche (30 %) : Minor Goblin Official → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:210`

- **Archfiend's Roar** `56246017L`
  > Pay 500 Life Points, then target 1 "Archfiend" monster in your Graveyard; Special Summon that target. It cannot be Tributed. Destroy it during the End Phase of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56246017.lua
  - proche (43 %) : Autonomous Action Unit → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1245`
  - proche (39 %) : Inaba White Rabbit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:972`
  - proche (39 %) : Physical Double → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1024`

- **Dice Re-Roll** `83241722L`
  > One time, during the rest of this turn, if either player(s) rolls a die (or dice), you can have the player(s) re-roll. (You can only gain this effect once per turn.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c83241722.lua
  - proche (32 %) : Card Shuffle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1074`
  - proche (31 %) : Karate Man → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:402`
  - proche (29 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:169`

- **Sakuretsu Armor** `56120475L`
  > When an opponent's monster declares an attack: Target the attacking monster; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56120475.lua
  - proche (47 %) : Jam Defender → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:250`
  - proche (43 %) : Mirror Force → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:104`
  - proche (40 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:106`

- **Ray of Hope** `82529174L`
  > Add 2 LIGHT monsters from your Graveyard to your Deck and shuffle it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82529174.lua
  - proche (46 %) : Emblem of Dragon Destroyer → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1387`
  - proche (38 %) : Terraforming → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1244`
  - proche (33 %) : Reinforcement of the Army → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:136`

- **Blast Held by a Tribute** `89041555L`
  > When an opponent's monster that was Tribute Summoned declares an attack: Destroy as many face-up Attack Position monsters they control as possible, and if you do, inflict 1000 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c89041555.lua
  - proche (36 %) : Mirror Force → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:104`
  - proche (35 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:106`
  - proche (34 %) : Dragon's Rage → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:377`
