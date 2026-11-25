package com.ygocraft.core;

import com.ygocraft.core.duel.RangeRule;
import com.ygocraft.core.duel.RangeRule.Verdict;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RangeRuleTest {

    @Test
    void warnsThenForfeitsAfterGrace() {
        int range = 15, grace = 10 * 20;
        assertEquals(Verdict.OK, RangeRule.evaluate(14.9, range, -1, 0, grace));
        assertEquals(Verdict.WARN, RangeRule.evaluate(16, range, -1, 100, grace), "on vient de sortir : avertissement");
        assertEquals(Verdict.WARN, RangeRule.evaluate(16, range, 100, 299, grace));
        assertEquals(Verdict.FORFEIT, RangeRule.evaluate(16, range, 100, 300, grace), "10 s hors de portée : abandon");
        assertEquals(Verdict.OK, RangeRule.evaluate(10, range, 100, 299, grace), "revenu à temps");
        assertEquals(Verdict.WARN, RangeRule.evaluate(Double.POSITIVE_INFINITY, range, -1, 0, grace), "autre dimension");
    }

    @Test
    void countdownAndWhoLeaves() {
        assertEquals(10, RangeRule.secondsLeft(-1, 0, 200));
        assertEquals(5, RangeRule.secondsLeft(100, 200, 200));
        assertEquals(0, RangeRule.secondsLeft(100, 400, 200));
        assertEquals(1, RangeRule.whoLeaves(3, 25), "le joueur 1 s'est éloigné");
        assertEquals(0, RangeRule.whoLeaves(30, 2));
    }
}
