package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** CDIP, lot C : les chaînes. */
class CdipBatchCTest {
    /** Chain Detonation (CL1, J0) puis Chain Healing (CL2, J1). */
    private static void twoLinks(RealDuel d) {
        CardInstance a = d.setCard("Chain Detonation", 0), b = d.setCard("Chain Healing", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, a);
        d.activate(1, b);
    }

    /** + Mystical Wind Typhoon (CL3, J0), sur une carte posée de J1. */
    private static CardInstance threeLinks(RealDuel d) {
        CardInstance mwt = d.setCard("Mystical Wind Typhoon", 0), extra = d.setCard("Trap Hole", 1);
        twoLinks(d);
        d.activate(0, mwt, extra);
        return mwt;
    }

    @Test
    void chainDetonationAndHealingComeBackByLinkNumber() {
        RealDuel d = new RealDuel();
        CardInstance heal = d.setCard("Chain Healing", 0), boom = d.setCard("Chain Detonation", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, heal);
        d.activate(1, boom);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, heal), "maillon 1 : reste au Cimetière");
        assertEquals(8000, d.lp(0), "-500 puis +500");
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Chain Detonation")), "maillon 2 : Deck");
    }

    @Test
    void mysticalWindTyphoonNeedsChainLink3AndDestroys() {
        RealDuel d = new RealDuel();
        CardInstance mwt = d.setCard("Mystical Wind Typhoon", 0), extra = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, mwt), "pas au maillon 1");
        twoLinks(d);
        d.activate(0, mwt, extra);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, extra));
    }

    @Test
    void accumulatedFortuneDrawsTwoFromChainLink4() {
        RealDuel d = new RealDuel();
        CardInstance fortune = d.setCard("Accumulated Fortune", 1);
        threeLinks(d);
        int before = d.handSize(1);
        d.activate(1, fortune);
        d.settle();
        assertEquals(before + 2, d.handSize(1));
    }

    @Test
    void miraculousRebirthRevivesFromEitherGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance rebirth = d.setCard("Miraculous Rebirth", 1), dead = d.grave("Blue-Eyes White Dragon", 0);
        threeLinks(d);
        d.activate(1, rebirth, dead);
        d.settle();
        assertEquals(1, d.e.state().player(1).monsters().size());
    }

    @Test
    void vanitysCallNegatesEveryOtherLink() {
        RealDuel d = new RealDuel();
        CardInstance call = d.setCard("Vanity's Call", 1);
        threeLinks(d);
        d.activate(1, call);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(4000, d.lp(1), "moitié des LP payés, rien d'autre ne se résout");
    }

    @Test
    void chainStrikeDealsByItsLinkNumber() {
        RealDuel d = new RealDuel();
        CardInstance strike = d.setCard("Chain Strike", 0);
        twoLinks(d);
        d.activate(0, strike);
        d.settle();
        assertEquals(8000 - 500 - 1200 + 500, d.lp(1));
    }

    @Test
    void sameNameTwiceBlocksChainCards() {
        RealDuel d = new RealDuel();
        CardInstance a = d.setCard("Chain Healing", 0), b = d.setCard("Chain Healing", 1), strike = d.setCard("Chain Strike", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, a);
        d.activate(1, b);
        assertFalse(d.canUse(0, strike));
    }

    @Test
    void irisDrawsAfterAChainOfThree() {
        RealDuel d = new RealDuel();
        d.monster("Iris, the Earth Mother", 0);
        int before = d.handSize(0);
        threeLinks(d);
        d.settle();
        assertEquals(before + 1, d.handSize(0), "Iris pioche 1");
    }

    @Test
    void lightningPunisherDestroysAfterAChainOfThree() {
        RealDuel d = new RealDuel();
        d.monster("Lightning Punisher", 0);
        CardInstance foe = d.monster("Kuriboh", 1);
        threeLinks(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    private static void comboAttacksTwice(String name) {
        RealDuel d = new RealDuel();
        CardInstance combo = d.monster(name, 0);
        CardInstance a = d.setCard("Chain Detonation", 0), b = d.setCard("Chain Healing", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, a);
        d.activate(1, b);
        d.settle();
        d.toBattle(3);
        attack(d, 0, combo, null);
        d.settle();
        attack(d, 0, combo, null);
        d.settle();
        assertEquals(8000 - 500 + 500 - 2 * RealDuel.card(name).monster().atk(), d.lp(1));
    }

    @Test
    void comboFighterAttacksTwice() { comboAttacksTwice("Combo Fighter"); }

    @Test
    void comboMasterAttacksTwice() { comboAttacksTwice("Combo Master"); }

    @Test
    void comboFighterAttacksOnceWithoutAChain() {
        RealDuel d = new RealDuel();
        CardInstance combo = d.monster("Combo Fighter", 0);
        d.toBattle(3);
        attack(d, 0, combo, null);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(combo.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void manBeastOfAresGainsAfterAChain() {
        RealDuel d = new RealDuel();
        CardInstance beast = d.monster("Man Beast of Ares", 0);
        twoLinks(d);
        d.settle();
        assertEquals(1000, d.atk(beast));
    }
}
