package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Primal Origin / Dragons of Legend lot A : les autres cartes. */
class PrioAOtherTest {

    @Test
    void monarchsEruptNegatesAndLeaves() {
        RealDuel d = turn(3);
        CardInstance fodder = d.monster("Gene-Warped Warwolf", 0);
        CardInstance caius = d.hand("Summoned Skull", 0);
        CardInstance foe = d.monster("Dark Magician", 1);
        CardInstance erupt = d.setCard("The Monarchs Erupt", 0);
        assertTrue(d.offer(0, erupt).isEmpty(), "sans monstre Sacrifice-Invoqué");
        normal(d, 0, caius, fodder);
        d.settle();
        d.grave("Dark Magician", 1);
        CardInstance other = d.monster("Shadow Ghoul", 1);
        assertTrue(d.atk(other) > 1600);
        d.activate(0, erupt);
        d.settle();
        assertEquals(1600, d.atk(other), "les autres monstres sont annulés");
        d.endTurn();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, erupt), "Caius est toujours là");
        d.e.state().moveCard(now(d, caius), ZoneType.GRAVEYARD, 0, -1);
        d.endTurn();
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, erupt), "à ma End Phase sans monstre Sacrifice-Invoqué");
    }

    @Test
    void doblePasseDirectAttackNextTurn() {
        RealDuel d = turn(2);
        CardInstance mine = d.monster("Gem-Knight Pearl", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1), wall = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance trap = d.setCard("Doble Passe", 0);
        int lp0 = d.lp(0), lp1 = d.lp(1);
        attack(d, foe, mine);
        d.ok(0, new Action.Activate(trap.uid, "activate", java.util.List.of()));
        d.settle();
        assertEquals(lp1 - 2600, d.lp(1), "dommages égaux à mon ATK");
        assertEquals(lp0 - 3000, d.lp(0), "l'attaque devient directe");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        d.endTurn();
        d.ok(0, new Action.NextPhase());
        d.settle();
        int before = d.lp(1);
        d.ok(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(before - 2600, d.lp(1), "peut attaquer directement");
    }

    @Test
    void flashFusionFieldOnlyAndDestroysAtEndPhase() {
        RealDuel d = turn(1);
        d.monster("Elemental HERO Avian", 0);
        d.hand("Elemental HERO Burstinatrix", 0);
        CardInstance ff = d.hand("Flash Fusion", 0);
        CardInstance fusion = extra(d, "Elemental HERO Flame Wingman", 0);
        assertTrue(d.offer(0, ff).isEmpty(), "la main ne compte pas");
        d.monster("Elemental HERO Burstinatrix", 0);
        d.activate(0, ff);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fusion));
    }

    @Test
    void wiretapShufflesTheTrap() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Jar of Greed", 0);
        CardInstance tap = d.setCard("Wiretap", 1);
        int before = d.handSize(0);
        d.activate(0, trap);
        d.ok(1, new Action.Activate(tap.uid, "activate", java.util.List.of()));
        d.settle();
        assertEquals(0, d.e.state().player(0).spellTraps().size());
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Jar of Greed")));
        assertEquals(before, d.handSize(0), "pas de pioche");
    }

    @Test
    void jackpot7ThreeBanishedWins() {
        RealDuel d = turn(2);
        CardInstance own = d.hand("Jackpot 7", 0);
        for (int i = 0; i < 3; i++) {
            CardInstance j = d.setCard("Jackpot 7", 0);
            d.activate(1, d.hand("Mystical Space Typhoon", 1), j);
            d.settle();
            assertEquals(ZoneType.BANISHED, zone(d, j));
        }
        assertTrue(d.decision() instanceof PendingDecision.DuelOver, "victoire : " + d.decision());
    }

    @Test
    void jackpot7ShufflesItselfAndOwnEffectDoesNotBanish() {
        RealDuel d = turn(1);
        CardInstance j = d.hand("Jackpot 7", 0);
        d.activate(0, j);
        d.settle();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Jackpot 7")));
        assertEquals(0, d.e.state().player(0).graveyard().size());
        CardInstance own = d.setCard("Jackpot 7", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), own);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, own));
    }

    @Test
    void jackpot7DiscardedByOpponentIsBanished() {
        RealDuel d = turn(2);
        CardInstance j = d.hand("Jackpot 7", 0);
        emptyHand(d, 0);
        CardInstance only = d.hand("Jackpot 7", 0);
        d.activate(1, d.hand("Delinquent Duo", 1));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, only));
    }

    @Test
    void desTroyOnceWhileFaceUpAndSummonsFromHand() {
        RealDuel d = turn(1);
        CardInstance t = d.monster("Gimmick Puppet Des Troy", 0), other = d.monster("Gimmick Puppet Egg Head", 0);
        CardInstance a = d.hand("Gimmick Puppet Des Troy", 0), b = d.hand("Gimmick Puppet Egg Head", 0);
        d.activate(0, t, "destroy", other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertTrue(d.offer(0, t, "destroy").isEmpty(), "une seule fois");
        d.endTurn();
        d.endTurn();
        assertTrue(d.offer(0, t, "destroy").isEmpty(), "toujours, même au tour suivant");
    }

    @Test
    void desTroyTriggerSummonsOneOrTwo() {
        RealDuel d = turn(2);
        CardInstance t = d.monster("Gimmick Puppet Des Troy", 0);
        CardInstance a = d.hand("Gimmick Puppet Des Troy", 0), b = d.hand("Gimmick Puppet Egg Head", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        fire(d, t);
        var q = untilQuestion(d);
        assertEquals(1, q.min());
        assertEquals(2, q.max());
        d.ok(0, new Action.Select(java.util.List.of(a.uid, b.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void triAndGuessMoreCardsOfTheTypeGains3000() {
        RealDuel d = turn(1);
        extra(d, "Gem-Knight Pearl", 0);
        extra(d, "Gem-Knight Pearl", 0);
        extra(d, "Gem-Knight Pearl", 1);
        CardInstance t = d.setCard("Tri-and-Guess", 1);
        int lp0 = d.lp(0), lp1 = d.lp(1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(1, t);
        option(d, 2);
        d.settle();
        assertEquals(lp0 + 3000, d.lp(0));
        assertEquals(lp1, d.lp(1));
    }

    @Test
    void triAndGuessNeedsBothExtraDecks() {
        RealDuel d = turn(2);
        extra(d, "Gem-Knight Pearl", 0);
        assertTrue(d.offer(1, d.setCard("Tri-and-Guess", 1)).isEmpty());
    }

    @Test
    void condemnedMaidenQuickPlayFromHandOncePerDuel() {
        RealDuel d = turn(2);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0), mst2 = d.hand("Mystical Space Typhoon", 0);
        CardInstance t = d.setCard("Trap Hole", 1), t2 = d.setCard("Trap Hole", 1);
        assertTrue(d.offer(0, mst).isEmpty(), "sans la Maiden");
        d.monster("Condemned Maiden", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.activate(0, mst, t);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        d.activate(1, d.hand("Pot of Greed", 1));
        assertTrue(d.offer(0, mst2).isEmpty(), "une fois par Duel");
    }
}
