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

/** Duel Terminal 7a et YZ01, lot D. */
class Dt07DTest {
    @Test
    void sardonyxSearchesAGemKnightAfterDestroyingByBattle() {
        RealDuel d = turn(1);
        CardInstance s = d.monster("Gem-Knight Sardonyx", 0), foe = d.monster("Laval Miller", 1);
        s.unlockGemini();
        CardInstance found = d.deck("Gem-Knight Sapphire", 0);
        d.toBattle(3);
        attack(d, s, foe);
        d.toTrigger(s);
        fire(d, s);
        d.passThenPick(found);
        assertEquals("Gem-Knight Sapphire", d.e.state().player(0).hand().getLast().data.name());
    }

    @Test
    void sardonyxAsleepDoesNothing() {
        RealDuel d = turn(1);
        CardInstance s = d.monster("Gem-Knight Sardonyx", 0), foe = d.monster("Laval Miller", 1);
        d.deck("Gem-Knight Sapphire", 0);
        d.toBattle(3);
        attack(d, s, foe);
        d.settle();
        assertEquals(1, d.graveSize(1));
    }

    @Test
    void phlogisStrengthensLavalsWhenSent() {
        RealDuel d = turn(1);
        CardInstance phlogis = d.monster("Laval Phlogis", 0), miller = d.monster("Laval Miller", 0), other = d.monster("Gem-Knight Garnet", 0);
        CardInstance hole = d.hand("Smashing Ground", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);                 // détruit le plus haut DEF : Phlogis (800) contre Miller (400) et Garnet (0)
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, phlogis));
        assertEquals(600, d.atk(miller));
        assertEquals(1900, d.atk(other));
    }

    @Test
    void chainSendsOrStacks() {
        RealDuel d = turn(1);
        CardInstance chain = extra(d, "Lavalval Chain", 0), a = d.monster("Gem-Knight Garnet", 0), b = d.monster("Gem-Knight Sapphire", 0);
        d.ok(0, new Action.ProcedureSummon(chain.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance burner = d.deck("Laval Burner", 0);
        d.ok(0, new Action.Activate(chain.uid, d.offer(0, chain).orElseThrow().effectKey(), List.of()));
        pick(d, a);                                  // coût : le Matériel détaché
        option(d, 1);                                // « Au-dessus du Deck »
        pick(d, burner);
        d.settle();
        assertEquals("Laval Burner", d.e.state().player(0).deck().getFirst().data.name());
        assertFalse(d.canUse(0, chain), "une fois par tour");
    }

    @Test
    void moltenFieldSendsTwoLavals() {
        RealDuel d = turn(1);
        CardInstance field = d.hand("Molten Conduction Field", 0);
        CardInstance a = d.deck("Laval Burner", 0);
        assertFalse(d.canUse(0, field), "un seul Laval");
        CardInstance b = d.deck("Laval Warrior", 0);
        d.activate(0, field);
        d.passThenPick(a, b);
        assertEquals(3, d.graveSize(0));
    }

    @Test
    void fragmentFusionBanishesFromGraveyardAndDestroysInTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance fusion = extra(d, "Gem-Knight Zirconia", 0);
        CardInstance garnet = d.grave("Gem-Knight Garnet", 0), ob = d.grave("Gem-Knight Obsidian", 0);
        CardInstance trap = d.setCard("Fragment Fusion", 0);
        d.activate(0, trap);
        d.passAll();
        pick(d, fusion);
        pick(d, garnet, ob);
        option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(ZoneType.BANISHED, zone(d, garnet));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fusion));
    }

    @Test
    void kachiKochiAttacksAgainAfterDetaching() {
        RealDuel d = turn(1);
        CardInstance k = extra(d, "Kachi Kochi Dragon", 0), a = d.monster("Gem-Knight Garnet", 0), b = d.monster("Gem-Knight Sapphire", 0);
        d.ok(0, new Action.ProcedureSummon(k.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance foe = d.monster("Laval Miller", 1), foe2 = d.monster("Laval Miller", 1);
        d.toBattle(3);
        attack(d, k, foe);
        d.toTrigger(k);
        fire(d, k);
        pick(d, a);
        d.settle();
        attack(d, k, foe2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe2));
    }

    @Test
    void phlogisSentFromTheDeckAlsoTriggers() {
        RealDuel d = turn(1);
        CardInstance miller = d.monster("Laval Miller", 0), field = d.hand("Molten Conduction Field", 0);
        CardInstance phlogis = d.deck("Laval Phlogis", 0), burner = d.deck("Laval Burner", 0);
        d.activate(0, field);
        d.passThenPick(phlogis, burner);
        d.settle();
        assertEquals(600, d.atk(miller));
    }
}
