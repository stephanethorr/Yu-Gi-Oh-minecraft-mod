package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent les 20 cartes du lot A CROS / WSUP : aucune erreur moteur. */
class CrosAFuzzTest {
    static final String[] FOCUS = {"Satellarknight Zefrathuban", "Stellarknight Zefraxciton", "Shaddoll Zefranaga", "Shaddoll Zefracore",
            "Zefraxi, Treasure of the Yang Zing", "Zefraniu, Secret of the Yang Zing", "Zefrasaber, Swordmaster of the Nekroz",
            "Zefraxa, Flame Beast of the Nekroz", "Ritual Beast Tamer Zeframpilica", "Ritual Beast Tamer Zefrawendi", "Zefra Path",
            "Oracle of Zefra", "Chosen of Zefra", "Zefra Divine Strike", "Ghostrick Break", "Hi-Five the Sky", "Spiritual Whisper",
            "Abyss Stungray", "Jar of Avarice", "Pendulum Impenetrable"};
    static final String[] FILLER = {"Satellarknight Zefrathuban", "Stellarknight Zefraxciton", "Ghostrick Specter", "Ghostrick Jiangshi",
            "Ghostrick Skeleton", "Nekroz of Brionac", "Nekroz of Unicore", "Flash Knight", "Junk Synchron", "Beaver Warrior",
            "Mystical Space Typhoon", "Dark Hole", "Monster Reborn", "Polymerization", "Foolish Burial", "Skill Drain", "Scapegoat",
            "Compulsory Evacuation Device", "Change of Heart", "Solemn Judgment"};
    static final String[] EXTRA = {"Number 39: Utopia", "Gaia Knight, the Force of Earth", "Stardust Dragon", "Black Skull Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 26) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayZefra() {
        FocusFuzzTest.run(450, 17000, CrosAFuzzTest::deck);
    }

    @Test
    void botsPlayZefraInTagDuels() {
        FocusFuzzTest.run(90, 18000, CrosAFuzzTest::deck, true);
    }
}
