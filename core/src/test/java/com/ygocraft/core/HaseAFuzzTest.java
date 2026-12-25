package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Parties de bots sur les cartes du lot A (GENF / PHSW). */
class HaseAFuzzTest {
    private static final String[] WINDUP = {"Wind-Up Soldier", "Wind-Up Magician", "Wind-Up Juggler", "Wind-Up Dog", "Wind-Up Snail",
            "Wind-Up Warrior", "Wind-Up Knight", "Wind-Up Hunter", "Wind-Up Bat", "Wind-Up Kitten", "Wind-Up Rabbit", "Geargiano",
            "Legendary Wind-Up Key", "Wind-Up Factory", "Overwind", "Zenmailfunction", "Zenmairch", "Oni-Gami Combo", "Monster Reborn",
            "Mirror Force", "Call of the Haunted", "Goblindbergh", "Kuriboh"};
    private static final String[] OTHERS = {"Crashbug X", "Crashbug Y", "Crashbug Z", "Super Crashbug", "Crashbug Road", "Peeking Goblin",
            "Goblindbergh", "Absolute Crusader", "Achacha Archer", "Drill Barnacle", "Wattcobra", "Wattkiwi", "Wattcancel",
            "Goblin Pothole Squad", "Trap Hole", "Lightserpent", "Tribe-Shocking Virus", "Acorno", "Pinecono", "Creepy Coney",
            "Deep Dark Trap Hole", "Poisonous Winds", "Attraffic Control", "Attention!", "Junk Synchron", "Cyber Dragon",
            "Monster Reborn", "Graceful Charity", "Heavy Storm", "Beaver Warrior"};

    private static void run(String[] cards, long seed, int duels) {
        FocusFuzzTest.run(duels, seed, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new DuelDeck(ids, Arrays.stream(new String[]{"Wind-Up Zenmaister", "Wind-Up Zenmaines", "Armory Arm"})
                    .map(n -> RealDuel.card(n).id()).toList());
        });
    }

    @Test
    void windUpDuelsNeverBreakTheEngine() { run(WINDUP, 880_001, 200); }

    @Test
    void otherCardsNeverBreakTheEngine() { run(OTHERS, 880_501, 200); }
}
