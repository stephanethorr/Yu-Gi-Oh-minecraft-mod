package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.MfcBatchATest.pick;
import static org.junit.jupiter.api.Assertions.*;

/** CRV, lot C : Fusion et cartes HERO/Kuriboh. */
class CrvBatchCTest {

    private static RealDuel main1() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    private static CardInstance extra(RealDuel d, String name, int p) {
        return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK);
    }

    private static boolean in(RealDuel d, int p, ZoneType z, String name) {
        return !d.where(p, z, c -> c.data.name().equals(name)).isEmpty();
    }

    @Test
    void powerBondDoublesTheOriginalAtkThenBurnsItsControllerAtTheEndPhase() {
        RealDuel d = main1();
        d.hand("Cyber Dragon", 0);
        d.monster("Cyber Dragon", 0);
        extra(d, "Cyber Twin Dragon", 0);
        d.activate(0, d.hand("Power Bond", 0));
        d.settle();
        CardInstance twin = d.onField(0, "Cyber Twin Dragon");
        assertNotNull(twin);
        assertEquals(5600, d.atk(twin));
        assertEquals(8000, d.lp(0));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000 - 2800, d.lp(0));
    }

    @Test
    void powerBondOnlyFusesMachines() {
        RealDuel d = main1();
        d.monster("Gaia The Fierce Knight", 0);
        d.hand("Curse of Dragon", 0);
        extra(d, "Gaia the Dragon Champion", 0);
        assertFalse(d.canUse(0, d.hand("Power Bond", 0)));
    }

    @Test
    void miracleFusionBanishesMaterialsFromFieldAndGraveyardButNotHand() {
        RealDuel d = main1();
        extra(d, "Elemental HERO Flame Wingman", 0);
        d.hand("Elemental HERO Avian", 0);
        d.monster("Elemental HERO Burstinatrix", 0);
        CardInstance miracle = d.hand("Miracle Fusion", 0);
        assertFalse(d.canUse(0, miracle), "Avian en main ne compte pas");
        d.grave("Elemental HERO Avian", 0);
        d.activate(0, miracle);
        d.settle();
        assertNotNull(d.onField(0, "Elemental HERO Flame Wingman"));
        assertTrue(in(d, 0, ZoneType.BANISHED, "Elemental HERO Avian") && in(d, 0, ZoneType.BANISHED, "Elemental HERO Burstinatrix"));
    }

    @Test
    void dragonsMirrorFusesADragonFromTheGraveyard() {
        RealDuel d = main1();
        extra(d, "Gaia the Dragon Champion", 0);
        extra(d, "Cyber Twin Dragon", 0);
        d.grave("Gaia The Fierce Knight", 0);
        d.grave("Curse of Dragon", 0);
        d.activate(0, d.hand("Dragon's Mirror", 0));
        d.settle();
        assertNotNull(d.onField(0, "Gaia the Dragon Champion"));
        assertEquals(2, d.where(0, ZoneType.BANISHED, c -> true).size());
    }

    @Test
    void fusionRecoveryReturnsPolymerizationAndAFusionMaterialOnly() {
        RealDuel d = main1();
        d.hand("Cyber Dragon", 0);
        d.hand("Cyber Dragon", 0);
        extra(d, "Cyber Twin Dragon", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.settle();
        CardInstance beaver = d.grave("Beaver Warrior", 0);
        CardInstance poly = d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Polymerization")).getFirst();
        CardInstance cyber = d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Cyber Dragon")).getFirst();
        CardInstance recovery = d.hand("Fusion Recovery", 0);
        assertFalse(d.submit(0, new Action.Activate(recovery.uid, "activate", java.util.List.of(poly.uid, beaver.uid))).accepted(),
                "Beaver Warrior n'a pas servi de Matériel");
        d.activate(0, recovery, poly, cyber);
        d.settle();
        assertTrue(in(d, 0, ZoneType.HAND, "Polymerization") && in(d, 0, ZoneType.HAND, "Cyber Dragon"));
    }

    @Test
    void wroughtweilerReturnsAHeroAndPolymerizationWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        d.grave("Elemental HERO Avian", 1);
        d.grave("Polymerization", 1);
        CardInstance dog = d.monster("Wroughtweiler", 1);
        CardInstance dm = d.monster("Dark Magician", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(dm.uid, dog.uid));
        d.settle();
        assertTrue(in(d, 1, ZoneType.HAND, "Elemental HERO Avian") && in(d, 1, ZoneType.HAND, "Polymerization"));
    }

    @Test
    void bubbleShuffleDefendsBothTributesBubblemanAndSummonsAHero() {
        RealDuel d = main1();
        CardInstance bubble = d.monster("Elemental HERO Bubbleman", 0);
        CardInstance dm = d.monster("Dark Magician", 1);
        d.hand("Elemental HERO Clayman", 0);
        d.activate(0, d.hand("Bubble Shuffle", 0), bubble, dm);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.onField(1, "Dark Magician").position());
        assertNull(d.onField(0, "Elemental HERO Bubbleman"));
        assertNotNull(d.onField(0, "Elemental HERO Clayman"));
    }

    @Test
    void transcendentWingsSummonsLv10FromTheDeckAndLv10WipesAttackersInTheOpponentsBattlePhase() {
        RealDuel d = main1();
        CardInstance kuriboh = d.monster("Winged Kuriboh", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance a = d.hand("Beaver Warrior", 0), b = d.hand("Beaver Warrior", 0);
        d.deck("Winged Kuriboh LV10", 0);
        assertFalse(d.canUse(0, d.hand("Winged Kuriboh LV10", 0)), "pas d'Invocation Normale");
        d.activate(0, d.hand("Transcendent Wings", 0));
        pick(d, kuriboh, a, b);
        d.settle();
        CardInstance lv10 = d.onField(0, "Winged Kuriboh LV10");
        assertNotNull(lv10);

        CardInstance dm = d.monster("Dark Magician", 1);
        d.monster("Mystical Elf", 1);                                          // 800 ATK en Attaque
        d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);  // reste
        assertFalse(d.canUse(0, lv10), "seulement pendant la Battle Phase adverse");
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(dm.uid, lv10.uid));
        d.untilOffered(0, lv10);
        d.activate(0, lv10, "wipe");
        d.settle();
        assertNull(d.onField(1, "Dark Magician"));
        assertNull(d.onField(1, "Mystical Elf"));
        assertNotNull(d.onField(1, "Giant Soldier of Stone"));
        assertEquals(8000 - 2500 - 800, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void sparkBlasterChangesPositionsAndIsDestroyedAfterThreeUses() {
        RealDuel d = main1();
        CardInstance spark = d.monster("Elemental HERO Sparkman", 0);
        CardInstance blaster = MfcBatchATest.equip(d, "Spark Blaster", 0, spark);
        CardInstance elf = d.monster("Mystical Elf", 1);
        for (int i = 0; i < 3; i++) {
            d.activate(0, blaster, "blast", elf);
            d.settle();
            elf = d.onField(1, "Mystical Elf");
            assertEquals(i % 2 == 0 ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK, elf.position());
            assertEquals(i < 2, blaster.zone().isOnField(), "utilisation " + (i + 1));
        }
    }
}
