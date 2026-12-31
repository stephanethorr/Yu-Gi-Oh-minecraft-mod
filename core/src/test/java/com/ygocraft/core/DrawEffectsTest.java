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
}
