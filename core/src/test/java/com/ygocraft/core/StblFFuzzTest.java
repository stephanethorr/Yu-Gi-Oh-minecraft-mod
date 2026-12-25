package com.ygocraft.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Duels de bots avec les cartes du lot F et ce qui les déclenche. */
class StblFFuzzTest {
    private static void fuzz(long seed, String... cards) {
        FocusFuzzTest.run(200, seed, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of("The Fabled Unicore", "The Fabled Kudabbi", "Trishula, Dragon of the Ice Barrier",
                    "Vylon Delta", "Lightning Warrior", "Junk Warrior").stream().map(n -> RealDuel.card(n).id()).toList());
        });
    }

    @Test
    void iceBarrierAndFabled() {
        fuzz(881_001, "Dance Princess of the Ice Barrier", "Medallion of the Ice Barrier", "Mirror of the Ice Barrier", "Defender of the Ice Barrier",
                "Warlock of the Ice Barrier", "Sacred Spirit of the Ice Barrier", "General Raiho of the Ice Barrier", "Strategist of the Ice Barrier",
                "Secret Guards of the Ice Barrier", "General Gantala of the Ice Barrier", "The Fabled Rubyruda", "The Fabled Chawa", "The Fabled Catsith",
                "The Fabled Cerburrel", "The Fabled Ganashia", "The Fabled Nozoochee", "The Fabled Peggulsus", "The Fabled Kokkator", "Fabled Dianaira",
                "Junk Synchron", "Monster Reborn", "Dark Hole", "Trap Hole", "D.D. Warrior");
    }

    @Test
    void theRest() {
        fuzz(882_001, "Vylon Matter", "Koa'ki Meiru Wall", "Iron Core of Koa'ki Meiru", "Delg the Dark Monarch", "Doppelwarrior", "Powersink Stone",
                "Mischief of the Yokai", "The Golden Apples", "Battle Waltz", "Hourglass of Courage", "Axe of Fools", "Justice Bringer", "Zero Force",
                "Overpowering Eye", "Different Dimension Ground", "Junk Synchron", "Monster Reborn", "Dark Hole", "Pyramid Turtle", "Axe of Despair",
                "United We Stand", "D.D. Warrior", "Book of Moon", "Bottomless Trap Hole", "Strategist of the Ice Barrier", "Mystical Space Typhoon");
    }
}
