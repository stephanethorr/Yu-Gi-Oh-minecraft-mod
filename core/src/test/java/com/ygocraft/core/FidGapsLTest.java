package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot L : « When … : you can » manque son moment (EDOPro : déclencheur optionnel sans EFFECT_FLAG_DELAY). */
class FidGapsLTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Marauding Captain|call", "Otohime|charm", "Guardian Elma|equip", "Don Turtle|turtles", "Manju of the Ten Thousand Hands|manju",
            "The Thing in the Crater|crater", "Pinch Hopper|hopper", "Heart of the Underdog|underdog", "Chopman the Desperate Outlaw|chopman",
            "The Kick Man|equip", "Mobius the Frost Monarch|mobius", "Mokey Mokey King|mokeys", "Behemoth the King of All Animals|return",
            "Hyena|hyena", "King of the Skull Servants|revive", "Elemental HERO Bubbleman|bubble", "Des Frog|frogs", "Poison Draw Frog|draw"})
    void canMissItsTiming(String name, String key) {
        EffectDefinition e = RealDuel.scripts().get(RealDuel.card(name).id()).effects().stream()
                .filter(x -> x.key().equals(key)).findFirst().orElseThrow();
        assertTrue(e.optional() && e.canMissTiming());
    }

    /** The Thing in the Crater détruit par Raigeki Break, seul (maillon 1) ou en réponse à Pot of Greed (maillon 2). */
    private static CardInstance craterDestroyed(RealDuel d, boolean chained) {
        CardInstance crater = d.monster("The Thing in the Crater", 0), pot = d.hand("Pot of Greed", 0), bolt = d.setCard("Raigeki Break", 1);
        CardInstance cost = d.hand("Beaver Warrior", 1);
        d.hand("Flame Ruler", 0);
        d.advanceTo(1, Phase.MAIN1);
        if (chained) d.activate(0, pot);
        else {
            d.ok(0, new Action.NextPhase());
            for (int i = 0; i < 10 && !d.canUse(1, bolt); i++) d.settleOneForTest();
        }
        d.activate(1, bolt, crater);
        d.ok(1, new Action.Select(List.of(cost.uid)));
        return crater;
    }

    @Test
    void theThingInTheCraterMissesItsTimingInTheMiddleOfAChain() {
        RealDuel d = new RealDuel();
        CardInstance crater = craterDestroyed(d, true);
        PgdBatchDTest.neverOffered(d, crater, "crater");
        assertEquals(ZoneType.GRAVEYARD, zone(d, crater));
    }

    @Test
    void theThingInTheCraterStillActivatesWhenDestroyedLast() {
        RealDuel d = new RealDuel();
        CardInstance crater = craterDestroyed(d, false);
        PgdBatchDTest.fire(d, crater, "crater");
        d.settle();
        assertNotNull(d.onField(0, "Flame Ruler"));
    }
}
