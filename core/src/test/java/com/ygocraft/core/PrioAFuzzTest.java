package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot A de Primal Origin / Dragons of Legend. */
class PrioAFuzzTest {
    private static final String A = "Artifact ";
    private static final String[] CARDS = {A + "Scythe", A + "Scythe", A + "Moralltach", A + "Moralltach", A + "Beagalltach", A + "Failnaught",
            A + "Aegis", A + "Achilleshield", A + "Labrys", A + "Labrys", A + "Caduceus", A + "Ignition", A + "Sanctum", "Artifacts Unleashed",
            "The Monarchs Erupt", "Doble Passe", "Jackpot 7", "Jackpot 7", "Gimmick Puppet Des Troy", "Gimmick Puppet Des Troy",
            "Gimmick Puppet Egg Head", "Tri-and-Guess", "Condemned Maiden", "Flash Fusion", "Wiretap", "Mystical Space Typhoon",
            "Heavy Storm", "Dark Hole", "Mirror Force", "Summoned Skull", "Elemental HERO Avian", "Elemental HERO Burstinatrix", "Pot of Greed"};
    private static final String[] EXTRA = {A + "Durendal", A + "Durendal", "Elemental HERO Flame Wingman", "Gem-Knight Pearl"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 940_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
