package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot O : moments manqués restants, dé obligatoire d'Agido, « once per turn » par nom de Strike Ninja. */
class FidGapsOTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"Howling Insect|recruit", "Masked Dragon|recruit", "Horn of Light|return", "Spirit of the Pharaoh|pharaoh"})
    void canMissItsTiming(String name, String key) {
        EffectDefinition e = RealDuel.scripts().get(RealDuel.card(name).id()).effects().stream()
                .filter(x -> x.key().equals(key)).findFirst().orElseThrow();
        assertTrue(e.optional() && e.canMissTiming());
    }

    @Test
    void agidoAlwaysRollsItsDie() {
        RealDuel d = new RealDuel();
        CardInstance agido = d.monster("Agido", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, agido.uid));
        d.settle();                                                               // settle refuse tout ce qui est facultatif
        assertEquals(1, d.events(DuelEvent.DiceRolled.class).size());
    }

    @Test
    void onlyOneStrikeNinjaPerTurn() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Strike Ninja", 0), b = d.monster("Strike Ninja", 0);
        for (int i = 0; i < 4; i++) d.grave("Summoned Skull", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.canUse(0, b));
        d.activate(0, a, "ninja");
        d.settle();
        assertFalse(d.canUse(0, b), "limite par nom");
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.canUse(0, b));
    }
}
