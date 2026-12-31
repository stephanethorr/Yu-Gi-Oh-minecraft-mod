package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.core.ThsfATest.at;
import static com.ygocraft.core.ThsfATest.main;
import static com.ygocraft.core.ThsfATest.run;
import static org.junit.jupiter.api.Assertions.*;

/** DRL2 lot E. */
class Drl2ETest {
    @Test
    void reverseReuseGivesFlipMonstersToTheOpponentInEitherDefensePosition() {
        RealDuel d = main();
        CardInstance reuse = d.setCard("Reverse Reuse", 0), bug = d.grave("Man-Eater Bug", 0), faith = d.grave("Magician of Faith", 0),
                celt = d.grave("Celtic Guardian", 0);
        var offer = d.offer(0, reuse).orElseThrow();
        assertFalse(offer.targetCandidates().contains(celt.uid), "monstres Flip seulement");
        assertEquals(2, offer.maxTargets());
        d.activate(0, reuse, bug, faith);
        d.passAll();
        option(d, 0);
        option(d, 1);
        d.passAll();
        assertEquals(1, now(d, bug).controller());
        assertEquals(1, now(d, faith).controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, bug).position());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, faith).position());
        assertEquals(0, now(d, bug).owner);
    }

    @Test
    void reverseReuseIsLimitedByTheOpponentsFreeZones() {
        RealDuel d = main();
        CardInstance reuse = d.setCard("Reverse Reuse", 0), bug = d.grave("Man-Eater Bug", 0), faith = d.grave("Magician of Faith", 0);
        for (int i = 0; i < 5; i++) d.monster("Celtic Guardian", 1);
        assertFalse(d.canUse(0, reuse), "Terrain adverse plein");
        d.e.state().moveCard(d.e.state().player(1).monsters().getFirst(), ZoneType.GRAVEYARD, 1, -1);
        var a = d.offer(0, reuse).orElseThrow();
        assertFalse(d.submit(0, new Action.Activate(reuse.uid, a.effectKey(), List.of(bug.uid, faith.uid))).accepted());
        d.activate(0, reuse, bug);
        d.passAll();
        option(d, 0);
        d.passAll();
        assertEquals(1, now(d, bug).controller());
    }

    @Test
    void armBindTributesTwoAndReturnsBothAtYourEndPhase() {
        RealDuel d = main();
        CardInstance bind = d.setCard("Double Magical Arm Bind", 0), c1 = d.monster("Celtic Guardian", 0),
                x = d.monster("Gemini Elf", 1), y = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, bind), "2 Sacrifices nécessaires");
        CardInstance c2 = d.monster("Kuriboh", 0);
        d.activate(0, bind, x, y);
        run(d, c1, c2);
        assertEquals(ZoneType.GRAVEYARD, at(d, c1));
        assertEquals(ZoneType.GRAVEYARD, at(d, c2));
        assertEquals(0, now(d, x).controller());
        assertEquals(0, now(d, y).controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, now(d, x).controller());
        assertEquals(1, now(d, y).controller());
    }

    @Test
    void armBindOnTheOpponentsTurnLastsUntilYourNextEndPhase() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance bind = d.setCard("Double Magical Arm Bind", 0), c1 = d.monster("Celtic Guardian", 0), c2 = d.monster("Kuriboh", 0),
                x = d.monster("Gemini Elf", 1), y = d.monster("Summoned Skull", 1);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, bind, x, y);
        run(d, c1, c2);
        assertEquals(0, now(d, x).controller());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(0, now(d, x).controller(), "encore à vous pendant VOTRE tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, x).controller());
        assertEquals(1, now(d, y).controller());
    }

    @Test
    void armBindDoesNothingIfOneTargetIsGone() {
        RealDuel d = main();
        CardInstance bind = d.setCard("Double Magical Arm Bind", 0);
        d.monster("Celtic Guardian", 0);
        d.monster("Kuriboh", 0);
        CardInstance x = d.monster("Gemini Elf", 1), y = d.monster("Summoned Skull", 1);
        CardInstance r = d.setCard("Raigeki Break", 1);
        d.hand("Kuriboh", 1);
        d.activate(0, bind, x, y);
        d.choose(d.e.state().player(0).monsters().toArray(CardInstance[]::new));
        d.windowFor(1);
        d.activate(1, r, x);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, at(d, x));
        assertEquals(1, now(d, y).controller());
    }
}
