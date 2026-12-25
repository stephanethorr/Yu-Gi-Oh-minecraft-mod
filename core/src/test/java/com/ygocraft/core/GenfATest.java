package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** GENF lot A : Wind-Up, Crashbug, Gobelins. */
class GenfATest {
    private static final String WOLF = "Gene-Warped Warwolf";

    private static RealDuel main() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        return d;
    }

    private static void direct(RealDuel d, CardInstance a) { attack(d, a, null); d.settle(); }

    private static CardInstance xyz(RealDuel d, String name, CardInstance... mats) {
        CardInstance x = extra(d, name, 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, java.util.Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        d.ok(0, new Action.Select(java.util.List.of(0)));
        d.settle();
        return now(d, x);
    }

    @Test
    void goblindberghSummonsFromHandThenTurnsToDefense() {
        RealDuel d = main();
        CardInstance g = d.hand("Goblindbergh", 0), w = d.hand(WOLF, 0), big = d.hand("Summoned Skull", 0);
        normal(d, 0, g);
        fire(d, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w));
        assertEquals(ZoneType.HAND, zone(d, big));
        assertFalse(now(d, g).position().isAttack());
    }

    @Test
    void goblindberghCanBeDeclinedAndIsNotOfferedWithoutMonster() {
        RealDuel d = main();
        CardInstance g = d.hand("Goblindbergh", 0);
        normal(d, 0, g);
        d.settle();
        assertTrue(now(d, g).position().isAttack());
    }

    @Test
    void crashbugsSummonEachOtherOnlyWithTheThirdOnTheField() {
        for (String[] c : new String[][]{{"Crashbug X", "Crashbug Z", "Crashbug Y"}, {"Crashbug Y", "Crashbug X", "Crashbug Z"},
                {"Crashbug Z", "Crashbug Y", "Crashbug X"}}) {
            RealDuel d = main();
            d.monster(c[2], 0);
            CardInstance called = onDeck(d, c[1], 0), bug = d.hand(c[0], 0);
            normal(d, 0, bug);
            fire(d, bug);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, called), c[0]);
            RealDuel without = main();
            CardInstance other = onDeck(without, c[1], 0), alone = without.hand(c[0], 0);
            normal(without, 0, alone);
            without.settle();
            assertEquals(ZoneType.DECK, zone(without, other), c[0]);
        }
    }

    @Test
    void superCrashbugNeedsTheThreeBugsComesInDefenseAndSwapsStats() {
        RealDuel d = main();
        CardInstance s = d.hand("Super Crashbug", 0);
        d.grave("Crashbug X", 0);
        d.grave("Crashbug Y", 0);
        assertFalse(tryNormal(d, 0, s));
        assertFalse(tryProcedure(d, 0, s));
        CardInstance z = d.grave("Crashbug Z", 0);
        CardInstance mine = d.monster(WOLF, 0), theirs = d.monster(WOLF, 1, DEF);
        procedure(d, 0, s);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertFalse(now(d, s).position().isAttack());
        assertEquals(ZoneType.BANISHED, zone(d, z));
        assertEquals(100, d.atk(mine), "ATK et DEF échangées en Attaque");
        assertEquals(2000, d.e.effectiveDef(now(d, mine)));
        assertEquals(2000, d.atk(theirs), "pas en Défense");
    }

    @Test
    void geargianoRevivesALevelFourMachineWithEffectsNegated() {
        RealDuel d = main();
        CardInstance g = d.monster("Geargiano", 0), m = d.grave("Wind-Up Soldier", 0), machine = d.grave("Jinzo", 0);
        CardInstance four = d.grave("Green Gadget", 0);
        assertFalse(d.offer(0, g).orElseThrow().targetCandidates().contains(machine.uid));
        assertFalse(d.offer(0, g).orElseThrow().targetCandidates().contains(m.uid), "Guerrier");
        CardInstance red = onDeck(d, "Red Gadget", 0);
        d.activate(0, g, four);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, four));
        assertEquals(ZoneType.DECK, zone(d, red), "effets annulés : pas de recherche");
    }

    @Test
    void drillBarnacleGains1000PerDirectHit() {
        RealDuel d = main();
        CardInstance b = d.monster("Drill Barnacle", 0);
        d.monster(WOLF, 1);
        direct(d, b);
        assertEquals(7700, d.lp(1));
        assertEquals(1300, d.atk(b));
    }

    @Test
    void absoluteCrusaderTributesItselfForABigSpecialSummon() {
        RealDuel d = main();
        CardInstance crusader = d.monster("Absolute Crusader", 0);
        CardInstance g = d.hand("Goblindbergh", 0), small = d.hand(WOLF, 0);
        normal(d, 0, g);
        fire(d, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, crusader), "Niveau 4 : rien");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        CardInstance bug = d.hand("Super Crashbug", 0);
        d.grave("Crashbug X", 0);
        d.grave("Crashbug Y", 0);
        d.grave("Crashbug Z", 0);
        procedure(d, 0, bug);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, crusader), "Niveau 4 : Super Crashbug est de Niveau 4");
        CardInstance revived = d.grave("Summoned Skull", 1), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, revived);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, crusader));
        assertEquals(ZoneType.GRAVEYARD, zone(d, revived));
    }

    @Test
    void achachaArcherShootsOnNormalSummon() {
        RealDuel d = main();
        normal(d, 0, d.hand("Achacha Archer", 0));
        d.settle();
        assertEquals(7500, d.lp(1));
    }

    @Test
    void soldierAndDogBoostOnceUntilTheEndPhase() {
        for (var c : new Object[][]{{"Wind-Up Soldier", 1, 2200}, {"Wind-Up Dog", 2, 1800}}) {
            RealDuel d = main();
            CardInstance m = d.monster((String) c[0], 0);
            int level = d.e.effectiveLevel(m);
            d.activate(0, m);
            d.settle();
            assertEquals(level + (int) c[1], d.e.effectiveLevel(now(d, m)));
            assertEquals((int) c[2], d.atk(m));
            d.assertNeverOffered(0, m);
            d.endTurn();
            assertEquals(level, d.e.effectiveLevel(now(d, m)));
            d.endTurn();
            d.assertNeverOffered(0, m);
        }
    }

    @Test
    void magicianRecruitsWhenAWindUpEffectIsActivated() {
        RealDuel d = main();
        d.monster("Wind-Up Magician", 0);
        CardInstance soldier = d.monster("Wind-Up Soldier", 0), recruit = onDeck(d, "Wind-Up Dog", 0);
        CardInstance self = onDeck(d, "Wind-Up Magician", 0);
        CardInstance magician = onField(d, 0);
        d.activate(0, soldier);
        fire(d, magician);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, recruit));
        assertFalse(now(d, recruit).position().isAttack());
        assertEquals(ZoneType.DECK, zone(d, self));
    }

    private static CardInstance onField(RealDuel d, int p) { return d.onField(p, "Wind-Up Magician"); }

    @Test
    void jugglerDestroysTheMonsterItBattled() {
        RealDuel d = main();
        CardInstance j = d.monster("Wind-Up Juggler", 0), wall = d.monster("Giant Soldier of Stone", 1, DEF);
        attack(d, j, wall);
        fire(d, j);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void snailBouncesASetCard() {
        RealDuel d = main();
        CardInstance snail = d.monster("Wind-Up Snail", 0), trap = d.setCard("Mirror Force", 1), up = d.monster(WOLF, 1);
        assertFalse(d.offer(0, snail).orElseThrow().targetCandidates().contains(up.uid));
        d.activate(0, snail, trap);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, trap));
        d.assertNeverOffered(0, snail);
    }

    @Test
    void zenmaisterGainsAtkAndFlipsAFriendForTheEndPhase() {
        RealDuel d = main();
        CardInstance z = xyz(d, "Wind-Up Zenmaister", d.monster(WOLF, 0), d.monster(WOLF, 0));
        assertEquals(2500, d.atk(z));
        CardInstance friend = d.monster(WOLF, 0);
        d.activate(0, z, friend);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) d.choose(d.e.state().card(z.uid).overlayUnits().getFirst());
        d.settle();
        assertFalse(now(d, friend).isFaceUp());
        assertEquals(2200, d.atk(z));
        d.assertNeverOffered(0, z);
        d.endTurn();
        assertTrue(now(d, friend).position().isAttack() && now(d, friend).isFaceUp());
    }

    @Test
    void crashbugRoadLetsBothPlayersSummonSameLevel() {
        RealDuel d = main();
        emptyHand(d, 1);
        d.monster(WOLF, 0);
        d.monster("Wind-Up Dog", 1);
        CardInstance road = d.hand("Crashbug Road", 0), mine = d.hand(WOLF, 0), wrong = d.hand("Wind-Up Dog", 0);
        CardInstance theirs = d.hand("Wind-Up Dog", 1);
        d.activate(0, road);
        TdgsKitA.answer(d, mine, theirs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertEquals(ZoneType.HAND, zone(d, wrong));
    }

    @Test
    void legendaryKeyTurnsYourWindUpsFaceDown() {
        RealDuel d = main();
        CardInstance key = d.hand("Legendary Wind-Up Key", 0);
        assertFalse(d.canUse(0, key));
        CardInstance w = d.monster("Wind-Up Soldier", 0), other = d.monster(WOLF, 0), foe = d.monster("Wind-Up Dog", 1);
        d.activate(0, key);
        d.settle();
        assertFalse(now(d, w).isFaceUp());
        assertTrue(now(d, other).isFaceUp() && now(d, foe).isFaceUp());
    }

    @Test
    void factorySearchesOncePerTurnWhenAWindUpActivates() {
        RealDuel d = main();
        CardInstance factory = field(d, "Wind-Up Factory", 0);
        CardInstance soldier = d.monster("Wind-Up Soldier", 0), dog = d.monster("Wind-Up Dog", 0);
        CardInstance found = onDeck(d, "Wind-Up Snail", 0);
        d.activate(0, soldier);
        fire(d, factory);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        CardInstance second = onDeck(d, "Wind-Up Kitten", 0);
        d.activate(0, dog);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, second));
    }

    @Test
    void peekingGoblinReordersTheOpponentsTopThree() {
        RealDuel d = main();
        var deck = d.e.state().player(1).deck();
        CardInstance a = deck.get(0), b = deck.get(1), c = deck.get(2);
        CardInstance goblin = d.hand("Peeking Goblin", 0);
        d.activate(0, goblin);
        d.passThenPick(a, c);
        assertEquals(c.uid, d.e.state().player(1).deck().get(0).uid);
        assertEquals(b.uid, d.e.state().player(1).deck().get(1).uid);
        var after = d.e.state().player(1).deck();
        assertEquals(a.data.id(), after.getLast().data.id());
    }

    @Test
    void overwindDoublesAndReturnsAtTheEndPhase() {
        RealDuel d = main();
        CardInstance w = d.monster("Wind-Up Soldier", 0);
        CardInstance o = d.setCard("Overwind", 0), second = d.setCard("Overwind", 0);
        d.activate(0, o, w);
        d.settle();
        assertEquals(3600, d.atk(w));
        assertEquals(2400, d.e.effectiveDef(now(d, w)));
        assertFalse(d.canUse(0, second));
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, w));
    }

    @Test
    void oniGamiComboDetachesEverythingForTwoAttacks() {
        RealDuel d = main();
        CardInstance z = xyz(d, "Wind-Up Zenmaister", d.monster(WOLF, 0), d.monster(WOLF, 0));
        CardInstance combo = d.hand("Oni-Gami Combo", 0);
        d.activate(0, combo, z);
        d.settle();
        assertEquals(0, d.e.state().card(z.uid).overlayUnits().size());
        attack(d, z, null);
        d.settle();
        attack(d, z, null);
        d.settle();
        assertEquals(8000 - 2 * 1900, d.lp(1));
    }

    @Test
    void attentionDestroysEveryOtherLevel() {
        RealDuel d = main();
        CardInstance four = d.monster(WOLF, 1), mineFour = d.monster(WOLF, 0), dog = d.monster("Wind-Up Dog", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance t = d.setCard("Attention!", 0);
        assertFalse(d.offer(0, t).orElseThrow().targetCandidates().contains(skull.uid));
        assertFalse(d.offer(0, t).orElseThrow().targetCandidates().contains(mineFour.uid));
        d.activate(0, t, four);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, four));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mineFour));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dog));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }
}
