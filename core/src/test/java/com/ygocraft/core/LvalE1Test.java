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

/** LVAL lot E : Chronomaly, Gimmick Puppet, Mystic Macrocarpa Seed. */
class LvalE1Test {
    static final String CARRIER = "Chronomaly Moai Carrier", SPHINX = "Chronomaly Winged Sphinx", TULA = "Chronomaly Tula Guardian",
            BABYLON = "Chronomaly City Babylon", KNOT = "Chronomaly Gordian Knot", MOAI = "Chronomaly Moai",
            DREARY = "Gimmick Puppet Dreary Doll", MAGNET = "Gimmick Puppet Magnet Doll", JUNK = "Junk Puppet", SEED = "Mystic Macrocarpa Seed",
            EGG = "Gimmick Puppet Egg Head", FOE = "Blue-Eyes White Dragon", PLAIN = "Beaver Warrior";

    static RealDuel ready() { RealDuel d = turn(3); emptyHand(d, 0); return d; }

    @Test void moaiCarrierNeedsAnOpponentCardAndAnEmptyOwnSide() {
        RealDuel d = ready();
        CardInstance c = d.hand(CARRIER, 0);
        assertFalse(tryProcedure(d, 0, c), "adversaire sans carte");
        d.setCard("Dark Hole", 1);
        CardInstance mine = d.setCard("Dark Hole", 0);
        assertFalse(tryProcedure(d, 0, c), "je contrôle une carte");
        d.e.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        procedure(d, 0, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test void tulaGuardianNeedsAFaceUpFieldSpellAndIsUnique() {
        RealDuel d = ready();
        CardInstance t = d.hand(TULA, 0), second = d.hand(TULA, 0);
        assertFalse(tryProcedure(d, 0, t));
        field(d, BABYLON, 1);
        procedure(d, 0, t);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertFalse(tryProcedure(d, 0, second), "un seul face recto");
        assertFalse(tryNormal(d, 0, second), "un seul face recto, même en Invocation Normale");
    }

    @Test void wingedSphinxRevivesLevelFiveAndLocksOtherSpecialSummons() {
        RealDuel d = ready();
        CardInstance dead = d.grave(CARRIER, 0);
        d.grave(MOAI + "", 0);
        CardInstance s = d.hand(SPHINX, 0);
        CardInstance junk = d.hand(JUNK, 0);
        d.grave(EGG, 0);
        CardInstance other = d.monster(FOE, 1);
        d.ok(0, new Action.NormalSummon(s.uid, List.of(d.monster(PLAIN, 0).uid)));
        fire(d, s, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertTrue(d.offer(0, junk).isEmpty(), "Gimmick Puppet n'est pas Chronomaly");
        assertNotNull(other);
    }

    @Test void wingedSphinxNotOfferedAfterANonChronomalySpecialSummon() {
        RealDuel d = ready();
        CardInstance egg = d.grave(EGG, 0);
        CardInstance junk = d.hand(JUNK, 0);
        d.grave(CARRIER, 0);
        d.activate(0, junk, egg);
        d.settle();
        CardInstance s = d.hand(SPHINX, 0);
        d.ok(0, new Action.NormalSummon(s.uid, List.of(egg.uid)));
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "Gimmick Puppet déjà Invoqué Spécialement ce tour");
    }

    @Test void babylonBanishesAChronomalyOfTheSameLevel() {
        RealDuel d = ready();
        CardInstance b = field(d, BABYLON, 0);
        CardInstance a = d.grave(CARRIER, 0);
        assertTrue(d.offer(0, b, "babylon").isEmpty(), "seul : rien à bannir de même Niveau");
        CardInstance twin = d.grave(TULA, 0);
        CardInstance knot = d.grave(KNOT, 0);
        var offer = d.offer(0, b, "babylon").orElseThrow();
        assertFalse(offer.targetCandidates().contains(knot.uid), "Niveau 3 seul");
        d.activate(0, b, "babylon", a);
        if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(List.of(twin.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, twin));
        assertTrue(d.offer(0, b, "babylon").isEmpty(), "une fois par tour");
    }

    @Test void gordianKnotTakesTheLevelOfTheSummonedMonster() {
        RealDuel d = ready();
        CardInstance k = d.hand(KNOT, 0), moai = d.hand(CARRIER, 0);
        normal(d, 0, k);
        fire(d, k);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, moai));
        assertEquals(5, d.e.effectiveLevel(now(d, k)));
    }

    @Test void drearyDollRevivesByBanishingAnotherPuppetOncePerTurnFromBothPaths() {
        RealDuel d = ready();
        CardInstance doll = d.grave(DREARY, 0);
        assertTrue(d.offer(0, doll).isEmpty());
        CardInstance egg = d.grave(EGG, 0);
        d.activate(0, doll);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, doll));
        assertEquals(ZoneType.BANISHED, zone(d, egg));
        CardInstance doll2 = d.grave(DREARY, 0);
        d.grave(EGG, 0);
        assertTrue(d.offer(0, doll2).isEmpty(), "une fois par tour (par nom)");
    }

    @Test void drearyDollIsOnlyXyzMaterialForGimmickPuppets() {
        RealDuel d = ready();
        CardInstance a = d.monster(DREARY, 0), b = d.monster(DREARY, 0);
        CardInstance other = extra(d, "Number 15: Gimmick Puppet Giant Grinder", 0);
        CardInstance plain = extra(d, "Alsei, the Sylvan High Protector", 0);
        assertFalse(tryProcedure(d, 0, plain, a, b), "Xyz hors Gimmick Puppet");
        procedure(d, 0, other, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test void magnetDollNeedsOpponentMonsterAndOnlyFaceUpPuppets() {
        RealDuel d = ready();
        CardInstance m = d.hand(MAGNET, 0);
        d.monster(FOE, 1);
        assertFalse(tryProcedure(d, 0, m), "je n'ai aucun monstre (min. 1)");
        CardInstance egg = d.monster(EGG, 0);
        CardInstance other = d.monster(PLAIN, 0);
        assertFalse(tryProcedure(d, 0, m));
        d.e.state().moveCard(other, ZoneType.GRAVEYARD, 0, -1);
        procedure(d, 0, m);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertNotNull(egg);
    }

    @Test void junkPuppetRevivesAPuppetOnlyOncePerTurn() {
        RealDuel d = ready();
        CardInstance j = d.hand(JUNK, 0), j2 = d.hand(JUNK, 0);
        d.grave(PLAIN, 0);
        assertTrue(d.offer(0, j).isEmpty(), "pas de Gimmick Puppet");
        CardInstance egg = d.grave(EGG, 0);
        d.grave(MAGNET, 0);
        d.activate(0, j, egg);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, egg));
        assertTrue(d.offer(0, j2).isEmpty());
    }

    @Test void macrocarpaSeedLowersLevelTwicePerTurnAcrossCopies() {
        RealDuel d = ready();
        CardInstance s = d.monster(SEED, 0), s2 = d.monster(SEED, 0);
        CardInstance t = d.monster(CARRIER, 1);
        CardInstance water = d.monster("Sylvan Marshalleaf", 0);
        var offer = d.offer(0, s, "seed").orElseThrow();
        assertFalse(offer.targetCandidates().contains(water.uid), "TERRE seulement");
        assertTrue(d.offer(0, s, "seed_again").isEmpty(), "le 2e après le 1er");
        d.activate(0, s, "seed", t);
        d.passAll();
        assertEquals(4, d.e.effectiveLevel(now(d, t)));
        d.activate(0, s2, "seed_again", t);
        d.passAll();
        assertEquals(3, d.e.effectiveLevel(now(d, t)));
        assertTrue(d.offer(0, s).isEmpty() && d.offer(0, s2).isEmpty(), "deux fois au plus par tour");
        d.endTurn();
        d.endTurn();
        assertTrue(d.offer(0, s, "seed").isPresent());
    }

    @Test void macrocarpaSeedIsSynchroMaterialOnlyForEarth() {
        RealDuel d = ready();
        CardInstance s = d.monster(SEED, 0), other = d.monster(CARRIER, 0);
        CardInstance earth = extra(d, "Scrap Dragon", 0), wind = extra(d, "Stardust Dragon", 0);
        assertFalse(tryProcedure(d, 0, wind, s, other), "Synchro non TERRE");
        procedure(d, 0, earth, s, other);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, earth));
    }
}
