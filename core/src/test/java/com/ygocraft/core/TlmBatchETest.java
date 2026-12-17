package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot E : Double Attack, Gift of the Martyr, Level Conversion Lab, Card of Sanctity. */
class TlmBatchETest {

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    @Test
    void doubleAttackDiscardsAHigherLevelMonsterToAttackTwice() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0);              // Niv. 4
        CardInstance skull = d.hand("Summoned Skull", 0);             // Niv. 6
        CardInstance da = d.hand("Double Attack", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, da);
        var cost = LodBatchBTest.question(d);
        assertEquals(List.of(skull.uid), cost.candidates(), "seul un monstre de Niveau supérieur (pas les Beaver Niv. 4)");
        d.ok(0, new Action.Select(List.of(skull.uid)));
        var target = LodBatchBTest.question(d);
        assertEquals(List.of(elf.uid), target.candidates());
        d.ok(0, new Action.Select(List.of(elf.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, skull).zone());
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1600, d.lp(1));
    }

    @Test
    void doubleAttackNeedsMainPhase1AndALowerLevelMonster() {
        RealDuel d = new RealDuel();
        d.monster("Mystical Elf", 0);
        CardInstance da = d.hand("Double Attack", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, da), "que des Beaver Niv. 4 en main : pas de coût");
        d.hand("Summoned Skull", 0);
        assertTrue(d.canUse(0, da));
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.canUse(0, da), "après la Battle Phase");
    }

    @Test
    void giftOfTheMartyrGivesThePrintedAtkUntilEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Gift of the Martyr", 0));
        d.ok(0, new Action.Select(List.of(skull.uid)));
        var target = LodBatchBTest.question(d);
        assertFalse(target.candidates().contains(skull.uid));
        d.ok(0, new Action.Select(List.of(elf.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, skull).zone());
        assertEquals(800 + 2500, d.atk(elf));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(800, d.atk(elf));
    }

    @Test
    void levelConversionLabSetsTheLevelOrSendsOnAOne() {
        boolean sawOne = false, sawLevel = false;
        for (long seed = 1; seed < 40 && !(sawOne && sawLevel); seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(1, Phase.MAIN1);
            List.copyOf(d.e.state().player(0).hand()).forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));
            CardInstance skull = d.hand("Summoned Skull", 0);
            d.activate(0, d.setCard("Level Conversion Lab", 0));
            d.settle();
            int die = d.events(DuelEvent.DiceRolled.class).getLast().value();
            assertFalse(d.events(DuelEvent.CardRevealed.class).isEmpty(), "montrée à l'adversaire");
            if (die == 1) {
                sawOne = true;
                assertEquals(ZoneType.GRAVEYARD, now(d, skull).zone());
            } else {
                sawLevel = true;
                assertEquals(die, d.e.effectiveLevel(now(d, skull)));
                if (die <= 4) {                                          // Invocable sans Sacrifice ce tour
                    d.ok(0, new Action.NormalSummon(skull.uid, List.of()));
                    d.settle();
                    assertEquals(ZoneType.MONSTER_ZONE, now(d, skull).zone());
                    assertEquals(die, d.e.effectiveLevel(now(d, skull)), "garde son Niveau une fois Invoqué");
                }
                d.advanceTo(2, Phase.MAIN1);
                assertEquals(6, d.e.effectiveLevel(now(d, skull)), "jusqu'à la fin du tour");
            }
        }
        assertTrue(sawOne && sawLevel);
    }

    @Test
    void cardOfSanctityBanishesEverythingElseAndDrawsTwo() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        List.copyOf(d.e.state().player(0).hand()).forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));
        CardInstance sanctity = d.hand("Card of Sanctity", 0);
        assertFalse(d.canUse(0, sanctity), "min. 1 autre carte en main");
        CardInstance other = d.hand("Hinotama", 0);
        d.activate(0, sanctity);
        d.settle();
        assertEquals(ZoneType.BANISHED, now(d, elf).zone());
        assertEquals(ZoneType.BANISHED, now(d, other).zone());
        assertEquals(2, d.handSize(0));
    }
}
