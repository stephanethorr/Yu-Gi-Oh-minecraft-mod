package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Dragons of Legend, lot C. */
class DrlgCTest {
    private static final String SLASH = "Rising Sun Slash", UTOPIA = "Number 39: Utopia", ROCK = "Ayers Rock Sunrise",
            GUARD = "Guarded Treasure", PAIR = "Pair Cycroid", BLUE = "Blue-Eyes White Dragon", SKULL = "Summoned Skull";

    @Test void risingSunSlashCountsNegatedAttacksAndCountsAsMaterial() {
        RealDuel d = turn(3);
        CardInstance u = d.monster(UTOPIA, 0);                  // sans Matériel
        CardInstance s = d.equip(SLASH, 0, u);
        d.endTurn();                                            // tour du joueur 1
        CardInstance foe = d.monster(BLUE, 1);
        d.toBattle(4);
        attack(d, foe, u);
        PgdBatchDTest.fire(d, u, "negate");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s), "Rising Sun Slash envoyée comme Matériel");
    }

    @Test void risingSunSlashGains500PerNegatedAttack() {
        RealDuel d = turn(3);
        CardInstance u = xyz(d, UTOPIA, 0, "Summoned Skull");
        CardInstance s = d.equip(SLASH, 0, u);
        CardInstance foe = d.monster(UTOPIA, 1);
        d.e.state().createCard(RealDuel.card(SKULL), 1, ZoneType.DECK);
        int base = d.atk(u);
        CardInstance unit = d.grave(SKULL, 1);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 1, foe.uid);
        d.toBattle(3);
        attack(d, u, foe);
        PgdBatchDTest.fire(d, foe, "negate");
        d.settle();
        assertEquals(base + 500, d.atk(u));
    }

    @Test void risingSunSlashProtectsFromCardEffectsAndOnlyOnUtopia() {
        RealDuel d = turn(3);
        CardInstance other = d.monster(SKULL, 0);
        CardInstance s = d.hand(SLASH, 0);
        assertFalse(d.canUse(0, s), "pas d'Utopie");
        CardInstance u = d.monster(UTOPIA, 0);
        d.activate(0, s, u);
        d.settle();
        CardInstance bolt = d.hand("Raigeki", 1);
        d.endTurn();
        d.activate(1, bolt);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, u));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test void ayersRockSunriseRevivesABeastAndLowersEnemyAtk() {
        RealDuel d = turn(3);
        CardInstance beast = d.grave("Behemoth the King of All Animals", 0);
        d.grave("Harpie Lady", 0);      // Bête Ailée
        CardInstance foe = d.monster(BLUE, 1);
        CardInstance r = d.hand(ROCK, 0);
        CardInstance again = d.hand(ROCK, 0);
        d.activate(0, r, beast);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
        assertEquals(2800, d.atk(foe), "1 Bête Ailée au Cimetière (la Bête vient d'en partir)");
        d.grave("Behemoth the King of All Animals", 0);
        assertFalse(d.canUse(0, again), "1 seule activation par tour");
        d.endTurn();
        assertEquals(3000, d.atk(foe));
    }

    @Test void guardedTreasureDiscardsFiveDrawsTwoThenDoublesTheNormalDraw() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance g = d.hand(GUARD, 0);
        for (int i = 0; i < 4; i++) d.hand(SKULL, 0);
        assertFalse(d.canUse(0, g), "4 autres cartes : pas assez");
        d.hand(SKULL, 0);
        d.activate(0, g);
        d.settle();
        assertEquals(2, d.handSize(0));
        assertEquals(5, d.e.state().player(0).graveyard().size());
        d.endTurn();
        int before = d.handSize(0);
        d.endTurn();
        assertEquals(before + 2, d.handSize(0));
    }

    @Test void pairCycroidAttacksDirectlyAndNeedsTwoMachinesWithTheSameName() {
        RealDuel d = turn(3);
        CardInstance p = d.summonedMonster(PAIR, 0);
        d.monster(BLUE, 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(p.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1600, d.lp(1));
        var same = java.util.List.of(RealDuel.card("Steamroid"), RealDuel.card("Steamroid"));
        var diff = java.util.List.of(RealDuel.card("Steamroid"), RealDuel.card("Drillroid"));
        var fusion = RealDuel.card(PAIR);
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(fusion, same));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(fusion, diff));
    }

    @Test void pairCycroidIsFusionSummonedWithPolymerization() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance fusion = extra(d, PAIR, 0);
        CardInstance a = d.monster("Steamroid", 0), b = d.hand("Steamroid", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        for (int i = 0; i < 10 && zone(d, fusion) == ZoneType.EXTRA_DECK; i++) {
            if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards q) {
                var wanted = java.util.stream.Stream.of(fusion.uid, a.uid, b.uid).filter(q.candidates()::contains).limit(q.max()).toList();
                d.ok(q.player(), new Action.Select(wanted.size() >= q.min() ? wanted : q.candidates().subList(0, q.min())));
            } else d.settleOneForTest();
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) d.e.state().moveCard(d.grave(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }
}
