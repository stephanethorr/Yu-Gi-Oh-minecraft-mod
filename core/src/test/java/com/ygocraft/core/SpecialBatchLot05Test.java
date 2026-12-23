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

/** YG01, LDPP, YDB1, WC08, GX05 : un test par carte et par interaction. */
class SpecialBatchLot05Test {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static void normalSummon(RealDuel d, CardInstance c, CardInstance... tributes) {
        d.ok(0, new Action.NormalSummon(c.uid, java.util.Arrays.stream(tributes).map(t -> t.uid).toList()));
    }

    // ------------------------------------------------------------------ Light and Darkness Dragon

    @Test
    void lightAndDarknessNegatesOncePerChainAndShrinks() {
        RealDuel d = main();
        CardInstance ladd = d.monster("Light and Darkness Dragon", 1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        int hand = d.handSize(0);
        d.activate(0, pot);
        d.settle();
        assertEquals(hand - 1, d.handSize(0), "Pot of Greed annulé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        assertEquals(2300, d.atk(ladd));
        assertEquals(1900, d.e.effectiveDef(ladd));
    }

    @Test
    void lightAndDarknessStopsWhenTooWeakAndCannotBeRevived() {
        RealDuel d = main();
        CardInstance ladd = d.monster("Light and Darkness Dragon", 1);
        for (int i = 0; i < 4; i++) {
            d.activate(0, d.hand("Pot of Greed", 0));
            d.settle();
        }
        assertEquals(800, d.atk(ladd));
        assertEquals(400, d.e.effectiveDef(ladd));
        int hand = d.handSize(0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(hand + 2, d.handSize(0), "DEF sous 500 : plus d'annulation");
        CardInstance old = d.grave("Light and Darkness Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(old.uid)).orElse(false));
    }

    @Test
    void lightAndDarknessLegacyRevivesAfterDestroyingItsSide() {
        RealDuel d = main();
        CardInstance ladd = d.monster("Light and Darkness Dragon", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance back = d.grave("Summoned Skull", 0), mine = d.setCard("Trap Hole", 0);
        d.toBattle(3);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, 0, ladd, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ladd));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, back));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    // ------------------------------------------------------------------ YDB1

    @Test
    void blizzardDragonFreezesOneMonster() {
        RealDuel d = main();
        d.toBattle(3);
        d.advanceTo(3, Phase.MAIN2);
        CardInstance blizzard = d.monster("Blizzard Dragon", 0), wall = d.monster("Summoned Skull", 1);
        d.activate(0, blizzard, wall);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(wall.uid, blizzard.uid)).accepted());
    }

    @Test
    void desMosquitoUsesCountersInsteadOfDyingInBattle() {
        RealDuel d = main();
        CardInstance mosquito = d.hand("Des Mosquito", 0);
        normalSummon(d, mosquito);
        d.settle();
        assertEquals(1500, d.atk(mosquito));
        d.toBattle(3);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, 0, mosquito, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mosquito));
        assertEquals(1000, d.atk(mosquito));
    }

    @Test
    void metalShooterSurvivesEffectDestructionTwiceThenDies() {
        RealDuel d = main();
        CardInstance fodder = d.monster("Beaver Warrior", 0), shooter = d.hand("Metal Shooter", 0);
        normalSummon(d, shooter, fodder);
        d.settle();
        assertEquals(2400, d.atk(shooter));
        for (int left = 1; left >= 0; left--) {
            d.activate(0, d.hand("Dark Hole", 0));
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, shooter));
            assertEquals(800 + 800 * left, d.atk(shooter));
        }
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, shooter));
    }

    // ------------------------------------------------------------------ WC08

    @Test
    void burdenWeakensOpponentByLevel() {
        RealDuel d = main();
        CardInstance mine = d.monster("Summoned Skull", 0), theirs = d.monster("Summoned Skull", 1);
        d.activate(0, d.hand("Burden of the Mighty", 0));
        d.settle();
        assertEquals(2500, d.atk(mine));
        assertEquals(1900, d.atk(theirs));
    }

    @Test
    void deepDiverPutsAMonsterOnTopOfTheDeck() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance diver = d.monster("Deep Diver", 0), skull = d.monster("Summoned Skull", 1);
        CardInstance wanted = d.deck("Dark Magician", 0);
        attack(d, 0, diver, skull);
        d.settle();
        d.ok(0, new Action.NextPhase());
        RdsBatchETest.toQuestion(d);
        d.ok(0, new Action.Select(List.of(wanted.uid)));
        assertEquals("Dark Magician", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void dimensionalPrisonBanishesTheAttacker() {
        RealDuel d = main();
        CardInstance prison = d.setCard("Dimensional Prison", 0);
        d.toBattle(2);
        CardInstance attacker = d.monster("Summoned Skull", 1);
        int lp = d.lp(0);
        attack(d, 1, attacker, null);
        d.activate(0, prison, attacker);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, attacker));
        assertEquals(lp, d.lp(0));
    }

    // ------------------------------------------------------------------ GX05

    @Test
    void nurseReficuleTurnsOpposingGainsIntoDamage() {
        RealDuel d = main();
        d.monster("Darklord Nurse Reficule", 0);
        d.toBattle(2);
        d.advanceTo(2, Phase.MAIN2);
        int lp = d.lp(1);
        d.activate(1, d.hand("Dian Keto the Cure Master", 1));
        d.settle();
        assertEquals(lp - 1000, d.lp(1));
    }

    @Test
    void brutalPotionGrowsWhenYouBurn() {
        RealDuel d = main();
        CardInstance skull = d.monster("Summoned Skull", 0), potion = d.setCard("Brutal Potion", 0);
        d.toBattle(3);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, potion, skull);
        d.settle();
        assertEquals(2500, d.atk(skull));
        d.activate(0, d.hand("Ookazi", 0));
        d.settle();
        assertEquals(3500, d.atk(skull));
        d.activate(0, d.hand("Ookazi", 0));
        d.settle();
        assertEquals(3500, d.atk(skull), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(skull));
    }

    @Test
    void darkCureHealsTheSummonerAndReficuleTurnsItAround() {
        RealDuel d = main();
        CardInstance cure = d.setCard("Dark Cure", 1);
        cure.setFaceUp(true);
        int lp = d.lp(0);
        normalSummon(d, d.hand("Beaver Warrior", 0));
        d.settle();
        assertEquals(lp + 600, d.lp(0));
        d.monster("Darklord Nurse Reficule", 1);
        d.advanceTo(3, Phase.MAIN1);
        int before = d.lp(0);
        normalSummon(d, d.hand("Beaver Warrior", 0));
        d.settle();
        assertEquals(before - 600, d.lp(0));
    }
}
