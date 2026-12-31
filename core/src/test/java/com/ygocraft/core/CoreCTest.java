package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Clash of Rebellions, lot C. */
class CoreCTest {
    private static final String C = "Retaliating \"C\"", RISEBELL = "Risebell the Summoner", FERRET = "Ferret Flames",
            BALANCE = "Balance of Judgment", EXTINCTION = "Extinction on Schedule", ELF = "Gemini Elf", BLUE = "Blue-Eyes White Dragon";

    private static RealDuel board() {
        RealDuel d = turn(3);
        emptyHand(d, 0); emptyHand(d, 1);
        return d;
    }

    /** Le « C » Invoqué en réponse à un Monster Reborn adverse. */
    private static CardInstance retaliate(RealDuel d) {
        CardInstance c = d.hand(C, 0);
        d.grave(ELF, 1);
        d.endTurn();
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, "activate", d.e.state().player(1).graveyard().stream().filter(x -> x.data.name().equals(ELF)).findFirst().orElseThrow());
        d.windowFor(0);
        d.activate(0, c, "retaliate");
        d.passAll();
        d.settle();
        return now(d, c);
    }

    @Test void retaliatingCAnswersASpecialSummonSpellAndThenEverythingIsBanished() {
        RealDuel d = board();
        CardInstance c = retaliate(d);
        assertEquals(ZoneType.MONSTER_ZONE, c.zone());
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki, "activate");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, c), "le C lui-même est banni à la place");
        assertEquals(ZoneType.GRAVEYARD, zone(d, raigeki), "le C a quitté le Terrain avant que Raigeki parte");
        assertTrue(d.e.state().player(1).banished().stream().anyMatch(x -> x.data.name().equals("Monster Reborn")), "Monster Reborn, résolu après lui, est banni");
    }

    @Test void retaliatingCIsNotOfferedAgainstAnOrdinarySpellNorYourOwn() {
        RealDuel d = board();
        CardInstance c = d.hand(C, 0);
        CardInstance mine = d.hand("Monster Reborn", 0);
        d.grave(ELF, 0);
        d.activate(0, mine, "activate", d.e.state().player(0).graveyard().stream().filter(x -> x.data.name().equals(ELF)).findFirst().orElseThrow());
        assertTrue(d.offer(0, c).isEmpty(), "ma propre Magie");
        d.passAll();
        d.settle();
        d.endTurn();
        CardInstance pot = d.hand("Raigeki", 1);
        d.monster(ELF, 0);
        d.activate(1, pot, "activate");
        assertTrue(d.offer(0, c).isEmpty(), "pas d'Invocation Spéciale");
    }

    @Test void retaliatingCNormalSummonedDoesNotBanishAndSearchesAnEarthInsectWhenSentFromTheField() {
        RealDuel d = board();
        CardInstance c = d.monster(C, 0);
        CardInstance bug = d.deck("Howling Insect", 0);
        d.deck("Man-Eater Bug", 0);
        d.deck(C, 0);
        CardInstance storm = d.hand("Dark Hole", 0);
        d.activate(0, storm, "activate");
        d.passAll();
        fire(d, now(d, c));
        pick(d, bug);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(ZoneType.HAND, zone(d, bug));
    }

    @Test void risebellPendulumRaisesALevelOncePerTurnAndItStays() {
        RealDuel d = board();
        CardInstance bell = d.hand(RISEBELL, 0);
        d.ok(0, new Action.ActivatePendulumScale(bell.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.passAll();
        CardInstance elf = d.monster(ELF, 1);
        d.activate(0, now(d, bell), "pend_level", elf);
        d.passAll();
        assertEquals(5, d.e.effectiveLevel(now(d, elf)));
        assertTrue(d.offer(0, now(d, bell), "pend_level").isEmpty(), "une fois par tour");
        d.endTurn(); d.endTurn();
        assertEquals(5, d.e.effectiveLevel(now(d, elf)), "durable");
    }

    @Test void ferretFlamesMakesTheOpponentShuffleJustEnoughTheirChoice() {
        RealDuel d = board();
        CardInstance trap = d.setCard(FERRET, 0);
        CardInstance a = d.monster(BLUE, 1), b = d.monster(ELF, 1), c = d.monster("Battle Ox", 1);   // 3000 + 1900 + 1700
        setLifePoints(d, 0, 7000);
        assertTrue(d.offer(0, trap).isEmpty(), "6600 ≤ 7000 LP");
        setLifePoints(d, 0, 4000);
        d.activate(0, trap, "activate");
        d.passAll();
        var q = untilQuestion(d);
        assertEquals(1, q.player(), "c'est l'adversaire qui choisit");
        d.ok(1, new Action.Select(List.of(a.uid)));
        d.settle();
        assertTrue(d.where(1, ZoneType.DECK, x -> x.data.name().equals(BLUE)).size() == 1);
        assertEquals(2, d.e.state().player(1).monsters().size());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test void ferretFlamesRefusesAnInsufficientOrExcessiveChoice() {
        RealDuel d = board();
        CardInstance trap = d.setCard(FERRET, 0);
        CardInstance a = d.monster(BLUE, 1), b = d.monster(ELF, 1);
        setLifePoints(d, 0, 2000);                     // excédent 2900
        d.activate(0, trap, "activate");
        d.passAll();
        untilQuestion(d);
        d.ok(1, new Action.Select(List.of(b.uid)));    // 1900 : pas assez
        untilQuestion(d);
        d.ok(1, new Action.Select(List.of(a.uid, b.uid)));   // l'Elfe en trop
        untilQuestion(d);
        d.ok(1, new Action.Select(List.of(a.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test void balanceOfJudgmentDrawsTheSurplusOncePerTurn() {
        RealDuel d = board();
        CardInstance trap = d.setCard(BALANCE, 0), second = d.setCard(BALANCE, 0);
        d.monster(ELF, 1); d.monster(ELF, 1); d.monster(ELF, 1); d.monster(ELF, 1); d.monster(ELF, 1);
        d.activate(0, trap, "activate");
        d.passAll();
        d.settle();
        assertEquals(3, d.handSize(0), "5 cartes adverses - 2 à moi");
        assertTrue(d.offer(0, second).isEmpty());
    }

    @Test void balanceOfJudgmentNeedsMoreCardsOnTheirSide() {
        RealDuel d = board();
        CardInstance trap = d.setCard(BALANCE, 0);
        d.monster(ELF, 1);
        assertTrue(d.offer(0, trap).isEmpty(), "1 contre 1");
    }

    @Test void extinctionPaysAndSendsEveryCardAtTheThirdBattlePhase() {
        RealDuel d = board();
        CardInstance trap = d.setCard(EXTINCTION, 0);
        CardInstance mine = d.monster(ELF, 0), theirs = d.monster(BLUE, 1), set = d.setCard("Mirror Force", 1);
        d.activate(0, trap, "activate");
        d.passAll();
        assertEquals(6000, d.lp(0));
        for (int turn = 3; turn <= 4; turn++) {
            d.toBattle(turn);
            d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            d.passAll();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "BP " + (turn - 2));
        }
        d.toBattle(5);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test void extinctionActivatedInMainPhaseTwoCountsThreeLaterBattlePhasesAndSparesNothingEvenShielded() {
        RealDuel d = board();
        CardInstance trap = d.setCard(EXTINCTION, 0);
        CardInstance mine = d.monster(ELF, 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        d.activate(0, trap, "activate");
        d.passAll();
        for (int turn = 4; turn <= 5; turn++) {
            d.toBattle(turn);
            d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            d.passAll();
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        d.toBattle(6);
        d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }
}
