package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** CORE : fuzz « joueur » (protocole, {@link Bp01WireFuzzTest}) avec les cartes de lots croisés et leurs partenaires. */
final class CoreWire {
    private static final String[] COMMON = {"Dark Hole", "Mystical Space Typhoon", "Monster Reborn", "Book of Moon", "Mirror Force",
            "Pot of Greed", "Mystic Tomato", "Polymerization", "Beaver Warrior", "Gemini Elf"};

    static void play(int duels, long seed, String lots) {
        List<CardData> main = new ArrayList<>(), extra = new ArrayList<>(), aidMain = new ArrayList<>(), aidExtra = new ArrayList<>();
        for (char l : lots.toCharArray()) {
            for (CardData c : Bp01WireFuzzTest.lot("core/lot-" + l)) (c.isExtraDeck() ? extra : main).add(c);
            try {
                for (String n : Files.readAllLines(Path.of("src/test/resources/core/aide-" + l + ".txt")))
                    if (!n.isBlank()) (RealDuel.card(n).isExtraDeck() ? aidExtra : aidMain).add(RealDuel.card(n));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        extra.addAll(aidExtra);
        Bp01WireFuzzTest.fuzz(duels, seed, rng -> {
            List<Long> m = new ArrayList<>(), x = new ArrayList<>();
            while (m.size() < 40) {
                int r = rng.nextInt(10);
                CardData c = r < 5 ? main.get(rng.nextInt(main.size())) : r < 8 ? aidMain.get(rng.nextInt(aidMain.size()))
                        : RealDuel.card(COMMON[rng.nextInt(COMMON.length)]);
                m.add(c.id());
            }
            int from = extra.isEmpty() ? 0 : rng.nextInt(extra.size());
            while (!extra.isEmpty() && x.size() < 15) x.add(extra.get((from + x.size()) % extra.size()).id());
            return new DuelDeck(m, x);
        });
    }
}
