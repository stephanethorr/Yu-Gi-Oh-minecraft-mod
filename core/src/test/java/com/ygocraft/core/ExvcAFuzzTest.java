package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bots sur les cartes d'Extreme Victory, lot A (« T.G. » et voisines). */
class ExvcAFuzzTest {
    private static final String[] TG = {"T.G. Cyber Magician", "T.G. Striker", "T.G. Jet Falcon", "T.G. Catapult Dragon", "T.G. Warwolf",
            "T.G. Rush Rhino", "TGX1-HL", "TGX300", "TGX3-DX2", "TG-SX1", "TG1-EM1"};
    private static final String[] OTHERS = {"Dodger Dragon", "Lancer Lindwurm", "Jar Turtle", "Jar of Greed", "Cards from the Sky",
            "Shining Angel", "Marshmallon", "Tyrant's Tantrum", "Power Tool Dragon", "Axe of Despair", "Solemn Judgment", "Monster Reborn",
            "T.G. Striker", "T.G. Jet Falcon", "T.G. Cyber Magician", "Junk Synchron", "Sangan", "Book of Moon"};
    private static final String[] COMMON = {"Pot of Greed", "Mystical Space Typhoon", "Dark Hole", "Summoned Skull", "Kuriboh"};
    private static final String[] EXTRA = {"T.G. Hyper Librarian", "T.G. Recipro Dragonfly", "T.G. Wonder Magician", "T.G. Power Gladiator",
            "T.G. Blade Blaster", "T.G. Halberd Cannon", "Life Stream Dragon", "Power Tool Dragon", "Formula Synchron"};

    private static DuelDeck deck(java.util.SplittableRandom rng, String[] focus) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(focus[rng.nextInt(focus.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(COMMON[rng.nextInt(COMMON.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) if (!RealDuel.card(n).monster().frame().name().equals("EFFECT")) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayTg() { FocusFuzzTest.run(400, 991_101, rng -> deck(rng, TG)); }

    @Test
    void botsPlayTheOtherCards() { FocusFuzzTest.run(300, 991_401, rng -> deck(rng, OTHERS)); }
}
