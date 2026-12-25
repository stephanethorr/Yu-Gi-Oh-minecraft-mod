package com.ygocraft.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Duels de bots avec les cartes d'EXVC lot F et ce qui les déclenche. */
class ExvcFFuzzTest {
    private static void fuzz(long seed, String... cards) {
        FocusFuzzTest.run(250, seed, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of("Magical Android", "Psychic Nightmare", "Thought Ruler Archfiend",
                    "Psychic Lifetrancer", "Dark Highlander", "Overmind Archfiend").stream().map(n -> RealDuel.card(n).id()).toList());
        });
    }

    @Test
    void psychics() {
        fuzz(1_102_001, "Silent Psychic Wizard", "Serene Psychic Witch", "Hushed Psychic Cleric", "ESP Amplifier", "Psychic Feel Zone",
                "Psychic Reactor", "Mental Seeker", "Brain Hazard", "Psi-Beast", "Krebons", "Psychic Commander", "Psychic Snail",
                "Safe Zone", "Self-Mummification", "Monster Reborn", "Raigeki Break", "Mystical Space Typhoon", "Trap Hole", "D.D. Warrior");
    }

    @Test
    void theRest() {
        fuzz(1_103_001, "Contact with the Aquamirror", "Aqua Madoor", "Fortress Whale", "Psychic Shockwave", "Jinzo", "Naturia Eggplant",
                "Naturia Antjaw", "Buster Blaster", "Safe Zone", "Dark Highlander", "W Nebula Meteorite", "Worm Cartaros", "Worm Queen",
                "Out of the Blue", "Soundproofed", "Divine Punishment", "The Sanctuary in the Sky", "Z-ONE", "Reborn Tengu",
                "Self-Mummification", "Monster Reborn", "Dark Hole", "Raigeki Break", "Heavy Storm", "Axe of Despair", "Mystical Space Typhoon",
                "Krebons", "Psychic Snail");
    }
}
