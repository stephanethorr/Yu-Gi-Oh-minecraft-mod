package com.ygocraft.engine.effect;

import java.util.Map;
import java.util.Set;

/**
 * Effets qui AJOUTENT une carte du Deck à la main : sous Thunder King Rai-Oh / Mistake ils ne peuvent pas être activés.
 * Une nouvelle carte qui cherche s'ajoute ici (clé de l'effet), sauf si la recherche est un « then you can » accessoire ;
 * les déclenchements obligatoires s'activent quand même, inutile de les lister. {@code SearchEffectsTest} vérifie les clés.
 */
public final class SearchEffects {
    private SearchEffects() {}

    private static Map.Entry<Long, Set<String>> e(long id, String... keys) { return Map.entry(id, Set.of(keys)); }

    public static final Map<Long, Set<String>> KEYS = Map.ofEntries(
            e(62038047L, "smith_search"), e(64063868L, "grave_eclipse"), e(99330325L, "grave_slumber"),   // BOSH lot D
            e(64280356L, "tin_reveal"), e(98301564L, "ariadne_search"),
            e(92746535L, "pend_luster_fetch"),   // Luster Pendulum
            e(24131534L, "pend_igknight"), e(61639289L, "pend_igknight"), e(97024987L, "pend_igknight"),   // Igknights
            e(24019092L, "pend_igknight"), e(50407691L, "pend_igknight"), e(96802306L, "pend_igknight"),
            e(14541657L, "moon_search"),   // Twilight Ninja Shingetsu
            e(12369277L, "blue_search"),   // Super Quantum Blue Layer
            e(79555535L, "phoenix_search"),   // Ignition Phoenix
            e(5929801L, "grave_fuzzy"),   // Raidraptor - Fuzzy Lanius
            e(30500113L, "grave_return"),   // Raidraptor - Return
            e(31061682L, "farm_search"),   // Kozmo Farmgirl
            e(67237709L, "town_wreck"),   // Kozmotown
            e(56111151L, "harbor"),   // Kyoutou Waterfront
            e(32354768L, "activate"),   // Oracle of Zefra
            e(58990362L, "zefraniu"),   // Zefraniu
            e(50155385L, "whisper"),   // Spiritual Whisper
            e(61173621L, "chain#attack", "chain#grave"),   // Edge Imp Chain
            e(23893227L, "grave_core#search"),   // Cyber Dragon Core
            e(39246582L, "dog#search"),   // Fluffal Dog
            e(65331686L, "owl#search"),   // Fluffal Owl
            e(70245411L, "grave_vendor#search"),   // Toy Vendor
            e(66127916L, "activate"),   // Fusion Reserve
            e(86686671L, "repair#search", "repair#both"),   // Cyber Repair Plant
            e(14472500L, "gokipon"),   // Gokipon
            e(34460239L, "activate"),   // Generation Shift
            e(73628505L, "activate"),   // Terraforming
            e(31991800L, "majespecter_seek"),   // Majespecter Raccoon - Bunbuku
            e(68395509L, "majespecter_seek"),   // Majespecter Crow - Yata
            e(94784213L, "majespecter_seek"),   // Majespecter Fox - Kyubi
            e(2759860L, "impact#search"),   // Graydle Impact
            e(26732909L, "justice"),   // Justice of Prophecy
            e(9354555L, "activate"),   // Photon Veil
            e(32807846L, "activate"),   // Reinforcement of the Army
            e(54031490L, "activate"),   // Shien's Smoke Signal
            e(68226653L, "grave_search"),   // Flamvell Dragnov
            e(4904812L, "search"),   // Genex Undine
            e(30399511L, "search"),   // Genex Power Planner
            e(28332833L, "search"),   // Flamvell Poun
            e(55046718L, "search"),   // Vylon Component
            e(47106439L, "seek"),   // Gishki Vision
            e(8611007L, "stoke"),   // Lavalval Dragun
            e(1644289L, "thread"),   // Vylon Segment
            e(95492061L, "manju"),   // Manju of the Ten Thousand Hands
            e(23401839L, "search"),   // Senju of the Thousand Hands
            e(57617178L, "search"),   // Sonic Bird
            e(51925772L, "search"),   // Dread Dragon
            e(74130411L, "scout"),   // Biofalcon
            e(135598L, "search"),   // Key Mouse
            e(31383545L, "echo"),   // XX-Saber Darksoul
            e(19182751L, "search"),   // Genex Neutron
            e(42280216L, "search"),   // Oracle of the Sun
            e(53039326L, "sample"),   // Iron Core Specimen Lab
            e(30770156L, "ship"),   // Core Transport Unit
            e(77207191L, "call"),   // Berfomet
            e(80651316L, "search"),   // Evolsaur Cerato
            e(80495985L, "search"),   // Photon Sabre Tiger
            e(16480084L, "search"),   // Evolsaur Pelta
            e(80908502L, "herald"),   // Elemental HERO Captain Gold
            e(24040093L, "grimro"),   // Fabled Grimro
            e(24432029L, "search"),   // Genex Blastfan
            e(54860010L, "search"),   // Worm Prince
            e(27004302L, "search"),   // Gem-Armadillo
            e(41431329L, "cube"),   // Vylon Cube
            e(74657662L, "material"),   // Vylon Material
            e(79816536L, "activate"),   // Summoner's Art
            e(57103969L, "activate"),   // Fire Formation - Tenki
            e(56321639L, "legacy"),   // Spellbook Star Hall
            e(36352429L, "thirst"),   // Vampire Dragon
            e(84764038L, "scarm#search"),   // Scarm, Malebranche of the Burning Abyss
            e(19814508L, "uast_search"),   // U.A. Stadium
            e(14882493L, "gaia_search"),   // Gaia, the Polar Knight
            e(60549248L, "volt_search"),   // Batteryman 9-Volt
            e(74153887L, "meanae#deck"),   // Dark Scorpion - Meanae the Thorn
            e(43797906L, "herald"),   // Warrior of Atlantis
            e(40044918L, "stratos#search"),   // Elemental HERO Stratos
            e(41172955L, "gear"),   // Green Gadget
            e(86445415L, "gear"),   // Red Gadget
            e(13839120L, "gear"),   // Yellow Gadget
            e(89997728L, "activate"),   // Toon Table of Contents
            e(17393207L, "herald"),   // Gravekeeper's Commandant
            e(70676581L, "search"),   // Dark General Freed
            e(79109599L, "search"),   // King of the Swamp
            e(99594764L, "corsesca"),   // Dragunity Corsesca
            e(22171591L, "search"),   // Doctor Cranium
            e(94886282L, "activate"),   // Charge of the Light Brigade
            e(67111213L, "dive"),   // Gishki Abyss
            e(29888389L, "seek"),   // Gishki Shadow
            e(31533704L, "recruit"),   // Mecha Phantom Beast Megaraptor
            e(90411554L, "ruler#banished"),   // Redox, Dragon Ruler of Boulders
            e(26400609L, "ruler#banished"),   // Tidal, Dragon Ruler of Waterfalls
            e(53804307L, "ruler#banished"),   // Blaster, Dragon Ruler of Infernos
            e(89399912L, "ruler#banished", "ruler#discard"),   // Tempest, Dragon Ruler of Storms
            e(11398059L, "call"),   // King of the Feral Imps
            e(31786629L, "search"),   // Thunder Dragon
            e(42940404L, "search"),   // Machina Gearframe
            e(78349103L, "search"),   // Machina Peacekeeper
            e(33365932L, "grave_shell"),   // Volcanic Shell
            e(36687247L, "tg_search"),   // T.G. Rush Rhino
            e(94243005L, "legacy"),   // Chaos Zone
            e(28194325L, "clasp"),   // Heroic Challenger - Clasp Sword
            e(38973775L, "search"),   // Photon Lizard
            e(213326L, "activate"),   // E - Emergency Call
            e(99075257L, "activate"),   // D - Time
            e(10759529L, "activate"),   // Kid Guard
            e(35224440L, "activate"),   // Gladiator Proving Ground
            e(15839054L, "search"),   // Synchro Fusionist
            e(1050684L, "activate"),   // Scrapyard
            e(37322745L, "forest_search"),   // Naturia Forest
            e(99177923L, "search"),   // Infernity Archfiend
            e(9848939L, "scout"),   // Woodland Archer
            e(71519605L, "fetch"),   // Oshaleon
            e(96729612L, "activate"),   // Preparation of Rites
            e(43114901L, "loot"),   // Gem-Knight Sardonyx
            e(78486968L, "search"),   // Constellar Sheratan
            e(14759024L, "search"),   // Constellar Zubeneschamali
            e(35419032L, "infect"),   // Infestation Infection
            e(91279700L, "search"),   // Evilswarm Ophion
            e(26902560L, "activate"),   // Fusion Sage
            e(80186010L, "herald"),   // Destroyersaurus
            e(12171659L, "herald"),   // Zeradias, Herald of Heaven
            e(48675364L, "herald"),   // Archfiend General
            e(75064463L, "herald"),   // Harpie Queen
            e(6256844L, "search"),   // R-Genex Turbo
            e(65149697L, "search"),   // R-Genex Crusher
            e(1533292L, "search"),   // R-Genex Magma
            e(38528901L, "strike"),   // Shock Troops of the Ice Barrier
            e(73483491L, "search"),   // Vindikite R-Genex
            e(18698739L, "litter"),   // Garbage Ogre
            e(38525760L, "howl"),   // Hazy Flame Cerbereus
            e(9560338L, "reap"),   // Reaper of Prophecy
            e(60992364L, "search"),   // ZW - Leo Arms
            e(45869829L, "boost"),   // Quick Booster
            e(22446869L, "lore"),   // Mermail Abyssteus
            e(40048324L, "search"),   // Arcane Apprentice
            e(3431737L, "fetch"),   // Assault Beast
            e(2619149L, "spoils"),   // Gladiator Beast Samnite
            e(94681654L, "activate"),   // Raptor Wing Strike
            e(80402389L, "sanctuary"),   // Verdant Sanctuary
            e(77229910L, "activate"),   // Morphtronic Forcefield
            e(10456559L, "tadpoles"),   // T.A.D.P.O.L.E.
            e(21790410L, "inz_search"),   // Inzektor Centipede
            e(91188343L, "earth"),   // The Agent of Mystery - Earth
            e(74968065L, "call"),   // Hecatrice
            e(7512044L, "activate"),   // Gather Your Mind
            e(97697678L, "saucer"),   // Flying Saucer Muusik'i
            e(95027497L, "hanzo_art", "hanzo_ninja"),   // Ninja Grandmaster Hanzo
            e(21390858L, "search"),   // Familiar-Possessed - Dharc
            e(78811937L, "activate"),   // Creeping Darkness
            e(48588176L, "swarm"),   // Danipon
            e(32339440L, "yamato_search"),   // Bujin Yamato
            e(66540884L, "heir"),   // Archfiend Heiress
            e(91812341L, "hole"),   // Traptrix Myrmeleo
            e(37511832L, "beacon"),   // Sargasso Lighthouse
            e(68661341L, "activate"),   // Single Purchase
            e(30929786L, "crow"),   // Brotherhood of the Fire Fist - Rooster
            e(55154048L, "draupnir_search"),   // Nordic Relic Draupnir
            e(80204957L, "activate"),   // Karakuri Cash Cache
            e(15576074L, "engine"),   // Resonator Engine
            e(81275020L, "terrortop_search"),   // Speedroid Terrortop
            e(14464864L, "gleipnir"),   // Gleipnir, the Fetters of Fenrir
            e(45215453L, "fetch"),   // Vylon Delta
            e(47325505L, "activate"),   // Fossil Dig
            e(60228941L, "snow"),   // Snoww, Unlight of Dark World
            e(91351370L, "whirl"),   // Black Whirlwind
            e(82693042L, "seek"),   // Sphere of Chaos
            e(64627453L, "search"),   // Ojama Blue
            e(49681811L, "recruit"),   // Freed the Matchless General
            e(17189532L, "call"),   // Phantom Bounzer
            e(25377819L, "activate"),   // Hieratic Seal of Convocation
            e(88760522L, "activate"),   // Evo-Diversity
            e(90887783L, "activate"),   // Draconnection
            e(11868731L, "recipe", "recipe_flip"),   // Madolche Magileine
            e(48252330L, "butler"),   // Madolche Butlerusk
            e(923596L, "fold"),   // Geargiarmor
            e(89739383L, "activate"),   // Spellbook of Secrets
            e(51405049L, "activate"),   // Where Arf Thou?
            e(87890143L, "activate"),   // Generation Force
            e(73146473L, "search"),   // Cross Porter
            e(45547649L, "search"),   // Birdface
            e(95772051L, "knight_arm"),   // Ignoble Knight of Black Laundsallyn
            e(97526666L, "scout"),   // Planet Pathfinder
            e(58471134L, "search"),   // Mermail Abysspike
            e(21954587L, "lore"),   // Mermail Abyssmegalo
            e(52404456L, "deliver"),   // Madolche Messengelato
            e(48049769L, "call"),   // Thunder Sea Horse
            e(80885284L, "ghost_call"),   // Ghostrick Jiangshi
            e(16279989L, "loot"),   // Ghostrick Stein
            e(53678698L, "thunder", "relic"),   // Bujin Mikazuchi
            e(88728507L, "grimoire"),   // Vampire Sorcerer
            e(16889337L, "call"),   // Aratama
            e(61466310L, "return"),   // Return of the Monarchs
            e(24845628L, "broom"),   // Magicalized Duston Mop
            e(83519853L, "spoils"),   // Ignoble Knight of High Laundsallyn
            e(99234526L, "search"),   // White Dragon Wyverburster
            e(61901281L, "search"),   // Black Dragon Collapserpent
            e(6320631L, "search"),   // Koa'ki Meiru Boulder
            e(34116027L, "search"),   // Dragunity Knight - Gae Dearg
            e(98555327L, "seek"),   // Galaxy Wizard
            e(84824601L, "search"),   // Botanical Girl
            e(44364207L, "search"),   // Jade Knight
            e(63223467L, "search"),   // Rai-Mei
            e(8175346L, "search"),   // Poki Draco
            e(95714077L, "assembly"),   // Wind-Up Factory
            e(90592429L, "thread"),   // Vylon Filament
            e(51324455L, "activate"),   // Underworld Egg Clutch
            e(64910482L, "tg_search"),   // T.G. Cyber Magician
            e(1315120L, "tg_search"),   // T.G. Striker
            e(293542L, "tg_search"),   // T.G. Warwolf
            e(50893987L, "search"),   // Gladiator Beast Tygerius
            e(23008320L, "activate"),   // Resonator Call
            e(67328336L, "blueprint"),   // Meklord Fortress
            e(62265044L, "ravine#add"),   // Dragon Ravine
            e(96363153L, "activate"),   // Tuning
            e(84206435L, "activate"),   // Medallion of the Ice Barrier
            e(64734090L, "flip"),   // Gem-Turtle
            e(92784374L, "flip"),   // Gishki Ariel
            e(51916032L, "search"),   // Jinzo - Jector
            e(98287529L, "pain_search"),   // Amorphactor Pain
            e(50554729L, "infection_search"),   // Amorphage Infection
            e(13048472L, "activate"),   // Pre-Preparation of Rites
            e(86541496L, "activate"),   // Left Arm Offering
            e(12451640L, "obs_search", "obs_tribute")   // Frontline Observer
    );
}
