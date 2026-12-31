package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Duels de bots au hasard avec les cartes du lot G (BOSH) et ce qui les déclenche. */
class BoshGFuzzTest {
    private static final String[] BUSTERS = {"Buster Blader", "Buster Blader, the Destruction Swordmaster", "Buster Whelp of the Destruction Swordsman",
            "Dragon Buster Destruction Sword", "Wizard Buster Destruction Sword", "Robot Buster Destruction Sword", "Destruction Swordsman Fusion",
            "Karma of the Destruction Swordsman", "Destruction Sword Flash", "Blue-Eyes White Dragon", "Baby Dragon", "Book of Moon",
            "Monster Reborn", "Dark Hole", "Sangan", "Junk Synchron", "Mystical Space Typhoon", "Trap Hole", "Toon World", "Toon Buster Blader"};
    private static final String[] MIXED = {"Black Luster Soldier - Sacred Soldier", "Arisen Gaia the Fierce Knight", "Black Luster Soldier",
            "Black Luster Ritual", "Deskbot 008", "Deskbot 005", "Deskbot 001", "Deskbot 003", "Quaking Mirror Force", "Reject Reborn",
            "Junk Synchron", "Sangan", "Celtic Guardian", "Beaver Warrior", "Share the Pain", "Dark Hole", "Monster Reborn", "Book of Moon",
            "Mystical Elf", "Cyber Dragon"};
    private static final List<String> EXTRA_BUSTERS = List.of("Buster Blader, the Dragon Destroyer Swordsman", "Buster Dragon", "Junk Warrior", "Dark Paladin");
    private static final List<String> EXTRA_GOYO = List.of("Goyo Emperor", "Goyo Defender", "Goyo King", "Junk Warrior", "Goyo Guardian");

    private static DuelDeck deck(SplittableRandom rng, String[] cards, List<String> extra) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
        List<Long> out = new ArrayList<>();
        for (String n : extra) for (int i = 0; i < 2; i++) out.add(RealDuel.card(n).id());
        return new DuelDeck(ids, out);
    }

    @Test
    void busters() { FocusFuzzTest.run(150, 710_001, rng -> deck(rng, BUSTERS, EXTRA_BUSTERS)); }

    @Test
    void goyoAndOthers() { FocusFuzzTest.run(150, 720_001, rng -> deck(rng, MIXED, EXTRA_GOYO)); }
}
