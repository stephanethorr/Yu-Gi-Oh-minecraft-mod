package com.ygocraft.core;

import org.junit.jupiter.api.Test;

import java.util.List;

/** Fuzz des bots sur les cartes du lot 10 E (classe à part : la CI lance les classes en parallèle). */
class Lot10EFuzzTest {
    @Test
    void botsFuzzTheLotInTeamDuels() {
        fuzz(10, 20_500, true);
    }

    @Test
    void botsFuzzTheLot() {
        fuzz(100, 10_500, false);
    }

    private static void fuzz(int duels, long seed, boolean tag) {
        List<String> main = List.of("Eccentric Boy", "Drill Synchron", "Dark Bug", "Oracle of the Sun", "Fire Ant Ascator", "Weeping Idol",
                "Apocatequil", "Supay", "Changer Synchron", "Trust Guardian", "Flare Resonator", "Synchro Magnet", "Junk Synchron",
                "Cards of Consonance", "Variety Comes Out", "Temple of the Sun", "Synchro Control", "Offering to the Immortals",
                "Call of the Reaper", "Tuner's Scheme", "Tuner's Barrier", "Intercept Wave", "Monster Reborn", "Dark Hole", "Debris Dragon");
        List<String> extraDeck = List.of("Junk Archer", "Majestic Red Dragon", "Drill Warrior", "Sun Dragon Inti", "Moon Dragon Quilla",
                "Underground Arachnid", "Zeman the Ape King", "Hundred Eyes Dragon", "Chaos King Archfiend", "Splendid Rose", "Chaos Goddess",
                "Red Dragon Archfiend", "Goyo Guardian", "Gaia Knight, the Force of Earth", "Stardust Dragon");
        FocusFuzzTest.run(duels, seed, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>(), ex = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(rng.nextInt(5) == 0 ? "Beaver Warrior" : main.get(rng.nextInt(main.size()))).id());
            extraDeck.forEach(n -> ex.add(RealDuel.card(n).id()));
            return new com.ygocraft.engine.DuelDeck(ids, ex);
        }, tag);
    }
}
