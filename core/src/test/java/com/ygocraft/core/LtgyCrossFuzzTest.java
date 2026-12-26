package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots qui mélangent les cartes de deux lots de LTGY (interactions entre lots), en Duel simple et en Équipe. */
class LtgyCrossFuzzTest {

    private static final List<List<String>> MAIN = List.of(
            List.of("Mecha Phantom Beast Turtletracer", "Mecha Phantom Beast Megaraptor", "Mecha Phantom Beast Tetherwolf", "Mecha Phantom Beast Blackfalcon", "Mecha Phantom Beast Stealthray", "Mecha Phantom Beast Hamstrat", "Scramble!! Scramble!!", "Aerial Recharge", "Do a Barrel Roll", "Five Brothers Explosion", "Duck Fighter", "Memory Loss", "Caligo Claw Crow", "Ganbara Lancer", "Magical Undertaker", "Starfish"),
            List.of("Battlin' Boxer Headgeared", "Battlin' Boxer Glassjaw", "Battlin' Boxer Sparrer", "Battlin' Boxer Switchitter", "Battlin' Boxer Counterpunch", "Gimmick Puppet Egg Head", "Gimmick Puppet Gear Changer", "Gimmick Puppet Twilight Joker", "Gimmick Puppet Scissor Arms", "Gimmick Puppet Nightmare", "Box of Friends", "Puppet Ritual", "Sacred Sword of Seven Stars", "Xyz Block", "Little Fairy"),
            List.of("Brotherhood of the Fire Fist - Wolf", "Brotherhood of the Fire Fist - Leopard", "Brotherhood of the Fire Fist - Rhino", "Brotherhood of the Fire Fist - Buffalo", "Fire Formation - Gyokkou", "Fire Formation - Kaiyo", "Brotherhood of the Fire Fist - Coyote", "Stoic Challenge", "Fire King Avatar Garunix", "Torrential Reborn", "Xyz Revenge", "Overlay Capture", "Aurora Wing", "Bite Bug", "Blue Mountain Butterspy", "Big Whale", "Resurrection of Chakra"),
            List.of("Sharkraken", "Panther Shark", "Eagle Shark", "Mermail Abyssocea", "Legendary Atlantean Tridon", "Abyss-scale of the Mizuchi", "Mermail Abyssbalaen", "Green Duston", "Trifortressops", "Crane Crane", "Tatakawa Knight", "Swords of Burning Light", "Dotedotengu", "Butterspy Protection"),
            List.of("Rank-Up-Magic Barian's Force", "Rank-Up-Magic Limited Barian's Force", "ZW - Eagle Claw", "Chronomaly Aztec Mask Golem", "Chronomaly Cabrera Trebuchet", "Chronomaly Mud Golem", "Chronomaly Sol Monolith", "Number Wall"),
            List.of("Wheel of Prophecy", "Madolche Hootcake", "Spellbook of Judgment", "Madolche Nights", "Noble Knight Gwalchavad", "Noble Arms of Destiny", "Spellbook of Miracles", "High Tide on Fire Island", "Gogogo Gigas", "Jewels of the Valiant", "Zombowwow", "Bachibachibachi", "Mimimic", "Heraldry Record", "Sonic Warrior"),
            List.of("Radius, the Half-Moon Dragon", "Parsec, the Interstellar Dragon", "Harpie Channeler", "Windrose the Elemental Lord", "Redox, Dragon Ruler of Boulders", "Tidal, Dragon Ruler of Waterfalls", "Blaster, Dragon Ruler of Infernos", "Tempest, Dragon Ruler of Storms", "Hysteric Sign", "Dragoncarnation", "Reactan, Dragon Ruler of Pebbles", "Stream, Dragon Ruler of Droplets", "Burner, Dragon Ruler of Sparks", "Lightning, Dragon Ruler of Drafts", "Pinpoint Guard", "Risebell the Star Adjuster", "Gash the Dust Lord", "Mind Drain"),
            List.of("Gagagawind", "Constellar Sombre", "Evilswarm Kerykeion", "Gagaga Child", "Heroic Challenger - Ambush Soldier", "Heroic Challenger - Clasp Sword", "Blizzard Falcon", "Ghost Fairy Elfobia", "Magnum Shield", "Gentlemander", "Altitude Knight", "Puzzle Reborn"),
            List.of("Geargiagear", "Summon Breaker", "Chakra", "Insect Armor with Laser Cannon"));

    private static final List<List<String>> EXTRA = List.of(
            List.of("Mecha Phantom Beast Dracossack", "Battlecruiser Dianthus", "Totem Bird", "Photon Alexandra Queen"),
            List.of("Battlin' Boxer Lead Yoke", "Number 105: Battlin' Boxer Star Cestus", "Number C105: Battlin' Boxer Comet Cestus", "Number 15: Gimmick Puppet Giant Grinder", "Princess Cologne"),
            List.of("Brotherhood of the Fire Fist - Cardinal", "CXyz Coach Lord Ultimatrainer", "Unformed Void"),
            List.of("Shark Fortress", "CXyz Skypalace Babylon", "CXyz Comics Hero Legend Arthur", "Ice Beast Zerofyne", "Skypalace Gangaridai", "Comics Hero King Arthur"),
            List.of("Number 107: Galaxy-Eyes Tachyon Dragon", "Number 69: Heraldry Crest", "Number 22: Zombiestein", "Number C39: Utopia Ray V", "Number 54: Lion Heart", "Number 44: Sky Pegasus", "Number 49: Fortune Tune", "Number 57: Tri-Head Dust Dragon", "Number 63: Shamoji Soldier", "Number 74: Master of Blades", "Number 85: Crazy Box", "Number 87: Queen of the Night"),
            List.of("CXyz Mechquipped Djinn Angeneral", "Blackwing - Gram the Shining Star", "Norito the Moral Leader", "Night Papilloperative", "King of the Feral Imps"),
            List.of("Harpie's Pet Phantasmal Dragon", "Gauntlet Launcher"),
            List.of("Constellar Omega", "CXyz Battleship Cherry Blossom", "CXyz Simon the Great Moral Leader", "CXyz Dark Fairy Cheer Girl", "Coach King Giantrainer", "Mechquipped Angineer", "Zubaba General", "Fairy Cheer Girl"),
            List.of("Barox"));

    /** Monstres à sacrifier/superposer et perturbations communes. */
    private static final List<String> STAPLES = List.of("Mystical Elf", "Summoned Skull", "Man-Eater Bug", "Penguin Soldier",
            "Dark Hole", "Compulsory Evacuation Device", "Mystical Space Typhoon", "Book of Moon", "Monster Reborn", "Change of Heart",
            "Call of the Haunted", "Scapegoat", "Trap Hole", "Magic Jammer", "Effect Veiler", "Giant Trunade");

    private static DuelDeck deck(SplittableRandom rng) {
        List<String> pool = new ArrayList<>(), ex = new ArrayList<>(EXTRA.stream().flatMap(List::stream).toList());
        int a = rng.nextInt(MAIN.size()), b = (a + 1 + rng.nextInt(MAIN.size() - 1)) % MAIN.size();
        pool.addAll(MAIN.get(a));
        pool.addAll(MAIN.get(b));
        List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 8; i++) main.add(RealDuel.card(STAPLES.get(rng.nextInt(STAPLES.size()))).id());
        while (main.size() < 40 && !pool.isEmpty()) main.add(RealDuel.card(pool.remove(rng.nextInt(pool.size()))).id());
        while (main.size() < 40) main.add(RealDuel.card(STAPLES.get(rng.nextInt(STAPLES.size()))).id());
        while (extra.size() < 15) extra.add(RealDuel.card(ex.remove(rng.nextInt(ex.size()))).id());
        return new DuelDeck(main, extra);
    }

    @Test
    void botsMixTheLots() {
        FocusFuzzTest.run(Integer.getInteger("ygocraft.cross.duels", 250), 777_000L, LtgyCrossFuzzTest::deck);
    }

    @Test
    void botsMixTheLotsInTagDuels() {
        FocusFuzzTest.run(Integer.getInteger("ygocraft.cross.duels", 250) / 3, 888_000L, LtgyCrossFuzzTest::deck, true);
    }
}
