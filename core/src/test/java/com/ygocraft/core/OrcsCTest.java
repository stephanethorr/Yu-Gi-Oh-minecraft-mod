package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PgdBatchDTest.neverOffered;
import static com.ygocraft.core.PhswCTest.clean;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ORCS et cartes hors extension, lot C. */
class OrcsCTest {

    @Test
    void tranceArchfiendDiscardsAFiendForAtkAndRecallsABanishedDark() {
        RealDuel d = clean(3);
        CardInstance trance = d.monster("Trance Archfiend", 0);
        assertFalse(d.canUse(0, trance), "pas de Démon en main");
        CardInstance fiend = d.hand("Summoned Skull", 0), dark = d.banished("Dark Magician", 0);
        d.activate(0, trance);
        GaovCTest.answer(d, fiend);
        d.settle();
        assertEquals(2000, d.atk(trance));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fiend));
        assertFalse(d.canUse(0, trance), "une fois par tour");
        d.endTurn();
        assertEquals(1500, d.atk(trance));
        d.activate(1, d.hand("Smashing Ground", 1));
        d.passAll();
        fire(d, trance, "recall", dark);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dark));
    }

    @Test
    void supremacySunComesBackInTheNextStandbyByDiscarding() {
        RealDuel d = clean(3);
        CardInstance sun = d.hand("The Supremacy Sun", 0), a = d.monster("Battle Ox", 0), b = d.monster("Gemini Elf", 0);
        normal(d, 0, sun, a, b);
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sun));
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(sun.uid)).orElse(false), "pas d'autre Invocation Spéciale");
        CardInstance fodder = d.hand("Sangan", 0);
        d.toTrigger(sun);
        assertEquals(4, d.e.state().turnNumber());
        d.ok(0, new Action.Activate(sun.uid, "dawn", java.util.List.of()));
        GaovCTest.answer(d, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sun));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
    }

    @Test
    void eclipseWyvernBanishesADragonThenReturnsItWhenBanished() {
        RealDuel d = clean(3);
        CardInstance wyv = d.monster("Eclipse Wyvern", 0), big = d.deck("Blue-Eyes White Dragon", 0);
        d.deck("Alexandrite Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, big));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wyv));
        CardInstance cost = d.hand("Black Luster Soldier - Envoy of the Beginning", 0);
        procedure(d, 0, cost, now(d, wyv), d.grave("Dark Magician", 0));
        fire(d, wyv, "recover");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, big));
    }

    @Test
    void shrineSummonsAWindMonsterWithNegatedEffects() {
        RealDuel d = clean(3);
        CardInstance shrine = field(d, "Shrine of Mist Valley", 0), gone = d.monster("Baby Dragon", 0);
        CardInstance next = d.deck("Spirit of the Breeze", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, shrine, "gust");
        GaovCTest.answer(d, next);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gone));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(8000, d.lp(0), "effet annulé : aucun gain de LP");
    }

    @Test
    void shrineIgnoresBattleDestruction() {
        RealDuel d = clean(3);
        CardInstance shrine = field(d, "Shrine of Mist Valley", 0), weak = d.monster("Baby Dragon", 0);
        d.deck("Harpie Lady", 0);
        attack(d, weak, d.monster("Blue-Eyes White Dragon", 1));
        neverOffered(d, shrine, "gust");
    }

    @Test
    void purplythornyComesWhenYourMonsterDies() {
        RealDuel d = clean(3);
        CardInstance dragon = d.hand("Interplanetarypurplythorny Dragon", 0);
        d.monster("Battle Ox", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, dragon, "descend");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test
    void purplythornyIgnoresTheOpponentsMonsters() {
        RealDuel d = clean(3);
        CardInstance dragon = d.hand("Interplanetarypurplythorny Dragon", 0);
        d.monster("Battle Ox", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        neverOffered(d, dragon, "descend");
        assertEquals(ZoneType.HAND, zone(d, dragon));
    }

    @Test
    void quickSpanKnightWeakensAfterASynchro() {
        RealDuel d = clean(3);
        CardInstance knight = d.monster("Quick-Span Knight", 0), other = d.monster("Hane-Hane", 0);
        CardInstance synchro = extra(d, "Magical Android", 0), ox = d.monster("Battle Ox", 1);
        d.synchro(0, synchro, knight, other);
        d.toTrigger(knight);
        d.ok(0, new Action.Activate(knight.uid, "span", java.util.List.of(ox.uid)));
        d.settle();
        assertEquals(1200, d.atk(ox));
    }

    @Test
    void apocralyphDiscardsToRecoverADragon() {
        RealDuel d = clean(3);
        CardInstance apo = d.monster("Divine Dragon Apocralyph", 0), dragon = d.grave("Blue-Eyes White Dragon", 0);
        assertFalse(d.canUse(0, apo), "rien à défausser");
        CardInstance card = d.hand("Battle Ox", 0);
        d.activate(0, apo, dragon);
        GaovCTest.answer(d, card);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
        assertFalse(d.canUse(0, apo), "une fois par tour");
    }

    @Test
    void testudoBlocksSmallSpecialSummonsForBothPlayers() {
        RealDuel d = clean(3);
        d.monster("Numen erat Testudo", 0);
        CardInstance small = d.grave("Battle Ox", 0), foe = d.grave("Battle Ox", 1), big = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var targets = d.offer(0, reborn).orElseThrow().targetCandidates();
        assertTrue(targets.contains(big.uid));
        assertFalse(targets.contains(small.uid));
        assertFalse(targets.contains(foe.uid));
    }
}
