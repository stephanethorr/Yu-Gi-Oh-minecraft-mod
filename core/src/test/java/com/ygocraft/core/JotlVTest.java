package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** JOTL, vérificateur : les bugs trouvés à la relecture et les écarts refaits. */
class JotlVTest {
    static final String ELF = "Mystical Elf";

    /** Invite de déclencheur ou de fenêtre proposant {@code c}, sans rien activer. */
    private static boolean everOffered(RealDuel d, CardInstance c) {
        for (int i = 0; i < 30; i++) {
            PendingDecision p = d.decision();
            if (p instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid) return true;
            if (p instanceof PendingDecision.RespondWindow w && w.activatable().stream().anyMatch(a -> a.uid() == c.uid)) return true;
            if (p instanceof PendingDecision.OpenGameState) return false;
            d.settleOneForTest();
        }
        return false;
    }

    private static int level(RealDuel d, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("effectiveLevel", CardInstance.class);
            m.setAccessible(true);
            return (int) m.invoke(d.e, now(d, c));
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @Test
    void bearmanLeavesFaceDownMonstersAlone() {
        RealDuel d = turn(1);
        CardInstance bear = d.monster("Coach Captain Bearman", 0);
        CardInstance up = d.monster("Bujin Yamato", 0), down = d.monster("Bujin Yamato", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, bear);
        d.settle();
        assertEquals(8, level(d, up));
        now(d, down).setFaceUp(true);
        assertEquals(4, level(d, down));
    }

    @Test
    void yokoStillDiscardsWhenItsTargetHasLeft() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance yoko = d.setCard("Fire Formation - Yoko", 0), foe = d.monster(ELF, 1);
        CardInstance fodder = d.hand("Bujin Yamato", 0), mst = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, yoko, foe);
        d.windowFor(1);
        d.activate(1, mst, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder), "défausse faite quand même (EDOPro)");
    }

    @Test
    void kujakujakuIgnoresADestructionAfterAnEarlierTribute() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance kuja = d.monster("Kujakujaku", 0);
        d.deck("Kujakujaku", 0);
        CardInstance wind = d.deck("Harpie Lady", 0);
        CardInstance big = d.hand("Summoned Skull", 0);
        normal(d, 0, big, kuja);
        assertTrue(everOffered(d, kuja), "Sacrifiée : proposé");
        d.settle();                                                       // déclencheur refusé
        CardInstance reborn = d.setCard("Monster Reborn", 0);
        d.activate(0, reborn, kuja);
        d.settle();
        CardInstance hole = d.setCard("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kuja));
        assertFalse(everOffered(d, kuja), "détruite, pas Sacrifiée");
        assertEquals(ZoneType.DECK, zone(d, wind));
    }

    @Test
    void heraldCanTakeBackTheMaterialItJustDetached() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance herald = d.monster("Herald of Pure Light", 0);
        d.grave(ELF, 0);
        CardInstance unit = d.hand("Man-Eater Bug", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, herald.uid);
        CardInstance filler = d.hand("Summoned Skull", 0);
        d.activate(0, herald);
        pick(d, unit);                                  // détaché
        pick(d, unit);                                  // puis ciblé
        d.passAll();
        pick(d, filler);
        assertEquals(ZoneType.HAND, zone(d, unit));
    }

    /** Giant Hand du joueur 0, deux Matériels ; le joueur 1 active Exiled Force et la Main répond sur {@code target}. */
    private static CardInstance grab(RealDuel d, CardInstance target) {
        CardInstance hand = d.monster("Number 106: Giant Hand", 0);
        for (int i = 0; i < 2; i++) d.e.state().moveCard(d.hand(ELF, 0), ZoneType.OVERLAY, 0, hand.uid);
        CardInstance force = d.monster("Exiled Force", 1), bait = d.monster(ELF, 0);
        d.activate(1, force, bait);
        d.windowFor(0);
        d.activate(0, hand, target);
        d.settle();
        return hand;
    }

    @Test
    void giantHandKeepsItsGripWhenItsOwnEffectsAreNegated() {
        RealDuel d = turn(2);
        CardInstance bug = d.monster("Bujin Yamato", 1);
        CardInstance hand = grab(d, bug);
        assertTrue(JotlATest.negated(d, bug));
        CardInstance skill = d.setCard("Breakthrough Skill", 1);
        d.activate(1, skill, hand);
        d.settle();
        assertTrue(JotlATest.negated(d, hand));
        assertTrue(JotlATest.negated(d, bug), "effet posé sur la cible : il reste");
    }

    @Test
    void masterKeyBeetleProtectionSurvivesTheNegationOfTheBeetle() {
        RealDuel d = turn(1);
        CardInstance beetle = d.monster("Number 66: Master Key Beetle", 0);
        for (int i = 0; i < 2; i++) d.e.state().moveCard(d.hand(ELF, 0), ZoneType.OVERLAY, 0, beetle.uid);
        CardInstance kept = d.monster(ELF, 0), lost = d.monster(ELF, 0);
        d.activate(0, beetle, kept);
        d.settle();
        CardInstance skill = d.setCard("Breakthrough Skill", 1);
        CardInstance hole = d.setCard("Dark Hole", 0);
        d.activate(0, hole);
        d.windowFor(1);
        d.activate(1, skill, beetle);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kept), "toujours protégée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, lost));
    }

    /** Confronting arrivé par son effet (insensible aux effets de monstre qui le ciblent). */
    @SuppressWarnings("unchecked")
    private static CardInstance immune(RealDuel d, int p) {
        CardInstance c = d.monster("Confronting the \"C\"", p);
        try {
            var f = com.ygocraft.engine.DuelEngine.class.getDeclaredField("cardCounters");
            f.setAccessible(true);
            ((java.util.Map<String, int[]>) f.get(d.e)).put(c.uid + ":c_immune", new int[]{c.incarnation(), 1});
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        return c;
    }

    @Test
    void confrontingIsNotTouchedByTheLastingEffectOfAMonsterThatTargetsIt() {
        RealDuel d = turn(2);
        CardInstance c = immune(d, 1);
        grab(d, c);
        assertFalse(JotlATest.negated(d, c));
    }

    /** De bout en bout : le Terrain Sargasso joue vraiment, le phare au Cimetière protège son seul propriétaire. */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {true, false})
    void sargassoTollAndTideWithTheLighthouseInTheGraveyard(boolean lighthouse) {
        RealDuel d = turn(3);
        field(d, "Sargasso the D.D. Battlefield", 1);
        if (lighthouse) d.grave("Sargasso Lighthouse", 0);
        CardInstance a = d.monster(ELF, 0), b = d.monster(ELF, 0);
        CardInstance xyz = extra(d, "Number 106: Giant Hand", 0);
        procedure(d, 0, xyz, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, xyz));
        assertEquals(lighthouse ? 8000 : 7500, d.lp(0), "péage de l'Invocation Xyz");
        d.ok(0, new Action.NextPhase());
        d.settle();
        for (int i = 0; i < 6 && d.e.state().turnNumber() == 3; i++) { d.ok(0, new Action.NextPhase()); d.settle(); }
        assertEquals(lighthouse ? 8000 : 7000, d.lp(0), "End Phase avec un Xyz");
        assertEquals(8000, d.lp(1));
    }

    /** The Atmosphere : la question couvre Terrain ET Cimetière, et le moteur dit quels ensembles conviennent (bots). */
    @Test
    void atmosphereAsksForMixedZonesAndAcceptsOnlyTwoMonstersOnTheFieldAndOneInTheGraveyard() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance atmo = d.hand("The Atmosphere", 0);
        CardInstance a = d.monster(ELF, 0), b = d.monster(ELF, 0);
        CardInstance g1 = d.grave(ELF, 0), g2 = d.grave(ELF, 0);
        d.ok(0, new Action.ProcedureSummon(atmo.uid, java.util.List.of(), Action.ANY_ZONE));
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.banish_materials", q.promptKey());
        assertFalse(d.e.pendingTargetsAllowed(java.util.List.of(a.uid, g1.uid, g2.uid)));
        assertTrue(d.e.pendingTargetsAllowed(java.util.List.of(a.uid, b.uid, g1.uid)));
        pick(d, a, b, g1);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, atmo));
    }
}
