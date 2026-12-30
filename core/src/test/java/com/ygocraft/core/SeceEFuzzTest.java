package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot E (SECE). */
class SeceEFuzzTest {
    static final String[] MAIN = {"Void Seer", "Void Expansion", "Eye of the Void", "Void Launch", "Infernoid Antra", "Infernoid Seitsemas",
            "Infernoid Onuncu", "Farfa, Malebranche of the Burning Abyss", "Libic, Malebranche of the Burning Abyss",
            "Cagna, Malebranche of the Burning Abyss", "Malacoda, Netherlord of the Burning Abyss", "Good & Evil in the Burning Abyss",
            "U.A. Playmaker", "U.A. Blockbacker", "U.A. Goalkeeper", "U.A. Midfielder", "U.A. Turnover Tactics", "Unpossessed",
            "Familiar-Possessed - Aussa", "Aussa the Earth Charmer", "Wynn the Wind Charmer", "A Wild Monster Appears!", "Uni-Zombie",
            "Skull Servant", "Gottoms' Second Call", "X-Saber Airbellum", "X-Saber Galahad", "Koa'ki Meiru Overload",
            "Iron Core of Koa'ki Meiru", "Deskbot 003", "Deskbot 001", "Pot of Riches", "Performapal Partnaga", "Marmiting Captain",
            "Lightning Rod Lord", "Dark Hole", "Raigeki Break", "Monster Reborn", "Book of Moon", "Mirror Force", "Beaver Warrior"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String n : List.of("X-Saber Urbellum", "XX-Saber Gottoms", "X-Saber Wayne")) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.sece", 500), 1_700_001, SeceEFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.sece", 500)), 1_710_001, SeceEFuzzTest::deck, true); }
}
