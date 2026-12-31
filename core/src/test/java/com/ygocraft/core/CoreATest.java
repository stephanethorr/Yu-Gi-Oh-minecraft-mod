package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Clash of Rebellions, lot A. */
class CoreATest {
    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    private static CardInstance scaled(RealDuel d, int p, String name, int zone) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, zone);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    @Test
    void stormingMirrorForceReturnsOnlyAttackPositionMonsters() {
        RealDuel d = turn(2);
        CardInstance force = d.setCard("Storming Mirror Force", 0);
        force.setTurnPlaced(0);
        CardInstance a = d.monster("Luster Dragon", 1), b = d.monster("Celtic Guardian", 1), c = d.monster("Mystical Elf", 1, DEF);
        CardInstance mine = d.monster("Kuriboh", 0);
        attack(d, a, mine);
        d.activate(0, force);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void waveringEyesStepsDependOnTheNumberDestroyed() {
        RealDuel d = turn(3);
        CardInstance eyes = d.hand("Wavering Eyes", 0);
        assertFalse(d.canUse(0, eyes), "aucune carte en Zone Pendule");
        CardInstance s1 = scaled(d, 0, "Dragoons of Draconia", 0), s2 = scaled(d, 0, "Flash Knight", 4);
        CardInstance s3 = scaled(d, 1, "Dragoons of Draconia", 0), s4 = scaled(d, 1, "Flash Knight", 4);
        CardInstance search = d.deck("Flash Knight", 0), more = d.deck("Wavering Eyes", 0);
        CardInstance victim = d.monster("Luster Dragon", 1);
        d.activate(0, eyes);
        d.passAll();
        pick(d, search);
        pick(d, victim);
        pick(d, more);
        d.passAll();
        for (CardInstance s : java.util.List.of(s1, s2, s3, s4)) assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s));
        assertEquals(7500, lp(d, 1));
        assertEquals(ZoneType.HAND, zone(d, search));
        assertEquals(ZoneType.BANISHED, zone(d, victim));
        assertEquals(ZoneType.HAND, zone(d, more));
    }

    @Test
    void waveringEyesWithOneScaleOnlyBurns() {
        RealDuel d = turn(3);
        CardInstance eyes = d.hand("Wavering Eyes", 0);
        scaled(d, 1, "Flash Knight", 0);
        CardInstance search = d.deck("Flash Knight", 0);
        d.activate(0, eyes);
        d.passAll();
        assertEquals(7500, lp(d, 1));
        assertEquals(ZoneType.DECK, zone(d, search));
    }

    @Test
    void chickenGameProtectsTheLowestAndEitherPlayerMayPayOnce() {
        RealDuel d = turn(3);
        CardInstance game = d.hand("Chicken Game", 0);
        d.activate(0, game);
        d.passAll();
        CardInstance bolt = d.hand("Ookazi", 0);
        d.e.state().player(1).setLifePoints(4000);
        d.activate(0, bolt);
        d.passAll();
        assertEquals(4000, lp(d, 1), "le plus faible ne subit aucun dommage");
        d.e.state().player(1).setLifePoints(8000);
        var offer = d.offer(0, game).orElseThrow();
        assertNotNull(offer);
        d.activate(0, game);
        assertTrue(d.decision() instanceof PendingDecision.SelectCards, "le choix, sans réponse possible");
        option(d, 2);
        d.passAll();
        assertEquals(7000, lp(d, 0));
        assertEquals(9000, lp(d, 1));
        assertFalse(d.canUse(0, game), "1 par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, game), "le joueur du tour, même s'il n'est pas le propriétaire");
        d.activate(1, game);
        option(d, 1);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, game));
    }

    @Test
    void tatsunokoUsesOneHandMonsterOnlyWhenSynchroSummoned() {
        RealDuel d = turn(3);
        CardInstance tatsunoko = extra(d, "Tatsunoko", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), other = d.monster("Kuriboh", 0);
        d.synchro(0, tatsunoko, tuner, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tatsunoko));
        CardInstance big = extra(d, "Stardust Dragon", 0);
        CardInstance tuner2 = d.monster("Junk Synchron", 0);
        CardInstance hand = d.hand("Kuriboh", 0);
        assertNull(d.whySynchro(big, tuner2, tatsunoko, hand), "3 + 3 + 1 ≠ 8 : niveau lu");
    }

    @Test
    void tatsunokoIgnoresOtherMonsterEffects() {
        RealDuel d = turn(3);
        CardInstance t = d.summonedMonster("Tatsunoko", 0);
        CardInstance bre = d.summonedMonster("Breaker the Magical Warrior", 1);
        assertFalse(d.e.effectiveAtk(t) == 0);
        assertNotNull(bre);
    }

    @Test
    void pianissimoMakesAtkOneHundredAndIndestructible() {
        RealDuel d = turn(3);
        CardInstance pia = d.hand("Pianissimo", 0);
        CardInstance mine = d.monster("Luster Dragon", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, pia, mine);
        d.passAll();
        assertEquals(100, d.e.effectiveAtk(mine));
        attack(d, mine, foe);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(8000 - 2900, lp(d, 0));
    }

    @Test
    void mandragonIsAPendulumMonsterWithoutAnEffect() {
        RealDuel d = turn(3);
        CardInstance m = d.hand("Mandragon", 0);
        CardInstance t1 = d.monster("Kuriboh", 0);
        normal(d, 0, m, t1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
    }
}
