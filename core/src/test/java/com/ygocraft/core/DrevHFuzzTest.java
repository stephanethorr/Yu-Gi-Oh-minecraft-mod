package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Fuzz de bots sur les cartes du lot H de Duelist Revolution. */
class DrevHFuzzTest {
    private static final String[] CARDS = {"Effect Veiler", "Damage Eater", "Stronghold Guardian", "Egotistical Ape", "Monoceros", "Unibird",
            "Mine Mole", "Delta Flyer", "Hypnocorn", "Elephun", "Ambitious Gofer", "Dark Desertapir", "Rapid Warrior", "Monster Eye",
            "Double Cyclone", "Beast Rage", "Pestilence", "Wiseman's Chalice", "Pot of Duality", "Mooyan Curry", "Battle Instinct",
            "Parallel Selection", "Barrier Wave", "Beast Rising", "Paradox Fusion", "Chivalry", "Mystical Refpanel"};
    private static final String[] EXTRA = {"Thunder Unicorn", "Lightning Tricorn", "Armory Arm", "Flame Swordsman", "Junk Warrior"};
    private static final String[] FILLERS = {"Beaver Warrior", "Elephun", "Mine Mole", "Ookazi", "Dark Hole", "Polymerization"};

    @Test
    void botsNeverBreakTheDuel() {
        java.util.function.Function<java.util.SplittableRandom, DuelDeck> decks = rng -> {
            List<Long> main = new ArrayList<>();
            for (String n : CARDS) main.add(RealDuel.card(n).id());
            while (main.size() < 40) main.add(RealDuel.card(FILLERS[rng.nextInt(FILLERS.length)]).id());
            List<Long> extra = new ArrayList<>();
            for (String n : EXTRA) extra.add(RealDuel.card(n).id());
            return new DuelDeck(main, extra);
        };
        FocusFuzzTest.run(80, 810_001, decks);
        FocusFuzzTest.run(20, 820_001, decks, true);       // Duel en Équipe
    }
}
