package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot 12 (CT05, JUMP 9, DP08, promos) : un test par carte. */
class SpecialLot12Test {
    private static CardInstance top(RealDuel d, String name) { return extra(d, name, 0); }

    @Test
    void blackRoseDragonWipesTheFieldOrZeroesADefender() {
        RealDuel d = turn(3);
        CardInstance rose = top(d, "Black Rose Dragon");
        CardInstance tuner = d.monster("Junk Synchron", 0), rex = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance four = d.monster("Gemini Elf", 0), trap = d.setCard("Trap Hole", 1);
        procedure(d, 0, rose, tuner, four);
        fire(d, rose);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rex));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, rose));

        RealDuel e = turn(3);
        CardInstance rose2 = e.monster("Black Rose Dragon", 0), plant = e.grave("Dandylion", 0);
        CardInstance wall = e.monster("Blue-Eyes White Dragon", 1, DEF);
        e.ok(0, new Action.Activate(rose2.uid, "thorns", List.of(wall.uid)));
        e.settle();
        assertEquals(ZoneType.BANISHED, zone(e, plant));
        assertEquals(ATK, now(e, wall).position());
        assertEquals(0, e.atk(wall));
    }

    @Test
    void turboWarriorHalvesABigSynchroAndCannotBeTargetedByLowMonsters() {
        RealDuel d = turn(3);
        CardInstance turbo = d.monster("Turbo Warrior", 0), big = d.monster("Colossal Fighter", 1);
        attack(d, turbo, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));

        RealDuel e = turn(3);
        CardInstance mine = e.monster("Turbo Warrior", 0), arm = e.monster("Armory Arm", 0);
        assertFalse(e.submit(0, new Action.Activate(arm.uid, "equip", List.of(mine.uid))).accepted(), "Niveau 4 : pas de ciblage");
    }

    @Test
    void dandylionLeavesTwoTokensThatCannotBeTributedForASummon() {
        RealDuel d = turn(3);
        CardInstance lion = d.monster("Dandylion", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lion));
        var tokens = d.e.state().player(0).monsters();
        assertEquals(2, tokens.size());
        CardInstance six = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(six.uid, List.of(tokens.getFirst().uid))).accepted());
    }

    @Test
    void redEyesDarknessMetalComesByBanishingADragonAndCallsAnother() {
        RealDuel d = turn(3);
        CardInstance metal = d.hand("Red-Eyes Darkness Metal Dragon", 0), food = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance dead = d.grave("Blue-Eyes White Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(metal.uid, List.of(), Action.ANY_ZONE));
        pick(d, food);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, metal));
        d.ok(0, new Action.Activate(metal.uid, "call", List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertFalse(d.submit(0, new Action.Activate(metal.uid, "call", List.of())).accepted());
        CardInstance second = d.hand("Red-Eyes Darkness Metal Dragon", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(second.uid, List.of(), Action.ANY_ZONE)).accepted(), "1 fois par tour");
    }

    @Test
    void fortressWarriorTakesNoDamageAndSurvivesOneBattle() {
        RealDuel d = turn(2);
        CardInstance fort = d.monster("Fortress Warrior", 0), rex = d.monster("Blue-Eyes White Dragon", 1);
        int lp = d.lp(0);
        attack(d, rex, fort);
        d.settle();
        assertEquals(lp, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fort));
    }

    @Test
    void tuningwareCountsAsLevelTwoAndDraws() {
        RealDuel d = turn(3);
        CardInstance ware = d.monster("Tuningware", 0), tuner = d.monster("Junk Synchron", 0);
        CardInstance android = top(d, "Magical Android");
        int hand = d.handSize(0);
        procedure(d, 0, android, tuner, ware);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, android));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void armoryArmEquipsUnequipsAndBurns() {
        RealDuel d = turn(3);
        CardInstance arm = d.monster("Armory Arm", 0), elf = d.monster("Gemini Elf", 0), food = d.monster("Beaver Warrior", 1);
        arm.markProperlySummoned();
        d.ok(0, new Action.Activate(arm.uid, "equip", List.of(elf.uid)));
        d.settle();
        assertEquals(2900, d.atk(elf));
        assertFalse(d.submit(0, new Action.Activate(arm.uid, "unequip", List.of())).accepted(), "1 fois par tour");
        int lp = d.lp(1);
        attack(d, elf, food);
        d.settle();
        assertEquals(lp - (2900 - 1200) - 1200, d.lp(1));
        d.advanceTo(5, com.ygocraft.engine.phase.Phase.MAIN1);
        d.ok(0, new Action.Activate(arm.uid, "unequip", List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arm));
        assertEquals(1900, d.atk(elf));
    }

    @Test
    void giveAndTakeGivesAMonsterAndRaisesALevel() {
        RealDuel d = turn(3);
        CardInstance give = d.setCard("Give and Take", 0), dead = d.grave("Gemini Elf", 0), mine = d.monster("Beaver Warrior", 0);
        d.activate(0, give, dead, mine);
        d.settle();
        assertEquals(1, now(d, dead).controller());
        assertEquals(DEF, now(d, dead).position());
        assertEquals(8, d.e.viewFor(0).cards().stream().filter(c -> c.uid() == mine.uid).findFirst().orElseThrow().level());
    }

    @Test
    void limiterOverloadBringsSpeedWarriorFromTheDeck() {
        RealDuel d = turn(3);
        CardInstance over = d.setCard("Limiter Overload", 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.deck("Speed Warrior", 0);
        d.activate(0, mst, over);
        d.settle();
        assertNotNull(d.onField(0, "Speed Warrior"));
    }

    @Test
    void colossalFighterAssaultModeWeakensAndLeavesColossalFighter() {
        RealDuel d = turn(3);
        CardInstance assault = d.monster("Colossal Fighter/Assault Mode", 0), rex = d.monster("Blue-Eyes White Dragon", 1);
        d.grave("Beaver Warrior", 0);                       // Bête-Guerrier : ne compte pas
        d.grave("Speed Warrior", 0);
        CardInstance colossal = d.grave("Colossal Fighter", 0);
        colossal.markProperlySummoned();
        assertEquals(3000 - 200, d.atk(rex));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, assault);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, colossal));
        CardInstance hand = d.hand("Colossal Fighter/Assault Mode", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(hand.uid, List.of())).accepted());
    }

    @Test
    void chimeratechFortressEatsMachinesOnBothSides() {
        RealDuel d = turn(3);
        CardInstance fort = top(d, "Chimeratech Fortress Dragon");
        CardInstance core = d.monster("Cyber Dragon", 0), theirs = d.monster("Jinzo", 1), other = d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(tryProcedure(d, 0, fort, core, other), "pas une Machine");
        procedure(d, 0, fort, core, theirs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fort));
        assertEquals(ZoneType.GRAVEYARD, zone(d, core));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(2000, d.atk(fort));
        assertFalse(MaterialRules.fusionMaterial(RealDuel.card("Chimeratech Fortress Dragon"), fort.data));
        assertFalse(MaterialRules.fusionPossible(RealDuel.card("Chimeratech Fortress Dragon"), List.of(core.data, theirs.data)));
    }

    @Test
    void negateAttackLetsTheEndOfBattlePhaseEffectWaitForTheChain() {
        RealDuel d = turn(2);
        CardInstance flipper = d.monster("Miracle Flipper", 0), trap = d.setCard("Negate Attack", 0);
        CardInstance rex = d.monster("Blue-Eyes White Dragon", 1), elf = d.monster("Gemini Elf", 1);
        attack(d, rex, flipper);
        d.passAll();
        d.settle();
        d.ok(1, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT));
        d.activate(0, trap, elf);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flipper));
        assertEquals(1, now(d, flipper).controller());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Black Rose Dragon", "Turbo Warrior", "Dandylion", "Red-Eyes Darkness Metal Dragon", "Fortress Warrior", "Tuningware",
                "Armory Arm", "Give and Take", "Limiter Overload", "Colossal Fighter/Assault Mode", "Chimeratech Fortress Dragon",
                "Junk Synchron", "Speed Warrior", "Cyber Dragon", "Jinzo", "Colossal Fighter", "Blue-Eyes White Dragon", "Dark Hole",
                "Mystical Space Typhoon", "Foolish Burial"};
        var extra = java.util.Set.of("Black Rose Dragon", "Turbo Warrior", "Armory Arm", "Chimeratech Fortress Dragon", "Colossal Fighter");
        FocusFuzzTest.run(60, 1_200_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) {
                String n = cards[rng.nextInt(cards.length)];
                if (!extra.contains(n)) ids.add(RealDuel.card(n).id());
            }
            return new com.ygocraft.engine.DuelDeck(ids, extra.stream().sorted().map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
