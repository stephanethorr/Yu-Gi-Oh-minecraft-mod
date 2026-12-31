package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.core.ThsfATest.at;
import static com.ygocraft.core.ThsfATest.main;
import static com.ygocraft.core.ThsfATest.run;
import static org.junit.jupiter.api.Assertions.*;

/** HSRD lot E : Red Wyvern. */
class HsrdETest {
    private static CardInstance wyvern(RealDuel d) {
        CardInstance w = extra(d, "Red Wyvern", 0);
        d.synchro(0, w, d.monster("Water Spirit", 0), d.monster("Octoberser", 0));
        run(d);
        return w;
    }

    @Test
    void destroysTheStrongestMonsterOnceWhileFaceUp() {
        RealDuel d = main();
        CardInstance w = wyvern(d);
        CardInstance weak = d.monster("Celtic Guardian", 1);
        assertFalse(d.offer(0, w, "wyvern_strike").isPresent(), "personne n'a plus d'ATK");
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, w, "wyvern_strike");
        run(d);
        assertEquals(ZoneType.GRAVEYARD, at(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, weak));
        d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.offer(0, w, "wyvern_strike").isPresent(), "une seule fois face recto");
    }

    @Test
    void theOwnerChoosesAmongTiedMonsters() {
        RealDuel d = main();
        CardInstance w = wyvern(d);
        CardInstance a = d.monster("Blue-Eyes White Dragon", 1), b = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, w, "wyvern_strike");
        run(d, b);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, a));
        assertEquals(ZoneType.GRAVEYARD, at(d, b));
    }

    @Test
    void aWyvernThatWasNotSynchroSummonedHasNoEffect() {
        RealDuel d = main();
        CardInstance w = d.monster("Red Wyvern", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.offer(0, w, "wyvern_strike").isPresent());
    }
}
