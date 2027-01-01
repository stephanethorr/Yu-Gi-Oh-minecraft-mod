package com.ygocraft.engine.effect;

import java.util.Map;
import java.util.Set;

/**
 * Effets qui envoient des cartes du Deck au Cimetière : non proposés tant que c'est interdit (Stellarknight Constellar
 * Diamond). Une carte nouvelle qui envoie du Deck s'ajoute ici (les effets obligatoires sont ignorés d'office).
 * {@code DeckSendCoverageTest} les repère par leur texte.
 */
public final class DeckSendEffects {
    private DeckSendEffects() {}

    private static Map.Entry<Long, Set<String>> e(long id, String... keys) { return Map.entry(id, Set.of(keys)); }

    public static final Map<Long, Set<String>> KEYS = Map.ofEntries(
            e(27552504L, "beatrice_mill"), e(87835759L, "creation_send"), e(39913299L, "activate"),   // SHVI lot H
            e(96570609L, "ehther_descend"),   // Ehther the Heavenly Monarch
            e(23064604L, "erebus_descend"),   // Erebus the Underworld Monarch
            e(21565445L, "nepta_call"),   // Neptabyss, the Atlantean Prince
            e(37679169L, "delta_shrink"), e(64280356L, "tin_reveal"),   // BOSH lot D
            e(37675907L, "accel#up", "accel#down"),   // Accel Synchron
            e(58753372L, "alphan_reveal"),   // Super Quantal Fairy Alphan
            e(79531196L, "rose_bloom"),   // Crystal Rose
            e(30100551L, "minerva_mill", "minerva_fall"),   // Minerva, the Exalted Lightsworn
            e(7394770L, "activate"),   // Brilliant Fusion
            e(71612253L, "tell_contract"),   // D/D/D Marksman King Tell
            e(58446973L, "decatron"),   // Infernoid Decatron
            e(63821877L, "grave_pk_gloves"),   // The Phantom Knights of Ragged Gloves
            e(83236601L, "rr_trib_mill"),   // Raidraptor - Tribute Lanius
            e(97567736L, "tomahawk_copy"),   // Edge Imp Tomahawk
            e(691925L, "activate"),   // Solar Recharge
            e(1033312L, "activate"),   // Painful Decision
            e(22227683L, "circuit"),   // Deskbot 004
            e(63060238L, "blaze#send"),   // Elemental HERO Blazeman
            e(1050186L, "mill"),   // Satellarknight Unukalhai
            e(1409474L, "riddle"),   // Hazy Flame Sphynx
            e(2061963L, "mill"),   // Number 104: Masquerade
            e(3280747L, "activate"),   // Sixth Sense
            e(3283679L, "bury"),   // Evoltile Lagosucho
            e(4334811L, "dump"),   // Scrap Recycler
            e(4904812L, "search"),   // Genex Undine
            e(6351548L, "dawn#field"),   // Dawn Knight
            e(62017867L, "grave_gloves"),   // Superheavy Samurai Gigagloves
            e(6967870L, "cliff_mill"),   // Dark Scorpion - Cliff the Trap Remover
            e(7076131L, "activate"),   // Next to be Lost
            e(11722335L, "mill"),   // Worm Xex
            e(11834972L, "blast"),   // Laval Blaster
            e(12644061L, "guard"),   // Advanced Dark
            e(14536035L, "grepher"),   // Dark Grepher
            e(14550855L, "activate"),   // Infernity Inferno
            e(20366274L, "send"),   // El Shaddoll Construct
            e(20781762L, "activate"),   // Rock Bombardment
            e(22201234L, "ward"),   // Lightsworn Barrier
            e(24694698L, "sow"),   // Naturia Marron
            e(25460258L, "flare"),   // Darkflare Dragon
            e(27207573L, "activate"),   // Infestation Tool
            e(28985331L, "knight"),   // Armageddon Knight
            e(29216967L, "send"),   // Gimmick Puppet Scissor Arms
            e(23649496L, "patriarch#grave"),   // Number 18: Heraldry Patriarch
            e(29515122L, "drill"),   // Digvorzhak, King of Heavy Industry
            e(30328508L, "squamata#flip", "grave_squamata#sent"),   // Shaddoll Squamata
            e(30575681L, "search"),   // Noble Knight Bedwyr
            e(30915572L, "reveal"),   // Gallis the Star Beast
            e(32271987L, "molt"),   // Featherizer
            e(33198837L, "beast_block"),   // Naturia Beast
            e(33302407L, "poison"),   // Poison Chain
            e(36916401L, "activate"),   // Battlin' Boxing Spirits
            e(38318146L, "activate"),   // Tyrant's Tantrum
            e(38898779L, "muster"),   // Colossal Fighter/Assault Mode
            e(40607210L, "drain"),   // Vampire Grace
            e(41386308L, "solve"),   // Mathematician
            e(41620959L, "activate"),   // Dragon Shrine
            e(42110434L, "wings"),   // Naturia Butterfly
            e(42256406L, "guard"),   // Card Blocker
            e(45118716L, "recycle"),   // Spell Recycler
            e(45742626L, "reaper_mill"),   // Pilgrim Reaper
            e(46052429L, "activate"),   // Advanced Ritual Art
            e(48445393L, "activate"),   // Scrapstorm
            e(48768179L, "gorg#mill"),   // Dark Scorpion - Gorg the Strong
            e(51282878L, "grave_plant"),   // Fishborg Planter
            e(52105192L, "activate"),   // Hidden Armory
            e(54161401L, "rock_rise"),   // Naturia Rock
            e(54591086L, "activate"),   // Virus Cannon
            e(55624610L, "hunt"),   // Scrap Hunter
            e(55742055L, "t_send"),   // Noble Knights of the Round Table
            e(57774843L, "judgment"),   // Judgment Dragon
            e(58947797L, "drain"),   // Vampire Duke
            e(60728397L, "activate"),   // Venom Shot
            e(60992105L, "rage"),   // Blackfeather Darkrage Dragon
            e(61777313L, "vanadis_level"),   // Vanadis of the Nordic Ascendant
            e(62265044L, "ravine#send"),   // Dragon Ravine
            e(62633180L, "activate"),   // Assault on GHQ
            e(62980542L, "activate"),   // Destruction of Destiny
            e(63175639L, "send"),   // Fool of Prophecy
            e(64245689L, "meliae_send"),   // Meliae of the Trees
            e(67441435L, "grave_bloom"),   // Glow-Up Bulb
            e(69155991L, "feed"),   // Scrap Shark
            e(72142276L, "activate"),   // Molten Conduction Field
            e(72710085L, "shine"),   // Jewels of the Valiant
            e(73176465L, "arrow"),   // Felis, Lightsworn Archer
            e(75141056L, "activate"),   // Hero Mask
            e(77505534L, "activate"),   // Sinister Shadow Games
            e(77558536L, "raid"),   // Raiden, Hand of the Lightsworn
            e(79867938L, "send"),   // Battlin' Boxer Headgeared
            e(81439174L, "activate"),   // Foolish Burial
            e(81962318L, "send"),   // Dragunity Tribus
            e(82639107L, "activate"),   // Convert Contact
            e(83531441L, "descent"),   // Dante, Traveler of the Burning Abyss
            e(84650463L, "slushy_send"),   // Slushy
            e(84968490L, "activate"),   // Needlebug Nest
            e(85087012L, "mill"),   // Card Trooper
            e(85718645L, "drain"),   // Delg the Dark Monarch
            e(85771019L, "mill"),   // Darklord Asmodeus
            e(86346643L, "neos_monsters", "neos_spells", "neos_grave"),   // Rainbow Neos
            e(89312388L, "prisma"),   // Elemental HERO Prisma
            e(89893715L, "mill"),   // Laval Miller
            e(90616316L, "flip"),   // The Fabled Peggulsus
            e(90951921L, "activate"),   // Chronomaly Technology
            e(92219931L, "activate"),   // Simultaneous Loss
            e(94381039L, "celestia"),   // Celestia, Lightsworn Angel
            e(94886282L, "activate"),   // Charge of the Light Brigade
            e(96363153L, "activate"),   // Tuning
            e(96594609L, "ember"),   // Fire King Avatar Kirin
            e(96938986L, "call"),   // Resonance Insect
            e(97750534L, "entropy"),   // The Agent of Entropy - Uranus
            e(9342162L, "cagna#gy"),   // Cagna, Malebranche of the Burning Abyss
            e(10530913L, "sageq_dig"),   // Sylvan Sagequoia
            e(27796375L, "sorc#banish"),   // Great Sorcerer of the Nekroz
            e(49959355L, "zombie_mill"),   // Uni-Zombie
            e(52198054L, "grave_reload"),   // Blaze Accelerator Reload
            e(58820923L, "annihilate"),   // Number 95: Galaxy-Eyes Dark Matter Dragon
            e(63942761L, "dredge"),   // Gishki Noellia
            e(88123329L, "feed"),   // Spiritual Beast Rampengu
            e(94432298L, "launch"),   // Void Launch
            e(2407147L, "flow"),   // Laval Volcano Handmaiden
            e(10406322L, "declare"),   // Alsei, the Sylvan High Protector
            e(10753491L, "sprout"),   // Sylvan Cherubsprout
            e(11682713L, "slash"),   // Sylvan Bladefender
            e(13093792L, "dude"),   // Destiny HERO - Diamond Dude
            e(15381252L, "soul"),   // Berserker Soul
            e(16404809L, "bandit"),   // Kuribandit
            e(17189677L, "activate"),   // Snake Rain
            e(18631392L, "weigh"),   // Ma'at
            e(20579538L, "sprout_tribute"),   // Sylvan Princessprout
            e(21496848L, "maw"),   // Evigishki Tetrogre
            e(22796548L, "oath"),   // Archfiend's Oath
            e(25824484L, "hermit"),   // Sylvan Hermitree
            e(26400609L, "ruler#discard"),   // Tidal, Dragon Ruler of Waterfalls
            e(36046926L, "leaf"),   // Sylvan Marshalleaf
            e(41201555L, "mill"),   // Koa'ki Meiru Gravirose
            e(43040603L, "activate"),   // Monster Gate
            e(47077318L, "fall"),   // Sylvan Mikorange
            e(47741109L, "fall", "bloom"),   // Sylvan Snapdrassinagon
            e(49838105L, "slide"),   // Sylvan Waterslide
            e(53670497L, "ashes_mill"),   // Hieratic Seal From the Ashes
            e(55348096L, "activate"),   // Arsenal Robber
            e(58577036L, "activate"),   // Reasoning
            e(60990740L, "grave_jack"),   // Absolute King Back Jack
            e(62434031L, "flower"),   // Sylvan Flowerknight
            e(63018036L, "activate"),   // Iron Core Immediate Disposal
            e(63257623L, "peas"),   // Sylvan Peaskeeper
            e(70222318L, "mountain"),   // Mount Sylvania
            e(73136204L, "lotus"),   // Sylvan Lotuswain
            e(99429730L, "oak"),   // Sylvan Guardioak
            e(99641328L, "flipped_spores"),   // Sylvan Komushroomo
            e(99916754L, "seal"),    // Naturia Exterio
            e(82734805L, "tierra"),   // Infernoid Tierra
            e(6511113L, "rafflesia"),   // Traptrix Rafflesia
            e(81035362L, "grave_rhino_feed"),   // Fiendish Rhino Warrior
            e(84058253L, "rampage_rage")   // Chimeratech Rampage Dragon
    );
}
