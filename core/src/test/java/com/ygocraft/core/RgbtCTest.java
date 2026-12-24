package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Raging Battle, lot C. */
class RgbtCTest {
    private static final String BEAVER = "Beaver Warrior", DRAGON = "Power Tool Dragon", DRILL = "Double Tool C&D";

    private static void attackNow(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static void synchro(RealDuel d, CardInstance s, CardInstance... mats) {
        d.ok(0, SynchroTest.summonOf(s, mats));
        d.ok(0, new Action.Select(List.of(0)));
    }

    private static void choose(RealDuel d, CardInstance... cards) {
        var s = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(s.player(), new Action.Select(java.util.Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    @Test
    void remotenAttackBanishesToSearchTheSameLevel() {
        RealDuel d = turn(3);
        CardInstance remoten = d.monster("Morphtronic Remoten", 0), dead = d.grave("Morphtronic Magnen", 0);
        assertFalse(d.canUse(0, remoten), "rien de même Niveau dans le Deck");
        d.deck("Morphtronic Videon", 0);
        d.deck("Morphtronic Datatron", 0);
        d.activate(0, remoten, dead);
        d.settle();
        assertEquals(ZoneType.BANISHED, now(d, dead).zone());
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Morphtronic Datatron")).size());
        assertFalse(d.canUse(0, remoten), "une fois par tour");
    }

    @Test
    void remotenDefenseTradesAHandMorphtronicForAnotherOfTheSameLevel() {
        RealDuel d = turn(3);
        CardInstance remoten = d.monster("Morphtronic Remoten", 0, DEF), hand = d.hand("Morphtronic Datatron", 0);
        assertFalse(d.canUse(0, remoten), "l'autre doit déjà être au Cimetière");
        CardInstance dead = d.grave("Morphtronic Magnen", 0);
        d.activate(0, remoten);
        if (d.decision() instanceof PendingDecision.SelectCards) choose(d, hand);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, hand).zone());
        assertEquals(ZoneType.HAND, now(d, dead).zone());
    }

    @Test
    void videonGains800PerEquipInItsPosition() {
        RealDuel d = turn(3);
        CardInstance videon = d.monster("Morphtronic Videon", 0), rusty = d.hand("Morphtronic Rusty Engine", 0);
        d.activate(0, rusty, videon);
        d.settle();
        d.activate(0, d.hand("Axe of Despair", 0), videon);
        d.settle();
        assertEquals(1000 + 1000 + 1600, d.atk(videon));
        assertEquals(1000, d.e.effectiveDef(videon));
        d.ok(0, new Action.ChangePosition(videon.uid));
        d.settle();
        assertEquals(2000, d.atk(videon));
        assertEquals(1000 + 1600, d.e.effectiveDef(videon));
    }

    @Test
    void scopenSummonsALevelFourMorphtronicThatDiesAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance scopen = d.monster("Morphtronic Scopen", 0), videon = d.hand("Morphtronic Videon", 0);
        d.hand("Morphtronic Magnen", 0);
        d.activate(0, scopen);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, videon).zone());
        assertFalse(d.canUse(0, scopen));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, now(d, videon).zone());
    }

    @Test
    void scopenIsLevelFourOnlyInDefense() {
        RealDuel d = turn(3);
        CardInstance scopen = d.monster("Morphtronic Scopen", 0, DEF), beaver = d.monster(BEAVER, 0);
        CardInstance dragon = extra(d, "Stardust Dragon", 0);
        synchro(d, dragon, scopen, beaver);
        d.settle();
        assertNotNull(d.onField(0, "Stardust Dragon"));
        RealDuel d2 = turn(3);
        CardInstance s2 = d2.monster("Morphtronic Scopen", 0), b2 = d2.monster(BEAVER, 0);
        assertFalse(d2.submit(0, SynchroTest.summonOf(extra(d2, "Stardust Dragon", 0), s2, b2)).accepted());
    }

    @Test
    void gadgetArmsRecoversAMorphtronicSpellOrTrap() {
        RealDuel d = turn(3);
        CardInstance arms = d.monster("Gadget Arms", 0, DOWN), map = d.grave("Morphtronic Map", 0), other = d.grave("Pot of Greed", 0);
        d.grave("Morphtronic Datatron", 0);
        d.ok(0, new Action.FlipSummon(arms.uid));
        d.toTrigger(arms);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(map.uid), t.trigger().targetCandidates());
        d.ok(0, new Action.Activate(arms.uid, "flip", List.of(map.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, now(d, map).zone());
        assertNotNull(other);
    }

    @Test
    void torapartOnlyMakesWarriorSynchros() {
        RealDuel d = turn(3);
        CardInstance tora = d.monster("Torapart", 0), beaver = d.monster(BEAVER, 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(extra(d, "Iron Chain Dragon", 0), tora, beaver)).accepted());
        synchro(d, extra(d, "Gaia Knight, the Force of Earth", 0), tora, beaver);
        d.settle();
        assertNotNull(d.onField(0, "Gaia Knight, the Force of Earth"));
    }

    @Test
    void theSynchroMadeWithTorapartLocksTrapsWhenItAttacks() {
        RealDuel d = turn(3);
        CardInstance tora = d.monster("Torapart", 0), beaver = d.monster(BEAVER, 0), mirror = d.setCard("Mirror Force", 1);
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth", 0);
        synchro(d, gaia, tora, beaver);
        d.settle();
        d.toBattle(3);
        attackNow(d, gaia, null);
        assertFalse(d.canUse(1, mirror));
        d.settle();
        assertEquals(8000 - 2600, d.lp(1));
    }

    @Test
    void anotherAttackerLeavesTrapsAlone() {
        RealDuel d = turn(3);
        CardInstance beaver = d.monster(BEAVER, 0), mirror = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        attackNow(d, beaver, null);
        d.untilOffered(1, mirror);
    }

    @Test
    void powerToolDragonDrawsOneOfThreeEquipSpells() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster(DRAGON, 0);
        d.deck("Axe of Despair", 0);
        d.deck("Morphtronic Rusty Engine", 0);
        assertFalse(d.canUse(0, dragon), "il en faut 3");
        d.deck(DRILL, 0);
        int hand = d.handSize(0);
        d.activate(0, dragon);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(2, d.where(0, ZoneType.DECK, c -> c.data.isSpell()).size());
    }

    @Test
    void powerToolDragonMaySendAnEquipInsteadOfBeingDestroyed() {
        for (boolean accept : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            CardInstance dragon = d.monster(DRAGON, 0), axe = d.hand("Axe of Despair", 0);
            d.activate(0, axe, dragon);
            d.settle();
            d.activate(0, d.hand("Dark Hole", 0));
            d.passAll();
            var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
            assertEquals(0, q.min());
            d.ok(0, new Action.Select(accept ? List.of(axe.uid) : List.of()));
            d.settle();
            assertEquals(accept ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, now(d, dragon).zone());
            assertEquals(ZoneType.GRAVEYARD, now(d, axe).zone());
        }
    }

    @Test
    void junkBoxRevivesUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance dead = d.grave("Morphtronic Videon", 0), box = d.hand("Junk Box", 0);
        d.activate(0, box, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, dead).zone());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, now(d, dead).zone());
    }

    @Test
    void drillEquipsOnlyPowerToolOrBigMorphtronics() {
        RealDuel d = turn(3);
        CardInstance videon = d.monster("Morphtronic Videon", 0), dragon = d.monster(DRAGON, 0), small = d.monster("Morphtronic Magnen", 0);
        d.monster("Morphtronic Videon", 1);
        var offer = d.offer(0, d.hand(DRILL, 0)).orElseThrow();
        assertEquals(java.util.Set.of(videon.uid, dragon.uid), java.util.Set.copyOf(offer.targetCandidates()));
        assertNotNull(small);
    }

    @Test
    void drillBoostsOnYourTurnAndNegatesTheAttackedMonsterDuringTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance videon = d.monster("Morphtronic Videon", 0), foe = d.monster("B.E.S. Big Core MK-2", 1), drill = d.hand(DRILL, 0);
        d.activate(0, drill, videon);
        d.settle();
        assertEquals(1000 + 1000 + 800, d.atk(videon));
        d.toBattle(3);
        attackNow(d, videon, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, foe).zone(), "sa protection au combat est annulée");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1000 + 800, d.atk(videon), "pas le +1000 au tour adverse");
    }

    @Test
    void drillLuresAttacksAndDestroysWhoeverBattlesOnTheOpponentTurn() {
        RealDuel d = turn(3);
        CardInstance videon = d.monster("Morphtronic Videon", 0), other = d.monster("Morphtronic Magnen", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, d.hand(DRILL, 0), videon);
        d.settle();
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(gaia.uid, other.uid)).accepted());
        attackNow(d, gaia, videon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, gaia).zone());
    }

    @Test
    void repairUnitRevivesFreezesAndDestroysWithItsRemoval() {
        RealDuel d = turn(3);
        CardInstance unit = d.hand("Morphtronic Repair Unit", 0), cost = d.hand("Morphtronic Magnen", 0), dead = d.grave("Morphtronic Videon", 0);
        d.activate(0, unit, dead);
        if (d.decision() instanceof PendingDecision.SelectCards) choose(d, cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, cost).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, dead).zone());
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(dead.uid)).accepted());
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, unit));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, dead).zone());
    }

    @Test
    void bindStopsBigOpposingMonstersWhileYouHaveAMorphtronic() {
        RealDuel d = turn(2);
        CardInstance morph = d.monster("Morphtronic Datatron", 0), bind = d.setCard("Morphtronic Bind", 0);
        CardInstance big = d.monster(BEAVER, 1), small = d.monster("Kuriboh", 1);
        bind.setFaceUp(true);
        assertFalse(d.submit(1, new Action.ChangePosition(big.uid)).accepted());
        d.ok(1, new Action.ChangePosition(small.uid));
        d.settle();
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(big.uid, morph.uid)).accepted());
        d.e.state().moveCard(morph, ZoneType.GRAVEYARD, 0, -1);
        attackNow(d, big, null);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        LotCFuzz.run(120, 820_001, new String[]{"Morphtronic Remoten", "Morphtronic Videon", "Morphtronic Scopen", "Gadget Arms", "Torapart",
                "Junk Box", DRILL, "Morphtronic Repair Unit", "Morphtronic Bind", "Morphtronic Datatron", "Morphtronic Magnen", "Morphtronic Map",
                "Axe of Despair", "Morphtronic Rusty Engine", BEAVER, "Dark Hole", "Mystical Space Typhoon", "Mirror Force", "Monster Reborn"},
                DRAGON, "Gaia Knight, the Force of Earth", "Stardust Dragon");
    }
}
