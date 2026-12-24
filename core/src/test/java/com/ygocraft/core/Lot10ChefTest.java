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
}
