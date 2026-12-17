package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** FET, lot D : Équipements qui réaniment, Brain Jacker, Gearfried, Ben Kei. */
class FetBatchDTest {
    private static final int DIRECT = Action.DeclareAttack.DIRECT;

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    private static void reviveThenLoseTheEquip(String spell, String monster) {
        RealDuel d = new RealDuel();
        CardInstance m = d.grave(monster, 0);
        m.markProperlySummoned();                     // déjà Invoqué correctement avant
        CardInstance s = d.hand(spell, 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, s, m);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, m).zone());
        assertEquals(7200, d.lp(0));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, s));
        d.settle();
        assertEquals(ZoneType.BANISHED, now(d, m).zone(), "banni quand l'Équipement est détruit");
    }

    @Test
    void fulfillmentOfTheContractRevivesARitualMonster() { reviveThenLoseTheEquip("Fulfillment of the Contract", "Shinato, King of a Higher Plane"); }

    @Test
    void reFusionRevivesAFusionMonster() { reviveThenLoseTheEquip("Re-Fusion", "Flame Swordsman"); }

    @Test
    void reFusionDoesNotTakeNonFusionMonsters() {
        RealDuel d = new RealDuel();
        CardInstance m = d.grave("Dark Magician", 0);
        CardInstance s = d.hand("Re-Fusion", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, s));
        assertNotNull(m);
    }

    @Test
    void brainJackerStealsAMonsterAndFeedsTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance jacker = d.monster("Brain Jacker", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(jacker.uid));
        d.settle();
        assertEquals(0, now(d, elf).controller());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, now(d, jacker).zone());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8500, d.lp(1));
    }

    @Test
    void releaseRestraintTurnsTheIronKnightIntoTheSwordmaster() {
        RealDuel d = new RealDuel();
        CardInstance iron = d.monster("Gearfried the Iron Knight", 0);
        CardInstance sword = d.deck("Gearfried the Swordmaster", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Release Restraint", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, iron).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, sword).zone());
    }

    @Test
    void swordmasterDestroysAMonsterWhenEquipped() {
        RealDuel d = new RealDuel();
        CardInstance sword = d.monster("Gearfried the Swordmaster", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Axe of Despair", 0), sword);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, elf).zone());
    }

    @Test
    void benKeiAttacksOnceMorePerEquip() {
        RealDuel d = new RealDuel();
        CardInstance kei = d.monster("Armed Samurai - Ben Kei", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Axe of Despair", 0), kei);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(kei.uid, DIRECT));
        d.settle();
        d.ok(0, new Action.DeclareAttack(kei.uid, DIRECT));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(kei.uid, DIRECT)).accepted(), "2 attaques avec 1 Équipement");
        assertEquals(8000 - 2 * 1500, d.lp(1));
    }
}
