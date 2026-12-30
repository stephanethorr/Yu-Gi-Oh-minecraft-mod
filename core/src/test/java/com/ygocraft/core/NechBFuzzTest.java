package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent le lot B de NECH (Geargia, Superheavy Samurai, divers) : aucune erreur moteur. */
class NechBFuzzTest {
    static final String[] FOCUS = {"Geargiano Mk-III", "Geargiattacker", "Geargiauger", "Geargiagear", "Geargiano", "Geargiano Mk-II",
            "Geargiarmor", "Superheavy Samurai Kabuto", "Superheavy Samurai Scales", "Superheavy Samurai Soulshield Wall",
            "Superheavy Samurai Soulbreaker Armor", "Superheavy Samurai Soulbang Cannon", "Superheavy Samurai Soulbreaker Armor",
            "Zaborg the Mega Monarch", "Jormungardr the Nordic Serpent", "Odin, Father of the Aesir", "Strike of the Monarchs",
            "Last Chapter of the Noble Knights", "Noble Arms - Gallatin", "Noble Knight Artorigus", "Mimiclay",
            "Oasis of Dragon Souls", "Lindbloom", "Steam Synchron", "Stardust Flash", "Stardust Xiaolong"};
    static final String[] EXTRA = {"Geargiagear Gigant XG", "Gear Gigant X", "Stardust Dragon", "Geargiagear Gigant XG"};
    static final String[] FILLER = {"Beaver Warrior", "Gemini Elf", "Summoned Skull", "Kuriboh", "Mystical Space Typhoon", "Dark Hole",
            "Monster Reborn", "Mirror Force", "Solemn Judgment"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (int i = 0; i < 6; i++) extra.add(RealDuel.card(EXTRA[rng.nextInt(EXTRA.length)]).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayLotB() {
        FocusFuzzTest.run(500, 21000, NechBFuzzTest::deck);
    }

    @Test
    void botsPlayLotBInTagDuels() {
        FocusFuzzTest.run(80, 22000, NechBFuzzTest::deck, true);
    }
}
