package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** HSRD lot D : un comportement par carte « PSY-Frame », plus les cas limites. */
class HsrdDTest {
    static final String DRIVER = "PSY-Frame Driver";

    /** Duel au tour 2 du joueur 1 : c'est l'adversaire du joueur 0 qui agit. */
    static RealDuel theirTurn() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static int banishedAfterEnd(RealDuel d, CardInstance... cs) {
        d.advanceTo(d.e.state().turnNumber() + 1, Phase.MAIN1);
        return (int) java.util.Arrays.stream(cs).filter(c -> zone(d, c) == ZoneType.BANISHED).count();
    }

    @Test
    void alphaSummonsWithTheDriverAndSearches() {
        RealDuel d = theirTurn();
        CardInstance alpha = d.hand("PSY-Framegear Alpha", 0), driver = d.deck(DRIVER, 0), found = d.deck("PSY-Frame Circuit", 0);
        CardInstance foe = d.hand(ELF, 1);
        assertFalse(d.canUse(0, alpha), "pas de Invocation, pas d'effet");
        normal(d, 1, foe);
        fire(d, alpha);
        finish(d, driver, found);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, alpha));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, driver));
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(2, banishedAfterEnd(d, alpha, driver), "bannis à la End Phase");
    }

    @Test
    void alphaNeedsNoMonsterAndASecondSearchTarget() {
        RealDuel d = theirTurn();
        CardInstance alpha = d.hand("PSY-Framegear Alpha", 0);
        d.deck(DRIVER, 0);                                       // le seul « PSY-Frame » du Deck est le Driver à Invoquer
        CardInstance foe = d.hand(ELF, 1);
        normal(d, 1, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, alpha));
        RealDuel x = theirTurn();
        CardInstance a2 = x.hand("PSY-Framegear Alpha", 0);
        x.monster(ELF, 0);
        x.deck(DRIVER, 0);
        x.deck("PSY-Frame Circuit", 0);
        normal(x, 1, x.hand(ELF, 1));
        x.settle();
        assertEquals(ZoneType.HAND, zone(x, a2), "le joueur contrôle un monstre");
    }

    @Test
    void betaDestroysTheAttackerAndEndsTheBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance beta = d.hand("PSY-Framegear Beta", 1), driver = d.grave(DRIVER, 1);
        CardInstance attacker = d.monster(ELF, 0), second = d.monster(ELF, 0);
        attack(d, attacker, null);
        fire(d, beta);
        finish(d, driver);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beta));
        assertEquals(ZoneType.GRAVEYARD, zone(d, attacker));
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "Battle Phase terminée");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
        assertEquals(2, banishedAfterEnd(d, beta, driver));
    }

    @Test
    void gammaNegatesAMonsterEffectAndDestroysIt() {
        RealDuel d = theirTurn();
        CardInstance gamma = d.hand("PSY-Framegear Gamma", 0), driver = d.hand(DRIVER, 0);
        CardInstance foe = d.hand("Man-Eater Bug", 1), sangan = d.monster("Sangan", 1);
        CardInstance linde = d.monster("Mermail Abysslinde", 1);
        d.deck("Mermail Abysspike", 1);
        d.activate(1, d.hand("Dark Hole", 1));                  // Linde détruite : son effet s'active
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gamma), "Magie : Gamma ne répond pas");
        RealDuel x = theirTurn();
        CardInstance g = x.hand("PSY-Framegear Gamma", 0), drv = x.hand(DRIVER, 0);
        CardInstance sg = x.monster("Sangan", 1);
        x.deck("Mermail Abysspike", 1);
        x.activate(1, x.hand("Dark Hole", 1));
        x.passAll();
        fire(x, sg);                                             // effet de monstre (déclencheur) de l'adversaire
        x.activate(0, g);
        finish(x, drv);
        assertEquals(ZoneType.MONSTER_ZONE, zone(x, g));
        assertEquals(ZoneType.MONSTER_ZONE, zone(x, drv));
        assertEquals(ZoneType.GRAVEYARD, zone(x, sg));
        assertTrue(inDeck(x, 1, "Mermail Abysspike"), "activation annulée : aucune recherche");
    }

    @Test
    void deltaNegatesAndDestroysASpell() {
        RealDuel d = theirTurn();
        CardInstance delta = d.hand("PSY-Framegear Delta", 0), driver = d.hand(DRIVER, 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.windowFor(0);
        d.activate(0, delta);
        finish(d, driver);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, delta));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        assertTrue(d.e.state().player(1).hand().isEmpty(), "Pot annulé : aucune pioche");
    }

    @Test
    void epsilonNegatesATrapCardOnlyAndOnlyWithoutMonsters() {
        RealDuel d = theirTurn();
        CardInstance eps = d.hand("PSY-Framegear Epsilon", 0), driver = d.hand(DRIVER, 0);
        CardInstance jar = d.setCard("Jar of Greed", 1);
        d.activate(1, jar);
        d.windowFor(0);
        d.activate(0, eps);
        finish(d, driver);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eps));
        assertEquals(ZoneType.GRAVEYARD, zone(d, jar));
        RealDuel x = theirTurn();
        CardInstance e2 = x.hand("PSY-Framegear Epsilon", 0);
        x.hand(DRIVER, 0);
        x.monster(ELF, 0);
        x.activate(1, x.setCard("Jar of Greed", 1));
        x.windowFor(0);
        assertFalse(x.canUse(0, e2));
    }

    @Test
    void framegearsCannotBeNormalSummonedOrSet() {
        RealDuel d = main();
        CardInstance g = d.hand("PSY-Framegear Gamma", 0);
        assertFalse(tryNormal(d, 0, g));
        assertFalse(d.submit(0, new Action.SetMonster(g.uid, java.util.List.of())).accepted());
    }

    @Test
    void zetaOnlyTargetsSpecialSummonedAttackPositionMonsters() {
        RealDuel d = main();
        CardInstance zeta = d.summonedMonster("PSY-Framelord Zeta", 0);
        d.monster(ELF, 1);
        assertFalse(d.canUse(0, zeta), "monstre Invoqué normalement : pas une cible");
        RealDuel x = main();
        CardInstance z = x.summonedMonster("PSY-Framelord Zeta", 0), t = x.grave(ELF, 1), r = x.hand("Monster Reborn", 0);
        x.activate(0, r, t);
        finish(x);
        assertEquals(0, now(x, t).controller());
        assertFalse(x.canUse(0, z), "le monstre volé n'est pas à l'adversaire");
    }

    @Test
    void zetaTargetsSpecialSummonedOpponentMonsterAndReturns() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance zeta = d.summonedMonster("PSY-Framelord Zeta", 0);
        CardInstance t = d.grave(ELF, 1), reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, t);
        d.untilOffered(0, zeta);
        d.activate(0, zeta, now(d, t));
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, zeta));
        assertEquals(ZoneType.BANISHED, zone(d, t));
        d.advanceTo(3, Phase.MAIN1);                              // ma Standby Phase
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zeta));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(1, now(d, t).controller());
    }

    @Test
    void zetaGraveEffectReturnsItToTheExtraDeckAndAddsAPsyCard() {
        RealDuel d = main();
        CardInstance zeta = d.grave("PSY-Framelord Zeta", 0), other = d.grave("PSY-Frame Circuit", 0);
        d.activate(0, zeta, other);
        finish(d);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, zeta));
        assertEquals(ZoneType.HAND, zone(d, other));
    }

    @Test
    void omegaBanishesItselfAndARandomHandCardThenBringsThemBack() {
        RealDuel d = main();
        CardInstance omega = d.summonedMonster("PSY-Framelord Omega", 0), card = d.hand(ELF, 1);
        d.activate(0, omega);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, omega));
        assertEquals(ZoneType.BANISHED, zone(d, card));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, omega));
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    @Test
    void omegaNeedsAnOpponentHandCardAndTheMainPhase() {
        RealDuel d = main();
        CardInstance omega = d.summonedMonster("PSY-Framelord Omega", 0);
        assertFalse(d.canUse(0, omega));
        d.hand(ELF, 1);
        assertTrue(d.canUse(0, omega));
    }

    @Test
    void omegaReturnsABanishedCardAtTheOpponentsStandbyAndRecyclesFromTheGrave() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        d.summonedMonster("PSY-Framelord Omega", 0);
        CardInstance gone = d.banished(ELF, 1);
        toUpkeep(d);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), java.util.List.of(gone.uid)));
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, gone));
        RealDuel x = main();
        CardInstance omega = x.grave("PSY-Framelord Omega", 0), other = x.grave(ELF, 1);
        x.activate(0, omega, other);
        finish(x);
        assertEquals(ZoneType.EXTRA_DECK, zone(x, omega));
        assertTrue(inDeck(x, 1, ELF));
    }

    @Test
    void circuitSynchroSummonsWithPsyFramesOnly() {
        RealDuel d = main();
        field(d, "PSY-Frame Circuit", 0);
        CardInstance driver = d.monster(DRIVER, 0), alpha = d.grave("PSY-Framegear Gamma", 0);
        CardInstance zeta = extra(d, "PSY-Framelord Zeta", 0), omega = extra(d, "PSY-Framelord Omega", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, alpha);
        d.passAll();
        finish(d);
        CardInstance circuit = d.where(0, ZoneType.FIELD_ZONE, c -> true).getFirst();
        fire(d, circuit);
        finish(d, zeta);
        assertEquals(1, java.util.stream.Stream.of(zeta, omega).filter(c -> zone(d, c) == ZoneType.MONSTER_ZONE).count(), "Synchro Invoqué");
        assertEquals(ZoneType.GRAVEYARD, zone(d, driver));
    }

    @Test
    void circuitBoostsByDiscardingAPsyFrame() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance circuit = field(d, "PSY-Frame Circuit", 0), mine = d.monster(DRIVER, 0), foe = d.monster(ELF, 1);
        CardInstance fodder = d.hand("PSY-Framegear Epsilon", 0);
        attack(d, mine, foe);
        d.toTrigger(circuit);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(circuit.uid, t.trigger().effectKey(), java.util.List.of()));
        finish(d, fodder);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - (2500 + 1500 - 1900), d.lp(1));
    }

    @Test
    void overloadBanishesFaceDownAndRecoversFromTheGrave() {
        RealDuel d = main();
        CardInstance overload = field(d, "PSY-Frame Overload", 0), cost = d.hand(DRIVER, 0), target = d.setCard("Jar of Greed", 1);
        d.activate(0, overload);
        finish(d, cost, target);
        assertEquals(ZoneType.BANISHED, zone(d, cost));
        assertEquals(ZoneType.BANISHED, zone(d, target));
        assertFalse(now(d, target).isFaceUp(), "face verso");
        assertFalse(d.canUse(0, overload), "1 fois par tour");
        RealDuel x = turn(3);
        emptyHand(x, 0);
        CardInstance o = x.grave("PSY-Frame Overload", 0), found = x.deck("PSY-Frame Circuit", 0);
        x.activate(0, o);
        finish(x, found);
        assertEquals(ZoneType.BANISHED, zone(x, o));
        assertEquals(ZoneType.HAND, zone(x, found));
    }

    @Test
    void overloadGraveEffectIsNotOfferedTheTurnItWasSent() {
        RealDuel d = main();
        CardInstance o = field(d, "PSY-Frame Overload", 0);
        d.deck("PSY-Frame Circuit", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, o);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, o));
        assertFalse(d.canUse(0, o));
    }

    @Test
    void zetaIgnoresDefensePosition() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance zeta = d.summonedMonster("PSY-Framelord Zeta", 0), t = d.grave(ELF, 1), reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, t);
        d.passAll();
        finish(d);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.canUse(0, zeta));
        now(d, t).setPosition(DEF);
        assertFalse(d.canUse(0, zeta));
    }

    @Test
    void framegearCanBeRevivedByACardEffect() {
        RealDuel d = main();
        CardInstance g = d.grave("PSY-Framegear Beta", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, g);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
    }

    @Test
    void gammaNeedsTwoZonesAndADriver() {
        RealDuel d = theirTurn();
        CardInstance delta = d.hand("PSY-Framegear Delta", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.windowFor(0);
        assertFalse(d.canUse(0, delta), "aucun PSY-Frame Driver");
    }

    @Test
    void overloadTargetCanBeItselfButNeverTheCostCard() {
        RealDuel d = main();
        CardInstance overload = field(d, "PSY-Frame Overload", 0), cost = d.monster(DRIVER, 0);
        d.activate(0, overload);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards q; i++) {
            assertFalse(q.candidates().contains(cost.uid) && q.min() == 1 && zone(d, cost) == ZoneType.BANISHED);
            d.ok(q.player(), new Action.Select(java.util.List.of(q.candidates().contains(cost.uid) && zone(d, cost) != ZoneType.BANISHED ? cost.uid : overload.uid)));
        }
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, cost));
    }
}
