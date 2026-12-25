package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.OrcsATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** GAOV lot A. */
class GaovATest {
    @Test
    void fireflyLevelStatsAndItLooksAtSetCardsWhenEquipped() {
        RealDuel d = main();
        CardInstance fly = d.monster("Inzektor Firefly", 0);
        d.setCard("Mystical Space Typhoon", 1);
        CardInstance hornet = d.grave("Inzektor Hornet", 0);
        d.activate(0, fly, "inz_equip");
        d.passThenPick(hornet);
        fire(d, fly);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.look_at", q.promptKey());
        assertEquals(1, q.candidates().size());
        d.settle();
    }

    @Test
    void fireflyWornGivesOneLevel() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        wear(d, host, "Inzektor Firefly");
        assertEquals(4, level(d, host));
        assertEquals(1700, d.atk(host));
    }

    @Test
    void ladybugRaisesALevelByOneOrTwo() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 0);
        CardInstance bug = wear(d, host, "Inzektor Ladybug");
        assertEquals(5, level(d, host));
        d.activate(0, bug, "inz_level_up");
        pick(d, wolf);
        option(d, 1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug));
        assertEquals(6, level(d, wolf));
        d.endTurn();
        assertEquals(6, level(d, wolf), "l'augmentation reste");
    }

    @Test
    void earwigGivesAtkThenAThousandMoreUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance ear = wear(d, host, "Inzektor Earwig");
        assertEquals(2600, d.atk(host));
        assertEquals(3, level(d, host));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), ear);
        d.settle();
        assertEquals(2600, d.atk(host));
        d.endTurn();
        assertEquals(1600, d.atk(host));
    }

    @Test
    void gigaCricketFromTheGraveyardWithAnInsectCostAndPierces() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Ant", 0);
        CardInstance cricket = d.grave("Inzektor Giga-Cricket", 0);
        assertFalse(d.canUse(0, cricket), "aucun Insecte à bannir (lui-même ne compte pas)");
        CardInstance food = d.grave("Inzektor Hornet", 0);
        d.activate(0, cricket, host);
        d.passThenPick(food);
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cricket));
        assertEquals(2000, d.atk(host));
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF);
        attack(d, host, wall);
        d.settle();
        assertEquals(8000 - (2000 - 1500), d.lp(1));
    }

    private static CardInstance stag(RealDuel d) {
        CardInstance x = extra(d, "Inzektor Exa-Stag", 0);
        CardInstance a = d.monster("Inzektor Centipede", 0), b = d.monster("Inzektor Ant", 0);
        wear(d, a, "Inzektor Ladybug");
        wear(d, b, "Inzektor Ladybug");
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        return x;
    }

    @Test
    void exaStagSeizesAMonsterFromFieldOrGraveyard() {
        RealDuel d = main();
        CardInstance x = stag(d);
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, x, wolf);
        d.passAll();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, wolf));
        assertEquals(0, now(d, wolf).controller());
        assertEquals(800 + 1000, d.atk(x));
        assertFalse(d.canUse(0, x), "une fois par tour");
        d.endTurn();
        d.endTurn();
        CardInstance dead = d.grave("Summoned Skull", 1);
        d.activate(0, x, dead);
        d.passAll();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
        d.settle();
        assertEquals(800 + 1000 + 1250, d.atk(x));
    }

    @Test
    void finalInzektionSendsFiveAndWipesAndSilencesHandEffects() {
        RealDuel d = main();
        CardInstance[] mine = new CardInstance[5];
        for (int i = 0; i < 4; i++) mine[i] = d.monster("Inzektor Ant", 0);
        CardInstance fin = d.hand("Final Inzektion", 0);
        assertFalse(d.canUse(0, fin), "rien à détruire et 4 Inzektor");
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1), st = d.setCard("Fissure", 1);
        assertFalse(d.canUse(0, fin), "il en faut 5");
        mine[4] = d.monster("Inzektor Ant", 0);
        d.activate(0, fin);
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(java.util.Arrays.stream(mine).map(c -> c.uid).toList()));
        CardInstance kuriboh = d.hand("Kuriboh", 1);
        d.settle();
        for (CardInstance c : mine) assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, st));
        CardInstance attacker = d.monster("Gene-Warped Warwolf", 0);
        attack(d, attacker, null);
        d.assertNeverOffered(1, kuriboh);
    }

    @Test
    void zektarrowStopsResponsesToTheEquippedMonstersEffects() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        d.equip("Inzektor Crossbow - Zektarrow", 0, host);
        assertEquals(2100, d.atk(host));
        CardInstance st = d.setCard("Mystical Space Typhoon", 1);
        d.grave("Inzektor Hornet", 0);
        d.activate(0, host, "inz_equip");
        d.assertNeverOffered(1, st);
    }

    @Test
    void zektarrowLetsResponsesToOtherMonstersEffects() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance other = d.monster("Inzektor Hornet", 0);
        d.equip("Inzektor Crossbow - Zektarrow", 0, host);
        CardInstance st = d.setCard("Mystical Space Typhoon", 1);
        d.grave("Inzektor Ant", 0);
        d.activate(0, other, "inz_equip");
        d.windowFor(1);
        assertTrue(d.canUse(1, st));
    }

    @Test
    void zektConversionSteelsTheAttackerWhileItWearsYourInzektor() {
        RealDuel d = new RealDuel();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance mine = d.monster("Inzektor Ant", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance conversion = d.setCard("Zekt Conversion", 0);
        attack(d, foe, mine);
        d.untilOffered(0, conversion);
        d.activate(0, conversion, foe);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
        assertEquals(8000, d.lp(0));
        d.endTurn();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), mine);
        d.settle();
        assertEquals(1, now(d, foe).controller(), "le contrôle revient quand l'Équipement part");
    }

    @Test
    void gauntletAddsDefAndProtectsFromOpponentDestruction() {
        RealDuel d = main();
        CardInstance host = d.monster("Inzektor Centipede", 0);
        CardInstance gauntlet = d.setCard("Inzektor Gauntlet", 0);
        d.activate(0, gauntlet, host);
        d.settle();
        assertEquals(2200, def(d, host));
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host));
    }

    @Test
    void overlayEaterMovesAMaterialFromTheirMonsterToYours() {
        RealDuel d = main();
        CardInstance theirs = extra(d, "Number 39: Utopia", 1);
        d.e.state().moveCard(theirs, ZoneType.MONSTER_ZONE, 1, 0);
        theirs.setPosition(ATK);
        CardInstance unit = d.grave("Gene-Warped Warwolf", 1);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 1, theirs.uid);
        CardInstance eater = d.grave("Overlay Eater", 0);
        assertFalse(d.canUse(0, eater), "aucun Xyz à vous");
        CardInstance mine = extra(d, "Number 17: Leviathan Dragon", 0);
        d.e.state().moveCard(mine, ZoneType.MONSTER_ZONE, 0, 0);
        mine.setPosition(ATK);
        d.activate(0, eater);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, eater));
        assertEquals(List.of(unit.uid), now(d, mine).overlayUnits().stream().map(c -> c.uid).toList());
        assertTrue(now(d, theirs).overlayUnits().isEmpty());
    }

    @Test
    void wackyMagicDestroysByNumberOfSpellsBanished() {
        RealDuel d = main();
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 1), big = d.monster("Summoned Skull", 1);
        CardInstance magic = d.hand("That Wacky Magic!", 0);
        assertFalse(d.canUse(0, magic));
        CardInstance spell = d.grave("Fissure", 0);
        d.activate(0, magic);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, spell));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf), "DEF 100 ≤ 300");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big), "DEF 1200 > 300");
    }

    @Test
    void flelfRevealsToAddALevelUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance elf = d.monster("Flelf", 0);
        TdgsKit.emptyHand(d, 0);
        assertFalse(d.canUse(0, elf));
        CardInstance skull = d.hand("Summoned Skull", 0);
        d.activate(0, elf);
        d.passThenPick(skull);
        assertEquals(8, level(d, elf));
        assertEquals(ZoneType.HAND, zone(d, skull));
        assertFalse(d.canUse(0, elf), "une fois par tour");
        d.endTurn();
        assertEquals(2, level(d, elf));
    }

    @Test
    void overlayOwlPaysToDetachFromAnyMonster() {
        RealDuel d = main();
        CardInstance owl = d.monster("Overlay Owl", 0);
        assertFalse(d.canUse(0, owl), "aucun Matériel");
        CardInstance theirs = extra(d, "Number 39: Utopia", 1);
        d.e.state().moveCard(theirs, ZoneType.MONSTER_ZONE, 1, 0);
        theirs.setPosition(ATK);
        CardInstance unit = d.grave("Gene-Warped Warwolf", 1);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 1, theirs.uid);
        d.activate(0, owl);
        d.settle();
        assertEquals(7400, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, unit));
    }

    @Test
    void doomDonutsFlipDestroysEveryZeroStatMonster() {
        RealDuel d = main();
        CardInstance donuts = d.monster("Doom Donuts", 0, DOWN);
        CardInstance mantis = d.monster("Inzektor Giga-Mantis", 0);
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 1);
        CardInstance weevil = d.monster("Inzektor Giga-Weevil", 1);
        d.ok(0, new Action.FlipSummon(donuts.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, donuts));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mantis), "DEF 0");
        assertEquals(ZoneType.GRAVEYARD, zone(d, weevil), "ATK 0");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wolf));
    }
}
