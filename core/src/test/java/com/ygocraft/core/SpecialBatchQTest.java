package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux, lot Q (janvier 2006) : un test par carte à script. */
class SpecialBatchQTest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    @Test
    void lastDayOfWitchKillsOnlySpellcasters() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance spell = d.hand("Last Day of Witch", 0), warrior = d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, spell));
        CardInstance mine = d.monster("Dark Magician", 0), theirs = d.monster("Dark Magician", 1);
        d.activate(0, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, warrior));
    }

    @Test
    void necroshadeWaivesTributesOnce() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance hero = d.hand("Elemental HERO Bladedge", 0), other = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(hero.uid, List.of())).accepted());
        CardInstance shade = d.grave("Elemental HERO Necroshade", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(other.uid, List.of())).accepted(), "seulement un HÉROS Élémentaire");
        d.ok(0, new Action.NormalSummon(hero.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hero));
        assertEquals(ZoneType.GRAVEYARD, zone(d, shade));
        CardInstance second = d.hand("Elemental HERO Bladedge", 0);
        d.toBattle(3);
        d.advanceTo(5, com.ygocraft.engine.phase.Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(second.uid, List.of())).accepted(), "une seule fois");
    }

    @Test
    void heroRingStopsStrongAttackersOnly() {
        RealDuel d = new RealDuel();
        d.toBattle(2);
        CardInstance warrior = d.monster("Celtic Guardian", 0), ring = d.setCard("Hero Ring", 0);
        CardInstance strong = d.monster("Summoned Skull", 1), weak = d.monster("Beaver Warrior", 1);
        d.ok(1, new Action.DeclareAttack(weak.uid, warrior.uid));
        d.activate(0, ring, warrior);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, ring));
        assertThrows(AssertionError.class, () -> d.ok(1, new Action.DeclareAttack(strong.uid, warrior.uid)));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Last Day of Witch", "Elemental HERO Necroshade", "Hero Ring", "Elemental HERO Bladedge",
                "Elemental HERO Sparkman", "Celtic Guardian", "Beaver Warrior", "Dark Magician", "Summoned Skull",
                "Card Destruction", "Graceful Charity", "Dark Hole", "Pot of Greed", "Monster Reborn"};
        FocusFuzzTest.run(120, 751_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
