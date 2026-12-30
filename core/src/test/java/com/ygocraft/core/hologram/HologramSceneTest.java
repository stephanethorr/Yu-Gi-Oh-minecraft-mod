package com.ygocraft.core.hologram;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.Holo;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HologramSceneTest {
    private static final HologramScene.Side[] SIDES = {
            new HologramScene.Side(0, 64, 0, 0, 1, 1, 1f), new HologramScene.Side(0, 64, 8, 0, -1, 1, 1f)};

    private static DuelView view(int viewer, CardView... cards) {
        return new DuelView(viewer, 1, 0, "MAIN_1", List.of(8000, 8000), List.of(0, 0), List.of(0, 0), List.of(0, 0),
                List.of(cards), List.of());
    }

    @Test
    void faceDownMonsterNeverCarriesItsIdentity() {
        // même si la vue en portait un par erreur : retiré
        var card = new CardView(7, 89631139L, 1, ZoneType.MONSTER_ZONE, 2, BattlePosition.FACE_DOWN_DEFENSE, false, 3000, 2500);
        Holo h = HologramScene.build(view(DuelView.SPECTATOR, card), SIDES).getFirst();
        assertEquals(CardView.HIDDEN, h.cardId());
        assertEquals(0, h.atk());
        assertEquals(0, h.def());
    }

    @Test
    void onlyTheSpectatorViewIsAccepted() {
        assertThrows(IllegalArgumentException.class, () -> HologramScene.build(view(0), SIDES));
    }

    @Test
    void monstersStandInFrontOfTheirSideAndOthersAreIgnored() {
        var left = new CardView(1, 1, 0, ZoneType.MONSTER_ZONE, 0, BattlePosition.FACE_UP_ATTACK, true, 100, 200);
        var theirs = new CardView(2, 1, 1, ZoneType.MONSTER_ZONE, 0, BattlePosition.FACE_UP_DEFENSE, true, 100, 200);
        var spell = new CardView(3, 1, 0, ZoneType.SPELL_TRAP_ZONE, 0, null, true, 0, 0);
        List<Holo> out = HologramScene.build(view(DuelView.SPECTATOR, left, theirs, spell), SIDES);
        assertEquals(2, out.size());
        assertEquals(2, out.get(0).x(), 1e-9);      // camp 0 regarde le sud : sa zone 0 est à sa gauche (+x)
        assertEquals(-2, out.get(1).x(), 1e-9);     // camp 1 regarde le nord : sa zone 0 est à −x
        assertEquals(100, out.get(0).atk());
    }

    @Test
    void messageSurvivesTheWire() throws Exception {
        var msg = new Message.HologramState("d", "classic", "classic_red",
                List.of(new Holo(4, 0, 1, BattlePosition.FACE_DOWN_DEFENSE, 1.5, 64, -2, 90f, 0.5f, 0, 0)),
                List.of(new Message.HoloAttack(4, 1, 2, 3)));
        assertEquals(msg, ProtocolCodec.decode(ProtocolCodec.encode(msg)));
    }
}
