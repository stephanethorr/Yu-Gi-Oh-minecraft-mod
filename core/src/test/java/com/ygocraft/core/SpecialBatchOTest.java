package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux, lot O (SJC 2005, Nightmare Troubadour, Collectible Tins 2005) : un test par carte à script. */
class SpecialBatchOTest {
    private static void attack(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(0, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    /** Tour 3, Battle Step du joueur 0. */
    private static RealDuel battle() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        return d;
    }

    private static boolean summon(RealDuel d, CardInstance c, CardInstance... tributes) {
        return d.submit(0, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(t -> t.uid).toList())).accepted();
    }

    @Test
    void desVolstgalphBurnsOnAKillAndGrowsWithSpells() {
        RealDuel d = battle();
        CardInstance wolf = d.monster("Des Volstgalph", 0), prey = d.monster("Beaver Warrior", 1);
        attack(d, wolf, prey);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(prey.uid).zone());
        assertEquals(8000 - 1000 - 500, d.lp(1), "2200 - 1200 puis 500");
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, pot);
        d.settle();
        assertEquals(2400, d.atk(wolf));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2200, d.atk(wolf));
    }

    @Test
    void silentMagicianCountsOpponentDrawsAndEvolves() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance four = d.monster("Silent Magician LV4", 0);
        d.hand("Silent Magician LV8", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1500, d.atk(four), "1 pioche adverse, la vôtre ne compte pas");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1500, d.atk(four));
        d.advanceTo(10, Phase.MAIN1);
        assertEquals(3500, d.atk(four), "5 compteurs au maximum");
        d.toTrigger(four);
        PgdBatchDTest.fire(d, four, "lv");
        d.settle();
        CardInstance eight = d.onField(0, "Silent Magician LV8");
        assertNotNull(eight);
        assertEquals(3500, d.atk(eight));
    }

    @Test
    void magiciansCircleSummonsASpellcasterForEachPlayer() {
        RealDuel d = battle();
        CardInstance attacker = d.monster("Dark Magician", 0), circle = d.setCard("Magician's Circle", 0);
        d.deck("Skilled Dark Magician", 0);
        d.deck("Skilled White Magician", 1);
        attack(d, attacker, null);
        d.untilOffered(0, circle);
        d.activate(0, circle);
        d.settle();
        assertNotNull(d.onField(0, "Skilled Dark Magician"));
        assertNotNull(d.onField(1, "Skilled White Magician"));
    }

    @Test
    void gilfordWithThreeTributesWipesTheOpponent() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), c = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Dark Magician", 1), gilford = d.hand("Gilford the Lightning", 0);
        assertFalse(d.submit(0, new Action.SetMonster(gilford.uid, java.util.List.of(a.uid, b.uid, c.uid))).accepted(), "pas de Pose à 3");
        assertTrue(summon(d, gilford, a, b, c));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(foe.uid).zone());
    }

    @Test
    void gilfordWithTwoTributesDestroysNothing() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), foe = d.monster("Dark Magician", 1);
        assertTrue(summon(d, d.hand("Gilford the Lightning", 0), a, b));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
    }

    @Test
    void exarionUniverseTradesAtkForPiercing() {
        RealDuel d = battle();
        CardInstance exa = d.monster("Exarion Universe", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);   // DEF 1500
        attack(d, exa, wall);
        d.untilOffered(0, exa);
        d.activate(0, exa);
        d.settle();
        assertEquals(1400, d.atk(exa));
        assertEquals(8000 - 0, d.lp(1), "1400 contre 1500 : pas de dommages à l'adversaire");
        assertEquals(7900, d.lp(0));
    }

    @Test
    void exarionUniversePierces() {
        RealDuel d = battle();
        CardInstance exa = d.monster("Exarion Universe", 0);
        CardInstance wall = d.monster("Kuriboh", 1, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);          // DEF 200
        attack(d, exa, wall);
        d.untilOffered(0, exa);
        d.activate(0, exa);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
    }

    @Test
    void rocketWarriorIsSafeWhileAttackingAndShrinksItsTarget() {
        RealDuel d = battle();
        CardInstance rocket = d.monster("Rocket Warrior", 0), big = d.monster("Dark Magician", 1);
        attack(d, rocket, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, rocket.zone(), "pas détruit au combat");
        assertEquals(8000, d.lp(0), "aucun dommage");
        assertEquals(2000, d.atk(big));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(big));
    }

    @Test
    void pantherWarriorNeedsATributeToAttack() {
        RealDuel d = battle();
        CardInstance panther = d.monster("Panther Warrior", 0);
        assertFalse(d.submit(0, new Action.DeclareAttack(panther.uid, Action.DeclareAttack.DIRECT)).accepted());
        CardInstance food = d.monster("Kuriboh", 0);
        d.ok(0, new Action.DeclareAttack(panther.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(food.uid).zone());
        assertEquals(6000, d.lp(1));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Des Volstgalph", "Silent Magician LV4", "Silent Magician LV8", "Magician's Circle", "Gilford the Lightning",
                "Exarion Universe", "Rocket Warrior", "Panther Warrior", "Skilled Dark Magician", "Dark Magician Girl", "Pot of Greed",
                "Jar of Greed", "Book of Moon", "Kuriboh", "Beaver Warrior", "Mystical Space Typhoon", "Dark Hole", "Royal Magical Library"};
        FocusFuzzTest.run(120, 740_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of());
        });
    }
}
