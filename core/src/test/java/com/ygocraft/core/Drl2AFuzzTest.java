package com.ygocraft.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Parties de bots sur le lot A de DRL2 / CORE / CRODE. */
class Drl2AFuzzTest {
    private static final String[] MAIN = {"Legend of Heart", "The Eye of Timaeus", "Legendary Knight Timaeus", "Legendary Knight Critias",
            "Legendary Knight Hermos", "The Fang of Critias", "The Claw of Hermos", "Crush Card Virus", "Tyrant Wing", "Mirror Force",
            "Storming Mirror Force", "Wavering Eyes", "Chicken Game", "Pianissimo", "Tatsunoko", "Mandragon", "Flash Knight",
            "Dragoons of Draconia", "Celtic Guardian", "Exiled Force", "Breaker the Magical Warrior", "Dark Magician", "Luster Dragon",
            "Flamvell Guard", "Larvae Moth", "Junk Synchron", "Kuriboh", "Monster Reborn", "Dark Hole", "Mystical Space Typhoon",
            "Compulsory Evacuation Device", "Ookazi", "Jar of Greed", "Call of the Haunted", "Raigeki Break"};
    private static final String[] EXTRA = {"Timaeus the Knight of Destiny", "Doom Virus Dragon", "Tyrant Burst Dragon",
            "Mirror Force Dragon", "Time Magic Hammer", "Rocket Hermos Cannon", "Goddess Bow", "Tatsunoko", "Black Rose Dragon",
            "Stardust Dragon"};

    @Test
    void botsPlayTheLotWithoutBreaking() {
        FocusFuzzTest.run(400, 2_110_001, rng -> {
            List<Long> ids = new ArrayList<>(), ex = new ArrayList<>();
            while (ids.size() < 40) {
                var c = RealDuel.card(MAIN[rng.nextInt(MAIN.length)]);
                if (!c.isExtraDeck()) ids.add(c.id());
            }
            for (String n : EXTRA) ex.add(RealDuel.card(n).id());
            return new com.ygocraft.engine.DuelDeck(ids, ex);
        });
    }
}
