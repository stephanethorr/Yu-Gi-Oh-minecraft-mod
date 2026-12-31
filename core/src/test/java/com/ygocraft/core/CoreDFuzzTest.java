package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Duels de bots avec les cartes du lot D. */
class CoreDFuzzTest {

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Return of the Red-Eyes", "Lord of the Red", "Red-Eyes Transmigration", "Paladin of Dark Dragon",
                "Dark Dragon Ritual", "Red-Eyes Spirit", "Red-Eyes Burn", "Red-Eyes Black Flare Dragon", "The Black Stone of Legend",
                "Black Metal Dragon", "Red-Eyes Archfiend of Lightning", "Red-Eyes Fusion", "Cards of the Red Stone", "Secret Blast",
                "Extra Buck", "Side Effects?", "Red-Eyes Black Dragon", "Summoned Skull", "Red-Eyes Wyvern", "Black Dragon's Chick",
                "Dark Hole", "Mystical Space Typhoon", "Pot of Greed", "Compulsory Evacuation Device"};
        List<Long> extra = List.of(RealDuel.card("Archfiend Black Skull Dragon").id(), RealDuel.card("Black Skull Dragon").id(),
                RealDuel.card("Red-Eyes Flare Metal Dragon").id(), RealDuel.card("Red-Eyes Black Dragon Sword").id());
        FocusFuzzTest.run(300, 4_040_404, rng -> {
            List<Long> main = new ArrayList<>();
            while (main.size() < 40) main.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new DuelDeck(main, extra);
        });
    }
}
