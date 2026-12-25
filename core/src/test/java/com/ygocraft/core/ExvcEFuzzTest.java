package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Fuzz de bots sur les cartes du lot E d'Extreme Victory. */
class ExvcEFuzzTest {
    private static final String[] CARDS = {"Necro Fleur", "Sorciere de Fleur", "Vylon Cube", "Vylon Vanguard", "Vylon Charger", "Vylon Soldier",
            "Vylon Material", "Master Hyperion", "The Agent of Mystery - Earth", "The Agent of Miracles - Jupiter", "Necro Defender",
            "Esper Girl", "Tour Guide From the Underworld", "Mystic Piper", "Tradetoad", "Vampire Dragon", "Sealing Ceremony of Mokuton",
            "Lancer Dragonute", "Full House", "Eradicating Aerosol", "Elemental HERO Neos"};
    private static final String[] EXTRA = {"Elemental HERO Neos Knight", "Vylon Sigma", "Vylon Epsilon", "Overmind Archfiend"};
    private static final String[] FILLERS = {"The Sanctuary in the Sky", "Treeborn Frog", "Sangan", "Petit Moth", "Mind Protector",
            "Mental Seeker", "Warrior Dai Grepher", "Polymerization", "Dark Hole", "Axe of Despair", "Trap Hole", "Monster Reborn"};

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
        FocusFuzzTest.run(400, 515_001, decks);
        FocusFuzzTest.run(100, 525_001, decks, true);
    }
}
