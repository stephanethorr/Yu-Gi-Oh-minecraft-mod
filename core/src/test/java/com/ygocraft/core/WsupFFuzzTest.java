package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur les cartes du lot F (WSUP / CROS) et ce qui les nourrit. */
class WsupFFuzzTest {
    static final String[] EXTRA = {"Number 36: Chronomaly Chateau Huyuk", "Number 18: Heraldry Patriarch", "Number 55: Gogogo Goliath",
            "Gagaga Samurai", "Gear Gigant X", "Elemental HERO Flame Wingman", "Number 39: Utopia", "Number C39: Utopia Ray"};
    static final String[] MAIN = {"Chronomaly Nebra Disk", "Chronomaly Golden Jet", "Chronomaly Mud Golem", "Heraldic Beast Amphisbaena",
            "Heraldic Beast Eale", "Heraldic Beast Leo", "Augmented Heraldry", "Heraldry Record", "Gagaga Sister", "Gagagabolt",
            "Gagaga Girl", "Gagaga Mancer", "Dodododraw", "Dododo Bot", "Onomatopia", "Guard Go!", "Gogogo Golem", "Gogogo Giant",
            "Fusion Conscription", "Elemental HERO Avian", "Elemental HERO Burstinatrix", "Marshalling Field",
            "Rank-Up-Magic Argent Chaos Force", "Moon Mirror Shield", "Kabuki Dragon", "P.M. Captor", "Wattsychic Fighter",
            "Harmonic Oscillation", "Diceversity", "Dragoons of Draconia", "Lancephorhynchus", "Cyber Dragon", "Monster Reborn",
            "Raigeki", "Mystical Elf", "Summoned Skull"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<String> x = new ArrayList<>(List.of(EXTRA));
        Collections.shuffle(x, new java.util.Random(rng.nextLong()));
        for (String name : x.subList(0, 7)) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.wsupf", 400), 2_700_001, WsupFFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.wsupf", 400)), 2_710_001, WsupFFuzzTest::deck, true); }
}
