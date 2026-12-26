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

/** Abyss Rising, lot H. */
class AbyrHTest {

    private static RealDuel waterGrave(int n) {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        for (int i = 0; i < n; i++) d.grave("Penguin Soldier", 0);
        return d;
    }

    @Test
    void moulinglaciaNeedsExactlyFiveAndDiscardsTwoThenSkipsBattlePhase() {
        RealDuel d = waterGrave(5);
        CardInstance m = d.hand("Moulinglacia the Elemental Lord", 0);
        int hand = d.handSize(1);
        procedure(d, 0, m);
        d.settle();
        assertEquals(hand - 2, d.handSize(1));
        // quitte le Terrain face recto : la Battle Phase de mon prochain tour est passée
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
        d.advanceTo(4, Phase.MAIN1);
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.DeclareAttack(0, 0)).accepted());
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void moulinglaciaRefusesFourOrSix() {
        for (int n : new int[]{4, 6}) {
            RealDuel d = waterGrave(n);
            CardInstance m = d.hand("Moulinglacia the Elemental Lord", 0);
            assertFalse(tryProcedure(d, 0, m));
            assertFalse(tryNormal(d, 0, m));
        }
    }

    private static int count(RealDuel d, int p, String name) {
        return (int) d.e.state().player(p).monsters().stream().filter(c -> c.data.name().equals(name)).count();
    }

    @Test
    void houseDustonDestroyedByOpponentSummonsEqualNumberOnBothSides() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        CardInstance house = d.monster("House Duston", 0);
        CardInstance a = d.deck("House Duston", 0), b = d.deck("House Duston", 0);
        CardInstance attacker = d.monster("Giant Soldier of Stone", 1);
        attacker.setPosition(ATK);
        attack(d, attacker, house);
        d.passAll();
        fire(d, house);
        d.passAll();
        d.choose(a);
        d.choose(b);
        d.settle();
        assertEquals(1, count(d, 0, "House Duston"));
        assertEquals(1, count(d, 1, "House Duston"));
    }

    @Test
    void houseDustonNotFromOwnEffectAndNotFaceDown() {
        RealDuel d = turn(1);
        CardInstance house = d.monster("House Duston", 0);
        d.deck("House Duston", 0);
        d.deck("House Duston", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, house));
        assertEquals(0, count(d, 1, "House Duston"));

        RealDuel e = turn(2);
        CardInstance set = e.monster("House Duston", 0, DOWN);
        e.deck("House Duston", 0);
        e.deck("House Duston", 0);
        attack(e, e.monster("Giant Soldier of Stone", 1), set);
        e.passAll();
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, set));
        assertEquals(0, count(e, 1, "House Duston"));
    }

    @Test
    void houseDustonNeverPutsTwoRedDustonsOnOneSide() {
        RealDuel d = turn(2);
        CardInstance house = d.monster("House Duston", 0);
        CardInstance r1 = d.deck("Red Duston", 0), r2 = d.deck("Red Duston", 0);
        CardInstance h = d.deck("House Duston", 0), h2 = d.deck("House Duston", 0);
        d.monster("Red Duston", 0);
        attack(d, d.monster("Giant Soldier of Stone", 1), house);
        d.passAll();
        fire(d, house);
        d.passAll();
        var q = untilQuestion(d);
        assertFalse(q.candidates().contains(r1.uid), "Red Duston déjà face recto chez moi");
        d.choose(h);
        assertTrue(untilQuestion(d).candidates().contains(r2.uid), "l'adversaire n'en a pas");
    }

    @Test
    void soltiteProtectsFromOpponentMonsterEffectsOnly() {
        RealDuel d = turn(1);
        CardInstance host = d.monster("Giant Soldier of Stone", 0);
        CardInstance sol = d.monster("Metallizing Parasite - Soltite", 0);
        d.activate(0, sol, "union_equip", host);
        d.passAll();
        assertEquals(host.uid, now(d, sol).equippedToUid());
        d.advanceTo(2, Phase.MAIN1);
        CardInstance man = d.monster("Man-Eater Bug", 1, DOWN);
        d.ok(1, new Action.FlipSummon(man.uid));
        d.passAll();
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(host.uid), "non ciblable par un monstre adverse");
        d.ok(1, new Action.Activate(man.uid, t.trigger().effectKey(), List.of(man.uid)));
        d.passAll();
        d.settle();
        // destruction au combat : l'Union part à la place
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.monster("Summoned Skull", 1);
        attack(d, big, host);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sol));
    }

    @Test
    void redDragonNinjaBanishesAndReturnsTheSetCardToDeck() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance cost = d.grave("Strike Ninja", 0);
        CardInstance ninja = d.hand("Red Dragon Ninja", 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        CardInstance food = d.monster("Giant Soldier of Stone", 0);
        normal(d, 0, ninja, food);
        d.passAll();
        fire(d, ninja, trap);
        d.choose(cost);
        assertFalse(d.canUse(1, trap));
        d.passAll();
        option(d, 1);
        d.settle();
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Mirror Force")));
        assertEquals("Mirror Force", d.e.state().player(1).deck().getLast().data.name(), "dessous du Deck");
        assertEquals(ZoneType.BANISHED, zone(d, cost));
    }

    @Test
    void thunderSeaHorseSearchesAPairAndLocksSpecialSummons() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance horse = d.hand("Thunder Sea Horse", 0);
        d.assertNeverOffered(0, horse);
        CardInstance a = d.deck("Thunder Sea Horse", 0), b = d.deck("Thunder Sea Horse", 0);
        d.activate(0, horse);
        d.passThenPick(a);
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, horse));
        assertFalse(d.canUse(0, a), "une fois par tour");
        CardInstance dragon = d.hand("Cyber Dragon", 0);
        d.monster("Summoned Skull", 1);
        assertFalse(tryProcedure(d, 0, dragon));
    }

    @Test
    void solarWindJammerIsHalvedAndGainsALevel() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance jam = d.hand("Solar Wind Jammer", 0);
        procedure(d, 0, jam);
        d.settle();
        assertEquals(400, d.atk(jam));
        assertEquals(1200, d.e.effectiveDef(now(d, jam)));
        assertEquals(5, d.e.effectiveLevel(now(d, jam)));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(6, d.e.effectiveLevel(now(d, jam)));
        assertFalse(tryProcedure(d, 0, d.hand("Solar Wind Jammer", 0)));
    }

    @Test
    void punyPenguinFlippedThenDestroyedSetsAPenguin() {
        RealDuel d = turn(1);
        CardInstance puny = d.monster("Puny Penguin", 0, DOWN);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance friend = d.grave("Penguin Soldier", 0);
        d.ok(0, new Action.FlipSummon(puny.uid));
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        fire(d, puny, friend);
        d.passAll();
        option(d, 1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, friend));
        assertFalse(now(d, friend).isFaceUp());
    }

    @Test
    void punyPenguinNeverFlippedDoesNothing() {
        RealDuel d = turn(1);
        CardInstance puny = d.monster("Puny Penguin", 0, DOWN);
        CardInstance friend = d.grave("Penguin Soldier", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, puny));
        assertEquals(ZoneType.GRAVEYARD, zone(d, friend));
    }

    @Test
    void grandramOnlyAgainstAFaceUpXyzInAttack() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance g = d.hand("Grandram", 0);
        assertFalse(tryProcedure(d, 0, g));
        d.monster("Gem-Knight Pearl", 1);
        procedure(d, 0, g);
        d.settle();
        assertEquals(ATK, now(d, g).position());
    }

    @Test
    void papaCornWithAFieldSpell() {
        RealDuel d = turn(1);
        CardInstance corn = d.monster("Papa-Corn", 0);
        assertEquals(1200, d.atk(corn));
        field(d, "Umi", 1);
        assertEquals(2200, d.atk(corn));
    }

    @Test
    void xyzXtremeComparesRevealedXyz() {
        RealDuel d = turn(2);
        CardInstance mine = d.monster("Gem-Knight Pearl", 0);
        CardInstance trap = d.setCard("Xyz Xtreme !!", 0);
        CardInstance reveal = extra(d, "Gem-Knight Pearl", 0);
        CardInstance theirs = extra(d, "Baby Tiragon", 1);
        attack(d, d.monster("Blue-Eyes White Dragon", 1), mine);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.passAll();
        d.choose(reveal);
        d.choose(theirs);
        d.settle();
        assertEquals(8000 - 400 - 1000, d.lp(0), "combat 400, coût 1000");
        assertEquals(8000 - 1700, d.lp(1), "2600 - 900");
    }

    @Test
    void xyzXtremeDamagesWhenOpponentRevealsNothing() {
        RealDuel d = turn(2);
        CardInstance mine = d.monster("Gem-Knight Pearl", 0);
        CardInstance trap = d.setCard("Xyz Xtreme !!", 0);
        CardInstance reveal = extra(d, "Gem-Knight Pearl", 0);
        attack(d, d.monster("Blue-Eyes White Dragon", 1), mine);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.passAll();
        d.choose(reveal);
        d.settle();
        assertEquals(8000 - 2600, d.lp(1), "rien révélé : ATK de ma carte");
    }

    @Test
    void gravityBlasterBoostStaysAndNegatesTheOpponentInBattle() {
        RealDuel d = turn(1);
        CardInstance robot = d.monster("Cyber Dragon", 0);
        CardInstance gun = d.equip("Gravity Blaster", 0, robot);
        d.activate(0, gun, "charge");
        d.passAll();
        assertEquals(2500, d.atk(robot));
        assertFalse(d.canUse(0, gun));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), gun);
        d.passAll();
        assertEquals(2500, d.atk(robot), "gain permanent");
    }

    @Test
    void gravityBlasterNegatesAFlipEffect() {
        RealDuel d = turn(3);
        CardInstance robot = d.monster("Cyber Dragon", 0);
        d.equip("Gravity Blaster", 0, robot);
        CardInstance marsh = d.monster("Marshmallon", 1, DOWN);
        attack(d, robot, marsh);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, marsh), "effet annulé : détruit au combat");
    }

    @Test
    void retortNegatesTheSameNameAndCanRecoverIt() {
        RealDuel d = turn(2);
        CardInstance old = d.grave("Dark Hole", 0);
        CardInstance trap = d.setCard("Retort", 0);
        CardInstance keep = d.monster("Giant Soldier of Stone", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, trap);
        d.passAll();
        d.choose(old);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, keep));
        assertEquals(ZoneType.HAND, zone(d, old));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
    }

    @Test
    void retortNeedsTheSameName() {
        RealDuel d = turn(2);
        d.grave("Raigeki", 0);
        d.monster("Mystical Elf", 0);
        CardInstance trap = d.setCard("Retort", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        d.assertNeverOffered(0, trap);
    }

    @Test
    void battleBreakDestroysAndEndsBattlePhaseUnlessAMonsterIsRevealed() {
        for (boolean reveal : new boolean[]{false, true}) {
            RealDuel d = turn(2);
            CardInstance trap = d.setCard("Battle Break", 0);
            CardInstance attacker = d.monster("Summoned Skull", 1);
            CardInstance card = d.hand("Mystical Elf", 1);
            attack(d, attacker, null);
            d.windowFor(0);
            d.activate(0, trap);
            d.passAll();
            var q = untilQuestion(d);
            assertEquals(1, q.player());
            d.ok(1, new Action.Select(reveal ? List.of(card.uid) : List.of()));
            d.settle();
            assertEquals(reveal ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, attacker));
            if (!reveal) assertNotEquals(Phase.BATTLE, d.e.state().phase());
        }
    }
}
