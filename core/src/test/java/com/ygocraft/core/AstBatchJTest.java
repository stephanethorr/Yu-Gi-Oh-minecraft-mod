package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot J — Archlord Zerato, Mazera DeVille et les 4 Agents. */
class AstBatchJTest {

    static CardInstance fieldSpell(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        c.setFaceUp(true);
        return c;
    }

    static boolean procedure(RealDuel d, CardInstance boss, CardInstance... tributes) { return procedure(d, 0, boss, tributes); }

    static boolean procedure(RealDuel d, int p, CardInstance boss, CardInstance... tributes) {
        return d.submit(p, new Action.ProcedureSummon(boss.uid, java.util.Arrays.stream(tributes).map(t -> t.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    // ---------- Zerato / Mazera
    @Test
    void zeratoNeedsWarriorOfZeraAndTheSanctuary() {
        RealDuel d = new RealDuel();
        CardInstance boss = d.hand("Archlord Zerato", 0);
        CardInstance zera = d.monster("Warrior of Zera", 0), other = d.monster("Feral Imp", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(procedure(d, boss, zera), "sans The Sanctuary in the Sky");
        fieldSpell(d, "The Sanctuary in the Sky", 1);                       // « on the field » : côté adverse accepté
        assertFalse(procedure(d, boss, other), "mauvais monstre");
        assertTrue(procedure(d, boss, zera));
        assertEquals(ZoneType.MONSTER_ZONE, boss.zone());
        assertEquals(ZoneType.GRAVEYARD, zera.zone());
    }

    @Test
    void zeratoCannotBeNormalSummoned() {
        RealDuel d = new RealDuel();
        CardInstance boss = d.hand("Archlord Zerato", 0);
        d.monster("Warrior of Zera", 0); d.monster("Feral Imp", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(boss.uid, List.of())).accepted());
    }

    @Test
    void zeratoDestroysOpponentMonstersByDiscardingLightWithSanctuaryOnYourSide() {
        RealDuel d = new RealDuel();
        CardInstance boss = d.monster("Archlord Zerato", 0);
        CardInstance foe1 = d.monster("Summoned Skull", 1), foe2 = d.monster("Feral Imp", 1);
        CardInstance light = d.hand("Petit Angel", 0), dark = d.hand("Sonic Jammer", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, boss), "sans le Sanctuary");
        fieldSpell(d, "The Sanctuary in the Sky", 1);
        assertFalse(d.canUse(0, boss), "le Sanctuary est du côté adverse");
        d.e.state().moveCard(d.e.state().card(d.e.state().allCards().stream().filter(c -> c.zone() == ZoneType.FIELD_ZONE).findFirst().get().uid),
                ZoneType.GRAVEYARD, 1, -1);
        fieldSpell(d, "The Sanctuary in the Sky", 0);
        d.activate(0, boss);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, light.zone(), "défausse un LIGHT");
        assertEquals(ZoneType.HAND, dark.zone());
        assertEquals(ZoneType.GRAVEYARD, foe1.zone());
        assertEquals(ZoneType.GRAVEYARD, foe2.zone());
        assertEquals(ZoneType.MONSTER_ZONE, boss.zone());
    }

    @Test
    void zeratoNeedsALightMonsterInHand() {
        RealDuel d = new RealDuel();
        CardInstance boss = d.monster("Archlord Zerato", 0);
        d.monster("Summoned Skull", 1);
        fieldSpell(d, "The Sanctuary in the Sky", 0);
        d.hand("Sonic Jammer", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, boss));
    }

    @Test
    void mazeraNeedsPandemoniumAndMakesOpponentDiscardThreeWhenItIsOnYourSide() {
        RealDuel d = new RealDuel();
        CardInstance boss = d.hand("Mazera DeVille", 0);
        CardInstance zera = d.monster("Warrior of Zera", 0);
        for (int i = 0; i < 4; i++) d.hand("Raigeki", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(procedure(d, boss, zera), "sans Pandemonium");
        fieldSpell(d, "Pandemonium", 0);
        int hand = d.where(1, ZoneType.HAND, c -> true).size();
        assertTrue(procedure(d, boss, zera));
        d.settle();
        assertEquals(hand - 3, d.where(1, ZoneType.HAND, c -> true).size());
    }

    @Test
    void mazeraDoesNothingWhenPandemoniumIsOnTheOpponentSide() {
        RealDuel d = new RealDuel();
        CardInstance boss = d.hand("Mazera DeVille", 0);
        CardInstance zera = d.monster("Warrior of Zera", 0);
        fieldSpell(d, "Pandemonium", 1);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.where(1, ZoneType.HAND, c -> true).size();
        assertTrue(procedure(d, boss, zera));
        d.settle();
        assertEquals(hand, d.where(1, ZoneType.HAND, c -> true).size());
    }

    // ---------- Agents
    @Test
    void marsGainsTheLifePointLeadOnlyWithTheSanctuaryAndIgnoresSpells() {
        RealDuel d = new RealDuel();
        CardInstance mars = d.monster("The Agent of Force - Mars", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(0, d.e.effectiveAtk(mars));
        fieldSpell(d, "The Sanctuary in the Sky", 0);
        d.e.state().setLifePoints(1, 6000);
        assertEquals(2000, d.e.effectiveAtk(mars), "8000 - 6000");
        d.e.state().setLifePoints(0, 5000);
        assertEquals(0, d.e.effectiveAtk(mars), "LP plus bas : aucun bonus");
    }

    @Test
    void marsIsUnaffectedBySpells() {
        RealDuel d = new RealDuel();
        CardInstance mars = d.monster("The Agent of Force - Mars", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, mars.zone());
    }

    @Test
    void saturnDamagesByTheLifePointDifferenceAndSkipsTheBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance saturn = d.monster("The Agent of Judgment - Saturn", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.e.state().setLifePoints(1, 5000);
        assertFalse(d.canUse(0, saturn), "sans le Sanctuary");
        fieldSpell(d, "The Sanctuary in the Sky", 0);
        d.activate(0, saturn);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, saturn.zone());
        assertEquals(2000, d.lp(1), "5000 - (8000 - 5000)");
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "pas de Battle Phase ce tour");
    }

    @Test
    void saturnNotUsableWhenBehindInLifePoints() {
        RealDuel d = new RealDuel();
        CardInstance saturn = d.monster("The Agent of Judgment - Saturn", 0);
        fieldSpell(d, "The Sanctuary in the Sky", 0);
        d.e.state().setLifePoints(0, 3000);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, saturn));
    }

    @Test
    void mercuryDrawsWhenTheHandWasEmptyAtTheOpponentsEndPhase() {
        RealDuel d = new RealDuel();
        d.monster("The Agent of Wisdom - Mercury", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.where(0, ZoneType.HAND, c -> true).forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1));
        int deck = d.where(0, ZoneType.DECK, c -> true).size();
        d.advanceTo(3, Phase.MAIN1);
        // pioche normale (1) + Mercury (1)
        assertEquals(deck - 2, d.where(0, ZoneType.DECK, c -> true).size());
    }

    @Test
    void mercuryDoesNotDrawWhenTheHandWasNotEmpty() {
        RealDuel d = new RealDuel();
        d.monster("The Agent of Wisdom - Mercury", 0);
        d.advanceTo(2, Phase.MAIN1);
        int deck = d.where(0, ZoneType.DECK, c -> true).size();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(deck - 1, d.where(0, ZoneType.DECK, c -> true).size(), "seulement la pioche normale");
    }

    @Test
    void venusPaysLifePointsToSummonShineBallFromDeckOrHand() {
        RealDuel d = new RealDuel();
        CardInstance venus = d.monster("The Agent of Creation - Venus", 0);
        CardInstance ball = d.deck("Mystical Shine Ball", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, venus);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(ball.uid).zone());
        assertEquals(7500, d.lp(0));
    }

    @Test
    void venusNeedsAShineBall() {
        RealDuel d = new RealDuel();
        CardInstance venus = d.monster("The Agent of Creation - Venus", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, venus));
    }
}
