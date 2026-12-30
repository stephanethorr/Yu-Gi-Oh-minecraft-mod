package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots qui mélangent les cartes de deux lots WSUP→DPBC (interactions entre lots), en Duel simple et en Équipe. */
class WsupCrossFuzzTest {

    private static final List<String> STAPLES = List.of("Mystical Elf", "Summoned Skull", "Man-Eater Bug", "Penguin Soldier",
            "Dark Hole", "Compulsory Evacuation Device", "Mystical Space Typhoon", "Book of Moon", "Monster Reborn", "Change of Heart",
            "Call of the Haunted", "Scapegoat", "Trap Hole", "Magic Jammer", "Effect Veiler", "Polymerization");

    private static DuelDeck deck(SplittableRandom rng) {
        int a = rng.nextInt(8), b = (a + 1 + rng.nextInt(7)) % 8;
        List<CardData> pool = new ArrayList<>(Bp01WireFuzzTest.lot("wsup/lot-" + (char) ('A' + a)));
        pool.addAll(Bp01WireFuzzTest.lot("wsup/lot-" + (char) ('A' + b)));
        List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
        List<CardData> ex = new ArrayList<>(pool.stream().filter(CardData::isExtraDeck).toList());
        pool.removeIf(CardData::isExtraDeck);
        for (int i = 0; i < 8; i++) main.add(RealDuel.card(STAPLES.get(rng.nextInt(STAPLES.size()))).id());
        while (main.size() < 40) main.add(pool.get(rng.nextInt(pool.size())).id());
        while (extra.size() < 15 && !ex.isEmpty()) extra.add(ex.get(extra.size() % ex.size()).id());
        return new DuelDeck(main, extra);
    }

    @Test
    void botsMixTheLots() {
        FocusFuzzTest.run(Integer.getInteger("ygocraft.cross.duels", 100), 330_000L, WsupCrossFuzzTest::deck);
    }

    @Test
    void botsMixTheLotsInTagDuels() {
        FocusFuzzTest.run(Integer.getInteger("ygocraft.cross.duels", 100) / 3, 440_000L, WsupCrossFuzzTest::deck, true);
    }
}
