package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Fuzz de bots sur le lot E de SHVI. */
class ShviEFuzzTest {
    private static final String[] CARDS = {"Deskbot 009", "Deskbot Base", "Deskbot 001", "Deskbot 002", "Deskbot 003", "Deskbot 004",
            "Deskbot 005", "Deskbot 006", "Deskbot 007", "Deskbot 008", "Kozmo Scaredy Lion", "Kozmoll Dark Lady", "Kozmo Landwalker",
            "Kozmo Dark Planet", "Kozmourning", "Kozmo Sliprider", "Kozmo Forerunner", "Kozmo Farmgirl", "Kozmotown",
            "Thunder King, the Lightningstrike Kaiju", "Super Anti-Kaiju War Machine Mecha-Dogoran", "The Kaiju Files",
            "Dogoran, the Mad Flame Kaiju", "Gameciel, the Sea Turtle Kaiju", "Interrupted Kaiju Slumber", "Arkbrave Dragon",
            "Blackwing - Decay the Ill Wind", "Blackwing - Bora the Spear", "Symbol of Friendship", "Red-Eyes Toon Dragon", "Toon World",
            "Toon Mermaid", "Shining Hope Road", "Rebellion", "Angmarl the Fiendish Monarch", "Tuner's High", "Mist Valley Windmaster",
            "Mist Valley Shaman", "Scapeghost", "Dark Hole", "Monster Reborn", "Mirror Force", "Beaver Warrior"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String n : List.of("Number 39: Utopia", "Number S39: Utopia Prime", "Number 99: Utopic Dragon")) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayTheLot() { FocusFuzzTest.run(250, 2_712_001, ShviEFuzzTest::deck); }
}
