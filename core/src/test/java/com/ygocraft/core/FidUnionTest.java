package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** Une Union équipée est une « Equip Card » (EDOPro : elle prend le Type Équipement). */
class FidUnionTest {

    @Test
    void cyberRaiderCanDestroyAnEquippedUnion() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        d.advanceTo(1, Phase.MAIN1);
        MfcUnionTest.equip(d, 0, y, x);
        CardInstance raider = d.hand("Cyber Raider", 0);
        d.ok(0, new Action.NormalSummon(raider.uid, List.of(), Action.ANY_ZONE));
        fire(d, raider, "raider#destroy", y);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, y.zone());
    }

    @Test
    void cyberRaiderCannotEquipAUnionThatDoesNotFitIt() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        d.advanceTo(1, Phase.MAIN1);
        MfcUnionTest.equip(d, 0, y, x);
        CardInstance raider = d.hand("Cyber Raider", 0);
        d.ok(0, new Action.NormalSummon(raider.uid, List.of(), Action.ANY_ZONE));
        PgdBatchDTest.neverOffered(d, raider, "raider#equip");          // Cyber Raider n'est pas un monstre « approprié » pour Y-Dragon Head
    }
}
