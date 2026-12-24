package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Interactions entre les lots CRMS → DTP2 vague 2, après la fusion. */
class InteractionsCrmsTest {
    /** Lots A × B : Night Wing Sorceress permet d'activer (et de résoudre) Assault Mode Activate le tour de sa Pose. */
    @Test
    void nightWingSorceressAndAssaultModeActivateResolveTheTurnItIsSet() {
        RealDuel d = turn(3);
        d.monster("Night Wing Sorceress", 0);
        CardInstance stardust = d.monster("Stardust Dragon", 0), upgrade = onDeck(d, "Stardust Dragon/Assault Mode", 0);
        CardInstance mode = d.hand("Assault Mode Activate", 0);
        d.ok(0, new Action.SetSpellTrap(mode.uid));
        d.activate(0, d.e.state().card(mode.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, stardust));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, upgrade));
    }

    /** Lots G × H : deux baisses de Niveau (Level Retuner et Star Blast) se cumulent, et seule celle de Star Blast expire. */
    @Test
    void levelReductionsFromTwoLotsStack() {
        RealDuel d = turn(3);
        CardInstance skull = d.monster("Summoned Skull", 0);                  // Niveau 6
        CardInstance retuner = d.setCard("Level Retuner", 0);
        d.activate(0, retuner, skull);
        for (int i = 0; i < 6 && !(d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards); i++)
            d.ok(((com.ygocraft.engine.decision.PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
        d.settle();
        int after = d.e.effectiveLevel(now(d, skull));
        assertTrue(after == 4 || after == 5, "Level Retuner : -1 ou -2, obtenu " + after);
        CardInstance blast = d.hand("Star Blast", 0);
        d.activate(0, blast);
        option(d, 0);                                              // 500 LP : -1
        pick(d, now(d, skull));
        d.settle();
        int both = d.e.effectiveLevel(now(d, skull));
        assertTrue(both < after, "Star Blast s'ajoute : " + both);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(after, d.e.effectiveLevel(now(d, skull)), "seul Star Blast expire à la End Phase");
    }

    /** Correction moteur : un déclencheur d'End Phase se résout avant la défausse de la limite de main. */
    @Test
    void handLimitDiscardStillHappensOnceTheEndPhaseTriggerHasResolved() {
        RealDuel d = turn(3);
        for (int i = 0; i < 4; i++) d.hand("Kuriboh", 0);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(6, d.e.state().player(0).hand().size(), "main ramenée à la limite");
    }

    /** Red Ogre : autant de cibles que de cartes envoyées, ni plus ni moins (signalé par le lot B). */
    @Test
    void redOgreTargetsExactlyAsManyCardsAsItSent() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Sangan", 0), b = d.monster("Kuriboh", 0), ogre = d.hand("Red Ogre", 0);
        CardInstance cost = d.hand("Gil Garth", 0), foe = d.monster("Celtic Guardian", 1), other = d.monster("Summoned Skull", 1);
        normal(d, 0, ogre, a, b);
        d.toTrigger(ogre);
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(ogre.uid, t.trigger().effectKey(), java.util.List.of()));
        pick(d, cost);
        assertFalse(d.submit(0, new Action.Select(java.util.List.of(foe.uid, other.uid))).accepted(), "1 carte envoyée : 1 cible");
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    /** Fuzz : un Piège détruit au combat (Piège Monstre) puis relu au Cimetière n'a pas d'ATK : 0, pas de NPE (Guardian Angel Joan). */
    @Test
    void originalStatsOfANonMonsterCardAreZero() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Level Retuner", 0);
        assertEquals(0, trap.originalAtk());
        assertEquals(0, trap.originalDef());
    }
}
