package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/** Duels de bots au hasard avec les cartes du lot DOCS G et ce qui les déclenche. */
class DocsGFuzzTest {
    private static final String[] SYNCHRO = {"Jet Synchron", "Jet Synchron", "Junk Synchron", "Rush Warrior", "Synchron Carrier", "Scrap Fist",
            "Starlight Junktion", "Scrap-Iron Statue", "Synchro Cracker", "Gemini Elf", "Kuriboh", "Giant Soldier of Stone", "Speed Warrior",
            "Dark Hole", "Monster Reborn", "Raigeki Break", "Mystical Space Typhoon", "Compulsory Evacuation Device", "Trap Hole",
            "Mirror Force", "Blazing Mirror Force", "Quickdraw Synchron", "Turbo Synchron", "Solidarity"};
    private static final String[] SAMURAI = {"Superheavy Samurai Thief", "Superheavy Samurai Transporter", "Superheavy Samurai Drum",
            "Superheavy Samurai Soulhorns", "Superheavy Samurai Soulclaw", "Superheavy Samurai Big Benkei", "Superheavy Samurai Kabuto",
            "Superheavy Samurai Battleball", "Superheavy Samurai Trumpeter", "Qliphort Scout", "Qliphort Carrier", "Blazing Mirror Force",
            "Urgent Ritual Art", "Black Illusion Ritual", "Relinquished", "Hamburger Recipe", "Hungry Burger", "Gemini Elf", "Kuriboh",
            "Dark Hole", "Trap Hole", "Mystical Space Typhoon"};
    private static final List<String> EXTRA = List.of("Junk Warrior", "Jet Warrior", "Accel Synchron", "Formula Synchron", "Stardust Dragon",
            "Stardust Warrior", "Goyo Predator", "Ally of Justice Catastor");

    private static DuelDeck deck(SplittableRandom rng, String[] cards, List<String> extra) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
        return new DuelDeck(ids, extra.stream().flatMap(n -> Arrays.stream(new String[]{n, n})).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void synchrons() { FocusFuzzTest.run(300, 1_610_001, rng -> deck(rng, SYNCHRO, EXTRA)); }

    @Test
    void samurai() { FocusFuzzTest.run(300, 1_620_001, rng -> deck(rng, SAMURAI, EXTRA)); }
}
