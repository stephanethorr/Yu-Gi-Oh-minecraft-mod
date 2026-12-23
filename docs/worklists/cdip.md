# Scripts à écrire : CDIP

60 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (2)

- **Degenerate Circuit** `36995273L`
  > The controller of this card pays 500 Life Points during each of their Standby Phases (this is not optional). Monster Cards that would be returned from the field to the hand are removed from play instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36995273.lua
  - proche (36 %) : Mask of Dispel → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:474`
  - proche (34 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:614`
  - proche (34 %) : Darkbishop Archfiend → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsH.java:55`

- **Senet Switch** `63394872L`
  > Once per turn, during your Main Phase, you can move 1 monster on your side of the field to an adjacent (horizontal) unoccupied Monster Card Zone.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63394872.lua
  - proche (41 %) : Coach Goblin → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:137`
  - proche (41 %) : Gear Golem the Moving Fortress → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:86`
  - proche (40 %) : Little-Winguard → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:697`

## Magies NORMAL (6)

- **Corruption Cell "A"** `2561846L`
  > Place 1 A-Counter on 1 face-up monster on your opponent's side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2561846.lua
  - proche (47 %) : Solar Ray → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:44`
  - proche (47 %) : Rafflesia Seduction → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:100`
  - proche (47 %) : Mass Driver → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1249`

- **Flash of the Forbidden Spell** `39956951L`
  > Activate only when all of your opponent's Monster Card Zones are occupied by monsters. Destroy all monsters on your opponent's side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39956951.lua
  - proche (41 %) : Torrential Tribute → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:102`
  - proche (41 %) : Ojama Delta Hurricane!! → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:137`
  - proche (39 %) : Impenetrable Formation → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsG.java:75`

- **Ritual Foregone** `65450690L`
  > Pay 1000 LP; Special Summon 1 Ritual Monster from your hand, but it cannot attack, also destroy it during the End Phase. You can only activate 1 "Ritual Foregone" per turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c65450690.lua
  - proche (43 %) : Fake Hero → `engine/src/main/java/com/ygocraft/cards/potd/PotdScriptsB.java:150`
  - proche (42 %) : Summoner of Illusions → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:418`
  - proche (40 %) : Boss Rush → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsB.java:285`

- **Instant Fusion** `1845204L`
  > Pay 1000 LP; Special Summon 1 Level 5 or lower Fusion Monster from your Extra Deck, but it cannot attack, also it is destroyed during the End Phase. (This is treated as a Fusion Summon.) You can only activate 1 "Instant Fusion" per turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1845204.lua
  - proche (49 %) : Summoner of Illusions → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:418`
  - proche (48 %) : Rescue Cat → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsE.java:171`
  - proche (43 %) : Magical Scientist → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:768`

- **Counter Cleaner** `38834303L`
  > Pay 500 Life Points. Remove all counters from the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38834303.lua
  - proche (38 %) : Exhausting Spell → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:526`
  - proche (38 %) : Token Thanksgiving → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:168`
  - proche (38 %) : Mega Ton Magical Cannon → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:490`

- **Linear Accelerator Cannon** `64238008L`
  > Tribute 1 monster and inflict damage to your opponent equal to half that monster's original ATK. If you activate this card, you cannot activate any other Spell Cards this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64238008.lua
  - proche (52 %) : Misfortune → `engine/src/main/java/com/ygocraft/cards/eoj/EojScriptsA.java:171`
  - proche (48 %) : Spiritual Fire Art - Kurenai → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsB.java:64`
  - proche (47 %) : Inferno Fire Blast → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:126`

## Magies QUICK_PLAY (4)

- **Chain Strike** `91623717L`
  > Activate only as Chain Link 2 or higher; inflict 400 damage to your opponent times the Chain Link number of this card. You cannot activate this card if multiple cards/effects with the same name are in that Chain.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c91623717.lua
  - proche (36 %) : Cursed Seal of the Forbidden Spell → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:97`
  - proche (35 %) : Spatial Collapse → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:80`
  - proche (34 %) : Blasting the Ruins → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:130`

- **Miraculous Rebirth** `37011715L`
  > Activate only as Chain Link 4 or higher. Select 1 monster from either player's Graveyard and Special Summon it. You cannot activate this card if multiple cards/effects with the same name are in that Chain.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37011715.lua
  - proche (46 %) : Dimension Distortion → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:185`
  - proche (45 %) : Symbol of Heritage → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:336`
  - proche (39 %) : The League of Uniform Nomenclature → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsA.java:273`

- **Mystical Wind Typhoon** `63516460L`
  > Activate only as Chain Link 3 or higher. Destroy 1 Spell or Trap Card on the field. You cannot activate this card if multiple cards/effects with the same name are in that Chain.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63516460.lua
  - proche (38 %) : Cursed Seal of the Forbidden Spell → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:97`
  - proche (37 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:640`
  - proche (36 %) : Prohibition → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:750`

- **Level Down!?** `90500169L`
  > Select 1 face-up "LV" on the field to activate this card. Return the selected card to its owner's Deck and Special Summon 1 monster from the owner's Graveyard to their side of the field with the same name but lower "LV" (ignoring the Summoning conditions).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90500169.lua
  - proche (46 %) : The League of Uniform Nomenclature → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsA.java:273`
  - proche (44 %) : Serpentine Princess → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:875`
  - proche (40 %) : Common Soul → `engine/src/main/java/com/ygocraft/cards/potd/PotdScriptsD.java:163`

## Monstres d'Extra Deck (FUSION) (2)

- **Cyberdark Dragon** `40418351L` — Niv. 8, DARK MACHINE, 1000/1000
  > "Cyberdark Horn" + "Cyberdark Edge" + "Cyberdark Keel" This monster cannot be Special Summoned except by Fusion Summon. When this monster is Special Summoned, select 1 Dragon-Type monster in your Graveyard and equip it to this card. This card gains ATK equal to the equipped card's ATK. This card gains 100 ATK for each Monster Card in your Graveyard. If this card would be destroyed by battle, the equipped monster is destroyed instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40418351.lua
  - proche (43 %) : Elemental HERO Shining Flare Wingman → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:184`
  - proche (39 %) : Masked Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:67`
  - proche (38 %) : Elemental HERO Shining Phoenix Enforcer → `engine/src/main/java/com/ygocraft/cards/eoj/EojScriptsB.java:158`

- **Cyber Ogre 2** `37057012L` — Niv. 7, EARTH MACHINE, 2600/1900
  > "Cyber Ogre" + "Cyber Ogre" A Fusion Summon of this monster can only be conducted with the above Fusion Material Monsters. When this card attacks, it gains ATK equal to half the ATK of the attack target, during damage calculation only.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37057012.lua
  - proche (47 %) : Metalmorph → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsD.java:87`
  - proche (41 %) : D.3.S. Frog → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:166`
  - proche (38 %) : Cyber End Dragon → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsA.java:72`

## Monstres à effet (34)

- **Cyberdark Horn** `41230939L` — Niv. 4, DARK MACHINE, 800/800
  > If this card is Normal Summoned: Target 1 Level 3 or lower Dragon monster in your GY; equip that Dragon monster to this card. Gains ATK equal to the original ATK of the monster equipped to it by this effect. If this card attacks a Defense Position monster, inflict piercing battle damage. If this card would be destroyed by battle, destroy the monster equipped to it by its effect, instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41230939.lua
  - proche (43 %) : Big Bang Shot → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1319`
  - proche (38 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:456`
  - proche (38 %) : Z-Metal Tank → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:101`

- **Cyberdark Edge** `77625948L` — Niv. 4, DARK MACHINE, 800/800
  > If this card is Normal Summoned: Target 1 Level 3 or lower Dragon monster in your GY; equip that Dragon monster to this card. Gains ATK equal to the original ATK of the monster equipped to it by this effect. This card can attack directly. If it does using this effect, its ATK is halved during damage calculation only. If this card would be destroyed by battle, destroy the monster equipped to it by its effect, instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77625948.lua
  - proche (39 %) : Metalmorph → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsD.java:87`
  - proche (37 %) : Z-Metal Tank → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:101`
  - proche (37 %) : Doitsu → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:153`

- **Cyberdark Keel** `3019642L` — Niv. 4, DARK MACHINE, 800/800
  > If this card is Normal Summoned: Target 1 Level 3 or lower Dragon monster in your GY; equip that Dragon monster to this card. Gains ATK equal to the original ATK of the monster equipped to it by this effect. If this card destroys an opponent's monster by battle: Inflict 300 damage to your opponent. If this card would be destroyed by battle, destroy the monster equipped to it by its effect, instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3019642.lua
  - proche (40 %) : D - Chain → `engine/src/main/java/com/ygocraft/cards/potd/PotdScriptsB.java:256`
  - proche (39 %) : Blast with Chain → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:456`
  - proche (38 %) : Inferno Fire Blast → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:126`

- **Cyber Ogre** `64268668L` — Niv. 5, EARTH MACHINE, 1900/1200
  > By discarding this card from your hand to the Graveyard, negate 1 battle involving a "Cyber Ogre" on your side of the field, and it gains 2000 ATK until the end of its next battle. This effect can be activated during either player's turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c64268668.lua
  - proche (41 %) : Curse of Aging → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:984`
  - proche (36 %) : Forced Ceasefire → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:103`
  - proche (35 %) : Power Bond → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsC.java:93`

- **Cyber Esper** `91663373L` — Niv. 4, FIRE MACHINE, 1200/1800
  > While this card is in face-up Attack Position, you can look at every card your opponent draws.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c91663373.lua
  - proche (40 %) : Ancient Gear → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsB.java:225`
  - proche (38 %) : Gravekeeper's Assailant → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:241`
  - proche (37 %) : Shadowslayer → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:93`

- **Allure Queen LV3** `87257460L` — Niv. 3, DARK SPELLCASTER, 500/500
  > Once per turn, during your Main Phase, you can select 1 Level 3 or lower monster on your opponent's side of the field and equip it to this card. (Only 1 card at a time can be equipped due to this effect.) If this card would be destroyed by battle, the equipped monster is destroyed instead. During your Standby Phase, by sending this card to the Graveyard while it's equipped due to its effect, Special Summon 1 "Allure Queen LV5" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c87257460.lua
  - proche (44 %) : Second Goblin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:160`
  - proche (44 %) : Metallizing Parasite - Lunatite → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:128`
  - proche (42 %) : Burning Beast → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:128`

- **Allure Queen LV5** `23756165L` — Niv. 5, DARK SPELLCASTER, 1000/1000
  > Once per turn, during your Main Phase, if this card was Special Summoned by the effect of "Allure Queen LV3", you can select 1 Level 5 or lower monster on your opponent's side of the field and equip it to this card. (Only 1 card at a time can be equipped due to this effect.) If this card would be destroyed by battle, the equipped monster is destroyed instead. During your Standby Phase, by sending this card to the Graveyard while it's equipped due to its effect, Special Summon 1 "Allure Queen LV7" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23756165.lua
  - proche (43 %) : Second Goblin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:160`
  - proche (42 %) : Metallizing Parasite - Lunatite → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:128`
  - proche (41 %) : Burning Beast → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:128`

- **Allure Queen LV7** `50140163L` — Niv. 7, DARK SPELLCASTER, 1500/1500
  > Once per turn, during your Main Phase, if this card was Special Summoned by the effect of "Allure Queen LV5", you can select 1 monster on your opponent's side of the field and equip it to this card. (Only 1 card at a time can be equipped due to this effect.) If this card would be destroyed by battle, the equipped monster is destroyed instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50140163.lua
  - proche (47 %) : Second Goblin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:160`
  - proche (46 %) : Metallizing Parasite - Lunatite → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:128`
  - proche (45 %) : Burning Beast → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:128`

- **Dark Lucius LV4** `85313220L` — Niv. 4, EARTH FIEND, 1000/300
  > Negate the effects of your opponent's monsters destroyed by battle with this card. Once per turn, during the Standby Phase of your next turn after this card has destroyed a monster by battle: You can send this card to the GY; Special Summon 1 "Dark Lucius LV6" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c85313220.lua
  - proche (58 %) : Dark Mimic LV1 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:174`
  - proche (50 %) : Silent Swordsman LV5 → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsF.java:71`
  - proche (50 %) : Horus the Black Flame Dragon LV6 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:157`

- **Dark Lucius LV6** `12817939L` — Niv. 6, EARTH FIEND, 1700/600
  > If this card was Special Summoned by the effect of "Dark Lucius LV4", negate the effects of your opponent's monsters destroyed by battle with this card. Once per turn, during the Standby Phase of your next turn after this card negated your opponent's monster effect by this effect: You can send this card to the GY; Special Summon 1 "Dark Lucius LV8" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12817939.lua
  - proche (54 %) : Dark Mimic LV1 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:174`
  - proche (50 %) : Silent Swordsman LV3 → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:61`
  - proche (47 %) : Vampire Lord → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:158`

- **Dark Lucius LV8** `58206034L` — Niv. 8, EARTH FIEND, 2800/900
  > If this card was Special Summoned by the effect of "Dark Lucius LV6", banish your opponent's monsters destroyed by battle with this card, also negate their effects.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c58206034.lua
  - proche (38 %) : Dark Mimic LV3 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:181`
  - proche (35 %) : Dark Ruler Ha Des → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:671`
  - proche (34 %) : Ultimate Insect LV7 → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsG.java:48`

- **Stray Asmodian** `86209650L` — Niv. 3, FIRE FIEND, 1300/1700
  > When this card is destroyed and sent to the Graveyard by battle, both players gain 800 Life Points.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c86209650.lua
  - proche (57 %) : Mecha-Dog Marron → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:130`
  - proche (55 %) : Royal Knight → `engine/src/main/java/com/ygocraft/cards/eoj/EojScriptsB.java:275`
  - proche (53 %) : Skull-Mark Ladybug → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:45`

- **Abaki** `12694768L` — Niv. 4, FIRE FIEND, 1700/1100
  > When this card is destroyed and sent to the Graveyard by battle, both players take 500 damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12694768.lua
  - proche (68 %) : Mecha-Dog Marron → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:130`
  - proche (65 %) : Mine Golem → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:100`
  - proche (53 %) : Winged Kuriboh → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:80`

- **Flame Ogre** `58098303L` — Niv. 7, FIRE FIEND, 2400/1700
  > This card cannot be Special Summoned. When this card is Normal Summoned, draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c58098303.lua
  - proche (67 %) : Sacred Crane → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD.java:29`
  - proche (58 %) : Molten Zombie → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:107`
  - proche (50 %) : Rare Metal Dragon → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsJ.java:102`

- **Snipe Hunter** `84290642L` — Niv. 4, DARK FIEND, 1500/600
  > You can discard 1 card, then target 1 card on the field; roll a six-sided die, and destroy that target unless you roll a 1 or 6.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84290642.lua
  - proche (50 %) : Dark World Lightning → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsA.java:198`
  - proche (47 %) : Raigeki Break → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:993`
  - proche (45 %) : Exiled Force → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:787`

- **Blast Asmodian** `11685347L` — Niv. 3, FIRE FIEND, 1000/300
  > If any Spell or Trap Card(s) are Chained, inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c11685347.lua
  - proche (46 %) : Gravekeeper's Curse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:220`
  - proche (45 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:43`
  - proche (45 %) : Ookazi → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:830`

- **Vanity's Fiend** `47084486L` — Niv. 6, DARK FIEND, 2400/1200
  > Cannot be Special Summoned. Neither player can Special Summon monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47084486.lua
  - proche (44 %) : Non-Fusion Area → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:124`
  - proche (37 %) : The Last Warrior from Another Planet → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:410`
  - proche (33 %) : Jowgen the Spiritualist → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:401`

- **Barrier Statue of the Abyss** `84478195L` — Niv. 4, DARK FIEND, 1000/1000
  > No monsters can be Special Summoned, except for DARK monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84478195.lua
  - proche (25 %) : The Last Warrior from Another Planet → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:410`

- **Barrier Statue of the Torrent** `10963799L` — Niv. 4, WATER AQUA, 1000/1000
  > Neither player can Special Summon monsters, except WATER monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10963799.lua
  - proche (44 %) : Non-Fusion Area → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:124`
  - proche (30 %) : Mask of Restrict → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:114`
  - proche (30 %) : The Last Warrior from Another Planet → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:410`

- **Barrier Statue of the Inferno** `47961808L` — Niv. 4, FIRE PYRO, 1000/1000
  > Neither player can Special Summon monsters, except FIRE monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c47961808.lua
  - proche (44 %) : Non-Fusion Area → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:124`
  - proche (30 %) : Mask of Restrict → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:114`
  - proche (30 %) : The Last Warrior from Another Planet → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:410`

- **Barrier Statue of the Stormwinds** `73356503L` — Niv. 4, WIND WINGED_BEAST, 1000/1000
  > No monsters can be Special Summoned, except for WIND monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c73356503.lua

- **Barrier Statue of the Drought** `19740112L` — Niv. 4, EARTH ROCK, 1000/1000
  > No monsters can be Special Summoned, except for EARTH monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c19740112.lua

- **Barrier Statue of the Heavens** `46145256L` — Niv. 4, LIGHT FAIRY, 1000/1000
  > No monsters can be Special Summoned, except for LIGHT monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c46145256.lua

- **Vanity's Ruler** `72634965L` — Niv. 8, LIGHT FAIRY, 2500/1600
  > Cannot be Special Summoned. Your opponent cannot Special Summon monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c72634965.lua
  - proche (38 %) : Guard Dog → `engine/src/main/java/com/ygocraft/cards/eoj/EojScriptsB.java:145`
  - proche (38 %) : Big-Tusked Mammoth → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:100`
  - proche (33 %) : Insect Barrier → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:88`

- **Iris, the Earth Mother** `9628664L` — Niv. 6, LIGHT FAIRY, 2400/1200
  > After a Chain with 3 or more Links resolves, draw 1 card. This effect cannot activate if multiple cards/effects with the same name were activated in that Chain.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9628664.lua
  - proche (31 %) : Cursed Seal of the Forbidden Spell → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:97`
  - proche (29 %) : Prohibition → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:750`
  - proche (28 %) : Sangan → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:138`

- **Lightning Punisher** `45023678L` — Niv. 7, DARK THUNDER, 2600/1600
  > After a Chain with 3 or more Links resolves, destroy 1 card on your opponent's side of the field. This effect cannot activate if multiple cards/effects with the same name were activated in that Chain.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45023678.lua
  - proche (35 %) : Cursed Seal of the Forbidden Spell → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:97`
  - proche (34 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:438`
  - proche (31 %) : Elemental Burst → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:91`

- **Queen's Bodyguard** `71411377L` — Niv. 4, EARTH WARRIOR, 1700/1200
  > "Allure Queen" monsters on your side of the field cannot be selected as an attack target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71411377.lua
  - proche (35 %) : Kishido Spirit → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1216`
  - proche (35 %) : Decoyroid → `engine/src/main/java/com/ygocraft/cards/potd/PotdScriptsA.java:241`
  - proche (31 %) : Hysteric Fairy → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:139`

- **Combo Fighter** `8806072L` — Niv. 4, WIND WARRIOR, 1600/800
  > If a Chain (of 2 or more Links) occurred in your Main Phase 1, this card can attack twice during the Battle Phase this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c8806072.lua
  - proche (62 %) : Gray Wing → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:850`
  - proche (50 %) : Twinheaded Beast → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsK.java:57`
  - proche (46 %) : Chain Thrasher → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsB.java:368`

- **Combo Master** `44800181L` — Niv. 5, WIND WARRIOR, 2200/1500
  > If a Chain (of 2 or more Links) occurred in your Main Phase 1, this card can attack twice during the Battle Phase this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c44800181.lua
  - proche (62 %) : Gray Wing → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:850`
  - proche (50 %) : Twinheaded Beast → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsK.java:57`
  - proche (46 %) : Chain Thrasher → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsB.java:368`

- **Man Beast of Ares** `71395725L` — Niv. 3, EARTH BEAST_WARRIOR, 500/500
  > After a Chain (of 2 or more Links) resolves, this card gains 500 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71395725.lua
  - proche (36 %) : Maha Vailo → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:807`
  - proche (36 %) : Beelze Frog → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:159`
  - proche (33 %) : Shadow Ghoul → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:286`

- **Rampaging Rhynos** `3784434L` — Niv. 3, EARTH BEAST_WARRIOR, 1500/1500
  > Once per turn, this card can move to an adjacent (horizontal) unoccupied Monster Card Zone. If this card attacks the monster in its same column, this card gains 500 ATK during the Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3784434.lua
  - proche (44 %) : Insect Soldiers of the Sky → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:292`
  - proche (41 %) : Steamroid → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsD.java:63`
  - proche (38 %) : Penumbral Soldier Lady → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsC.java:75`

- **Storm Shooter** `39188539L` — Niv. 7, WIND WINGED_BEAST, 2300/500
  > Once per turn, you can select and activate 1 of these effects: ● Move this card to an adjacent (horizontal) unoccupied Monster Card Zone. ● Return 1 Spell, Trap or Monster Card on your opponent's side of the field in the same column as this card to its owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c39188539.lua
  - proche (45 %) : Guardian Statue → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:170`
  - proche (38 %) : Makyura the Destructor → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsK.java:41`
  - proche (36 %) : Spirit's Invitation → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:614`

- **Alien Infiltrator** `76573247L` — Niv. 2, EARTH REPTILE, 800/500
  > Once per turn, this card can move to an adjacent (horizontal) unoccupied Monster Card Zone. If no Spell, Trap or Monster Card on your opponent's side of the field is in the same column as this card, it can attack your opponent directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76573247.lua
  - proche (39 %) : Nightmare Horse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:288`
  - proche (36 %) : Sonic Shooter → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsV.java:44`
  - proche (35 %) : Checkmate → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsH.java:202`

- **Alien Mars** `99532708L` — Niv. 3, FIRE REPTILE, 1000/1000
  > The effects of Effect Monsters with A-Counters are negated, except for "Alien Mars".
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99532708.lua
  - proche (35 %) : Non-Spellcasting Area → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:348`
  - proche (26 %) : Gorgon's Eye → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsF.java:108`
  - proche (26 %) : Judgment of the Desert → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:57`

## Pièges CONTINUOUS (1)

- **Cyber Shadow Gardna** `90440725L`
  > During your opponent's Main Phase: Special Summon this card as an Effect Monster (Machine/EARTH/Level 4/ATK ?/DEF ?). (This card is also still a Trap.) When an opponent's monster declares an attack that targets this card: The ATK/DEF of this card become the ATK/DEF of the attacking monster. Once per turn, during your opponent's End Phase: Set this card in its Spell & Trap Zone.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c90440725.lua
  - proche (39 %) : Embodiment of Apophis → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsN.java:24`
  - proche (38 %) : Insect Queen → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsJ.java:181`
  - proche (34 %) : Great Spirit → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsU.java:45`

## Pièges COUNTER (2)

- **Vanity's Call** `24838456L`
  > Activate only as Chain Link 4 or higher. Pay half your Life Points. Negate the activation and effects of all other cards in the same Chain, and destroy them.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c24838456.lua
  - proche (31 %) : Gryphon's Feather Duster → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:194`
  - proche (31 %) : Mind Haxorz → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsD.java:87`
  - proche (30 %) : Seal of the Ancients → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsI.java:57`

- **Black Horn of Heaven** `50323155L`
  > When your opponent would Special Summon exactly 1 monster: Negate the Special Summon, and if you do, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c50323155.lua
  - proche (59 %) : Horn of Heaven → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:274`
  - proche (48 %) : My Body as a Shield → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1156`
  - proche (43 %) : Solemn Judgment → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:254`

## Pièges NORMAL (9)

- **Blasting Fuse** `99788587L`
  > Activate only when all zones of this card's column are occupied. Destroy all cards in this column.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99788587.lua
  - proche (28 %) : Chaos End → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:144`
  - proche (27 %) : Mystic Probe → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:523`
  - proche (27 %) : Metal Detector → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:527`

- **Straight Flush** `25173686L`
  > Activate only when all of your opponent's Spell & Trap Card Zones are occupied. Destroy all cards in your opponent's Spell & Trap Card Zones.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25173686.lua
  - proche (35 %) : Harpie's Feather Duster → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsF.java:50`
  - proche (34 %) : Driving Snow → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:640`
  - proche (33 %) : Ojama Delta Hurricane!! → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:137`

- **Justi-Break** `62271284L`
  > Activate only when your opponent declares an attack against a face-up Normal Monster you control. Destroy all monsters on the field, except face-up Attack Position Normal Monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62271284.lua
  - proche (43 %) : Tragedy → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:211`
  - proche (43 %) : Mirror Force → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:106`
  - proche (41 %) : Staunch Defender → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:531`

- **Dimensional Inversion** `98666339L`
  > Activate only when a monster(s) you own is removed from play by an opponent's effect. Special Summon 1 of those monsters.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98666339.lua
  - proche (34 %) : Dimension Distortion → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:185`
  - proche (33 %) : D.D.M. - Different Dimension Master → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:207`
  - proche (32 %) : Call of the Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1084`

- **Chain Healing** `25050038L`
  > Gain 500 Life Points. If this card was activated as Chain Link 2 or 3, add this card to the Deck and shuffle it. If this card was activated as Chain Link 4 or higher, return this card to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c25050038.lua
  - proche (35 %) : Goblin Out of the Frying Pan → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsB.java:481`
  - proche (33 %) : Roc from the Valley of Haze → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsD.java:76`
  - proche (30 %) : Pharaoh's Treasure → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:965`

- **Chain Detonation** `51449743L`
  > Inflict 500 damage to your opponent. If this card was activated as Chain Link 2 or 3, add this card to the Deck and shuffle it. If this card was activated as Chain Link 4 or higher, return this card to the hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c51449743.lua
  - proche (38 %) : Roc from the Valley of Haze → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsD.java:76`
  - proche (38 %) : Mine Golem → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:100`
  - proche (35 %) : Gravekeeper's Curse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:220`

- **Byroad Sacrifice** `36935434L`
  > Activate only if a monster on your side of the field is destroyed by battle. Special Summon 1 "Cyber Ogre" from your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36935434.lua
  - proche (40 %) : Elegant Egotist → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:451`
  - proche (39 %) : Dimension Distortion → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:185`
  - proche (39 %) : Spirit Caller → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:71`

- **Trojan Blast** `63323539L`
  > Activate only when an opponent's card effect shifts control of a monster from your side of the field to theirs. Destroy that 1 monster and inflict damage to your opponent equal to its ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63323539.lua
  - proche (45 %) : Nitro Unit → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsF.java:96`
  - proche (42 %) : Fuhma Shuriken → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:108`
  - proche (41 %) : Ameba → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:265`

- **Accumulated Fortune** `98444741L`
  > Activate only as Chain Link 4 or higher. Draw 2 cards. You cannot activate this card if multiple cards/effects with the same name are in that Chain.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98444741.lua
  - proche (35 %) : Prohibition → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:750`
  - proche (33 %) : Cursed Seal of the Forbidden Spell → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:97`
  - proche (33 %) : Sangan → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:138`
