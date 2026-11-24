package com.ygocraft.engine;

import com.ygocraft.engine.effect.text.EffectClause;
import com.ygocraft.engine.effect.text.EffectTextParser;
import com.ygocraft.engine.effect.text.ParsedEffect;
import com.ygocraft.engine.effect.text.ResolutionLink;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EffectTextParserTest {

    @Test
    void colonSemicolonAndDependentLink() {
        ParsedEffect p = EffectTextParser.parse(
                "When this card is Normal Summoned: You can target 1 monster your opponent controls; "
                        + "destroy it, and if you do, inflict 500 damage to your opponent.");
        EffectClause c = p.clauses().getFirst();
        assertEquals("When this card is Normal Summoned", c.activationCondition());
        assertEquals("You can target 1 monster your opponent controls", c.costOrTarget());
        assertEquals(2, c.resolution().size());
        assertEquals("destroy it", c.resolution().get(0).text());
        assertEquals(ResolutionLink.DEPENDENT, c.resolution().get(1).linkToPrevious());
        assertTrue(c.canMissTiming(), "« When … you can » peut manquer le timing");
    }

    @Test
    void trapHoleIsMandatoryAndCannotMissTiming() {
        ParsedEffect p = EffectTextParser.parse("When your opponent Normal or Flip Summons 1 monster with 1000 or more ATK: "
                + "Target that monster; destroy that target.");
        EffectClause c = p.clauses().getFirst();
        assertEquals("Target that monster", c.costOrTarget());
        assertEquals("destroy that target", c.resolution().getFirst().text());
        assertFalse(c.canMissTiming());
    }

    @Test
    void quotesAndParenthesesDoNotSplitSentences() {
        ParsedEffect p = EffectTextParser.parse(
                "(This card is not treated as a \"Crystal\" card.) Equip only to a Zombie monster. It gains 300 ATK/DEF.");
        assertEquals(1, p.notes().size());
        assertEquals(2, p.clauses().size());
    }

    @Test
    void thenAndAlsoLinks() {
        EffectClause c = EffectTextParser.parse("Target 1 card; destroy it, then draw 1 card, also you take no damage.")
                .clauses().getFirst();
        assertEquals(3, c.resolution().size());
        assertEquals(ResolutionLink.SEQUENTIAL, c.resolution().get(1).linkToPrevious());
        assertEquals(ResolutionLink.INDEPENDENT, c.resolution().get(2).linkToPrevious());
    }
}
