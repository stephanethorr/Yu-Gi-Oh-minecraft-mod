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

/** Extreme Victory, lot A : Magies, Pièges, Cards from the Sky. */
class ExvcASpellTrapTest {

    private static ZoneType z(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }
    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(d.e.state().card(c.uid)); }

    // ------------------------------------------------------------------ TGX1-HL

    @Test
    void hlHalvesTheTgMonsterAndDestroysAnotherSpellTrap() {
        RealDuel d = turn(1);
        CardInstance rhino = d.monster("T.G. Rush Rhino", 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        CardInstance hl = d.hand("TGX1-HL", 0);
        d.activate(0, hl, rhino);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, trap);
        d.settle();
        assertEquals(800, d.atk(rhino));
        assertEquals(400, def(d, rhino));
        assertEquals(ZoneType.GRAVEYARD, z(d, trap));
    }

    @Test
    void hlNeedsATgTargetAndAnotherSpellTrap() {
        RealDuel d = turn(1);
        CardInstance rhino = d.monster("T.G. Rush Rhino", 0);
        CardInstance hl = d.hand("TGX1-HL", 0);
        assertFalse(d.canUse(0, hl), "aucune autre Magie/Piège");
        d.setCard("Trap Hole", 1);
        assertTrue(d.canUse(0, hl));
        d.e.state().moveCard(rhino, ZoneType.GRAVEYARD, 0, -1);
        d.monster("Kuriboh", 0);
        d.monster("T.G. Rush Rhino", 1);
        assertFalse(d.canUse(0, hl), "le « T.G. » doit être le vôtre");
    }

    @Test
    void hlDoesNothingWhenTheTargetIsGone() {
        RealDuel d = turn(1);
        CardInstance rhino = d.monster("T.G. Rush Rhino", 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        CardInstance book = d.setCard("Book of Moon", 1);
        CardInstance hl = d.hand("TGX1-HL", 0);
        d.activate(0, hl, rhino);
        d.activate(1, book, rhino);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, trap));
    }

    // ------------------------------------------------------------------ TGX300

    @Test
    void tgx300BoostsAllMyFaceUpMonstersPerTg() {
        RealDuel d = turn(1);
        CardInstance rhino = d.monster("T.G. Rush Rhino", 0);                 // 1600
        CardInstance kuriboh = d.monster("Kuriboh", 0);                       // 300
        CardInstance theirs = d.monster("Kuriboh", 1);
        d.activate(0, d.hand("TGX300", 0));
        d.settle();
        assertEquals(1900, d.atk(rhino));
        assertEquals(600, d.atk(kuriboh));
        assertEquals(300, d.atk(theirs));
        d.monster("T.G. Striker", 0);
        assertEquals(2200, d.atk(rhino));
        assertEquals(900, d.atk(kuriboh));
    }

    // ------------------------------------------------------------------ TGX3-DX2

    @Test
    void dx2ShufflesThreeTgAndDrawsTwo() {
        RealDuel d = turn(2);
        CardInstance a = d.grave("T.G. Rush Rhino", 0), b = d.grave("T.G. Striker", 0), c = d.grave("T.G. Warwolf", 0);
        CardInstance dx = d.setCard("TGX3-DX2", 0);
        int hand = d.handSize(0);
        d.untilOffered(0, dx);
        d.activate(0, dx, a, b, c);
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(x -> x.data.name().startsWith("T.G.")));
    }

    @Test
    void dx2NeedsThreeTgAndResolvesOnlyWithAllThree() {
        RealDuel d = turn(2);
        CardInstance a = d.grave("T.G. Rush Rhino", 0), b = d.grave("T.G. Striker", 0);
        d.grave("Kuriboh", 0);
        CardInstance dx = d.setCard("TGX3-DX2", 0);
        d.ok(1, new Action.SetSpellTrap(d.hand("Trap Hole", 1).uid));
        assertFalse(d.canUse(0, dx));
        CardInstance c = d.grave("T.G. Warwolf", 0);
        CardInstance doom = d.setCard("Disappear", 1);
        d.untilOffered(0, dx);
        int hand = d.handSize(0);
        d.activate(0, dx, a, b, c);
        d.activate(1, doom, c);
        d.settle();
        assertEquals(hand, d.handSize(0), "une cible a disparu : rien");
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
    }

    // ------------------------------------------------------------------ TG-SX1

    @Test
    void sx1RevivesATgSynchroAfterABattleKill() {
        RealDuel d = turn(3);
        CardInstance rhino = d.monster("T.G. Rush Rhino", 0);
        CardInstance wall = d.monster("Kuriboh", 1);
        CardInstance gladiator = d.grave("T.G. Power Gladiator", 0);
        d.e.state().card(gladiator.uid).markProperlySummoned();
        CardInstance trap = d.setCard("TG-SX1", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(rhino.uid, wall.uid));
        d.untilOffered(0, trap);
        d.activate(0, trap, gladiator);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, gladiator));
    }

    @Test
    void sx1NotWhenANonTgKills() {
        RealDuel d = turn(3);
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance wall = d.monster("Kuriboh", 1);
        CardInstance gladiator = d.grave("T.G. Power Gladiator", 0);
        d.e.state().card(gladiator.uid).markProperlySummoned();
        CardInstance trap = d.setCard("TG-SX1", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(skull.uid, wall.uid));
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, trap));
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(ZoneType.GRAVEYARD, z(d, wall));
    }

    // ------------------------------------------------------------------ TG1-EM1

    @Test
    void em1SwapsControl() {
        RealDuel d = turn(2);
        CardInstance mine = d.monster("T.G. Striker", 0);
        CardInstance theirs = d.monster("Summoned Skull", 1);
        CardInstance em = d.setCard("TG1-EM1", 0);
        d.untilOffered(0, em);
        d.activate(0, em, theirs, mine);
        d.settle();
        assertEquals(1, d.e.state().card(mine.uid).controller());
        assertEquals(0, d.e.state().card(theirs.uid).controller());
    }

    @Test
    void em1NeedsBothSidesAndFailsIfOneLeaves() {
        RealDuel d = turn(2);
        CardInstance mine = d.monster("Kuriboh", 0);
        CardInstance theirs = d.monster("Summoned Skull", 1);
        CardInstance em = d.setCard("TG1-EM1", 0);
        d.ok(1, new Action.SetSpellTrap(d.hand("Trap Hole", 1).uid));
        assertFalse(d.canUse(0, em), "pas de T.G.");
        CardInstance tg = d.monster("T.G. Striker", 0);
        CardInstance book = d.setCard("Book of Moon", 1);
        d.untilOffered(0, em);
        d.activate(0, em, theirs, tg);
        d.e.state().moveCard(d.e.state().card(theirs.uid), ZoneType.GRAVEYARD, 1, -1);
        d.settle();
        assertEquals(0, d.e.state().card(tg.uid).controller());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, book));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, mine));
    }

    // ------------------------------------------------------------------ Cards from the Sky

    @Test
    void skyBanishesALightFairyDrawsTwoAndLocksBattleAndSpecialSummon() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance angel = d.hand("Shining Angel", 0);
        CardInstance sky = d.hand("Cards from the Sky", 0);
        CardInstance striker = d.hand("T.G. Striker", 0);
        d.monster("Beaver Warrior", 1);
        d.activate(0, sky);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, angel));
        assertEquals(3, d.handSize(0));
        assertFalse(tryProcedure(d, 0, striker), "pas d'Invocation Spéciale");
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void skyNotAfterASpecialSummonNorInMainPhase2NorWithoutAFairy() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance sky = d.hand("Cards from the Sky", 0);
        assertFalse(d.canUse(0, sky), "pas de Fée LUMIÈRE");
        d.hand("Shining Angel", 0);
        assertTrue(d.canUse(0, sky));
        CardInstance striker = d.hand("T.G. Striker", 0);
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, striker);
        d.settle();
        assertFalse(d.canUse(0, sky), "Invocation Spéciale déjà faite ce tour");
        RealDuel d2 = turn(3);
        CardInstance sky2 = d2.hand("Cards from the Sky", 0);
        d2.hand("Shining Angel", 0);
        d2.toBattle(3);
        d2.ok(0, new Action.NextPhase());
        d2.settle();
        assertEquals(Phase.MAIN2, d2.e.state().phase());
        assertFalse(d2.canUse(0, sky2));
    }

    @Test
    void skyLockEndsWithTheTurn() {
        RealDuel d = turn(1);
        d.hand("Shining Angel", 0);
        d.activate(0, d.hand("Cards from the Sky", 0));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance striker = d.hand("T.G. Striker", 0);
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, striker);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, striker));
    }

    // ------------------------------------------------------------------ Tyrant's Tantrum

    private static CardInstance tantrum(RealDuel d) {
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1);
        CardInstance t = d.setCard("Tyrant's Tantrum", 1);
        d.ok(0, new Action.SetSpellTrap(d.hand("Trap Hole", 0).uid));
        d.untilOffered(1, t);
        d.activate(1, t);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertEquals(ZoneType.GRAVEYARD, z(d, b));
        return t;
    }

    @Test
    void tantrumMakesTheOpponentSendASpellFromTheDeck() {
        RealDuel d = turn(1);
        tantrum(d);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        assertFalse(d.canUse(0, pot), "aucune Magie dans le Deck");
        CardInstance spell = d.deck("Dark Hole", 0);
        int hand = d.handSize(0);
        d.activate(0, pot);
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(spell.uid), q.candidates());
        d.ok(0, new Action.Select(List.of(spell.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, spell));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void tantrumNeedsTwoMonstersAndDoesNotTaxItsOwnerNorTraps() {
        RealDuel d = turn(1);
        CardInstance lone = d.setCard("Tyrant's Tantrum", 1);
        d.monster("Kuriboh", 1);
        d.ok(0, new Action.SetSpellTrap(d.hand("Trap Hole", 0).uid));
        d.assertNeverOffered(1, lone);
        RealDuel d2 = turn(1);
        tantrum(d2);
        d2.advanceTo(2, Phase.MAIN1);
        CardInstance pot = d2.hand("Pot of Greed", 1);
        d2.activate(1, pot);
        assertFalse(d2.decision() instanceof PendingDecision.SelectCards, "le contrôleur ne paie pas");
        d2.settle();
        CardInstance jar = d2.setCard("Jar of Greed", 0);
        d2.untilOffered(0, jar);
        d2.activate(0, jar);
        d2.settle();
    }
}
