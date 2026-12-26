package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duel Terminal 7b, lot H. */
class Dt07bHTest {

    @Test
    void sparrowShieldsOthersFromTargetsAndAttacks() {
        RealDuel d = turn(2);
        CardInstance sparrow = d.monster("D.D. Esper Star Sparrow", 0);
        CardInstance other = d.monster("Mystical Elf", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance fissure = d.hand("Book of Moon", 1);
        assertFalse(d.offer(1, fissure).orElseThrow().targetCandidates().contains(other.uid));
        assertTrue(d.offer(1, fissure).orElseThrow().targetCandidates().contains(sparrow.uid));
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void sparrowReturnsFromGraveyardOnDirectAttackAndIsBanishedAfter() {
        RealDuel d = turn(2);
        CardInstance sparrow = d.grave("D.D. Esper Star Sparrow", 0);
        attack(d, d.monster("Summoned Skull", 1), null);
        fire(d, sparrow);
        d.passAll();
        d.settle();
        assertEquals(DEF, now(d, sparrow).position());
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.activate(1, d.hand("Dark Hole", 1));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, sparrow));
    }

    @Test
    void pumaFetchesASparrow() {
        RealDuel d = turn(1);
        CardInstance puma = d.monster("Beast-Warrior Puma", 0);
        d.assertNeverOffered(0, puma);
        CardInstance s = d.grave("D.D. Esper Star Sparrow", 0);
        d.activate(0, puma);
        d.passThenPick(s);
        assertEquals(ZoneType.HAND, zone(d, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d, puma));
    }

    @Test
    void ironhammerNeedsTheThreeAndOpensTheWay() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance h = d.hand("Ironhammer the Giant", 0);
        d.monster("D.D. Esper Star Sparrow", 0);
        d.monster("Beast-Warrior Puma", 0);
        assertFalse(tryProcedure(d, 0, h));
        d.monster("Phoenix Beast Gairuda", 0);
        procedure(d, 0, h);
        d.settle();
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.monster("Summoned Skull", 1);
        assertFalse(d.submit(0, new Action.ChangePosition(h.uid)).accepted());
        d.activate(0, h, "open_way", elf);
        d.passAll();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT));
    }

    @Test
    void jetIronSendsTheFourThenBringsThemBack() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance jet = d.hand("D.D. Jet Iron", 0);
        CardInstance s = d.hand("D.D. Esper Star Sparrow", 0), p = d.monster("Beast-Warrior Puma", 0),
                g = d.hand("Phoenix Beast Gairuda", 0);
        assertFalse(tryProcedure(d, 0, jet, s, p, g));
        assertFalse(tryNormal(d, 0, jet));
        CardInstance h = d.monster("Ironhammer the Giant", 0);
        procedure(d, 0, jet, s, p, g, h);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jet));
        d.activate(0, jet, "assemble", s, p, g, h);
        d.passAll();
        d.settle();
        for (CardInstance c : List.of(s, p, g, h)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), c.data.name());
    }

    @Test
    void sophiaBanishesEverythingElse() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance sophia = d.hand("Sophia, Goddess of Rebirth", 0);
        CardInstance ritual = d.monster("Ruin, Queen of Oblivion", 0), fusion = d.monster("Elemental HERO Great Tornado", 1),
                sync = d.monster("Mist Wurm", 1);
        assertFalse(tryProcedure(d, 0, sophia, ritual, fusion, sync));
        CardInstance xyz = d.monster("Gem-Knight Pearl", 0);
        CardInstance mine = d.hand("Mystical Elf", 0), theirGrave = d.grave("Summoned Skull", 1), set = d.setCard("Mirror Force", 1),
                bystander = d.monster("Mystical Elf", 1);
        procedure(d, 0, sophia, ritual, fusion, sync, xyz);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sophia));
        for (CardInstance c : List.of(ritual, fusion, sync, xyz, mine, theirGrave, set, bystander))
            assertEquals(ZoneType.BANISHED, zone(d, c), c.data.name());
        assertEquals(0, d.handSize(1));
    }
}
