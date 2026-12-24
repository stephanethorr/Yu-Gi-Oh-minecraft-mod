package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Raging Battle et promos, lot A. */
class RgbtATest {
    private static boolean on(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    private static void synchroSummon(RealDuel d, CardInstance s, CardInstance... mats) {
        d.ok(0, new Action.ProcedureSummon(s.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
    }

    @Test
    void synchroConditions() {
        var trident = RealDuel.card("Trident Dragion");
        var exploder = RealDuel.card("Exploder Dragonwing");
        var light = RealDuel.card("Light End Dragon");
        var dark = RealDuel.card("Dark End Dragon");
        var junk = RealDuel.card("Junk Synchron");                              // DARK, Warrior
        var delta = RealDuel.card("Magna Drago");                               // Tuner Dragon
        var blue = RealDuel.card("Blue-Eyes White Dragon");                     // LIGHT Dragon
        var rex = RealDuel.card("Red-Eyes Black Dragon");                       // DARK Dragon
        assertFalse(MaterialRules.synchro(trident, List.of(junk, blue), List.of(2, 8), List.of(true, false)), "Tuner Dragon");
        assertTrue(MaterialRules.synchro(trident, List.of(delta, blue), List.of(2, 8), List.of(true, false)));
        assertFalse(MaterialRules.synchro(exploder, List.of(junk, RealDuel.card("Gemini Elf")), List.of(3, 4), List.of(true, false)), "Dragon");
        assertTrue(MaterialRules.synchro(light, List.of(junk, blue), List.of(0, 8), List.of(true, false)));
        assertFalse(MaterialRules.synchro(light, List.of(junk, rex), List.of(1, 7), List.of(true, false)), "LIGHT");
        assertFalse(MaterialRules.synchro(dark, List.of(junk, blue), List.of(1, 7), List.of(true, false)), "DARK");
        assertTrue(MaterialRules.synchro(dark, List.of(junk, rex), List.of(1, 7), List.of(true, false)));
    }

    @Test
    void tridentDragionDestroysUpToTwoForExtraAttacksAndOnlyBySynchro() {
        RealDuel d = turn(3);
        CardInstance dragion = extra(d, "Trident Dragion", 0), tuner = d.monster("Magna Drago", 0), big = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance a = d.setCard("Mirror Force", 0), b = d.monster("Beaver Warrior", 0);
        synchroSummon(d, dragion, tuner, big);
        fire(d, dragion, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        d.toBattle(3);
        for (int i = 0; i < 3; i++) {
            d.ok(0, new Action.DeclareAttack(dragion.uid, Action.DeclareAttack.DIRECT));
            d.settle();
        }
        assertFalse(d.submit(0, new Action.DeclareAttack(dragion.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void tridentDragionCannotBeRevived() {
        RealDuel d = turn(3);
        CardInstance dead = d.grave("Trident Dragion", 0);
        dead.markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).isEmpty() || !d.offer(0, reborn).get().targetCandidates().contains(dead.uid));
    }

    @Test
    void gishilnodonSwellsWhenASmallFaceUpMonsterDies() {
        RealDuel d = turn(3);
        CardInstance lord = d.monster("Sea Dragon Lord Gishilnodon", 0), small = d.monster("Kuriboh", 1);
        d.activate(0, d.hand("Tribute to the Doomed", 0), small);
        d.settle();
        assertEquals(3000, d.atk(lord));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2300, d.atk(lord));
    }

    @Test
    void gishilnodonIgnoresBigAndFaceDownMonsters() {
        RealDuel d = turn(3);
        CardInstance lord = d.monster("Sea Dragon Lord Gishilnodon", 0), big = d.monster("Gemini Elf", 1), hidden = d.monster("Kuriboh", 1, DOWN);
        d.activate(0, d.hand("Tribute to the Doomed", 0), big);
        d.settle();
        d.activate(0, d.hand("Tribute to the Doomed", 0), hidden);
        d.settle();
        assertEquals(2300, d.atk(lord));
    }

    @Test
    void exploderDragonwingBlowsUpWeakerMonsters() {
        RealDuel d = turn(3);
        CardInstance wing = d.monster("Exploder Dragonwing", 0), foe = d.monster("Gemini Elf", 1);
        attack(d, wing, foe);
        fire(d, wing);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - 1900, d.lp(1), "pas de dommages de combat : le monstre est parti");
    }

    @Test
    void exploderDragonwingDoesNotTriggerAgainstStrongerMonsters() {
        RealDuel d = turn(3);
        CardInstance wing = d.monster("Exploder Dragonwing", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, wing, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wing));
    }

    @Test
    void exploderDragonwingChecksItsAtkAgainAtResolution() {
        RealDuel d = turn(3);
        CardInstance wing = d.monster("Exploder Dragonwing", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance rush = d.setCard("Rush Recklessly", 1);
        attack(d, wing, foe);
        fire(d, wing);
        d.activate(1, rush, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wing));
    }

    @Test
    void lightEndDragonTradesStats() {
        RealDuel d = turn(3);
        CardInstance light = d.monster("Light End Dragon", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, light, foe);
        fire(d, light);
        d.settle();
        assertEquals(2100, d.atk(light));
        assertEquals(8000 - (2100 - 1500), d.lp(1));
    }

    @Test
    void lightEndDragonLossIsPermanentButTheFoesEndsWithTheTurn() {
        RealDuel d = turn(3);
        CardInstance light = d.monster("Light End Dragon", 0), foe = d.monster("Blue-Eyes White Dragon", 1, DEF);
        CardInstance waboku = d.setCard("Waboku", 1);
        attack(d, light, foe);
        fire(d, light);
        d.activate(1, waboku);
        d.settle();
        assertEquals(1500, d.atk(foe));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3000, d.atk(foe));
        assertEquals(2100, d.atk(light));
    }

    @Test
    void lightEndDragonCanUseItWhenAttacked() {
        RealDuel d = turn(2);
        CardInstance light = d.monster("Light End Dragon", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, light);
        fire(d, light);
        d.settle();
        assertTrue(on(d, light));
        assertEquals(8000 - (2100 - 1500), d.lp(1));
    }

    @Test
    void darkEndDragonSendsAMonsterToTheGraveyardOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance end = d.monster("Dark End Dragon", 0), foe = d.monster("Gemini Elf", 1), foe2 = d.monster("Gemini Elf", 1);
        d.activate(0, end, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(2100, d.atk(end));
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.CardDestroyed.class).isEmpty(), "envoyé, pas détruit");
        assertFalse(d.canUse(0, end));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe2));
    }

    @Test
    void chaosEndMasterCallsAStrongLowAttackMonster() {
        RealDuel d = turn(3);
        CardInstance master = d.monster("Chaos-End Master", 0), foe = d.monster("Kuriboh", 1);
        CardInstance heir = onDeck(d, "Doma The Angel of Silence", 0), strong = onDeck(d, "Blue-Eyes White Dragon", 0);
        attack(d, master, foe);
        fire(d, master);
        d.passAll();
        d.settle();
        assertTrue(on(d, heir));
        assertEquals(ZoneType.DECK, zone(d, strong));
    }

    @Test
    void sphereOfChaosIsAlsoLightSurvivesOnceAndSearchesOnTributeSummon() {
        RealDuel d = turn(3);
        CardInstance sphere = d.hand("Sphere of Chaos", 0), fodder = d.monster("Beaver Warrior", 0);
        CardInstance three = onDeck(d, "Kuriboh", 0);
        CardInstance third = onDeck(d, "Speed Warrior", 0);
        onDeck(d, "Junk Synchron", 0);
        normal(d, 0, sphere, fodder);
        fire(d, sphere);
        d.settle();
        assertEquals(1, d.e.state().player(0).hand().stream().filter(c -> c.data.monster() != null && c.data.monster().level() == 3).count());
        assertTrue(d.e.state().player(0).monsters().stream().anyMatch(c -> c.data.name().equals("Sphere of Chaos")));
    }

    @Test
    void sphereOfChaosCountsAsALightMaterialAndSurvivesOneBattleEachTurn() {
        RealDuel d = turn(3);
        CardInstance light = extra(d, "Light End Dragon", 0), sphere = d.monster("Sphere of Chaos", 0), tuner = d.monster("Junk Synchron", 0);
        assertFalse(d.e.synchroOptions(0).isEmpty(), "Sphere (5) + Junk (3) = 8, LUMIÈRE");
        d.toBattle(4);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(1, new Action.DeclareAttack(foe.uid, sphere.uid));
        d.settle();
        assertTrue(on(d, sphere));
        CardInstance second = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(1, new Action.DeclareAttack(second.uid, sphere.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sphere), "une seule fois par tour");
    }

    @Test
    void lightEndDragonDoesNotTriggerOnADirectAttack() {
        RealDuel d = turn(3);
        CardInstance light = d.monster("Light End Dragon", 0);
        attack(d, light, null);
        d.settle();
        assertEquals(2600, d.atk(light));
        assertEquals(8000 - 2600, d.lp(1));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Stardust Dragon/Assault Mode", "Trident Dragion", "Magna Drago", "Blue-Eyes White Dragon", "Sea Dragon Lord Gishilnodon",
                "Exploder Dragonwing", "Dark End Dragon", "Light End Dragon", "Chaos-End Master", "Sphere of Chaos", "Junk Synchron",
                "Kuriboh", "Speed Warrior", "Doma The Angel of Silence", "Stardust Dragon", "Dark Hole", "Monster Reborn", "Tribute to the Doomed"};
        String[] extra = {"Trident Dragion", "Sea Dragon Lord Gishilnodon", "Exploder Dragonwing", "Dark End Dragon", "Light End Dragon", "Stardust Dragon"};
        FocusFuzzTest.run(240, 910000, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) {
                String n = cards[rng.nextInt(cards.length)];
                if (!java.util.Arrays.asList(extra).contains(n)) ids.add(RealDuel.card(n).id());
            }
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(extra).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
