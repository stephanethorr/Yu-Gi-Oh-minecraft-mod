# Scripts à écrire : MFC

94 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (7)

- **Frontline Base** `46181000L`
  > Once per turn: You can Special Summon 1 Level 4 or lower Union monster from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46181000.lua
  - proche (50 %) : Call of the Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1061`
  - proche (39 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`
  - proche (39 %) : Reinforcement of the Army → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:135`

- **Kaiser Colosseum** `35059553L`
  > If there is 1 or more monster(s) on the field of the controller of this card, his/her opponent cannot place a monster on the field if his/her number of monsters would exceed the number of monsters that are on the field of this card's controller. The cards that are already on the field before this card's activation are unaffected by this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c35059553.lua
  - proche (26 %) : Rite of Spirit → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:991`
  - proche (26 %) : Major Riot → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:809`
  - proche (26 %) : Spiritualism → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:312`

- **Kishido Spirit** `60519422L`
  > Monsters on your side of the field cannot be destroyed in a battle if the monsters' ATK are equal.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c60519422.lua
  - proche (29 %) : Hysteric Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:138`
  - proche (29 %) : D. Tribe → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1013`
  - proche (27 %) : Gora Turtle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:602`

- **Wave-Motion Cannon** `38992735L`
  > During your Main Phase: You can send this face-up card to the GY; inflict 1000 damage to your opponent for each of your Standby Phases that have passed since this card was activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38992735.lua
  - proche (36 %) : The Secret of the Bandit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:288`
  - proche (34 %) : Minor Goblin Official → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:209`
  - proche (33 %) : Graverobber's Retribution → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:187`

- **Continuous Destruction Punch** `68057622L`
  > If the DEF of the attacked Defense Position monster on your side of the field is higher than the ATK of the attacking monster on your opponent's side of the field, destroy the attacking monster. Damage calculation is applied normally.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c68057622.lua
  - proche (58 %) : Destruction Punch → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:554`
  - proche (33 %) : Stop Defense → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:83`
  - proche (32 %) : Giant Axe Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:650`

- **Mass Driver** `34906152L`
  > Tribute 1 monster on your side of the field to inflict 400 points of damage to your opponent's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34906152.lua
  - proche (58 %) : Sparks → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:43`
  - proche (58 %) : Final Flame → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:44`
  - proche (57 %) : Hysteric Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:138`

- **Senri Eye** `60391791L`
  > Once per turn, during each of your Standby Phases, you can pay 100 Life Points to look at 1 card on the top of your opponent's Deck and return it to its original position. Your opponent cannot look at the card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c60391791.lua
  - proche (43 %) : A Man with Wdjat → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:124`
  - proche (42 %) : Inspection → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:620`
  - proche (41 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:605`

## Magies EQUIP (5)

- **Demotion** `72575145L`
  > Downgrade the monster equipped with this card by 2 Levels.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c72575145.lua
  - proche (44 %) : Dark Energy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:97`
  - proche (44 %) : Electro-Whip → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:99`
  - proche (41 %) : Follow Wind → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:100`

- **Autonomous Action Unit** `71453557L`
  > Pay 1500 Life Points, then target 1 monster in your opponent's Graveyard; Special Summon that target to your side of the field in face-up Attack Position, and equip it with this card. When this card leaves the field, destroy the equipped monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71453557.lua
  - proche (65 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:368`
  - proche (52 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:383`
  - proche (39 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:407`

- **Raregold Armor** `7625614L`
  > As long as you control the monster equipped with this card, your opponent cannot attack other monsters other than the equipped monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7625614.lua
  - proche (37 %) : Paralyzing Potion → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:295`
  - proche (33 %) : Twin-Headed Wolf → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:717`
  - proche (33 %) : Gora Turtle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:602`

- **Metalsilver Armor** `33114323L`
  > As long as you control the monster equipped with this card, your opponent cannot use the effect of a Spell, Trap, or Effect Monster that targets 1 monster, except the equipped monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c33114323.lua
  - proche (39 %) : Shift → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:696`
  - proche (37 %) : Spiritualism → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:312`
  - proche (35 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:99`

- **Big Bang Shot** `61127349L`
  > The equipped monster gains 400 ATK. If the equipped monster attacks a Defense Position monster, inflict piercing battle damage to your opponent. When this card leaves the field, banish the equipped monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c61127349.lua
  - proche (58 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:636`
  - proche (57 %) : Gravekeeper's Spear Soldier → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:225`
  - proche (57 %) : Fairy Meteor Crush → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:154`

## Magies NORMAL (9)

- **Ante** `34236961L`
  > Each Player reveals 1 card from their hand. If one card is higher Level than the other, the card with the lower Level is sent to the Graveyard, and the player who revealed it takes 1000 damage. (Non-Monster Cards are treated as Level 0.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34236961.lua
  - proche (28 %) : Fiber Jar → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:642`
  - proche (26 %) : Spear Cretin → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:84`
  - proche (25 %) : Fatal Abacus → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:325`

- **Dark Core** `70231910L`
  > Discard 1 card, then target 1 face-up monster on the field; banish that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70231910.lua
  - proche (67 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:324`
  - proche (58 %) : Raigeki Break → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:971`
  - proche (47 %) : Book of Moon → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1305`

- **Tribute Doll** `2903036L`
  > Tribute 1 monster; Special Summon 1 Level 7 monster from your hand that can be Normal Summoned/Set. It cannot attack this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2903036.lua
  - proche (43 %) : Marauding Captain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:757`
  - proche (40 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`
  - proche (39 %) : Non Aggression Area → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1006`

- **Amazoness Spellcaster** `81325903L`
  > Target 1 "Amazoness" monster you control and 1 face-up monster your opponent controls; switch the original ATK of those targets until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81325903.lua
  - proche (43 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:385`
  - proche (43 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:662`
  - proche (38 %) : Shield & Sword → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:423`

- **Gather Your Mind** `7512044L`
  > Add 1 "Gather Your Mind" card from your Deck to your hand. Your Deck is then shuffled. You can only use 1 "Gather Your Mind" per turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7512044.lua
  - proche (43 %) : Thunder Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:219`
  - proche (38 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:741`
  - proche (38 %) : Sonic Bird → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`

- **Emblem of Dragon Destroyer** `6390406L`
  > Add 1 "Buster Blader" from your Deck or Graveyard to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6390406.lua
  - proche (55 %) : Terraforming → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1243`
  - proche (46 %) : Reinforcement of the Army → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:135`
  - proche (38 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:331`

- **Mega Ton Magical Cannon** `32062913L`
  > Remove 10 Spell Counters on your side of the field. Destroy all cards on your opponent's side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32062913.lua
  - proche (48 %) : Moisture Creature → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:370`
  - proche (47 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:786`
  - proche (43 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:70`

- **Double Spell** `24096228L`
  > Discard 1 Spell Card, then target 1 Spell Card in your opponent's Graveyard; place that target in the appropriate Zone on your side of the field, and as this card's effect resolution, follow its card text as if you had used it yourself.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24096228.lua
  - proche (32 %) : Mystical Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:251`
  - proche (29 %) : Bait Doll → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:648`
  - proche (29 %) : Kryuel → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:575`

- **Diffusion Wave-Motion** `87880531L`
  > (This card is not treated as a "Fusion" card.) If your opponent controls a monster: Pay 1000 LP, then target 1 Level 7 or higher Spellcaster monster you control; this turn, it must attack all monsters your opponent controls once each, also other monsters you control cannot attack. The effects of monsters destroyed by these attacks cannot activate and are negated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c87880531.lua
  - proche (31 %) : Manga Ryu-Ran → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:539`
  - proche (30 %) : Blue-Eyes Toon Dragon → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:540`
  - proche (29 %) : Toon Summoned Skull → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:538`

## Magies QUICK_PLAY (5)

- **Combination Attack** `8964854L`
  > During a Battle Phase, you can use this effect on 1 monster that has attacked this turn and is equipped with a Union Monster. Change the Union Monster back to a monster in face-up Attack or Defense Position. Also, the monster that was equipped with the Union Monster may attack again this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c8964854.lua
  - proche (32 %) : Curse of Fiend → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:318`
  - proche (32 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:986`
  - proche (31 %) : Buster Rancher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1114`

- **Poison of the Old Man** `8842266L`
  > Activate 1 of these effects; ● Gain 1200 LP. ● Inflict 800 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c8842266.lua
  - proche (56 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:42`
  - proche (56 %) : Ookazi → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:771`
  - proche (50 %) : Poison Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:472`

- **Jar Robber** `33784505L`
  > You can only activate this card when "Pot of Greed" is activated. Negate the effect of the "Pot of Greed" and draw 1 card from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c33784505.lua
  - proche (44 %) : Trap of Board Eraser → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:844`
  - proche (43 %) : World Suppression → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:531`
  - proche (42 %) : Birdface → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:562`

- **My Body as a Shield** `69279219L`
  > When your opponent activates a Spell/Trap Card or monster effect that would destroy a monster(s) on the field: Pay 1500 LP; negate the activation, and if you do, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69279219.lua
  - proche (63 %) : Solemn Judgment → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:251`
  - proche (54 %) : Tutan Mask → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:820`
  - proche (52 %) : Seven Tools of the Bandit → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:266`

- **Spellbook Organization** `96677818L`
  > Look at the top 3 cards of your Deck, then return them to the top of the Deck in any order.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c96677818.lua
  - proche (73 %) : Big Eye → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:361`
  - proche (38 %) : The Forceful Sentry → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:701`
  - proche (35 %) : Lady Assailant of Flames → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:146`

## Magies RITUAL (1)

- **White Dragon Ritual** `9786492L`
  > This card is used to Ritual Summon "Paladin of White Dragon". You must also Tribute monsters from your hand or field whose total Levels equal 4 or more.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9786492.lua
  - proche (77 %) : Curse of the Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:61`
  - proche (68 %) : Commencement Dance → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:575`
  - proche (68 %) : Hamburger Recipe → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:576`

## Monstres FLIP (6)

- **Dimension Jar** `73414375L` — Niv. 2, DARK MACHINE, 200/200
  > FLIP: Both players can remove from play up to 3 monsters from their opponent's Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73414375.lua
  - proche (43 %) : Disappear → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:471`
  - proche (33 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:90`
  - proche (29 %) : Soul Demolition → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:349`

- **Old Vindictive Magician** `45141844L` — Niv. 2, DARK SPELLCASTER, 450/600
  > FLIP: Target 1 monster your opponent controls; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45141844.lua
  - proche (67 %) : Gravekeeper's Guard → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:502`
  - proche (53 %) : Trap Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:142`
  - proche (50 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:150`

- **Magical Plant Mandragola** `7802006L` — Niv. 2, DARK SPELLCASTER, 500/200
  > FLIP: Place 1 Spell Counter on each face-up card on the field that you can place a Spell Counter on.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7802006.lua
  - proche (40 %) : Magic Reflector → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:268`
  - proche (39 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:778`
  - proche (38 %) : An Owl of Luck → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:513`

- **Des Koala** `69579761L` — Niv. 3, DARK BEAST, 1100/1800
  > FLIP: Inflict 400 damage to your opponent for each card in their hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69579761.lua
  - proche (55 %) : Poison Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:472`
  - proche (50 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:98`
  - proche (46 %) : Gravekeeper's Curse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:219`

- **Magical Merchant** `32362575L` — Niv. 1, LIGHT INSECT, 200/700
  > FLIP: Excavate cards from the top of your Deck until you excavate a Spell/Trap, then add that card to your hand, also send the remaining cards to the GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32362575.lua
  - proche (39 %) : A Cat of Ill Omen → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:508`
  - proche (38 %) : An Owl of Luck → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:513`
  - proche (38 %) : Reasoning → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1190`

- **Dark Cat with White Tail** `8634636L` — Niv. 2, EARTH BEAST, 800/500
  > FLIP: Return 2 Monster Cards on your opponent's side of the field and 1 Monster Card on your side of the field to their owners' hands.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c8634636.lua
  - proche (53 %) : Tornado Bird → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:180`
  - proche (41 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:98`
  - proche (41 %) : Bombardment Beetle → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:442`

## Monstres Rituels (1)

- **Paladin of White Dragon** `73398797L` — Niv. 4, LIGHT DRAGON, 1900/1200
  > You can Ritual Summon this card with "White Dragon Ritual". At the start of the Damage Step, if this card attacks a face-down Defense Position monster: Destroy that face-down monster. You can Tribute this card; Special Summon 1 "Blue-Eyes White Dragon" from your hand or Deck, but "Blue-Eyes White Dragons" cannot attack for the rest of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73398797.lua
  - proche (38 %) : Sasuke Samurai → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:607`
  - proche (36 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (35 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`

## Monstres à effet (40)

- **Dark Magician Girl** `38033121L` — Niv. 6, DARK SPELLCASTER, 2000/1700
  > Gains 300 ATK for every "Dark Magician" or "Magician of Black Chaos" in the GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38033121.lua
  - proche (29 %) : United We Stand → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:96`
  - proche (27 %) : Maha Vailo → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:748`
  - proche (25 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:99`

- **Y-Dragon Head** `65622692L` — Niv. 4, LIGHT MACHINE, 1500/1600
  > Once per turn, you can either: Target 1 "X-Head Cannon" you control; equip this card to that target, OR: Unequip this card and Special Summon it. A monster equipped with this card gains 400 ATK/DEF, also if the equipped monster would be destroyed by battle or card effect, destroy this card instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c65622692.lua
  - proche (44 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:449`
  - proche (44 %) : Relinquished → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:48`
  - proche (37 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:368`

- **Z-Metal Tank** `64500000L` — Niv. 4, LIGHT MACHINE, 1500/1300
  > Once per turn, you can either: Target 1 "X-Head Cannon" or "Y-Dragon Head" you control; equip this card to that target, OR: Unequip this card and Special Summon it. A monster equipped with this card gains 600 ATK/DEF, also if the equipped monster would be destroyed by battle or card effect, destroy this card instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64500000.lua
  - proche (43 %) : Relinquished → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:48`
  - proche (43 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:449`
  - proche (36 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:368`

- **Pitch-Dark Dragon** `47415292L` — Niv. 3, DARK DRAGON, 900/600
  > Once per turn, during your Main Phase, if you control this card on the field, you can equip it to your "Dark Blade" as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, increase the ATK/DEF of the equipped monster by 400 points. When it attacks with an ATK that is higher than the DEF of a Defense Position monster, inflict the difference as Battle Damage to your opponent's Life Points. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a result of battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47415292.lua
  - proche (51 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:308`
  - proche (39 %) : Giant Axe Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:650`
  - proche (34 %) : Buster Rancher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1114`

- **Kiryu** `84814897L` — Niv. 5, DARK DRAGON, 2000/1500
  > Once per turn, during your Main Phase, if you control this card on the field, you can equip it to your "Dark Blade" as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, increase the ATK/DEF of the equipped monster by 900 points, and you can Tribute this card to allow the equipped monster to attack your opponent's Life Points directly this turn. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a result of battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84814897.lua
  - proche (35 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (34 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:407`
  - proche (33 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:308`

- **Decayed Commander** `10209545L` — Niv. 4, EARTH ZOMBIE, 1000/1500
  > When this card is Normal Summoned: You can Special Summon 1 "Zombie Tiger" from your hand. If this card inflicts battle damage to your opponent by a direct attack: Discard 1 random card from their hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10209545.lua
  - proche (50 %) : Don Zaloog → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:169`
  - proche (48 %) : Spirit Reaper → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:145`
  - proche (46 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`

- **Zombie Tiger** `47693640L` — Niv. 3, EARTH ZOMBIE, 1400/1600
  > Once per turn, you can either: Target 1 "Decayed Commander" you control; equip this card to that target, OR: Unequip this card and Special Summon it in Attack Position. While equipped by this effect, the equipped monster gains 500 ATK/DEF. If the equipped monster destroys an opponent's monster by battle: Discard 1 random card from their hand. (A monster can only be equipped with 1 Union monster at a time. If the equipped monster would be destroyed by battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47693640.lua
  - proche (40 %) : Relinquished → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:48`
  - proche (36 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:449`
  - proche (33 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:368`

- **Giant Orc** `73698349L` — Niv. 4, DARK FIEND, 2200/0
  > If this card attacks, it is changed to Defense Position at the end of the Battle Phase. You cannot change this battle position until the end of your next turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73698349.lua
  - proche (79 %) : Goblin Attack Force → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:162`
  - proche (52 %) : Dark Zebra → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:330`
  - proche (38 %) : Charm of Shabti → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:280`

- **Second Goblin** `19086954L` — Niv. 1, DARK FIEND, 100/100
  > Once per turn, during your Main Phase, if you control this monster on the field, you can equip it to your "Giant Orc" as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, you can change the equipped monster's battle position once per turn. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a result of battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c19086954.lua
  - proche (35 %) : Relinquished → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:48`
  - proche (34 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (33 %) : Curse of Fiend → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:318`

- **Vampiric Orchis** `46571052L` — Niv. 4, EARTH PLANT, 1700/1000
  > When this card is Normal Summoned: You can Special Summon 1 "Des Dendle" from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46571052.lua
  - proche (55 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:741`
  - proche (55 %) : Sonic Bird → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`
  - proche (52 %) : Gilasaurus → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:372`

- **Des Dendle** `12965761L` — Niv. 4, EARTH PLANT, 300/2000
  > Once per turn, during your Main Phase, if you control this monster on the field, you can equip it to your "Vampiric Orchis" as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, each time the equipped monster destroys 1 of your opponent's monsters, Special Summon 1 "Wicked Plant Token" (Plant-Type/EARTH/Level 1/ATK 800/DEF 800). (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a result of battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12965761.lua
  - proche (32 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:407`
  - proche (32 %) : Relinquished → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:48`
  - proche (32 %) : Giant Axe Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:650`

- **Burning Beast** `59364406L` — Niv. 4, FIRE PYRO, 1500/1000
  > Once per turn, during your Main Phase, if you control this monster on the field, you can equip it to your "Freezing Beast" as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, each time the equipped monster inflicts Battle Damage to your opponent, destroy 1 face-up Spell or Trap Card on the field. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a result of battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c59364406.lua
  - proche (38 %) : Relinquished → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:48`
  - proche (37 %) : The Secret of the Bandit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:288`
  - proche (34 %) : Nightmare Wheel → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:795`

- **Freezing Beast** `85359414L` — Niv. 4, WATER AQUA, 1500/1000
  > Once per turn, during your Main Phase, if you control this monster on the field, you can equip it to your "Burning Beast" as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, each time the equipped monster inflicts Battle Damage to your opponent, destroy 1 face-down Spell or Trap Card on the field. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a result of battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c85359414.lua
  - proche (37 %) : Relinquished → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:48`
  - proche (36 %) : The Secret of the Bandit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:288`
  - proche (33 %) : Nightmare Wheel → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:795`

- **Union Rider** `11743119L` — Niv. 2, WIND MACHINE, 1000/1000
  > You can take control of up to 1 Union Monster that is currently a monster on your opponent's side of the field, and equip it to this card. The Union Monster that is equipped to this card cannot be changed back to a monster using its own effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11743119.lua
  - proche (38 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:425`
  - proche (38 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:407`
  - proche (36 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:449`

- **D.D. Crazy Beast** `48148828L` — Niv. 3, EARTH BEAST, 1400/1400
  > A monster that this card destroys as a result of battle is removed from play.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48148828.lua
  - proche (33 %) : Yomi Ship → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:261`
  - proche (28 %) : Zombyra the Dark → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:264`
  - proche (28 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:197`

- **Spell Canceller** `84636823L` — Niv. 5, WIND MACHINE, 1800/1600
  > Spell Cards, and their effects on the field, cannot be activated. Negate all Spell effects on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84636823.lua
  - proche (83 %) : Jinzo → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:506`
  - proche (46 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:70`
  - proche (43 %) : Giant Trunade → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:783`

- **Neko Mane King** `11021521L` — Niv. 1, EARTH BEAST, 0/0
  > During your opponent's turn, when this card in your possession is sent to your Graveyard by an opponent's card effect: It becomes the End Phase of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11021521.lua
  - proche (45 %) : Fairy Guardian → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:220`
  - proche (38 %) : The Unhappy Maiden → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:141`
  - proche (36 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:168`

- **Helping Robo for Combat** `47025270L` — Niv. 4, LIGHT MACHINE, 1600/0
  > If this card destroys an opponent's monster by battle: Draw 1 card, then return 1 card from your hand to the bottom of the Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47025270.lua
  - proche (46 %) : Mystical Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:251`
  - proche (43 %) : Masked Sorcerer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:119`
  - proche (42 %) : Crass Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:151`

- **Great Phantom Thief** `10809984L` — Niv. 3, EARTH SPELLCASTER, 1000/1000
  > If this card inflicts battle damage to your opponent: Declare 1 card name; look at your opponent's hand, and if you do, discard all cards with that name in their hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10809984.lua
  - proche (41 %) : Don Zaloog → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:169`
  - proche (39 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`
  - proche (36 %) : Confiscation → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:677`

- **Roulette Barrel** `46303688L` — Niv. 4, LIGHT MACHINE, 1000/2000
  > Once per turn: You can roll a six-sided die twice, choose 1 result, and destroy 1 monster on the field whose Level is equal to that result.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46303688.lua
  - proche (42 %) : Blind Destruction → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:560`
  - proche (38 %) : Needle Wall → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:757`
  - proche (32 %) : Catapult Turtle → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:181`

- **Amazoness Paladin** `47480070L` — Niv. 4, EARTH WARRIOR, 1700/300
  > This card gains 100 ATK for each "Amazoness" monster you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47480070.lua
  - proche (69 %) : Swamp Battleguard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:280`
  - proche (69 %) : Lava Battleguard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:280`
  - proche (62 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:283`

- **Amazoness Fighter** `55821894L` — Niv. 4, EARTH WARRIOR, 1500/1300
  > You take no battle damage from attacks involving this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55821894.lua
  - proche (42 %) : Kuriboh → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:229`
  - proche (36 %) : Mad Sword Beast → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:150`
  - proche (33 %) : Tornado Wall → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:499`

- **Amazoness Swords Woman** `94004268L` — Niv. 4, EARTH WARRIOR, 1500/1600
  > Your opponent takes any battle damage you would have taken from battles involving this card instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94004268.lua
  - proche (42 %) : Gravekeeper's Vassal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:81`
  - proche (29 %) : Relinquished → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:48`
  - proche (29 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:121`

- **Amazoness Blowpiper** `73574678L` — Niv. 3, EARTH WARRIOR, 800/1500
  > Select 1 face-up monster your opponent controls during each of your Standby Phases. It loses 500 ATK until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73574678.lua
  - proche (50 %) : Stim-Pack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:300`
  - proche (44 %) : Mask of Brutality → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:90`
  - proche (43 %) : Mask of Weakness → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:73`

- **Amazoness Tiger** `10979723L` — Niv. 4, EARTH BEAST, 1100/1500
  > You can only control 1 "Amazoness Tiger". This card gains 400 ATK for each "Amazoness" monster you control. Your opponent cannot attack any face-up "Amazoness" monsters, except this one.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10979723.lua
  - proche (38 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:283`
  - proche (37 %) : Marauding Captain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:757`
  - proche (36 %) : Swamp Battleguard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:280`

- **Skilled White Magician** `46363422L` — Niv. 4, LIGHT SPELLCASTER, 1700/1900
  > Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell Card resolves (max. 3). You can Tribute this card with 3 Spell Counters on it; Special Summon 1 "Buster Blader" from your hand, Deck, or Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46363422.lua
  - proche (34 %) : Sonic Bird → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`
  - proche (34 %) : Giant Rat → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:800`
  - proche (33 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`

- **Skilled Dark Magician** `73752131L` — Niv. 4, DARK SPELLCASTER, 1900/1700
  > Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell resolves (max. 3). You can Tribute this card with 3 Spell Counters on it; Special Summon 1 "Dark Magician" from your hand, Deck, or GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73752131.lua
  - proche (35 %) : Sonic Bird → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`
  - proche (35 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (34 %) : Pyramid Turtle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:688`

- **Apprentice Magician** `9156135L` — Niv. 2, DARK SPELLCASTER, 400/800
  > If this card is Summoned: Target 1 face-up card on the field that you can place a Spell Counter on; place 1 Spell Counter on that target. If this card is destroyed by battle: You can Special Summon 1 Level 2 or lower Spellcaster monster from your Deck in face-down Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9156135.lua
  - proche (44 %) : Mystic Tomato → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:798`
  - proche (43 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`
  - proche (43 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:799`

- **Chaos Command Magician** `72630549L` — Niv. 6, LIGHT SPELLCASTER, 2400/1900
  > Negate the effect of a Monster Card that targets this 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c72630549.lua
  - proche (42 %) : The Dragon's Bead → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:367`
  - proche (40 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:778`
  - proche (38 %) : Curse of Royal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:828`

- **Magical Marionette** `8034697L` — Niv. 5, DARK SPELLCASTER, 2000/1000
  > Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell Card resolves. This card gains 200 ATK for each Spell Counter on it. You can remove 2 Spell Counters from this card, then target 1 monster on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c8034697.lua
  - proche (41 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:778`
  - proche (39 %) : Malevolent Nuzzler → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:644`
  - proche (36 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:449`

- **Pixie Knight** `35429292L` — Niv. 2, LIGHT SPELLCASTER, 1300/200
  > When this card is sent to the Graveyard as a result of battle, your opponent selects 1 Spell Card from your Graveyard, and places that card on the top of your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c35429292.lua
  - proche (52 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:702`
  - proche (42 %) : Horn of the Unicorn → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:640`
  - proche (42 %) : Birdface → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:562`

- **Breaker the Magical Warrior** `71413901L` — Niv. 4, DARK SPELLCASTER, 1600/1000
  > If this card is Normal Summoned: Place 1 Spell Counter on it (max. 1). Gains 300 ATK for each Spell Counter on it. You can remove 1 Spell Counter from this card, then target 1 Spell/Trap on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71413901.lua
  - proche (38 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:778`
  - proche (34 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:99`
  - proche (34 %) : Dust Tornado → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:354`

- **Magical Scientist** `34206604L` — Niv. 1, DARK SPELLCASTER, 300/300
  > Pay 1000 Life Points to Special Summon 1 level 6 or lower Fusion Monster from your Extra Deck in face-up Attack or Defense Position. That Fusion Monster cannot attack your opponent's Life Points directly, and is returned to your Extra Deck at the end of the turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34206604.lua
  - proche (38 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:868`
  - proche (36 %) : Summoner of Illusions → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:425`
  - proche (35 %) : Metamorphosis → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1252`

- **Royal Magical Library** `70791313L` — Niv. 4, LIGHT SPELLCASTER, 0/2000
  > Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell resolves (max. 3). You can remove 3 Spell Counters from this card; draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70791313.lua
  - proche (30 %) : Sonic Bird → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:742`
  - proche (29 %) : Card of Safe Return → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:257`
  - proche (27 %) : Forced Requisition → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:661`

- **Armor Exe** `7180418L` — Niv. 4, LIGHT ROCK, 2400/1400
  > This card cannot attack in the same turn it is Normal Summoned, Flip Summoned, or Special Summoned. During each of your and your opponent's Standby Phases, remove 1 Spell Counter on your side of the field. If you do not, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c7180418.lua
  - proche (43 %) : The Regulation of Tribe → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:674`
  - proche (41 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:605`
  - proche (39 %) : A Man with Wdjat → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:124`

- **Tribe-Infecting Virus** `33184167L` — Niv. 4, WATER AQUA, 1600/1000
  > Discard 1 card from your hand and declare 1 Type of monster. Destroy all face-up monsters of the declared Type on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c33184167.lua
  - proche (52 %) : The Dragon's Bead → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:367`
  - proche (50 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:786`
  - proche (42 %) : Jowgen the Spiritualist → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:408`

- **Dark Scorpion - Cliff the Trap Remover** `6967870L` — Niv. 3, DARK WARRIOR, 1200/1000
  > When this card inflicts Battle Damage to your opponent, you can activate 1 of these effects: ● Target 1 Spell/Trap Card on the field; destroy that target. ● Send the top 2 cards of their Deck to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6967870.lua
  - proche (65 %) : Don Zaloog → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:169`
  - proche (48 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:702`
  - proche (46 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:634`

- **Koitsu** `69456283L` — Niv. 10, WATER FAIRY, 200/100
  > Once per turn, during your Main Phase, if you control this card on the field, you can equip it to your "Aitsu" as an Equip Spell Card, OR unequip the Union equipment and Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, increase the ATK of the equipped monster by 3000 points. When it attacks with an ATK that is higher than the DEF of a Defense Position monster, inflict the difference as Battle Damage to your opponent's Life Points. (1 monster can only be equipped with 1 Union Monster at a time. If the equipped monster is destroyed as a result of battle, destroy this card instead.)
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69456283.lua
  - proche (52 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:308`
  - proche (39 %) : Giant Axe Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:650`
  - proche (35 %) : Buster Rancher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1114`

- **Cat's Ear Tribe** `95841282L` — Niv. 1, EARTH BEAST_WARRIOR, 200/100
  > The original ATK of your opponent's monster(s) that battles with this card during his/her turn becomes 200 points during the Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c95841282.lua
  - proche (39 %) : Buster Rancher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1114`
  - proche (38 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:289`
  - proche (38 %) : Secret Pass to the Treasures → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1160`

- **Ultimate Obedient Fiend** `32240937L` — Niv. 10, FIRE FIEND, 3500/3000
  > This card can only attack if this card is the only card on your side of the field and if you also have no cards in your hand. The effects of Effect Monsters that this card destroys are negated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32240937.lua
  - proche (34 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:407`
  - proche (34 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:637`
  - proche (32 %) : Monster Recovery → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:405`

## Pièges CONTINUOUS (3)

- **Rivalry of Warlords** `90846359L`
  > Each player can only control 1 Type of monster. Send all other face-up monsters they control to the GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90846359.lua
  - proche (33 %) : The A. Forces → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:69`
  - proche (32 %) : DNA Surgery → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:734`
  - proche (31 %) : Creature Swap → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:201`

- **Pitch-Black Power Stone** `34029630L`
  > Activate this card by placing 3 Spell Counters on it. Once per turn, during your turn: You can target 1 other face-up card on the field that you can place a Spell Counter on; remove 1 Spell Counter from this card, and if you do, place 1 Spell Counter on that target. When the last Spell Counter(s) is removed from this card, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34029630.lua
  - proche (39 %) : Swarm of Locusts → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:641`
  - proche (37 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:634`
  - proche (36 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:634`

- **Remove Brainwashing** `94739788L`
  > The control of all monsters on the field returns to the owners.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94739788.lua
  - proche (50 %) : Dark Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:50`
  - proche (36 %) : Torrential Tribute → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:101`
  - proche (31 %) : Little Chimera → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:59`

## Pièges COUNTER (2)

- **Spell Shield Type-8** `38275183L`
  > Activate 1 of these effects. ● When a Spell Card is activated that targets exactly 1 monster on the field: Negate the activation, and if you do, destroy it. ● When a Spell Card is activated: Send 1 Spell Card from your hand to the Graveyard; negate the activation, and if you do, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38275183.lua
  - proche (62 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`
  - proche (57 %) : Tutan Mask → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:820`
  - proche (44 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:260`

- **Anti-Spell** `53112492L`
  > Remove 2 Spell Counters on your side of the field to negate the activation of a Spell Card and destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53112492.lua
  - proche (47 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:260`
  - proche (44 %) : Curse of Royal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:828`
  - proche (41 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`

## Pièges NORMAL (15)

- **Huge Revolution** `65396880L`
  > This card can only be activated during your Main Phase when "People Running About", "Oppressed People", and "United Resistance" are face-up on your side of the field. Send all cards in your opponent's hand to the Graveyard and destroy all cards your opponent controls on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c65396880.lua
  - proche (37 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:637`
  - proche (34 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:634`
  - proche (32 %) : Cobraman Sakuzy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:136`

- **Thunder of Ruler** `91781589L`
  > During your opponent's Standby Phase: You can activate this card; there is no Battle Phase this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c91781589.lua
  - proche (39 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:168`
  - proche (36 %) : Gray Wing → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:843`
  - proche (36 %) : Inspection → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:620`

- **Meteorain** `64274292L`
  > During this turn, when your monsters attack with an ATK that is higher than the DEF of your opponent's Defense Position monster, inflict the difference as Battle Damage to your opponent's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64274292.lua
  - proche (59 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:308`
  - proche (40 %) : Spear Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:809`
  - proche (39 %) : Buster Rancher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1114`

- **Pineapple Blast** `90669991L`
  > When you Normal Summon a monster, if your opponent controls more monsters than you do: Destroy your opponent's monsters so that your opponent controls the same number of monsters as you (your opponent chooses which of their monsters are destroyed).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90669991.lua
  - proche (29 %) : Major Riot → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:809`
  - proche (29 %) : Trap Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:142`
  - proche (29 %) : Bottomless Trap Hole → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:494`

- **Secret Barrel** `27053506L`
  > Inflict 200 damage to your opponent for each card in their hand and for each card they control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c27053506.lua
  - proche (45 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:98`
  - proche (41 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:286`
  - proche (40 %) : Gravekeeper's Curse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:219`

- **Physical Double** `63442604L`
  > During your opponent's turn: Target 1 face-up monster your opponent controls; Special Summon 1 "Mirage Token" with the same Level, Type, Attribute, ATK, and DEF as that target. Destroy this Token during the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63442604.lua
  - proche (36 %) : Bottomless Shifting Sand → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:740`
  - proche (36 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:986`
  - proche (35 %) : Summoner of Illusions → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:425`

- **Formation Union** `26931058L`
  > Select and activate 1 of the following effects: ● Equip 1 Union Monster on your side of the field to an appropriate monster on your side of the field as an Equip Spell Card. ● Unequip 1 of your equipped Union Monsters and Special Summon it to your side of the field in face-up Attack Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c26931058.lua
  - proche (38 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:368`
  - proche (38 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:868`
  - proche (37 %) : Stop Defense → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:83`

- **Adhesion Trap Hole** `62325062L`
  > When your opponent Summons a monster(s): Halve that monster(s)'s original ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62325062.lua
  - proche (44 %) : Trap Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:142`
  - proche (44 %) : Bottomless Trap Hole → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:494`
  - proche (28 %) : Fissure → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:56`

- **Amazoness Archers** `67987611L`
  > When an opponent's monster declares an attack, while you control an "Amazoness" monster: Change all monsters your opponent currently controls to face-up Attack Position (Flip Effects are not activated), they lose 500 ATK, also they must attack this turn, if able.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67987611.lua
  - proche (41 %) : Shadow of Eyes → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:271`
  - proche (40 %) : Swords of Revealing Light → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:170`
  - proche (37 %) : Ceasefire → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:281`

- **Dramatic Rescue** `80193355L`
  > Activate only when a card is activated that targets an "Amazoness" monster. Return the targeted monster to its owner's hand and Special Summon 1 other monster from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80193355.lua
  - proche (39 %) : Trap Dustshoot → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:911`
  - proche (33 %) : The Dragon's Bead → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:367`
  - proche (33 %) : Riryoku Field → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:281`

- **Exhausting Spell** `95451366L`
  > Remove all Spell Counters on both sides of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c95451366.lua
  - proche (33 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:70`
  - proche (31 %) : Giant Trunade → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:783`
  - proche (30 %) : Dark Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:50`

- **Hidden Spellbook** `21840375L`
  > During your turn: Target 2 Spell Cards in your Graveyard; shuffle those targets into the Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c21840375.lua
  - proche (35 %) : Fairy Guardian → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:220`
  - proche (28 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:331`
  - proche (25 %) : Lady Panther → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:214`

- **Miracle Restoring** `68334074L`
  > Remove 2 Spell Counters from your side of the field, then target 1 "Dark Magician" or "Buster Blader" in your Graveyard; Special Summon that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c68334074.lua
  - proche (34 %) : The Puppet Magic of Dark Ruler → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:231`
  - proche (30 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:868`
  - proche (29 %) : Elegant Egotist → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:447`

- **Disarmament** `20727787L`
  > Destroy all Equip Cards on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c20727787.lua
  - proche (57 %) : Dark Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:50`
  - proche (56 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:70`
  - proche (45 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:786`

- **The Spell Absorbing Life** `99517131L`
  > Flip all face-down Defense Position Monster Cards on the field face-up. Flip Effects are not activated at this time. Increase your Life Points by 400 points for each Effect Monster Card on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99517131.lua
  - proche (63 %) : Ceasefire → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:281`
  - proche (42 %) : Dancing Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:164`
  - proche (41 %) : Bombardment Beetle → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:442`
