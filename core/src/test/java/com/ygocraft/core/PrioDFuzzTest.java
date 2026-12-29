package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot D de PRIO / DRLG (Galaxy, Numbers 42/62/C107, champs, équipements, Duel en Équipe). */
class PrioDFuzzTest {
    static final String[] XYZ = {"Number 62: Galaxy-Eyes Prime Photon Dragon", "Number C107: Neo Galaxy-Eyes Tachyon Dragon",
            "Number 42: Galaxy Tomahawk", "Number 39: Utopia", "Number 73: Abyss Splash"};
    static final String[] CARDS = {"Lillybot", "Galaxy Mirror Sage", "Galaxy Tyranno", "Galaxy Dragon", "ZW - Sleipnir Mail", "Gazer Shark",
            "Lucent, Netherlord of Dark World", "Assault Dog", "Assault Dog", "Galactic Charity", "Tachyon Chaos Hole", "Mound of the Bound Creator",
            "Train Connection", "Scrap Factory", "Soul Charge", "Reverse Breaker", "And the Band Played On", "Shooting Star",
            "Galaxy Wizard", "Galaxy Knight", "Galaxy-Eyes Photon Dragon", "Orbital 7", "Panther Shark", "Eagle Shark", "Scrap Beast",
            "Scrap Goblin", "Ancient Gear Golem", "Rocket Arrow Express", "Machina Force", "Galaxy Serpent", "Obelisk the Tormentor",
            "Stardust Dragon", "Card Destruction", "Dark Hole", "Raigeki", "Monster Reborn", "Call of the Haunted", "Fissure"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            var card = RealDuel.card(CARDS[rng.nextInt(CARDS.length)]);
            if (card.isMonster() && card.monster().isXyz()) { i--; continue; }
            ids.add(card.id());
        }
        for (String x : XYZ) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.priod", 500), 4_300_001, PrioDFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(80, 4_310_001, PrioDFuzzTest::deck, true); }
}
