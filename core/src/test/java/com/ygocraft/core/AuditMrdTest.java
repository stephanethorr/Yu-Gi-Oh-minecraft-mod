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

/** Audit de fidélité : MRD. */
class AuditMrdTest {

    @Test
    void blastJugglerTargetsExactlyTwoWeakMonsters() {
        RealDuel d = new RealDuel();
        CardInstance juggler = d.monster("Blast Juggler", 0), one = d.monster("Kuriboh", 1), two = d.monster("Petit Moth", 1);
        d.monster("Mystical Elf", 1).setFaceUp(true);
        d.untilOffered(0, juggler);
        assertEquals(Phase.STANDBY, d.e.state().phase());
        d.activate(0, juggler, one, two);
        assertEquals(List.of(one.uid, two.uid), d.e.state().chain().links().getLast().targetUids());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, one));
        assertEquals(ZoneType.GRAVEYARD, zone(d, two));
    }

    @Test
    void battleguardIgnoresAFaceDownPartner() {
        RealDuel d = new RealDuel();
        CardInstance swamp = d.monster("Swamp Battleguard", 0);
        d.monster("Lava Battleguard", 0, BattlePosition.FACE_DOWN_DEFENSE);
        assertEquals(1800, d.atk(swamp));
    }

    @Test
    void elegantEgotistShufflesTheDeck() {
        RealDuel d = new RealDuel();
        d.monster("Harpie Lady", 0);
        CardInstance sisters = d.deck("Harpie Lady Sisters", 0);
        CardInstance egotist = d.hand("Elegant Egotist", 0);
        d.advanceTo(1, Phase.MAIN1);
        List<Integer> before = d.e.state().player(0).deck().stream().filter(c -> c != sisters).map(c -> c.uid).toList();
        d.activate(0, egotist);
        d.settle();
        assertNotNull(d.onField(0, "Harpie Lady Sisters"));
        assertNotEquals(before, d.e.state().player(0).deck().stream().map(c -> c.uid).toList(), "mélangé");
    }

    @Test
    void unhappyMaidenDoesNothingWhenBanishedInstead() {
        RealDuel d = new RealDuel();
        CardInstance attacker = d.monster("Summoned Skull", 0);
        d.monster("Banisher of the Light", 0);
        CardInstance maiden = d.monster("The Unhappy Maiden", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, maiden.uid));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, maiden));
        assertEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void pumpkingLosesItsGrowthWithoutTheCastle() {
        RealDuel d = new RealDuel();
        CardInstance castle = d.monster("Castle of Dark Illusions", 0), king = d.monster("Pumpking the King of Ghosts", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1800 + 100 + 100, d.atk(king), "Château + une Standby");
        CardInstance raigeki = d.hand("Tribute to the Doomed", 0);
        d.hand("Kuriboh", 0);
        d.activate(0, raigeki, castle);
        d.settle();
        assertEquals(1800, d.atk(king), "le gain disparaît");
    }
}
