package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent les 19 cartes du lot A DOCS (famille « D/D ») : aucune erreur moteur. */
class DocsAFuzzTest {
    static final String[] FOCUS = {"D/D Berfomet", "D/D Swirl Slime", "D/D Necro Slime", "D/D Pandora", "D/D Savant Galilei",
            "D/D Savant Kepler", "D/D/D Rebel King Leonidas", "D/D/D Oblivion King Abyss Ragnarok", "D/D/D Dragon King Pendragon",
            "Dark Contract with the Gate", "Dark Contract with the Swamp King", "Dark Contract with the Witch",
            "Dark Contract with Errors", "D/D/D Contract Change", "Contract Laundering", "D/D/D Human Resources", "Super Rush Headlong"};
    static final String[] FILLER = {"Beaver Warrior", "Summoned Skull", "Ookazi", "Dark Hole", "Monster Reborn", "Polymerization",
            "Rhaimundos of the Red Sword", "Fireyarou", "Mystical Space Typhoon", "Skill Drain", "Mirror Force", "Call of the Haunted"};
    static final String[] EXTRA = {"D/D/D Oracle King d'Arc", "D/D/D Wave Oblivion King Caesar Ragnarok", "D/D/D Wave King Caesar",
            "D/D/D Duo-Dawn King Kali Yuga", "D/D/D Marksman King Tell", "Vermillion Sparrow"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayDd() {
        FocusFuzzTest.run(500, 41000, DocsAFuzzTest::deck);
    }

    @Test
    void botsPlayDdInTagDuels() {
        FocusFuzzTest.run(100, 42000, DocsAFuzzTest::deck, true);
    }
}
