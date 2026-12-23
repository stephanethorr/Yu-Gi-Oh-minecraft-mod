package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SD10, SJCS 2007 A et CP02 : un test par carte nouvelle. */
class SpecialBatchAATest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void pick(RealDuel d, CardInstance... c) {
        var x = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(x.player(), new Action.Select(Arrays.stream(c).map(m -> m.uid).toList()));
    }

    private static void attack(RealDuel d, CardInstance a, CardInstance target) {
        d.ok(0, new Action.DeclareAttack(a.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
        d.settle();
    }

    /** Tour 3, Invocation par Sacrifice de {@code name} avec ces Gadgets, puis Battle Phase. */
    private static CardInstance gadjiltron(RealDuel d, String name, String... gadgets) {
        d.advanceTo(3, Phase.MAIN1);
        CardInstance g = d.hand(name, 0);
        List<Integer> tributes = Arrays.stream(gadgets).map(n -> d.monster(n, 0).uid).toList();
        d.ok(0, new Action.NormalSummon(g.uid, tributes));
        d.settle();
        d.toBattle(3);
        return g;
    }

    @Test
    void gadjiltronDragonGainsPiercingAndBurns() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance dragon = gadjiltron(d, "Ancient Gear Gadjiltron Dragon", "Green Gadget", "Yellow Gadget");
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);     // DEF 1500
        int lp = d.lp(1);
        attack(d, dragon, wall);
        assertEquals(lp - 1500 - 600, d.lp(1), "perçant (Vert) + destruction (Jaune)");
    }

    @Test
    void gadjiltronDragonRedBurnsOnBattleDamage() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance dragon = gadjiltron(d, "Ancient Gear Gadjiltron Dragon", "Red Gadget", "Beaver Warrior");
        int lp = d.lp(1);
        attack(d, dragon, null);
        assertEquals(lp - 3000 - 400, d.lp(1));
    }

    @Test
    void gadjiltronChimeraGainsAllThreeColours() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance green = gadjiltron(d, "Ancient Gear Gadjiltron Chimera", "Green Gadget");
        assertEquals(2600, d.atk(green));
        RealDuel r = SpecialBatchATest.main();
        CardInstance red = gadjiltron(r, "Ancient Gear Gadjiltron Chimera", "Red Gadget");
        int lp = r.lp(1);
        attack(r, red, null);
        assertEquals(lp - 2300 - 500, r.lp(1));
        RealDuel y = SpecialBatchATest.main();
        CardInstance yellow = gadjiltron(y, "Ancient Gear Gadjiltron Chimera", "Yellow Gadget");
        CardInstance food = y.monster("Beaver Warrior", 1);
        int before = y.lp(1);
        attack(y, yellow, food);
        assertEquals(before - (2300 - 1200) - 700, y.lp(1));
    }

    @Test
    void engineerDestroysASpellTrapAfterAttackingAndResistsTraps() {
        RealDuel d = SpecialBatchATest.main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance engineer = d.monster("Ancient Gear Engineer", 0);
        CardInstance foe = d.setCard("Sakuretsu Armor", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(engineer.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, engineer));
        CardInstance breaker = d.setCard("Raigeki Break", 0), fuel = d.hand("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, breaker, engineer);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, engineer), "Piège annulé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, breaker));
    }

    @Test
    void bootUpSoldierGrowsWithAGadget() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance boot = d.monster("Boot-Up Soldier - Dread Dynamo", 0);
        assertEquals(0, d.atk(boot));
        d.monster("Green Gadget", 0);
        assertEquals(2000, d.atk(boot));
    }

    @Test
    void redAndYellowGadgetsSearchTheNextOne() {
        for (String[] pair : new String[][]{{"Red Gadget", "Yellow Gadget"}, {"Yellow Gadget", "Green Gadget"}}) {
            RealDuel d = SpecialBatchATest.main();
            d.deck(pair[1], 0);
            CardInstance gadget = d.hand(pair[0], 0);
            d.ok(0, new Action.NormalSummon(gadget.uid, List.of()));
            PgdBatchDTest.fire(d, gadget, "gear");
            d.passAll();
            d.settle();
            assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals(pair[1])), pair[0]);
        }
    }

    @Test
    void workshopRecoversAnAncientGear() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance golem = d.grave("Ancient Gear Golem", 0), shop = d.hand("Ancient Gear Workshop", 0);
        d.activate(0, shop, golem);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, golem));
    }

    @Test
    void tankBoostsAndBurnsWhenDestroyed() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance soldier = d.monster("Ancient Gear Soldier", 0), tank = d.hand("Ancient Gear Tank", 0);
        int base = d.atk(soldier);
        d.activate(0, tank, soldier);
        d.settle();
        assertEquals(base + 600, d.atk(soldier));
        CardInstance wind = d.hand("Mystical Space Typhoon", 0);
        int lp = d.lp(1);
        d.activate(0, wind, tank);
        d.settle();
        assertEquals(lp - 600, d.lp(1));
    }

    @Test
    void tankBurnsWhenItsMonsterLeaves() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance soldier = d.monster("Ancient Gear Soldier", 0), tank = d.hand("Ancient Gear Tank", 0);
        d.activate(0, tank, soldier);
        d.settle();
        CardInstance fissure = d.hand("Smashing Ground", 1);
        d.advanceTo(2, Phase.MAIN1);
        int lp = d.lp(1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, tank));
        assertEquals(lp - 600, d.lp(1));
    }

    @Test
    void explosiveBurnsHalfTheOriginalAtk() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance golem = d.monster("Ancient Gear Golem", 0), boom = d.hand("Ancient Gear Explosive", 0);
        int lp = d.lp(1);
        d.activate(0, boom, golem);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, golem));
        assertEquals(lp - 1500, d.lp(1));
    }

    @Test
    void fistDestroysTheMonsterItBattled() {
        RealDuel d = SpecialBatchATest.main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance soldier = d.monster("Ancient Gear Soldier", 0), fist = d.hand("Ancient Gear Fist", 0);
        CardInstance wall = d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);     // DEF 2000
        d.activate(0, fist, soldier);
        d.settle();
        d.toBattle(3);
        attack(d, soldier, wall);
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void strongholdBecomesAMonsterAndGrowsWithThreeGadgets() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance fort = d.setCard("Stronghold the Moving Fortress", 0);
        d.activate(0, fort);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fort));
        assertEquals(0, d.atk(fort));
        d.monster("Green Gadget", 0);
        d.monster("Red Gadget", 0);
        d.monster("Yellow Gadget", 0);
        assertEquals(3000, d.atk(fort));
    }

    @Test
    void crushCardVirusWipesStrongMonstersAndProtectsTheOpponent() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance food = d.monster("Kuriboh", 0), virus = d.setCard("Crush Card Virus", 0);
        CardInstance big = d.monster("Summoned Skull", 1), small = d.monster("Beaver Warrior", 1);
        CardInstance held = d.hand("Blue-Eyes White Dragon", 1), stocked = d.deck("Dark Magician", 1);
        d.activate(0, virus);
        pick(d, food);
        d.passAll();
        pick(d, stocked);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(ZoneType.GRAVEYARD, zone(d, held));
        assertEquals(ZoneType.GRAVEYARD, zone(d, stocked));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        int lp = d.lp(1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(lp, d.lp(1));
        CardInstance fire = d.hand("Ookazi", 0);
        d.activate(0, fire);
        d.settle();
        assertEquals(lp - 800, d.lp(1), "protection finie au tour 3");
    }

    @Test
    void magicalStoneExcavationDiscardsTwoForASpell() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance pot = d.grave("Pot of Greed", 0), stone = d.hand("Magical Stone Excavation", 0);
        CardInstance a = d.hand("Beaver Warrior", 0), b = d.hand("Beaver Warrior", 0);
        d.activate(0, stone, pot);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, pot));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }
}
