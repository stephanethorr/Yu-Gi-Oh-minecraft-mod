package com.ygocraft.engine.effect;

import java.util.Map;

/**
 * Effets qui ne s'activent que si le joueur qui doit piocher le peut (EDOPro : {@code IsPlayerCanDraw} au ciblage / à la
 * condition). Une nouvelle carte de ce genre s'ajoute ici (clé de l'effet) ; une pioche accessoire (« then you can draw ») non.
 * Les déclenchements obligatoires s'activent quand même. {@code DrawEffectsTest} vérifie les clés.
 */
public final class DrawEffects {
    private DrawEffects() {}

    /** Qui doit pouvoir piocher ({@code BOTH_WITH_HAND} : seulement ceux qui ont une autre carte en main). */
    public enum Who { SELF, OPP, BOTH, BOTH_WITH_HAND }

    public record Draw(Who who, java.util.Set<String> keys) {}

    private static Map.Entry<Long, Draw> e(long id, Who who, String... keys) { return Map.entry(id, new Draw(who, java.util.Set.of(keys))); }

    public static final Map<Long, Draw> KEYS = Map.ofEntries(
            e(64880894L, Who.SELF, "charge_draw"),   // Stardust Charge Warrior
            e(22842126L, Who.SELF, "activate"),   // Pantheism of the Monarchs
            e(54241725L, Who.SELF, "prime_recycle"),   // The Prime Monarch
            e(1637760L, Who.OPP, "activate"),   // Grand Horn of Heaven
            e(78274190L, Who.SELF, "coral_draw"),   // Superheavy Samurai General Coral
            e(85374678L, Who.SELF, "green_draw"),   // Super Quantum Green Layer
            e(14816688L, Who.SELF, "grave_reborn"),   // Shuffle Reborn
            e(41141943L, Who.SELF, "transport"),   // Superheavy Samurai Transporter
            e(46259438L, Who.SELF, "activate"),   // Contract Laundering
            e(72413000L, Who.SELF, "grave_wings"),   // Fluffal Wings
            e(36704180L, Who.SELF, "grave_pk_armor"),   // The Phantom Knights of Fragile Armor
            e(81057455L, Who.SELF, "capture_draw"),   // Kaiju Capture Mission
            e(581014L, Who.SELF, "gust#draw"),   // Daigusto Emeral
            e(601193L, Who.SELF, "virgil_draw"),   // Virgil, Rock Star of the Burning Abyss
            e(691925L, Who.SELF, "activate"),   // Solar Recharge
            e(1073952L, Who.SELF, "activate"),   // Magic Planter
            e(1474910L, Who.SELF, "draw"),   // Bee List Soldier
            e(1475311L, Who.SELF, "activate"),   // Allure of Darkness
            e(1539051L, Who.SELF, "activate"),   // Space Gift
            e(1781310L, Who.SELF, "fuh#draw"),   // Fuh-Rin-Ka-Zan
            e(3370104L, Who.SELF, "phoenix"),   // Cyber Phoenix
            e(3657444L, Who.SELF, "valley#guard", "valley_draw"),   // Cyber Valley
            e(3717252L, Who.SELF, "beast#flip", "grave_beast#sent"),   // Shaddoll Beast
            e(3868277L, Who.SELF, "activate"),   // TGX3-DX2
            e(3972721L, Who.SELF, "activate"),   // Greed Grado
            e(4168871L, Who.SELF, "activate"),   // Cards for Black Feathers
            e(4334811L, Who.SELF, "recycle"),   // Scrap Recycler
            e(5795980L, Who.SELF, "activate"),   // Strike of the Monarchs
            e(5915629L, Who.OPP, "activate"),   // The Gift of Greed
            e(6849042L, Who.SELF, "draw"),   // Super-Ancient Dinobeast
            e(7736719L, Who.SELF, "cycle", "last_breath"),   // Vortex Trooper
            e(9298235L, Who.SELF, "activate"),   // Fluffal Crane
            e(9576193L, Who.SELF, "activate"),   // Monster Slots
            e(9744376L, Who.SELF, "activate"),   // Good Goblin Housekeeping
            e(11411223L, Who.SELF, "trade"),   // Number 10: Illumiknight
            e(11705261L, Who.SELF, "tactics"),   // Xyz Change Tactics
            e(11830996L, Who.SELF, "activate"),   // Ancient Leaf
            e(12079734L, Who.SELF, "delta#recycle"),   // Delta Tri
            e(12986778L, Who.SELF, "activate"),   // Boon of the Meklord Emperor
            e(13582837L, Who.SELF, "reload"),   // Infernity Randomizer
            e(13997673L, Who.SELF, "activate"),   // Core Compression
            e(14057297L, Who.BOTH, "activate"),   // Multiple Destruction
            e(14198496L, Who.SELF, "pipe"),   // Mystic Piper
            e(15582767L, Who.SELF, "echo_resonate"),   // Echo Oscillation
            e(16272453L, Who.SELF, "activate"),   // Armor Ninjitsu Art of Alchemy
            e(16435215L, Who.BOTH, "activate"),   // Dragged Down into the Grave
            e(17052477L, Who.SELF, "activate"),   // Guarded Treasure
            e(17183908L, Who.SELF, "path"),   // Yang Zing Path
            e(17626381L, Who.SELF, "resupply"),   // Supply Squad
            e(17760003L, Who.SELF, "dark"),   // Genex Ally Triarm
            e(17948378L, Who.SELF, "feast"),   // Jurrac Dino
            e(18386170L, Who.SELF, "pilgrim_draw"),   // Dante, Pilgrim of the Burning Abyss
            e(18756904L, Who.SELF, "activate"),   // White Elephant's Gift
            e(18960169L, Who.SELF, "draw"),   // Goblin Decoy Squad
            e(19932396L, Who.SELF, "activate"),   // First Step Towards Infestation
            e(19980975L, Who.SELF, "activate"),   // Diamond-Dust Cyclone
            e(20349913L, Who.SELF, "activate"),   // Galactic Charity
            e(20590784L, Who.SELF, "activate"),   // Stardust Re-Spark
            e(21113684L, Who.SELF, "supreme#draw"),   // Supreme Arcanite Magician
            e(21831848L, Who.SELF, "activate"),   // Gagagadraw
            e(22123627L, Who.SELF, "activate"),   // Moray of Greed
            e(22589918L, Who.SELF, "activate"),   // Reload
            e(23979249L, Who.SELF, "cycle"),   // Bujin Arasuda
            e(24268052L, Who.SELF, "activate"),   // Defense Draw
            e(24285858L, Who.SELF, "activate"),   // Gladiator's Return
            e(24694698L, Who.SELF, "harvest"),   // Naturia Marron
            e(24707869L, Who.SELF, "activate"),   // Bright Future
            e(25857246L, Who.SELF, "nk_offer"),   // Nekroz of Valkyrus
            e(26704411L, Who.SELF, "draw"),   // The Fabled Kokkator
            e(29863101L, Who.SELF, "activate"),   // Assault Teleport
            e(30042158L, Who.SELF, "ouroboros"),   // Cyber Ouroboros
            e(30461781L, Who.SELF, "activate"),   // Legacy of Yata-Garasu
            e(30741334L, Who.SELF, "coach_drill"),   // Coach King Giantrainer
            e(30922149L, Who.OPP, "activate"),   // Side Effects?
            e(31328739L, Who.OPP, "activate"),   // Psi-Impulse
            e(31677606L, Who.SELF, "activate"),   // Black and White Wave
            e(32146097L, Who.SELF, "pandora_box"),   // D/D Pandora
            e(32271987L, Who.SELF, "molt"),   // Featherizer
            e(32354768L, Who.SELF, "oracle_xyz"),   // Oracle of Zefra
            e(32566831L, Who.SELF, "activate"),   // Cards of the Red Stone
            e(33017655L, Who.SELF, "trade"),   // The Gates of Dark World
            e(33782437L, Who.BOTH, "activate"),   // One Day of Peace
            e(33784505L, Who.SELF, "activate"),   // Jar Robber
            e(33904024L, Who.SELF, "cash"),   // Shard of Greed
            e(33981008L, Who.SELF, "study"),   // The Grand Spellbook Tower
            e(34487429L, Who.SELF, "ruins_draw"),   // Ancient City - Rainbow Ruins
            e(34688023L, Who.SELF, "saw"),   // Edge Imp Saw
            e(35631584L, Who.SELF, "chart"),   // Constellar Star Chart
            e(35762283L, Who.SELF, "underdog"),   // Heart of the Underdog
            e(36042825L, Who.SELF, "shot"),   // One-Shot Wand
            e(37231841L, Who.SELF, "lighten"),   // Lighten the Load
            e(37576645L, Who.SELF, "activate"),   // Reckless Greed
            e(37806313L, Who.BOTH, "trade"),   // Caravan of the Ice Barrier
            e(37812118L, Who.BOTH, "activate"),   // Cup of Ace
            e(38120068L, Who.SELF, "activate"),   // Trade-In
            e(38167722L, Who.SELF, "activate"),   // Dark Spirit Art - Greed
            e(38757297L, Who.OPP, "tide"),   // Photon Leo
            e(39701395L, Who.SELF, "activate"),   // Cards of Consonance
            e(39703254L, Who.SELF, "inmato"),   // Inmato
            e(40465719L, Who.SELF, "activate"),   // Common Charity
            e(41367003L, Who.SELF, "activate"),   // Draw Muscle
            e(41386308L, Who.SELF, "lesson"),   // Mathematician
            e(41510920L, Who.SELF, "activate"),   // Stellarnova Alpha
            e(41858121L, Who.SELF, "activate"),   // Vylon Matter
            e(42541548L, Who.SELF, "coach"),   // Coach Goblin
            e(42664989L, Who.SELF, "activate"),   // Card of Sanctity
            e(43455065L, Who.SELF, "activate"),   // Magical Spring
            e(44424095L, Who.SELF, "activate"),   // Morphtronic Accelerator
            e(45725480L, Who.SELF, "activate"),   // Sacred Sword of Seven Stars
            e(45809008L, Who.SELF, "activate"),   // Destiny Draw
            e(45812361L, Who.SELF, "draw"),   // Cardcar D
            e(46031686L, Who.BOTH, "activate"),   // Damage Polarizer
            e(46565218L, Who.SELF, "gift"),   // Santa Claws
            e(46656406L, Who.SELF, "activate"),   // Mirror of Oaths
            e(47395382L, Who.SELF, "ragin"),   // Fabled Ragin
            e(48445393L, Who.SELF, "activate"),   // Scrapstorm
            e(48453776L, Who.SELF, "norleras"),   // Sky Scourge Norleras
            e(48576971L, Who.SELF, "necklace#draw"),   // Necklace of Command
            e(48712195L, Who.SELF, "trade"),   // Card Trader
            e(48737767L, Who.SELF, "marmite"),   // Marmiting Captain
            e(50032342L, Who.SELF, "draw"),   // Strategist of the Ice Barrier
            e(50091196L, Who.SELF, "draw"),   // Formula Synchron
            e(50615578L, Who.SELF, "scout"),   // Karakuri Ninja mdl 7749 "Nanashick"
            e(51194046L, Who.SELF, "pend_draw"),   // Qliphort Monolith
            e(51630558L, Who.SELF, "activate"),   // Advance Draw
            e(51865604L, Who.SELF, "vanish#draw"),   // ZS - Vanish Sage
            e(51960178L, Who.SELF, "cheer"),   // Fairy Cheer Girl
            e(52198054L, Who.SELF, "reload"),   // Blaze Accelerator Reload
            e(52417194L, Who.OPP, "activate"),   // Heavy Slump
            e(52817046L, Who.OPP, "activate"),   // Mind Wipe
            e(53519297L, Who.SELF, "activate"),   // Blackboost
            e(54048462L, Who.SELF, "valkyrus"),   // Fabled Valkyrus
            e(54762426L, Who.SELF, "activate"),   // Treasure Map
            e(54977057L, Who.SELF, "activate"),   // Cards from the Sky
            e(55144522L, Who.SELF, "activate"),   // Pot of Greed
            e(55428811L, Who.SELF, "activate"),   // Fifth Hope
            e(55673611L, Who.SELF, "activate"),   // Psychic Trigger
            e(55742055L, Who.SELF, "t_draw"),   // Noble Knights of the Round Table
            e(55935416L, Who.SELF, "hoard"),   // Number 56: Gold Rat
            e(56286179L, Who.SELF, "draw"),   // Drill Synchron
            e(56350972L, Who.SELF, "saffira"),   // Saffira, Queen of Dragons
            e(56611470L, Who.SELF, "revenge"),   // Artifacts Unleashed
            e(56840658L, Who.SELF, "draw"),   // Poison Draw Frog
            e(57690191L, Who.SELF, "polish"),   // Noble Knight Brothers
            e(57953380L, Who.SELF, "draw"),   // Card of Safe Return
            e(58369990L, Who.SELF, "eclipse"),   // Doomstar Magician
            e(59907935L, Who.SELF, "draw"),   // Cyber Archfiend
            e(60876124L, Who.SELF, "activate"),   // Rare Value
            e(61850482L, Who.OPP, "activate"),   // Level Modulation
            e(63274863L, Who.SELF, "sirius"),   // Satellarknight Sirius
            e(65422840L, Who.SELF, "feast"),   // Shutendoji
            e(65984457L, Who.SELF, "draw"),   // Gladiator Beast Torax
            e(66729231L, Who.SELF, "surge"),   // Gishki Zielgigas
            e(66976526L, Who.SELF, "bureido_draw"),   // Karakuri Steel Shogun mdl 00X "Bureido"
            e(67169062L, Who.SELF, "activate"),   // Pot of Avarice
            e(67237709L, Who.SELF, "town_redraw"),   // Kozmotown
            e(67443336L, Who.SELF, "activate"),   // Balance of Judgment
            e(67616300L, Who.SELF, "game"),   // Chicken Game
            e(67775894L, Who.SELF, "draw"),   // Wonder Wand
            e(68084557L, Who.SELF, "charge"),   // Power Tool Mecha Dragon
            e(68663748L, Who.SELF, "activate"),   // Fortune's Future
            e(68809475L, Who.SELF, "bonus"),   // Koa'ki Meiru Speeder
            e(69461394L, Who.SELF, "marshal"),   // Ally of Justice Field Marshal
            e(69584564L, Who.SELF, "activate"),   // Fragrance Storm
            e(69840739L, Who.BOTH_WITH_HAND, "turn#renew"),   // Artifact Durendal
            e(70245411L, Who.SELF, "vend"),   // Toy Vendor
            e(70368879L, Who.SELF, "activate"),   // Upstart Goblin
            e(70791313L, Who.SELF, "library"),   // Royal Magical Library
            e(71705144L, Who.SELF, "activate"),   // Performapal Recasting
            e(72345736L, Who.SELF, "united"),   // Six Samurai United
            e(72355441L, Who.SELF, "activate"),   // Xyz Gift
            e(72892473L, Who.BOTH_WITH_HAND, "activate"),   // Card Destruction
            e(73130445L, Who.SELF, "pend_lizard", "lizard_draw"),   // Performapal Lizardraw
            e(73289035L, Who.SELF, "tsuku_swap"),   // Bujintei Tsukuyomi
            e(73680966L, Who.SELF, "activate"),   // The Beginning of the End
            e(73866096L, Who.SELF, "activate"),   // Dodododraw
            e(74029853L, Who.SELF, "activate"),   // Golden Bamboo Sword
            e(74117290L, Who.BOTH, "activate"),   // Dark World Dealings
            e(74335036L, Who.SELF, "grave_substitute"),   // Fusion Substitute
            e(74506079L, Who.SELF, "draw"),   // Worm Zero
            e(74519184L, Who.BOTH, "activate"),   // Hand Destruction
            e(75105429L, Who.OPP, "activate"),   // Synchro Ejection
            e(75132317L, Who.SELF, "coil"),   // Brotherhood of the Fire Fist - Snake
            e(76224717L, Who.SELF, "advance"),   // Advance Zone
            e(76384284L, Who.SELF, "activate"),   // Trojan Gladiator Beast
            e(76751255L, Who.SELF, "activate"),   // Igknight Reload
            e(76925842L, Who.SELF, "parshath"),   // Darknight Parshath
            e(77538567L, Who.OPP, "activate"),   // Dark Bribe
            e(77561728L, Who.OPP, "activate"),   // Disturbance Strategy
            e(78933589L, Who.SELF, "stir"),   // Primordial Soup
            e(79571449L, Who.SELF, "activate"),   // Graceful Charity
            e(79979666L, Who.SELF, "bubble"),   // Elemental HERO Bubbleman
            e(80036543L, Who.SELF, "activate"),   // Hope for Escape
            e(80513550L, Who.SELF, "toll"),   // Dragon Queen of Tragic Endings
            e(81907872L, Who.SELF, "haunt"),   // Ghostrick Specter
            e(82016179L, Who.SELF, "activate"),   // Sylvan Charity
            e(82386016L, Who.SELF, "activate"),   // The Big Cattle Drive
            e(82633308L, Who.SELF, "activate"),   // Psychic Overload
            e(82639107L, Who.SELF, "activate"),   // Convert Contact
            e(83500096L, Who.SELF, "draw"),   // Genex Ally Solid
            e(83968380L, Who.SELF, "activate"),   // Jar of Greed
            e(85541675L, Who.SELF, "harvest"),   // Karakuri Anatomy
            e(85852291L, Who.SELF, "activate"),   // Magical Mallet
            e(86988864L, Who.SELF, "lacooda"),   // 3-Hump Lacooda
            e(87148330L, Who.SELF, "insight"),   // Tethys, Goddess of Light
            e(87614611L, Who.SELF, "activate"),   // Red Dragon Vase
            e(87649699L, Who.SELF, "sneeze"),   // Naturia Ragweed
            e(87836938L, Who.SELF, "vanguard"),   // Vylon Vanguard
            e(88197162L, Who.SELF, "activate"),   // Soul Transition
            e(88513608L, Who.SELF, "activate"),   // Card of Sacrifice
            e(88754763L, Who.SELF, "coach"),   // CXyz Coach Lord Ultimatrainer
            e(91110378L, Who.SELF, "sovereignty"),   // Star Seraph Sovereignty
            e(91449144L, Who.SELF, "breeze"),   // Caam, Serenity of Gusto
            e(93108433L, Who.SELF, "activate"),   // Monster Recovery
            e(93483212L, Who.SELF, "odin_wisdom"),   // Odin, Father of the Aesir
            e(93946239L, Who.SELF, "activate"),   // Into the Void
            e(94380860L, Who.SELF, "zero"),   // Number 103: Ragnazero
            e(94937430L, Who.SELF, "buck_draw"),   // Extra Buck
            e(95026693L, Who.OPP, "activate"),   // Soul of Fire
            e(95920682L, Who.SELF, "activate"),   // Heroic Gift
            e(96598015L, Who.SELF, "activate"),   // Pot of Riches
            e(97168905L, Who.OPP, "activate"),   // Miracle Locus
            e(97439308L, Who.SELF, "activate"),   // Chaos Greed
            e(97705809L, Who.SELF, "activate"),   // Supercharge
            e(98444741L, Who.SELF, "activate"),   // Accumulated Fortune
            e(98672567L, Who.SELF, "activate"),   // Pot of Dichotomy
            e(98891840L, Who.SELF, "activate"),   // Gladiator Beast's Respite
            e(98954106L, Who.SELF, "activate"),   // Jar of Avarice
            e(99284890L, Who.SELF, "avatar"),   // Avatar of The Pot
            e(53724621L, Who.SELF, "pend_guitar"),   // Performapal Guitartle
            e(99668578L, Who.SELF, "procyon"));   // Satellarknight Procyon
}
