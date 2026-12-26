package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.OrcsFTest.cast;
import static com.ygocraft.core.OrcsFTest.main;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ORCS lot F : Musto, les Génies Xyz, Queen Dragun Djinn, Constellar Belt, Aquamirror Cycle. */
class OrcsFDjinnTest {
    private static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    /** Invocation Xyz de {@code name} avec 2 monstres du Niveau donné, pour le joueur du tour. */
    private static CardInstance xyz(RealDuel d, String name, String material) {
        int p = d.e.state().turnPlayer();
        CardInstance x = extra(d, name, p);
        CardInstance a = d.monster(material, p), b = d.monster(material, p);
        d.ok(p, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.ok(p, new Action.Select(List.of(0)));
        d.settle();
        return x;
    }

    private static CardInstance rank3(RealDuel d, String name) { return xyz(d, name, "Gishki Diviner"); }

    private static CardInstance rank4(RealDuel d, String name) { return xyz(d, name, "Gene-Warped Warwolf"); }

    private static int units(RealDuel d, CardInstance x) { return d.e.state().card(x.uid).overlayUnits().size(); }

    private static void detachThen(RealDuel d, CardInstance... targets) {
        d.passThenPick(d.e.state().card(targets[0].uid).overlayUnits().getFirst());
    }

    private static boolean inDeck(RealDuel d, int p, String name) {
        return d.e.state().player(p).deck().stream().anyMatch(c -> c.data.name().equals(name));
    }

    @Test
    void mustoShufflesAGustoAndNegatesAMonsterUntilTheEndPhase() {
        RealDuel d = main(1);
        CardInstance musto = d.monster("Musto, Oracle of Gusto", 0);
        CardInstance gusto = d.grave("Gusto Gulldo", 0);
        CardInstance lyla = d.monster("Lyla, Lightsworn Sorceress", 1);
        CardInstance backrow = d.setCard("Mirror Force", 0);
        d.activate(0, musto, gusto, lyla);
        d.passAll();
        assertTrue(inDeck(d, 0, "Gusto Gulldo"));
        assertFalse(d.canUse(0, musto));
        d.endTurn();
        d.activate(1, lyla, backrow);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, backrow));
    }

    @Test
    void mustoNegationStopsAMonsterEffectThisTurn() {
        RealDuel d = main(1);
        CardInstance musto = d.monster("Musto, Oracle of Gusto", 0);
        CardInstance gusto = d.grave("Gusto Gulldo", 0);
        CardInstance lyla = d.monster("Lyla, Lightsworn Sorceress", 0);
        CardInstance backrow = d.setCard("Mirror Force", 1);
        d.activate(0, musto, gusto, lyla);
        d.passAll();
        d.activate(0, lyla, backrow);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, backrow));
    }

    @Test
    void muzurhythmDoublesTheAttackOfAnAttackingDjinnXyz() {
        RealDuel d = main(3);
        CardInstance m = rank3(d, "Muzurhythm the String Djinn");
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        attack(d, m, foe);
        d.untilOffered(0, m);
        d.activate(0, m);
        detachThen(d, m);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(8000 - 1000, d.lp(1));
        assertEquals(1, units(d, m));
    }

    @Test
    void muzurhythmDoesNothingOnADirectAttack() {
        RealDuel d = main(3);
        CardInstance m = rank3(d, "Muzurhythm the String Djinn");
        attack(d, m, null);
        d.assertNeverOffered(0, m);
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
    }

    @Test
    void temtempoDetachesFromTheOpponentAndBoostsDjinn() {
        RealDuel d = main(3);
        CardInstance mine = rank3(d, "Temtempo the Percussion Djinn");
        CardInstance theirs = rank4(d, "Maestroke the Symphony Djinn");
        d.e.state().card(theirs.uid).overlayUnits().forEach(u -> assertNotNull(u));
        d.e.state().moveCard(theirs, ZoneType.MONSTER_ZONE, 1, d.e.state().player(1).freeMonsterZone());
        d.activate(0, mine, theirs);
        d.passThenPick(d.e.state().card(mine.uid).overlayUnits().getFirst(),        // coût, puis le Matériel adverse
                d.e.state().card(theirs.uid).overlayUnits().get(1));
        d.settle();
        assertEquals(1, units(d, theirs));
        assertEquals(2200, d.atk(mine));
        assertEquals(1, units(d, mine));
    }

    @Test
    void melomelodyGivesADjinnXyzASecondAttack() {
        RealDuel d = main(3);
        CardInstance melo = rank3(d, "Melomelody the Brass Djinn");
        d.activate(0, melo, melo);
        detachThen(d, melo);
        d.settle();
        attack(d, melo, null);
        d.settle();
        attack(d, melo, null);
        d.settle();
        assertEquals(8000 - 2800, d.lp(1));
    }

    @Test
    void maestrokeFlipsAMonsterFaceDownAndSparesDjinnByDetaching() {
        RealDuel d = main(1);
        CardInstance m = rank4(d, "Maestroke the Symphony Djinn");
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, m, foe);
        detachThen(d, m);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, foe).position());
        cast(d, 0, "Dark Hole");
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, m));
        assertEquals(0, units(d, m));
    }

    @Test
    void queenDragunProtectsOtherDragonsAndRevivesOne() {
        RealDuel d = main(3);
        CardInstance q = rank4(d, "Queen Dragun Djinn");
        CardInstance dead = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance small = d.grave("Exploder Dragon", 0);
        var offer = d.offer(0, q).orElseThrow();
        assertFalse(offer.targetCandidates().contains(small.uid));
        d.activate(0, q, dead);
        d.passAll();
        d.choose(d.e.state().card(q.uid).overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dead));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dead.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void queenDragunDoesNotProtectItself() {
        RealDuel d = main(3);
        CardInstance q = rank4(d, "Queen Dragun Djinn");
        CardInstance dragon = d.monster("Exploder Dragon", 0);
        attack(d, dragon, d.monster("Blue-Eyes White Dragon", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dragon));
        attack(d, q, d.monster("Blue-Eyes White Dragon", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, q));
    }

    private static boolean negatedByJudgment(boolean belt) {
        RealDuel d = main(1);
        CardInstance lyla = d.monster("Lyla, Lightsworn Sorceress", 0);
        CardInstance backrow = d.setCard("Mirror Force", 1);
        CardInstance solemn = d.setCard("Divine Wrath", 1);
        CardInstance fee = d.hand("Beaver Warrior", 1);
        if (belt) { d.activate(0, d.hand("Constellar Belt", 0)); d.passAll(); }
        d.activate(0, lyla, backrow);
        d.windowFor(1);
        d.activate(1, solemn);
        d.passThenPick(fee);
        d.settle();
        return zone(d, lyla) == ZoneType.GRAVEYARD && zone(d, backrow) == ZoneType.SPELL_TRAP_ZONE;
    }

    @Test
    void constellarBeltStopsTheNegationOfLightMonsterActivations() {
        assertTrue(negatedByJudgment(false));
        assertFalse(negatedByJudgment(true));
    }

    @Test
    void aquamirrorCycleSwapsOneWaterMonsterForTwo() {
        RealDuel d = main(1);
        CardInstance field = d.monster("Gishki Marker", 0);
        CardInstance a = d.grave("Gishki Beast", 0), b = d.grave("Gishki Abyss", 0);
        CardInstance fire = d.grave("Laval Miller", 0);
        CardInstance trap = d.setCard("Aquamirror Cycle", 0);
        assertFalse(d.offer(0, trap).orElseThrow().targetCandidates().contains(fire.uid));
        d.activate(0, trap, field, a, b);
        d.passAll();
        assertTrue(inDeck(d, 0, "Gishki Marker"));
        assertEquals(ZoneType.HAND, z(d, a));
        assertEquals(ZoneType.HAND, z(d, b));
    }

    @Test
    void aquamirrorCycleFailsIfTheFieldMonsterIsGone() {
        RealDuel d = main(1);
        CardInstance field = d.monster("Gishki Marker", 0);
        CardInstance a = d.grave("Gishki Beast", 0), b = d.grave("Gishki Abyss", 0);
        CardInstance trap = d.setCard("Aquamirror Cycle", 0);
        CardInstance force = d.setCard("Raigeki Break", 1);
        CardInstance fee = d.hand("Beaver Warrior", 1);
        d.activate(0, trap, field, a, b);
        d.windowFor(1);
        d.activate(1, force, field);
        d.passThenPick(fee);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertEquals(ZoneType.GRAVEYARD, z(d, b));
    }
}
