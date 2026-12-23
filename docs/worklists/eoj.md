# Scripts à écrire : EOJ

60 carte(s) à scripter ; 0 déjà scriptée(s) (réimpressions).

## Lots

- **A** (primitives existantes) : Magies et Pièges simples, FLIP, déclencheurs de combat.
- **B** : Fusions (Extra Deck), charmeuses (Aussa, Eria, Hiita, Wynn), restrictions de combat, Mechs, Heralds, Contre-Pièges.
- **C** : cartes à mécanique propre (Clock Tower Prison, Dreadmaster, Doom Lord, Tenacious, Diamond Dude, Victory Viper, Voltanis…).

## Magies CONTINUOUS (1)

- **Dimensional Fissure** `81674782L`
  > Any monster sent to the GY is banished instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81674782.lua
  - proche (63 %) : Banisher of the Light → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:350`
  - proche (31 %) : Grave Protector → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsL.java:34`

## Magies FIELD (1)

- **Clock Tower Prison** `75041269L`
  > Once per turn, during your opponent's Standby Phase: Place 1 Clock Counter on this card. While there are 4 or more Clock Counters on this card, you do not take any battle damage. If this card with 4 or more Clock Counters is destroyed and sent to the GY: Special Summon 1 "Destiny HERO - Dreadmaster" from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c75041269.lua
  - proche (40 %) : Vampire Lord → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScriptsF.java:173`
  - proche (39 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`
  - proche (38 %) : Dark Mimic LV1 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:174`

## Magies NORMAL (7)

- **Misfortune** `1036974L`
  > Select 1 face-up monster your opponent controls. Inflict damage to your opponent equal to half that monster's original ATK. Your monsters cannot attack this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c1036974.lua
  - proche (50 %) : Spiritual Fire Art - Kurenai → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsB.java:64`
  - proche (43 %) : Inferno Fire Blast → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:132`
  - proche (39 %) : Catapult Turtle → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:184`

- **H - Heated Heart** `74825788L`
  > Target 1 face-up monster you control; until the end of this turn, it gains 500 ATK, and if it attacks a Defense Position monster, inflict piercing battle damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c74825788.lua
  - proche (52 %) : Amazoness Spellcaster → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1394`
  - proche (52 %) : Big Bang Shot → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1325`
  - proche (50 %) : Gaia Soul the Combustible Collective → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:165`

- **E - Emergency Call** `213326L`
  > Add 1 "Elemental HERO" monster from your Deck to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c213326.lua
  - proche (58 %) : Reinforcement of the Army → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:136`
  - proche (55 %) : Terraforming → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1257`
  - proche (50 %) : Iron Blacksmith Kotetsu → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:636`

- **R - Righteous Justice** `37318031L`
  > Destroy Spell/Trap Cards equal to the number of "Elemental HERO" cards you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c37318031.lua
  - proche (40 %) : Feather Wind → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsA.java:246`
  - proche (36 %) : Heavy Storm → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:71`
  - proche (32 %) : A Wingbeat of Giant Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:151`

- **O - Oversoul** `63703130L`
  > Target 1 "Elemental HERO" Normal Monster in your Graveyard; Special Summon that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c63703130.lua
  - proche (42 %) : Monster Reborn → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:76`
  - proche (40 %) : The Warrior Returning Alive → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:144`
  - proche (38 %) : Battery Charger → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:127`

- **Hero Flash!!** `191749L`
  > Banish "H - Heated Heart", "E - Emergency Call", "R - Righteous Justice" and "O - Oversoul" from your Graveyard; Special Summon 1 "Elemental HERO" Normal Monster from your Deck. All "Elemental HERO" Normal Monsters you currently control can attack your opponent directly this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c191749.lua
  - proche (33 %) : Call of the Mummy → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:1075`
  - proche (33 %) : Hero Signal → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsF.java:52`
  - proche (31 %) : Boss Rush → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsB.java:285`

- **Power Capsule** `54289683L`
  > Select 1 face-up "Victory Viper XX03" you control to activate this card. Select 1 effect of "Victory Viper XX03", and apply it as this card's effect.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c54289683.lua
  - proche (33 %) : Blast Juggler → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:379`
  - proche (32 %) : Shien's Spy → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsB.java:95`
  - proche (27 %) : Arsenal Bug → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:598`

## Magies QUICK_PLAY (3)

- **Celestial Transformation** `28890974L`
  > Special Summon 1 Fairy monster from your hand. That monster's ATK is halved, also it is destroyed during the End Phase.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c28890974.lua
  - proche (40 %) : Boss Rush → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsB.java:285`
  - proche (38 %) : Armed Dragon LV5 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:213`
  - proche (38 %) : Two-Man Cell Battle → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsE.java:76`

- **Guard Penalty** `48653261L`
  > Select 1 monster on the field. If it is changed to Defense Position this turn, draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c48653261.lua
  - proche (45 %) : Blade Rabbit → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:156`
  - proche (43 %) : Crass Clown → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:154`
  - proche (39 %) : Stop Defense → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:85`

- **Grand Convergence** `38430673L`
  > If you control "Macro Cosmos": Inflict 300 damage to your opponent and destroy all monsters on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c38430673.lua
  - proche (58 %) : Thunder Crash → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:179`
  - proche (45 %) : Backfire → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:37`
  - proche (42 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:152`

## Monstres FLIP (3)

- **Searchlightman** `67646312L` — Niv. 3, LIGHT MACHINE, 1000/1000
  > FLIP: Your opponent cannot Set (or flip face-down) any cards for the rest of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67646312.lua
  - proche (40 %) : Sonic Jammer → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:61`
  - proche (31 %) : Threatening Roar → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:70`
  - proche (31 %) : Cold Wave → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:695`

- **Guard Dog** `57346400L` — Niv. 3, EARTH BEAST, 1500/500
  > FLIP: Your opponent cannot Special Summon for the rest of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c57346400.lua
  - proche (38 %) : Threatening Roar → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsA.java:70`
  - proche (32 %) : Sonic Jammer → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:61`
  - proche (29 %) : Big-Tusked Mammoth → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:100`

- **Whirlwind Weasel** `93730409L` — Niv. 3, WIND BEAST, 500/1500
  > FLIP: Your opponent cannot activate any Spell or Trap Cards for the rest of this turn.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93730409.lua
  - proche (56 %) : Sonic Jammer → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsH.java:61`
  - proche (50 %) : Ancient Gear Soldier → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsB.java:69`
  - proche (41 %) : Pitch-Black Warwolf → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsA.java:53`

## Monstres d'Extra Deck (FUSION) (5)

- **Elemental HERO Phoenix Enforcer** `41436536L` — Niv. 6, FIRE WARRIOR, 2100/1200
  > "Elemental HERO Avian" + "Elemental HERO Burstinatrix" Must be Fusion Summoned and cannot be Special Summoned by other ways. This card cannot be destroyed by battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41436536.lua
  - proche (48 %) : Elemental HERO Tempest → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:166`
  - proche (45 %) : Elemental HERO Wildedge → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:180`
  - proche (40 %) : Elemental HERO Shining Flare Wingman → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:184`

- **Elemental HERO Shining Phoenix Enforcer** `88820235L` — Niv. 8, FIRE WARRIOR, 2500/2100
  > "Elemental HERO Phoenix Enforcer" + "Elemental HERO Sparkman" Must be Fusion Summoned and cannot be Special Summoned by other ways. This card gains 300 ATK for each "Elemental HERO" card in your Graveyard. This card cannot be destroyed by battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c88820235.lua
  - proche (63 %) : Elemental HERO Shining Flare Wingman → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:184`
  - proche (46 %) : Elemental HERO Tempest → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:166`
  - proche (43 %) : Elemental HERO Wildedge → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:180`

- **Elemental HERO Mariner** `14225239L` — Niv. 5, WATER WARRIOR, 1400/1000
  > "Elemental HERO Bubbleman" + "Elemental HERO Avian" Must be Fusion Summoned and cannot be Special Summoned by other ways. While you have any face-down card(s) in your Spell & Trap Card Zones, this card can attack your opponent directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c14225239.lua
  - proche (45 %) : Elemental HERO Tempest → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:166`
  - proche (42 %) : Elemental HERO Wildedge → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:180`
  - proche (42 %) : Elemental HERO Rampart Blaster → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:159`

- **Elemental HERO Wild Wingman** `55615891L` — Niv. 8, EARTH WARRIOR, 1900/2300
  > "Elemental HERO Wildheart" + "Elemental HERO Avian" Must be Fusion Summoned and cannot be Special Summoned by other ways. You can discard 1 card to target 1 Spell/Trap Card on the field; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55615891.lua
  - proche (54 %) : Elemental HERO Tempest → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:166`
  - proche (45 %) : Dark Magician Knight → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsI.java:80`
  - proche (37 %) : Mobius the Frost Monarch → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:82`

- **Elemental HERO Necroid Shaman** `81003500L` — Niv. 6, DARK WARRIOR, 1900/1800
  > "Elemental HERO Wildheart" + "Elemental HERO Necroshade" Must be Fusion Summoned and cannot be Special Summoned by other ways. When this card is Special Summoned: Target 1 monster your opponent controls; destroy that target, then Special Summon 1 monster from your opponent's Graveyard to their side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81003500.lua
  - proche (44 %) : Elemental HERO Tempest → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsC.java:166`
  - proche (43 %) : Dark Magician Knight → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsI.java:80`
  - proche (43 %) : Autonomous Action Unit → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1284`

## Monstres à effet (28)

- **Destiny HERO - Doom Lord** `41613948L` — Niv. 3, DARK WARRIOR, 600/800
  > Once per turn: You can target 1 monster your opponent controls; banish that target. You cannot declare an attack the turn you activate this effect. You must control this face-up Attack Position card to activate and to resolve this effect. The banished monster returns to the opponent's side of the field, in the same battle position, during your 2nd Standby Phase after activation.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c41613948.lua
  - proche (52 %) : Nightmare Wheel → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:807`
  - proche (44 %) : Chaos Sorcerer → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsA.java:73`
  - proche (40 %) : Darklord Marie → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:169`

- **Destiny HERO - Captain Tenacious** `77608643L` — Niv. 3, DARK WARRIOR, 800/800
  > Once per turn, during your Standby Phase: You can target 1 "Destiny HERO" monster in your Graveyard that was destroyed by battle since your last Standby Phase, if you controlled this face-up card when the target was destroyed; Special Summon that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c77608643.lua
  - proche (45 %) : Revival Jam → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:200`
  - proche (44 %) : Vampire Baby → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:451`
  - proche (43 %) : The Creator → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:75`

- **Destiny HERO - Diamond Dude** `13093792L` — Niv. 4, DARK WARRIOR, 1400/1600
  > Once per turn: You can excavate the top card of your Deck, and if it is a Normal Spell, send it to the GY, otherwise place it on the bottom of your Deck. During the Main Phase of your next turn, you can activate the effect of that Spell in your GY (even if you no longer control this face-up card).
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c13093792.lua
  - proche (38 %) : Coach Goblin → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:143`
  - proche (37 %) : Maharaghi → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:968`
  - proche (37 %) : Pitch-Black Power Stone → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:285`

- **Destiny HERO - Dreadmaster** `40591390L` — Niv. 8, DARK WARRIOR, -1/-1
  > If this card is Special Summoned by "Clock Tower Prison": Destroy all monsters you control, except "Destiny HERO" monsters, also, after that, you can Special Summon up to 2 "Destiny HERO" monsters from your GY. After this card is Special Summoned, for the rest of this turn, "Destiny HERO" monsters you control cannot be destroyed, also you take no battle damage when they battle. The ATK/DEF of this card are equal to the combined original ATK of all other "Destiny HERO" monsters you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c40591390.lua
  - proche (35 %) : King of the Skull Servants → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsG.java:56`
  - proche (31 %) : Lava Golem → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:158`
  - proche (30 %) : Cost Down → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:393`

- **Cyber Tutu** `49375719L` — Niv. 3, EARTH WARRIOR, 1000/800
  > If the ATK of each monster your opponent controls is higher than the ATK of this card, this card can attack your opponent directly.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c49375719.lua
  - proche (45 %) : Drillago → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:47`
  - proche (45 %) : Black Tyranno → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsB.java:43`
  - proche (44 %) : Shooting Star Bow - Ceal → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:104`

- **Cyber Gymnast** `76763417L` — Niv. 4, EARTH WARRIOR, 800/1800
  > Once per turn: You can discard 1 card, then target 1 face-up Attack Position monster your opponent controls; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76763417.lua
  - proche (71 %) : Chiron the Mage → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:119`
  - proche (62 %) : Swarm of Scarabs → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:646`
  - proche (54 %) : Swarm of Locusts → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:653`

- **Cyber Prima** `2158562L` — Niv. 6, LIGHT WARRIOR, 2300/1600
  > If this card is Tribute Summoned: Destroy all face-up Spell Cards on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c2158562.lua
  - proche (50 %) : Byser Shock → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:292`
  - proche (47 %) : Mobius the Frost Monarch → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsB.java:82`
  - proche (47 %) : Zaborg the Thunder Monarch → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:86`

- **Cyber Kirin** `76986005L` — Niv. 3, LIGHT MACHINE, 300/800
  > You can Tribute this card to make any effect damage you take this turn 0.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c76986005.lua
  - proche (43 %) : Des Wombat → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:86`
  - proche (38 %) : Hallowed Life Barrier → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsE.java:56`
  - proche (33 %) : Brron, Mad King of Dark World → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsB.java:158`

- **Cyber Phoenix** `3370104L` — Niv. 4, FIRE MACHINE, 1200/1600
  > While this card is in Attack Position, negate any Spell/Trap effects that target 1 Machine monster you control (and no other cards). When this card is destroyed by battle and sent to the GY: You can draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c3370104.lua
  - proche (39 %) : UFOroid → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:203`
  - proche (39 %) : Gravekeeper's Assailant → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:241`
  - proche (39 %) : Rod of Silence - Kay'est → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:122`

- **Victory Viper XX03** `93130021L` — Niv. 4, LIGHT MACHINE, 1200/1000
  > If this card destroys an opponent's monster by battle: Activate 1 of these effects. ● This card gains 400 ATK. ● Target 1 face-up Spell/Trap Card on the field; destroy that target. ● Special Summon 1 "Option Token". Its Type, Attribute, Level, ATK and DEF are always the same as this card, but it leaves the field if this card is no longer face-up on the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c93130021.lua
  - proche (42 %) : Physical Double → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1061`
  - proche (34 %) : The End of Anubis → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsL.java:39`
  - proche (33 %) : Rare Metalmorph → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:69`

- **Swift Birdman Joe** `81896370L` — Niv. 6, WIND WINGED_BEAST, 2300/1400
  > If you Tribute Summon this card by Tributing a WIND monster, return all Spell and Trap Cards on the field to the owners' hands.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c81896370.lua
  - proche (54 %) : Moisture Creature → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:381`
  - proche (42 %) : Giant Trunade → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:835`
  - proche (38 %) : A Wingbeat of Giant Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:151`

- **Harpie's Pet Baby Dragon** `6924874L` — Niv. 4, WIND DRAGON, 1200/600
  > This card gains effects based on the number of "Harpie" monsters you control, except "Harpie's Pet Baby Dragon". ● 1 or more: Your opponent cannot target "Harpie" monsters you control for attacks, except "Harpie's Pet Baby Dragon". ● 2 or more: Double the original ATK and DEF of this card. ● 3 or more: Once per turn: You can target 1 card your opponent controls; destroy that target.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c6924874.lua
  - proche (35 %) : Blowback Dragon → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:65`
  - proche (35 %) : Z-Metal Tank → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:101`
  - proche (34 %) : Gaia Soul the Combustible Collective → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:165`

- **Majestic Mech - Senku** `32918479L` — Niv. 4, LIGHT FAIRY, 1000/500
  > When this card inflicts Battle Damage to your opponent by a direct attack: Draw 1 card. During the End Phase of the turn this card was Summoned: Send it to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32918479.lua
  - proche (47 %) : Yamata Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:988`
  - proche (44 %) : Yata-Garasu → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:666`
  - proche (42 %) : Dark Scorpion Burglars → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:714`

- **Majestic Mech - Ohka** `69303178L` — Niv. 6, LIGHT FAIRY, 2400/1400
  > You can Normal Summon this card without Tributing. If you do, during the End Phase: Send it to the Graveyard.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c69303178.lua
  - proche (38 %) : Little-Winguard → `engine/src/main/java/com/ygocraft/cards/dcr/DcrScripts.java:697`
  - proche (38 %) : Manticore of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsD2.java:131`
  - proche (38 %) : Armed Dragon LV3 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:208`

- **Majestic Mech - Goryu** `95701283L` — Niv. 8, LIGHT FAIRY, 2900/1800
  > You can Tribute Summon (but not Set) this card with 1 Tribute. If Summoned this way, during the End Phase: Send it to the Graveyard. If this card attacks a Defense Position monster, inflict piercing battle damage to your opponent.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c95701283.lua
  - proche (50 %) : Gaia Soul the Combustible Collective → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:165`
  - proche (45 %) : Mystic Swordsman LV4 → `engine/src/main/java/com/ygocraft/cards/sod/SodScriptsA.java:196`
  - proche (42 %) : Airknight Parshath → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:926`

- **Royal Knight** `68280530L` — Niv. 3, LIGHT FAIRY, 1300/800
  > When this card destroys a monster by battle and sends it to the Graveyard, gain Life Points equal to the DEF of the destroyed monster.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c68280530.lua
  - proche (79 %) : Guardian Angel Joan → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:57`
  - proche (62 %) : Absorbing Kid from the Sky → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:44`
  - proche (61 %) : KA-2 Des Scissors → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsC.java:34`

- **Herald of Green Light** `21074344L` — Niv. 2, LIGHT FAIRY, 300/500
  > When your opponent activates a Spell Card (Quick Effect): You can send this card and 1 other Fairy monster from your hand to the GY; negate the activation, and if you do, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c21074344.lua
  - proche (59 %) : Maryokutai → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:274`
  - proche (57 %) : Magic Drain → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:539`
  - proche (54 %) : Gravekeeper's Watcher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:89`

- **Herald of Purple Light** `94689635L` — Niv. 2, LIGHT FAIRY, 300/500
  > When your opponent activates a Trap Card (Quick Effect): You can send this card and 1 other Fairy monster from your hand to the GY; negate the activation, and if you do, destroy it.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94689635.lua
  - proche (54 %) : Gravekeeper's Watcher → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:89`
  - proche (54 %) : Maryokutai → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:274`
  - proche (54 %) : My Body as a Shield → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1162`

- **Bountiful Artemis** `32296881L` — Niv. 4, LIGHT FAIRY, 1600/1700
  > Each time a Counter Trap Card is activated, immediately after it resolves, draw 1 card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c32296881.lua
  - proche (62 %) : Spell Absorption → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:70`
  - proche (50 %) : Chain Burst → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsF.java:26`
  - proche (47 %) : Curse of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:57`

- **Layard the Liberator** `67468948L` — Niv. 4, LIGHT FAIRY, 1400/1500
  > Each time a Counter Trap Card is activated, immediately after it resolves, add 2 of your banished Fairy monsters to your hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c67468948.lua
  - proche (44 %) : Spell Absorption → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsC.java:70`
  - proche (38 %) : Chain Burst → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsF.java:26`
  - proche (36 %) : Curse of Darkness → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:57`

- **Banisher of the Radiance** `94853057L` — Niv. 3, LIGHT FAIRY, 1600/0
  > Any card sent to the Graveyard is banished instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94853057.lua
  - proche (100 %) : Banisher of the Light → `engine/src/main/java/com/ygocraft/cards/mrl/MrlScripts.java:350`
  - proche (33 %) : Cockroach Knight → `engine/src/main/java/com/ygocraft/cards/special/SpecialScriptsC.java:43`
  - proche (29 %) : Grave Protector → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsL.java:34`

- **Voltanis the Adjudicator** `20951752L` — Niv. 8, LIGHT FAIRY, 2800/1400
  > After 1 of your Counter Trap Cards has been activated and has resolved, you can Tribute all monsters you control to Special Summon this card. If this card is Special Summoned in this way, you can destroy cards your opponent controls up to the number of Fairy-Type monsters you Tributed.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c20951752.lua
  - proche (35 %) : Moisture Creature → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:381`
  - proche (35 %) : Anteatereatingant → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsB.java:405`
  - proche (33 %) : Possessed Dark Soul → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:685`

- **Avalanching Aussa** `29139104L` — Niv. 4, EARTH SPELLCASTER, 800/1500
  > Once per turn, you can Tribute 1 EARTH monster (except this card) to Special Summon 1 EARTH monster from your hand. The monster Special Summoned by this effect is destroyed if "Avalanching Aussa" is removed from your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29139104.lua
  - proche (47 %) : The Creator → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:75`
  - proche (44 %) : The Creator Incarnate → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:96`
  - proche (44 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`

- **Raging Eria** `56524813L` — Niv. 4, WATER SPELLCASTER, 800/1500
  > Once per turn, you can Tribute 1 WATER monster (except this card) to Special Summon 1 WATER monster from your hand. The monster Special Summoned by this effect is destroyed if "Raging Eria" is removed from your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c56524813.lua
  - proche (47 %) : The Creator → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:75`
  - proche (44 %) : The Creator Incarnate → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:96`
  - proche (44 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`

- **Blazing Hiita** `92518817L` — Niv. 4, FIRE SPELLCASTER, 800/1500
  > Once per turn, you can Tribute 1 FIRE monster (except this card) to Special Summon 1 FIRE monster from your hand. The monster Special Summoned by this effect is destroyed if "Blazing Hiita" is removed from your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c92518817.lua
  - proche (47 %) : The Creator → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:75`
  - proche (44 %) : The Creator Incarnate → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:96`
  - proche (44 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`

- **Storming Wynn** `29013526L` — Niv. 4, WIND SPELLCASTER, 800/1500
  > Once per turn, you can Tribute 1 WIND monster (except this card) to Special Summon 1 WIND monster from your hand. The monster Special Summoned by this effect is destroyed if "Storming Wynn" is removed from your side of the field.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c29013526.lua
  - proche (47 %) : The Creator → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:75`
  - proche (44 %) : The Creator Incarnate → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsG.java:96`
  - proche (44 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`

- **Batteryman D** `55401221L` — Niv. 1, LIGHT THUNDER, 0/1900
  > Your opponent cannot select a Thunder-Type monster you control as an attack target (except "Batteryman D").
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c55401221.lua
  - proche (41 %) : Hieracosphinx → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsA.java:153`
  - proche (32 %) : Raregold Armor → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1304`
  - proche (32 %) : Two-Pronged Attack → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:152`

- **Super-Electromagnetic Voltech Dragon** `20529766L` — Niv. 5, LIGHT THUNDER, 2400/1000
  > If you Tribute Summon this card by Tributing 1 of the following monsters, it gains the appropriate effect: ● Batteryman D: Negate the effect of a Spell or Trap Card that targets this 1 card. ● Batteryman C: During battle between this attacking card and a Defense Position monster whose DEF is lower than the ATK of this card, inflict the difference as Battle Damage to your opponent. ● Batteryman AA: This card gains 1000 ATK.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c20529766.lua
  - proche (57 %) : Saber Beetle → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:182`
  - proche (51 %) : Spear Dragon → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:822`
  - proche (36 %) : Gaia Soul the Combustible Collective → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:165`

## Pièges CONTINUOUS (4)

- **Elemental Absorber** `94253609L`
  > Remove from play 1 Monster Card in your hand to activate this card. Your opponent's monsters that have the same Attribute as the monster removed by this effect cannot declare an attack.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c94253609.lua
  - proche (40 %) : D.D. Designator → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsE.java:158`
  - proche (36 %) : Gravedigger Ghoul → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:92`
  - proche (36 %) : Jetroid → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsD.java:103`

- **Macro Cosmos** `30241314L`
  > When this card resolves: You can Special Summon 1 "Helios - The Primordial Sun" from your hand or Deck. While this card is face-up on the field, any card sent to the Graveyard is banished instead.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c30241314.lua
  - proche (50 %) : The Thing in the Crater → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsC.java:103`
  - proche (47 %) : Hyena → `engine/src/main/java/com/ygocraft/cards/fet/FetScriptsB.java:140`
  - proche (43 %) : Des Frog → `engine/src/main/java/com/ygocraft/cards/crv/CrvScriptsE.java:164`

- **Miraculous Descent** `80551130L`
  > Target 1 of your banished Fairy monsters; Special Summon it. When this card leaves the field, destroy that monster. When that monster is destroyed, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c80551130.lua
  - proche (68 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:382`
  - proche (58 %) : Soul Resurrection → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:87`
  - proche (48 %) : Newdoria → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:198`

- **Shattered Axe** `12117532L`
  > Activate this card by targeting 1 face-up monster on the field. During each of your Standby Phases: It loses 500 ATK. When that target is destroyed, destroy this card.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c12117532.lua
  - proche (54 %) : Call of the Haunted → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:382`
  - proche (50 %) : Mask of Brutality → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:91`
  - proche (46 %) : Soul Resurrection → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsE.java:87`

## Pièges COUNTER (1)

- **Forced Back** `43340443L`
  > Negate the Normal Summon or Flip Summon of a monster and return it to its owner's hand.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c43340443.lua
  - proche (57 %) : Hane-Hane → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:125`
  - proche (33 %) : Goblin Out of the Frying Pan → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsB.java:482`
  - proche (32 %) : Dramatic Rescue → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1112`

## Pièges NORMAL (7)

- **Life Equalizer** `17178486L`
  > Activate only when the difference between both players' Life Points is 8000 or more. Both players' Life Points become 3000.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c17178486.lua
  - proche (46 %) : Self-Destruct Button → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:212`
  - proche (33 %) : Rain of Mercy → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:71`
  - proche (29 %) : Destruction Ring → `engine/src/main/java/com/ygocraft/cards/ioc/IocScriptsF.java:172`

- **Elemental Recharge** `36586443L`
  > Gain 1000 Life Points for each face-up "Elemental HERO" monster you control.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c36586443.lua
  - proche (41 %) : United We Stand → `engine/src/main/java/com/ygocraft/cards/lon/LonScripts.java:97`
  - proche (39 %) : The A. Forces → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:70`
  - proche (38 %) : Gift of The Mystical Elf → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:76`

- **Destruction of Destiny** `62980542L`
  > Send 3 cards from the top of your Deck to the Graveyard, and take 1000 damage for each Spell or Trap Card sent to the Graveyard this way.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62980542.lua
  - proche (50 %) : Emergency Provisions → `engine/src/main/java/com/ygocraft/cards/lod/LodScripts.java:219`
  - proche (44 %) : Pixie Knight → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:710`
  - proche (41 %) : Malice Ascendant → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:285`

- **Destiny Signal** `35464895L`
  > When a monster you control is destroyed by battle and sent to the GY: Special Summon 1 Level 4 or lower "Destiny HERO" monster from your hand or Deck.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c35464895.lua
  - proche (86 %) : Hero Signal → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsF.java:52`
  - proche (54 %) : Scarr, Scout of Dark World → `engine/src/main/java/com/ygocraft/cards/een/EenScriptsA.java:163`
  - proche (52 %) : Pyramid Turtle → `engine/src/main/java/com/ygocraft/cards/pgd/PgdScripts.java:700`

- **D - Time** `99075257L`
  > When a face-up "Elemental HERO" monster you control leaves the field: Add 1 "Destiny HERO" monster from your Deck to your hand whose Level is less than or equal to that "Elemental HERO" monster's original Level.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c99075257.lua
  - proche (45 %) : Ninjitsu Art of Transformation → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsK.java:92`
  - proche (39 %) : Hero Signal → `engine/src/main/java/com/ygocraft/cards/tlm/TlmScriptsF.java:52`
  - proche (36 %) : Generation Shift → `engine/src/main/java/com/ygocraft/cards/soi/SoiScriptsA.java:426`

- **D - Shield** `62868900L`
  > When an Attack Position "Destiny HERO" monster you control is targeted for an attack: Target it; change it to Defense Position and equip it with this card. The equipped monster cannot be destroyed by battle.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c62868900.lua
  - proche (45 %) : Flint → `engine/src/main/java/com/ygocraft/cards/rds/RdsScriptsE.java:219`
  - proche (39 %) : Premature Burial → `engine/src/main/java/com/ygocraft/cards/psv/PsvScripts.java:367`
  - proche (34 %) : Raregold Armor → `engine/src/main/java/com/ygocraft/cards/mfc/MfcScripts.java:1304`

- **Icarus Attack** `53567095L`
  > Tribute 1 Winged Beast-Type monster, then target 2 cards on the field; destroy them.
  - référence des règles (à lire, jamais à copier) : https://github.com/ProjectIgnis/CardScripts/blob/master/official/c53567095.lua
  - proche (47 %) : Tribute to the Doomed → `engine/src/main/java/com/ygocraft/cards/mrd/MrdScripts.java:328`
  - proche (43 %) : Man-Eater Bug → `engine/src/main/java/com/ygocraft/cards/lob/LobScripts.java:123`
  - proche (41 %) : Zaborg the Thunder Monarch → `engine/src/main/java/com/ygocraft/cards/ast/AstScriptsF.java:86`
