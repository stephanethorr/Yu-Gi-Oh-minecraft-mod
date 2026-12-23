package com.ygocraft.core;

import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** Audit de fidélité : LOB. */
class AuditLobTest {

    @Test
    void trapHoleSparesAMonsterTurnedFaceDownInResponse() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("Trap Hole", 1), book = d.hand("Book of Moon", 0);
        CardInstance jinzo = d.hand("7 Colored Fish", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(jinzo.uid, java.util.List.of()));
        d.untilOffered(1, hole);
        d.activate(1, hole, d.e.state().card(jinzo.uid));
        d.untilOffered(0, book);
        d.activate(0, book, d.e.state().card(jinzo.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(jinzo.uid).zone(), "plus face recto : pas détruit");
    }

    @Test
    void trapHoleSparesAMonsterDroppedBelow1000Atk() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("Trap Hole", 1), mst = d.hand("Mystical Space Typhoon", 0);
        CardInstance fish = d.hand("Mystical Sheep #2", 0), forest = d.hand("Forest", 0);   // 800 + 200
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, forest);
        d.settle();
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(fish.uid, java.util.List.of()));
        d.untilOffered(1, hole);
        d.activate(1, hole, d.e.state().card(fish.uid));
        d.untilOffered(0, mst);
        d.activate(0, mst, d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> true).isEmpty()
                ? d.where(0, ZoneType.FIELD_ZONE, c -> true).getFirst() : d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> true).getFirst());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(fish.uid).zone(), "800 ATK à la résolution : pas détruit");
    }

    @Test
    void armedNinjaRevealsASetTrapAndLeavesIt() {
        RealDuel d = new RealDuel();
        CardInstance ninja = d.monster("Armed Ninja", 0, BattlePosition.FACE_DOWN_DEFENSE), trap = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        flip(d, ninja);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertTrue(d.events(DuelEvent.CardRevealed.class).stream().anyMatch(e -> e.uid() == trap.uid), "montrée");
    }

    @Test
    void reaperRevealsASetSpellAndLeavesIt() {
        RealDuel d = new RealDuel();
        CardInstance reaper = d.monster("Reaper of the Cards", 0, BattlePosition.FACE_DOWN_DEFENSE), spell = d.setCard("Pot of Greed", 1);
        d.advanceTo(1, Phase.MAIN1);
        flip(d, reaper);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell));
        assertTrue(d.events(DuelEvent.CardRevealed.class).stream().anyMatch(e -> e.uid() == spell.uid), "montrée");
    }

    private static void flip(RealDuel d, CardInstance monster) {
        d.ok(0, new com.ygocraft.engine.action.Action.FlipSummon(monster.uid));
        d.settle();
    }
}
