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

/** Février à avril 2006 (Sneak Peek SOI … Tournament Pack 8) : un test par carte à script. */
class SpecialBatchSTest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static void banish(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
    }

    @Test
    void ancientLampTurnsTheAttackAgainstItsSide() {
        RealDuel d = main();
        d.toBattle(2);
        CardInstance lamp = d.monster("Ancient Lamp", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance skull = d.monster("Summoned Skull", 1), weak = d.monster("Kuriboh", 1);
        int lp = d.lp(1);
        d.ok(1, new Action.DeclareAttack(skull.uid, lamp.uid));
        d.untilOffered(0, lamp);
        d.activate(0, lamp, weak);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lamp));
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(lp - 2200, d.lp(1), "2500 - 300 pour leur propriétaire");
    }

    @Test
    void ancientLampSummonsLaJinn() {
        RealDuel d = main();
        CardInstance lamp = d.monster("Ancient Lamp", 0), jinn = d.hand("La Jinn the Mystical Genie of the Lamp", 0);
        d.activate(0, lamp);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jinn));
    }

    @Test
    void blockmanLeavesOneTokenPerTurn() {
        RealDuel d = main();
        CardInstance block = d.hand("Blockman", 0);
        d.ok(0, new Action.NormalSummon(block.uid, List.of()));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, block);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, block));
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test
    void treasureMapAnswersABounce() {
        RealDuel d = main();
        CardInstance map = d.setCard("Treasure Map", 0), trunade = d.hand("Giant Trunade", 0);
        int hand = d.handSize(0);
        d.activate(0, trunade);
        d.untilOffered(0, map);
        d.activate(0, map);
        d.settle();
        assertTrue(d.handSize(0) >= hand, "Trunade jouée, +2 -1 : " + d.handSize(0));
        assertTrue(d.e.state().player(0).graveyard().size() >= 1);
    }

    @Test
    void heroSpiritNeedsAFallenHero() {
        RealDuel d = new RealDuel();
        d.toBattle(2);
        CardInstance spirit = d.setCard("Hero Spirit", 0), hero = d.monster("Elemental HERO Sparkman", 0);
        CardInstance skull = d.monster("Summoned Skull", 1), other = d.monster("Celtic Guardian", 1);
        assertFalse(d.canUse(0, spirit));
        d.ok(1, new Action.DeclareAttack(skull.uid, hero.uid));
        d.untilOffered(0, spirit);
        d.activate(0, spirit);
        d.settle();
        int lp = d.lp(0);
        CardInstance second = d.monster("Kuriboh", 0);
        d.ok(1, new Action.DeclareAttack(other.uid, second.uid));          // Celtic Guardian : non choisi
        d.settle();
        assertEquals(lp - 1100, d.lp(0), "seul le monstre choisi (Summoned Skull) est sans dommages");
    }

    @Test
    void golemsCountBanishedCards() {
        RealDuel d = main();
        CardInstance gold = d.monster("Golden Homunculus", 0), sun = d.monster("Helios - The Primordial Sun", 0);
        banish(d, "Kuriboh", 0);
        banish(d, "Kuriboh", 0);
        banish(d, "Pot of Greed", 0);
        banish(d, "Kuriboh", 1);
        assertEquals(1500 + 900, d.atk(gold));
        assertEquals(300, d.atk(sun));
    }

    @Test
    void heliosDuoTributesHeliosAndRisesStronger() {
        RealDuel d = main();
        CardInstance duo = d.hand("Helios Duo Megistus", 0), sun = d.monster("Helios - The Primordial Sun", 0);
        banish(d, "Kuriboh", 0);
        d.ok(0, new Action.ProcedureSummon(duo.uid, List.of(sun.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(200, d.atk(duo), "Helios envoyé au Cimetière, 1 monstre banni");
        d.toBattle(2);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.ok(1, new Action.DeclareAttack(skull.uid, duo.uid));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, duo));
        assertEquals(500, d.atk(duo));
    }

    @Test
    void skelengelDrawsWhenFlipped() {
        RealDuel d = main();
        CardInstance angel = d.monster("Skelengel", 0, BattlePosition.FACE_DOWN_DEFENSE);
        int hand = d.handSize(0);
        d.ok(0, new Action.FlipSummon(angel.uid));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void breathOfLightDestroysRocksOnly() {
        RealDuel d = main();
        CardInstance breath = d.hand("Breath of Light", 0), beaver = d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, breath));
        CardInstance rock = d.monster("Giant Soldier of Stone", 1);
        d.activate(0, breath);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rock));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
    }

    @Test
    void garmaSwordOathRitualSummons() {
        RealDuel d = main();
        CardInstance oath = d.hand("Garma Sword Oath", 0), sword = d.hand("Garma Sword", 0);
        CardInstance skull = d.monster("Summoned Skull", 0), beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, oath);
        for (int i = 0; i < 20 && zone(d, sword) != ZoneType.MONSTER_ZONE; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards q && q.promptKey().equals("ygocraft.select.ritual_tributes"))
                d.ok(q.player(), new Action.Select(List.of(skull.uid, beaver.uid)));
            else d.settleOneForTest();
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sword));
    }

    @Test
    void magicalArmShieldPutsAnotherMonsterInTheWay() {
        RealDuel d = main();
        d.toBattle(2);
        CardInstance shield = d.setCard("Magical Arm Shield", 0), mine = d.monster("Kuriboh", 0);
        CardInstance skull = d.monster("Summoned Skull", 1), theirs = d.monster("Celtic Guardian", 1);
        int lp = d.lp(0);
        d.ok(1, new Action.DeclareAttack(skull.uid, mine.uid));
        d.activate(0, shield, theirs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(lp - 1100, d.lp(0));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Ancient Lamp", "La Jinn the Mystical Genie of the Lamp", "Blockman", "Treasure Map", "Hero Spirit",
                "Golden Homunculus", "Helios - The Primordial Sun", "Helios Duo Megistus", "Skelengel", "Breath of Light",
                "Garma Sword", "Garma Sword Oath", "Magical Arm Shield", "Elemental HERO Sparkman", "Giant Trunade",
                "Giant Soldier of Stone", "Summoned Skull", "Kuriboh", "Monster Reborn", "Soul Release", "Pot of Greed", "Waboku"};
        FocusFuzzTest.run(200, 753_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
