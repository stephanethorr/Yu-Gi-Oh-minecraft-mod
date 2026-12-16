package com.ygocraft.engine;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.put;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Skill Drain seul laisse activer l'effet d'un monstre ; annulé aussi pour une autre raison (Royal Command), il ne le peut plus. */
class FidSkillDrainTest {
    static final CardData FLIPPER = CardData.monster(930L, "Flipper", new MonsterData(MonsterFrame.EFFECT, Set.of(MonsterAbility.FLIP),
            Attribute.LIGHT, MonsterRace.ROCK, 4, 1000, 1000), "");
    static final CardData PLAIN = CardData.monster(931L, "Plain", new MonsterData(MonsterFrame.EFFECT, Set.of(),
            Attribute.LIGHT, MonsterRace.ROCK, 4, 1000, 1000), "");
    static final CardData DRAIN = CardData.trap(932L, "Drain", TrapType.CONTINUOUS, "");
    static final CardData COMMAND = CardData.trap(933L, "Command", TrapType.CONTINUOUS, "");

    private static boolean canUse(CardData monster, boolean command) {
        CardScriptRegistry s = new CardScriptRegistry();
        for (CardData m : new CardData[]{FLIPPER, PLAIN})
            s.register(SimpleScript.of(m.id(), EffectDefinition.builder("ign", EffectType.IGNITION).resolve(ctx -> {}).build()));
        s.register(SimpleScript.of(DRAIN.id(), EffectDefinition.builder("drain", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NEGATE_MONSTER_EFFECTS, (ctx, c) -> false).build()));
        s.register(SimpleScript.of(COMMAND.id(), EffectDefinition.builder("cmd", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NEGATE_FLIP_MONSTERS, (ctx, c) -> false).build()));
        DuelEngine e = new DuelEngine(mapRepo(FLIPPER, PLAIN, DRAIN, COMMAND, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 31L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        CardInstance m = put(e, monster, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance drain = put(e, DRAIN, 0, ZoneType.SPELL_TRAP_ZONE, 0);
        drain.setFaceUp(true);
        if (command) put(e, COMMAND, 0, ZoneType.SPELL_TRAP_ZONE, 1).setFaceUp(true);
        return e.activatable(0).stream().anyMatch(a -> a.uid() == m.uid);
    }

    @Test
    void skillDrainAloneStillLetsAMonsterActivate() {
        assertTrue(canUse(PLAIN, false));
        assertTrue(canUse(FLIPPER, false));
    }

    @Test
    void aMonsterAlsoNegatedForAnotherReasonCannotActivate() {
        assertFalse(canUse(FLIPPER, true), "Royal Command + Skill Drain");
        assertTrue(canUse(PLAIN, true), "Royal Command ne touche pas un monstre sans FLIP");
    }
}
