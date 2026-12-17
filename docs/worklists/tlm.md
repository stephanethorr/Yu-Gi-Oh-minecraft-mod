# Scripts à écrire : TLM

54 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Magies CONTINUOUS (2)

- **Shifting Shadows** `59237154L`
  > Once per turn, by paying 300 Life Points, rearrange the face-down Defense Position monsters in your Main Monster Zones, then return them in face-down Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c59237154.lua
  - proche (53 %) : Wandering Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:393`
  - proche (35 %) : Golem Sentry → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:79`
  - proche (33 %) : Guardian Sphinx → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:694`

- **Impenetrable Formation** `96631852L`
  > Select 1 monster on your side of the field to activate this card. While you have 2 or more monsters on your side of the field, and all monsters on your side of the field are in Defense Position, the selected monster gains 700 DEF. When the selected monster is removed from the field, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c96631852.lua
  - proche (47 %) : Chaos End → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:146`
  - proche (43 %) : Dimension Distortion → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:187`
  - proche (42 %) : Blade Rabbit → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:157`

## Magies EQUIP (2)

- **Legendary Black Belt** `96458440L`
  > Equip only to "Chu-Ske the Mouse Fighter", "Monk Fighter", or "Master Monk". When the equipped monster destroys your opponent's monster by battle and sends it to the Graveyard, inflict damage to your opponent equal to the DEF of the destroyed monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c96458440.lua
  - proche (44 %) : KA-2 Des Scissors → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:34`
  - proche (44 %) : Needle Burrower → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:34`
  - proche (30 %) : Absorbing Kid from the Sky → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:44`

- **Nitro Unit** `23842445L`
  > Equip only to a monster on your opponent's side of the field. When the equipped monster is destroyed by battle and sent to the Graveyard, inflict damage to your opponent equal to the ATK of the equipped monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23842445.lua
  - proche (50 %) : Fuhma Shuriken → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:110`
  - proche (48 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:661`
  - proche (46 %) : Mecha-Dog Marron → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:131`

## Magies NORMAL (6)

- **Card of Sanctity** `42664989L`
  > Banish all other cards you control and in your hand (min. 1 from each); draw until you have 2 cards in your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c42664989.lua
  - proche (30 %) : Final Destiny → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:813`
  - proche (29 %) : Thunder Crash → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:179`
  - proche (29 %) : Contract with Exodia → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:40`

- **Brain Control** `87910978L`
  > Pay 800 LP, then target 1 face-up monster your opponent controls that can be Normal Summoned/Set; take control of that target until the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c87910978.lua
  - proche (60 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:390`
  - proche (54 %) : Enemy Controller → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:99`
  - proche (46 %) : Shadow Tamer → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:646`

- **Gift of the Martyr** `98792570L`
  > Send 1 monster on your side of the field to the Graveyard. Select 1 monster on your side of the field. The selected monster gains ATK equal to the ATK of the sent monster until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c98792570.lua
  - proche (50 %) : Rush Recklessly → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:687`
  - proche (48 %) : The Little Swordsman of Aile → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:192`
  - proche (46 %) : Altar for Tribute → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:451`

- **Double Attack** `34187685L`
  > Discard 1 Monster Card from your hand to the Graveyard. Select 1 monster on your side of the field with a lower Level than the discarded monster. The selected monster can attack twice this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34187685.lua
  - proche (48 %) : Gray Wing → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:851`
  - proche (42 %) : Secret Pass to the Treasures → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1174`
  - proche (39 %) : Spirit Caller → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:75`

- **Battery Charger** `61181383L`
  > Pay 500 Life Points. Special Summon 1 "Batteryman" monster from your Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c61181383.lua
  - proche (40 %) : Ultra Evolution Pill → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:241`
  - proche (38 %) : Archfiend's Roar → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:567`
  - proche (37 %) : Dimension Fusion → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:225`

- **Kaminote Blow** `97570038L`
  > Activate only if there is at least 1 face-up "Chu-Ske the Mouse Fighter", "Monk Fighter", or "Master Monk" on your side of the field. Destroy the monster(s) that battle with these monsters on your side of the field this turn, at the end of each Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c97570038.lua
  - proche (33 %) : The Big March of Animals → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:120`
  - proche (30 %) : Mokey Mokey Smackdown → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:139`
  - proche (30 %) : Staunch Defender → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:533`

## Magies RITUAL (2)

- **Doriado's Blessing** `23965037L`
  > This card is used to Ritual Summon "Elemental Mistress Doriado". You must also Tribute monsters whose total Levels equal 3 or more from the field or your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c23965037.lua
  - proche (81 %) : Curse of the Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (78 %) : Incandescent Ordeal → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:225`
  - proche (75 %) : Shinato's Ark → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:222`

- **Final Ritual of the Ancients** `60369732L`
  > This card is used to Ritual Summon "Reshef the Dark Being". You must also Tribute monsters whose total Levels equal 8 or more from the field or your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c60369732.lua
  - proche (81 %) : Contract with the Dark Master → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:228`
  - proche (81 %) : Curse of the Masked Beast → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:62`
  - proche (78 %) : Incandescent Ordeal → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:225`

## Monstres FLIP (6)

- **Dummy Golem** `13532663L` — Niv. 2, EARTH ROCK, 800/800
  > FLIP: Your opponent selects 1 monster they control. Switch control of the selected monster and this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c13532663.lua
  - proche (40 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:427`
  - proche (35 %) : Secret Barrel → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1048`
  - proche (35 %) : Shadow Tamer → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:646`

- **White Ninja** `1571945L` — Niv. 4, LIGHT WARRIOR, 1500/800
  > FLIP: Target 1 Defense Position monster on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1571945.lua
  - proche (70 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:123`
  - proche (62 %) : Book of Moon → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1319`
  - proche (53 %) : Ready for Intercepting → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:431`

- **Aussa the Earth Charmer** `37970940L` — Niv. 3, EARTH SPELLCASTER, 500/1500
  > FLIP: While this card is face-up on the field, take control of 1 EARTH monster your opponent controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37970940.lua
  - proche (50 %) : Rafflesia Seduction → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:106`
  - proche (44 %) : Shadow Tamer → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:646`
  - proche (42 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:390`

- **Eria the Water Charmer** `74364659L` — Niv. 3, WATER SPELLCASTER, 500/1500
  > FLIP: Target 1 face-up WATER monster your opponent controls; take control of that target while this card is face-up on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74364659.lua
  - proche (52 %) : Shadow Tamer → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:646`
  - proche (48 %) : Gravekeeper's Assailant → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:241`
  - proche (47 %) : Gale Lizard → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD.java:42`

- **Hiita the Fire Charmer** `759393L` — Niv. 3, FIRE SPELLCASTER, 500/1500
  > FLIP: Target 1 face-up FIRE monster your opponent controls; take control of that target while this card is face-up on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c759393.lua
  - proche (52 %) : Shadow Tamer → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:646`
  - proche (48 %) : Gravekeeper's Assailant → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:241`
  - proche (47 %) : Gale Lizard → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD.java:42`

- **Wynn the Wind Charmer** `37744402L` — Niv. 3, WIND SPELLCASTER, 500/1500
  > FLIP: While this card is face-up on the field, take control of 1 WIND monster your opponent controls.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37744402.lua
  - proche (50 %) : Rafflesia Seduction → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:106`
  - proche (44 %) : Shadow Tamer → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:646`
  - proche (42 %) : Change of Heart → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:390`

## Monstres Rituels (2)

- **Reshef the Dark Being** `62420419L` — Niv. 8, LIGHT FIEND, 2500/1500
  > This card can only be Ritual Summoned with the Ritual Spell Card, "Final Ritual of the Ancients". Once per turn, by discarding 1 Spell Card from your hand, take control of 1 monster on your opponent's side of the field until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62420419.lua
  - proche (45 %) : Rafflesia Seduction → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:106`
  - proche (42 %) : Catnipped Kitty → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:106`
  - proche (41 %) : Coach Goblin → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:146`

- **Elemental Mistress Doriado** `99414168L` — Niv. 3, LIGHT SPELLCASTER, 1200/1400
  > This card can only be Ritual Summoned with the Ritual Spell Card, "Doriado's Blessing". The Attribute of this card is also treated as WIND, WATER, FIRE, and EARTH while it is face-up on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99414168.lua
  - proche (29 %) : Element Valkyrie → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:170`
  - proche (28 %) : Hungry Burger → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:579`
  - proche (28 %) : Performance of Sword → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:578`

## Monstres à effet (22)

- **Winged Kuriboh** `57116034L` — Niv. 1, LIGHT FAIRY, 300/200
  > If this card on the field is destroyed and sent to the Graveyard: For the rest of this turn, you take no battle damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c57116034.lua
  - proche (46 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:460`
  - proche (43 %) : Mecha-Dog Marron → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:131`
  - proche (40 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`

- **Ancient Gear Golem** `83104731L` — Niv. 8, EARTH MACHINE, 3000/3000
  > Cannot be Special Summoned. If this card attacks, your opponent cannot activate any Spell/Trap Cards until the end of the Damage Step. If this card attacks a Defense Position monster, inflict piercing battle damage.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c83104731.lua
  - proche (50 %) : Gravekeeper's Spear Soldier → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:226`
  - proche (44 %) : Airknight Parshath → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:923`
  - proche (44 %) : Fairy Meteor Crush → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:155`

- **Ancient Gear Beast** `10509340L` — Niv. 6, EARTH MACHINE, 2000/2000
  > Cannot be Special Summoned. If this card attacks, your opponent cannot activate any Spell/Trap Cards until the end of the Damage Step. Negate the effects of an opponent's monster destroyed by battle with this card (including in the Graveyard).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10509340.lua
  - proche (37 %) : Triangle Ecstasy Spark → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:151`
  - proche (33 %) : Helpoemer → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:207`
  - proche (33 %) : Soul-Absorbing Bone Tower → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:77`

- **Ancient Gear Soldier** `56094445L` — Niv. 4, EARTH MACHINE, 1300/1300
  > If this card attacks, your opponent cannot activate any Spell/Trap Cards until the end of the Damage Step.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56094445.lua
  - proche (50 %) : Sonic Jammer → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:61`
  - proche (38 %) : Cold Wave → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:704`
  - proche (37 %) : Pitch-Black Warwolf → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsA.java:54`

- **Millennium Scorpion** `82482194L` — Niv. 5, EARTH INSECT, 2000/1800
  > Each time this card destroys 1 monster on your opponent's side of the field by battle and sends it to the Graveyard, this card gains 500 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82482194.lua
  - proche (55 %) : Firebird → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:58`
  - proche (54 %) : Mystical Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:252`
  - proche (48 %) : Maji-Gire Panda → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:55`

- **Ultimate Insect LV7** `19877898L` — Niv. 7, WIND INSECT, 2600/1200
  > If this card was Special Summoned by the effect of "Ultimate Insect LV5", while it remains on the field all your opponent's monsters lose 700 ATK and DEF.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c19877898.lua
  - proche (53 %) : Ultimate Insect LV5 → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsF.java:61`
  - proche (53 %) : Ultimate Insect LV3 → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsC.java:122`
  - proche (38 %) : Curse of Aging → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:975`

- **Lost Guardian** `45871897L` — Niv. 4, EARTH ROCK, 100/-1
  > The original DEF of this card equals the number of your banished Rock-Type monsters × 700.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45871897.lua
  - proche (37 %) : Gren Maju Da Eiza → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:80`
  - proche (35 %) : Chaos Necromancer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:75`
  - proche (30 %) : Flash Assailant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:769`

- **Hieracosphinx** `82260502L` — Niv. 6, EARTH ROCK, 2400/1200
  > Your opponent cannot select a face-down Defense Position monster as an attack target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82260502.lua
  - proche (53 %) : Block Attack → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:76`
  - proche (41 %) : Tragedy → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:211`
  - proche (40 %) : Dream Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:162`

- **Criosphinx** `18654201L` — Niv. 6, EARTH ROCK, 1200/2400
  > When a monster is returned from the field to the owner's hand, the owner of the returned monster selects and sends 1 card in their hand to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c18654201.lua
  - proche (40 %) : Emissary of the Afterlife → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:48`
  - proche (38 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`
  - proche (36 %) : Crass Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:154`

- **Moai Interceptor Cannons** `45159319L` — Niv. 4, EARTH ROCK, 1100/2000
  > Once per turn, you can flip this card into face-down Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c45159319.lua
  - proche (67 %) : Des Lacooda → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:184`
  - proche (57 %) : Stealth Bird → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:120`
  - proche (52 %) : 8-Claws Scorpion → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:686`

- **Megarock Dragon** `71544954L` — Niv. 7, EARTH ROCK, -1/-1
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by removing from play a Rock-Type monster(s) in your Graveyard. The original ATK and DEF of this card become the number of Rock-Type monsters you removed from play when you Special Summoned this card x 700.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c71544954.lua
  - proche (47 %) : Spirit of the Pharaoh → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsG.java:30`
  - proche (43 %) : The Rock Spirit → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:334`
  - proche (43 %) : Behemoth the King of All Animals → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsE.java:93`

- **Grave Ohja** `40937767L` — Niv. 4, EARTH ROCK, 1600/1500
  > While there is a face-down Defense Position monster(s) on your side of the field, no player can select this card as an attack target. Each time a monster on your side of the field is Flip Summoned, inflict 300 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40937767.lua
  - proche (44 %) : Stealth Bird → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:120`
  - proche (43 %) : Ceasefire → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:288`
  - proche (42 %) : Emissary of the Oasis → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsD.java:94`

- **Mine Golem** `76321376L` — Niv. 3, EARTH ROCK, 1000/1900
  > When this card is destroyed by battle and sent to the Graveyard, inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76321376.lua
  - proche (78 %) : Mecha-Dog Marron → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:131`
  - proche (56 %) : Elephant Statue of Disaster → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:38`
  - proche (55 %) : Black Pendant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:661`

- **Monk Fighter** `3810071L` — Niv. 3, EARTH ROCK, 1300/1000
  > Battle Damage to this card's controller from a battle involving this card becomes 0.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3810071.lua
  - proche (50 %) : The Sanctuary in the Sky → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsI.java:34`
  - proche (46 %) : Amazoness Fighter → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:763`
  - proche (38 %) : Pikeru's Circle of Enchantment → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsF.java:21`

- **Master Monk** `49814180L` — Niv. 5, EARTH ROCK, 1900/1000
  > This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by Tributing 1 "Monk Fighter". This card can attack twice during the same turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49814180.lua
  - proche (37 %) : Tribute Doll → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1369`
  - proche (36 %) : Array of Revealing Light → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:278`
  - proche (35 %) : Armor Exe → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:475`

- **Guardian Statue** `75209824L` — Niv. 4, EARTH ROCK, 800/1400
  > Once per turn, you can flip this card into face-down Defense Position. When this card is Flip Summoned, return 1 monster on your opponent's side of the field to its owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75209824.lua
  - proche (65 %) : Golem Sentry → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:79`
  - proche (58 %) : Guardian Sphinx → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:694`
  - proche (54 %) : Des Lacooda → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:184`

- **Medusa Worm** `2694423L` — Niv. 2, EARTH ROCK, 500/600
  > Once per turn, you can flip this card into face-down Defense Position. When this card is Flip Summoned, destroy 1 monster on your opponent's side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2694423.lua
  - proche (64 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:646`
  - proche (60 %) : Golem Sentry → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:79`
  - proche (60 %) : Des Lacooda → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:184`

- **D.D. Survivor** `48092532L` — Niv. 4, DARK WARRIOR, 1800/200
  > During the End Phase, if this card was banished while face-up, on your side of the field, this turn: Special Summon this banished card. This effect can only activate once per turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48092532.lua
  - proche (54 %) : D.D. Scout Plane → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:168`
  - proche (52 %) : Coach Goblin → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:146`
  - proche (42 %) : Little-Winguard → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:699`

- **Mid Shield Gardna** `75487237L` — Niv. 4, EARTH WARRIOR, 100/1800
  > Once per turn, you can flip this card into face-down Defense Position. Negate the activation of any Spell Card that targets this 1 face-down monster. At that time, flip this card into face-up Defense Position.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75487237.lua
  - proche (50 %) : Golem Sentry → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:79`
  - proche (48 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:646`
  - proche (48 %) : Des Lacooda → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:184`

- **Batteryman AA** `63142001L` — Niv. 3, LIGHT THUNDER, 0/0
  > If all "Batteryman AA"(s) you control are in Attack Position, this card gains 1000 ATK for each. If all "Batteryman AA"(s) you control are in Defense Position, this card gains 1000 DEF for each.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63142001.lua
  - proche (50 %) : Amazoness Paladin → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:627`
  - proche (50 %) : Swamp Battleguard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:283`
  - proche (50 %) : Lava Battleguard → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:283`

- **Des Wombat** `9637706L` — Niv. 3, EARTH BEAST, 1600/300
  > Any damage to you from a card effect becomes 0.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c9637706.lua
  - proche (43 %) : Pikeru's Circle of Enchantment → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsF.java:21`
  - proche (39 %) : Hallowed Life Barrier → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsE.java:55`
  - proche (31 %) : Amazoness Fighter → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:763`

- **King of the Skull Servants** `36021814L` — Niv. 1, DARK ZOMBIE, -1/0
  > The original ATK of this card is the combined number of "King of the Skull Servants" and "Skull Servant" in your GY x 1000. When this card is destroyed by battle and sent to the GY: You can banish 1 other "King of the Skull Servants" or 1 "Skull Servant" from your GY; Special Summon this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36021814.lua
  - proche (52 %) : Hyena → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:141`
  - proche (50 %) : Howling Insect → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:62`
  - proche (50 %) : Masked Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:66`

## Pièges CONTINUOUS (1)

- **Lone Wolf** `82452993L`
  > Activate only if the 1 and only monster on your side of the field is "Chu-Ske the Mouse Fighter", "Monk Fighter", or "Master Monk". That monster cannot be destroyed as a result of battle, and is unaffected by any of your opponent's monster effects.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c82452993.lua
  - proche (31 %) : Ghost Knight of Jackal → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:53`
  - proche (29 %) : Invader of the Throne → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:427`
  - proche (29 %) : Kryuel → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:586`

## Pièges COUNTER (2)

- **Spell-Stopping Statute** `10069180L`
  > Activate only when your opponent activates a Continuous Spell Card. Negate the activation and the effect of the card and destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c10069180.lua
  - proche (52 %) : Maryokutai → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:274`
  - proche (52 %) : My Body as a Shield → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1151`
  - proche (50 %) : Trap Jammer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:112`

- **Royal Surrender** `56058888L`
  > Activate only when your opponent activates a Continuous Trap Card. Negate the activation and the effect of the card and destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56058888.lua
  - proche (58 %) : Trap Jammer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:112`
  - proche (52 %) : My Body as a Shield → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1151`
  - proche (50 %) : A-Team: Trap Disposal Unit → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsB.java:72`

## Pièges NORMAL (9)

- **Hero Signal** `22020907L`
  > When a monster you control is destroyed by battle and sent to the Graveyard: Special Summon 1 Level 4 or lower "Elemental HERO" monster from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c22020907.lua
  - proche (52 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`
  - proche (52 %) : Howling Insect → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:62`
  - proche (52 %) : Masked Dragon → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:66`

- **Pikeru's Second Sight** `58015506L`
  > Until your opponent's second End Phase, your opponent shows you all cards that they draw before adding them to their hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c58015506.lua
  - proche (29 %) : Great Phantom Thief → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:700`
  - proche (29 %) : Hino-Kagu-Tsuchi → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:1004`
  - proche (27 %) : The Agent of Wisdom - Mercury → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsJ.java:81`

- **Minefield Eruption** `85519211L`
  > Inflict 1000 damage to your opponent for each face-up "Mine Golem" on your side of the field. After that, destroy all face-up "Mine Golem"(s) on your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c85519211.lua
  - proche (45 %) : Solar Ray → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsA.java:44`
  - proche (43 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:101`
  - proche (41 %) : Destruction Ring → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:172`

- **Kozaky's Self-Destruct Button** `21908319L`
  > Inflict 1000 damage to the player who destroyed this Set card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c21908319.lua
  - proche (40 %) : Atomic Firefly → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:99`
  - proche (38 %) : Gravekeeper's Curse → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:220`
  - proche (33 %) : Mecha-Dog Marron → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:131`

- **Mispolymerization** `58392024L`
  > Activate only when a Fusion Monster is Special Summoned. Return all face-up Fusion Monsters to their respective Extra Decks.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c58392024.lua
  - proche (28 %) : Torrential Tribute → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:102`
  - proche (25 %) : DNA Transplant → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:70`

- **Level Conversion Lab** `84397023L`
  > Select 1 monster in your hand and show it to your opponent, then roll a six-sided die. If the result is 1, send the selected monster to the Graveyard. If the result is 2-6, the Level of the selected monster becomes equal to the result until the end of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c84397023.lua
  - proche (34 %) : Roulette Barrel → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:804`
  - proche (34 %) : Agido → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsE.java:61`
  - proche (32 %) : Return of the Doomed → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:205`

- **Rock Bombardment** `20781762L`
  > Send 1 Rock monster from your Deck to the GY; inflict 500 damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c20781762.lua
  - proche (47 %) : Lady Assailant of Flames → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:147`
  - proche (45 %) : Hinotama → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:43`
  - proche (45 %) : Ookazi → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:796`

- **Grave Lure** `57270476L`
  > Turn the top card of your opponent's Deck face-up, then your opponent shuffles their Deck. When your opponent draws the face-up card, immediately send it to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c57270476.lua
  - proche (41 %) : Gravekeeper's Servant → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:474`
  - proche (38 %) : Robbin' Zombie → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:87`
  - proche (35 %) : Disturbance Strategy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:990`

- **Token Feastevil** `83675475L`
  > When a Token(s) is Special Summoned: Destroy as many Tokens on the field as possible, and if you do, inflict 300 damage to your opponent for each Token destroyed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c83675475.lua
  - proche (46 %) : Thunder Crash → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:179`
  - proche (38 %) : Princess of Tsurugi → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:101`
  - proche (38 %) : Blast Held by a Tribute → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsG.java:135`
