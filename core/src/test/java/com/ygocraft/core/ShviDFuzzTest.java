package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot D (SHVI), dont des Duels en Équipe. */
class ShviDFuzzTest {
    private static final String[] MAIN = {"Dragon Spirit of White", "Protector with Eyes of Blue", "Sage with Eyes of Blue",
            "Master with Eyes of Blue", "The White Stone of Ancients", "The White Stone of Ancients", "Priestess with Eyes of Blue",
            "Blue-Eyes White Dragon", "Blue-Eyes White Dragon", "Blue-Eyes White Dragon", "Magician's Robe", "Dark Magician",
            "Rise to Full Height", "Card of Demise", "Geargia Change", "Geargiano Mk-II", "Geargiano Mk-III", "Geargiano Mk-III",
            "Red Supremacy", "Fusion Tag", "Tenmataitei", "Wonder Xyz", "Polymerization", "Dark Hole", "Scapegoat", "Monster Reborn",
            "Formula Synchron", "Gemini Elf", "7 Colored Fish", "7 Colored Fish", "Mirror Force"};
    private static final String[] EXTRA = {"Blue-Eyes Spirit Dragon", "Blue-Eyes Twin Burst Dragon", "Crystal Wing Synchro Dragon",
            "Stardust Chronicle Spark Dragon", "Number 37: Hope Woven Dragon Spider Shark", "Number 17: Leviathan Dragon",
            "Azure-Eyes Silver Dragon", "Red Dragon Archfiend", "Hot Red Dragon Archfiend Abyss", "Blue-Eyes Ultimate Dragon"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(300, 730_401, ShviDFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(40, 730_901, ShviDFuzzTest::deck, true);
    }
}
