package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** YSDJ, YSDS et Jump 2007 : un test par carte à script (Expressroid, Dreadscythe Harvester, Green Baboon). */
class Lot01Test {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    @Test
    void expressroidReturnsTwoRoidsOnSummon() {
        RealDuel d = main();
        CardInstance express = d.hand("Expressroid", 0);
        CardInstance gyroid = d.grave("Gyroid", 0), drill = d.grave("Drillroid", 0), self = d.grave("Expressroid", 0);
        d.ok(0, new Action.NormalSummon(express.uid, List.of()));
        PgdBatchDTest.fire(d, express, "express", gyroid, drill);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gyroid));
        assertEquals(ZoneType.HAND, zone(d, drill));
        assertEquals(ZoneType.GRAVEYARD, zone(d, self), "Expressroid exclu");
    }

    @Test
    void expressroidNeedsTwoRoids() {
        RealDuel d = main();
        CardInstance express = d.hand("Expressroid", 0);
        d.grave("Gyroid", 0);
        d.grave("Expressroid", 0);
        d.ok(0, new Action.NormalSummon(express.uid, List.of()));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void dreadscytheHarvesterEatsAnInsectUntilTheEndOfTurn() {
        RealDuel d = main();
        CardInstance reaper = d.monster("Dreadscythe Harvester", 0), bug = d.monster("Basic Insect", 0);
        d.activate(0, reaper);
        if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(List.of(bug.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug));
        assertEquals(2800, d.atk(reaper));
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(2300, d.atk(reaper));
    }

    private static void darkHole(RealDuel d) {
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
    }

    private void baboonComesBack(boolean fromGrave) {
        RealDuel d = main();
        CardInstance baboon = fromGrave ? d.grave("Green Baboon, Defender of the Forest", 0) : d.hand("Green Baboon, Defender of the Forest", 0);
        d.monster("Silver Fang", 0);
        int lp = d.lp(0);
        darkHole(d);
        PgdBatchDTest.fire(d, baboon, "baboon");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, baboon));
        assertEquals(lp - 1000, d.lp(0));
    }

    @Test
    void greenBaboonReturnsFromHand() { baboonComesBack(false); }

    @Test
    void greenBaboonReturnsFromGraveyard() { baboonComesBack(true); }

    private static void baboonStays(String victim, int victimOwner, boolean faceUp) {
        RealDuel d = main();
        CardInstance baboon = d.hand("Green Baboon, Defender of the Forest", 0);
        d.monster(victim, victimOwner).setFaceUp(faceUp);
        int lp = d.lp(0);
        darkHole(d);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, baboon));
        assertEquals(lp, d.lp(0));
    }

    @Test
    void greenBaboonIgnoresOtherMonsters() {
        baboonStays("Beaver Warrior", 0, true);        // Bête-Guerrier, pas Bête
        baboonStays("Silver Fang", 1, true);           // Bête adverse
        baboonStays("Silver Fang", 0, false);          // face verso
    }

    @Test
    void greenBaboonDestroyedTogetherWithTheBeastStaysInTheGraveyard() {
        RealDuel d = main();
        CardInstance baboon = d.monster("Green Baboon, Defender of the Forest", 0);
        d.monster("Silver Fang", 0);
        darkHole(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, baboon));
    }

    @Test
    void greenBaboonCannotAnswerABattleDestruction() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance baboon = d.hand("Green Baboon, Defender of the Forest", 0);
        CardInstance fang = d.monster("Silver Fang", 0), skull = d.monster("Summoned Skull", 1);
        d.ok(0, new Action.DeclareAttack(fang.uid, skull.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fang));
        assertEquals(ZoneType.HAND, zone(d, baboon));
    }

    /** Duels de bots avec les nouvelles cartes et de quoi les déclencher. */
    @Test
    void randomPlayersWithLot01CardsNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = java.util.stream.Stream.of("Expressroid", "Dreadscythe Harvester", "Green Baboon, Defender of the Forest",
                "Cyber-Tech Alligator", "Gyroid", "Drillroid", "Cycroid", "Basic Insect", "Silver Fang", "Dark Hole", "Monster Reborn",
                "Smashing Ground", "Book of Moon", "Call of the Haunted", "Macro Cosmos", "DNA Surgery").map(n -> RealDuel.card(n).id()).toList();
        FocusFuzzTest.run(150, 2_007_001, rng -> {
            List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
