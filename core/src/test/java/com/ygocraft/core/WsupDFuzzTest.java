package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot D (WSUP / CROS), dont des Duels en Équipe. */
class WsupDFuzzTest {
    private static final String[][] GROUPS = {
            {WsupDTest.SHARP, WsupDTest.MIMIC, WsupDTest.VANISH, WsupDTest.SHARP, WsupDTest.MIMIC, WsupDTest.FORCE, WsupDTest.VANISH,
                    "Cyber Dragon", "Summoned Skull"},
            {WsupDTest.KODAM, WsupDTest.OYAM, WsupDTest.KAMA, "Yosenju Kama 2", "Mayosenju Daibak", WsupDTest.GROUNDS, WsupDTest.WHIRL,
                    WsupDTest.WINDS, "Yosenju Shinchu L", "Compulsory Evacuation Device", "Penguin Soldier"},
            {WsupDTest.DRAGHIG, WsupDTest.BARBAR, WsupDTest.GRAFF, WsupDTest.CIR, WsupDTest.SCARM, WsupDTest.TERMINUS, WsupDTest.DRAGHIG},
            {WsupDTest.DUNKER, WsupDTest.REBOUNDER, WsupDTest.SLUGGER, WsupDTest.DEAL, WsupDTest.BOX, WsupDTest.STADIUM, WsupDTest.SLUGGER},
            {WsupDTest.DAI, WsupDTest.FLOWER, WsupDTest.MELODY, "Blue-Eyes White Dragon", "Book of Moon", "Call of the Haunted"}};
    private static final String[] COMMON = {"Dark Hole", "Monster Reborn", "Mirror Force", "Mystical Space Typhoon", "Beaver Warrior"};
    private static final String[] EXTRA = {WsupDTest.RISE, WsupDTest.BLAZE, WsupDTest.REVO, WsupDTest.PILGRIM};

    private static DuelDeck deck(SplittableRandom rng) {
        List<String> pool = new ArrayList<>(List.of(GROUPS[rng.nextInt(GROUPS.length)]));
        pool.addAll(List.of(GROUPS[rng.nextInt(GROUPS.length)]));
        pool.addAll(List.of(COMMON));
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(pool.get(rng.nextInt(pool.size()))).id());
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuels() { FocusFuzzTest.run(500, 911_401, WsupDFuzzTest::deck); }

    @Test
    void teamDuels() { FocusFuzzTest.run(60, 911_951, WsupDFuzzTest::deck, true); }
}
