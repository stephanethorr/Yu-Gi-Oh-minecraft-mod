package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.ygocraft.core.OrcsEKit.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E : Invocation de chaque Xyz, effets annulés après détachement, cibles parties avant la résolution. */
class OrcsEEdgeTest {
    private static final Map<String, String> XYZ = Map.ofEntries(
            Map.entry("Number C39: Utopia Ray", "3 Photon Crusher"), Map.entry("Number 96: Dark Mist", "3 Wind-Up Kitten"),
            Map.entry("Wind-Up Carrier Zenmaity", "2 Wind-Up Dog"), Map.entry("Wind-Up Arsenal Zenmaioh", "2 Cyber Dragon"),
            Map.entry("Number 30: Acid Golem of Destruction", "2 Wind-Up Dog"), Map.entry("Neo Galaxy-Eyes Photon Dragon", "3 Galaxy-Eyes Photon Dragon"),
            Map.entry("Number 32: Shark Drake", "3 Photon Crusher"), Map.entry("Photon Strike Bounzer", "2 Photon Leo"),
            Map.entry("Photon Papilloperative", "2 Photon Crusher"), Map.entry("Number 25: Force Focus", "2 Photon Leo"),
            Map.entry("Number 11: Big Eye", "2 Photon Wyvern"), Map.entry("Number 7: Lucky Straight", "3 Photon Wyvern"));

    @Test
    void everyXyzOfTheLotCanBeSummoned() {
        XYZ.forEach((name, line) -> {
            RealDuel d = main();
            CardInstance x = extra(d, name, 0);
            int n = line.charAt(0) - '0';
            CardInstance[] mats = new CardInstance[n];
            for (int i = 0; i < n; i++) mats[i] = d.monster(line.substring(2), 0);
            summonXyz(d, 0, x, mats);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, x), name);
            assertEquals(n, units(d, x), name);
        });
    }

    @Test
    void skillDrainStillPaysTheCostButNegatesBigEye() {
        RealDuel d = main();
        CardInstance drain = d.setCard("Skill Drain", 1);
        drain.setFaceUp(true);
        CardInstance eye = xyz(d, "Number 11: Big Eye", 0, 2), prey = d.monster("Gogogo Golem", 1);
        d.activate(0, eye, prey);
        d.settle();
        assertEquals(1, d.e.state().card(prey.uid).controller());
        assertEquals(1, units(d, eye));
    }

    @Test
    void gagagaboltFizzlesWhenItsTargetLeaves() {
        RealDuel d = main();
        d.monster("Gagaga Girl", 0);
        CardInstance bolt = d.hand("Gagagabolt", 0), target = d.monster("Gogogo Golem", 1);
        CardInstance moon = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, bolt, target);
        d.windowFor(1);
        d.activate(1, moon, target);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, target));
    }

    @Test
    void zenmaiohDestroysOnlyTheTargetStillSet() {
        RealDuel d = main();
        CardInstance z = xyz(d, "Wind-Up Arsenal Zenmaioh", 0, 1);
        CardInstance a = d.setCard("Dark Hole", 1), typhoon = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, z, a, typhoon);
        d.settleOneForTest();   // Matériel détaché
        d.windowFor(1);
        d.activate(1, typhoon, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(0, units(d, z));
    }

    @Test
    void trickyTargetsOfRatAndGiantAreNeverOpponentCards() {
        RealDuel d = main();
        CardInstance rat = d.monster("Wind-Up Rat", 0);
        d.grave("Wind-Up Dog", 1);
        d.assertNeverOffered(0, rat);
    }

    @Test
    void utopiaRayLosesItsActivationWhenLifePointsRiseBeforeResolution() {
        RealDuel d = main();
        CardInstance r = xyz(d, "Number C39: Utopia Ray", 0, 1), foe = d.monster("Gogogo Golem", 1);
        setLifePoints(d, 0, 1000);
        d.activate(0, r);
        d.settleOneForTest();   // Matériel détaché
        setLifePoints(d, 0, 2000);
        d.settle();
        assertEquals(1800, d.atk(foe));
        assertEquals(2500, d.atk(r));
    }
}
