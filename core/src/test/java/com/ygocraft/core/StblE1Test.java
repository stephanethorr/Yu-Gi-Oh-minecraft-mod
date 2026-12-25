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

/** Lot E STBL : Scrap, Scrap STOR, Cosmic Compass, Xing Zhen Hu. */
class StblE1Test {
    private static void synchro(RealDuel d, CardInstance s, CardInstance... mats) { SynchroTest.synchro(d, s, mats); }

    private static boolean refusedSynchro(RealDuel d, CardInstance s, CardInstance... mats) {
        return !d.submit(0, SynchroTest.summonOf(s, mats)).accepted();
    }

    @Test
    void soldierIsMaterialOnlyForScrap() {
        RealDuel d = turn(3);
        CardInstance soldier = d.monster("Scrap Soldier", 0), beaver = d.monster("Beaver Warrior", 0),
                goyo = extra(d, "Scrap Twin Dragon", 0), other = extra(d, "Colossal Fighter", 0);
        assertTrue(refusedSynchro(d, other, soldier, beaver));           // 5 + 4 = 9 mais pas un Scrap
        synchro(d, goyo, soldier, beaver);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goyo));
    }

    @Test
    void soldierDiesAfterBeingAttackedInDefenseAndRecovers() {
        RealDuel d = new RealDuel();
        CardInstance soldier = d.monster("Scrap Soldier", 0, DEF), skull = d.monster("Kuriboh", 1), beast = d.grave("Scrap Beast", 0);
        d.toBattle(2);
        attack(d, skull, soldier);
        d.passAll();
        d.ok(1, new Action.NextPhase());
        fire(d, soldier, beast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, soldier));
        assertEquals(ZoneType.HAND, zone(d, beast));
    }

    @Test
    void searcherReturnsWhenAnotherScrapDiesAndWipesNonScraps() {
        RealDuel d = turn(4);
        CardInstance searcher = d.grave("Scrap Searcher", 0), goblin = d.monster("Scrap Beast", 0), beaver = d.monster("Beaver Warrior", 0),
                skull = d.monster("Summoned Skull", 1);
        attack(d, skull, goblin);
        fire(d, searcher);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, searcher));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver), "les non-Scrap sont détruits");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull), "seulement les vôtres");
    }

    @Test
    void searcherDoesNotReturnWhenDestroyedTogether() {
        RealDuel d = turn(3);
        CardInstance searcher = d.monster("Scrap Searcher", 0), goblin = d.monster("Scrap Beast", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, searcher));
        assertEquals(ZoneType.GRAVEYARD, zone(d, goblin));
    }

    @Test
    void twinDragonDestroysMineAndBouncesTwo() {
        RealDuel d = turn(3);
        CardInstance twin = d.monster("Scrap Twin Dragon", 0), mine = d.monster("Scrap Beast", 0), a = d.monster("Beaver Warrior", 1),
                b = d.setCard("Mirror Force", 1);
        assertThrows(AssertionError.class, () -> d.activate(0, twin, a, b, d.monster("Kuriboh", 1)), "aucune carte à moi");
        d.activate(0, twin, mine, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertFalse(d.canUse(0, twin), "une fois par tour");
    }

    @Test
    void twinDragonRevivesAScrapWhenDestroyedByOpponent() {
        RealDuel d = turn(4);
        CardInstance twin = d.monster("Scrap Twin Dragon", 0), goblin = d.grave("Scrap Goblin", 0), skull = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, skull, twin);
        d.settle();
        if (zone(d, goblin) != ZoneType.MONSTER_ZONE) fire(d, twin, goblin);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goblin));
    }

    @Test
    void atomicScrapDragonShufflesOpponentGraveyard() {
        RealDuel d = turn(3);
        CardInstance atomic = d.monster("Atomic Scrap Dragon", 0), mine = d.monster("Scrap Beast", 0), x = d.grave("Kuriboh", 1),
                y = d.grave("Dark Hole", 1);
        int deck = d.e.state().player(1).deck().size();
        d.activate(0, atomic, mine, x, y);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(deck + 2, d.e.state().player(1).deck().size());
        assertEquals(0, d.graveSize(1));
    }

    @Test
    void scrapLubeRevivesNegatedAndLinks() {
        RealDuel d = turn(3);
        CardInstance lube = d.hand("Scrap Lube", 0), goblin = d.grave("Scrap Goblin", 0);
        d.activate(0, lube, goblin);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goblin));
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertEquals(4, d.e.state().turnNumber(), "pas de Battle Phase : tour fini");
    }

    @Test
    void scrapLubeAndMonsterDestroyEachOther() {
        RealDuel d = turn(3);
        CardInstance lube = d.hand("Scrap Lube", 0), goblin = d.grave("Scrap Goblin", 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, lube, goblin);
        d.settle();
        d.activate(0, mst, lube);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, goblin));
        RealDuel e = turn(3);
        CardInstance lube2 = e.hand("Scrap Lube", 0), g2 = e.grave("Scrap Beast", 0), hole = e.hand("Dark Hole", 0);
        e.activate(0, lube2, g2);
        e.settle();
        e.activate(0, hole);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, lube2));
    }

    @Test
    void scrapCrashWipesFaceUpSpellTraps() {
        RealDuel d = turn(4);
        CardInstance beast = d.monster("Scrap Beast", 0), crash = d.setCard("Scrap Crash", 0), skull = d.monster("Summoned Skull", 1),
                up = field(d, "Swords of Revealing Light", 1), down = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, crash));
        attack(d, d.e.state().card(skull.uid), beast);
        d.untilOffered(0, crash);
        d.activate(0, crash);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, up));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, down), "face verso épargnée");
    }

    @Test
    void mindReaderReturnsFromGraveyardInMainPhase2ThenLeavesBanished() {
        RealDuel d = turn(3);
        CardInstance mind = d.grave("Scrap Mind Reader", 0), beast = d.monster("Scrap Beast", 0), hole = d.hand("Dark Hole", 0);
        assertFalse(d.canUse(0, mind), "Main Phase 1");
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.activate(0, mind, beast);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mind));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mind));
    }

    @Test
    void mindReaderNeedsScrapPartners() {
        RealDuel d = turn(3);
        CardInstance mind = d.monster("Scrap Mind Reader", 0), beaver = d.monster("Beaver Warrior", 0), golem = d.monster("Scrap Golem", 0),
                s = extra(d, "Stardust Dragon", 0), arch = extra(d, "Scrap Dragon", 0);
        CardInstance rock = d.monster("Sonic Chick", 0);
        assertTrue(refusedSynchro(d, arch, mind, beaver, golem), "partenaire non Scrap");
    }

    @Test
    void wormAttacksDirectlyThenDies() {
        RealDuel d = turn(3);
        CardInstance worm = d.monster("Scrap Worm", 0), wall = d.monster("Summoned Skull", 1), beast = d.grave("Scrap Beast", 0);
        attack(d, worm, null);
        d.passAll();
        assertEquals(8000 - 500, d.lp(1));
        d.ok(0, new Action.NextPhase());
        fire(d, worm, beast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, worm));
        assertEquals(ZoneType.HAND, zone(d, beast));
    }

    @Test
    void sharkDiesOnActivationsAndSendsAScrap() {
        RealDuel d = turn(3);
        CardInstance shark = d.monster("Scrap Shark", 0), pot = d.hand("Pot of Greed", 0), inDeck = d.deck("Scrap Beast", 0);
        d.activate(0, pot);
        assertEquals(ZoneType.GRAVEYARD, zone(d, shark));

        fire(d, shark);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
    }

    @Test
    void breakerSummonsFromHandThenDestroysAScrap() {
        RealDuel d = turn(3);
        CardInstance breaker = d.hand("Scrap Breaker", 0), beast = d.monster("Scrap Beast", 0);
        assertFalse(tryProcedure(d, 0, breaker), "l'adversaire n'a pas de monstre");
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, breaker);
        fire(d, breaker, beast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, breaker));
    }

    @Test
    void breakerNormalSummonedDestroysNothing() {
        RealDuel d = turn(3);
        CardInstance breaker = d.hand("Scrap Breaker", 0), a = d.monster("Scrap Beast", 0), b = d.monster("Scrap Goblin", 0);
        d.monster("Beaver Warrior", 1);
        normal(d, 0, breaker, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, breaker));
    }

    @Test
    void compassMakesTokensUpToOpponentCount() {
        RealDuel d = turn(3);
        d.monster("Beaver Warrior", 1);
        d.monster("Kuriboh", 1);
        CardInstance compass = d.hand("Cosmic Compass", 0);
        normal(d, 0, compass);
        fire(d, compass);
        option(d, 1);
        d.settle();
        assertEquals(2, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Compass Token")).size());
    }

    @Test
    void compassNeedsOpponentMonster() {
        RealDuel d = turn(3);
        CardInstance compass = d.hand("Cosmic Compass", 0);
        normal(d, 0, compass);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test
    void xingZhenHuLocksASetTrapAndCannotBeAnswered() {
        RealDuel d = turn(3);
        CardInstance hu = d.setCard("Xing Zhen Hu Replica", 0), mirror = d.setCard("Mirror Force", 1), mst = d.setCard("Mystical Space Typhoon", 1),
                beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, hu, mirror);
        assertFalse(d.canUse(1, mst), "aucune réponse");
        assertFalse(d.canUse(1, mirror));
        d.settle();
        attack(d, beaver, null);
        assertFalse(d.canUse(1, mirror), "verrouillée");
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
    }
}
