package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Attaque glissée en Main Phase 1 : le serveur passe en Battle Phase et attaque la bonne cible (monstre ou points de vie). */
class DragAttackTest {
    @Test
    void attackFromMainPhaseHitsTheChosenMonster() {
        var d = turn(3);
        var mine = d.monster("Celtic Guardian", 0);
        var weak = d.monster("Kuriboh", 1);
        var other = d.monster("Aqua Madoor", 1);
        d.ok(0, new Action.DeclareAttack(mine.uid, weak.uid));
        d.passAll();
        assertEquals(Phase.BATTLE, d.e.state().phase());
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void attackFromMainPhaseHitsLifePoints() {
        var d = turn(3);
        var mine = d.monster("Celtic Guardian", 0);
        d.ok(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        assertEquals(8000 - 1400, d.e.state().player(1).lifePoints());
    }

    @Test
    void refusedAttackDoesNotChangeThePhase() {
        var d = turn(3);
        var mine = d.monster("Celtic Guardian", 0);
        d.monster("Kuriboh", 1);
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT)).accepted(), "l'adversaire a un monstre");
        assertEquals(Phase.MAIN1, d.e.state().phase());
    }

    @Test
    void noAttackOnTheFirstTurnAndTheTurnIsNotEnded() {
        var d = turn(1);
        var mine = d.monster("Celtic Guardian", 0);
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertEquals(1, d.e.state().turnNumber());
    }
}
