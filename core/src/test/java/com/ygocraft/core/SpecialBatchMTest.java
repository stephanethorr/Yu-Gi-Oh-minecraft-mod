package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux, lot M (juin à août 2005) : un test par carte à effet. */
class SpecialBatchMTest {
    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static void pick(RealDuel d, CardInstance c) {
        PendingDecision.SelectCards s = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(s.player(), new Action.Select(List.of(c.uid)));
    }

    private static boolean summon(RealDuel d, CardInstance c, CardInstance... tributes) {
        return d.submit(0, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(t -> t.uid).toList())).accepted();
    }

    private static boolean inHand(RealDuel d, int p, String name) {
        return d.e.state().player(p).hand().stream().anyMatch(c -> c.data.name().equals(name));
    }

    @Test
    void toonCannonSoldierShootsTributes() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance soldier = d.monster("Toon Cannon Soldier", 0), beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, soldier);
        pick(d, beaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, beaver.zone());
        assertEquals(7500, d.lp(1));
        d.activate(0, soldier);
        d.settle();
        assertEquals(7000, d.lp(1), "elle peut se sacrifier elle-même");
    }

    @Test
    void searchSpellsAddOnlyTheirCard() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance table = d.hand("Toon Table of Contents", 0), sage = d.hand("Fusion Sage", 0);
        assertFalse(d.canUse(0, table));
        assertFalse(d.canUse(0, sage));
        d.deck("Toon World", 0);
        d.deck("Polymerization", 0);
        d.activate(0, table);
        d.settle();
        assertTrue(inHand(d, 0, "Toon World"));
        d.activate(0, sage);
        d.settle();
        assertTrue(inHand(d, 0, "Polymerization"));
    }

    @Test
    void restructerRevolutionCountsTheOpponentsHand() {
        RealDuel d = SpecialBatchATest.main();
        int n = d.handSize(1);
        d.activate(0, d.hand("Restructer Revolution", 0));
        d.settle();
        assertTrue(n > 0);
        assertEquals(8000 - 200 * n, d.lp(1));
    }

    @Test
    void acidRainDestroysOnlyMachines() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance rain = d.hand("Acid Rain", 0), beaver = d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, rain));
        CardInstance mine = d.monster("Machine King", 0), theirs = d.monster("Machine King", 1);
        d.activate(0, rain);
        d.settle();
        assertEquals(List.of(ZoneType.GRAVEYARD, ZoneType.GRAVEYARD, ZoneType.MONSTER_ZONE), List.of(mine.zone(), theirs.zone(), beaver.zone()));
    }

    @Test
    void toonMaskedSorcererDrawsAfterItsDirectAttack() {
        RealDuel d = new RealDuel();
        d.setCard("Toon World", 0).setFaceUp(true);
        CardInstance sorcerer = d.monster("Toon Masked Sorcerer", 0);
        d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        int hand = d.handSize(0);
        attack(d, 0, sorcerer, null);
        d.settle();
        assertEquals(7100, d.lp(1));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void toonDefenseTurnsAnAttackOnASmallToonIntoADirectAttack() {
        RealDuel d = new RealDuel();
        CardInstance defense = d.setCard("Toon Defense", 0);
        defense.setFaceUp(true);
        CardInstance toon = d.monster("Toon Gemini Elf", 0), beaver = d.monster("Beaver Warrior", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, toon);
        PgdBatchDTest.fire(d, defense, "defense");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, toon.zone());
        assertEquals(8000 - 2300, d.lp(0));
        d.toBattle(4);
        attack(d, 1, gaia, beaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, beaver.zone(), "pas un Toon");
    }

    @Test
    void tylerBurnsForTheAtkOfItsVictim() {
        RealDuel d = new RealDuel();
        CardInstance tyler = d.monster("Tyler the Great Warrior", 0), beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, tyler, beaver);
        d.settle();
        assertEquals(8000 - (3000 - 1200) - 1200, d.lp(1));
    }

    @Test
    void worldChampionshipPrizesNeedThreeTributesOfTheirType() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance king = d.hand("King of Destruction - Xexex", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance a = d.monster("Kuriboh", 0), b = d.monster("Kuriboh", 0), c = d.monster("Kuriboh", 0);
        assertFalse(summon(d, king, a, b));
        assertFalse(summon(d, king, a, b, beaver));
        assertTrue(summon(d, king, a, b, c));

        RealDuel e = SpecialBatchATest.main();
        CardInstance queen = e.hand("Queen of Fate - Eternia", 0);
        CardInstance[] fairies = {e.monster("Dancing Fairy", 0), e.monster("Dancing Fairy", 0), e.monster("Dancing Fairy", 0)};
        CardInstance fiend = e.monster("Kuriboh", 0);
        assertFalse(summon(e, queen, fairies[0], fairies[1], fiend));
        assertTrue(summon(e, queen, fairies));
    }

    /** Duels au hasard avec les cartes du lot. */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Toon Cannon Soldier", "Toon Table of Contents", "Fusion Sage", "Polymerization", "Restructer Revolution", "Acid Rain",
                "Toon Masked Sorcerer", "Toon Defense", "Toon World", "Tyler the Great Warrior", "King of Destruction - Xexex", "Queen of Fate - Eternia",
                "Toon Gemini Elf", "Machine King", "Kuriboh", "Dancing Fairy", "Mystical Space Typhoon"};
        FocusFuzzTest.run(60, 720_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
