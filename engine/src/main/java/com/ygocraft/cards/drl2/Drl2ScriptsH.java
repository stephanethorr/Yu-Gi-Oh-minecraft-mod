package com.ygocraft.cards.drl2;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

/** Dragons of Legend 2, lot H. */
final class Drl2ScriptsH {
    private Drl2ScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Frightfur Tiger — « Edge Imp Sabres » + 1 or more « Fluffal » monsters. When this card is Fusion Summoned: target
        // cards on the field up to the number of Fusion Materials; destroy them. All « Frightfur » monsters you control gain
        // 300 ATK for each « Fluffal » and « Frightfur » monster you control. You can only control 1.
        r.register(SimpleScript.of(464362L,
                EffectDefinition.builder("tiger_claw", EffectType.TRIGGER).optional().canMissTiming().destroysTargets()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                        .target(Targeting.copying(ctx -> Targeting.upTo(Math.max(1, ctx.fusionMaterialCount(ctx.source())),
                                (c2, c) -> c.zone().isOnField())))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream()
                                .filter(c -> ctx.isStillValidTarget(c) && c.zone().isOnField()).toList()))
                        .build(),
                EffectDefinition.builder("tiger_roar", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                                        && Filters.isArchetype(c, "Frightfur"),
                                ctx -> 300 * (int) ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(Drl2ScriptsH::fluffalOrFrightfur).count(), ctx -> 0).build(),
                EffectDefinition.builder("unique", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build()));
    }

    private static boolean fluffalOrFrightfur(CardInstance c) {
        return c.isFaceUp() && (Filters.isArchetype(c, "Fluffal") || Filters.isArchetype(c, "Frightfur"));
    }
}
