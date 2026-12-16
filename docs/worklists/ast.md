# Scripts à écrire : AST

101 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (9)

- **Weapon Change** `10035717L`
  > Once during each of your Standby Phases: You can pay 700 Life Points, then target 1 Warrior or Machine-Type monster you control; switch the current ATK and DEF of that target until the end of your opponent's next turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10035717.lua
  - proche (48 %) : Bark of Dark Ruler → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:414`
  - proche (38 %) : Senri Eye → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1251`
  - proche (37 %) : Fairy Box → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:229`

- **Talisman of Trap Sealing** `19312169L`
  > You can only activate this card while there is a face-up "Sealmaster Meisei" on your side of the field. While this card is face-up on the field, Trap Cards cannot be activated and the effects of face-up Trap Cards on the field are negated. When "Sealmaster Meisei" is removed from the field, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c19312169.lua
  - proche (44 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:645`
  - proche (42 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:642`
  - proche (40 %) : Ultimate Obedient Fiend → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:651`

- **Dust Barrier** `31476755L`
  > Face-up Normal Monsters on the field are unaffected by your opponent's Spell Cards. This card is destroyed during your second Standby Phase after activation.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31476755.lua
  - proche (36 %) : Bottomless Shifting Sand → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:752`
  - proche (35 %) : Torpedo Fish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`
  - proche (35 %) : Cannonball Spear Shellfish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`

- **Spell Economics** `4259068L`
  > You do not pay Life Points to activate Spell Cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4259068.lua
  - proche (27 %) : Solemn Wishes → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:236`

- **Blessings of the Nile** `30653113L`
  > Each time card(s) are discarded from your hand to the Graveyard by the effect of a card controlled by your opponent, increase your Life Points by 1000 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c30653113.lua
  - proche (57 %) : Minar → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:246`
  - proche (50 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:243`
  - proche (41 %) : Spring of Rebirth → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:81`

- **7** `67048711L`
  > When there are 3 face-up "7" cards on your side of the field, draw 3 cards from your Deck. Then destroy all "7" cards. When this card is sent directly from the field to your Graveyard, increase your Life Points by 700 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67048711.lua
  - proche (48 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:147`
  - proche (46 %) : Skull-Mark Ladybug → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:45`
  - proche (44 %) : Burning Algae → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:40`

- **Level Limit - Area B** `3136426L`
  > Change all face-up Level 4 or higher monsters to Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3136426.lua
  - proche (38 %) : Chorus of Sanctuary → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:744`
  - proche (36 %) : Gravity Bind → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:83`
  - proche (33 %) : Book of Moon → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1317`

- **The Third Sarcophagus** `78697395L`
  > This card can only be placed on the field by the effect of "The First Sarcophagus".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78697395.lua
  - proche (67 %) : Spirit Message "I" → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:464`
  - proche (67 %) : Spirit Message "N" → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:464`
  - proche (67 %) : Spirit Message "A" → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:464`

- **The Second Sarcophagus** `4081094L`
  > This card can only be placed on the field by the effect of "The First Sarcophagus".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4081094.lua
  - proche (67 %) : Spirit Message "I" → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:464`
  - proche (67 %) : Spirit Message "N" → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:464`
  - proche (67 %) : Spirit Message "A" → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:464`

## Magies EQUIP (3)

- **Opti-Camouflage Armor** `44762290L`
  > You can only equip this card to a Level 1 monster. A monster equipped with this card can attack your opponent's Life Points directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44762290.lua
  - proche (53 %) : Mystic Lamp → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:51`
  - proche (53 %) : Jinzo #7 → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:52`
  - proche (50 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:413`

- **Amplifier** `303660L`
  > Equip only to "Jinzo". While this card is equipped, the equipped monster's effect does not negate the effects of its controller's Trap Cards. When this card is removed from the field, destroy the equipped monster. This card's activation and effect cannot be negated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c303660.lua
  - proche (32 %) : Armored Glass → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:542`
  - proche (29 %) : My Body as a Shield → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1150`
  - proche (29 %) : Tutan Mask → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:832`

- **Sword of the Soul-Eater** `5371656L`
  > You can only equip this card to a Level 3 or lower Normal Monster on your side of the field. When you activate this card, Tribute all Normal Monsters (except Tokens) on your side of the field, except the equipped monster. Increase the ATK of the equipped monster by 1000 points for each Normal Monster that you Tributed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c5371656.lua
  - proche (45 %) : Ring of Magnetism → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:413`
  - proche (37 %) : Pyramid Energy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1323`
  - proche (36 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:309`

## Magies FIELD (1)

- **The Sanctuary in the Sky** `56433456L`
  > Battle damage to the controller of a Fairy monster from a battle involving that monster becomes 0.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56433456.lua
  - proche (32 %) : Rod of the Mind's Eye → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:134`
  - proche (27 %) : Cestus of Dagla → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:139`
  - proche (27 %) : Stamping Destruction → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:178`

## Magies NORMAL (11)

- **Burst Stream of Destruction** `17655904L`
  > If you control "Blue-Eyes White Dragon": Destroy all monsters your opponent controls. "Blue-Eyes White Dragon" you control cannot attack the turn you activate this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c17655904.lua
  - proche (40 %) : Raregold Armor → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1292`
  - proche (35 %) : Swords of Revealing Light → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:172`
  - proche (34 %) : Asura Priest → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1013`

- **Monster Gate** `43040603L`
  > Tribute 1 monster; excavate cards from the top of your Deck until you excavate a monster that can be Normal Summoned/Set. Special Summon it, also send the other excavated cards to the GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43040603.lua
  - proche (64 %) : Reasoning → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1202`
  - proche (41 %) : Tribute Doll → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1368`
  - proche (39 %) : Magical Merchant → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:671`

- **Earthquake** `82828051L`
  > Change all face-up monsters on the field to Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82828051.lua
  - proche (50 %) : Dragon Capture Jar → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:163`
  - proche (46 %) : Book of Moon → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1317`
  - proche (44 %) : Dark Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:51`

- **Goblin Thief** `45311864L`
  > Inflict 500 points of damage to your opponent's Life Points and increase your Life Points by 500 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45311864.lua
  - proche (89 %) : Tremendous Fire → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:66`
  - proche (78 %) : Sparks → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:44`
  - proche (78 %) : Final Flame → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:45`

- **Special Hurricane** `42598242L`
  > Discard 1 card from your hand. Destroy all Special Summoned monsters on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c42598242.lua
  - proche (65 %) : Jowgen the Spiritualist → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:409`
  - proche (64 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:811`
  - proche (58 %) : Tribe-Infecting Virus → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:661`

- **Enchanting Fitting Room** `30531525L`
  > Pay 800 LP; excavate the top 4 cards of your Deck and Special Summon all excavated Level 3 or lower Normal Monsters, also, after that, shuffle the rest back into your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c30531525.lua
  - proche (38 %) : Reasoning → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1202`
  - proche (36 %) : Morphing Jar #2 → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:484`
  - proche (29 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:876`

- **The Law of the Normal** `66926224L`
  > You can only activate this card while there are 5 face-up Level 2 or lower Normal Monsters on your side of the field. Both players discard all cards in their hands, and destroy all cards on the field except Level 2 or lower Normal Monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c66926224.lua
  - proche (36 %) : Staunch Defender → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:532`
  - proche (35 %) : Major Riot → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:817`
  - proche (35 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:645`

- **Dark Magic Attack** `2314238L`
  > If you control "Dark Magician": Destroy all Spells and Traps your opponent controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2314238.lua
  - proche (41 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:152`
  - proche (38 %) : Raigeki → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:54`
  - proche (31 %) : 4-Starred Ladybug of Doom → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:95`

- **Delta Attacker** `39719977L`
  > You can only activate this card while there are 3 Normal Monsters of the same name (except Tokens) on your side of the field. The 3 Normal Monsters of the same name can attack your opponent's Life Points directly during the turn this card is activated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39719977.lua
  - proche (44 %) : Secret Pass to the Treasures → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1172`
  - proche (44 %) : Checkmate → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsH.java:200`
  - proche (43 %) : Nightmare Horse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:288`

- **Thousand Energy** `5703682L`
  > Increase the original ATK and DEF of all face-up Level 2 Normal Monsters (except Tokens) on your side of the field by 1000 points until the End Phase. Destroy all Level 2 Normal Monsters on your side of the field during the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c5703682.lua
  - proche (48 %) : Pyramid Energy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1323`
  - proche (41 %) : Shield & Sword → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:429`
  - proche (41 %) : Curse of Aging → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:974`

- **Triangle Power** `32298781L`
  > Increase the original ATK and DEF of all face-up Level 1 Normal Monsters (except Tokens) on your side of the field by 2000 points until the End Phase. Destroy all Level 1 Normal Monsters on your side of the field during the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32298781.lua
  - proche (48 %) : Pyramid Energy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1323`
  - proche (41 %) : Shield & Sword → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:429`
  - proche (41 %) : Curse of Aging → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:974`

## Magies QUICK_PLAY (4)

- **Mystik Wok** `80161395L`
  > Tribute 1 monster. Select either its ATK or DEF and gain that many Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80161395.lua
  - proche (50 %) : Enchanted Javelin → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:174`
  - proche (33 %) : Beast Fangs → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:97`
  - proche (33 %) : Book of Secret Arts → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:98`

- **Enemy Controller** `98045062L`
  > Activate 1 of these effects. ● Target 1 face-up monster your opponent controls; change that target's battle position. ● Tribute 1 monster, then target 1 face-up monster your opponent controls; take control of that target until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98045062.lua
  - proche (52 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:390`
  - proche (42 %) : Shadow Tamer → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:645`
  - proche (41 %) : Otohime → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:994`

- **Order to Charge** `78986941L`
  > Target 1 non-Token Normal Monster you control; Tribute that Normal Monster, and if you do, destroy 1 monster your opponent controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78986941.lua
  - proche (59 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:152`
  - proche (50 %) : Old Vindictive Magician → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:603`
  - proche (38 %) : Trap Hole → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:144`

- **Soul Reversal** `78864369L`
  > Return 1 Flip Effect Monster from your Graveyard to the top of your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c78864369.lua
  - proche (43 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:334`
  - proche (39 %) : Big Eye → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:366`
  - proche (39 %) : Gravekeeper's Servant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:473`

## Monstres FLIP (4)

- **Sonic Jammer** `84550200L` — Niv. 2, WIND MACHINE, 350/650
  > FLIP: Your opponent cannot activate any Spell Cards until the end of the End Phase of the next turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84550200.lua
  - proche (41 %) : Cold Wave → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:700`
  - proche (38 %) : Invader of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:81`
  - proche (35 %) : Giant Orc → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:582`

- **Desertapir** `13409151L` — Niv. 3, EARTH BEAST, 900/300
  > FLIP: Flip 1 face-up monster on the field into face-down Defense Position. You cannot select "Desertapir".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c13409151.lua
  - proche (60 %) : Book of Taiyou → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1166`
  - proche (47 %) : Book of Moon → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1317`
  - proche (44 %) : Bite Shoes → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:99`

- **Spirit Caller** `48659020L` — Niv. 3, LIGHT SPELLCASTER, 1000/1000
  > FLIP: You can Special Summon 1 Level 3 or lower Normal Monster from your Graveyard to your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48659020.lua
  - proche (48 %) : Frontline Base → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:215`
  - proche (44 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:100`
  - proche (44 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:876`

- **Night Assailant** `16226786L` — Niv. 3, DARK FIEND, 200/500
  > FLIP: Target 1 monster your opponent controls; destroy that target. When this card is sent from the hand to the Graveyard: Target 1 Flip Effect Monster in your Graveyard, except this card; return that target to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16226786.lua
  - proche (55 %) : Gale Lizard → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD.java:42`
  - proche (55 %) : Gravekeeper's Guard → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:513`
  - proche (45 %) : Old Vindictive Magician → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:603`

## Monstres à effet (49)

- **The End of Anubis** `65403020L` — Niv. 6, DARK FIEND, 2500/0
  > While this card is face-up on the field, all effects of Spell, Trap, and Monster Cards that target a card(s) in the Graveyard or that activate in the Graveyard are negated.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c65403020.lua
  - proche (38 %) : DNA Surgery → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:742`
  - proche (36 %) : Torpedo Fish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`
  - proche (36 %) : Cannonball Spear Shellfish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`

- **The Agent of Judgment - Saturn** `91345518L` — Niv. 6, LIGHT FAIRY, 2400/0
  > While your Life Points are higher than your opponent's, you can Tribute this card to inflict damage to your opponent equal to the difference. If you do not control a face-up "The Sanctuary in the Sky", this effect is not applied. You cannot conduct your Battle Phase the turn you activate this effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c91345518.lua
  - proche (34 %) : Ameba → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:256`
  - proche (33 %) : Frozen Soul → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:486`
  - proche (32 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:309`

- **The Agent of Wisdom - Mercury** `38730226L` — Niv. 4, LIGHT FAIRY, 0/1700
  > During your Standby Phase, if you controlled this face-up card and had no cards in your hand at the end of the opponent's last End Phase: Draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38730226.lua
  - proche (47 %) : Bottomless Shifting Sand → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:752`
  - proche (38 %) : Inspection → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:628`
  - proche (37 %) : Maharaghi → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:964`

- **The Agent of Creation - Venus** `64734921L` — Niv. 3, LIGHT FAIRY, 1600/0
  > You can pay 500 LP; Special Summon 1 "Mystical Shine Ball" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64734921.lua
  - proche (40 %) : Pinch Hopper → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:96`
  - proche (40 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`
  - proche (40 %) : Frontline Base → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:215`

- **The Agent of Force - Mars** `91123920L` — Niv. 3, LIGHT FAIRY, 0/0
  > This card is unaffected by any Spell Cards. While you control a face-up "The Sanctuary in the Sky" and your Life Points are higher than your opponent's, this card gains ATK and DEF by the difference between your and your opponent's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c91123920.lua
  - proche (32 %) : Torpedo Fish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`
  - proche (32 %) : Cannonball Spear Shellfish → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:56`
  - proche (30 %) : Cyclon Laser → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:309`

- **The Unhappy Girl** `27618634L` — Niv. 2, LIGHT SPELLCASTER, 400/300
  > While this card is in face-up Attack Position on the field, this card is not destroyed as a result of battle. (Damage calculation is applied normally.) A monster that battled with this card cannot change its battle position, except with a card effect, or attack while this card is in face-up Attack Position on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c27618634.lua
  - proche (48 %) : Heart of Clear Water → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:103`
  - proche (34 %) : Prickle Fairy → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:101`
  - proche (33 %) : Spellbinding Circle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:301`

- **Soul-Absorbing Bone Tower** `63012333L` — Niv. 3, DARK ZOMBIE, 400/1500
  > If you control another Zombie-Type monster, your opponent cannot target this card for attacks. Each time a Zombie-Type monster(s) is Special Summoned: Send the top 2 cards of your opponent's Deck to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63012333.lua
  - proche (36 %) : Guardian Ceal → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:659`
  - proche (34 %) : Dark Scorpion - Gorg the Strong → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:139`
  - proche (34 %) : Marauding Captain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:765`

- **The Kick Man** `90407382L` — Niv. 3, DARK ZOMBIE, 1300/300
  > When this card is Special Summoned, you can equip 1 appropriate Equip Spell Card from your Graveyard to this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90407382.lua
  - proche (63 %) : Card of Safe Return → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:258`
  - proche (54 %) : Guardian Elma → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:646`
  - proche (53 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`

- **Vampire Lady** `26495087L` — Niv. 4, DARK ZOMBIE, 1550/1550
  > When this card inflicts battle damage to your opponent: Declare 1 card type (Monster, Spell, or Trap); your opponent sends 1 card of that type from their Deck to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c26495087.lua
  - proche (76 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:714`
  - proche (50 %) : Vampire Lord → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:172`
  - proche (50 %) : Dark Scorpion - Cliff the Trap Remover → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:728`

- **Stone Statue of the Aztecs** `31812496L` — Niv. 4, EARTH ROCK, 300/2000
  > Double any Battle Damage your opponent takes when they attack this monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31812496.lua
  - proche (35 %) : The Bistro Butcher → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:124`
  - proche (35 %) : Gravekeeper's Vassal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:82`
  - proche (33 %) : Amazoness Swords Woman → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:767`

- **Rocket Jumper** `53890795L` — Niv. 3, EARTH ROCK, 1000/800
  > If the only cards on your opponent's side of the field are Defense Position monsters, this card can attack your opponent's Life Points directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53890795.lua
  - proche (65 %) : Black Tyranno → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:43`
  - proche (57 %) : Nightmare Horse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:288`
  - proche (52 %) : Amphibious Bugroth MK-3 → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:52`

- **Avatar of The Pot** `99284890L` — Niv. 3, EARTH ROCK, 1200/1300
  > By sending 1 "Pot of Greed" from your hand to the Graveyard, draw 3 cards from your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99284890.lua
  - proche (50 %) : The Cheerful Coffin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:334`
  - proche (47 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:243`
  - proche (40 %) : Emblem of Dragon Destroyer → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1414`

- **Legendary Jujitsu Master** `25773409L` — Niv. 3, EARTH ROCK, 1300/1800
  > If this Defense Position card battled a monster, at the end of the Damage Step: Place that monster on the top of the Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25773409.lua
  - proche (52 %) : Prickle Fairy → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:101`
  - proche (50 %) : Ryu Kokki → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:89`
  - proche (47 %) : Hyper Hammerhead → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:94`

- **Gear Golem the Moving Fortress** `30190809L` — Niv. 4, EARTH MACHINE, 800/2200
  > Once per turn, during your Main Phase 1: You can pay 800 Life Points; this card can attack your opponent directly this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c30190809.lua
  - proche (52 %) : Sasuke Samurai #2 → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:43`
  - proche (46 %) : Card Shuffle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1085`
  - proche (43 %) : Little-Winguard → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:698`

- **KA-2 Des Scissors** `52768103L` — Niv. 4, DARK MACHINE, 1000/1000
  > When this card destroys a monster and sends it to the Graveyard as a result of battle, inflict damage to your opponent's Life Points equal to the Level of the destroyed monster x 500 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c52768103.lua
  - proche (56 %) : Guardian Angel Joan → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:57`
  - proche (48 %) : Mystical Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:252`
  - proche (46 %) : Woodland Sprite → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:916`

- **Needle Burrower** `98162242L` — Niv. 5, DARK MACHINE, 1700/1700
  > When this card destroys a monster and sends it to the Graveyard as a result of battle, inflict damage to your opponent's Life Points equal to the Level of the destroyed monster x 500 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98162242.lua
  - proche (56 %) : Guardian Angel Joan → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:57`
  - proche (48 %) : Mystical Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:252`
  - proche (46 %) : Woodland Sprite → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:916`

- **Blowback Dragon** `25551951L` — Niv. 6, DARK MACHINE, 2300/1200
  > Once per turn: You can target 1 card your opponent controls; toss a coin 3 times and destroy that target if at least 2 of the results are heads.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25551951.lua
  - proche (87 %) : Barrel Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:215`
  - proche (41 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:646`
  - proche (39 %) : Swarm of Locusts → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:653`

- **Zaborg the Thunder Monarch** `51945556L` — Niv. 5, LIGHT THUNDER, 2400/1000
  > If this card is Tribute Summoned: Target 1 monster on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51945556.lua
  - proche (77 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:786`
  - proche (60 %) : Cyber Raider → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:105`
  - proche (60 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`

- **Atomic Firefly** `87340664L` — Niv. 1, LIGHT INSECT, 100/200
  > When this face-up card on the field attacks or is attacked and it is destroyed as a result of battle, the player who destroyed it takes 1000 points of damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c87340664.lua
  - proche (35 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`
  - proche (33 %) : Mask of Dispel → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:482`
  - proche (32 %) : Ryu-Kishin Clown → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:713`

- **Mermaid Knight** `24435369L` — Niv. 4, WATER AQUA, 1500/700
  > While "Umi" is face-up on the field, this card can attack twice during the same Battle Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24435369.lua
  - proche (50 %) : Mataza the Zapper → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:62`
  - proche (47 %) : Amphibious Bugroth MK-3 → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:52`
  - proche (41 %) : Hayabusa Knight → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:159`

- **Piranha Army** `50823978L` — Niv. 2, WATER FISH, 800/200
  > The Battle Damage this card inflicts by attacking your opponent's Life Points directly is doubled.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50823978.lua
  - proche (50 %) : Masked Sorcerer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:122`
  - proche (42 %) : Rod of the Mind's Eye → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:134`
  - proche (42 %) : Amphibious Bugroth MK-3 → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:52`

- **Two Thousand Needles** `83228073L` — Niv. 5, EARTH BEAST, 2000/1800
  > When this Defense Position card is attacked and the ATK of the attacking monster is lower than the DEF of this card, destroy the attacking monster at the end of the Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c83228073.lua
  - proche (89 %) : Thousand Needles → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:108`
  - proche (57 %) : Des Kangaroo → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:74`
  - proche (54 %) : Destruction Punch → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:555`

- **Disc Fighter** `19612721L` — Niv. 4, EARTH WARRIOR, 1000/1000
  > If this card attacks a Defense Position monster with DEF 2000 or more, destroy the monster with this card's effect without applying damage calculation.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c19612721.lua
  - proche (44 %) : Des Kangaroo → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:74`
  - proche (39 %) : Sasuke Samurai → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:619`
  - proche (38 %) : Buster Rancher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1126`

- **Arcane Archer of the Forest** `55001420L` — Niv. 3, EARTH WARRIOR, 900/1400
  > While there is a Plant-Type monster on your side of the field, this card cannot be attacked. By Tributing 1 Plant-Type monster on your side of the field, destroy 1 Spell or Trap Card on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55001420.lua
  - proche (43 %) : Thunder Nyan Nyan → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:895`
  - proche (42 %) : Moisture Creature → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:381`
  - proche (37 %) : Throwstone Unit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:752`

- **Lady Ninja Yae** `82005435L` — Niv. 3, WIND WARRIOR, 1100/200
  > By discarding 1 WIND monster from your hand to the Graveyard, return all Spell and Trap Cards on your opponent's side of the field to the owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82005435.lua
  - proche (47 %) : Giant Trunade → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:808`
  - proche (46 %) : Moisture Creature → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:381`
  - proche (42 %) : A Wingbeat of Giant Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:151`

- **Goblin King** `18590133L` — Niv. 1, DARK FIEND, 0/0
  > While you control another Fiend-Type monster, this card cannot be attacked. The ATK and DEF of this card are each equal to the number of Fiend-Type monsters on the field (excluding this card) x 1000.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18590133.lua
  - proche (37 %) : Dark Energy → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:99`
  - proche (37 %) : Winged Minion → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:688`
  - proche (36 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:100`

- **Solar Flare Dragon** `45985838L` — Niv. 4, FIRE PYRO, 1500/1000
  > While you control another Pyro-Type monster, this card cannot be attacked. During each of your End Phases: Inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45985838.lua
  - proche (38 %) : Falling Down → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsH.java:172`
  - proche (36 %) : Robbin' Goblin → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:127`
  - proche (35 %) : Cave Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:839`

- **White Magician Pikeru** `81383947L` — Niv. 2, LIGHT SPELLCASTER, 1200/0
  > During your Standby Phase, increase your Life Points by 400 points for each monster on your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81383947.lua
  - proche (71 %) : Gift of The Mystical Elf → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:76`
  - proche (55 %) : Cure Mermaid → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:166`
  - proche (50 %) : Spirit of the Breeze → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:164`

- **Archlord Zerato** `18378582L` — Niv. 8, LIGHT FAIRY, 2800/2300
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by Tributing 1 face-up "Warrior of Zera" on your side of the field while "The Sanctuary in the Sky" is on the field. If "The Sanctuary in the Sky" is on your side of the field, by discarding 1 LIGHT Monster Card from your hand to the Graveyard, destroy all monsters on your opponent's side of the field. If "The Sanctuary in the Sky" is not on your side of the field, this effect is not applied.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18378582.lua
  - proche (37 %) : Gigantes → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:93`
  - proche (36 %) : Gradius' Option → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:902`
  - proche (35 %) : Chaos Sorcerer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:73`

- **Spirit of the Pharaoh** `25343280L` — Niv. 6, LIGHT ZOMBIE, 2500/2000
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by the effect of "The First Sarcophagus". When this card is Special Summoned, you can Special Summon up to 4 Level 2 or lower Zombie-Type Normal Monsters from your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25343280.lua
  - proche (52 %) : Marauding Captain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:765`
  - proche (43 %) : Vampiric Orchis → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:184`
  - proche (41 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:100`

- **Theban Nightmare** `51838385L` — Niv. 4, LIGHT FIEND, 1500/500
  > Gains 1500 ATK while you have no cards in your hand nor in your Spell & Trap Zones.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51838385.lua
  - proche (27 %) : Mage Power → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:100`
  - proche (27 %) : Dust Tornado → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:361`
  - proche (26 %) : Muka Muka → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:289`

- **Aswan Apparition** `88236094L` — Niv. 3, DARK FIEND, 500/500
  > If this card inflicts Battle Damage to your opponent's Life Points, you can return 1 Trap Card from your Graveyard to the top of your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88236094.lua
  - proche (62 %) : Drill Bug → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:181`
  - proche (57 %) : Masked Sorcerer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:122`
  - proche (47 %) : Dark Scorpion - Gorg the Strong → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:139`

- **Protector of the Sanctuary** `24221739L` — Niv. 4, EARTH FIEND, 1100/1900
  > Your opponent cannot draw cards except during Draw Phases.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24221739.lua
  - proche (33 %) : Invader of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:81`
  - proche (33 %) : Reckless Greed → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:946`
  - proche (25 %) : Upstart Goblin → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:797`

- **Nubian Guard** `51616747L` — Niv. 2, FIRE WARRIOR, 500/500
  > If this card inflicts Battle Damage to your opponent's Life Points, you can return 1 Continuous Spell Card from your Graveyard to the top of your Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51616747.lua
  - proche (59 %) : Drill Bug → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:181`
  - proche (55 %) : Masked Sorcerer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:122`
  - proche (50 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:714`

- **Legacy Hunter** `87010442L` — Niv. 4, EARTH WARRIOR, 1000/1500
  > When this card attacks a face-down Defense Position monster and destroys it and sends it to the Graveyard as a result of battle, your opponent returns 1 random card from their hand to their Deck. Their Deck is then shuffled.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c87010442.lua
  - proche (44 %) : Mystical Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:252`
  - proche (43 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:714`
  - proche (41 %) : Keldo → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:36`

- **Sand Gambler** `50593156L` — Niv. 3, LIGHT SPELLCASTER, 300/1600
  > Toss a coin 3 times. If all 3 results are Heads, destroy all monsters on your opponent's side of the field. If all 3 results are Tails, destroy all monsters on your side of the field. You can only activate this effect once per turn, during your Main Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50593156.lua
  - proche (44 %) : Barrel Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:215`
  - proche (34 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:169`
  - proche (33 %) : Staunch Defender → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:532`

- **3-Hump Lacooda** `86988864L` — Niv. 3, EARTH BEAST, 500/1500
  > If there are 3 face-up "3-Hump Lacooda" cards on your side of the field, Tribute 2 of them to draw 3 cards.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c86988864.lua
  - proche (33 %) : Hysteric Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:139`
  - proche (32 %) : Needle Ceiling → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:890`
  - proche (30 %) : Thunder Nyan Nyan → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:895`

- **Ghost Knight of Jackal** `13386503L` — Niv. 5, EARTH BEAST_WARRIOR, 1700/1600
  > You can Special Summon an opponent's monster that is destroyed and sent to the Graveyard by this card as a result of battle to your side of the field in face-up Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c13386503.lua
  - proche (68 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:459`
  - proche (52 %) : UFO Turtle → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:684`
  - proche (52 %) : Shining Angel → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:824`

- **Absorbing Kid from the Sky** `49771608L` — Niv. 4, LIGHT FAIRY, 1300/1000
  > When this card destroys a monster and sends it to the Graveyard as a result of battle, increase your Life Points by the Level of the destroyed monster x 300 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49771608.lua
  - proche (57 %) : Guardian Angel Joan → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:57`
  - proche (53 %) : Skull-Mark Ladybug → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:45`
  - proche (50 %) : Granadora → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:30`

- **Elephant Statue of Blessing** `85166216L` — Niv. 3, EARTH ROCK, 1500/0
  > When this card is sent from your hand to your Graveyard by an opponent's card effect: You gain 2000 Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c85166216.lua
  - proche (59 %) : Burning Algae → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:40`
  - proche (56 %) : Fear from the Dark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:763`
  - proche (55 %) : The Immortal of Thunder → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:147`

- **Elephant Statue of Disaster** `12160911L` — Niv. 3, EARTH ROCK, 1500/0
  > When this card is sent from your hand to your Graveyard by an opponent's card effect: Inflict 2000 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12160911.lua
  - proche (65 %) : Minar → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:246`
  - proche (59 %) : Fear from the Dark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:763`
  - proche (55 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:660`

- **Emissary of the Afterlife** `75043725L` — Niv. 4, DARK FIEND, 1600/600
  > When this card is sent from the field to the Graveyard: Each player adds 1 Level 3 or lower Normal Monster from their Deck to their hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75043725.lua
  - proche (42 %) : Horn of the Unicorn → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:664`
  - proche (39 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:100`
  - proche (39 %) : Fusion Gate → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:647`

- **Grave Protector** `11448373L` — Niv. 4, DARK FIEND, 0/2000
  > Any monster destroyed by battle is shuffled into the Deck instead of going to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11448373.lua
  - proche (29 %) : Banisher of the Light → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:341`

- **Double Coston** `44436472L` — Niv. 4, DARK ZOMBIE, 1700/1650
  > This card can be treated as 2 Tributes for the Tribute Summon of a DARK monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44436472.lua
  - proche (42 %) : Great Maju Garzett → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:121`
  - proche (41 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:786`
  - proche (35 %) : Maju Garzett → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:113`

- **Regenerating Mummy** `70821187L` — Niv. 4, DARK ZOMBIE, 1800/1500
  > When this card is sent from your hand to your Graveyard by an opponent's card effect: Return this card to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70821187.lua
  - proche (67 %) : Fear from the Dark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:763`
  - proche (53 %) : Despair from the Dark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:760`
  - proche (50 %) : Burning Algae → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:40`

- **Man-Thro' Tro'** `43714890L` — Niv. 4, EARTH BEAST_WARRIOR, 1000/1000
  > By Tributing 1 Normal Monster (except a Token) on your side of the field, inflict 800 points of damage to your opponent's Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43714890.lua
  - proche (69 %) : Mass Driver → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1243`
  - proche (47 %) : Sparks → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:44`
  - proche (47 %) : Final Flame → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:45`

- **King of the Swamp** `79109599L` — Niv. 3, WATER AQUA, 500/1100
  > This card can be used as a substitute for any 1 Fusion Material whose name is specifically listed on the Fusion Monster Card, but the other Fusion Material(s) must be correct. You can discard this card to the Graveyard; add 1 "Polymerization" from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c79109599.lua
  - proche (35 %) : Thunder Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:222`
  - proche (32 %) : Senju of the Thousand Hands → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:765`
  - proche (32 %) : Sangan → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:138`

- **Emissary of the Oasis** `6103294L` — Niv. 3, LIGHT SPELLCASTER, 600/400
  > While a face-up Level 3 or lower Normal Monster is on your side of the field, your opponent cannot select this card as an attack target. While this card is face-up on your side of the field, any Battle Damage to the controller of this card from battle involving a Level 3 or lower Normal Monster becomes 0.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6103294.lua
  - proche (41 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:876`
  - proche (37 %) : Gravekeeper's Assailant → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:241`
  - proche (34 %) : Rod of the Mind's Eye → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:134`

- **Mazera DeVille** `6133894L` — Niv. 8, DARK FIEND, 2800/2300
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by Tributing 1 face-up "Warrior of Zera" on your side of the field while "Pandemonium" is on the field. If "Pandemonium" is on your side of the field when you Special Summon this card, your opponent discards 3 random cards from their hand. If "Pandemonium" is not on your side of the field, this effect is not applied.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6133894.lua
  - proche (39 %) : Marauding Captain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:765`
  - proche (39 %) : Silpheed → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:102`
  - proche (37 %) : Decayed Commander → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:563`

## Pièges CONTINUOUS (10)

- **Backfire** `82705573L`
  > If a face-up FIRE monster(s) you control is destroyed and sent to the GY: Inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82705573.lua
  - proche (44 %) : Cannon Soldier → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:188`
  - proche (41 %) : Coffin Seller → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:781`
  - proche (37 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:152`

- **Talisman of Spell Sealing** `71983925L`
  > You can only activate this card while there is a face-up "Sealmaster Meisei" on your side of the field. While this card is face-up on the field, Spell Cards cannot be activated and the effects of face-up Spell Cards on the field are negated. When "Sealmaster Meisei" is removed from the field, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71983925.lua
  - proche (44 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:645`
  - proche (42 %) : Gust → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:642`
  - proche (40 %) : Ultimate Obedient Fiend → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:651`

- **Wall of Revealing Light** `17078030L`
  > Activate by paying any multiple of 1000 Life Points. Monsters your opponent controls cannot attack if their ATK is less than or equal to the amount you paid.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c17078030.lua
  - proche (32 %) : Gravity Axe - Grarl → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:111`
  - proche (28 %) : Boar Soldier → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:776`
  - proche (27 %) : Ring of Destruction → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:872`

- **Ninjitsu Art of Transformation** `70861343L`
  > Activate this card by Tributing 1 face-up "Ninja" monster; Special Summon 1 Beast, Winged Beast, or Insect monster from your hand or Deck whose Level is less than or equal to the Level the Tributed monster had on the field +3. When this card leaves the field, destroy that monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c70861343.lua
  - proche (40 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:390`
  - proche (38 %) : Insect Imitation → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:132`
  - proche (36 %) : Throwstone Unit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:752`

- **The First Sarcophagus** `31076103L`
  > During each of your opponent's End Phases, place 1 card face-up on your side of the field from your hand or Deck in this order: "The Second Sarcophagus", "The Third Sarcophagus". If 1 Sarcophagus card is removed from your side of the field, all of them on your side of the field are sent to the Graveyard. When you have all 3 Sarcophagus cards on your side of the field, send all Sarcophagus cards on your side of the field to the Graveyard to Special Summon 1 "Spirit of the Pharaoh" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c31076103.lua
  - proche (40 %) : Destiny Board → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:462`
  - proche (35 %) : Spiritual Energy Settle Machine → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:585`
  - proche (33 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:100`

- **Judgment of the Desert** `4869446L`
  > The Battle Positions of face-up monsters that are flipped face-up after activation of this card cannot be changed, except with a card effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c4869446.lua
  - proche (35 %) : Final Attack Orders → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:419`
  - proche (28 %) : Metalsilver Armor → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1303`
  - proche (27 %) : Gora Turtle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:614`

- **Human-Wave Tactics** `30353551L`
  > During the End Phase of each turn, select a number of Level 2 or lower Normal Monsters from your Deck equal to the number of your Level 2 or lower Normal Monsters destroyed as a result of battle during that turn, and Special Summon them to your side of the field. The Deck is then shuffled.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c30353551.lua
  - proche (40 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:876`
  - proche (36 %) : Infinite Dismissal → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:714`
  - proche (36 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:459`

- **Des Counterblow** `39131963L`
  > Destroy any monster that inflicts Battle Damage to a player's Life Points by attacking directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39131963.lua

- **Labyrinth of Nightmare** `66526672L`
  > Once per turn, during each player's End Phase: Change the battle positions of all face-up monsters the turn player controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c66526672.lua
  - proche (39 %) : Little-Winguard → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:698`
  - proche (37 %) : Asura Priest → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1013`
  - proche (29 %) : Guardian Sphinx → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:694`

- **Soul Resurrection** `92924317L`
  > Activate this card by targeting 1 Normal Monster in your Graveyard; Special Summon it in Defense Position. When this card leaves the field, destroy that monster. When that monster is destroyed, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c92924317.lua
  - proche (77 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:390`
  - proche (54 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:375`
  - proche (45 %) : Autonomous Action Unit → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1272`

## Pièges COUNTER (1)

- **Armor Break** `79649195L`
  > Negate the activation of an Equip Spell Card and destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c79649195.lua
  - proche (54 %) : Magic Jammer → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:263`
  - proche (50 %) : Anti-Spell → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:520`
  - proche (50 %) : Curse of Royal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:840`

## Pièges NORMAL (9)

- **Micro Ray** `18190572L`
  > Target 1 face-up monster on the field; that target's DEF becomes 0 until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18190572.lua
  - proche (63 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:686`
  - proche (53 %) : Mask of Weakness → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:74`
  - proche (47 %) : The Reliable Guardian → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:691`

- **Light of Judgment** `44595286L`
  > If "The Sanctuary in the Sky" is on the field: Discard 1 LIGHT monster to the GY; apply 1 of the following effects. ● Look at your opponent's hand and discard 1 card from their hand. ● Send 1 card your opponent controls to the GY.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44595286.lua
  - proche (39 %) : Smoke Grenade of the Thief → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:117`
  - proche (37 %) : Dark Coffin → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:909`
  - proche (34 %) : Tribe-Infecting Virus → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:661`

- **Solar Ray** `44472639L`
  > Inflict 600 points of damage to your opponent's Life Points for each face-up LIGHT monster on your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44472639.lua
  - proche (69 %) : Mass Driver → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1243`
  - proche (56 %) : Gift of The Mystical Elf → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:76`
  - proche (48 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:101`

- **Beckoning Light** `16255442L`
  > Discard your entire hand, then for each card you discarded to the GY by this effect, add 1 LIGHT monster from your GY to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c16255442.lua
  - proche (41 %) : Thunder Dragon → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:222`
  - proche (36 %) : Helping Robo for Combat → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:788`
  - proche (36 %) : Electric Snake → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:243`

- **Draining Shield** `43250041L`
  > When an opponent's monster declares an attack: Target the attacking monster; negate that attack, and if you do, gain LP equal to that target's ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43250041.lua
  - proche (62 %) : Magic Cylinder → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:106`
  - proche (53 %) : Sakuretsu Armor → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:428`
  - proche (41 %) : Jam Defender → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:250`

- **Dora of Fate** `67464807L`
  > You can only activate this card during your opponent's turn. Select 1 face-up monster on your opponent's side of the field. When you Normal Summon a monster that is 1 Level lower than the selected monster during your next turn, inflict damage to your opponent's Life Points equal to the Level of the selected monster x 500 points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67464807.lua
  - proche (49 %) : Secret Pass to the Treasures → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1172`
  - proche (44 %) : Staunch Defender → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:532`
  - proche (44 %) : The Secret of the Bandit → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:291`

- **Curse of Anubis** `66742250L`
  > Change all Effect Monsters on the field to Defense Position. Until the end of this turn, the original DEF of those monsters becomes 0, also their battle positions cannot be changed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c66742250.lua
  - proche (44 %) : Dragon Capture Jar → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:163`
  - proche (38 %) : Giant Orc → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:582`
  - proche (37 %) : Final Attack Orders → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:419`

- **Desert Sunlight** `93747864L`
  > All monsters on your side of the field are changed to face-up Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93747864.lua
  - proche (47 %) : Final Attack Orders → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:419`
  - proche (38 %) : Needle Ceiling → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:890`
  - proche (37 %) : D. Tribe → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1025`

- **Order to Smash** `39019325L`
  > Target 1 Level 2 or lower non-Token Normal Monster you control; Tribute that Normal Monster, and if you do, destroy up to 2 Spells/Traps your opponent controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39019325.lua
  - proche (48 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:152`
  - proche (40 %) : Old Vindictive Magician → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:603`
  - proche (33 %) : Possessed Dark Soul → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:680`
