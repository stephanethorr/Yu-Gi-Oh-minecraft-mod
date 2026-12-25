package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Bots sur les cartes du lot E (GENF / PHSW). */
class GenfEFuzzTest {
    private static final String[] CARDS = {"The Great Emperor Penguin", "Aqua Jet", "Surface", "Fish and Kicks", "Poseidon Wave", "Oh F!sh!", "Sea Lancer", "Fish and Swaps", "Shark Stickers", "Evoltile Gephyro", "Evoltile Westlo", "Evoltile Odonto", "Evolsaur Vulcano", "Evolsaur Cerato", "Evolsaur Diplo", "Evo-Karma", "Evo-Miracle", "Fish Rain", "Evolutionary Bridge", "Evolsaur Pelta", "Court of Justice", "Milla the Temporal Magician", "Rodenut", "Skull Kraken", "Lumenize", "D-Boyz", "Damage Diet", "Murmur of the Forest", "Stinging Swordsman", "Resonance Device", "Sealing Ceremony of Suiton", "Needle Sunfish", "Dark Smog", "Ego Boost", "Mirror Mail", "Bright Future", "Darklight", "Gravelstorm"};
    private static final String[] MATES = {"Mad Lobster", "Great White", "Penguin Soldier", "Nightmare Penguin", "Evolsaur Diplo", "Evolsaur Cerato",
            "Evoltile Westlo", "Evoltile Odonto", "D-Boyz", "Dancing Elf", "Shining Abyss", "Krebons", "Ancient Brain", "Umiiruka",
            "Dark Hole", "Monster Reborn", "Raigeki Break", "Mystical Space Typhoon", "Pot of Greed", "Beaver Warrior"};
    private static final String[] EXTRA = {"Submersible Carrier Aero Shark", "Leviair the Sea Dragon", "Evolzar Laggia", "Evolzar Dolkka"};

    private static void run(long seed) {
        FocusFuzzTest.run(150, seed, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 24) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(MATES[rng.nextInt(MATES.length)]).id());
            java.util.Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
            java.util.List<Long> extra = new java.util.ArrayList<>();
            for (int i = 0; i < 9; i++) extra.add(RealDuel.card(EXTRA[i % EXTRA.length]).id());
            return new com.ygocraft.engine.DuelDeck(ids, extra);
        });
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { run(9_100_001); }

    @Test
    void moreRandomDuels() { run(9_200_001); }
}
