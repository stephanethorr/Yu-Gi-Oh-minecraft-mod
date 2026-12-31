package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Bots sur le lot H (core) : en solo puis en équipe. */
class CoreHFuzzTest {

    private static final String[] CARDS = {
            "Superheavy Samurai Blowtorch", "Superheavy Samurai Swordsman", "Superheavy Samurai Trumpeter", "Superheavy Samurai Soulpiercer",
            "Opera the Melodious Diva", "Tamtam the Melodious Diva", "Aria the Melodious Diva", "Sonata the Melodious Diva",
            "Fluffal Mouse", "Fluffal Mouse", "Fluffal Bear", "Fluffal Owl", "Edge Imp Sabres",
            "D/D Pandora", "Crystal Rose", "Crystal Rose", "Deskbot 005", "Deskbot 001", "Deskbot 003",
            "Gem-Knight Garnet", "Gem-Knight Tourmaline", "Brilliant Fusion", "Brilliant Spark", "Absorb Fusion", "Back-Up Rider",
            "Polymerization", "Monster Reborn", "Dark Hole", "Mystical Space Typhoon", "Trap Hole", "Ookazi"};

    private static final String[] EXTRA = {"Frightfur Tiger", "Frightfur Wolf", "D/D/D Oracle King d'Arc", "D/D/D Marksman King Tell",
            "Gem-Knight Lady Brilliant Diamond", "Gem-Knight Master Diamond", "Gem-Knight Ruby", "Superheavy Samurai Ogre Shutendoji",
            "Hi-Speedroid Kendama", "Schuberta the Melodious Maestra"};

    private static com.ygocraft.engine.DuelDeck deck(java.util.SplittableRandom rng) {
        java.util.List<Long> ids = new java.util.ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void botsPlayTheLot() { FocusFuzzTest.run(250, 940_001, CoreHFuzzTest::deck); }

    @Test
    void botsPlayTheLotInTeams() { FocusFuzzTest.run(100, 950_001, CoreHFuzzTest::deck, true); }
}
