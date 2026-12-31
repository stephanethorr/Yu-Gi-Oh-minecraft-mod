package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Bots sur le lot H (BOSH et produits liés) : en solo puis en équipe. */
class BoshHFuzzTest {

    private static final String[] CARDS = {
            "Wisdom-Eye Magician", "Performapal Skullcrobat Joker", "Performapal Monkeyboard", "Performapal Guitartle",
            "Performapal Bit Bite Turtle", "Performapal Rain Goat", "Performapal Trump Girl", "Solo the Melodious Songstress",
            "Score the Melodious Diva", "Performance Hurricane", "Red-Eyes Retro Dragon", "Red-Eyes Retro Dragon", "Red-Eyes Wyvern",
            "Dystopia the Despondent", "Kuriboh", "Kuriboh", "Kuriboh", "Kuriboh", "Engraver of the Mark", "Blackwing - Harmattan the Dust",
            "Blackwing - Gale the Whirlwind", "Mistaken Accusation", "Steel Cavalry of Dinon", "Timegazer Magician",
            "Stargazer Magician", "Speedroid Red-Eyed Dice", "Odd-Eyes Pendulum Dragon", "Polymerization", "Dark Hole",
            "Monster Reborn", "Mind Crush", "Mystical Space Typhoon", "Ookazi", "Sakuretsu Armor"};

    private static final String[] EXTRA = {"Number S39: Utopia the Lightning", "Number 39: Utopia", "Aegaion the Sea Castrum",
            "Hi-Speedroid Hagoita", "Rune-Eyes Pendulum Dragon", "Gaia the Dragon Champion", "Junk Warrior"};

    private static com.ygocraft.engine.DuelDeck deck(java.util.SplittableRandom rng) {
        java.util.List<Long> ids = new java.util.ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void botsPlayTheLot() { FocusFuzzTest.run(300, 1_260_001, BoshHFuzzTest::deck); }

    @Test
    void botsPlayTheLotInTeams() { FocusFuzzTest.run(120, 1_270_001, BoshHFuzzTest::deck, true); }
}
