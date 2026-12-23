package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Mai 2006 (abonnement Shonen Jump, Championship, Sneak Peek EOJ) : un test par carte. */
class SpecialBatchTTest {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(d.e.state().card(c.uid)); }

    @Test
    void unityAddsTheOriginalDefOfYourMonsters() {
        RealDuel d = main();
        CardInstance stone = d.monster("Giant Soldier of Stone", 0), guard = d.monster("Celtic Guardian", 0);
        CardInstance unity = d.hand("Unity", 0);
        d.activate(0, unity, guard);
        d.settle();
        assertEquals(2000 + 1200, def(d, guard));
        assertEquals(2000, def(d, stone));
    }

    @Test
    void friendshipHalvesTheLifePointsWhenAccepted() {
        RealDuel d = main();
        d.e.state().setLifePoints(0, 1000);
        d.activate(0, d.hand("Yu-Jo Friendship", 0));
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.option.yes");
        assertEquals(4500, d.lp(0));
        assertEquals(4500, d.lp(1));
    }

    @Test
    void friendshipMayBeRefusedUnlessUnityIsShown() {
        RealDuel d = main();
        d.e.state().setLifePoints(0, 1000);
        d.hand("Unity", 0);
        d.activate(0, d.hand("Yu-Jo Friendship", 0));
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.option.no");     // « Unité » non montrée
        PgdBatchATest.option(d, "ygocraft.option.no");     // poignée de main refusée
        assertEquals(1000, d.lp(0));
        d.activate(0, d.hand("Yu-Jo Friendship", 0));
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.option.yes");    // « Unité » montrée : aucune question à l'adversaire
        assertEquals(4500, d.lp(1));
    }

    /** Tour 2 (adversaire) : il Invoque, le joueur 0 répond avec le Jugement. */
    private static RealDuel judged(String inGraveyard, String key) {
        RealDuel d = main();
        d.grave(inGraveyard, 0);
        CardInstance trap = d.setCard("Judgment of the Pharaoh", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Celtic Guardian", 1).uid, List.of()));
        d.activate(0, trap, key);
        d.settle();
        assertEquals(4000, d.lp(0));
        return d;
    }

    @Test
    void judgmentWithFriendshipStopsMonsters() {
        RealDuel d = judged("Yu-Jo Friendship", "pharaoh_yujo");
        CardInstance m = d.hand("Kuriboh", 1), t = d.hand("Trap Hole", 1);
        assertFalse(d.submit(1, new Action.SetMonster(m.uid, List.of())).accepted());
        assertTrue(d.submit(1, new Action.SetSpellTrap(t.uid)).accepted());
    }

    @Test
    void judgmentWithUnityStopsSpellsAndTraps() {
        RealDuel d = judged("Unity", "pharaoh_unity");
        CardInstance pot = d.hand("Pot of Greed", 1), t = d.hand("Trap Hole", 1);
        assertFalse(d.canUse(1, pot));
        assertFalse(d.submit(1, new Action.SetSpellTrap(t.uid)).accepted());
        d.advanceTo(3, Phase.MAIN1);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, pot), "fini avec le tour");
    }

    @Test
    void shrinkHalvesTheOriginalAtkForTheTurn() {
        RealDuel d = main();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.activate(0, d.hand("Shrink", 0), skull);
        d.settle();
        assertEquals(1250, d.atk(skull));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2500, d.atk(skull));
    }

    @Test
    void toonDarkMagicianGirlNeedsToonWorldAndAttacksDirectly() {
        RealDuel d = main();
        CardInstance girl = d.hand("Toon Dark Magician Girl", 0), food = d.monster("Kuriboh", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(girl.uid, List.of(food.uid))).accepted());
        CardInstance world = d.setCard("Toon World", 0);
        world.setFaceUp(true);
        d.grave("Dark Magician", 1);
        d.ok(0, new Action.ProcedureSummon(girl.uid, List.of(food.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl));
        assertEquals(2300, d.atk(girl));
        d.monster("Summoned Skull", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(girl.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2300, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), world);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, girl));
    }
}
