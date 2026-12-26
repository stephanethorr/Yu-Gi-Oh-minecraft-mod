package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** DT07, lot E : Gishki et Gusto, joués comme un joueur. */
class Dt07ETest {
    private static RealDuel main() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }
    private static ZoneType zone(RealDuel d, CardInstance c) { return now(d, c).zone(); }

    @Test
    void avancePutsAGishkiOnTopOncePerTurn() {
        RealDuel d = main();
        CardInstance avance = d.monster("Gishki Avance", 0), target = d.deck("Gishki Mollusk", 0);
        d.activate(0, avance);
        d.passThenPick(target);
        assertEquals("Gishki Mollusk", d.e.state().player(0).deck().getFirst().data.name());
        assertFalse(d.canUse(0, avance));
    }

    @Test
    void griffinRecruitsWhenSentFromTheHandOncePerTurn() {
        RealDuel d = main();
        CardInstance griffin = d.hand("Gusto Griffin", 0), second = d.hand("Gusto Griffin", 0);
        CardInstance falco = d.deck("Gusto Falco", 0), gulldo = d.deck("Gusto Gulldo", 0);
        CardInstance break1 = d.setCard("Raigeki Break", 0), break2 = d.setCard("Raigeki Break", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), foe2 = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, break1, foe);
        d.choose(griffin);
        d.passAll();
        PgdBatchDTest.fire(d, griffin, "fledge");
        d.choose(falco);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, falco));
        d.activate(0, break2, foe2);
        d.choose(second);
        PgdBatchDTest.neverOffered(d, second, "fledge");
        assertEquals(ZoneType.DECK, zone(d, gulldo));
    }

    @Test
    void levianimaDrawsAndLooksOnAGishki() {
        RealDuel d = main();
        CardInstance lev = d.summonedMonster("Evigishki Levianima", 0);
        d.hand("Dark Hole", 1);
        d.toBattle(3);
        CardInstance top = d.e.state().player(0).deck().getFirst();
        d.e.state().reorderDeckTop(0, java.util.List.of(d.deck("Gishki Mollusk", 0)));
        int hand = d.handSize(0);
        d.ok(0, new Action.DeclareAttack(lev.uid, Action.DeclareAttack.DIRECT));
        boolean looked = false;
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards q && q.promptKey().equals("ygocraft.select.look_at")) looked = true;
            d.settleOneForTest();
        }
        assertTrue(looked, "1 carte de la main adverse regardée");
        assertEquals(hand + 1, d.handSize(0));
        assertTrue(d.lp(1) < 8000);
        assertNotNull(top);
    }

    @Test
    void photomirrorPaysLifePointsAndCountsAsRitual() {
        RealDuel d = main();
        CardInstance mirror = d.hand("Gishki Photomirror", 0), kraken = d.hand("Evigishki Gustkraken", 0);
        d.hand("Dark Hole", 1);
        int foeHand = d.handSize(1);
        d.activate(0, mirror);
        d.choose(kraken);
        d.settle();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kraken));
        assertEquals(8000 - 3000, d.lp(0));
        assertEquals(foeHand - 1, d.handSize(1), "Invocation Rituelle : Gustkraken se déclenche");
    }

    @Test
    void photomirrorNeedsEnoughLifePoints() {
        RealDuel d = main();
        for (int i = 0; i < 2; i++) {
            CardInstance kraken = d.hand("Evigishki Gustkraken", 0);
            d.activate(0, d.hand("Gishki Photomirror", 0));
            d.choose(kraken);
        d.settle();
            d.settle();
        }
        assertEquals(2000, d.lp(0));
        d.hand("Evigishki Levianima", 0);
        assertFalse(d.canUse(0, d.hand("Gishki Photomirror", 0)));
    }

    @Test
    void dustStormSilencesTheOpponentDuringGustoAttacks() {
        RealDuel d = main();
        CardInstance storm = d.setCard("Dust Storm of Gusto", 0), force = d.setCard("Mirror Force", 1);
        CardInstance falco = d.monster("Gusto Falco", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, storm);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(falco.uid, Action.DeclareAttack.DIRECT));
        d.assertNeverOffered(1, force);
        assertEquals(7400, d.lp(1));
    }
}
