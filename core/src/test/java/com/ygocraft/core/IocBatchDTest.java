package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** IOC, 24h-4 — FLIP, Invocations et recherches. */
class IocBatchDTest {

    private static void flip(RealDuel d, CardInstance setMonster, CardInstance... targets) {
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(setMonster.uid));
        PgdBatchDTest.fire(d, setMonster, "flip", targets);
        d.settle();
    }

    @Test
    void galeLizardBouncesAnOpposingMonster() {
        RealDuel d = new RealDuel();
        CardInstance lizard = d.monster("Gale Lizard", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Summoned Skull", 1);
        flip(d, lizard, foe);
        assertEquals(ZoneType.HAND, foe.zone());
    }

    @Test
    void crimsonNinjaDestroysATrapOnly() {
        RealDuel d = new RealDuel();
        CardInstance ninja = d.monster("Crimson Ninja", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance trap = d.setCard("Trap Hole", 1);
        flip(d, ninja, trap);
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
    }

    @Test
    void witchDoctorOfChaosBanishesAMonsterFromAGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance doctor = d.monster("Witch Doctor of Chaos", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance dead = d.grave("Summoned Skull", 1);
        flip(d, doctor, dead);
        assertEquals(ZoneType.BANISHED, dead.zone());
    }

    @Test
    void sacredCraneDrawsWhenSpecialSummonedOnly() {
        RealDuel d = new RealDuel();
        CardInstance crane = d.hand("Sacred Crane", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.e.state().player(0).hand().size();
        d.ok(0, new Action.NormalSummon(crane.uid, List.of()));
        d.settle();
        assertEquals(hand - 1, d.e.state().player(0).hand().size(), "Invocation Normale : pas de pioche");
    }

    @Test
    void donTurtleSummonsEveryCopyFromTheHand() {
        RealDuel d = new RealDuel();
        CardInstance first = d.hand("Don Turtle", 0), b = d.hand("Don Turtle", 0), c = d.hand("Don Turtle", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(first.uid, List.of()));
        PgdBatchDTest.fire(d, first, "turtles");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, b.zone());
        assertEquals(ZoneType.MONSTER_ZONE, c.zone());
    }

    @Test
    void leviaDragonDestroysEverythingElseBySendingUmi() {
        RealDuel d = new RealDuel();
        CardInstance levia = d.monster("Levia-Dragon - Daedalus", 0);
        CardInstance umi = d.hand("Umi", 0);
        d.e.state().moveCard(umi, ZoneType.FIELD_ZONE, 0, 0);
        umi.setFaceUp(true);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, levia, "daedalus");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, levia.zone());
        for (CardInstance x : List.of(foe, mine, umi)) assertEquals(ZoneType.GRAVEYARD, x.zone(), x.data.name());
    }
}
