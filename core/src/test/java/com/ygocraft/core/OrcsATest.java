package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ORCS lot A : les Inzektor et les cartes du lot (plus Fiend's Mirror). */
class OrcsATest {
    static RealDuel main() { return TdgsKit.turn(3); }

    /** Équipe {@code name} (pris au Cimetière) au monstre par son effet « une fois par tour ». */
    static CardInstance wear(RealDuel d, CardInstance host, String name) {
        CardInstance c = d.grave(name, host.controller());
        d.activate(host.controller(), host, "inz_equip");
        d.passThenPick(c);
        d.settle();
        return now(d, c);
    }

    static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    // ------------------------------------------------------------------ équipement depuis main / Cimetière

    @Test
    void hornetIsWornAndGivesLevelAndStats() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance hornet = d.hand("Inzektor Hornet", 0);
        d.activate(0, host, "inz_equip");
        d.passThenPick(hornet);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, hornet));
        assertEquals(6, level(d, host));
        assertEquals(1600 + 500, d.atk(host));
        assertEquals(1200 + 200, def(d, host));
        assertFalse(d.canUse(0, host), "une seule fois par tour");
    }

    @Test
    void equipNeedsAnInzektorAndAFreeZone() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        assertTrue(d.offer(0, host, "inz_equip").isEmpty(), "rien à équiper (main de Beaver Warrior)");
        d.hand("Inzektor Hornet", 1);
        assertTrue(d.offer(0, host, "inz_equip").isEmpty(), "celui de l'adversaire ne compte pas");
        d.hand("Inzektor Hornet", 0);
        assertTrue(d.offer(0, host, "inz_equip").isPresent());
        for (int i = 0; i < 5; i++) d.setCard("Mystical Space Typhoon", 0);
        assertTrue(d.offer(0, host, "inz_equip").isEmpty(), "plus de zone Magie/Piège");
    }

    @Test
    void hornetSendsItselfToDestroyACardAndOnlyWhileEquipped() {
        RealDuel d = main();
        CardInstance alone = d.monster("Inzektor Hornet", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        assertTrue(d.offer(0, alone, "inz_destroy").isEmpty(), "pas équipée");
        d.e.state().moveCard(alone, ZoneType.GRAVEYARD, 0, -1);
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance hornet = wear(d, host, "Inzektor Hornet");
        d.activate(0, hornet, "inz_destroy");
        d.passThenPick(foe);
        assertEquals(ZoneType.GRAVEYARD, zone(d, hornet));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(3, level(d, host));
        assertEquals(1600, d.atk(host));
    }

    @Test
    void centipedeSearchesWhenAnEquipGoesToTheGraveyard() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance hornet = wear(d, host, "Inzektor Hornet");
        CardInstance orb = onDeck(d, "Inzektor Orb", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, hornet, "inz_destroy");
        d.passThenPick(foe);
        fire(d, host);
        d.passThenPick(orb);
        assertEquals(ZoneType.HAND, zone(d, orb));
    }

    @Test
    void dragonflySummonsFromDeckButNeverAnotherDragonfly() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Dragonfly", 0);
        CardInstance hornet = wear(d, host, "Inzektor Hornet");
        onDeck(d, "Inzektor Dragonfly", 0);
        CardInstance ant = onDeck(d, "Inzektor Ant", 0);
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, hornet, "inz_destroy");
        d.passThenPick(wolf);
        fire(d, host);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        assertEquals(List.of(ant.uid), ((PendingDecision.SelectCards) d.decision()).candidates());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ant));
    }

    @Test
    void antTakesTheDestructionInstead() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance ant = wear(d, host, "Inzektor Ant");
        CardInstance fissure = d.hand("Fissure", 1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, fissure);
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(List.of(ant.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host), "le monstre survit");
        assertEquals(ZoneType.GRAVEYARD, zone(d, ant));
    }

    @Test
    void hopperDirectAttackAndTheOthersStayStill() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance other = d.monster("Gene-Warped Warwolf", 0);
        d.monster("Gene-Warped Warwolf", 1);
        CardInstance hopper = wear(d, host, "Inzektor Hopper");
        assertEquals(7, level(d, host));
        d.activate(0, hopper, "inz_direct");
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, d.e.state().player(1).monsters().getFirst().uid)).accepted());
        d.ok(0, new Action.DeclareAttack(host.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1600, d.lp(1));
    }

    @Test
    void hopperCannotBeUsedAfterAnotherMonsterAttacked() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance other = d.monster("Gene-Warped Warwolf", 0);
        CardInstance hopper = wear(d, host, "Inzektor Hopper");
        attack(d, other, null);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertTrue(d.offer(0, hopper, "inz_direct").isEmpty());
    }

    // ------------------------------------------------------------------ Giga

    @Test
    void gigaMantisFromHandSetsTheOriginalAtkAndRevivesWhenSent() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance mantis = d.hand("Inzektor Giga-Mantis", 0);
        d.activate(0, mantis, host);
        d.settle();
        assertEquals(2400, d.atk(host));
        CardInstance ant = d.grave("Inzektor Ant", 0);
        d.grave("Inzektor Giga-Mantis", 0);
        CardInstance typhoon = d.setCard("Mystical Space Typhoon", 1);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 5 && !d.canUse(1, typhoon); i++) d.settleOneForTest();
        d.activate(1, typhoon, mantis);
        fire(d, mantis, ant);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ant));
        assertEquals(1600, d.atk(host));
    }

    @Test
    void gigaMantisNeedsAFaceUpInzektorOfYours() {
        RealDuel d = main();
        CardInstance mantis = d.hand("Inzektor Giga-Mantis", 0);
        d.monster("Gene-Warped Warwolf", 0);
        d.monster("Inzektor Ant", 1);
        d.monster("Inzektor Ant", 0, DOWN);
        assertFalse(d.canUse(0, mantis));
    }

    @Test
    void gigaWeevilSetsTheOriginalDef() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Ant", 0);
        CardInstance weevil = d.hand("Inzektor Giga-Weevil", 0);
        d.activate(0, weevil, host);
        d.settle();
        assertEquals(2600, def(d, host));
        assertEquals(200, d.atk(host), "l'ATK ne change pas");
    }

    // ------------------------------------------------------------------ Équipements, Pièges

    @Test
    void zektahawkBoostsAndShutsTheOpponentsSpellTrapsWhenTheEquippedMonsterAttacks() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance other = d.monster("Gene-Warped Warwolf", 0);
        d.equip("Inzektor Axe - Zektahawk", 0, host);
        assertEquals(2600, d.atk(host));
        CardInstance mine = d.setCard("Mystical Space Typhoon", 0);
        CardInstance theirs = d.setCard("Mystical Space Typhoon", 1);
        attack(d, host, null);
        d.windowFor(1);
        assertFalse(d.canUse(1, theirs), "l'adversaire ne peut rien activer pendant l'attaque");
        d.settle();
        assertEquals(8000 - 2600, d.lp(1));
        d.ok(0, new Action.DeclareAttack(other.uid, Action.DeclareAttack.DIRECT));
        d.untilOffered(1, theirs);
        assertNotNull(mine);
    }

    @Test
    void zektahawkOnlyEquipsInzektor() {
        RealDuel d = main();
        d.monster("Gene-Warped Warwolf", 0);
        assertFalse(d.canUse(0, d.hand("Inzektor Axe - Zektahawk", 0)));
    }

    @Test
    void zektkaliberReturnsAnInzektorWhenItLeaves() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Ant", 0);
        CardInstance sword = d.equip("Inzektor Sword - Zektkaliber", 0, host);
        assertEquals(1000, d.atk(host));
        assertEquals(1400, def(d, host));
        CardInstance hornet = d.grave("Inzektor Hornet", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), sword);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, hornet));
    }

    @Test
    void orbNegatesAnEffectTargetingExactlyOneInzektor() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance orb = d.setCard("Inzektor Orb", 0);
        d.activate(0, orb, host);
        d.settle();
        assertEquals(2100, d.atk(host));
        CardInstance fissure = d.hand("Fissure", 1);
        CardInstance book = d.setCard("Book of Moon", 1);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 5 && !d.canUse(1, book); i++) d.settleOneForTest();
        d.activate(1, book, host);
        d.windowFor(0);
        d.activate(0, orb, "orb_negate");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, orb));
        assertTrue(now(d, host).isFaceUp(), "Book of Moon annulé");
        assertEquals(1600, d.atk(host));
        assertNotNull(fissure);
    }

    @Test
    void orbDoesNotAnswerAnEffectAimedElsewhere() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance other = d.monster("Gene-Warped Warwolf", 0);
        CardInstance orb = d.setCard("Inzektor Orb", 0);
        d.activate(0, orb, host);
        d.settle();
        CardInstance book = d.setCard("Book of Moon", 1);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 5 && !d.canUse(1, book); i++) d.settleOneForTest();
        d.activate(1, book, other);
        d.assertNeverOffered(0, orb);
    }

    @Test
    void armorBlastDestroysOneOfYoursAndTwoOfTheirs() {
        RealDuel d = main();
        CardInstance mine = d.monster("Inzektor Ant", 0);
        CardInstance a = d.monster("Gene-Warped Warwolf", 1), b = d.monster("Beaver Warrior", 1);
        CardInstance blast = d.hand("Armor Blast", 0);
        assertFalse(d.submit(0, new Action.Activate(blast.uid, "activate", List.of(mine.uid, a.uid, mine.uid))).accepted());
        d.activate(0, blast, mine, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void armorBlastNeedsTwoOpposingCardsAndAFaceUpInzektor() {
        RealDuel d = main();
        d.monster("Inzektor Ant", 0);
        d.monster("Gene-Warped Warwolf", 1);
        assertFalse(d.canUse(0, d.hand("Armor Blast", 0)));
    }

    @Test
    void variableFormEquipsOneInzektorToAnotherThenSummonsItBackInDefense() {
        RealDuel d = main();
        CardInstance a = d.monster("Inzektor Centipede", 0), b = d.monster("Inzektor Hornet", 0);
        CardInstance form = field(d, "Variable Form", 0);
        d.activate(0, form, "form_equip", a, b);
        d.passThenPick(b);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, b));
        assertEquals(6, level(d, a));
        assertTrue(d.offer(0, form, "form_summon").isEmpty(), "une fois par tour, un seul des deux");
        d.endTurn();
        d.endTurn();
        d.activate(0, form, "form_summon", b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, b).position());
        assertEquals(3, level(d, a));
    }

    // ------------------------------------------------------------------ Exa-Beetle

    private static CardInstance beetle(RealDuel d) {
        CardInstance x = extra(d, "Inzektor Exa-Beetle", 0);
        CardInstance a = d.monster("Inzektor Centipede", 0), b = d.monster("Inzektor Ant", 0);
        wear(d, a, "Inzektor Hornet");
        wear(d, b, "Inzektor Hornet");
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        return x;
    }

    @Test
    void exaBeetleEquipsAGraveyardMonsterAndSendsOneCardEachSide() {
        RealDuel d = main();
        CardInstance warwolf = d.grave("Gene-Warped Warwolf", 1);
        CardInstance x = beetle(d);
        fire(d, x, warwolf);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, warwolf));
        assertEquals(1000 + 1000, d.atk(x));
        assertEquals(1000 + 50, def(d, x));
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, x, warwolf, foe);
        d.passAll();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, warwolf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(1000, d.atk(x));
        assertEquals(1, now(d, x).overlayUnits().size());
    }

    // ------------------------------------------------------------------ autres

    private static CardInstance dice(RealDuel d) {
        CardInstance card = d.setCard("Dicephoon", 0);
        d.activate(0, card);
        d.settle();
        return card;
    }

    @Test
    void dicephoonCoversEveryRoll() {
        boolean one = false, two = false, damage = false;
        for (long seed = 1; seed < 60 && !(one && two && damage); seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(3, Phase.MAIN1);
            CardInstance a = d.setCard("Mystical Space Typhoon", 1), b = d.setCard("Mystical Space Typhoon", 1), c = d.setCard("Fissure", 1);
            dice(d);
            int roll = d.events(DuelEvent.DiceRolled.class).getFirst().value();
            long destroyed = List.of(a, b, c).stream().filter(x -> zone(d, x) == ZoneType.GRAVEYARD).count();
            if (roll == 1 || roll == 6) {
                assertEquals(7000, d.lp(0));
                assertEquals(0, destroyed);
                damage = true;
            } else {
                assertEquals(8000, d.lp(0));
                assertEquals(roll == 5 ? 2 : 1, destroyed, "dé " + roll);
                if (roll == 5) two = true; else one = true;
            }
        }
        assertTrue(one && two && damage, "tous les résultats vus");
    }

    @Test
    void dicephoonNeedsAnotherSpellOrTrap() {
        RealDuel d = main();
        assertFalse(d.canUse(0, d.hand("Dicephoon", 0)));
    }

    @Test
    void katonBanishesAFireToBanishFromTheirGraveyard() {
        RealDuel d = main();
        CardInstance katon = field(d, "Sealing Ceremony of Katon", 0);
        CardInstance theirs = d.grave("Gene-Warped Warwolf", 1);
        assertFalse(d.canUse(0, katon), "aucun monstre FEU");
        CardInstance fire = d.grave("UFO Turtle", 0), fire2 = d.grave("UFO Turtle", 0);
        d.activate(0, katon, theirs);
        d.passThenPick(fire);
        assertEquals(ZoneType.BANISHED, zone(d, fire));
        assertEquals(ZoneType.BANISHED, zone(d, theirs));
        d.grave("Gene-Warped Warwolf", 1);
        assertFalse(d.canUse(0, katon), "une fois par tour");
        assertNotNull(fire2);
    }

    @Test
    void fiendsMirrorIsRitualSummoned() {
        RealDuel d = main();
        CardInstance mirror = d.hand("Fiend's Mirror", 0);
        assertFalse(tryNormal(d, 0, mirror), "Monstre Rituel");
        assertEquals(2100, mirror.data.monster().atk());
    }

    @Test
    void setContinuousTrapsAreFlippedThenTheirEffectsAreOfferedInTheOpponentsTurn() {
        RealDuel d = main();
        CardInstance a = d.monster("Inzektor Centipede", 0), b = d.monster("Inzektor Ant", 0);
        CardInstance form = d.setCard("Variable Form", 0), katon = d.setCard("Sealing Ceremony of Katon", 0);
        d.activate(0, form);
        d.settle();
        d.activate(0, katon);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance theirs = d.grave("Gene-Warped Warwolf", 1), fire = d.grave("UFO Turtle", 0);
        d.ok(1, new Action.NextPhase());
        d.untilOffered(0, katon);
        d.activate(0, katon, theirs);
        d.passThenPick(fire);
        assertEquals(ZoneType.BANISHED, zone(d, theirs));
        d.untilOffered(0, form);
        d.activate(0, form, "form_equip", a, b);
        d.passThenPick(a);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, a));
    }
}
