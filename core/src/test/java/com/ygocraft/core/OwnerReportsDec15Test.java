package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATerTest.windowFor;
import static org.junit.jupiter.api.Assertions.*;

/** Cartes signalées par le propriétaire le 2026-12-15 (Mirror Wall, Solemn Judgment, The Warrior Returning Alive, Witch/Sangan). */
class OwnerReportsDec15Test {

    // ------------------------------------------------------------------ The Warrior Returning Alive

    @Test
    void warriorReturningAliveSetThisTurnCanBeActivated() {
        RealDuel d = new RealDuel();
        CardInstance warrior = d.grave("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance spell = d.hand("The Warrior Returning Alive", 0);
        d.ok(0, new Action.SetSpellTrap(spell.uid, -1));
        d.activate(0, spell, warrior);
        d.settle();
        assertEquals(ZoneType.HAND, warrior.zone());
    }

    @Test
    void secondWarriorReturningAliveWorksToo() {
        RealDuel d = new RealDuel();
        CardInstance w1 = d.grave("Celtic Guardian", 0);
        CardInstance w2 = d.grave("Gaia The Fierce Knight", 0);
        CardInstance first = d.setCard("The Warrior Returning Alive", 0);
        CardInstance second = d.setCard("The Warrior Returning Alive", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, first, w1);
        d.settle();
        d.activate(0, second, w2);
        d.settle();
        assertEquals(ZoneType.HAND, w2.zone());
    }

    // ------------------------------------------------------------------ Mirror Wall

    @Test
    void mirrorWallHalvesTheAttackerDuringItsAttack() {
        RealDuel d = new RealDuel();
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance wall = d.setCard("Mirror Wall", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(elf.uid, beaver.uid));
        windowFor(d, 0);
        d.activate(0, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone(), "1900 / 2 = 950 < 1200");
        assertEquals(ZoneType.MONSTER_ZONE, beaver.zone());
        assertEquals(8000 - 250, d.lp(1));
    }

    @Test
    void mirrorWallAlreadyFaceUpHalvesTheNextAttacker() {
        RealDuel d = new RealDuel();
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance wall = d.setCard("Mirror Wall", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, wall);
        d.settle();
        CardInstance elf = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(elf.uid, beaver.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        assertEquals(8000 - 250, d.lp(1));
    }

    // ------------------------------------------------------------------ Solemn Judgment

    void solemnAgainst(java.util.function.Consumer<RealDuel> summon, String what) {
        RealDuel d = new RealDuel();
        CardInstance solemn = d.setCard("Solemn Judgment", 0);
        d.advanceTo(2, Phase.MAIN1);
        summon.accept(d);
        windowFor(d, 0);
        assertTrue(d.canUse(0, solemn), what + " : Solemn Judgment proposé ; décision " + d.decision());
        d.activate(0, solemn);
        d.settle();
        assertEquals(4000, d.lp(0));
        assertTrue(d.e.state().player(1).monsters().isEmpty(), what + " annulée");
    }

    @Test
    void solemnJudgmentNegatesANormalSummon() {
        solemnAgainst(d -> d.ok(1, new Action.NormalSummon(d.hand("Celtic Guardian", 1).uid, List.of())), "Invocation Normale");
    }

    @Test
    void solemnJudgmentNegatesATributeSummon() {
        solemnAgainst(d -> {
            CardInstance t = d.monster("Beaver Warrior", 1);
            d.ok(1, new Action.NormalSummon(d.hand("Summoned Skull", 1).uid, List.of(t.uid)));
        }, "Invocation Sacrifice");
    }

    @Test
    void solemnJudgmentNegatesAFlipSummon() {
        solemnAgainst(d -> {
            CardInstance m = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
            m.setTurnPlaced(0);
            d.ok(1, new Action.FlipSummon(m.uid));
        }, "Invocation Flip");
    }

    // ------------------------------------------------------------------ Witch of the Black Forest / Sangan

    @Test
    void witchBanishedInsteadOfGoingToTheGraveyardDoesNotTrigger() {
        RealDuel d = new RealDuel();
        CardInstance witch = d.monster("Witch of the Black Forest", 1);
        d.monster("Banisher of the Light", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        int hand = d.e.state().player(1).hand().size();
        d.ok(0, new Action.DeclareAttack(elf.uid, witch.uid));
        d.settle();
        assertEquals(ZoneType.BANISHED, witch.zone());
        assertEquals(hand, d.e.state().player(1).hand().size(), "aucune recherche");
    }

    @Test
    void banishedWitchOffersNothing() {
        RealDuel d = new RealDuel();
        CardInstance witch = d.monster("Witch of the Black Forest", 0);
        d.e.state().moveCard(witch, ZoneType.BANISHED, 0, -1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, witch));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    // ------------------------------------------------------------------ comme en jeu : posées par la vraie action, le tour d'avant

    static CardInstance setForReal(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.ok(p, new Action.SetSpellTrap(c.uid, -1));
        return c;
    }

    @Test
    void realSetSolemnAnswersNextTurnsSummon() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance solemn = setForReal(d, "Solemn Judgment", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Celtic Guardian", 1).uid, List.of()));
        windowFor(d, 0);
        assertTrue(d.canUse(0, solemn), "décision " + d.decision());
    }

    @Test
    void realSetMirrorWallAnswersNextTurnsAttack() {
        RealDuel d = new RealDuel();
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance wall = setForReal(d, "Mirror Wall", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(elf.uid, beaver.uid));
        windowFor(d, 0);
        assertTrue(d.canUse(0, wall), "décision " + d.decision());
    }

    @Test
    void realSetWarriorReturningAliveNextTurn() {
        RealDuel d = new RealDuel();
        CardInstance warrior = d.grave("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance spell = setForReal(d, "The Warrior Returning Alive", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, spell, warrior);
        d.settle();
        assertEquals(ZoneType.HAND, warrior.zone());
    }

    @Test
    void seatOneSolemnAnswersNextTurnsSummon() {
        RealDuel d = new RealDuel();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance solemn = setForReal(d, "Solemn Judgment", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(d.hand("Celtic Guardian", 0).uid, List.of()));
        windowFor(d, 1);
        assertTrue(d.canUse(1, solemn), "décision " + d.decision());
    }

    @Test
    void seatOneMirrorWallAnswersNextTurnsAttack() {
        RealDuel d = new RealDuel();
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance wall = setForReal(d, "Mirror Wall", 1);
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(elf.uid, beaver.uid));
        windowFor(d, 1);
        assertTrue(d.canUse(1, wall), "décision " + d.decision());
        d.activate(1, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
    }

    @Test
    void noblemanOfCrossoutBanishesWitchWithoutTriggeringIt() {
        RealDuel d = new RealDuel();
        CardInstance witch = d.monster("Witch of the Black Forest", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.e.state().player(1).hand().size();
        d.activate(0, d.hand("Nobleman of Crossout", 0), witch);
        d.settle();
        assertEquals(ZoneType.BANISHED, witch.zone());
        assertEquals(hand, d.e.state().player(1).hand().size(), "jamais envoyée au Cimetière : pas de recherche");
    }

    @Test
    void noblemanOfCrossoutStillDestroysThenBanishesAnOrdinaryMonster() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Nobleman of Crossout", 0), m);
        d.settle();
        assertEquals(ZoneType.BANISHED, m.zone());
        assertFalse(d.events(com.ygocraft.engine.event.DuelEvent.CardDestroyed.class).isEmpty(), "toujours une destruction");
    }
}
