package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux, lot P (Warrior's Triumph, TP7, avant-première EEN) : un test par carte à script. */
class SpecialBatchPTest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void attack(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(0, new Action.DeclareAttack(a.uid, t.uid));
    }

    @Test
    void gilfordTheLegendRearmsItsWarriorsFromTheGraveyard() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Celtic Guardian", 0), c = d.monster("Marauding Captain", 0);
        CardInstance blade = d.grave("Divine Sword - Phoenix Blade", 0), gilford = d.hand("Gilford the Legend", 0);
        d.ok(0, new Action.NormalSummon(gilford.uid, List.of(a.uid, b.uid)));
        PgdBatchDTest.fire(d, gilford, "arsenal");
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, blade));
        assertTrue(d.atk(c) > 1200 || d.atk(gilford) == 2900, "un Guerrier gagne 300 ATK");
    }

    @Test
    void warriorLadyRecruitsAnEarthWarrior() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance lady = d.monster("Warrior Lady of the Wasteland", 0), foe = d.monster("Dark Magician", 1);
        d.deck("Marauding Captain", 0);
        attack(d, lady, foe);
        PgdBatchDTest.fire(d, lady, "recruit");
        d.settle();
        assertNotNull(d.onField(0, "Marauding Captain"));
    }

    @Test
    void phoenixBladeComesBackFromTheGraveyard() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance warrior = d.monster("Marauding Captain", 0), mage = d.monster("Dark Magician", 0);
        CardInstance blade = d.grave("Divine Sword - Phoenix Blade", 0);
        assertFalse(d.canUse(0, blade), "il faut 2 Guerriers au Cimetière");
        CardInstance a = d.grave("Marauding Captain", 0), b = d.grave("Celtic Guardian", 0);
        d.activate(0, blade);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, blade));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        d.activate(0, d.e.state().card(blade.uid), warrior);
        d.settle();
        assertEquals(1500, d.atk(warrior), "1200 + 300");
        assertEquals(2500, d.atk(mage));
    }

    @Test
    void ddWarriorBanishesBothMonsters() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance warrior = d.monster("D.D. Warrior", 0), foe = d.monster("Dark Magician", 1);
        attack(d, warrior, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, warrior));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void warriorEliminationKillsOnlyWarriors() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance spell = d.hand("Warrior Elimination", 0), mage = d.monster("Dark Magician", 1);
        assertFalse(d.canUse(0, spell));
        CardInstance mine = d.monster("Celtic Guardian", 0), theirs = d.monster("Marauding Captain", 1);
        d.activate(0, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mage));
    }

    @Test
    void fortressWhaleIsRitualSummoned() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance oath = d.hand("Fortress Whale's Oath", 0);
        CardInstance whale = d.hand("Fortress Whale", 0), a = d.monster("Dark Magician", 0);
        d.activate(0, oath);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s && s.candidates().equals(List.of(whale.uid)))
            d.ok(s.player(), new Action.Select(List.of(whale.uid)));
        PendingDecision.SelectCards tributes = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(tributes.player(), new Action.Select(List.of(a.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, whale));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void exchangeOfTheSpiritSwapsBothDecksAndGraveyardsOnce() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance card = d.setCard("Exchange of the Spirit", 0), again = d.setCard("Exchange of the Spirit", 0);
        for (int p = 0; p < 2; p++) for (int i = 0; i < 15; i++) d.grave("Kuriboh", p);
        int deck0 = d.e.state().player(0).deck().size(), grave0 = d.graveSize(0);
        d.activate(0, card);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(grave0, d.e.state().player(0).deck().size());
        assertEquals(deck0 + 1, d.graveSize(0), "l'ancien Deck, puis Exchange elle-même");
        assertFalse(d.canUse(0, again), "une seule fois par Duel");
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Gilford the Legend", "Warrior Lady of the Wasteland", "Divine Sword - Phoenix Blade", "D.D. Warrior",
                "Warrior Elimination", "Fortress Whale", "Fortress Whale's Oath", "Exchange of the Spirit", "Marauding Captain",
                "Celtic Guardian", "Beaver Warrior", "Card Destruction", "Graceful Charity", "Dark Hole", "Pot of Greed",
                "Monster Reborn", "Lightning Blade", "Dark Magician"};
        FocusFuzzTest.run(120, 750_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
