package com.ygocraft.core;

import com.ygocraft.engine.effect.DrawEffects;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.core.ThsfATest.main;
import static com.ygocraft.core.ThsfATest.run;
import static org.junit.jupiter.api.Assertions.*;

/** Effets de pioche non activables quand le joueur ne peut pas piocher ({@link DrawEffects}). */
class DrawEffectsTest {
    private static void reload(RealDuel d, int p) {
        for (int i = 0; i < 9; i++) d.deck("Beaver Warrior", p);
        CardInstance r = d.hand("Igknight Reload", p), m = d.hand("Majespecter Cat - Nekomata", p);
        d.activate(p, r);
        run(d, m);
    }

    @Test
    void everyKeyIsADeclaredDrawingEffect() {
        DrawEffects.KEYS.forEach((id, draw) -> {
            var effects = RealDuel.scripts().effectsOf(id);
            for (String key : draw.keys())
                assertTrue(effects.stream().anyMatch(e -> e.key().equals(key) && e.drawsCards()), id + " " + key);
        });
    }

    @Test
    void anOpponentDrawEffectStaysUsableWhenOnlyIAmLockedAndTheOtherWayRound() {
        RealDuel d = main();
        CardInstance bribe = d.setCard("Heavy Slump", 0);
        for (int i = 0; i < 8; i++) d.hand("Beaver Warrior", 1);
        assertTrue(d.canUse(0, bribe));
        reload(d, 0);
        assertTrue(d.canUse(0, bribe), "c'est l'adversaire qui pioche");
    }

    @Test
    void theLockEndsWithTheTurnAndDoesNotTouchTheOpponent() {
        RealDuel d = main();
        reload(d, 0);
        CardInstance mine = d.setCard("Jar of Greed", 0), theirs = d.setCard("Jar of Greed", 1);
        assertFalse(d.canUse(0, mine));
        d.endTurn();
        d.untilOffered(1, theirs);
        d.endTurn();
        d.untilOffered(0, mine);
    }

    @Test
    void anIgnitionDrawAndTheSanctuaryProtectorAreCoveredToo() {
        RealDuel d = main();
        CardInstance library = d.monster("Cardcar D", 0);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.monster("Protector of the Sanctuary", 1);
        assertFalse(d.canUse(0, pot), "Protector : pas de pioche hors Draw Phase");
        assertFalse(d.canUse(0, library));
    }

    @Test
    void byOrderOfTheEmperorIsNotActivatedIfTheNegatedPlayerCannotDraw() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance order = d.setCard("By Order of the Emperor", 0);
        d.monster("Protector of the Sanctuary", 0);
        CardInstance raccoon = d.hand("Majespecter Raccoon - Bunbuku", 1);
        d.deck("Majespecter Cat - Nekomata", 1);
        normal(d, 1, raccoon);
        fire(d, raccoon);
        assertFalse(d.offer(0, order, "decree").isPresent());
    }

    @Test
    void docsDrawCardsAreRefusedWhileMyDrawsAreLocked() {
        RealDuel d = main();
        CardInstance contract = d.setCard("Dark Contract with the Gate", 0), laundering = d.setCard("Contract Laundering", 0);
        CardInstance wings = d.grave("Fluffal Wings", 0);
        d.setCard("Toy Vendor", 0).setFaceUp(true);
        contract.setFaceUp(true);
        d.grave("Fluffal Bear", 0);
        CardInstance reborn = d.grave("Shuffle Reborn", 0);
        assertTrue(d.canUse(0, laundering), "Contract Laundering avant le verrou");
        assertTrue(d.canUse(0, wings), "Fluffal Wings avant le verrou");
        assertTrue(d.canUse(0, reborn), "Shuffle Reborn avant le verrou");
        reload(d, 0);
        assertFalse(d.canUse(0, laundering));
        assertFalse(d.canUse(0, wings));
        assertFalse(d.canUse(0, reborn));
    }

    @Test
    void theStrictDrawCardsOfDimensionOfChaosAreListed() {
        for (long id : new long[]{1637760L, 14816688L, 41141943L, 46259438L, 72413000L, 76751255L, 81057455L})
            assertTrue(DrawEffects.KEYS.containsKey(id), "carte de pioche stricte absente : " + id);
    }
}
