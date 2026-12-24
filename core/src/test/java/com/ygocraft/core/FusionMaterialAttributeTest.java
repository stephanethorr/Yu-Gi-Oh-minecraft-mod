package com.ygocraft.core;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** « 1 "Elemental HERO" monster + 1 EARTH monster » (Elemental HERO Gaia). */
class FusionMaterialAttributeTest {
    @Test
    void archetypePlusAttribute() {
        CardData gaia = RealDuel.card("Elemental HERO Gaia"), hero = RealDuel.card("Elemental HERO Sparkman"),
                earth = RealDuel.card("Beaver Warrior"), water = RealDuel.card("King of the Swamp");
        assertTrue(MaterialRules.fusion(gaia, List.of(hero, earth)));
        assertTrue(MaterialRules.fusion(gaia, List.of(earth, hero)));
        assertFalse(MaterialRules.fusion(gaia, List.of(hero, water)));
        assertFalse(MaterialRules.fusion(gaia, List.of(earth, earth)));
        assertFalse(MaterialRules.fusion(gaia, List.of(hero, earth, earth)));
        assertTrue(MaterialRules.fusionPossible(gaia, List.of(water, earth, hero)));
        assertFalse(MaterialRules.fusionPossible(gaia, List.of(water, hero)));
    }
}
