package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** CP01 (Champion Pack: Game One) et UE02 (Ultimate Edition 2) : un test par carte à script. */
class SpecialBatchYTest {
    @Test
    void satelliteCannonChargesAtEachEndPhaseAndDischargesAfterAttacking() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance cannon = d.monster("Satellite Cannon", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1000, d.atk(cannon), "ma End Phase");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1000, d.atk(cannon), "pas la End Phase adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2000, d.atk(cannon));
        d.toBattle(5);
        int lp = d.lp(1);
        d.ok(0, new Action.DeclareAttack(cannon.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(lp - 2000, d.lp(1));
        assertEquals(0, d.atk(cannon));
    }

    @Test
    void satelliteCannonSurvivesLevelSevenButNotEight() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance cannon = d.monster("Satellite Cannon", 0);
        CardInstance seven = d.monster("Dark Magician", 1);          // Niveau 7
        CardInstance eight = d.monster("Blue-Eyes White Dragon", 1); // Niveau 8
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(seven.uid, cannon.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(cannon.uid).zone());
        d.ok(1, new Action.DeclareAttack(eight.uid, cannon.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(cannon.uid).zone());
    }

    @Test
    void dragonMasterKnightGrowsWithOtherDragonsAndNeedsAFusion() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance knight = d.monster("Dragon Master Knight", 0);
        assertEquals(5000, d.atk(knight), "lui-même ne compte pas");
        d.monster("Blue-Eyes White Dragon", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        assertEquals(5500, d.atk(knight), "seulement les miens");
        CardInstance second = d.hand("Dragon Master Knight", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(second.uid, java.util.List.of())).accepted());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Satellite Cannon", "Book of Moon", "Limiter Removal", "Enemy Controller", "Beaver Warrior",
                "Sakuretsu Armor", "Monster Reborn", "Mystical Space Typhoon", "Kuriboh"};
        FocusFuzzTest.run(60, 930_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of());
        });
    }
}
