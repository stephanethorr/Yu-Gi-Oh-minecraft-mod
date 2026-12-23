package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** Audit de fidélité : MRL. */
class AuditMrlTest {

    @Test
    void jigenBakudanMustBeTributedInYourStandbyPhase() {
        RealDuel d = new RealDuel();
        CardInstance jigen = d.monster("Jigen Bakudan", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(jigen.uid));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, jigen));
    }

    @Test
    void darkZebraAlreadyInDefenseIsNotLocked() {
        RealDuel d = new RealDuel();
        CardInstance zebra = d.monster("Dark Zebra", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.ChangePosition(zebra.uid));
        assertTrue(d.e.state().card(zebra.uid).position().isAttack());
    }

    @Test
    void eatgaboonSparesAMonsterRaisedAbove500() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Eatgaboon", 1), rush = d.hand("Rush Recklessly", 0), weak = d.hand("Petit Moth", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(weak.uid, List.of()));
        d.untilOffered(1, trap);
        d.activate(1, trap, d.e.state().card(weak.uid));
        d.untilOffered(0, rush);
        d.activate(0, rush, d.e.state().card(weak.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
    }

    @Test
    void finalDestinyNeedsACardToDestroy() {
        RealDuel d = new RealDuel();
        CardInstance destiny = d.hand("Final Destiny", 0);
        for (int i = 0; i < 5; i++) d.hand("Kuriboh", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, destiny));
        d.monster("Mystical Elf", 1);
        assertTrue(d.canUse(0, destiny));
    }
}
