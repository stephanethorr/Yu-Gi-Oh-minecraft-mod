package com.ygocraft.core;

import com.ygocraft.core.duel.DuelLog;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Historique d'un duel : ce que chaque observateur peut lire. */
class DuelLogTest {
    @Test
    void attacksAreNamedAndSetCardsAreNot() {
        RealDuel d = turn(3);
        CardInstance skull = d.monster("Summoned Skull", 0), hidden = d.monster("Kuriboh", 1, DOWN);
        DuelLog log = new DuelLog();
        List<DuelEvent> events = List.of(new DuelEvent.MonsterSet(hidden.uid, 1),
                new DuelEvent.AttackDeclared(skull.uid, hidden.uid), new DuelEvent.LifePointsChanged(1, 8000, 7500));
        log.add(events, d.e.viewFor(0).cards());
        assertEquals(List.of(new DuelLog.Entry("set_monster", 1, 0, 0, 0),
                new DuelLog.Entry("attack", 0, skull.data.id(), 0, 0),
                new DuelLog.Entry("lp_lost", 1, 0, 0, 500)), log.entries(), "le monstre face verso adverse n'est pas nommé");
    }

    @Test
    void anActivationOfARealDuelIsLogged() {
        RealDuel d = turn(3);
        CardInstance pot = d.hand("Pot of Greed", 0);
        DuelLog log = new DuelLog();
        var r = d.submit(0, new Action.Activate(pot.uid, d.offer(0, pot).orElseThrow().effectKey(), List.of()));
        assertTrue(r.accepted());
        log.add(r.events(), d.e.viewFor(DuelView.SPECTATOR).cards());
        assertTrue(log.entries().stream().anyMatch(e -> e.key().equals("activate") && e.card() == pot.data.id()));
    }
}
