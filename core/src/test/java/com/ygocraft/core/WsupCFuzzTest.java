package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur WSUP lot C. */
class WsupCFuzzTest {
    static final String[] EXTRA = {"Humhumming the Key Djinn", "Melomelody the Brass Djinn", "Temtempo the Percussion Djinn",
            "Superheavy Samurai Warlord Susanowo", "Number 39: Utopia"};
    static final String[] CARDS = {"Performapal Elephammer", "Performapal Bowhopper", "Performapal Lizardraw", "Performapal Springoose",
            "Performapal Hip Hippo", "Performapal Friendonkey", "Performapal Trampolynx", "Superheavy Samurai Big Waraji",
            "Superheavy Samurai Gigagloves", "Superheavy Samurai Battleball", "Superheavy Samurai Soulbuster Gauntlet",
            "Superheavy Samurai Swordsman", "Superheavy Samurai Big Benkei", "Performapal Recasting", "Performapal Pinch Helper",
            "Performapal Thunderhino", "D/D/D Dragon King Pendragon", "Odd-Eyes Saber Dragon", "Odd-Eyes Dragon",
            "Putrid Pudding Body Buddies", "Multiple Destruction", "Lose 1 Turn", "Anti-Magic Arrows", "Doomdog Octhros",
            "Humpty Grumpty", "Belial - Marquis of Darkness", "Blue-Eyes White Dragon", "Summoned Skull", "Sangan", "Sangan", "Cyber Dragon",
            "Mirror Force", "Raigeki", "Dark Hole", "Heavy Storm", "Monster Reborn", "Call of the Haunted", "Skill Drain",
            "Book of Moon", "Mystical Space Typhoon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra.subList(0, 15));
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.wsupc", 400), 9_300_001, WsupCFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(40, 9_310_001, WsupCFuzzTest::deck, true); }
}
