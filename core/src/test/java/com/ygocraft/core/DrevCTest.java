package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Revolution lot C : les « Fabled ». */
class DrevCTest {
    static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(d.e.state().card(c.uid)); }

    static RealDuel start(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    @Test
    void ravenDiscardsAnyNumberForLevelsAndAtkUntilEndOfTurn() {
        RealDuel d = start(1);
        CardInstance raven = d.monster("Fabled Raven", 0);
        assertFalse(d.canUse(0, raven), "main vide");
        CardInstance a = d.hand("Beaver Warrior", 0), b = d.hand("Beaver Warrior", 0), c = d.hand("Beaver Warrior", 0);
        d.activate(0, raven);
        pick(d, a, b);
        d.settle();
        assertEquals(2100, d.atk(raven));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, c));
        assertEquals(4, level(d, raven), "Niveau 2 + 2");
        assertFalse(d.canUse(0, raven), "une fois par tour");
        d.endTurn();
        assertEquals(1300, d.atk(raven));
    }

    @Test
    void lurrieReturnsWhenDiscarded() {
        RealDuel d = start(1);
        CardInstance raven = d.monster("Fabled Raven", 0), lurrie = d.hand("Fabled Lurrie", 0);
        d.activate(0, raven);
        pick(d, lurrie);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lurrie));
    }

    @Test
    void lurrieDoesNotReturnWhenSentNotDiscarded() {
        RealDuel d = start(1);
        CardInstance lurrie = d.hand("Fabled Lurrie", 0), soulkius = d.grave("Fabled Soulkius", 0);
        d.hand("Beaver Warrior", 0);
        d.activate(0, soulkius);
        pick(d, lurrie, d.e.state().player(0).hand().get(1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, soulkius));
        assertEquals(ZoneType.GRAVEYARD, zone(d, lurrie));
    }

    @Test
    void soulkiusNeedsTwoCardsOtherThanItself() {
        RealDuel d = start(1);
        CardInstance soulkius = d.grave("Fabled Soulkius", 0);
        d.hand("Fabled Soulkius", 0);
        d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, soulkius));
    }

    @Test
    void grimroSearchesAnotherFabledOnlyWithAFabledOnField() {
        RealDuel d = start(1);
        CardInstance grimro = d.hand("Fabled Grimro", 0), other = onDeck(d, "Fabled Grimro", 0), raven = onDeck(d, "Fabled Raven", 0);
        assertFalse(d.canUse(0, grimro), "aucun Fabled sur le Terrain");
        d.monster("Fabled Lurrie", 0);
        d.activate(0, grimro);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(java.util.List.of(raven.uid), q.candidates(), "jamais un autre Grimro");
        d.ok(0, new Action.Select(q.candidates()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, grimro));
        assertEquals(ZoneType.HAND, zone(d, raven));
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    @Test
    void gallabasDestroysAWeakerFaceUpMonster() {
        RealDuel d = start(1);
        CardInstance gallabas = d.monster("Fabled Gallabas", 0), soft = d.monster("Beaver Warrior", 1),
                wall = d.monster("Mystical Elf", 1), set = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertFalse(d.canUse(0, gallabas), "rien à défausser");
        CardInstance cost = d.hand("Beaver Warrior", 0);
        var offer = d.offer(0, gallabas).orElseThrow();
        assertEquals(java.util.List.of(soft.uid), offer.targetCandidates(), "DEF <= 1500, face recto seulement");
        d.activate(0, gallabas, soft);
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, soft));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
    }

    @Test
    void kushanoReturnsFromTheGraveByDiscardingAnotherFabled() {
        RealDuel d = start(1);
        CardInstance kushano = d.grave("Fabled Kushano", 0);
        d.hand("Fabled Kushano", 0);
        assertFalse(d.canUse(0, kushano), "un autre Kushano ne paie pas");
        CardInstance lurrie = d.hand("Fabled Lurrie", 0);
        d.activate(0, kushano);
        pick(d, lurrie);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, kushano));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lurrie), "défaussée comme coût : elle revient");
    }

    @Test
    void valkyrusDrawsOncePerTurnForAFiend() {
        RealDuel d = start(1);
        CardInstance val = d.monster("Fabled Valkyrus", 0);
        d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, val), "pas de Démon en main");
        CardInstance fiend = d.hand("Fabled Ashenveil", 0);
        d.activate(0, val);
        pick(d, fiend);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fiend));
        assertEquals(2, d.handSize(0));
        d.hand("Fabled Ashenveil", 0);
        assertFalse(d.canUse(0, val));
    }

    @Test
    void urustosBoostsFabledWithTwoCardsOrFewer() {
        RealDuel d = start(1);
        CardInstance urustos = d.monster("Fabled Urustos", 0), lurrie = d.monster("Fabled Lurrie", 0),
                foe = d.monster("Fabled Lurrie", 1), beaver = d.monster("Beaver Warrior", 0);
        d.hand("Beaver Warrior", 0);
        d.hand("Beaver Warrior", 0);
        assertEquals(1900, d.atk(urustos));
        assertEquals(600, d.atk(lurrie));
        assertEquals(200, d.atk(foe));
        assertEquals(1200, d.atk(beaver));
        d.hand("Beaver Warrior", 0);
        assertEquals(200, d.atk(lurrie));
    }

    @Test
    void krusRevivesAnotherLowLevelFabled() {
        RealDuel d = start(1);
        CardInstance raven = d.monster("Fabled Raven", 0), krus = d.hand("Fabled Krus", 0), low = d.grave("Fabled Gallabas", 0);
        d.grave("Fabled Soulkius", 0);
        d.activate(0, raven);
        pick(d, krus);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
        assertEquals(ZoneType.GRAVEYARD, zone(d, krus), "pas lui-même");
    }

    @Test
    void topiDestroysTwoSpellTraps() {
        RealDuel d = start(1);
        CardInstance topi = d.monster("Fabled Topi", 0), shown = d.hand("Fabled Raven", 0),
                a = d.setCard("Mirror Force", 1), b = d.setCard("Jar of Greed", 1);
        d.hand("Beaver Warrior", 1);
        d.hand("Beaver Warrior", 1);
        assertFalse(d.canUse(0, topi), "1 carte d'écart seulement");
        d.hand("Beaver Warrior", 1);
        d.activate(0, topi, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, topi));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.HAND, zone(d, shown));
    }

    @Test
    void miztojiMakesAFabledATuner() {
        RealDuel d = start(1);
        CardInstance miz = d.hand("Fabled Miztoji", 0), raven = d.monster("Fabled Raven", 0), gal = d.monster("Fabled Gallabas", 0);
        assertEquals(java.util.List.of(gal.uid), d.offer(0, miz).orElseThrow().targetCandidates(), "non-Syntoniseur");
        d.activate(0, miz, gal);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, miz));
        extra(d, "Fabled Valkyrus", 0);
        d.monster("Beaver Warrior", 0);
        assertTrue(d.e.synchroOptions(0).stream().anyMatch(o -> o.toString().length() > 0),
                "Gallabas (Niveau 4) devient Syntoniseur : Valkyrus possible");
    }

    @Test
    void leviathanRecoversFabledWhenDestroyedOnTheField() {
        RealDuel d = start(1);
        CardInstance levi = d.monster("Fabled Leviathan", 0), a = d.grave("Fabled Raven", 0), b = d.grave("Fabled Lurrie", 0);
        d.grave("Fabled Valkyrus", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.toTrigger(levi);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(java.util.Set.of(a.uid, b.uid), java.util.Set.copyOf(t.trigger().targetCandidates()), "pas l'Extra Deck");
        PgdBatchDTest.fire(d, levi, "leviathan", a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void dyfTributesItselfToReviveWhatLeftTheHand() {
        RealDuel d = start(1);
        CardInstance dyf = d.monster("Fabled Dyf", 0), raven = d.monster("Fabled Raven", 0), krus = d.hand("Fabled Gallabas", 0);
        d.activate(0, raven);
        pick(d, krus);
        PgdBatchDTest.fire(d, dyf, "dyf", krus);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dyf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, krus));
    }

    @Test
    void ashenveilGainsAtkDuringTheCalculationOnly() {
        RealDuel d = start(3);
        CardInstance ash = d.monster("Fabled Ashenveil", 0), wall = d.monster("Mystical Elf", 1), cost = d.hand("Beaver Warrior", 0);
        attack(d, ash, wall);
        d.untilOffered(0, ash);
        d.activate(0, ash);
        pick(d, cost);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        d.hand("Beaver Warrior", 0);
        d.assertNeverOffered(0, ash);
        d.settle();
        assertEquals(1600, d.atk(ash));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall), "2200 > 2000 DEF : détruit");
    }

    @Test
    void oltroSummonsALevel3Fabled() {
        RealDuel d = start(1);
        CardInstance oltro = d.monster("Fabled Oltro", 0), dyf = d.hand("Fabled Dyf", 0);
        assertFalse(d.canUse(0, oltro), "la seule carte est celle à Invoquer");
        CardInstance cost = d.hand("Beaver Warrior", 0);
        d.activate(0, oltro);
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dyf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertFalse(d.canUse(0, oltro));
    }

    @Test
    void raginDrawsUpToTwoWhenSynchroSummoned() {
        RealDuel d = start(1);
        CardInstance ragin = extra(d, "Fabled Ragin", 0), raven = d.monster("Fabled Raven", 0), gal = d.monster("Fabled Dyf", 0);
        SynchroTest.synchro(d, ragin, raven, gal);
        PgdBatchDTest.fire(d, ragin, "ragin");
        d.settle();
        assertEquals(2, d.handSize(0));
    }

    @Test
    void lurrieReturnsAfterTheHandLimitDiscard() {
        RealDuel d = start(1);
        for (int i = 0; i < 6; i++) d.hand("Beaver Warrior", 0);
        CardInstance lurrie = d.hand("Fabled Lurrie", 0);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.DiscardExcess); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        }
        d.ok(0, new Action.Discard(java.util.List.of(lurrie.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lurrie));
    }
}
