package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.PgdBatchBTest.opponentSummons;
import static org.junit.jupiter.api.Assertions.*;

/** RDS, lot A : Invocation Normale sans Piège, Battle Phase sans Piège, Xing Zhen Hu. */
class RdsBatchATest {

    @Test
    void eagleEyeNormalSummonCannotBeAnsweredByATrap() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("Trap Hole", 0);
        d.advanceTo(2, Phase.MAIN1);
        opponentSummons(d, "Eagle Eye");
        assertTrue(d.offer(0, hole).isEmpty(), "pas de Trap Hole sur Eagle Eye");
    }

    @Test
    void anotherNormalSummonCanBeAnsweredByATrap() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("Trap Hole", 0);
        d.monster("Eagle Eye", 1);                                  // déjà sur le Terrain : ne verrouille rien
        d.advanceTo(2, Phase.MAIN1);
        CardInstance beaver = opponentSummons(d, "Beaver Warrior");
        d.activate(0, hole, beaver);
    }

    @Test
    void mirageDragonLocksOpponentTrapsDuringTheBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance force = d.setCard("Mirror Force", 0);
        CardInstance tornado = d.setCard("Dust Tornado", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance dragon = d.monster("Mirage Dragon", 1);
        d.setCard("Trap Hole", 1);                                  // cible pour Dust Tornado
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(dragon.uid, elf.uid));
        assertTrue(d.offer(0, force).isEmpty(), "pas de Mirror Force pendant la Battle Phase");
        assertTrue(d.offer(0, tornado).isEmpty());
    }

    @Test
    void withoutMirageDragonMirrorForceAnswersTheAttack() {
        RealDuel d = new RealDuel();
        CardInstance force = d.setCard("Mirror Force", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT));
        assertTrue(d.offer(0, force).isPresent());
    }

    @Test
    void xingZhenHuLocksExactlyTheTwoSelectedSetCards() {
        RealDuel d = new RealDuel();
        CardInstance xing = d.setCard("Xing Zhen Hu", 0);
        CardInstance t1 = d.setCard("Dust Tornado", 1), t2 = d.setCard("Trap Hole", 1), free = d.setCard("Dust Tornado", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, xing, t1, t2);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(1, t1).isEmpty(), "carte choisie : plus activable");
        assertTrue(d.offer(1, free).isPresent(), "les autres restent activables");
    }
}
