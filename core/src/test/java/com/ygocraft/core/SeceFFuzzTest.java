package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent le lot F de SECE : aucune erreur moteur. */
class SeceFFuzzTest {
    static final String[] FOCUS = {"Qliphort Monolith", "Qliphort Cephalopod", "Qliphort Stealth", "Apoqliphort Skybase", "Re-qliate",
            "Qliphort Scout", "Qliphort Disk", "Qliphort Carrier", "Satellarknight Capella", "Satellarknight Rigel", "Satellarknight Altair",
            "Satellarknight Vega", "Constellar Twinkle", "Constellar Pollux", "Nephe Shaddoll Fusion", "Shaddoll Beast", "Shaddoll Hound",
            "Sonic Bird", "Jinzo - Jector", "Jinzo - Returner", "Jinzo", "Swordsman of Revealing Light", "Frontline Observer", "Santa Claws",
            "Extra Net", "Gogogo Talisman", "Gogogo Golem", "Gogogo Giant", "Effect Veiler", "Turu-Purun", "Ojama Yellow", "Cyber Dragon"};
    static final String[] FILLER = {"Beaver Warrior", "Mystical Space Typhoon", "Dark Hole", "Monster Reborn", "Mirror Force",
            "Foolish Burial", "Monster Reincarnation", "Compulsory Evacuation Device", "Skill Drain", "Junk Synchron"};
    static final String[] EXTRA = {"Stellarknight Constellar Diamond", "Stellarknight Delteros", "Sky Cavalry Centaurea", "Cat Shark",
            "El Shaddoll Wendigo", "El Shaddoll Winda", "Metaphys Horus", "Metaphys Horus", "Gem-Knight Pearl", "Divine Dragon Knight Felgrand"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 32) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlaySecretsOfEternityF() {
        FocusFuzzTest.run(300, 61000, SeceFFuzzTest::deck);
    }

    @Test
    void botsPlaySecretsOfEternityFInTagDuels() {
        FocusFuzzTest.run(50, 62000, SeceFFuzzTest::deck, true);
    }
}
