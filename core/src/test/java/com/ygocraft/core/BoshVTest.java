package com.ygocraft.core;

import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.BoshBTest.main;
import static org.junit.jupiter.api.Assertions.*;

/** Vérification après la fusion des lots BOSH. */
class BoshVTest {
    /** « Magician » = 魔術師 (setcode EDOPro 0x98), pas tout nom anglais contenant « Magician » (マジシャン). */
    @Test
    void magicianArchetypeIsOnlyTheMajutsushiFamily() {
        RealDuel d = main();
        for (String name : new String[]{"Dragonpit Magician", "Timebreaker Magician", "Stargazer Magician"})
            assertTrue(Filters.isArchetype(d.hand(name, 0), "Magician"), name);
        for (String name : new String[]{"Tuning Magician", "Dark Magician", "Toy Magician"}) {
            CardInstance c = d.hand(name, 0);
            assertFalse(Filters.isArchetype(c, "Magician"), name);
        }
    }

    /** « negate the activation, and if you do, destroy that card » : aussi pour un effet activé depuis la main. */
    @Test
    void solemnStrikeDestroysTheCardOfAHandEffect() {
        RealDuel d = main();
        CardInstance strike = d.setCard("Solemn Strike", 1);
        CardInstance vassal = d.hand("Landrobe the Rock Vassal", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.activate(0, vassal, foe);
        d.windowFor(1);
        d.activate(1, strike);
        d.settle();
        assertEquals(com.ygocraft.engine.state.ZoneType.GRAVEYARD, TdgsKit.zone(d, vassal));
    }
}
