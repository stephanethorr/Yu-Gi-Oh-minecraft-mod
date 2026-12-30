package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Primal Origin lot A : les « Artifact ». Tour 2 = tour du joueur 1 (tour adverse pour le joueur 0). */
class PrioAArtifactTest {
    static final String A = "Artifact ";

    /** Le joueur 1 détruit {@code c} avec un Mystical Space Typhoon, puis tout se règle. */
    static void mst(RealDuel d, CardInstance c) {
        d.activate(1, d.hand("Mystical Space Typhoon", 1), c);
        d.settle();
    }

    /** Passe jusqu'au déclencheur {@code key} de {@code c} (après le retour obligatoire) et l'active. */
    static void second(RealDuel d, CardInstance c, String key, CardInstance... targets) {
        for (int i = 0; i < 60; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().effectKey().equals(key)) {
                d.ok(t.player(), new Action.Activate(c.uid, key, java.util.Arrays.stream(targets).map(x -> x.uid).toList()));
                return;
            }
            d.settleOneForTest();
        }
        fail("déclencheur jamais proposé : " + key);
    }

    static CardInstance xyz(RealDuel d, int p, String... units) {
        CardInstance x = d.summonedMonster(A + "Durendal", p);
        for (String u : units) d.e.state().moveCard(d.hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    @Test
    void setFromHandAsSpellThenComesBack() {
        RealDuel d = turn(1);
        CardInstance s = d.hand(A + "Scythe", 0);
        d.ok(0, new Action.SetSpellTrap(s.uid, -1));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s));
        assertFalse(now(d, s).isFaceUp());
        d.endTurn();
        mst(d, s);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
    }

    @Test
    void noReturnOnOwnTurnNorFaceUpNorSentNotDestroyed() {
        RealDuel d = turn(1);
        CardInstance s = d.setCard(A + "Aegis", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), s);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s), "pendant mon tour : reste au Cimetière");
        d.endTurn();
        CardInstance m = d.monster(A + "Aegis", 0, DOWN);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m), "Posé en Zone Monstre : ne revient pas");
    }

    @Test
    void scytheLocksOpponentExtraDeck() {
        RealDuel d = turn(2);
        CardInstance s = d.setCard(A + "Scythe", 0);
        CardInstance x = extra(d, "Gem-Knight Pearl", 1);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Summoned Skull", 1);
        d.monster("Dark Magician", 1);
        mst(d, s);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        CardInstance l4a = d.monster("Gene-Warped Warwolf", 1), l4b = d.monster("Gene-Warped Warwolf", 1);
        assertFalse(tryProcedure(d, 1, x, l4a, l4b), "pas d'Invocation depuis l'Extra Deck ce tour");
    }

    @Test
    void moralltachDestroysFaceUpCardOrDeclines() {
        RealDuel d = turn(2);
        CardInstance s = d.setCard(A + "Moralltach", 0);
        CardInstance foe = d.monster("Dark Magician", 1), down = d.setCard("Trap Hole", 1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), s);
        second(d, s, "strike");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "seule carte face recto adverse");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, down));
    }

    @Test
    void beagalltachDestroysMySetCardsOncePerTurn() {
        RealDuel d = turn(2);
        CardInstance s = d.setCard(A + "Beagalltach", 0), s2 = d.setCard(A + "Beagalltach", 0);
        CardInstance t1 = d.setCard("Trap Hole", 0), t2 = d.monster("Dark Magician", 0, DOWN);
        CardInstance up = d.monster("Summoned Skull", 0);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), s);
        var q = untilQuestion(d);
        d.ok(0, new Action.Select(java.util.List.of(q.candidates().getFirst())));   // position du retour
        q = untilQuestion(d);
        assertEquals(1, q.min());
        assertEquals(2, q.max());
        assertTrue(q.candidates().containsAll(java.util.List.of(t1.uid, t2.uid, s2.uid)));
        assertFalse(q.candidates().contains(up.uid));
        d.ok(0, new Action.Select(java.util.List.of(t1.uid, t2.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t2));
        mst(d, s2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s2), "le second revient, mais n'a plus d'effet ce tour");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
    }

    @Test
    void failnaughtSetsArtifactFromGraveyard() {
        RealDuel d = turn(2);
        CardInstance s = d.setCard(A + "Failnaught", 0);
        CardInstance g = d.grave(A + "Labrys", 0);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), s);
        second(d, s, "reset", g);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, g));
        assertFalse(now(d, g).isFaceUp());
    }

    @Test
    void aegisProtectsArtifacts() {
        RealDuel d = turn(2);
        CardInstance s = d.setCard(A + "Aegis", 0), other = d.monster(A + "Labrys", 0);
        mst(d, s);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        d.endTurn();
        d.endTurn();
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other), "protection finie au tour suivant");
    }

    @Test
    void achilleshieldCannotBeAttacked() {
        RealDuel d = turn(2);
        CardInstance s = d.setCard(A + "Achilleshield", 0);
        CardInstance wolf = d.monster("Blue-Eyes White Dragon", 1);
        mst(d, s);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(wolf.uid, s.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(wolf.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas non plus d'attaque directe");
    }

    @Test
    void labrysComesFromHandWhenAnArtifactIsDestroyed() {
        RealDuel d = turn(2);
        CardInstance l = d.hand(A + "Labrys", 0), t = d.setCard(A + "Sanctum", 0);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), t);
        fire(d, l);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, l));
    }

    @Test
    void caduceusDrawsOnOpponentTurnOnlyAndIsUnique() {
        RealDuel d = turn(2);
        CardInstance c = d.monster(A + "Caduceus", 0);
        CardInstance s = d.setCard(A + "Labrys", 0);
        int before = d.handSize(0);
        mst(d, s);
        assertEquals(before + 1, d.handSize(0));
        CardInstance c2 = d.setCard(A + "Caduceus", 0);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), c2);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, x -> x.data.name().equals(A + "Caduceus")).size());
    }

    @Test
    void durendalMakesMonsterEffectDestroyBackRow() {
        RealDuel d = turn(1);
        CardInstance x = xyz(d, 1, A + "Labrys", A + "Aegis");
        CardInstance mine = d.setCard("Trap Hole", 1);
        CardInstance puppet = d.monster("Gimmick Puppet Des Troy", 0), target = d.monster("Gimmick Puppet Des Troy", 0);
        d.activate(0, puppet, "destroy", target);
        d.ok(1, new Action.Activate(x.uid, "turn#replace", java.util.List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, target), "l'effet du monstre est remplacé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "le joueur 0 détruit une M/P du joueur 1");
        assertEquals(1, now(d, x).overlayUnits().size());
        assertTrue(d.offer(1, x, "turn#renew").isEmpty(), "1 fois par tour, les deux effets");
    }

    @Test
    void durendalReplacesNormalSpellAndNotContinuous() {
        RealDuel d = turn(1);
        CardInstance x = xyz(d, 1, A + "Labrys", A + "Aegis");
        CardInstance mine = d.setCard("Trap Hole", 1);
        CardInstance draw = d.hand("Pot of Greed", 0);
        int before = d.handSize(0);
        d.activate(0, draw);
        d.ok(1, new Action.Activate(x.uid, "turn#replace", java.util.List.of()));
        d.settle();
        assertEquals(before - 1, d.handSize(0), "Pot of Greed ne pioche pas");
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void durendalRenewsBothHands() {
        RealDuel d = turn(1);
        CardInstance x = xyz(d, 0, A + "Labrys", A + "Aegis");
        int h0 = d.handSize(0), h1 = d.handSize(1);
        d.activate(0, x, "turn#renew");
        d.settle();
        assertEquals(h0, d.handSize(0));
        assertEquals(h1, d.handSize(1));
    }

    @Test
    void durendalXyzSummonWithTwoLevel5() {
        RealDuel d = turn(1);
        CardInstance a = d.monster(A + "Aegis", 0), b = d.monster(A + "Labrys", 0);
        CardInstance x = extra(d, A + "Durendal", 0);
        assertTrue(tryProcedure(d, 0, x, a, b));
    }

    @Test
    void ignitionDestroysAndSetsFromDeckThenSkipsBattle() {
        RealDuel d = turn(1);
        CardInstance art = d.deck(A + "Moralltach", 0);
        CardInstance foe = d.setCard("Trap Hole", 1);
        CardInstance ig = d.hand(A + "Ignition", 0);
        d.activate(0, ig, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, art));
        d.endTurn();
        CardInstance ig2 = d.setCard(A + "Ignition", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        mst(d, ig2);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "Battle Phase sautée");
    }

    @Test
    void ignitionNeedsAnArtifactInDeck() {
        RealDuel d = turn(1);
        d.setCard("Trap Hole", 1);
        assertTrue(d.offer(0, d.hand(A + "Ignition", 0)).isEmpty());
    }

    @Test
    void unleashedXyzSummonsAndLocksOtherAttacks() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(A + "Aegis", 0), b = d.monster(A + "Labrys", 0), other = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance x = extra(d, A + "Durendal", 0);
        d.activate(0, d.hand("Artifacts Unleashed", 0), a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(2, now(d, x).overlayUnits().size());
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, Action.DeclareAttack.DIRECT)).accepted(), "seuls les Artifacts attaquent");
        assertTrue(d.submit(0, new Action.DeclareAttack(x.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void unleashedDrawsWhenDestroyedByOpponent() {
        RealDuel d = turn(2);
        CardInstance u = d.setCard("Artifacts Unleashed", 0);
        d.hand(A + "Aegis", 0);
        int before = d.handSize(0);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), u);
        fire(d, u);
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void sanctumSummonsAndForbidsBattle() {
        RealDuel d = turn(3);
        CardInstance art = d.deck(A + "Moralltach", 0);
        CardInstance t = d.setCard(A + "Sanctum", 0);
        CardInstance wolf = d.monster("Blue-Eyes White Dragon", 0);
        d.activate(0, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, art));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void sanctumDestroysACardWhenDestroyedByOpponent() {
        RealDuel d = turn(2);
        CardInstance t = d.setCard(A + "Sanctum", 0), foe = d.monster("Dark Magician", 1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), t);
        fire(d, t, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }
}
