package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** BOSH + WIRA, lot F : un test (au moins) par carte. */
class BoshFTest {
    private static RealDuel main3() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static boolean offered(RealDuel d, int p, CardInstance c, String key) { return d.offer(p, c, key).isPresent(); }

    private static int units(RealDuel d, CardInstance c) { return now(d, c).overlayUnits().size(); }

    // ---------------------------------------------------------------- Superheavy Samurai

    @Test
    void magnetCallsASamuraiTurnsToDefenseAndIsTheOnlyAttackTarget() {
        RealDuel d = main3();
        CardInstance magnet = d.hand("Superheavy Samurai Magnet", 0);
        CardInstance flute = d.hand("Superheavy Samurai Flutist", 0);
        CardInstance big = d.hand("Superheavy Samurai Big Benkei", 0);
        normal(d, 0, magnet);
        fire(d, magnet);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flute));
        assertEquals(ZoneType.HAND, zone(d, big), "Niveau 8 : pas invocable");
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, magnet).position());
        d.endTurn();
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, flute.uid)).accepted(), "seul Magnet est attaquable");
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(1, new Action.DeclareAttack(foe.uid, magnet.uid));
    }

    @Test
    void preparedDefenseSummonsOnDamageAndSurvives() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance prep = d.hand("Superheavy Samurai Prepped Defense", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        fire(d, prep);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prep));
        CardInstance hole = d.hand("Dark Hole", 1);
        d.advanceTo(4, Phase.MAIN2);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prep), "ne peut pas être détruite ce tour");
    }

    @Test
    void preparedDefenseNeedsNoSpellTrapInGraveyard() {
        RealDuel d = main3();
        d.grave("Dark Hole", 0);
        CardInstance prep = d.hand("Superheavy Samurai Prepped Defense", 0);
        assertFalse(tryNormal(d, 0, prep));
        d.ok(0, new Action.SetMonster(prep.uid, java.util.List.of(), Action.ANY_ZONE));
        d.endTurn();
        d.endTurn();
        assertFalse(d.submit(0, new Action.FlipSummon(prep.uid)).accepted(), "Invocation Flip interdite");
    }

    @Test
    void jadeIsTributedByOneSamuraiTurnsAndLocksPendulum() {
        RealDuel d = main3();
        CardInstance flute = d.monster("Superheavy Samurai Flutist", 0);
        CardInstance other = d.monster("Gemini Elf", 0);
        CardInstance jade = d.hand("Superheavy Samurai General Jade", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(jade.uid, java.util.List.of(other.uid))).accepted(), "Sacrifice non Samouraï");
        normal(d, 0, jade, flute);
        fire(d, jade);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, jade).position());
        d.endTurn();
        d.endTurn();
        d.toBattle(5);
        int before = d.lp(1);
        d.ok(0, new Action.DeclareAttack(jade.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(before - 2800, d.lp(1), "attaque en Défense avec sa DEF");
    }

    @Test
    void jadeScaleRaisesLevelAndForbidsOtherPendulumSummons() {
        RealDuel d = main3();
        CardInstance jade = d.hand("Superheavy Samurai General Jade", 0);
        d.ok(0, new Action.Activate(jade.uid, d.offer(0, jade).orElseThrow().effectKey(), java.util.List.of()));
        d.settle();
        CardInstance flute = d.monster("Superheavy Samurai Flutist", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        assertFalse(d.offer(0, jade, "pend_jade_level").orElseThrow().targetCandidates().contains(elf.uid));
        d.activate(0, jade, "pend_jade_level", flute);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(now(d, flute)));
        assertFalse(offered(d, 0, jade, "pend_jade_level"), "une fois par tour");
    }

    @Test
    void coralDrawsForTributedSamuraiOncePerTurnAndOnlyWithoutSpellTrapInGrave() {
        RealDuel d = main3();
        CardInstance coral = d.monster("Superheavy Samurai General Coral", 0);
        CardInstance flute = d.monster("Superheavy Samurai Flutist", 0);
        CardInstance drum = d.monster("Superheavy Samurai Drum", 0);
        int before = d.handSize(0);
        d.activate(0, coral, "coral_draw");
        pick(d, flute, drum);
        d.settle();
        assertEquals(before + 2, d.handSize(0));
        d.monster("Superheavy Samurai Drum", 0);
        assertFalse(offered(d, 0, coral, "coral_draw"), "une fois par tour");
        RealDuel e = main3();
        e.grave("Dark Hole", 0);
        CardInstance c2 = e.monster("Superheavy Samurai General Coral", 0);
        assertFalse(offered(e, 0, c2, "coral_draw"));
    }

    @Test
    void coralScaleIsFourWithSpellTrapInGraveAndGrantsASecondAttack() {
        RealDuel d = main3();
        CardInstance coral = d.hand("Superheavy Samurai General Coral", 0);
        d.ok(0, new Action.Activate(coral.uid, d.offer(0, coral).orElseThrow().effectKey(), java.util.List.of()));
        d.settle();
        assertEquals(8, d.e.pendulumScale(coral.uid));
        d.grave("Dark Hole", 0);
        assertEquals(4, d.e.pendulumScale(coral.uid));
        CardInstance big = d.monster("Superheavy Samurai Kabuto", 0);
        CardInstance weak = d.monster("Skull Servant", 1), weak2 = d.monster("Skull Servant", 1);
        attack(d, big, weak);
        fire(d, coral);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        d.ok(0, new Action.DeclareAttack(big.uid, weak2.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak2));
    }

    @Test
    void kyubiAttacksWithDefAndGrowsForSpecialSummonedFoes() {
        RealDuel d = main3();
        CardInstance kyubi = d.monster("Superheavy Samurai Beast Kyubi", 0);
        assertEquals(2500, d.e.effectiveDef(now(d, kyubi)));
        d.endTurn();
        d.hand("Cyber Dragon", 1);
        CardInstance dragon = d.e.state().player(1).hand().getLast();
        d.monster("Gemini Elf", 0);
        procedure(d, 1, dragon);
        d.settle();
        assertEquals(3400, d.e.effectiveDef(now(d, kyubi)));
        d.grave("Dark Hole", 0);
        assertEquals(2500, d.e.effectiveDef(now(d, kyubi)));
    }

    // ---------------------------------------------------------------- Ninjas

    @Test
    void shingetsuProtectsOtherNinjasAndSearchesWhenDestroyed() {
        RealDuel d = main3();
        CardInstance moon = d.monster("Twilight Ninja Shingetsu", 0);
        CardInstance other = d.monster("Strike Ninja", 0);
        CardInstance search = d.deck("White Ninja", 0);
        d.endTurn();
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance bom = d.hand("Book of Moon", 1);
        assertFalse(d.offer(1, bom).orElseThrow().targetCandidates().contains(other.uid));
        assertTrue(d.offer(1, bom).orElseThrow().targetCandidates().contains(moon.uid));
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted());
        d.ok(1, new Action.DeclareAttack(foe.uid, moon.uid));
        fire(d, moon);
        pick(d, search);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, search));
    }

    @Test
    void shingetsuSearchesAfterAnOpponentsEffectButNotHisOwners() {
        RealDuel d = main3();
        CardInstance moon = d.monster("Twilight Ninja Shingetsu", 0);
        d.deck("White Ninja", 0);
        CardInstance mine = d.hand("Dark Hole", 0);
        d.activate(0, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, moon));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        CardInstance moon2 = d.monster("Twilight Ninja Shingetsu", 0);
        d.endTurn();
        CardInstance theirs = d.hand("Dark Hole", 1);
        d.activate(1, theirs);
        fire(d, moon2);
        d.settle();
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("White Ninja")));
    }

    @Test
    void nichirinGuardsOrBoostsOncePerTurn() {
        RealDuel d = main3();
        CardInstance nichi = d.monster("Twilight Ninja Nichirin, the Chunin", 0);
        CardInstance ninja = d.monster("Strike Ninja", 0);
        CardInstance fodder = d.hand("White Ninja", 0);
        d.hand("White Ninja", 0);
        d.activate(0, nichi, "nin_guard");
        pick(d, fodder);
        d.settle();
        assertFalse(offered(d, 0, nichi, "nin_boost"), "un seul des deux effets par tour");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ninja));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nichi));
        d.endTurn();
        d.endTurn();
        CardInstance food = d.hand("Senior Silver Ninja", 0);
        d.activate(0, nichi, "nin_boost");
        pick(d, food);
        d.passAll();
        pick(d, ninja);
        d.settle();
        assertEquals(2700, d.atk(ninja));
        d.endTurn();
        assertEquals(1700, d.atk(ninja));
    }

    @Test
    void getsugaBringsBackTwoNinjasAndTurnsToDefense() {
        RealDuel d = main3();
        CardInstance fodder = d.monster("Strike Ninja", 0);
        CardInstance shogun = d.hand("Twilight Ninja Getsuga, the Shogun", 0);
        CardInstance a = d.grave("White Ninja", 0), b = d.grave("Senior Silver Ninja", 0);
        CardInstance self = d.grave("Twilight Ninja Getsuga, the Shogun", 0);
        normal(d, 0, shogun, fodder);
        d.settle();
        var offer = d.offer(0, shogun, "getsuga_call").orElseThrow();
        assertFalse(offer.targetCandidates().contains(self.uid));
        d.activate(0, shogun, "getsuga_call", a, b);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, shogun).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    // ---------------------------------------------------------------- Pièges / Magies

    @Test
    void solemnStrikeNegatesSpecialSummonsAndMonsterEffectsButNotNormalSummons() {
        RealDuel d = main3();
        CardInstance strike = d.setCard("Solemn Strike", 1);
        CardInstance normalOne = d.hand("Gemini Elf", 0);
        normal(d, 0, normalOne);
        assertFalse(d.canUse(1, strike), "Invocation Normale");
        d.settle();
        CardInstance dragon = d.hand("Cyber Dragon", 0);
        d.monster("Gemini Elf", 1);
        d.e.state().moveCard(normalOne, ZoneType.GRAVEYARD, 0, -1);
        procedure(d, 0, dragon);
        int lp = d.lp(1);
        d.untilOffered(1, strike);
        d.activate(1, strike);
        d.settle();
        assertEquals(lp - 1500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
    }

    @Test
    void solemnStrikeNegatesAMonsterEffect() {
        RealDuel d = main3();
        CardInstance strike = d.setCard("Solemn Strike", 1);
        CardInstance coral = d.monster("Superheavy Samurai General Coral", 0);
        CardInstance flute = d.monster("Superheavy Samurai Flutist", 0);
        int hand = d.handSize(0);
        d.activate(0, coral, "coral_draw");
        pick(d, flute);
        d.activate(1, strike);
        d.settle();
        assertEquals(hand, d.handSize(0));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, coral), "Pendule détruit : Extra Deck");
    }

    @Test
    void twinTwistersDiscardsAndDestroysUpToTwo() {
        RealDuel d = main3();
        CardInstance twin = d.hand("Twin Twisters", 0);
        CardInstance a = d.setCard("Dark Hole", 1), b = d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, twin), "rien à défausser");
        CardInstance fodder = d.hand("Gemini Elf", 0);
        d.ok(0, new Action.Activate(twin.uid, "activate", java.util.List.of(a.uid, b.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    // ---------------------------------------------------------------- Super Quant

    @Test
    void redLayerProcedureRecallsAndRevivesWithoutEffects() {
        RealDuel d = main3();
        CardInstance red = d.hand("Super Quantum Red Layer", 0);
        CardInstance card = d.grave("Super Quantal Mech Ship Magnacarrier", 0);
        procedure(d, 0, red);
        fire(d, red, card);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, card));
        CardInstance blue = d.grave("Super Quantum Blue Layer", 0);
        CardInstance again = d.grave("Super Quantum Red Layer", 0);
        CardInstance search = d.deck("Super Quantum Green Layer", 0);
        CardInstance wipe = d.hand("Dark Hole", 0);
        d.activate(0, wipe);
        d.passAll();
        assertFalse(offered(d, 0, red, "red_recall"));
        d.toTrigger(red);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(again.uid), "pas Red Layer");
        fire(d, red, blue);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blue));
        assertEquals(ZoneType.DECK, zone(d, search), "Blue Layer ne peut pas activer ses effets");
        CardInstance red2 = d.hand("Super Quantum Red Layer", 0);
        assertFalse(d.canUse(0, red2) && d.e.state().player(0).monsters().isEmpty());
    }

    @Test
    void greenLayerSummonsFromHandAndDrawsWhenSent() {
        RealDuel d = main3();
        CardInstance green = d.hand("Super Quantum Green Layer", 0);
        CardInstance blue = d.hand("Super Quantum Blue Layer", 0);
        normal(d, 0, green);
        fire(d, green);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blue));
        CardInstance fodder = d.hand("Super Quantum Red Layer", 0);
        CardInstance other = d.hand("Gemini Elf", 0);
        int size = d.handSize(0);
        CardInstance wipe = d.hand("Dark Hole", 0);
        d.activate(0, wipe);
        fire(d, green);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.HAND, zone(d, other));
        assertEquals(size, d.handSize(0), "1 défaussée, 1 piochée");
    }

    @Test
    void blueLayerSearchesAndRecycles() {
        RealDuel d = main3();
        CardInstance blue = d.hand("Super Quantum Blue Layer", 0);
        CardInstance sword = d.deck("Super Quantal Mech Sword - Magnaslayer", 0);
        CardInstance self = d.deck("Super Quantum Blue Layer", 0);
        normal(d, 0, blue);
        fire(d, blue);
        var q = untilQuestion(d);
        assertFalse(q.candidates().contains(self.uid));
        pick(d, sword);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, sword));
        CardInstance g1 = d.grave("Super Quantum Green Layer", 0), g2 = d.grave("Super Quantum Red Layer", 0);
        CardInstance wipe = d.hand("Dark Hole", 0);
        d.activate(0, wipe);
        fire(d, blue, blue, g1, g2);
        d.settle();
        assertEquals(0, d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().startsWith("Super")).count());
    }

    @Test
    void alphanEqualizesLevels() {
        RealDuel d = main3();
        CardInstance alphan = d.monster("Super Quantal Fairy Alphan", 0);
        CardInstance red = d.monster("Super Quantum Red Layer", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.activate(0, alphan, "alphan_level", red);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, elf)));
        assertEquals(5, d.e.effectiveLevel(now(d, alphan)));
        assertFalse(offered(d, 0, alphan, "alphan_level"));
    }

    @Test
    void alphanRevealsThreeAndOneIsSummoned() {
        RealDuel d = main3();
        CardInstance alphan = d.monster("Super Quantal Fairy Alphan", 0);
        CardInstance r = d.deck("Super Quantum Red Layer", 0), g = d.deck("Super Quantum Green Layer", 0);
        assertFalse(offered(d, 0, alphan, "alphan_reveal"), "2 noms seulement");
        CardInstance b = d.deck("Super Quantum Blue Layer", 0);
        d.activate(0, alphan, "alphan_reveal");
        d.settle();
        long onField = java.util.stream.Stream.of(r, g, b).filter(c -> zone(d, c) == ZoneType.MONSTER_ZONE).count();
        assertEquals(1, onField);
        assertEquals(2, java.util.stream.Stream.of(r, g, b).filter(c -> zone(d, c) == ZoneType.GRAVEYARD).count());
        assertEquals(ZoneType.GRAVEYARD, zone(d, alphan));
    }

    @Test
    void grampulseDestroysSpellTrapAtQuickSpeedOnlyWithBlueAndCannotAttackEmpty() {
        RealDuel d = main3();
        CardInstance g = d.monster("Super Quantal Mech Beast Grampulse", 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(g.uid, Action.DeclareAttack.DIRECT)).accepted(), "sans Matériel");
        d.advanceTo(3, Phase.MAIN2);
        d.materials(g, "Gemini Elf");
        assertTrue(offered(d, 0, g, "gram"));
        assertFalse(offered(d, 0, g, "gram_quick"));
        d.materials(g, "Super Quantum Blue Layer");
        assertFalse(offered(d, 0, g, "gram"));
        d.activate(0, g, "gram_quick", trap);
        pick(d, now(d, g).overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(1, units(d, g));
        assertFalse(offered(d, 0, g, "gram_quick"), "une fois par tour");
    }

    @Test
    void beastAttachesARangerFromHandOrFieldOncePerTurn() {
        RealDuel d = main3();
        CardInstance g = d.monster("Super Quantal Mech Beast Grampulse", 0);
        CardInstance other = d.hand("Super Quantal Fairy Alphan", 0);
        assertFalse(offered(d, 0, g, "gram_attach"), "pas un « Super Quantum »");
        CardInstance red = d.hand("Super Quantum Red Layer", 0);
        d.activate(0, g, "gram_attach");
        d.settle();
        assertEquals(ZoneType.OVERLAY, zone(d, red));
        d.hand("Super Quantum Green Layer", 0);
        assertFalse(offered(d, 0, g, "gram_attach"));
        assertEquals(ZoneType.HAND, zone(d, other));
    }

    @Test
    void aeroborosFlipsAnotherMonsterAndMagnaligerDestroys() {
        RealDuel d = main3();
        CardInstance aero = d.monster("Super Quantal Mech Beast Aeroboros", 0);
        CardInstance liger = d.monster("Super Quantal Mech Beast Magnaliger", 0);
        CardInstance foe = d.monster("Gemini Elf", 1), foe2 = d.monster("Gemini Elf", 1);
        d.materials(aero, "Super Quantum Green Layer");
        d.materials(liger, "Gemini Elf");
        d.activate(0, aero, "aero_quick", foe);
        pick(d, now(d, aero).overlayUnits().getFirst());
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, foe).position());
        assertFalse(offered(d, 0, liger, "liger_quick"), "sans Red Layer");
        d.activate(0, liger, "liger", foe2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe2));
    }

    @Test
    void greatMagnusShufflesByMaterialNamesAndRevivesThreeBeasts() {
        RealDuel d = main3();
        CardInstance king = d.monster("Super Quantal Mech King Great Magnus", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.materials(king, "Gemini Elf", "Gemini Elf");
        assertFalse(offered(d, 0, king, "magnus_shuffle"), "un seul nom");
        d.materials(king, "Skull Servant");
        d.activate(0, king, "magnus_shuffle");
        pick(d, now(d, king).overlayUnits().getFirst());
        d.passAll();
        pick(d, foe);
        d.settle();
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(x -> x.data.name().equals("Gemini Elf")));
        CardInstance a = d.grave("Super Quantal Mech Beast Grampulse", 0), b = d.grave("Super Quantal Mech Beast Aeroboros", 0),
                c = d.grave("Super Quantal Mech Beast Magnaliger", 0);
        for (CardInstance x : Arrays.asList(a, b, c)) x.markProperlySummoned();
        CardInstance wipe = d.hand("Dark Hole", 0);
        d.activate(0, wipe);
        fire(d, king);
        d.settle();
        for (CardInstance x : Arrays.asList(a, b, c)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    @Test
    void greatMagnusFourNamesIsImmuneExceptToSuperQuant() {
        RealDuel d = main3();
        CardInstance king = d.monster("Super Quantal Mech King Great Magnus", 0);
        d.materials(king, "Gemini Elf", "Skull Servant", "Beaver Warrior");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.materials(king, "Celtic Guardian");
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        d.endTurn();
        CardInstance bom = d.hand("Book of Moon", 1);
        d.activate(1, bom, king);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, king).position(), "insensible à Book of Moon");
        d.endTurn();
        CardInstance aero = d.monster("Super Quantal Mech Beast Aeroboros", 0);
        d.materials(aero, "Gemini Elf");
        d.activate(0, aero, "aero", king);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, king).position(), "une carte « Super Quant » l'affecte");
    }

    @Test
    void greatMagnusSixNamesStopsTheOpponentsSearchAndDraws() {
        RealDuel d = main3();
        CardInstance king = d.monster("Super Quantal Mech King Great Magnus", 0);
        d.materials(king, "Gemini Elf", "Skull Servant", "Beaver Warrior", "Celtic Guardian", "Gagagigo");
        d.endTurn();
        CardInstance pot = d.hand("Pot of Greed", 1);
        CardInstance rota = d.hand("Reinforcement of the Army", 1);
        d.deck("Gemini Elf", 1);
        d.deck("Celtic Guardian", 1);
        assertTrue(d.canUse(1, pot));
        d.materials(king, "Krebons");
        assertFalse(d.canUse(1, pot), "pioche bloquée");
        assertFalse(d.canUse(1, rota), "recherche bloquée");
        assertTrue(d.e.state().player(1).hand().contains(rota));
        d.endTurn();
        d.deck("Gemini Elf", 0);
        d.deck("Gemini Elf", 0);
        assertTrue(d.canUse(0, d.hand("Pot of Greed", 0)), "son contrôleur n'est pas bloqué");
    }

    @Test
    void magnacarrierXyzSummonsOverARanger() {
        RealDuel d = main3();
        CardInstance ship = d.hand("Super Quantal Mech Ship Magnacarrier", 0);
        d.activate(0, ship);
        d.settle();
        CardInstance red = d.monster("Super Quantum Red Layer", 0);
        CardInstance fire = extra(d, "Super Quantal Mech Beast Magnaliger", 0);
        CardInstance water = extra(d, "Super Quantal Mech Beast Grampulse", 0);
        assertFalse(offered(d, 0, ship, "carrier_dock"), "rien à défausser");
        CardInstance fodder = d.hand("Gemini Elf", 0);
        d.activate(0, ship, "carrier_dock", red);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fire));
        assertEquals(ZoneType.OVERLAY, zone(d, red));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, water), "Attribut différent");
    }

    @Test
    void magnacarrierCombinesThreeBeastsIntoGreatMagnus() {
        RealDuel d = main3();
        CardInstance ship = d.hand("Super Quantal Mech Ship Magnacarrier", 0);
        d.activate(0, ship);
        d.settle();
        CardInstance a = d.monster("Super Quantal Mech Beast Grampulse", 0);
        d.materials(a, "Super Quantum Blue Layer");
        CardInstance b = d.grave("Super Quantal Mech Beast Aeroboros", 0), c = d.grave("Super Quantal Mech Beast Magnaliger", 0);
        CardInstance king = extra(d, "Super Quantal Mech King Great Magnus", 0);
        d.activate(0, ship, "carrier_combine", a, b, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        assertEquals(4, units(d, king), "les 3 Bêtes et le Matériel de Grampulse");
        assertEquals(ZoneType.GRAVEYARD, zone(d, ship));
    }

    @Test
    void magnaslayerEquipsBoostsPiercesAndTriplesAttacks() {
        RealDuel d = main3();
        CardInstance liger = d.monster("Super Quantal Mech Beast Magnaliger", 0);
        d.materials(liger, "Gemini Elf");
        CardInstance sword = d.setCard("Super Quantal Mech Sword - Magnaslayer", 0);
        CardInstance f1 = d.monster("Skull Servant", 1, BattlePosition.FACE_UP_DEFENSE), f2 = d.monster("Skull Servant", 1),
                f3 = d.monster("Skull Servant", 1);
        d.activate(0, sword, liger);
        d.settle();
        assertEquals(3100, d.atk(liger));
        int lp = d.lp(1);
        d.toBattle(3);
        assertTrue(offered(d, 0, sword, "slayer_triple"));
        d.activate(0, sword, "slayer_triple");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sword));
        assertEquals(2600, d.atk(liger));
        for (CardInstance f : Arrays.asList(f1, f2, f3)) {
            d.ok(0, new Action.DeclareAttack(liger.uid, f.uid));
            d.settle();
        }
        assertEquals(ZoneType.GRAVEYARD, zone(d, f3));
    }

    // ---------------------------------------------------------------- cas limites

    @Test
    void negatedBeastEffectStillPaysItsMaterial() {
        RealDuel d = main3();
        CardInstance liger = d.monster("Super Quantal Mech Beast Magnaliger", 0);
        d.materials(liger, "Gemini Elf");
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.setCard("Skill Drain", 1).setFaceUp(true);
        d.activate(0, liger, "liger", foe);
        d.settle();
        assertEquals(0, units(d, liger));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void magnacarrierDestroyedInChainSummonsNothing() {
        RealDuel d = main3();
        CardInstance ship = d.hand("Super Quantal Mech Ship Magnacarrier", 0);
        d.activate(0, ship);
        d.settle();
        CardInstance red = d.monster("Super Quantum Red Layer", 0);
        CardInstance fire = extra(d, "Super Quantal Mech Beast Magnaliger", 0);
        CardInstance fodder = d.hand("Gemini Elf", 0);
        CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, ship, "carrier_dock", red);
        pick(d, fodder);
        d.activate(1, mst, ship);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, fire));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, red));
    }

    @Test
    void nichirinBoostsDuringTheDamageStep() {
        RealDuel d = main3();
        CardInstance nichi = d.monster("Twilight Ninja Nichirin, the Chunin", 0);
        CardInstance ninja = d.monster("Strike Ninja", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance food = d.hand("White Ninja", 0);
        attack(d, ninja, foe);
        d.untilOffered(0, nichi);
        d.activate(0, nichi, "nin_boost");
        pick(d, food);
        d.passAll();
        pick(d, ninja);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void preparedDefenseStaysInHandWithASpellInGraveyard() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        emptyHand(d, 1);
        d.grave("Dark Hole", 0);
        CardInstance prep = d.hand("Superheavy Samurai Prepped Defense", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, prep));
    }

    @Test
    void magnaslayerNeedsAQuantXyzAndGravesWhenItLeaves() {
        RealDuel d = main3();
        CardInstance sword = d.setCard("Super Quantal Mech Sword - Magnaslayer", 0);
        d.monster("Super Quantum Red Layer", 0);
        assertFalse(d.canUse(0, sword), "pas un Xyz");
        CardInstance liger = d.monster("Super Quantal Mech Beast Magnaliger", 0);
        d.activate(0, sword, liger);
        d.settle();
        CardInstance wipe = d.hand("Dark Hole", 0);
        d.activate(0, wipe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sword));
    }
}
