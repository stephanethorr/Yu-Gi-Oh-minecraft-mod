package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bots sur les cartes de STBL / STOR, lot A. */
class StblAFuzzTest {
    private static final String[] KARAKURI = {"Karakuri Soldier mdl 236 \"Nisamu\"", "Karakuri Merchant mdl 177 \"Inashichi\"",
            "Karakuri Strategist mdl 248 \"Nishipachi\"", "Karakuri Ninja mdl 339 \"Sazank\"", "Karakuri Bushi mdl 6318 \"Muzanichiha\"",
            "Karakuri Barrel mdl 96 \"Shinkuro\"", "Karakuri Spider", "Karakuri Watchdog mdl 313 \"Saizan\"", "Karakuri Ninja mdl 919 \"Kuick\"",
            "Karakuri Muso mdl 818 \"Haipa\"", "Karakuri Showdown Castle", "Golden Gearbox", "Karakuri Anatomy", "Karakuri Trick House",
            "Karakuri Klock", "Karakuri Cash Cache", "Karakuri Gold Dust"};
    private static final String[] OTHERS = {"Red Screen", "Malefic Red-Eyes Black Dragon", "Red-Eyes Black Dragon",
            "Symphonic Warrior Drumss", "Chain Dog", "Des Koala", "Behemoth the King of All Animals", "Power Giant", "Majioshaleon",
            "Needle Soldier", "Vice Berserker", "Vortex the Whirlwind", "Gravity Collapse", "Half Counter", "Darkworld Shackles",
            "Skull Meister", "Creation Resonator", "Token Sundae", "Scapegoat", "Sogen", "Spore", "Plaguespreader Zombie",
            "Junk Synchron", "Monster Reborn"};
    private static final String[] COMMON = {"Pot of Greed", "Mystical Space Typhoon", "Dark Hole", "Gemini Elf", "Dark Magician"};
    private static final String[] EXTRA = {"Karakuri Shogun mdl 00 \"Burei\"", "Karakuri Steel Shogun mdl 00X \"Bureido\"",
            "Black Rose Dragon", "Stardust Dragon", "Red Dragon Archfiend", "Vortex the Whirlwind"};

    private static DuelDeck deck(java.util.SplittableRandom rng, String[] focus) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(focus[rng.nextInt(focus.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(COMMON[rng.nextInt(COMMON.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayKarakuri() { FocusFuzzTest.run(300, 990_501, rng -> deck(rng, KARAKURI)); }

    @Test
    void botsPlayTheOtherCards() { FocusFuzzTest.run(300, 990_801, rng -> deck(rng, OTHERS)); }
}
