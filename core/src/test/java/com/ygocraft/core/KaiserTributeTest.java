package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodBatchBTest.flipUp;
import static org.junit.jupiter.api.Assertions.*;

/** Kaiser Colosseum annulé par Spell Canceller au contrôle, de retour quand Spell Canceller est sacrifié (vu par le fuzz). */
class KaiserTributeTest {
    @Test
    void tributingSpellCancellerUnderKaiserColosseumStillPlacesTheMonster() {
        RealDuel d = new RealDuel();
        d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        flipUp(d, 0, "Kaiser Colosseum");
        CardInstance canceller = d.monster("Spell Canceller", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance skull = d.hand("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(skull.uid, List.of(canceller.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(skull.uid).zone());
    }
}
