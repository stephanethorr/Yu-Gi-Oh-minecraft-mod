package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Return of the Duelist, lot D. */
class ReduDTest {
    @Test
    void madoorNeedsThreeBanishedLightAndSurvivesOneBattle() {
        RealDuel d = turn(1);
        CardInstance madoor = d.hand("Lightray Madoor", 0);
        d.banished("Cyber Dragon", 0);
        d.banished("Cyber Dragon", 0);
        d.banished("Gem-Knight Garnet", 0);
        assertFalse(tryProcedure(d, 0, madoor));
        d.banished("Effect Veiler", 0);
        procedure(d, 0, madoor);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, madoor));
        d.e.state().card(madoor.uid).setPosition(BattlePosition.FACE_UP_ATTACK);
        CardInstance foe = d.monster("Gem-Knight Garnet", 1);
        d.toBattle(2);
        attack(d, foe, madoor);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, madoor));
    }

    @Test
    void turnaboutOnlyWithAChangedLevel() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Turnabout", 0), knight = d.monster("Shine Knight", 0), foe = d.monster("Gem-Knight Garnet", 1);
        assertFalse(d.canUse(0, trap), "Niveaux d'origine");
        knight.setPosition(BattlePosition.FACE_UP_DEFENSE);        // Niveau 4
        d.activate(0, trap);
        d.settle();
        assertFalse(now(d, knight).isFaceUp());
        assertFalse(now(d, foe).isFaceUp());
    }

    @Test
    void coldFeetLocksOnlyItsControllerForTheTurn() {
        RealDuel d = turn(1);
        CardInstance cold = d.hand("Cold Feet", 0), pot = d.hand("Pot of Greed", 0), trap = d.hand("Mirror Force", 0);
        CardInstance mine = d.setCard("Jar of Greed", 0), theirs = d.setCard("Jar of Greed", 1), monster = d.hand("Gem-Knight Garnet", 0);
        d.activate(0, cold);
        d.passAll();
        assertFalse(d.canUse(0, pot));
        assertFalse(d.canUse(0, mine));
        assertFalse(d.submit(0, new Action.SetSpellTrap(trap.uid)).accepted());
        assertTrue(d.submit(0, new Action.NormalSummon(monster.uid, java.util.List.of())).accepted(), "les monstres restent libres");
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.canUse(1, theirs) || d.e.activatable(1).stream().anyMatch(a -> a.uid() == theirs.uid), "l'adversaire reste libre");
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.canUse(0, pot), "levé après le tour");
    }

    @Test
    void coldFeetAlsoLocksSpellEffectsFromTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance fusion = d.grave("Gem-Knight Fusion", 0), cold = d.hand("Cold Feet", 0);
        d.grave("Gem-Knight Garnet", 0);
        assertTrue(d.canUse(0, fusion));
        d.activate(0, cold);
        d.settle();
        assertFalse(d.canUse(0, fusion));
    }
}
