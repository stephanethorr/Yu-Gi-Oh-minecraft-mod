package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SD7 (Invincible Fortress) et WCPS06 : un test par carte à script. */
class SpecialBatchUTest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static boolean procedure(RealDuel d, CardInstance c, CardInstance mat) {
        return d.submit(0, new Action.ProcedureSummon(c.uid, List.of(mat.uid), Action.ANY_ZONE)).accepted();
    }

    @Test
    void exxodNeedsASphinxAndBurnsOnEarthFlipSummons() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance exxod = d.hand("Exxod, Master of The Guard", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0), sphinx = d.monster("Guardian Sphinx", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(exxod.uid, List.of(beaver.uid, sphinx.uid))).accepted());
        assertFalse(procedure(d, exxod, beaver), "pas un Sphinx");
        assertTrue(procedure(d, exxod, sphinx));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, exxod));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sphinx));
        CardInstance rock = d.monster("Giant Rat", 0, BattlePosition.FACE_DOWN_DEFENSE);
        int lp = d.lp(1);
        d.ok(0, new Action.FlipSummon(rock.uid));
        d.settle();
        assertEquals(lp - 1000, d.lp(1));
    }

    @Test
    void greatSpiritSwapsOriginalStatsThenHidesAgain() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance spirit = d.monster("Great Spirit", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(spirit.uid));
        PgdBatchDTest.fire(d, spirit, "swap", spirit);
        d.settle();
        assertEquals(1500, d.atk(spirit));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(500, d.atk(spirit), "fin du tour");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, spirit);
        d.settle();
        assertFalse(d.e.state().card(spirit.uid).isFaceUp());
    }

    @Test
    void canyonDoublesTheDamageOfAttacksOnADefendingRock() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance canyon = d.hand("Canyon", 0);
        d.activate(0, canyon);
        d.settle();
        CardInstance statue = d.monster("Guardian Statue", 0, BattlePosition.FACE_UP_DEFENSE);   // Rocher, DEF 1400
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        CardInstance weak = d.monster("Beaver Warrior", 1);                                       // ATK 1200
        int lp = d.lp(1);
        d.ok(1, new Action.DeclareAttack(weak.uid, statue.uid));
        d.settle();
        assertEquals(lp - 400, d.lp(1), "(1400 - 1200) × 2");
    }

    @Test
    void testamentNeedsThreeSpellcasters() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance testament = d.hand("Testament of the Arcane Lords", 0);
        List<Integer> mages = List.of(d.monster("Maha Vailo", 0).uid, d.monster("Maha Vailo", 0).uid, d.monster("Maha Vailo", 0).uid);
        assertFalse(d.submit(0, new Action.NormalSummon(testament.uid, mages.subList(0, 2))).accepted());
        d.ok(0, new Action.NormalSummon(testament.uid, mages));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, testament));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Exxod, Master of The Guard", "Great Spirit", "Canyon", "Testament of the Arcane Lords", "Guardian Sphinx",
                "Stone Statue of the Aztecs", "Giant Rat", "Maha Vailo", "Monster Reborn", "Mystical Space Typhoon", "Kuriboh"};
        FocusFuzzTest.run(60, 920_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
