package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PtdnTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** PTDN, lot E : Gemini. */
class PtdnBatchETest {

    /** 2e Invocation Normale du Gemini déjà sur le Terrain. */
    private static void awaken(RealDuel d, CardInstance g) {
        d.ok(d.e.state().turnPlayer(), new Action.NormalSummon(g.uid, List.of()));
        d.settle();
    }

    @Test
    void geminiLancerPiercesOnlyOnceAwakened() {
        RealDuel d = new RealDuel();
        CardInstance l = d.monster("Gemini Lancer", 0), wall = def(d, "Mystical Elf", 1);
        d.advanceTo(3, Phase.MAIN1);
        awaken(d, l);
        d.ok(0, new Action.NextPhase());
        d.settle();
        attack(d, 0, l, wall);
        d.settle();
        assertEquals(8000 - (1800 - 2000 > 0 ? 1800 - 2000 : 0), d.lp(1));
        RealDuel d2 = new RealDuel();
        CardInstance l2 = d2.monster("Gemini Lancer", 0), soft = def(d2, "Kuriboh", 1);
        d2.advanceTo(3, Phase.MAIN1);
        awaken(d2, l2);
        d2.ok(0, new Action.NextPhase());
        d2.settle();
        attack(d2, 0, l2, soft);
        d2.settle();
        assertEquals(8000 - (1800 - 200), d2.lp(1));
    }

    @Test
    void gigaplantSummonsAPlantOnceAwakened() {
        RealDuel d = main();
        CardInstance g = d.monster("Gigaplant", 0), plant = d.grave("Regenerating Rose", 0);
        assertFalse(d.canUse(0, g), "endormi : pas d'effet");
        awaken(d, g);
        d.activate(0, get(d, g), "gigaplant");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
    }

    @Test
    void futureSamuraiBanishesToDestroy() {
        RealDuel d = main();
        CardInstance s = d.monster("Future Samurai", 0), foe = d.monster("Dark Horus", 1), fodder = d.grave("Mystical Elf", 0);
        awaken(d, s);
        d.activate(0, get(d, s), "samurai", foe);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void unleashYourPowerAwakensThenSets() {
        RealDuel d = main();
        CardInstance g = d.monster("Gigaplant", 0);
        d.grave("Regenerating Rose", 0);
        d.activate(0, d.hand("Unleash Your Power!", 0));
        d.settle();
        assertTrue(d.canUse(0, get(d, g)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, get(d, g).position());
    }

    @Test
    void geminiTrapHoleWipesTheOpponentWhenAnAwakenedGeminiFalls() {
        RealDuel d = main();
        CardInstance g = d.monster("Gigaplant", 0), hole = d.setCard("Gemini Trap Hole", 0);
        CardInstance foe = d.monster("Dark Horus", 1);
        awaken(d, g);
        d.toBattle(2);
        attack(d, 1, foe, get(d, g));
        d.untilOffered(0, hole);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }
}
