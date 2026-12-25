package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Fuzz des cartes du lot D (ORCS / GAOV et spéciaux) avec leurs partenaires. */
class OrcsDFuzzTest extends FocusFuzzTest {
    private static final String[] CARDS = {"Evoltile Pleuro", "Evoltile Casinerio", "Evolsaur Elias", "Evolsaur Terias", "Primordial Soup",
            "Evo-Force", "Evo-Branch", "Evoltile Najasho", "Evo-Instant", "Evoltile Lagosucho", "Evolsaur Darwino", "Evo-Diversity",
            "Evo-Price", "Evoltile Elginero", "Dark Blade the Captain of the Evil World", "Darkstorm Dragon",
            "Rosaria, the Stately Fallen Angel", "Sephylon, the Ultimate Timelord", "Darkflare Dragon", "Mini-Guts", "Machina Cannon",
            "Buten", "Xyz Wrath", "Tour Bus From the Underworld", "Kurivolt", "Bright Star Dragon", "Draconnection", "Ancient Dragon",
            "Kagemucha Knight", "Dragon's Rebirth", "Over Capacity", "Xyz Burst",
            // partenaires
            "Evoltile Gephyro", "Evoltile Westlo", "Evolsaur Cerato", "Evolsaur Cerato", "Evolsaur Diplo", "Mystical Elf", "Shining Angel",
            "Red-Eyes Black Dragon", "Cyber Dragon", "Sangan", "Kuriboh", "Tytannial, Princess of Camellias", "Skill Drain", "Dark Hole"};

    @Test
    void randomPlayersWithOrcsLotDCardsNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> extra = List.of(RealDuel.card("Evolzar Solda").id(), RealDuel.card("Evolzar Solda").id(), RealDuel.card("Scarred Warrior").id(),
                RealDuel.card("Blaze Fenix, the Burning Bombardment Bird").id());
        run(Integer.getInteger("ygocraft.fuzz.orcsd", 500), 1_212_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new DuelDeck(ids, extra);
        });
    }
}
