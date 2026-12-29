package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.OrcsEKit.units;
import static com.ygocraft.core.OrcsEKit.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E : Dragons of Legend. */
class DrlgETest {
    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    // ---------------- Number 73 / C73

    @Test
    void splashDoublesAtkAndHalvesItsBattleDamage() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance s = xyz(d, "Number 73: Abyss Splash", 0, 2);
        d.activate(0, s);
        d.settle();
        assertEquals(4800, d.atk(s));
        assertEquals(1, units(d, s));
        assertTrue(d.offer(0, s, null).isEmpty(), "une fois par tour");
        attack(d, s, null);
        d.settle();
        assertEquals(8000 - 2400, lp(d, 1), "4800 / 2");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(4800, d.atk(s), "jusqu'à la fin du tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2400, d.atk(s));
    }

    @Test
    void supraGainsTheOpposingAtkDuringCalculationOnlyAndIsSheltered() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance s = xyz(d, "Number C73: Abyss Supra Splash", 0, 2, "Beaver Warrior", "Number 73: Abyss Splash");
        CardInstance foe = d.monster("Gogogo Golem", 1);
        attack(d, s, foe);
        d.untilOffered(0, s);
        d.activate(0, s);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - (3000 + 1800 - 1800), lp(d, 1), "ATK 3000 + 1800 pendant le calcul");
        assertEquals(3000, d.atk(s), "le gain s'arrête après le calcul");
        CardInstance wipe = d.hand("Raigeki", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, wipe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s), "indestructible par les effets avec 73 en Matériel");
    }

    @Test
    void supraWithoutSplashCanBeDestroyed() {
        RealDuel d = turn(3);
        CardInstance s = xyz(d, "Number C73: Abyss Supra Splash", 1, 2);
        CardInstance wipe = d.hand("Raigeki", 0);
        d.activate(0, wipe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
    }

    // ---------------- Rank-Up-Magic

    @Test
    void quickChaosRanksUpNumberOnly() {
        RealDuel d = turn(3);
        CardInstance base = xyz(d, "Number 73: Abyss Splash", 0, 2);
        CardInstance up = extra(d, "Number C73: Abyss Supra Splash", 0);
        CardInstance other = extra(d, "Number C39: Utopia Ray", 0);
        CardInstance magic = d.hand("Rank-Up-Magic Quick Chaos", 0);
        d.activate(0, magic, base);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(3, units(d, up));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, other));
    }

    @Test
    void quickChaosIsNotOfferedOnANumberC() {
        RealDuel d = turn(3);
        xyz(d, "Number C73: Abyss Supra Splash", 0, 2);
        CardInstance magic = d.hand("Rank-Up-Magic Quick Chaos", 0);
        assertTrue(d.offer(0, magic, null).isEmpty());
    }

    @Test
    void admirationTakesXyzFromBothGraveyardsAndLocksSummons() {
        RealDuel d = turn(3);
        CardInstance mine = d.grave("Number 101: Silent Honor ARK", 0);   // Rang 4
        CardInstance theirs = d.grave("Number 101: Silent Honor ARK", 1);
        CardInstance x = extra(d, "Number C101: Silent Honor DARK", 0);  // Rang 5
        CardInstance magic = d.hand("Rank-Up-Magic Admiration of the Thousands", 0);
        d.activate(0, magic, mine, theirs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(2, units(d, x));
        CardInstance two = d.hand("Cyber Dragon", 0);
        assertFalse(tryProcedure(d, 0, two), "aucune autre Invocation Spéciale ce tour");
    }

    @Test
    void admirationNeedsOneXyzInEachGraveyard() {
        RealDuel d = turn(3);
        d.grave("Number 101: Silent Honor ARK", 0);
        d.grave("Number 101: Silent Honor ARK", 0);
        extra(d, "Number C101: Silent Honor DARK", 0);
        CardInstance magic = d.hand("Rank-Up-Magic Admiration of the Thousands", 0);
        assertTrue(d.offer(0, magic, null).isEmpty());
    }

    // ---------------- C5

    @Test
    void chimeraGainsAtkAttacksAgainAndRecycles() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance c = xyz(d, "Number C5: Chaos Chimera Dragon", 0, 3);
        assertEquals(3000, d.atk(c));
        CardInstance a = d.monster("Beaver Warrior", 1);
        CardInstance b = d.monster("Gogogo Golem", 1);
        attack(d, c, a);
        d.toTrigger(c);
        fire(d, c);
        d.settle();
        assertEquals(2, units(d, c));
        assertEquals(2000, d.atk(c));
        d.ok(0, new Action.DeclareAttack(c.uid, b.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void chimeraCannotAttackDirectlyWithTheExtraAttack() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance c = xyz(d, "Number C5: Chaos Chimera Dragon", 0, 3);
        CardInstance a = d.monster("Beaver Warrior", 1);
        attack(d, c, a);
        d.toTrigger(c);
        fire(d, c);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(c.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void chimeraAtEndOfBattlePhasePaysHalfAndAttaches() {
        RealDuel d = turn(3);
        CardInstance c = xyz(d, "Number C5: Chaos Chimera Dragon", 0, 1);
        CardInstance g1 = d.grave("Beaver Warrior", 0), g2 = d.grave("Raigeki", 1);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.toTrigger(c);
        fire(d, c, g1, g2);
        d.passAll();
        pick(d, g2);
        d.settle();
        assertEquals(4000, lp(d, 0));
        assertEquals("Raigeki", d.e.state().player(1).deck().getFirst().data.name(), "au-dessus du Deck de son propriétaire");
        assertEquals(2, units(d, c));
    }

    // ---------------- Giant Red Hand

    @Test
    void redHandMustNegateEverythingWhenACardIsActivatedOnTheField() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance hand = xyz(d, "Number C106: Giant Red Hand", 0, 3, "Number 106: Giant Hand");
        CardInstance foeSpell = d.setCard("Jar of Greed", 1);
        CardInstance foe = d.monster("Number 73: Abyss Splash", 1);
        CardInstance greed = d.hand("Pot of Greed", 0);
        int before = d.e.state().player(0).hand().size();
        d.activate(0, greed);
        d.settle();
        assertEquals(before - 1, d.e.state().player(0).hand().size(), "Pot of Greed, sur le Terrain, est annulé aussi");
        assertEquals(2, units(d, hand), "obligatoire");
        assertTrue(d.e.state().card(foe.uid).zone() == ZoneType.MONSTER_ZONE);
        assertNotNull(foeSpell);
    }

    @Test
    void redHandWithoutNumberMaterialStaysSilent() {
        RealDuel d = turn(3);
        CardInstance hand = xyz(d, "Number C106: Giant Red Hand", 0, 2);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(2, units(d, hand));
    }

    @Test
    void redHandReallyNegatesOtherCardsUntilTheEndOfTheTurnOnlyOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance hand = xyz(d, "Number C106: Giant Red Hand", 0, 3, "Number 106: Giant Hand");
        CardInstance chimera = xyz(d, "Number C5: Chaos Chimera Dragon", 1, 3);
        assertEquals(3000, d.atk(chimera));
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(0, d.atk(chimera), "effet annulé : plus de +1000 par Matériel");
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(2, units(d, hand), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3000, d.atk(chimera));
    }

    @Test
    void admirationIsOncePerTurnAndClosedAfterASpecialSummon() {
        RealDuel d = turn(3);
        CardInstance mine = d.grave("Number 101: Silent Honor ARK", 0), theirs = d.grave("Number 101: Silent Honor ARK", 1);
        extra(d, "Number C101: Silent Honor DARK", 0);
        CardInstance magic = d.hand("Rank-Up-Magic Admiration of the Thousands", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance beaver = d.grave("Beaver Warrior", 0);
        d.activate(0, reborn, beaver);
        d.settle();
        assertTrue(d.offer(0, magic, null).isEmpty(), "Invocation Spéciale déjà faite ce tour");
    }
}
