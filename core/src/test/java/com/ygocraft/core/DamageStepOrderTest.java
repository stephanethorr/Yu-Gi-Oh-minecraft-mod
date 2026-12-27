package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Ordre du combat (EDOPro) : après le calcul, les détruits restent sur le Terrain ; ils partent à la fin de la Damage Step. */
class DamageStepOrderTest {

    @Test
    void exceptDuringTheDamageStepBlocksFollowUpsOfABattleTrigger() {
        RealDuel d = turn(3);
        CardInstance bug = d.hand("Flying \"C\"", 0);
        CardInstance atk = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance tomato = d.monster("Mystic Tomato", 1);
        d.deck("Sangan", 1);
        attack(d, atk, tomato);
        fire(d, tomato);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
            else if (d.decision() instanceof PendingDecision.PlaceTrigger t) {
                assertNotEquals(bug.uid, t.trigger().uid(), "Flying \"C\" pendant la Damage Step");
                d.ok(t.player(), new Action.Pass());
            } else d.settleOneForTest();
        }
        assertEquals(1, d.e.state().player(1).monsters().size(), "monstre Invoqué par Mystic Tomato");
        assertEquals(ZoneType.HAND, zone(d, bug));
    }

    @Test
    void battleTriggerIsPlacedInsideTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance atk = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance sangan = d.monster("Sangan", 1);
        d.deck("Kuriboh", 1);
        attack(d, atk, sangan);
        d.toTrigger(sangan);
        assertEquals(ZoneType.GRAVEYARD, zone(d, sangan));
        assertEquals(BattleStep.DAMAGE, d.e.state().battleStep());
        assertEquals(DamageStepTiming.END, d.e.state().damageTiming());
    }

    /** Merrowgeist : un maillon après le calcul ; la victime est encore sur le Terrain et ne peut plus être ciblée. */
    private static CardInstance[] merrowgeist(RealDuel d) {
        CardInstance x = extra(d, "Evigishki Merrowgeist", 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(d.monster("Gemini Elf", 0).uid, d.monster("Gemini Elf", 0).uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        return new CardInstance[]{x, d.monster("Sangan", 1)};
    }

    @Test
    void merrowgeistUsesAChainWhileTheVictimIsStillOnTheField() {
        RealDuel d = turn(1);
        CardInstance[] c = merrowgeist(d);
        attack(d, c[0], c[1]);
        fire(d, c[0]);
        pick(d, now(d, c[0]).overlayUnits().getFirst());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c[1]));
        assertEquals(DamageStepTiming.AFTER_CALCULATION, d.e.state().damageTiming());
        d.settle();
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(x -> x.data.name().equals("Sangan")));
    }

    @Test
    void merrowgeistNegatedSendsTheVictimToTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance[] c = merrowgeist(d);
        CardInstance wrath = d.setCard("Divine Wrath", 1);
        CardInstance cost = d.hand("Kuriboh", 1);
        d.deck("Kuriboh", 1);
        attack(d, c[0], c[1]);
        fire(d, c[0]);
        pick(d, now(d, c[0]).overlayUnits().getFirst());
        d.windowFor(1);
        d.activate(1, wrath);
        d.choose(cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, c[1]));
        assertEquals(ZoneType.GRAVEYARD, zone(d, c[0]));
    }
}
