package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.core.ThsfATest.*;
import static org.junit.jupiter.api.Assertions.*;

/** SECE lot A (et Parallel Twister). */
class SeceATest {
    @Test
    void princessShieldsNekrozRitualsFromTargetingAndSilencesResponsesToRitualSpells() {
        RealDuel d = main();
        d.monster("Dance Princess of the Nekroz", 0);
        CardInstance uni = d.monster("Nekroz of Unicore", 0), plain = d.monster("Beaver Warrior", 0);
        CardInstance brk = d.hand("Raigeki Break", 1);
        CardInstance set = d.setCard("Raigeki Break", 1), mst = d.setCard("Mystical Space Typhoon", 1);
        CardInstance cycle = d.hand("Nekroz Cycle", 0), val = d.hand("Nekroz of Unicore", 0), food = d.monster("Great Sorcerer of the Nekroz", 0);
        d.activate(0, cycle);
        assertTrue(d.e.activatable(1).isEmpty(), "l'adversaire ne peut rien activer en réponse");
        run(d, val, plain);
        d.endTurn();
        var offer = d.offer(1, set);
        assertTrue(offer.isPresent(), "plus de blocage hors du Rituel");
        assertFalse(offer.get().targetCandidates().contains(uni.uid), "Rituel Nekroz non ciblable");
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, c -> offer.get().targetCandidates().contains(c.uid)).size() >= 1);
    }

    @Test
    void princessTributedGetsABanishedNekrozMonsterBack() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), pri = d.monster("Dance Princess of the Nekroz", 0), uni = d.hand("Nekroz of Unicore", 0);
        CardInstance gone = d.banished("Shurit, Strategist of the Nekroz", 0), sister = d.banished("Dance Princess of the Nekroz", 0);
        cast(d, cycle, uni, pri, gone);
        assertEquals(ZoneType.HAND, at(d, gone));
        assertEquals(ZoneType.BANISHED, at(d, sister));
    }

    @Test
    void gungnirProtectsFromHandAndDestroysFromTheField() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance gun = d.hand("Nekroz of Gungnir", 0), mine = d.monster("Great Sorcerer of the Nekroz", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, gun, "nk_ward", mine);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, mine));

        RealDuel o = main();
        CardInstance field = o.monster("Nekroz of Gungnir", 0), cost = o.hand("Nekroz Cycle", 0), other = o.hand("Kuriboh", 0);
        CardInstance foe = o.monster("Gemini Elf", 1);
        o.activate(0, field, "nk_pierce", foe);
        o.choose(cost);
        o.passAll();
        assertEquals(ZoneType.GRAVEYARD, at(o, foe));
        assertEquals(ZoneType.GRAVEYARD, at(o, cost));
        assertFalse(o.offer(0, field, "nk_pierce").isPresent(), "une fois par tour");
    }

    @Test
    void gungnirCannotUseLevel7Tributes() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), gun = d.hand("Nekroz of Gungnir", 0);
        d.monster("Nekroz of Gungnir", 0);
        assertFalse(d.canUse(0, cycle));
    }

    @Test
    void jigabyteProcedureUniquenessAndRecruit() {
        RealDuel d = main();
        CardInstance jig = d.hand("Jigabyte", 0), second = d.hand("Jigabyte", 0);
        assertFalse(d.canUse(0, jig));
        assertFalse(tryProcedure(d, 0, jig), "aucun Magicien");
        d.monster("Great Sorcerer of the Nekroz", 0);
        procedure(d, 0, jig);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, jig));
        assertFalse(tryProcedure(d, 0, second), "un seul Jigabyte");
        CardInstance twin = d.deck("Jigabyte", 0), other = d.deck("Toy Knight", 0);
        CardInstance target = d.deck("Gravekeeper's Spy", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.passAll();
        d.activate(0, hole);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, at(d, jig));
        assertEquals(ZoneType.DECK, at(d, twin));
        assertEquals(ZoneType.DECK, at(d, other), "200/1200 n'est pas 1500/200");
    }

    @Test
    void jigabyteRecruitsA1500And200MonsterWhenDestroyed() {
        RealDuel d = main();
        CardInstance jig = d.monster("Jigabyte", 0), inari = d.deck("Inari Fire", 0), twin = d.deck("Jigabyte", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        run(d, inari);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, inari));
        assertEquals(ZoneType.DECK, at(d, twin));
        assertNotNull(jig);
    }

    @Test
    void toyKnightSummonsFromHandWhenOutnumberedThenCallsItsTwin() {
        RealDuel d = main();
        CardInstance a = d.hand("Toy Knight", 0), b = d.hand("Toy Knight", 0);
        assertFalse(tryProcedure(d, 0, a));
        d.monster("Gemini Elf", 1);
        procedure(d, 0, a);
        run(d, b);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, b));
    }

    @Test
    void toyKnightCannotComeFromTheDeck() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance rat = d.monster("Giant Rat", 0), knight = d.deck("Toy Knight", 0), other = d.deck("Beaver Warrior", 0);
        attack(d, d.monster("Summoned Skull", 1), rat);
        run(d, knight, other);
        assertEquals(ZoneType.GRAVEYARD, at(d, rat));
        assertEquals(ZoneType.DECK, at(d, knight));
    }

    @Test
    void levelLifterCopiesTheOriginalLevel() {
        RealDuel d = main();
        CardInstance lifter = d.hand("Level Lifter", 0), big = d.hand("Summoned Skull", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Kuriboh", 0);
        d.activate(0, lifter, "activate", a, b);
        run(d, big);
        assertEquals(ZoneType.GRAVEYARD, at(d, big));
        assertEquals(6, d.e.effectiveLevel(now(d, a)));
        assertEquals(6, d.e.effectiveLevel(now(d, b)));
        d.endTurn();
        assertEquals(4, d.e.effectiveLevel(now(d, a)));
    }

    @Test
    void echoOscillationBreaksAScaleAndDraws() {
        RealDuel d = main();
        CardInstance echo = d.setCard("Echo Oscillation", 0);
        CardInstance knight = DueaATest.scale(d, 0, "Flash Knight", DueaATest.LEFT);
        d.deck("Gemini Elf", 0);
        d.activate(0, echo, "activate");
        d.passAll();
        int hand = d.handSize(0);
        d.activate(0, echo, "echo_resonate", knight);
        d.passAll();
        assertEquals(hand + 1, d.handSize(0));
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, at(d, knight));
        assertFalse(d.offer(0, echo, "echo_resonate").isPresent());
    }

    @Test
    void parallelTwisterSendsAnotherSpellTrapThenDestroys() {
        RealDuel d = main();
        CardInstance twist = d.hand("Parallel Twister", 0), foe = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, twist), "rien à envoyer");
        CardInstance fuel = d.setCard("Mirror Force", 0);
        var offer = d.offer(0, twist).orElseThrow();
        d.ok(0, new Action.Activate(twist.uid, offer.effectKey(), List.of()));
        run(d, fuel, foe);
        assertEquals(ZoneType.GRAVEYARD, at(d, fuel));
        assertEquals(ZoneType.GRAVEYARD, at(d, foe));
    }
}
