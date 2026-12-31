package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Bots sur le lot H (DOCS) : en solo puis en équipe. */
class DocsHFuzzTest {

    private static final String[] CARDS = {
            "Performapal Secondonkey", "Performapal Friendonkey", "Performapal Splashmammoth", "Performapal Splashmammoth",
            "Performapal Helpprincess", "Fluffal Wings", "Fluffal Bear", "Fluffal Owl", "Edge Imp Sabres", "Toy Vendor",
            "Odd-Eyes Pendulum Dragon", "Odd-Eyes Fusion", "Frightfur March", "Deskbot 006", "Deskbot 005", "Deskbot 001",
            "Performage Plushfire", "Performage Damage Juggler", "Igknight Cavalier", "Igknight Margrave",
            "Vector Pendulum, the Dracoverlord", "Dr. Frankenderp", "Grand Horn of Heaven", "Cyber Dragon",
            "Luster Pendulum, the Dracoslayer", "Junk Synchron", "Lumina, Lightsworn Summoner", "Lyla, Lightsworn Sorceress",
            "Gaia The Fierce Knight", "Curse of Dragon", "Polymerization", "Monster Reborn", "Dark Hole", "Smashing Ground",
            "Book of Moon", "Mystical Space Typhoon", "Trap Hole", "Ookazi"};

    private static final String[] EXTRA = {"Frightfur Sabre-Tooth", "Frightfur Tiger", "Odd-Eyes Vortex Dragon", "Elder Entity Norden",
            "Minerva, the Exalted Lightsworn", "Number 23: Lancelot, Dark Knight of the Underworld",
            "Majester Paladin, the Ascending Dracoslayer", "Gaia the Dragon Champion", "Junk Warrior", "Number 39: Utopia"};

    private static com.ygocraft.engine.DuelDeck deck(java.util.SplittableRandom rng) {
        java.util.List<Long> ids = new java.util.ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void botsPlayTheLot() { FocusFuzzTest.run(250, 1_240_001, DocsHFuzzTest::deck); }

    @Test
    void botsPlayTheLotInTeams() { FocusFuzzTest.run(100, 1_250_001, DocsHFuzzTest::deck, true); }
}
