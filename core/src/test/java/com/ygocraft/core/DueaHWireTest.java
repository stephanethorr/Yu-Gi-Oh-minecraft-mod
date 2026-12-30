package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Lot H côté joueur (protocole réseau) : Black Luster Soldier - Envoy of the Evening Twilight et Artifact Chakram. */
class DueaHWireTest {
    @Test
    void eveningTwilightFromTheHandButtonToItsEffect() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance bls = k.hand("Black Luster Soldier - Envoy of the Evening Twilight", 0);
        CardInstance light = k.grave("Mystical Elf", 0), dark = k.grave("Summoned Skull", 0);
        CardInstance victim = k.mon("Celtic Guardian", 1);
        k.sync();
        assertTrue(k.procedure(0, bls), "bouton d'Invocation sur la carte en main");
        assertFalse(k.procedure(1, bls), "rien chez l'adversaire");
        k.send(0, new Action.ProcedureSummon(bls.uid, List.of(), Action.ANY_ZONE));
        k.pick(0, light);
        for (int i = 0; i < 5 && k.zone(bls) != ZoneType.MONSTER_ZONE; i++) k.pass();
        if (k.w.prompt[0].kind() == PromptKind.SELECT) k.option(0, 0);             // position
        k.trigger(0, bls, victim);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(victim));
        assertEquals(ZoneType.BANISHED, k.zone(light));
        assertEquals(ZoneType.GRAVEYARD, k.zone(dark));
    }

    @Test
    void chakramIsOfferedFromTheHandInResponse() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        CardInstance chakram = k.hand("Artifact Chakram", 0), saved = k.set("Mirror Force", 0), target = k.set("Trap Hole", 0);
        CardInstance mst = k.hand("Mystical Space Typhoon", 1);
        k.sync();
        assertFalse(k.offered(0, chakram), "rien à détruire");
        k.act(1, mst, target);
        if (k.w.prompt[1].kind() == PromptKind.RESPOND) k.send(1, new Action.Pass());
        assertTrue(k.offered(0, chakram), "proposé en réponse");
        k.act(0, chakram);
        k.pick(0, saved);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(saved));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(chakram));
    }
}
