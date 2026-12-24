package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Corrections du chef (session J801 → TSHD). */
class Lot10ChefTest {
    /** Bug trouvé par les bots : un Piège-Monstre détruit au combat n'a pas d'ATK au Cimetière (NPE, Flame Wingman). */
    @Test
    void flameWingmanInflictsNothingForADestroyedTrapMonster() {
        RealDuel d = turn(2);
        CardInstance wing = d.monster("Elemental HERO Flame Wingman", 0), apophis = d.setCard("Embodiment of Apophis", 1);
        d.activate(1, apophis);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        int lp = d.lp(1);
        attack(d, wing, now(d, apophis));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, apophis));
        assertEquals(lp - 500, d.lp(1), "seulement les 500 de combat (2100 contre 1600) : 0 d'effet");
    }

    @Test
    void testHelpersEndTurnAndNeverOffered() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.assertNeverOffered(1, trap);
        d.endTurn();
        assertEquals(3, d.e.state().turnNumber());
    }

    @Test
    void testHelperActivateAndPick() {
        RealDuel d = turn(3);
        CardInstance reborn = d.hand("Reinforcement of the Army", 0), warrior = d.deck("Marauding Captain", 0);
        d.activateAndPick(0, reborn, warrior);
        assertEquals(ZoneType.HAND, zone(d, warrior));
    }
}
