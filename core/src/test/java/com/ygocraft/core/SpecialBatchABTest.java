package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** DP03 Jaden Yuki 2 et DP05 Aster Phoenix : un test par carte à script. */
class SpecialBatchABTest {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void attack(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(0, new Action.DeclareAttack(a.uid, t.uid));
    }

    /** Passe les fenêtres et répond aux questions (1er choix) jusqu'à la fin. */
    private static void pickAndSettle(RealDuel d) { d.passAll(); d.settle(); }

    @Test
    void cardTrooperMillsForAttackAndDrawsWhenDestroyed() {
        RealDuel d = main();
        CardInstance trooper = d.monster("Card Trooper", 0);
        int grave = d.graveSize(0);
        d.activate(0, trooper);
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.option.mill_2");
        d.settle();
        assertEquals(grave + 2, d.graveSize(0));
        assertEquals(1400, d.atk(trooper));
        assertFalse(d.canUse(0, trooper), "une fois par tour");
        CardInstance hole = d.hand("Dark Hole", 0);
        int hand = d.handSize(0) - 1;
        d.activate(0, hole);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, trooper));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void lightLaserBanishesTheSurvivorOfTheBattle() {
        RealDuel d = main();
        CardInstance hero = d.monster("Elemental HERO Sparkman", 0);
        CardInstance laser = d.hand("Light Laser", 0);
        d.activate(0, laser, hero);
        d.settle();
        CardInstance wall = d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        CardInstance big = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, hero, big);
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        d.toBattle(5);
        attack(d, hero, wall);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, wall));
    }

    @Test
    void burialReturnsUpToThreeBanishedMonsters() {
        RealDuel d = main();
        CardInstance a = d.grave("Beaver Warrior", 0), b = d.grave("Kuriboh", 1);
        d.e.state().moveCard(a, ZoneType.BANISHED, 0, -1);
        d.e.state().moveCard(b, ZoneType.BANISHED, 1, -1);
        d.activate(0, d.hand("Burial from a Different Dimension", 0), a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void edgeHammerDestroysAndBurns() {
        RealDuel d = main();
        CardInstance blade = d.monster("Elemental HERO Bladedge", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance hammer = d.setCard("Edge Hammer", 0);
        int lp = d.lp(1);
        d.activate(0, hammer);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, blade));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(lp - 2500, d.lp(1));
    }

    @Test
    void kidGuardNegatesTheAttackAndSearches() {
        RealDuel d = main();
        CardInstance kid = d.monster("Hero Kid", 1);
        CardInstance guard = d.setCard("Kid Guard", 1);
        d.deck("Elemental HERO Sparkman", 1);
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        int hand = d.handSize(1), lp = d.lp(1);
        attack(d, skull, kid);
        d.untilOffered(1, guard);
        d.activate(1, guard);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, kid));
        assertEquals(hand + 1, d.handSize(1));
        assertEquals(lp, d.lp(1));
    }

    @Test
    void maliciousCallsAnotherMaliciousFromTheDeck() {
        RealDuel d = main();
        CardInstance dead = d.grave("Destiny HERO - Malicious", 0);
        d.deck("Destiny HERO - Malicious", 0);
        d.activate(0, dead);
        pickAndSettle(d);
        assertEquals(ZoneType.BANISHED, zone(d, dead));
        assertNotNull(d.onField(0, "Destiny HERO - Malicious"));
    }

    @Test
    void destinyDrawDiscardsADestinyHeroForTwoCards() {
        RealDuel d = main();
        CardInstance draw = d.hand("Destiny Draw", 0);
        assertFalse(d.canUse(0, draw), "aucun Destiny HERO en main");
        CardInstance hero = d.hand("Destiny HERO - Doom Lord", 0);
        int hand = d.handSize(0);
        d.activate(0, draw);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, hero));
        assertEquals(hand, d.handSize(0));              // -1 Magie, -1 défaussé, +2
    }

    @Test
    void overDestinyCallsAHalfLevelHeroUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance dogma = d.grave("Destiny HERO - Dogma", 0);             // Niveau 8
        d.deck("Destiny HERO - Doom Lord", 0);                               // Niveau 3
        d.activate(0, d.hand("Over Destiny", 0), dogma);
        pickAndSettle(d);
        CardInstance lord = d.onField(0, "Destiny HERO - Doom Lord");
        assertNotNull(lord);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, lord));
    }

    @Test
    void dCounterDestroysTheAttacker() {
        RealDuel d = main();
        CardInstance defender = d.monster("Destiny HERO - Doom Lord", 1);
        CardInstance counter = d.setCard("D - Counter", 1);
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        attack(d, skull, defender);
        d.untilOffered(1, counter);
        d.activate(1, counter);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, defender));
    }

    @Test
    void eternalDreadAddsTwoClockCounters() {
        RealDuel d = main();
        CardInstance dread = d.setCard("Eternal Dread", 0);
        assertFalse(d.canUse(0, dread), "pas de Clock Tower Prison");
        CardInstance tower = d.hand("Clock Tower Prison", 0);
        d.activate(0, tower);
        d.settle();
        d.activate(0, dread);
        d.settle();
        assertEquals(2, d.e.viewFor(1).markersOf(tower.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(m -> m.value()).sum());
    }
}
