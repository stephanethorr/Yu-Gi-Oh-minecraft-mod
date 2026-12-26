package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.LtgyABeastTest.token;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LTGY lot A : les autres cartes (NUMH, YS13 et LTGY). */
class LtgyAOtherTest {
    private static CardInstance xyz(RealDuel d, String name, String... materials) {
        var mats = java.util.Arrays.stream(materials).map(m -> d.monster(m, 0)).toArray(CardInstance[]::new);
        CardInstance x = extra(d, name, 0);
        procedure(d, 0, x, mats);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x), name + " Invoqué par Xyz");
        return x;
    }

    /** Active puis répond à la question de coût avec ces cartes, et règle la chaîne. */
    private static void pay(RealDuel d, int p, CardInstance c, CardInstance... cost) {
        d.activate(p, c);
        d.choose(cost);
        d.settle();
    }

    @Test
    void dianthusBurnsPerCardInHandOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Battlecruiser Dianthus", "Baby Dragon", "Baby Dragon", "Sonic Duck");
        int hand = d.handSize(1), lp = d.lp(1);
        d.activate(0, x);
        d.settle();
        assertEquals(lp - 200 * hand, d.lp(1));
        assertFalse(d.canUse(0, x));
    }

    @Test
    void dianthusNeedsCardsInOpponentHand() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Battlecruiser Dianthus", "Baby Dragon", "Baby Dragon", "Sonic Duck");
        emptyHand(d, 1);
        assertFalse(d.canUse(0, x));
    }

    @Test
    void totemBirdNegatesSpellAndLosesAtk() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Totem Bird", "Baby Dragon", "Sonic Duck");
        assertEquals(1900, d.atk(x));
        CardInstance keep = d.monster("Kuriboh", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.untilOffered(0, x);
        d.activate(0, x);
        d.choose(d.e.state().card(x.uid).overlayUnits().toArray(CardInstance[]::new));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, keep), "Dark Hole annulée");
        assertEquals(1600, d.atk(x), "plus de Matériel");
    }

    @Test
    void alexandraQueenReturnsAllAndBurns() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Photon Alexandra Queen", "Morpho Butterspy", "Swallowtail Butterspy");
        d.monster("Kuriboh", 0);
        d.monster("Summoned Skull", 1);
        d.monster("Dark Magician", 1);
        token(d, 1);
        CardInstance extraDeck = extra(d, "Totem Bird", 1);
        int a = d.lp(0), b = d.lp(1);
        d.activate(0, x);
        d.settle();
        assertTrue(d.e.state().player(0).monsters().isEmpty());
        assertTrue(d.e.state().player(1).monsters().isEmpty());
        assertEquals(a - 300, d.lp(0), "Kuriboh revient ; le Xyz va dans l'Extra Deck");
        assertEquals(b - 600, d.lp(1), "le Jeton ne revient pas en main");
    }

    @Test
    void alexandraQueenRefusesOtherMaterials() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Morpho Butterspy", 0), b = d.monster("Celtic Guardian", 0);
        assertFalse(tryProcedure(d, 0, extra(d, "Photon Alexandra Queen", 0), a, b));
    }

    @Test
    void duckFighterFromHandTributesTokens() {
        RealDuel d = turn(3);
        CardInstance duck = d.hand("Duck Fighter", 0);
        assertFalse(d.canUse(0, duck), "aucun Jeton");
        CardInstance t = token(d, 0);
        token(d, 0);
        d.activate(0, duck);
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(d.submit(0, new Action.Select(q.candidates())).accepted(), "un Jeton de trop");
        pay(d, 0, duck, t);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, duck));
        assertEquals(1, LtgyABeastTest.tokens(d, 0));
    }

    @Test
    void duckFighterFromGraveyardSharesOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance first = d.grave("Duck Fighter", 0), second = d.hand("Duck Fighter", 0);
        CardInstance t = token(d, 0);
        token(d, 0);
        pay(d, 0, first, t);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, first));
        assertFalse(d.canUse(0, second), "une fois par tour, main ou Cimetière");
    }

    @Test
    void memoryLossNegatesAndTurnsToDefense() {
        RealDuel d = turn(3);
        CardInstance fish = d.monster("Starfish", 0), loss = d.setCard("Memory Loss", 1);
        d.activate(0, fish);
        d.windowFor(1);
        d.activate(1, loss);
        d.settle();
        assertEquals(3, d.e.effectiveLevel(now(d, fish)), "effet annulé");
        assertEquals(DEF, now(d, fish).position());
    }

    @Test
    void memoryLossNeedsAttackPosition() {
        RealDuel d = turn(3);
        CardInstance fish = d.monster("Starfish", 0, DEF), loss = d.setCard("Memory Loss", 1);
        d.activate(0, fish);
        d.windowFor(1);
        assertFalse(d.canUse(1, loss));
    }

    @Test
    void starfishRaisesAllStarfishLevels() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Starfish", 0), b = d.monster("Starfish", 0), other = d.monster("Starfish", 1);
        d.activate(0, a);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(now(d, a)));
        assertEquals(4, d.e.effectiveLevel(now(d, b)));
        assertEquals(3, d.e.effectiveLevel(now(d, other)));
        assertFalse(d.canUse(0, a));
        d.activate(0, b);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, a)));
    }

    @Test
    void caligoSpecialSummonsOncePerTurnWithADarkMonster() {
        RealDuel d = turn(3);
        CardInstance a = d.hand("Caligo Claw Crow", 0), b = d.hand("Caligo Claw Crow", 0);
        assertFalse(tryProcedure(d, 0, a), "aucun monstre TÉNÈBRES");
        d.monster("Dark Magician", 0);
        procedure(d, 0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(tryProcedure(d, 0, b), "une fois par tour");
    }

    @Test
    void ganbaraSummonsAnotherFromHandOrGraveyard() {
        RealDuel d = turn(3);
        CardInstance first = d.hand("Ganbara Lancer", 0), other = d.grave("Ganbara Lancer", 0);
        CardInstance t = d.monster("Kuriboh", 0);
        normal(d, 0, first, t);
        TdgsKit.fire(d, first);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(DEF, now(d, other).position());
    }

    @Test
    void magicalUndertakerRevivesLowSpellcaster() {
        RealDuel d = turn(3);
        CardInstance u = d.monster("Magical Undertaker", 0, DOWN);
        CardInstance good = d.grave("Skilled Dark Magician", 0), tooBig = d.grave("Dark Magician", 0);
        d.ok(0, new Action.FlipSummon(u.uid));
        d.toTrigger(u);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.optional());
        assertEquals(java.util.List.of(good.uid), t.trigger().targetCandidates());
        TdgsKit.fire(d, u, good);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, good));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tooBig));
    }

    @Test
    void fiveBrothersGainsThenBurnsWhenOpponentSendsIt() {
        RealDuel d = turn(3);
        field(d, "Aerial Recharge", 0);
        CardInstance five = d.setCard("Five Brothers Explosion", 0);
        int lp = d.lp(0);
        d.activate(0, five);
        d.settle();
        assertEquals(lp + 1000, d.lp(0), "elle-même comprise");
        d.grave("Messenger of Peace", 0);
        d.endTurn();
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        int opp = d.lp(1);
        d.activate(1, mst, five);
        d.settle();
        assertEquals(opp - 1500, d.lp(1), "Five Brothers, Messenger of Peace et Aerial Recharge (envoyée faute de combustible)");
    }

    @Test
    void fiveBrothersSilentWhenFaceDownOrOwnEffect() {
        RealDuel d = turn(3);
        CardInstance five = d.setCard("Five Brothers Explosion", 0);
        CardInstance mine = d.hand("Mystical Space Typhoon", 0);
        int opp = d.lp(1);
        d.activate(0, mine, five);
        d.settle();
        assertEquals(opp, d.lp(1));
    }
}
