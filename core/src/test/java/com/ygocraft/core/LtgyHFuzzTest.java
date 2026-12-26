package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots sur les cartes du lot H de LTGY, avec leurs archétypes, détachements, retours en main et destructions. */
class LtgyHFuzzTest {

    private static final List<String> MAIN = List.of("Gagagawind", "Constellar Sombre", "Evilswarm Kerykeion", "Gagaga Child",
            "Heroic Challenger - Ambush Soldier", "Heroic Challenger - Clasp Sword", "Blizzard Falcon", "Ghost Fairy Elfobia",
            "Magnum Shield", "Gentlemander", "Altitude Knight", "Puzzle Reborn",
            "Constellar Pollux", "Constellar Virgo", "Constellar Algiedi", "Evilswarm Golem", "Evilswarm Heliotrope", "Steelswarm Girastag",
            "Gagaga Magician", "Gagaga Girl", "Heroic Challenger - Double Lance", "Heroic Challenger - Extra Sword",
            "Harpie Lady", "Mystical Elf", "Summoned Skull", "Man-Eater Bug",
            "Dark Hole", "Compulsory Evacuation Device", "Axe of Despair", "Penguin Soldier");

    private static final List<String> EXTRA = List.of("Constellar Omega", "CXyz Battleship Cherry Blossom", "CXyz Simon the Great Moral Leader",
            "CXyz Dark Fairy Cheer Girl", "Coach King Giantrainer", "Mechquipped Angineer", "Zubaba General", "Fairy Cheer Girl",
            "Battlecruiser Dianthus", "Norito the Moral Leader", "Gem-Knight Pearl");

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
        FocusFuzzTest.run(300, 91_000L, LtgyHFuzzTest::deck);
    }
}
