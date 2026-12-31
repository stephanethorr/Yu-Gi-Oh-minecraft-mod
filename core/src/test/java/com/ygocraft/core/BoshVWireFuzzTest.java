package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** BOSH : fuzz joueur (protocole réseau), huit lots croisés — tout ce qui est proposé doit être accepté, rien de caché visible. */
class BoshVWireFuzzTest {
    /** Cimetière (Foolish Burial), contrôle volé, faces cachées, Échelles et Invocations pour que les effets se rencontrent. */
    private static final String[] COMMON = {"Dark Hole", "Mystical Space Typhoon", "Raigeki Break", "Monster Reborn", "Book of Moon",
            "Mirror Force", "Pot of Greed", "Foolish Burial", "Snatch Steal", "Polymerization", "Solemn Judgment", "Stargazer Magician",
            "Timegazer Magician", "Plaguespreader Zombie", "Mystic Tomato", "Compulsory Evacuation Device"};

    private static void play(int duels, long seed, String... lots) {
        List<CardData> main = new ArrayList<>(), extra = new ArrayList<>();
        for (String lot : lots)
            for (CardData c : Bp01WireFuzzTest.lot("bosh/lot-" + lot)) (c.isExtraDeck() ? extra : main).add(c);
        Bp01WireFuzzTest.fuzz(duels, seed, rng -> {
            List<Long> m = new ArrayList<>(), x = new ArrayList<>();
            while (m.size() < 40) {
                CardData c = rng.nextInt(4) < 3 ? main.get(rng.nextInt(main.size())) : RealDuel.card(COMMON[rng.nextInt(COMMON.length)]);
                if (!c.isExtraDeck()) m.add(c.id());
            }
            int from = rng.nextInt(Math.max(1, extra.size()));
            while (!extra.isEmpty() && x.size() < 15) x.add(extra.get((from + x.size()) % extra.size()).id());
            return new DuelDeck(m, x);
        });
    }

    @Test void lotsAC() { play(3, 4_100_000, "A", "C"); }
    @Test void lotsAH() { play(3, 4_200_000, "A", "H"); }
    @Test void lotsBG() { play(3, 4_300_000, "B", "G"); }
    @Test void lotsDE() { play(3, 4_400_000, "D", "E"); }
    @Test void lotsDF() { play(3, 4_500_000, "D", "F"); }
    @Test void lotsCH() { play(3, 4_600_000, "C", "H"); }
    @Test void lotsEG() { play(3, 4_700_000, "E", "G"); }
    @Test void lotsBF() { play(3, 4_800_000, "B", "F"); }
}
