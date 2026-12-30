package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent le lot A de NECH : aucune erreur moteur. */
class NechAFuzzTest {
    static final String[] FOCUS = {"Performapal Cheermole", "Performapal Trampolynx", "Canon the Melodious Diva", "Serenade the Melodious Diva",
            "Elegy the Melodious Diva", "Shopina the Melodious Maestra", "1st Movement Solo", "Command Performance", "Performapal Revival",
            "Rescue Hamster", "Fenrir the Nordic Wolf", "Machina Megaform", "Ruffian Railcar", "Watch Dog", "Magical Star Illusion",
            "Ms. Judge", "Mono Synchron", "Guiding Light", "Performapal Cheermole", "Performapal Turn Toad", "Machina Fortress",
            "Sonata the Melodious Diva", "Dark Magician", "Dark Magician"};
    static final String[] FILLER = {"Beaver Warrior", "Gemini Elf", "Goblin Attack Force", "Kuriboh", "Mystical Space Typhoon", "Dark Hole",
            "Compulsory Evacuation Device", "Monster Reborn", "Messenger of Peace", "Skill Drain", "Night Express Knight", "Axe of Despair"};
    static final String[] EXTRA = {"Ebon Illusion Magician", "Ebon Illusion Magician", "Norito the Moral Leader", "Formula Synchron",
            "Junk Warrior", "Armory Arm", "Thor, Lord of the Aesir", "Road Warrior"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayTheNewChallengers() {
        FocusFuzzTest.run(500, 41000, NechAFuzzTest::deck);
    }

    @Test
    void botsPlayTheNewChallengersInTagDuels() {
        FocusFuzzTest.run(80, 42000, NechAFuzzTest::deck, true);
    }
}
