package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Lot H de LTGY, vu du client : boutons proposés, cibles qui brillent, repères et questions traduites. */
class LtgyHWireTest {

    @Test
    void sombreShowsSalvageThenSummonWithOnlyOtherGraveMonsterAsTarget() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance sombre = k.mon("Constellar Sombre", 0);
        CardInstance pollux = k.grave("Constellar Pollux", 0), sheratan = k.grave("Constellar Sheratan", 0);
        CardInstance foreign = k.grave("Mystical Elf", 0);
        k.sync();
        assertTrue(k.offered(0, sombre, "salvage"));
        assertFalse(k.offered(0, sombre, "call"), "le 2e bouton n'apparaît qu'après le premier");
        assertFalse(k.highlighted(0, sombre).contains(foreign.uid));
        k.act(0, sombre, "salvage", sheratan);
        k.pick(0, pollux);
        k.pass();
        k.done();
        assertEquals(ZoneType.HAND, k.zone(sheratan));
        assertTrue(k.offered(0, sombre, "call"));
    }

    @Test
    void sombreInTheGraveyardMarksTheHandMonsterWithOneFewerTribute() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance sombre = k.mon("Constellar Sombre", 0);
        CardInstance virgo = k.hand("Constellar Virgo", 0), skull = k.hand("Summoned Skull", 0);
        CardInstance hole = k.hand("Dark Hole", 0);
        k.sync();
        k.act(0, hole);
        k.pass();
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(sombre));
        assertTrue(k.w.view[0].markersOf(virgo.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.ONE_FEWER_TRIBUTE)));
        assertTrue(k.w.view[0].markersOf(skull.uid).stream().noneMatch(m -> m.key().equals(DuelView.Marker.ONE_FEWER_TRIBUTE)),
                "pas un « Constellar »");
        assertTrue(k.w.view[1].markersOf(virgo.uid).isEmpty(), "rien de caché chez l'adversaire");
    }

    @Test
    void gagagaChildProcedureThenPromptWithOnlyOtherLevelTarget() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance girl = k.mon("Gagaga Magician", 0);
        CardInstance twin = k.mon("Gagaga Child", 0);
        CardInstance child = k.hand("Gagaga Child", 0);
        CardInstance other = k.mon("Summoned Skull", 1);
        k.sync();
        assertTrue(k.procedure(0, child));
        k.send(0, new Action.ProcedureSummon(child.uid, List.of(), Action.ANY_ZONE));
        k.option(0, 0);      // position d'arrivée
        k.pass();
        assertEquals(PromptKind.TRIGGER, k.w.prompt[0].kind());
        assertEquals(List.of(girl.uid), k.highlighted(0, child), "ni l'autre Child (même Niveau), ni l'adverse");
    }

    @Test
    void ambushStandbyPromptThenGraveyardPromptToShrink() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance ambush = k.mon("Heroic Challenger - Ambush Soldier", 0);
        CardInstance lance = k.grave("Heroic Challenger - Double Lance", 0);
        k.sync();
        k.w.advanceTo(2, "MAIN1");
        k.send(1, new Action.NextPhase());
        for (int i = 0; i < 30 && !(k.w.view[0].turnNumber() == 3 && k.w.prompt[0].kind() == PromptKind.TRIGGER); i++) {
            int s = k.w.acting();
            var p = k.w.prompt[s];
            if (p.kind() == PromptKind.OPEN) k.send(s, new Action.NextPhase());
            else if (p.kind() == PromptKind.RESPOND || p.optional()) k.send(s, new Action.Pass());
        }
        k.trigger(0, ambush);
        k.pick(0, lance);
        k.option(0, 0);
        k.trigger(0, ambush);      // depuis le Cimetière : « bannir pour passer Niveau 1 »
        k.pass();
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(ambush));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(lance));
    }

    @Test
    void gentlemanderIsProposedFromHandOnAttack() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance attacker = k.mon("Summoned Skull", 1), mine = k.mon("Mystical Elf", 0);
        CardInstance gent = k.hand("Gentlemander", 0);
        k.sync();
        k.w.advanceTo(4, "BATTLE");
        k.attack(attacker, mine);
        k.trigger(0, gent);
        k.option(0, 0);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(gent));
    }

    @Test
    void simonQuickEffectHighlightsOpponentMonstersOnly() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance simon = k.xyz("CXyz Simon the Great Moral Leader", 0, "Norito the Moral Leader");
        CardInstance foe = k.mon("Summoned Skull", 1), own = k.mon("Mystical Elf", 0);
        k.sync();
        assertTrue(k.offered(0, simon, "sermon"));
        assertEquals(List.of(foe.uid), k.highlighted(0, simon));
    }
}
