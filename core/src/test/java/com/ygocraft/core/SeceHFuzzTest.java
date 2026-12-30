package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots sur les cartes du lot H (SECE, PGL2, YZ06, YF07) avec de quoi les alimenter et les contrarier. */
class SeceHFuzzTest {

    private static final List<String> MAIN = List.of("Rose Lover", "Rose Paladin", "Ghost Charon, the Underworld Boatman",
            "Blackwing - Kris the Crack of Dawn", "Blackwing - Pinaki the Waxing Moon", "Blackwing - Gale the Whirlwind",
            "Blackwing - Sirocco the Dawn", "Tristan, Knight of the Underworld", "Isolde, Belle of the Underworld",
            "Armored Zombie", "Trent", "Dragon Dowser", "Performapal Trampolynx", "Dragunity Divine Lance", "Dragunity Primus Pilus",
            "Dragunity Brandistock", "Legendary Maju Garzett", "Soul Transition", "Wall of Disruption", "Mystical Elf",
            "Mystical Elf", "Summoned Skull", "Gem-Knight Amber", "Sky Dragon", "Red-Eyes Black Dragon", "Blue-Eyes White Dragon",
            "Monster Reborn", "Fissure", "Dark Hole", "Mirror Force", "Sparks", "Scapegoat", "Penguin Soldier", "Krebons");

    private static final List<String> EXTRA = List.of("Number 52: Diamond Crab King", "Black Rose Moonlight Dragon",
            "Blackwing Tamer - Obsidian Hawk Joe", "Blackwing - Nothung the Starlight", "Number 95: Galaxy-Eyes Dark Matter Dragon",
            "Number 14: Greedy Sarameya", "Number 21: Frozen Lady Justice", "Gem-Knight Lady Lapis Lazuli", "Elemental HERO Mudballman",
            "Stardust Dragon", "Number 62: Galaxy-Eyes Prime Photon Dragon");

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> main = new ArrayList<>();
        for (String n : MAIN) { main.add(RealDuel.card(n).id()); main.add(RealDuel.card(n).id()); }
        while (main.size() > 40) main.remove(rng.nextInt(main.size()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        return new DuelDeck(main, extra);
    }

    @Test
    void botsPlayTheLotWithoutErrors() {
        FocusFuzzTest.run(300, 93_000L, SeceHFuzzTest::deck);
    }

    @Test
    void botsPlayTheLotInTagDuelsWithoutErrors() {
        FocusFuzzTest.run(80, 94_000L, SeceHFuzzTest::deck, true);
    }
}
