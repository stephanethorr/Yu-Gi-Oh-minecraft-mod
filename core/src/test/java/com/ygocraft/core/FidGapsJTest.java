package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot J : Mokey Mokey Smackdown et Magies Continues contre les monstres insensibles aux Magies. */
class FidGapsJTest {

    @Test
    void mokeyMokeySmackdownSetsAtkTo3000WhateverCameBefore() {
        RealDuel d = new RealDuel();
        CardInstance m1 = d.monster("Mokey Mokey", 0), m2 = d.monster("Mokey Mokey", 0);
        CardInstance smack = d.hand("Mokey Mokey Smackdown", 0), pendant = d.hand("Black Pendant", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, smack);
        d.settle();
        d.activate(0, pendant, m1);
        d.settle();
        assertEquals(800, d.atk(m1));
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, m2.uid));
        d.settle();
        assertEquals(3000, d.atk(m1));
    }

    @Test
    void swordsOfRevealingLightDoesNotStopAMonsterUnaffectedBySpells() {
        RealDuel d = new RealDuel();
        CardInstance swords = d.hand("Swords of Revealing Light", 0);
        CardInstance horus = d.monster("Horus the Black Flame Dragon LV6", 1), skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, swords);
        d.settle();
        d.toBattle(2);
        assertThrows(AssertionError.class, () -> d.ok(1, new Action.DeclareAttack(skull.uid, Action.DeclareAttack.DIRECT)));
        d.ok(1, new Action.DeclareAttack(horus.uid, Action.DeclareAttack.DIRECT));
    }
}
