package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot F (HASE → PHSW). */
class LotFFuzzTest {
    static final String[] XYZ = {"Number 17: Leviathan Dragon", "Number 34: Terror-Byte", "Number 10: Illumiknight", "Number 83: Galaxy Queen", "Number 20: Giga-Brilliant", "Black Ray Lancer"};
    static final String[] LOT = {"Xyz Veil", "Gagaga Magician", "Gogogo Golem", "Utopian Aura", "Galaxy-Eyes Photon Dragon", "Photon Cerberus", "Xyz Gift", "Photon Veil", "Photon Lead", "Photon Booster", "Photon Sabre Tiger", "Xyz Territory", "Senior Silver Ninja", "Fenghuang", "Heartfelt Appeal", "Monster Slots", "Flyfang", "Blizzard Princess", "Spawn Alligator", "Saambell the Summoner", "Extra Gate", "Champion's Vigilance", "Sergeant Electro", "Infected Mail", "Time Escaper", "Tyrant's Tummyache", "Ghost Ship", "Wonder Wand", "Cracking", "Rai Rider", "Tyrant's Throes", "Poki Draco", "Painful Return", "Tri-Wight", "Sound the Retreat!"};
    static final String[] HELPERS = {"Number 39: Utopia", "Gene-Warped Warwolf", "Gemini Elf", "Dark Hole", "Mystical Space Typhoon", "Change of Heart", "Snatch Steal", "Book of Moon", "Compulsory Evacuation Device", "Skill Drain", "Armed Ninja", "Skull Servant", "Photon Sabre Tiger", "Photon Cerberus", "Monster Reborn", "Solemn Judgment", "Creature Swap", "Krebons", "Dark Magician Girl", "Gagagigo", "Macro Cosmos", "Time Escaper"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 24) ids.add(RealDuel.card(LOT[rng.nextInt(LOT.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(HELPERS[rng.nextInt(HELPERS.length)]).id());
        for (int i = 0; i < 12; i++) extra.add(RealDuel.card(XYZ[rng.nextInt(XYZ.length)]).id());
        extra.add(RealDuel.card("Elemental HERO Flame Wingman").id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.lotf", 500), 6_100_001, LotFFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.lotf", 500)), 6_110_001, LotFFuzzTest::deck, true); }
}
