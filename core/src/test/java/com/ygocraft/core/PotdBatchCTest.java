package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PotdBatchATest.*;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.extra;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE;
import static org.junit.jupiter.api.Assertions.*;

/** POTD, lot B : Aliens, Compteurs A, Neo-Spacians, Fusions contact de Neos. */
class PotdBatchCTest {

    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals(EffectContext.A_COUNTER)).mapToInt(m -> m.value()).sum();
    }

    /** Pose des Compteurs A sur ce monstre avec Cosmic Horror Gangi'el, un par tour de son contrôleur ; ici : 1. */
    private static void mark(RealDuel d, int p, CardInstance target) {
        CardInstance g = d.monster("Cosmic Horror Gangi'el", p);
        d.activate(p, g);
        answer(d, "ygocraft.select.a_counter", target.uid);
        d.settle();
        assertEquals(1, counters(d, target));
        d.e.state().moveCard(g, ZoneType.GRAVEYARD, p, -1);
    }

    @Test
    void alienGreyPlacesACounterThenDrawsWhenDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance grey = d.monster("Alien Grey", 0, FACE_DOWN_DEFENSE), atk = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        int hand = d.handSize(0);
        attack(d, 1, atk, grey);
        d.settle();
        assertEquals(1, counters(d, atk));
        assertEquals(ZoneType.GRAVEYARD, zone(d, grey));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void aCountersWeakenAgainstAliensOnly() {
        RealDuel d = new RealDuel();
        CardInstance big = d.monster("Summoned Skull", 1), hunter = d.monster("Alien Hunter", 0), beaver = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        mark(d, 0, big);
        d.toBattle(3);
        assertEquals(2500, d.atk(big));
        attack(d, 0, hunter, big);
        d.settle();
        assertEquals(8000 - (2200 - 1600), d.lp(0));
        attack(d, 0, beaver, big);
        d.settle();
        assertEquals(8000 - 600 - 1300, d.lp(0), "pas un Alien");
    }

    @Test
    void alienSkullTakesAnOpposingMonstersPlace() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.hand("Alien Skull", 0), av = d.monster("Elemental HERO Avian", 1), four = d.monster("Beaver Warrior", 1);
        CardInstance other = d.hand("Beaver Warrior", 0), skull2 = d.hand("Alien Skull", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(procedure(d, 0, skull, four).accepted());
        assertTrue(procedure(d, 0, skull, av).accepted());
        d.settle();
        assertEquals(1, d.e.state().card(skull.uid).controller());
        assertEquals(1, counters(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, av));
        assertFalse(d.submit(0, new Action.NormalSummon(other.uid, List.of())).accepted());
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(d.submit(0, new Action.NormalSummon(skull2.uid, List.of())).accepted(), "aussi Invocable Normalement");
        d.settle();
        assertEquals(0, counters(d, skull2));
    }

    @Test
    void alienHunterAttacksAgainAfterAMarkedMonster() {
        RealDuel d = new RealDuel();
        CardInstance hunter = d.monster("Alien Hunter", 0), av = d.monster("Elemental HERO Avian", 1);
        d.advanceTo(3, Phase.MAIN1);
        mark(d, 0, av);
        d.toBattle(3);
        attack(d, 0, hunter, av);
        d.settle();
        attack(d, 0, hunter, null);
        d.settle();
        assertEquals(8000 - (1600 - 700) - 1600, d.lp(1));
        assertTrue(attackRefused(d, 0, hunter, null));
    }

    @Test
    void alienWarriorMarksItsKiller() {
        RealDuel d = new RealDuel();
        CardInstance w = d.monster("Alien Warrior", 0), big = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, big, w);
        d.settle();
        assertEquals(2, counters(d, big));
    }

    @Test
    void alienMotherAdoptsHerVictimsUntilSheLeaves() {
        RealDuel d = new RealDuel();
        CardInstance mother = d.monster("Alien Mother", 0), av = d.monster("Elemental HERO Avian", 1);
        d.advanceTo(3, Phase.MAIN1);
        mark(d, 0, av);
        d.toBattle(3);
        attack(d, 0, mother, av);
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, av));
        assertEquals(0, d.e.state().card(av.uid).controller());
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Tribute to the Doomed", 1), mother);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, av));
    }

    @Test
    void gangielNeedsOneTributeOwnedByTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance g = d.hand("Cosmic Horror Gangi'el", 0), mine = d.monster("Beaver Warrior", 0), theirs = d.monster("Elemental HERO Avian", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(g.uid, List.of(mine.uid))).accepted());
        d.activate(0, d.hand("Change of Heart", 0), theirs);
        d.settle();
        assertFalse(d.submit(0, new Action.SetMonster(g.uid, List.of(theirs.uid))).accepted(), "pas la Pose");
        d.ok(0, new Action.NormalSummon(g.uid, List.of(theirs.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
    }

    @Test
    void muusikiReplacesTheNormalDraw() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Flying Saucer Muusik'i", 0), alien = d.deck("Alien Hunter", 0);
        d.toTrigger(m);
        int hand = d.handSize(0);
        fire(d, m, "saucer");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, alien));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void brainwashingBeamLastsAsLongAsTheCounters() {
        RealDuel d = new RealDuel();
        CardInstance beam = d.setCard("Brainwashing Beam", 0), big = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, beam));
        mark(d, 0, big);
        d.activate(0, beam, big);
        d.settle();
        assertEquals(0, d.e.state().card(big.uid).controller());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, beam));
        assertEquals(1, d.e.state().card(big.uid).controller());
    }

    @Test
    void aquaDolphinDestroysAWeakerMonsterOrHurts() {
        for (boolean strong : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance dol = d.monster("Neo-Spacian Aqua Dolphin", 0);
            if (strong) d.monster("Summoned Skull", 0);
            CardInstance av = d.hand("Elemental HERO Avian", 1);
            d.hand("Dark Hole", 1);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, dol);
            answer(d, "ygocraft.select.dolphin", av.uid);
            d.settle();
            assertEquals(strong ? ZoneType.GRAVEYARD : ZoneType.HAND, zone(d, av));
            assertEquals(strong ? 7500 : 8000, d.lp(1));
            assertEquals(strong ? 8000 : 7500, d.lp(0));
            assertFalse(d.canUse(0, dol));
        }
    }

    @Test
    void chrysalisDolphinNeedsNeoSpace() {
        RealDuel d = new RealDuel();
        CardInstance c = d.monster("Chrysalis Dolphin", 0), aqua = d.deck("Neo-Spacian Aqua Dolphin", 0), space = d.hand("Neo Space", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, c));
        d.activate(0, space);
        d.settle();
        d.activate(0, c);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, aqua));
    }

    @Test
    void contactSummonsTheMonsterNamedByTheChrysalis() {
        RealDuel d = new RealDuel();
        CardInstance contact = d.hand("Contact", 0), aqua = d.deck("Neo-Spacian Aqua Dolphin", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, contact));
        CardInstance c = d.monster("Chrysalis Dolphin", 0);
        d.activate(0, contact);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, aqua));
    }

    private static CardInstance neos(RealDuel d, String fusion, String partner) {
        CardInstance f = extra(d, fusion, 0), n = d.monster("Elemental HERO Neos", 0), x = d.monster(partner, 0), other = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(procedure(d, 0, f, n, other).accepted());
        assertTrue(procedure(d, 0, f, n, x).accepted());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Elemental HERO Neos")).size());
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals(partner)).size());
        return f;
    }

    @Test
    void aquaNeosDestroysARandomCardAndGoesHome() {
        RealDuel d = new RealDuel();
        CardInstance f = neos(d, "Elemental HERO Aqua Neos", "Neo-Spacian Aqua Dolphin");
        int hand = d.handSize(1);
        d.activate(0, f);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
        assertFalse(d.canUse(0, f));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, f));
    }

    @Test
    void flareNeosCountsAllSpellsAndTrapsAndMayStayUnderNeoSpace() {
        RealDuel d = new RealDuel();
        CardInstance f = neos(d, "Elemental HERO Flare Neos", "Neo-Spacian Flare Scarab");
        d.setCard("Trap Hole", 1);
        CardInstance space = d.hand("Neo Space", 0);
        assertEquals(2900, d.atk(f));
        d.activate(0, space);
        d.settle();
        assertEquals(2500 + 800 + 500, d.atk(f));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f), "facultatif sous Neo Space");
        d.toTrigger(f);
        fire(d, f, "neos_may_return");
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, f));
    }

    @Test
    void darkNeosNegatesOneMonsterWhileItStays() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Machine King Prototype", 1);
        d.monster("Mechanical Snail", 1);
        CardInstance f = neos(d, "Elemental HERO Dark Neos", "Neo-Spacian Dark Panther");
        int before = d.atk(king);
        d.activate(0, f, king);
        d.settle();
        assertEquals(before - 100, d.atk(king));
        assertFalse(d.canUse(0, f), "vise déjà un monstre");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, f));
        assertEquals(before, d.atk(king));
    }
}
