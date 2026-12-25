package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot A d'ORCS / GAOV (dont des Duels en Équipe). */
class OrcsAFuzzTest {
    private static final String[] MAIN = {"Inzektor Axe - Zektahawk", "Inzektor Hornet", "Inzektor Ant", "Inzektor Centipede",
            "Inzektor Dragonfly", "Inzektor Giga-Mantis", "Inzektor Giga-Weevil", "Armor Blast", "Inzektor Sword - Zektkaliber",
            "Inzektor Orb", "Variable Form", "Inzektor Hopper", "Inzektor Firefly", "Inzektor Ladybug", "Inzektor Earwig",
            "Inzektor Giga-Cricket", "Final Inzektion", "Inzektor Crossbow - Zektarrow", "Zekt Conversion", "Inzektor Gauntlet",
            "Overlay Eater", "That Wacky Magic!", "Dicephoon", "Flelf", "Sealing Ceremony of Katon", "Overlay Owl", "Doom Donuts",
            "Inzektor Hornet", "Inzektor Centipede", "Inzektor Dragonfly", "UFO Turtle", "Mystical Space Typhoon", "Fissure",
            "Monster Reborn", "Book of Moon", "Kuriboh", "Call of the Haunted", "Solemn Judgment"};
    private static final String[] EXTRA = {"Inzektor Exa-Beetle", "Inzektor Exa-Stag", "Number 39: Utopia", "Number 17: Leviathan Dragon"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuels() { FocusFuzzTest.run(400, 2_110_301, OrcsAFuzzTest::deck); }

    @Test
    void teamDuels() { FocusFuzzTest.run(40, 2_110_901, OrcsAFuzzTest::deck, true); }
}
